<#
.SYNOPSIS
    MaliksPlugins smoke test.

.DESCRIPTION
    Boots a real Paper server in a temporary directory, loads the MaliksCore,
    MaliksEco, MaliksRewards, MaliksPerms, MaliksTeleport, MaliksKits, MaliksAudit, MaliksTab,
    MaliksShop, MaliksNpc, MaliksStats, MaliksChat, MaliksScoreboard, MaliksAFK, MaliksJobs, MaliksMail, MaliksAuction, MaliksBackpack, MaliksBridge, MaliksModeration, MaliksOpt and MaliksAC jars, runs a
    few commands over RCON and checks the console log for errors.

.EXAMPLE
    ./scripts/smoke-test.ps1
    ./scripts/smoke-test.ps1 -PaperVersion 26.3 -Build 273
#>
param(
    [string]$PaperVersion = '1.21.11',
    [int]$Build = 132,
    [string]$CoreJar = (Join-Path $PSScriptRoot '..\maliks-core\plugin\build\libs\MaliksCore-1.2.0.jar'),
    [string]$EcoJar = (Join-Path $PSScriptRoot '..\maliks-eco\build\libs\MaliksEco-1.2.0.jar'),
    [string]$RewardsJar = (Join-Path $PSScriptRoot '..\maliks-rewards\build\libs\MaliksRewards-1.2.0.jar'),
    [string]$PermsJar = (Join-Path $PSScriptRoot '..\maliks-perms\build\libs\MaliksPerms-1.2.0.jar'),
    [string]$TeleportJar = (Join-Path $PSScriptRoot '..\maliks-teleport\build\libs\MaliksTeleport-1.2.0.jar'),
    [string]$KitsJar = (Join-Path $PSScriptRoot '..\maliks-kits\build\libs\MaliksKits-1.2.0.jar'),
    [string]$AuditJar = (Join-Path $PSScriptRoot '..\maliks-audit\build\libs\MaliksAudit-1.2.0.jar'),
    [string]$TabJar = (Join-Path $PSScriptRoot '..\maliks-tab\build\libs\MaliksTab-1.2.0.jar'),
    [string]$ShopJar = (Join-Path $PSScriptRoot '..\maliks-shop\build\libs\MaliksShop-1.2.0.jar'),
    [string]$NpcJar = (Join-Path $PSScriptRoot '..\maliks-npc\build\libs\MaliksNpc-1.2.0.jar'),
    [string]$StatsJar = (Join-Path $PSScriptRoot '..\maliks-stats\build\libs\MaliksStats-1.2.0.jar'),
    [string]$ChatJar = (Join-Path $PSScriptRoot '..\maliks-chat\build\libs\MaliksChat-1.2.0.jar'),
    [string]$ScoreboardJar = (Join-Path $PSScriptRoot '..\maliks-scoreboard\build\libs\MaliksScoreboard-1.2.0.jar'),
    [string]$AfkJar = (Join-Path $PSScriptRoot '..\maliks-afk\build\libs\MaliksAFK-1.2.0.jar'),
    [string]$JobsJar = (Join-Path $PSScriptRoot '..\maliks-jobs\build\libs\MaliksJobs-1.2.0.jar'),
    [string]$MailJar = (Join-Path $PSScriptRoot '..\maliks-mail\build\libs\MaliksMail-1.2.0.jar'),
    [string]$AuctionJar = (Join-Path $PSScriptRoot '..\maliks-auction\build\libs\MaliksAuction-1.2.0.jar'),
    [string]$BackpackJar = (Join-Path $PSScriptRoot '..\maliks-backpack\build\libs\MaliksBackpack-1.2.0.jar'),
    [string]$BridgeJar = (Join-Path $PSScriptRoot '..\maliks-bridge\build\libs\MaliksBridge-1.2.0.jar'),
    [string]$ModerationJar = (Join-Path $PSScriptRoot '..\maliks-moderation\build\libs\MaliksModeration-1.2.0.jar'),
    [string]$OptJar = (Join-Path $PSScriptRoot '..\maliks-opt\build\libs\MaliksOpt-1.2.0.jar'),
    [string]$AcJar = (Join-Path $PSScriptRoot '..\maliks-ac\build\libs\MaliksAC-1.2.0.jar'),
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
    # The last two bytes are already zero (string terminator + empty payload).
    return , $buffer
}

