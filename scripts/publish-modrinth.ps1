<#
.SYNOPSIS
    Publishes MaliksPlugins jars to Modrinth.

.DESCRIPTION
    Reads scripts/modrinth-projects.json, builds the release payload for every module and either
    prints it (-DryRun) or uploads it with the Modrinth v2 API (-Publish).

    The API token is read from the MODRINTH_TOKEN environment variable and is never written to disk
    or to the repository. Uploads are manual on purpose: a human confirms the jar and the notes
    before a release becomes visible.

.PARAMETER Version
    Suite version, without a leading v. Example: 1.2.0.

.PARAMETER DryRun
    Print what would be uploaded and exit. No network calls are required.

.PARAMETER Publish
    Actually create the versions. Requires MODRINTH_TOKEN.

.PARAMETER Project
    Limit the run to one or more modules by slug or module name.

.PARAMETER VersionType
    release (default), beta or alpha.

.PARAMETER ChangelogFile
    Use a file instead of extracting the section from CHANGELOG.md.

.EXAMPLE
    ./scripts/publish-modrinth.ps1 -Version 1.2.0 -DryRun

.EXAMPLE
    $env:MODRINTH_TOKEN = '...'
    ./scripts/publish-modrinth.ps1 -Version 1.2.0 -Publish
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$Version,

    [switch]$DryRun,

    [switch]$Publish,

    [string[]]$Project = @(),

    [ValidateSet('release', 'beta', 'alpha')]
    [string]$VersionType = 'release',

    [string]$ChangelogFile,

    [string]$Token = $env:MODRINTH_TOKEN,

    [string]$ApiBase = 'https://api.modrinth.com/v2'
)

$ErrorActionPreference = 'Stop'

if (-not $DryRun -and -not $Publish) {
    throw 'Pass either -DryRun or -Publish. Nothing happens by accident.'
}
if ($DryRun -and $Publish) {
    throw 'Pass only one of -DryRun and -Publish.'
}

Add-Type -AssemblyName System.Net.Http

$root = Split-Path -Parent $PSScriptRoot
$mapPath = Join-Path $PSScriptRoot 'modrinth-projects.json'
$map = Get-Content $mapPath -Raw -Encoding UTF8 | ConvertFrom-Json

function Select-ModuleChangelog([string]$text, [string]$module) {
    # The changelog groups entries under bold module headings. Keep the suite-wide blocks and the
    # blocks that belong to this module, so a project page does not list another module's features.
    $lines = $text -split "`n"
    $kept = New-Object System.Collections.Generic.List[string]
    $keep = $true
    foreach ($line in $lines) {
        if ($line -match '^\*\*(.+?)\*\*\s*$') {
            $label = $Matches[1]
            $keep = $label -eq 'Suite-wide' -or $label -eq 'Build and tooling' -or $label -like "*$module*"
        }
        if ($keep) {
            $kept.Add($line)
        }
    }
    $result = $kept -join "`n"
    while ($result -match "`n`n`n") {
        $result = $result -replace "`n`n`n", "`n`n"
    }
    return $result.Trim()
}

function Get-Changelog([string]$version, [string]$module) {
    if ($ChangelogFile) {
        return (Get-Content $ChangelogFile -Raw -Encoding UTF8).Trim()
    }
    $changelogPath = Join-Path $root 'CHANGELOG.md'
    if (-not (Test-Path $changelogPath)) {
        return "MaliksPlugins $version"
    }
    $lines = Get-Content $changelogPath -Encoding UTF8
    $start = -1
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match "^##\s+\[$([regex]::Escape($version))\]") {
            $start = $i
            break
        }
    }
    if ($start -lt 0) {
        return "MaliksPlugins $version"
    }
    $end = $lines.Count
    for ($i = $start + 1; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match '^##\s+\[') {
            $end = $i
            break
        }
    }
    $section = ($lines[($start + 1)..($end - 1)] -join "`n").Trim()
    return Select-ModuleChangelog $section $module
}

function Resolve-ProjectId([string]$slug) {
    $client = New-Object System.Net.Http.HttpClient
    $client.DefaultRequestHeaders.Add('User-Agent', 'MaliksPlugins-Publisher/1.0')
    if ($Token) {
        $client.DefaultRequestHeaders.Add('Authorization', $Token)
    }
    try {
        $response = $client.GetAsync("$ApiBase/project/$slug").GetAwaiter().GetResult()
        if (-not $response.IsSuccessStatusCode) {
            return $null
        }
        $body = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        return ($body | ConvertFrom-Json).id
    } catch {
        return $null
    } finally {
        $client.Dispose()
    }
}

$selected = $map.projects | Where-Object {
    $Project.Count -eq 0 -or $Project -contains $_.slug -or $Project -contains $_.module
}
if (-not $selected) {
    throw "No project matched: $($Project -join ', ')"
}

$cache = @{}
$failures = @()

