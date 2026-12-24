# Publishes the built APK as a GitHub release. Run it after: bash tools/build-wsl.sh test
# Usage: powershell -File tools/release.ps1 [-Repo owner/name]
param([string]$Repo = "simsanderson/ember")
$ErrorActionPreference = "Stop"
$src = Join-Path $PSScriptRoot "..\src"
$ver = (Get-Content (Join-Path $src "VERSION") -Raw).Trim()
if ($ver -notmatch '^\d+\.\d+\.\d+$') { throw "VERSION must look like 4.1.2" }
$apk = Join-Path $src "ember-$ver.apk"
if (-not (Test-Path $apk)) { throw "Build it first: $apk is missing" }

# What changed: the matching entry at the top of Changes.java.
$line = Select-String -Path (Join-Path $src "src\app\ember\launcher\Changes.java") -Pattern ('^\s*\{"' + [regex]::Escape($ver) + '",\s*"(.*)"\},?\s*$') | Select-Object -First 1
if (-not $line) { throw "Changes.java has no entry for $ver" }
$notes = [regex]::Unescape($line.Matches[0].Groups[1].Value)

# Everything that is released must be committed, so the tag matches the source.
Push-Location (Join-Path $PSScriptRoot "..")
try {
    if (git status --porcelain) { throw "There are uncommitted changes. Commit them first" }
    git push origin HEAD
    if ($LASTEXITCODE -ne 0) { throw "git push failed" }
    $hash = (Get-FileHash $apk -Algorithm SHA256).Hash.ToLower()
    $shaFile = Join-Path ([System.IO.Path]::GetTempPath()) "ember-$ver.apk.sha256"
    [System.IO.File]::WriteAllText($shaFile, "$hash  ember-$ver.apk`n")
    $notesFile = Join-Path ([System.IO.Path]::GetTempPath()) "notes.txt"
    [System.IO.File]::WriteAllText($notesFile, $notes)
    gh release create "v$ver" $apk $shaFile $notesFile --repo $Repo --title "Ember $ver" --notes $notes --target (git rev-parse HEAD)
    if ($LASTEXITCODE -ne 0) { throw "gh release failed" }
} finally { Pop-Location }
Write-Host "Published Ember $ver to $Repo"
