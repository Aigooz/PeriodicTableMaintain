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
    [string]$ExpectedAssetName = "periodic-table-maintain-debug.apk",
    [string]$ApplicationId = "io.github.periodictable.maintain.debug",
    [string]$Repository = "Aigooz/PeriodicTableMaintain"
)

$ErrorActionPreference = "Stop"
$root = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..")).Path
$apk = (Resolve-Path -LiteralPath $ApkPath -ErrorAction Stop).Path
$expectedManifestSchemaVersion = 1
$stagingDirectory = Join-Path ([System.IO.Path]::GetTempPath()) (
    "PeriodicTableMaintain-release-" + [guid]::NewGuid().ToString("N")
)
$resolvedTempRoot = [System.IO.Path]::GetFullPath([System.IO.Path]::GetTempPath())
$resolvedStagingDirectory = [System.IO.Path]::GetFullPath($stagingDirectory)
if (-not $resolvedStagingDirectory.StartsWith(
        $resolvedTempRoot,
        [System.StringComparison]::OrdinalIgnoreCase
    ) -or
    -not (Split-Path -Path $resolvedStagingDirectory -Leaf).StartsWith(
        "PeriodicTableMaintain-release-",
        [System.StringComparison]::Ordinal
    )
) {
    throw "Refusing to use an unsafe release staging directory."
}

try {
    [System.IO.Directory]::CreateDirectory($stagingDirectory) | Out-Null
    $stagedApk = Join-Path $stagingDirectory $ExpectedAssetName
    [System.IO.File]::Copy($apk, $stagedApk, $false)
    $stagedApkHash = (Get-FileHash -LiteralPath $stagedApk -Algorithm SHA256).Hash
    $sourceApkHash = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash
    if ($stagedApkHash -ne $sourceApkHash) {
        throw "APK changed while it was being staged."
    }

    & (Join-Path $PSScriptRoot "verify-release.ps1") `
        -ApkPath $stagedApk `
        -Mode Debug `
        -ExpectedPackage $ApplicationId `
        -ExpectedSignerSha256 $ExpectedSignerSha256 `
        -ExpectedVersionCode $VersionCode `
        -ExpectedVersionName $VersionName
    if (-not $?) {
        throw "Release verification failed."
    }

    $manifestPath = Join-Path $stagingDirectory "update.json"
    & (Join-Path $PSScriptRoot "create-update-manifest.ps1") `
        -ApkPath $stagedApk `
        -VersionCode $VersionCode `
        -VersionName $VersionName `
        -ApplicationId $ApplicationId `
        -Tag $Tag `
        -ReleaseNotesPath $ReleaseNotesPath `
        -OutputPath $manifestPath
    if (-not $?) {
        throw "Update manifest generation failed."
    }

    $manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
    if ($manifest.schemaVersion -ne $expectedManifestSchemaVersion -or
        $manifest.versionCode -ne $VersionCode -or
        $manifest.versionName -cne $VersionName -or
        $manifest.applicationId -cne $ApplicationId -or
        $manifest.apkAssetName -cne $ExpectedAssetName -or
        $manifest.sha256 -cne $stagedApkHash -or
        $manifest.apkByteSize -ne (Get-Item -LiteralPath $stagedApk).Length -or
        $manifest.tagName -cne $Tag
    ) {
        throw "Generated update manifest does not match the required release contract."
    }

    $releases = gh release list --repo $Repository --limit 100 --json tagName | ConvertFrom-Json
    if (@($releases | Where-Object { $_.tagName -eq $Tag }).Count -gt 0) {
        throw "GitHub release already exists: $Tag"
    }

    & gh release create $Tag $stagedApk $manifestPath `
        --repo $Repository `
        --title "$Tag" `
        --notes-file $ReleaseNotesPath `
        --latest
    if ($LASTEXITCODE -ne 0) {
        throw "gh release create failed."
    }

    $published = gh release view $Tag --repo $Repository `
        --json assets,isDraft,isPrerelease | ConvertFrom-Json
    $publishedAssetNames = @($published.assets | ForEach-Object { $_.name } | Sort-Object)
    $expectedAssetNames = @(@($ExpectedAssetName, "update.json") | Sort-Object)
    $latestTag = gh api "/repos/$Repository/releases/latest" --jq ".tag_name"
    if (($publishedAssetNames -join "|") -ne ($expectedAssetNames -join "|") -or
        $latestTag -ne $Tag -or
        $published.isDraft -or
        $published.isPrerelease
    ) {
        throw "Published release did not match the required latest asset contract."
    }
    $publishedAssets = @{}
    $published.assets | ForEach-Object { $publishedAssets[$_.name] = $_ }
    $manifestHash = (Get-FileHash -LiteralPath $manifestPath -Algorithm SHA256).Hash
    if ($publishedAssets[$ExpectedAssetName].size -ne $manifest.apkByteSize -or
        $publishedAssets[$ExpectedAssetName].digest -ne
            "sha256:$($stagedApkHash.ToLowerInvariant())" -or
        $publishedAssets["update.json"].size -ne (Get-Item -LiteralPath $manifestPath).Length -or
        $publishedAssets["update.json"].digest -ne
            "sha256:$($manifestHash.ToLowerInvariant())"
    ) {
        throw "Published release assets did not match the staged sizes and SHA-256 values."
    }

    Write-Host "Published GitHub release: https://github.com/$Repository/releases/tag/$Tag"
} finally {
    if (Test-Path -LiteralPath $stagingDirectory) {
        Remove-Item -LiteralPath $stagingDirectory -Recurse -Force
    }
}