foreach ($entry in $selected) {
    $jarPath = Join-Path $root ($entry.jar -replace '\{version\}', $Version)
    Write-Host "==> $($entry.module) ($($entry.slug))" -ForegroundColor Cyan
    Write-Host "    jar: $jarPath"
    Write-Host "    type: $VersionType"
    Write-Host "    game versions: $($map.gameVersions -join ', ')"
    Write-Host "    loaders: $($map.loaders -join ', ')"

    if (Test-Path $jarPath) {
        $sizeMb = [math]::Round((Get-Item $jarPath).Length / 1MB, 2)
        Write-Host "    size: $sizeMb MB"
    } elseif ($DryRun) {
        Write-Warning "Missing jar: $jarPath. Dry run continues so the payload can still be checked."
    } else {
        $failures += $entry.module
        Write-Warning "Missing jar: $jarPath. Run 'gradlew build -Pversion=$Version' first."
        continue
    }

    $changelog = Get-Changelog $Version $entry.module

    $dependencies = @()
    foreach ($dependency in $entry.dependencies) {
        if (-not $cache.ContainsKey($dependency.slug)) {
            $cache[$dependency.slug] = Resolve-ProjectId $dependency.slug
        }
        $id = $cache[$dependency.slug]
        if ($id) {
            $dependencies += [ordered]@{ project_id = $id; dependency_type = $dependency.type }
            Write-Host "    depends on: $($dependency.slug) ($($dependency.type))"
        } else {
            Write-Warning "Could not resolve project id for '$($dependency.slug)'; dependency omitted."
        }
    }

    $payload = [ordered]@{
        name           = "$($entry.module) $Version"
        version_number = $Version
        changelog      = $changelog
        version_type   = $VersionType
        loaders        = @($map.loaders)
        game_versions  = @($map.gameVersions)
        dependencies   = $dependencies
        featured       = $true
    }

    if ($DryRun) {
        Write-Host '    payload:'
        ($payload | ConvertTo-Json -Depth 6) -split "`n" | ForEach-Object { Write-Host "      $_" }
        continue
    }

    if (-not $Token) {
        throw 'MODRINTH_TOKEN is not set. Export it before publishing: $env:MODRINTH_TOKEN = ''...'''
    }
    if (-not $cache.ContainsKey($entry.slug)) {
        $cache[$entry.slug] = Resolve-ProjectId $entry.slug
    }
    $projectId = $cache[$entry.slug]
    if (-not $projectId) {
        $failures += $entry.module
        Write-Warning "Project '$($entry.slug)' was not found on Modrinth. Create the project page first."
        continue
    }

    $client = New-Object System.Net.Http.HttpClient
    $client.DefaultRequestHeaders.Add('User-Agent', 'MaliksPlugins-Publisher/1.0')
    $client.DefaultRequestHeaders.Add('Authorization', $Token)
    $content = New-Object System.Net.Http.MultipartFormDataContent
    try {
        $content.Add((New-Object System.Net.Http.StringContent($projectId)), 'project_id')
        $content.Add((New-Object System.Net.Http.StringContent($payload.name)), 'name')
        $content.Add((New-Object System.Net.Http.StringContent($payload.version_number)), 'version_number')
        $content.Add((New-Object System.Net.Http.StringContent($payload.changelog)), 'changelog')
        $content.Add((New-Object System.Net.Http.StringContent($payload.version_type)), 'version_type')
        $content.Add((New-Object System.Net.Http.StringContent((ConvertTo-Json @($payload.loaders) -Compress))), 'loaders')
        $content.Add((New-Object System.Net.Http.StringContent((ConvertTo-Json @($payload.game_versions) -Compress))), 'game_versions')
        $content.Add((New-Object System.Net.Http.StringContent((ConvertTo-Json @($payload.dependencies) -Compress))), 'dependencies')
        $content.Add((New-Object System.Net.Http.StringContent('true')), 'featured')

        $stream = [System.IO.File]::OpenRead($jarPath)
        $fileContent = New-Object System.Net.Http.StreamContent($stream)
        $fileContent.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse('application/java-archive')
        $content.Add($fileContent, 'file', (Split-Path $jarPath -Leaf))

        $response = $client.PostAsync("$ApiBase/version", $content).GetAwaiter().GetResult()
        $body = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        if ($response.IsSuccessStatusCode) {
            $created = $body | ConvertFrom-Json
            Write-Host "    published: https://modrinth.com/project/$($entry.slug)/version/$($created.id)" -ForegroundColor Green
        } else {
            $failures += $entry.module
            Write-Warning "Upload failed ($([int]$response.StatusCode)): $body"
        }
    } finally {
        if ($stream) { $stream.Dispose() }
        $content.Dispose()
        $client.Dispose()
    }
}

if ($failures.Count -gt 0) {
    throw "Failed for: $($failures -join ', ')"
}

if ($DryRun) {
    Write-Host ''
    Write-Host 'Dry run complete. No upload was made.' -ForegroundColor Yellow
}
