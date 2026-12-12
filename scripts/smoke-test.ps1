<#
.SYNOPSIS
    MaliksPlugins duman testi (smoke test).

.DESCRIPTION
    Gerçek bir Paper sunucusunu geçici bir klasörde başlatır, MaliksCore ve MaliksEco
    eklentilerini yükler, RCON üzerinden birkaç komut çalıştırır ve konsol günlüğünde
    hata olup olmadığını kontrol eder.

.EXAMPLE
    ./scripts/smoke-test.ps1
    ./scripts/smoke-test.ps1 -PaperVersion 26.3 -Build 273
#>
param(
    [string]$PaperVersion = '1.21.11',
    [int]$Build = 132,
    [string]$CoreJar = (Join-Path $PSScriptRoot '..\maliks-core\plugin\build\libs\MaliksCore-1.0.0-SNAPSHOT.jar'),
    [string]$EcoJar = (Join-Path $PSScriptRoot '..\maliks-eco\build\libs\MaliksEco-1.0.0-SNAPSHOT.jar'),
    [int]$RconPort = 25575,
    [string]$RconPassword = 'maliks-smoke',
    [int]$StartupTimeoutSeconds = 300
)

$ErrorActionPreference = 'Stop'

function Write-Step($message) {
    Write-Host "==> $message" -ForegroundColor Cyan
}

function New-RconPacket {
    param([int]$Id, [int]$Type, [string]$Payload)

    $payloadBytes = [System.Text.Encoding]::UTF8.GetBytes($Payload)
    $length = 4 + 4 + $payloadBytes.Length + 2
    $buffer = New-Object byte[] (4 + $length)

    [System.BitConverter]::GetBytes([int]$length).CopyTo($buffer, 0)
    [System.BitConverter]::GetBytes([int]$Id).CopyTo($buffer, 4)
    [System.BitConverter]::GetBytes([int]$Type).CopyTo($buffer, 8)
    $payloadBytes.CopyTo($buffer, 12)
    # Son iki bayt zaten 0 (string sonlandırıcı + boş ek).
    return , $buffer
}

function Read-Exact {
    param([System.IO.Stream]$Stream, [int]$Count)

    $buffer = New-Object byte[] $Count
    $offset = 0
    while ($offset -lt $Count) {
        $read = $Stream.Read($buffer, $offset, $Count - $offset)
        if ($read -le 0) {
            throw 'RCON bağlantısı beklenmedik şekilde kapandı.'
        }
        $offset += $read
    }
    return , $buffer
}

function Invoke-RconCommand {
    param(
        [System.Net.Sockets.TcpClient]$Client,
        [System.IO.Stream]$Stream,
        [int]$Id,
        [int]$Type,
        [string]$Payload
    )

    $packet = New-RconPacket -Id $Id -Type $Type -Payload $Payload
    $Stream.Write($packet, 0, $packet.Length)
    $Stream.Flush()

    $length = [System.BitConverter]::ToInt32((Read-Exact -Stream $Stream -Count 4), 0)
    $body = Read-Exact -Stream $Stream -Count $length
    $responseId = [System.BitConverter]::ToInt32($body, 0)
    $responseType = [System.BitConverter]::ToInt32($body, 4)
    $text = [System.Text.Encoding]::UTF8.GetString($body, 8, $body.Length - 10)
    return @{ Id = $responseId; Type = $responseType; Body = $text }
}

$workDir = Join-Path $env:TEMP 'maliks-smoke'
$cacheDir = Join-Path $env:TEMP 'maliks-smoke-cache'
$logFile = Join-Path $workDir 'server.log'
$serverProcess = $null
$client = $null

if (-not (Test-Path $CoreJar)) {
    throw "MaliksCore jar bulunamadı: $CoreJar (önce ./gradlew build çalıştırın)"
}
if (-not (Test-Path $EcoJar)) {
    throw "MaliksEco jar bulunamadı: $EcoJar (önce ./gradlew build çalıştırın)"
}