function Read-Exact {
    param([System.IO.Stream]$Stream, [int]$Count)

    $buffer = New-Object byte[] $Count
    $offset = 0
    while ($offset -lt $Count) {
        $read = $Stream.Read($buffer, $offset, $Count - $offset)
        if ($read -le 0) {
            throw 'The RCON connection closed unexpectedly.'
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
    throw "MaliksCore jar not found: $CoreJar (run ./gradlew build first)"
}
if (-not (Test-Path $EcoJar)) {
    throw "MaliksEco jar not found: $EcoJar (run ./gradlew build first)"
}
if (-not (Test-Path $RewardsJar)) {
    throw "MaliksRewards jar not found: $RewardsJar (run ./gradlew build first)"
}
if (-not (Test-Path $PermsJar)) {
    throw "MaliksPerms jar not found: $PermsJar (run ./gradlew build first)"
}
if (-not (Test-Path $TeleportJar)) {
    throw "MaliksTeleport jar not found: $TeleportJar (run ./gradlew build first)"
}
if (-not (Test-Path $KitsJar)) {
    throw "MaliksKits jar not found: $KitsJar (run ./gradlew build first)"
}
if (-not (Test-Path $AuditJar)) {
    throw "MaliksAudit jar not found: $AuditJar (run ./gradlew build first)"
}
if (-not (Test-Path $TabJar)) {
    throw "MaliksTab jar not found: $TabJar (run ./gradlew build first)"
}
if (-not (Test-Path $ShopJar)) {
    throw "MaliksShop jar not found: $ShopJar (run ./gradlew build first)"
}
if (-not (Test-Path $NpcJar)) {
    throw "MaliksNpc jar not found: $NpcJar (run ./gradlew build first)"
}
if (-not (Test-Path $StatsJar)) {
    throw "MaliksStats jar not found: $StatsJar (run ./gradlew build first)"
}
if (-not (Test-Path $ChatJar)) {
    throw "MaliksChat jar not found: $ChatJar (run ./gradlew build first)"
}
if (-not (Test-Path $ScoreboardJar)) {
    throw "MaliksScoreboard jar not found: $ScoreboardJar (run ./gradlew build first)"
}
if (-not (Test-Path $AfkJar)) {
    throw "MaliksAFK jar not found: $AfkJar (run ./gradlew build first)"
}
if (-not (Test-Path $JobsJar)) {
    throw "MaliksJobs jar not found: $JobsJar (run ./gradlew build first)"
}
if (-not (Test-Path $MailJar)) {
    throw "MaliksMail jar not found: $MailJar (run ./gradlew build first)"
}
if (-not (Test-Path $AuctionJar)) {
    throw "MaliksAuction jar not found: $AuctionJar (run ./gradlew build first)"
}
if (-not (Test-Path $BackpackJar)) {
    throw "MaliksBackpack jar not found: $BackpackJar (run ./gradlew build first)"
}
if (-not (Test-Path $BridgeJar)) {
    throw "MaliksBridge jar not found: $BridgeJar (run ./gradlew build first)"
}
if (-not (Test-Path $ModerationJar)) {
    throw "MaliksModeration jar not found: $ModerationJar (run ./gradlew build first)"
}
if (-not (Test-Path $OptJar)) {
    throw "MaliksOpt jar not found: $OptJar (run ./gradlew build first)"
}
if (-not (Test-Path $AcJar)) {
    throw "MaliksAC jar not found: $AcJar (run ./gradlew build first)"
}

try {
    Write-Step "Preparing the test directory: $workDir"
    if (Test-Path $workDir) {
        Remove-Item -Recurse -Force $workDir -ErrorAction SilentlyContinue
    }
    New-Item -ItemType Directory -Force -Path $workDir | Out-Null
    New-Item -ItemType Directory -Force -Path (Join-Path $workDir 'plugins') | Out-Null
    New-Item -ItemType Directory -Force -Path $cacheDir | Out-Null

    $paperJar = Join-Path $cacheDir "paper-$PaperVersion-$Build.jar"
    if (-not (Test-Path $paperJar)) {
        Write-Step "Resolving the download URL for Paper $PaperVersion build $Build"
        $builds = Invoke-RestMethod -Uri "https://fill.papermc.io/v3/projects/paper/versions/$PaperVersion/builds"
        $match = $builds | Where-Object { $_.id -eq $Build } | Select-Object -First 1
        if (-not $match) {
            throw "Paper $PaperVersion build $Build not found."
        }
        $url = $match.downloads.'server:default'.url
        Write-Step "Downloading Paper: $url"
        Invoke-WebRequest -Uri $url -OutFile $paperJar
    }

    Copy-Item $CoreJar (Join-Path $workDir 'plugins\MaliksCore.jar') -Force
    Copy-Item $EcoJar (Join-Path $workDir 'plugins\MaliksEco.jar') -Force
    Copy-Item $RewardsJar (Join-Path $workDir 'plugins\MaliksRewards.jar') -Force
    Copy-Item $PermsJar (Join-Path $workDir 'plugins\MaliksPerms.jar') -Force
    Copy-Item $TeleportJar (Join-Path $workDir 'plugins\MaliksTeleport.jar') -Force
    Copy-Item $KitsJar (Join-Path $workDir 'plugins\MaliksKits.jar') -Force
    Copy-Item $AuditJar (Join-Path $workDir 'plugins\MaliksAudit.jar') -Force
    Copy-Item $TabJar (Join-Path $workDir 'plugins\MaliksTab.jar') -Force
    Copy-Item $ShopJar (Join-Path $workDir 'plugins\MaliksShop.jar') -Force
    Copy-Item $NpcJar (Join-Path $workDir 'plugins\MaliksNpc.jar') -Force
    Copy-Item $StatsJar (Join-Path $workDir 'plugins\MaliksStats.jar') -Force
    Copy-Item $ChatJar (Join-Path $workDir 'plugins\MaliksChat.jar') -Force
    Copy-Item $ScoreboardJar (Join-Path $workDir 'plugins\MaliksScoreboard.jar') -Force
    Copy-Item $AfkJar (Join-Path $workDir 'plugins\MaliksAFK.jar') -Force
    Copy-Item $JobsJar (Join-Path $workDir 'plugins\MaliksJobs.jar') -Force
    Copy-Item $MailJar (Join-Path $workDir 'plugins\MaliksMail.jar') -Force
    Copy-Item $AuctionJar (Join-Path $workDir 'plugins\MaliksAuction.jar') -Force
    Copy-Item $BackpackJar (Join-Path $workDir 'plugins\MaliksBackpack.jar') -Force
    Copy-Item $BridgeJar (Join-Path $workDir 'plugins\MaliksBridge.jar') -Force
    Copy-Item $ModerationJar (Join-Path $workDir 'plugins\MaliksModeration.jar') -Force
    Copy-Item $OptJar (Join-Path $workDir 'plugins\MaliksOpt.jar') -Force
    Copy-Item $AcJar (Join-Path $workDir 'plugins\MaliksAC.jar') -Force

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

    Write-Step 'Starting the server (the first boot can take a while)'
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
        throw 'The server did not start in time.'
    }

    Write-Step 'Server is up, connecting over RCON'
    $client = New-Object System.Net.Sockets.TcpClient
    $client.Connect('127.0.0.1', $RconPort)
    $stream = $client.GetStream()

    $login = Invoke-RconCommand -Client $client -Stream $stream -Id 1 -Type 3 -Payload $RconPassword
    if ($login.Id -eq -1) {
        throw 'RCON login failed (password rejected).'
    }

    $commands = @(
        'maliks version',
        'maliks modules',
        'maliks doctor',
        'eco',
        'baltop',
        'eco give 00000000-0000-0000-0000-000000000000 10',
        'rewards',
        'redeem',
        'perms',
        'tpadmin',
        'kitadmin',
        'audit',
        'auditadmin',
        'tab',
        'shop',
        'shopadmin',
        'npc',
        'stats top',
        'statsadmin',
        'chat list',
        'scoreboard slots',
        'afk',
        'jobs',
        'mail',
        'ah',
        'bridge',
        'mod',
        'opt',
        'opt status',
        'ac',
        'ac status'
    )

    $rconOutput = @()
    $id = 2
    foreach ($command in $commands) {
        Write-Step "Command: $command"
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
            # The Java launcher may have spawned a child process; kill the whole tree.
            & taskkill /PID $serverProcess.Id /T /F 2>&1 | Out-Null
        }
    }
}

