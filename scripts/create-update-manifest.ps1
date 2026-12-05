param(
    [Parameter(Mandatory = $true)]
    [string]$ApkPath,
    [Parameter(Mandatory = $true)]
    [int]$VersionCode,
    [Parameter(Mandatory = $true)]
    [string]$VersionName,
    [string]$ApplicationId = "io.github.periodictable.maintain.debug",
    [string]$Tag = "v$VersionName",
    [string]$ReleaseNotesPath,
    [string]$OutputPath = "dist/update.json"
)

$ErrorActionPreference = "Stop"

if ($VersionCode -lt 1) {
    throw "VersionCode must be at least 1."
}
if ([string]::IsNullOrWhiteSpace($VersionName)) {
    throw "VersionName must not be empty."
}
if ([string]::IsNullOrWhiteSpace($Tag)) {
    throw "Tag must not be empty."
}

$apk = (Resolve-Path -LiteralPath $ApkPath -ErrorAction Stop).Path
if (-not (Test-Path -LiteralPath $apk -PathType Leaf)) {
    throw "APK path is not a file: $ApkPath"
}
$assetName = Split-Path -Path $apk -Leaf
$releaseNotes = ""
if (-not [string]::IsNullOrWhiteSpace($ReleaseNotesPath)) {
    $notes = (Resolve-Path -LiteralPath $ReleaseNotesPath -ErrorAction Stop).Path
    $releaseNotes = [System.IO.File]::ReadAllText($notes)
}

$file = Get-Item -LiteralPath $apk
$manifest = [ordered]@{
    schemaVersion = 1
    versionCode = $VersionCode
    versionName = $VersionName
    applicationId = $ApplicationId
    apkAssetName = $assetName
    sha256 = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToUpperInvariant()
    apkByteSize = [long]$file.Length
    releaseNotes = $releaseNotes
    tagName = $Tag
}
$json = $manifest | ConvertTo-Json -Depth 4
$output = if ([System.IO.Path]::IsPathRooted($OutputPath)) {
    [System.IO.Path]::GetFullPath($OutputPath)
} else {
    [System.IO.Path]::GetFullPath((Join-Path (Get-Location) $OutputPath))
}
$outputDirectory = Split-Path -Path $output -Parent
if (-not [System.IO.Directory]::Exists($outputDirectory)) {
    [System.IO.Directory]::CreateDirectory($outputDirectory) | Out-Null
}
[System.IO.File]::WriteAllText(
    $output,
    $json + [Environment]::NewLine,
    [System.Text.UTF8Encoding]::new($false)
)

Write-Host "Created update manifest: $output"
Write-Host "Asset: $assetName"
Write-Host "Version: $VersionCode / $VersionName"
Write-Host "Size: $($manifest.apkByteSize) bytes"
Write-Host "SHA-256: $($manifest.sha256)"