try {
    Write-Step "Test klasörü hazırlanıyor: $workDir"
    if (Test-Path $workDir) {
        Remove-Item -Recurse -Force $workDir -ErrorAction SilentlyContinue
    }
    New-Item -ItemType Directory -Force -Path $workDir | Out-Null
    New-Item -ItemType Directory -Force -Path (Join-Path $workDir 'plugins') | Out-Null
    New-Item -ItemType Directory -Force -Path $cacheDir | Out-Null

    $paperJar = Join-Path $cacheDir "paper-$PaperVersion-$Build.jar"
    if (-not (Test-Path $paperJar)) {
        Write-Step "Paper $PaperVersion build $Build için indirme adresi alınıyor"
        $builds = Invoke-RestMethod -Uri "https://fill.papermc.io/v3/projects/paper/versions/$PaperVersion/builds"
        $match = $builds | Where-Object { $_.id -eq $Build } | Select-Object -First 1
        if (-not $match) {
            throw "Paper $PaperVersion build $Build bulunamadı."
        }
        $url = $match.downloads.'server:default'.url
        Write-Step "Paper indiriliyor: $url"
        Invoke-WebRequest -Uri $url -OutFile $paperJar
    }

    Copy-Item $CoreJar (Join-Path $workDir 'plugins\MaliksCore.jar') -Force
    Copy-Item $EcoJar (Join-Path $workDir 'plugins\MaliksEco.jar') -Force

    Set-Content -Path (Join-Path $workDir 'eula.txt') -Value 'eula=true' -Encoding ASCII
    @"
online-mode=false
level-type=flat
spawn-protection=0
max-players=5
view-distance=4
simulation-distance=4
enable-rcon=true
rcon.port=$RconPort
rcon.password=$RconPassword
broadcast-rcon-to-ops=false
"@ | Set-Content -Path (Join-Path $workDir 'server.properties') -Encoding ASCII

    Write-Step 'Sunucu başlatılıyor (ilk açılış biraz sürebilir)'
    $serverProcess = Start-Process -FilePath 'java' `
        -ArgumentList @('-Xms512M', '-Xmx1G', '-jar', $paperJar, '--nogui') `
        -WorkingDirectory $workDir `
        -RedirectStandardOutput $logFile `
        -RedirectStandardError (Join-Path $workDir 'server.err') `
        -WindowStyle Hidden -PassThru

    $deadline = (Get-Date).AddSeconds($StartupTimeoutSeconds)
    $started = $false
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 2
        if ($serverProcess.HasExited) { break }
        if (Test-Path $logFile) {
            $content = Get-Content $logFile -Raw -ErrorAction SilentlyContinue
            if ($content -and $content -match 'Done \(') { $started = $true; break }
        }
    }

    if (-not $started) {
        Write-Host (Get-Content $logFile -Raw -ErrorAction SilentlyContinue)
        throw 'Sunucu zamanında başlamadı.'
    }

    Write-Step 'Sunucu açıldı, RCON bağlantısı kuruluyor'
    $client = New-Object System.Net.Sockets.TcpClient
    $client.Connect('127.0.0.1', $RconPort)
    $stream = $client.GetStream()

    $login = Invoke-RconCommand -Client $client -Stream $stream -Id 1 -Type 3 -Payload $RconPassword
    if ($login.Id -eq -1) {
        throw 'RCON girişi başarısız (şifre reddedildi).'
    }

    $commands = @(
        'maliks version',
        'maliks modules',
        'maliks doctor',
        'eco',
        'baltop',
        'eco give 00000000-0000-0000-0000-000000000000 10'
    )

    $rconOutput = @()
    $id = 2
    foreach ($command in $commands) {
        Write-Step "Komut: $command"
        $response = Invoke-RconCommand -Client $client -Stream $stream -Id $id -Type 2 -Payload $command
        $rconOutput += "[$command] $($response.Body)"
        Write-Host $response.Body
        $id++
    }

    Invoke-RconCommand -Client $client -Stream $stream -Id 99 -Type 2 -Payload 'stop' | Out-Null
}
finally {
    if ($client) {
        $client.Close()
    }
    if ($serverProcess) {
        $serverProcess.WaitForExit(60000) | Out-Null
        if (-not $serverProcess.HasExited) {
            # Java sarmalayıcı bir alt süreç başlatmış olabilir; ağacı birlikte kapat.
            & taskkill /PID $serverProcess.Id /T /F 2>&1 | Out-Null
        }
    }
}

Write-Step 'Günlük kontrol ediliyor'
$log = Get-Content $logFile -Raw
$problems = @()

foreach ($plugin in @('MaliksCore', 'MaliksEco')) {
    if ($log -notmatch "$plugin .* etkinle") {
        $problems += "$plugin etkinleştirilmedi."
    }
}
if ($log -match '(?m)^.*SEVERE.*$') {
    $problems += 'Günlükte SEVERE satırı var.'
}
if ($log -match 'Could not load') {
    $problems += 'Eklenti yüklenemedi.'
}
if ($log -notmatch "'eco'.*uyguland") {
    $problems += "'eco' şema migration'ı uygulanmadı."
}

$joined = $rconOutput -join "`n"
if ($joined -notmatch 'MaliksEco') {
    $problems += 'RCON: /maliks modules çıktısında MaliksEco yok.'
}
if ($joined -notmatch 'sqlite') {
    $problems += 'RCON: /maliks doctor çıktısında sqlite bulunamadı.'
}
if ($joined -notmatch '1\.0\.0-SNAPSHOT') {
    $problems += 'RCON: sürüm bilgisi alınamadı.'
}

if ($problems.Count -gt 0) {
    Write-Host ''
    Write-Host 'SORUNLAR:' -ForegroundColor Red
    $problems | ForEach-Object { Write-Host " - $_" -ForegroundColor Red }
    Write-Host ''
    Write-Host 'RCON çıktısı:'
    $rconOutput | ForEach-Object { Write-Host $_ }
    exit 1
}

Write-Host ''
Write-Host 'Duman testi geçti: MaliksCore ve MaliksEco sağlıklı biçimde yüklendi.' -ForegroundColor Green