Write-Step 'Checking the log'
$log = Get-Content $logFile -Raw
$problems = @()

foreach ($plugin in @('MaliksCore', 'MaliksEco', 'MaliksRewards', 'MaliksPerms', 'MaliksTeleport', 'MaliksKits', 'MaliksAudit', 'MaliksTab', 'MaliksShop', 'MaliksNpc', 'MaliksStats', 'MaliksChat', 'MaliksScoreboard', 'MaliksAFK', 'MaliksJobs', 'MaliksMail', 'MaliksAuction', 'MaliksBackpack', 'MaliksBridge', 'MaliksModeration', 'MaliksOpt', 'MaliksAC')) {
    if ($log -notmatch "$plugin .* enabled") {
        $problems += "$plugin was not enabled."
    }
}
if ($log -match '(?m)^.*SEVERE.*$') {
    $problems += 'The log contains a SEVERE line.'
}
if ($log -match 'Could not load') {
    $problems += 'A plugin could not be loaded.'
}
if ($log -notmatch "Applied .*schema migrations for module 'eco'") {
    $problems += "The 'eco' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'rewards'") {
    $problems += "The 'rewards' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'perms'") {
    $problems += "The 'perms' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'teleport'") {
    $problems += "The 'teleport' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'kits'") {
    $problems += "The 'kits' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'audit'") {
    $problems += "The 'audit' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'shop'") {
    $problems += "The 'shop' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'npc'") {
    $problems += "The 'npc' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'stats'") {
    $problems += "The 'stats' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'chat'") {
    $problems += "The 'chat' schema migration was not applied."
}
if ($log -notmatch "Applied .*schema migrations for module 'moderation'") {
    $problems += "The 'moderation' schema migration was not applied."
}

