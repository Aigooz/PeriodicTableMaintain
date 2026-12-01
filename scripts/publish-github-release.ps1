param(
    [Parameter(Mandatory = $true)]
    [string]$Tag,
    [Parameter(Mandatory = $true)]
    [int]$VersionCode,
    [Parameter(Mandatory = $true)]
    [string]$VersionName,
    [Parameter(Mandatory = $true)]
    [string]$ApkPath,
    [Parameter(Mandatory = $true)]
    [string]$ReleaseNotesPath,
    [Parameter(Mandatory = $true)]
    [string]$ExpectedSignerSha256,
    [string]$ApplicationId = "io.github.periodictable.maintain.debug",
    [string]$Repository = "Aigooz/PeriodicTableMaintain"
)

$ErrorActionPreference = "Stop"
$root = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..")).Path
$apk = (Resolve-Path -LiteralPath $ApkPath -ErrorAction Stop).Path
$manifestPath = Join-Path $root "dist/update.json"

& (Join-Path $PSScriptRoot "verify-release.ps1") `
    -ApkPath $apk `
    -Mode Debug `
    -ExpectedPackage $ApplicationId `
    -ExpectedSignerSha256 $ExpectedSignerSha256 `
    -ExpectedVersionCode $VersionCode `
    -ExpectedVersionName $VersionName
if (-not $?) {
    throw "Release verification failed."
}

& (Join-Path $PSScriptRoot "create-update-manifest.ps1") `
    -ApkPath $apk `
    -VersionCode $VersionCode `
    -VersionName $VersionName `
    -ApplicationId $ApplicationId `
    -Tag $Tag `
    -ReleaseNotesPath $ReleaseNotesPath `
    -OutputPath $manifestPath
if (-not $?) {
    throw "Update manifest generation failed."
}

$releases = gh release list --repo $Repository --limit 100 --json tagName | ConvertFrom-Json
if (@($releases | Where-Object { $_.tagName -eq $Tag }).Count -gt 0) {
    throw "GitHub release already exists: $Tag"
}

& gh release create $Tag $apk $manifestPath `
    --repo $Repository `
    --title "$Tag" `
    --notes-file $ReleaseNotesPath `
    --latest
if ($LASTEXITCODE -ne 0) {
    throw "gh release create failed."
}

Write-Host "Published GitHub release: https://github.com/$Repository/releases/tag/$Tag"
