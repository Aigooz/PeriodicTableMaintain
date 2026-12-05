$ErrorActionPreference = "Stop"
$generator = Join-Path $PSScriptRoot "..\create-update-manifest.ps1"

$tempRoot = Join-Path ([System.IO.Path]::GetTempPath()) "periodic-update-manifest-$([guid]::NewGuid())"
[System.IO.Directory]::CreateDirectory($tempRoot) | Out-Null

function Assert-Condition {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) {
        throw $Message
    }
}

try {
    $apk = Join-Path $tempRoot "periodic-table-maintain-debug.apk"
    [System.IO.File]::WriteAllBytes($apk, [byte[]](1..32))
    $notes = Join-Path $tempRoot "notes.md"
    [System.IO.File]::WriteAllText($notes, "# Notes", [System.Text.UTF8Encoding]::new($false))
    $output = Join-Path $tempRoot "update.json"

    & $generator `
        -ApkPath $apk `
        -VersionCode 2 `
        -VersionName "1.1.0-debug" `
        -ApplicationId "io.github.periodictable.maintain.debug" `
        -Tag "v1.1.0" `
        -ReleaseNotesPath $notes `
        -OutputPath $output
    Assert-Condition $? "Generator failed."

    $manifest = Get-Content -LiteralPath $output -Raw | ConvertFrom-Json
    $hash = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToUpperInvariant()
    Assert-Condition ($manifest.schemaVersion -eq 1) "Wrong schemaVersion."
    Assert-Condition ($manifest.versionCode -eq 2) "Wrong versionCode."
    Assert-Condition ($manifest.versionName -eq "1.1.0-debug") "Wrong versionName."
    Assert-Condition ($manifest.applicationId -eq "io.github.periodictable.maintain.debug") "Wrong applicationId."
    Assert-Condition ($manifest.apkAssetName -eq "periodic-table-maintain-debug.apk") "Wrong asset name."
    Assert-Condition ($manifest.sha256 -eq $hash) "Wrong SHA-256."
    Assert-Condition ($manifest.apkByteSize -eq 32) "Wrong byte size."
    Assert-Condition ($manifest.tagName -eq "v1.1.0") "Wrong tag."
    Assert-Condition ($manifest.releaseNotes -eq "# Notes") "Wrong release notes."
    Write-Host "PASS update manifest generation" -ForegroundColor Green
} finally {
    if (Test-Path -LiteralPath $tempRoot) {
        Remove-Item -LiteralPath $tempRoot -Recurse -Force
    }
}

Write-Host "PASSED: 1 test" -ForegroundColor Green
exit 0