$joined = $rconOutput -join "`n"
if ($joined -notmatch 'MaliksEco') {
    $problems += 'RCON: /maliks modules did not list MaliksEco.'
}
if ($joined -notmatch 'MaliksRewards') {
    $problems += 'RCON: /maliks modules did not list MaliksRewards.'
}
if ($joined -notmatch 'MaliksPerms') {
    $problems += 'RCON: /maliks modules did not list MaliksPerms.'
}
if ($joined -notmatch 'MaliksTeleport') {
    $problems += 'RCON: /maliks modules did not list MaliksTeleport.'
}
if ($joined -notmatch 'MaliksKits') {
    $problems += 'RCON: /maliks modules did not list MaliksKits.'
}
if ($joined -notmatch 'MaliksAudit') {
    $problems += 'RCON: /maliks modules did not list MaliksAudit.'
}
if ($joined -notmatch 'MaliksTab') {
    $problems += 'RCON: /maliks modules did not list MaliksTab.'
}
if ($joined -notmatch 'MaliksShop') {
    $problems += 'RCON: /maliks modules did not list MaliksShop.'
}
if ($joined -notmatch 'MaliksNpc') {
    $problems += 'RCON: /maliks modules did not list MaliksNpc.'
}
if ($joined -notmatch 'MaliksStats') {
    $problems += 'RCON: /maliks modules did not list MaliksStats.'
}
if ($joined -notmatch 'MaliksChat') {
    $problems += 'RCON: /maliks modules did not list MaliksChat.'
}
if ($joined -notmatch 'MaliksScoreboard') {
    $problems += 'RCON: /maliks modules did not list MaliksScoreboard.'
}
if ($joined -notmatch 'MaliksAFK') {
    $problems += 'RCON: /maliks modules did not list MaliksAFK.'
}
if ($joined -notmatch 'MaliksJobs') {
    $problems += 'RCON: /maliks modules did not list MaliksJobs.'
}
if ($joined -notmatch 'MaliksMail') {
    $problems += 'RCON: /maliks modules did not list MaliksMail.'
}
if ($joined -notmatch 'MaliksAuction') {
    $problems += 'RCON: /maliks modules did not list MaliksAuction.'
}
if ($joined -notmatch 'MaliksBackpack') {
    $problems += 'RCON: /maliks modules did not list MaliksBackpack.'
}
if ($joined -notmatch 'MaliksBridge') {
    $problems += 'RCON: /maliks modules did not list MaliksBridge.'
}
if ($joined -notmatch 'MaliksModeration') {
    $problems += 'RCON: /maliks modules did not list MaliksModeration.'
}
if ($joined -notmatch 'MaliksOpt') {
    $problems += 'RCON: /maliks modules did not list MaliksOpt.'
}
if ($joined -notmatch 'MaliksAC') {
    $problems += 'RCON: /maliks modules did not list MaliksAC.'
}
if ($joined -notmatch '/perms <user\|group\|track\|list\|import\|reload>') {
    $problems += 'RCON: /perms did not print its usage.'
}
if ($joined -notmatch '/tpadmin reload') {
    $problems += 'RCON: /tpadmin did not print its usage.'
}
if ($joined -notmatch '/kitadmin <reload\|reset <player> \[kit\]>') {
    $problems += 'RCON: /kitadmin did not print its usage.'
}
if ($joined -notmatch '/auditadmin reload\|purge') {
    $problems += 'RCON: /auditadmin did not print its usage.'
}
if ($joined -notmatch '/tab reload') {
    $problems += 'RCON: /tab did not print its usage.'
}
if ($joined -notmatch 'shop \[category\|sell\]') {
    $problems += 'RCON: /shop did not print its usage.'
}
if ($joined -notmatch 'shopadmin reload') {
    $problems += 'RCON: /shopadmin did not print its usage.'
}
if ($joined -notmatch '/npc create') {
    $problems += 'RCON: /npc did not print its usage.'
}
if ($joined -notmatch '/stats \[player\]') {
    $problems += 'RCON: /stats did not print its usage.'
}
if ($joined -notmatch '/statsadmin reload') {
    $problems += 'RCON: /statsadmin did not print its usage.'
}
if ($joined -notmatch 'Chat channels') {
    $problems += 'RCON: /chat list did not list the channels.'
}
if ($joined -notmatch 'Layout') {
    $problems += 'RCON: /scoreboard slots did not report the layout.'
}
if ($joined -notmatch 'Only players can toggle AFK') {
    $problems += 'RCON: /afk did not answer the console with its player-only notice.'
}
if ($joined -notmatch '/jobs <browse') {
    $problems += 'RCON: /jobs did not print its usage.'
}
if ($joined -notmatch '/mail <send') {
    $problems += 'RCON: /mail did not print its usage.'
}
if ($joined -notmatch '/ah <browse') {
    $problems += 'RCON: /ah did not print its usage.'
}
if ($joined -notmatch '/bridge status') {
    $problems += 'RCON: /bridge did not print its usage.'
}
if ($joined -notmatch '/opt <status\|chunks\|reload>') {
    $problems += 'RCON: /opt did not print its usage.'
}
if ($joined -notmatch '/ac <status\|violations\|reset\|alerts\|reload>') {
    $problems += 'RCON: /ac did not print its usage.'
}
if ($joined -notmatch 'sqlite') {
    $problems += 'RCON: /maliks doctor did not report sqlite.'
}
if ($joined -notmatch '1\.2\.0') {
    $problems += 'RCON: the version could not be read.'
}

if ($problems.Count -gt 0) {
    Write-Host ''
    Write-Host 'PROBLEMS:' -ForegroundColor Red
    $problems | ForEach-Object { Write-Host " - $_" -ForegroundColor Red }
    Write-Host ''
    Write-Host 'RCON output:'
    $rconOutput | ForEach-Object { Write-Host $_ }
    exit 1
}

Write-Host ''
Write-Host 'Smoke test passed: MaliksCore, MaliksEco, MaliksRewards, MaliksPerms, MaliksTeleport, MaliksKits, MaliksAudit, MaliksTab, MaliksShop, MaliksNpc, MaliksStats, MaliksChat, MaliksScoreboard, MaliksAFK, MaliksJobs, MaliksMail, MaliksAuction, MaliksBackpack, MaliksBridge, MaliksModeration, MaliksOpt and MaliksAC loaded cleanly.' -ForegroundColor Green
