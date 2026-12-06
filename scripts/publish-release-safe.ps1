<#
.SYNOPSIS
Publishes a verified GitHub Release with explicit commit, tag, identity, and mirror policy checks.

.DESCRIPTION
This is the hardened release path. It always rejects a dirty worktree, including
during -DryRun; validates that the release tag points at HEAD; derives expected
app identity and version metadata from app/build.gradle.kts; verifies the APK
with verify-release.ps1; generates and validates update.json; and creates a
draft release before publishing it.

GitHub is always the canonical source. A non-GitHub HTTPS mirror is optional and
requires an explicitly supplied exact host. Mirror credentials, query strings,
and fragments are rejected because release metadata is public.

.EXAMPLE
.\scripts\publish-release-safe.ps1 `
  -Tag v2.1.0 `
  -VersionCode 5 `
  -VersionName 2.1.0-debug `
  -Mode Debug `
  -ApkPath .\dist\periodic-table-maintain-debug.apk `
  -ReleaseNotesPath .\release-notes\v2.1.0.md `
  -ExpectedSignerSha256 <certificate-sha256> `
  -DryRun

.EXAMPLE
.\scripts\publish-release-safe.ps1 `
  -Tag v2.1.0 `
  -VersionCode 5 `
  -VersionName 2.1.0 `
  -Mode Release `
  -ApkPath .\dist\periodic-table-maintain.apk `
  -ReleaseNotesPath .\release-notes\v2.1.0.md `
  -ExpectedSignerSha256 <release-certificate-sha256> `
  -MirrorUrl $env:PERIODIC_TABLE_MIRROR_URL `
  -TrustedMirrorHost $env:PERIODIC_TABLE_MIRROR_HOST
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$Tag,

    [Parameter(Mandatory = $true)]
    [ValidateRange(1, [int]::MaxValue)]
    [int]$VersionCode,

    [Parameter(Mandatory = $true)]
    [string]$VersionName,

    [Parameter(Mandatory = $true)]
    [string]$ApkPath,

    [Parameter(Mandatory = $true)]
    [string]$ReleaseNotesPath,

    [ValidateSet("Debug", "Release")]
    [string]$Mode = "Debug",

    [string]$ApplicationId,
    [string]$ExpectedAssetName,

    [string]$ExpectedSignerSha256,

    [string]$BuildGradlePath = "app/build.gradle.kts",

    [string]$MirrorUrl,
    [string]$TrustedMirrorHost,

    [string]$Repository = "Aigooz/PeriodicTableMaintain",

    [switch]$DryRun,

    [ValidateRange(1, 10)]
    [int]$LookupAttempts = 5,

    [ValidateRange(0, 30)]
    [int]$LookupDelaySeconds = 2
)

$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

$script:ReleaseRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..")).Path
$script:Utf8NoBom = [System.Text.UTF8Encoding]::new($false)
$expectedManifestSchemaVersion = 1

function Assert-Condition {
    param(
        [bool]$Condition,
        [string]$Message
    )
    if (-not $Condition) {
        throw $Message
    }
}

function Resolve-InputPath {
    param(
        [string]$Path,
        [string]$BaseDirectory
    )
    Assert-Condition (-not [string]::IsNullOrWhiteSpace($Path)) "Path must not be empty."
    $candidate = if ([System.IO.Path]::IsPathRooted($Path)) {
        $Path
    } else {
        Join-Path $BaseDirectory $Path
    }
    return [System.IO.Path]::GetFullPath($candidate)
}

function Invoke-GitText {
    param(
        [string[]]$Arguments,
        [string]$Description
    )
    $output = @(& git -C $script:ReleaseRoot @Arguments 2>&1)
    $exitCode = $LASTEXITCODE
    $text = (@($output | ForEach-Object { $_.ToString() }) -join "`n").Trim()
    if ($exitCode -ne 0) {
        throw "$Description failed.`n$text"
    }
    return $text
}

function Get-GradleBlock {
    param(
        [string]$Text,
        [string]$BlockName
    )
    $lines = $Text -split "\r?\n"
    $startPattern = "^\s*$([regex]::Escape($BlockName))\s*\{\s*$"
    $startIndex = -1
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match $startPattern) {
            $startIndex = $i
            break
        }
    }
    Assert-Condition ($startIndex -ge 0) "app/build.gradle.kts is missing the $BlockName block."

    $indent = [regex]::Match($lines[$startIndex], "^[ \t]*").Value
    $endPattern = "^$([regex]::Escape($indent))\}[ \t]*$"
    for ($i = $startIndex + 1; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match $endPattern) {
            return (($lines[($startIndex + 1)..($i - 1)]) -join "`n")
        }
    }
    throw "app/build.gradle.kts has an unterminated $BlockName block."
}

function Get-RegExValue {
    param(
        [string]$Text,
        [string]$Pattern,
        [string]$Description,
        [switch]$Optional
    )
    $match = [regex]::Match(
        $Text,
        $Pattern,
        [System.Text.RegularExpressions.RegexOptions]::IgnoreCase
    )
    if (-not $match.Success) {
        if ($Optional) {
            return ""
        }
        throw "Could not read $Description from app/build.gradle.kts."
    }
    return $match.Groups["value"].Value
}

function Get-BuildReleaseMetadata {
    $gradlePath = Resolve-InputPath -Path $BuildGradlePath -BaseDirectory $script:ReleaseRoot
    Assert-Condition (Test-Path -LiteralPath $gradlePath -PathType Leaf) `
        "Build metadata file was not found: $gradlePath"
    $gradleText = [System.IO.File]::ReadAllText($gradlePath)
    $defaultConfig = Get-GradleBlock -Text $gradleText -BlockName "defaultConfig"
    $debugBlock = Get-GradleBlock -Text $gradleText -BlockName "debug"

    $buildVersionCode = [int](Get-RegExValue `
        -Text $defaultConfig `
        -Pattern "(?m)^[ \t]*versionCode[ \t]*=[ \t]*(?<value>\d+)[ \t]*$" `
        -Description "defaultConfig.versionCode")
    $baseVersionName = Get-RegExValue `
        -Text $defaultConfig `
        -Pattern "(?m)^[ \t]*versionName[ \t]*=[ \t]*`"(?<value>[^`"]+)`"[ \t]*$" `
        -Description "defaultConfig.versionName"
    $baseApplicationId = Get-RegExValue `
        -Text $defaultConfig `
        -Pattern "(?m)^[ \t]*applicationId[ \t]*=[ \t]*`"(?<value>[^`"]+)`"[ \t]*$" `
        -Description "defaultConfig.applicationId"
    $baseAssetName = Get-RegExValue `
        -Text $defaultConfig `
        -Pattern '(?s)buildConfigField\(\s*"String"\s*,\s*"UPDATE_APK_ASSET_NAME"\s*,\s*"\\"(?<value>[^"\\]+)\\""\s*,?\s*\)' `
        -Description "defaultConfig UPDATE_APK_ASSET_NAME"

    $applicationIdSuffix = Get-RegExValue `
        -Text $debugBlock `
        -Pattern "(?m)^[ \t]*applicationIdSuffix[ \t]*=[ \t]*`"(?<value>[^`"]+)`"[ \t]*$" `
        -Description "debug.applicationIdSuffix" `
        -Optional
    $versionNameSuffix = Get-RegExValue `
        -Text $debugBlock `
        -Pattern "(?m)^[ \t]*versionNameSuffix[ \t]*=[ \t]*`"(?<value>[^`"]+)`"[ \t]*$" `
        -Description "debug.versionNameSuffix" `
        -Optional
    $debugAssetName = Get-RegExValue `
        -Text $debugBlock `
        -Pattern '(?s)buildConfigField\(\s*"String"\s*,\s*"UPDATE_APK_ASSET_NAME"\s*,\s*"\\"(?<value>[^"\\]+)\\""\s*,?\s*\)' `
        -Description "debug UPDATE_APK_ASSET_NAME"

    $effectiveApplicationId = if ($Mode -eq "Debug") {
        $baseApplicationId + $applicationIdSuffix
    } else {
        $baseApplicationId
    }
    $effectiveVersionName = if ($Mode -eq "Debug") {
        $baseVersionName + $versionNameSuffix
    } else {
        $baseVersionName
    }
    $effectiveAssetName = if ($Mode -eq "Debug") {
        $debugAssetName
    } else {
        $baseAssetName
    }

    Assert-Condition ($buildVersionCode -eq $VersionCode) `
        "VersionCode $VersionCode does not match app/build.gradle.kts ($buildVersionCode)."
    Assert-Condition ($VersionName -ceq $effectiveVersionName) `
        "VersionName '$VersionName' does not match $Mode build metadata ('$effectiveVersionName')."
    if (-not [string]::IsNullOrWhiteSpace($ApplicationId)) {
        Assert-Condition ($ApplicationId -ceq $effectiveApplicationId) `
            "ApplicationId '$ApplicationId' does not match $Mode build metadata ('$effectiveApplicationId')."
    }
    if (-not [string]::IsNullOrWhiteSpace($ExpectedAssetName)) {
        Assert-Condition ($ExpectedAssetName -ceq $effectiveAssetName) `
            "Asset name '$ExpectedAssetName' does not match $Mode build metadata ('$effectiveAssetName')."
    }

    if ($Mode -eq "Debug") {
        Assert-Condition ($effectiveApplicationId -match "\.debug$") `
            "Debug releases must use a .debug applicationId."
        Assert-Condition ($effectiveVersionName -match "-debug$") `
            "Debug releases must use a -debug versionName suffix."
        Assert-Condition ($effectiveAssetName -match "(?i)debug") `
            "Debug releases must use a debug APK asset name."
    } else {
        Assert-Condition ($effectiveApplicationId -notmatch "\.debug$") `
            "Release mode refuses a .debug applicationId."
        Assert-Condition ($effectiveVersionName -notmatch "-debug$") `
            "Release mode refuses a -debug versionName."
        Assert-Condition ($effectiveAssetName -notmatch "(?i)debug") `
            "Release mode refuses a debug APK asset name."
    }

    $tagVersionName = if ($Mode -eq "Debug") {
        $effectiveVersionName.Substring(0, $effectiveVersionName.Length - $versionNameSuffix.Length)
    } else {
        $effectiveVersionName
    }
    $expectedTag = "v$tagVersionName"
    Assert-Condition ($Tag -ceq $expectedTag) `
        "Tag '$Tag' is not bound to release version '$expectedTag'."
    Assert-Condition ($Tag -match "^v[0-9A-Za-z][0-9A-Za-z._+-]*$") `
        "Tag contains unsupported characters: $Tag"
    Assert-Condition ($effectiveApplicationId -match "^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$") `
        "Invalid applicationId: $effectiveApplicationId"
    Assert-Condition ($effectiveVersionName -match "^[0-9A-Za-z][0-9A-Za-z._+-]*$") `
        "Invalid versionName: $effectiveVersionName"
    Assert-Condition ($effectiveAssetName -match "^[0-9A-Za-z][0-9A-Za-z._-]*\.apk$") `
        "Invalid APK asset name: $effectiveAssetName"

    return [pscustomobject]@{
        ApplicationId = $effectiveApplicationId
        VersionName = $effectiveVersionName
        AssetName = $effectiveAssetName
        Tag = $expectedTag
    }
}

function Resolve-MirrorPolicy {
    if ([string]::IsNullOrWhiteSpace($MirrorUrl)) {
        Assert-Condition ([string]::IsNullOrWhiteSpace($TrustedMirrorHost)) `
            "TrustedMirrorHost was supplied without MirrorUrl."
        return $null
    }
    Assert-Condition (-not [string]::IsNullOrWhiteSpace($TrustedMirrorHost)) `
        "MirrorUrl requires an explicit exact TrustedMirrorHost."

    $uri = $null
    if (-not [System.Uri]::TryCreate($MirrorUrl, [System.UriKind]::Absolute, [ref]$uri)) {
        throw "MirrorUrl is not a valid absolute URI."
    }
    Assert-Condition ($uri.Scheme -ieq "https") "MirrorUrl must use HTTPS."
    Assert-Condition ([string]::IsNullOrWhiteSpace($uri.UserInfo)) `
        "MirrorUrl must not contain user credentials."
    Assert-Condition ([string]::IsNullOrWhiteSpace($uri.Query)) `
        "MirrorUrl must not contain a query string or embedded token."
    Assert-Condition ([string]::IsNullOrWhiteSpace($uri.Fragment)) `
        "MirrorUrl must not contain a fragment."
    Assert-Condition ($uri.Port -eq -1 -or $uri.Port -eq 443) `
        "MirrorUrl must use the default HTTPS port."

    $mirrorHost = $uri.IdnHost.TrimEnd(".").ToLowerInvariant()
    $trustedHost = $TrustedMirrorHost.Trim().TrimEnd(".").ToLowerInvariant()
    Assert-Condition ($mirrorHost -match "^(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$") `
        "MirrorUrl host is not a valid public DNS name."
    Assert-Condition ($trustedHost -ceq $mirrorHost) `
        "MirrorUrl host '$mirrorHost' is not explicitly trusted ('$trustedHost')."
    Assert-Condition ($trustedHost -notin @(
            "github.com",
            "api.github.com",
            "release-assets.githubusercontent.com",
            "objects.githubusercontent.com",
            "github-releases.githubusercontent.com"
        )) `
        "The optional fallback mirror must be a non-GitHub HTTPS host."

    return [pscustomobject]@{
        Url = $uri.AbsoluteUri
        Host = $mirrorHost
    }
}

function Invoke-GhCapture {
    param([string[]]$Arguments)
    $output = @(& gh @Arguments 2>&1)
    $exitCode = $LASTEXITCODE
    $text = (@($output | ForEach-Object { $_.ToString() }) -join "`n").Trim()
    return [pscustomobject]@{
        ExitCode = $exitCode
        Text = $text
    }
}

function Invoke-GhRead {
    param(
        [string[]]$Arguments,
        [string]$Description,
        [switch]$NotFoundAsNull
    )
    $lastDetail = ""
    for ($attempt = 1; $attempt -le $LookupAttempts; $attempt++) {
        $result = Invoke-GhCapture -Arguments $Arguments
        if ($result.ExitCode -eq 0) {
            return $result.Text
        }
        $lastDetail = $result.Text
        if ($NotFoundAsNull -and
            $lastDetail -match "(?i)(HTTP 404|Not Found|release not found)") {
            return $null
        }
        if ($attempt -lt $LookupAttempts -and $LookupDelaySeconds -gt 0) {
            Start-Sleep -Seconds $LookupDelaySeconds
        }
    }
    throw "$Description failed after $LookupAttempts attempt(s).`n$lastDetail"
}

function Assert-RemoteTagBinding {
    $remoteCommit = (Invoke-GhRead `
        -Arguments @("api", "/repos/$Repository/commits/$Tag", "--jq", ".sha") `
        -Description "Remote tag lookup").Trim()
    Assert-Condition ($remoteCommit -ieq $headCommit) `
        "Remote tag '$Tag' points to $remoteCommit, not HEAD $headCommit."
}

function Get-ReleaseAssetErrors {
    param(
        [object]$Release,
        [bool]$ExpectedDraft
    )
    $errors = [System.Collections.Generic.List[string]]::new()
    if ($Release.tagName -cne $Tag) {
        $errors.Add("tagName is '$($Release.tagName)'.")
    }
    if ([bool]$Release.isDraft -ne $ExpectedDraft) {
        $errors.Add("isDraft is '$($Release.isDraft)'.")
    }
    if ([bool]$Release.isPrerelease) {
        $errors.Add("isPrerelease is true.")
    }

    $expectedAssets = @(
        [pscustomobject]@{
            Name = $resolvedMetadata.AssetName
            Size = $apkSize
            Digest = "sha256:$($apkHash.ToLowerInvariant())"
        },
        [pscustomobject]@{
            Name = "update.json"
            Size = $manifestSize
            Digest = "sha256:$($manifestHash.ToLowerInvariant())"
        }
    )
    $actualAssets = @($Release.assets)
    if ($actualAssets.Count -ne $expectedAssets.Count) {
        $errors.Add("asset count is $($actualAssets.Count).")
        return $errors.ToArray()
    }

    $assetsByName = @{}
    foreach ($asset in $actualAssets) {
        if ($assetsByName.ContainsKey($asset.name)) {
            $errors.Add("duplicate asset '$($asset.name)'.")
            continue
        }
        $assetsByName[$asset.name] = $asset
    }
    foreach ($expected in $expectedAssets) {
        if (-not $assetsByName.ContainsKey($expected.Name)) {
            $errors.Add("missing asset '$($expected.Name)'.")
            continue
        }
        $asset = $assetsByName[$expected.Name]
        if ([long]$asset.size -ne [long]$expected.Size) {
            $errors.Add(
                "asset '$($expected.Name)' size is $($asset.size), expected $($expected.Size)."
            )
        }
        $digestProperty = $asset.PSObject.Properties["digest"]
        $digest = if ($null -eq $digestProperty) { "" } else { [string]$digestProperty.Value }
        if ($digest -ine $expected.Digest) {
            $errors.Add(
                "asset '$($expected.Name)' digest is '$digest', expected '$($expected.Digest)'."
            )
        }
    }
    return $errors.ToArray()
}

function Wait-ReleaseContract {
    param([bool]$ExpectedDraft)
    $lastDetail = ""
    for ($attempt = 1; $attempt -le $LookupAttempts; $attempt++) {
        $capture = Invoke-GhCapture -Arguments @(
            "release",
            "view",
            $Tag,
            "--repo",
            $Repository,
            "--json",
            "tagName,isDraft,isPrerelease,assets"
        )
        if ($capture.ExitCode -eq 0) {
            try {
                $release = $capture.Text | ConvertFrom-Json
                $errors = @(Get-ReleaseAssetErrors `
                    -Release $release `
                    -ExpectedDraft $ExpectedDraft)
                if ($errors.Count -eq 0) {
                    return $release
                }
                $lastDetail = $errors -join " "
            } catch {
                $lastDetail = $_.Exception.Message
            }
        } else {
            $lastDetail = $capture.Text
        }
        if ($attempt -lt $LookupAttempts -and $LookupDelaySeconds -gt 0) {
            Start-Sleep -Seconds $LookupDelaySeconds
        }
    }
    throw (
        "Release '$Tag' did not satisfy the asset contract after $LookupAttempts attempt(s). " +
        "$lastDetail"
    )
}

function Format-Arguments {
    param([string[]]$Arguments)
    return (@($Arguments | ForEach-Object {
        if ($_ -match "[\s']") {
            "'" + $_.Replace("'", "''") + "'"
        } else {
            $_
        }
    }) -join " ")
}

$gradleFullPath = Resolve-InputPath -Path $BuildGradlePath -BaseDirectory $script:ReleaseRoot
$apkFullPath = Resolve-InputPath -Path $ApkPath -BaseDirectory (Get-Location).Path
$releaseNotesFullPath = Resolve-InputPath `
    -Path $ReleaseNotesPath `
    -BaseDirectory (Get-Location).Path

Assert-Condition ($Repository -match "^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$") `
    "Repository must use the OWNER/REPO form."
Assert-Condition (Test-Path -LiteralPath $apkFullPath -PathType Leaf) `
    "APK was not found: $apkFullPath"
Assert-Condition (Test-Path -LiteralPath $releaseNotesFullPath -PathType Leaf) `
    "Release notes were not found: $releaseNotesFullPath"
Assert-Condition ((Get-Item -LiteralPath $releaseNotesFullPath).Length -gt 0) `
    "Release notes must not be empty."

$cleanStatus = Invoke-GitText `
    -Arguments @("status", "--porcelain=v1", "--untracked-files=normal") `
    -Description "Git clean-tree check"
Assert-Condition ([string]::IsNullOrWhiteSpace($cleanStatus)) `
    "Release requires a clean worktree.`n$cleanStatus"

$null = Invoke-GitText `
    -Arguments @("check-ref-format", "refs/tags/$Tag") `
    -Description "Git tag format check"
$tagRef = Invoke-GitText `
    -Arguments @("rev-parse", "--verify", "refs/tags/$Tag") `
    -Description "Local tag lookup"
$tagCommit = Invoke-GitText `
    -Arguments @("rev-parse", "--verify", "$Tag^{commit}") `
    -Description "Local tag peel"
$headCommit = Invoke-GitText -Arguments @("rev-parse", "HEAD") -Description "HEAD lookup"
Assert-Condition ($tagCommit -ieq $headCommit) `
    "Local tag '$Tag' points to $tagCommit, not HEAD $headCommit."

$resolvedMetadata = Get-BuildReleaseMetadata
Assert-Condition ([string]::IsNullOrWhiteSpace($ExpectedSignerSha256) -eq $false) `
    "$Mode publishing requires an explicit ExpectedSignerSha256."
$normalizedSigner = $ExpectedSignerSha256.Replace(":", "").Trim().ToUpperInvariant()
Assert-Condition ($normalizedSigner -match "^[0-9A-F]{64}$") `
    "ExpectedSignerSha256 must contain exactly 64 hexadecimal characters."

$resolvedMirror = Resolve-MirrorPolicy
$canonicalReleaseUrl = "https://github.com/$Repository/releases/tag/$Tag"
$canonicalApkUrl =
    "https://github.com/$Repository/releases/download/$Tag/$($resolvedMetadata.AssetName)"
$canonicalPageUri = $null
Assert-Condition ([System.Uri]::TryCreate(
        $canonicalReleaseUrl,
        [System.UriKind]::Absolute,
        [ref]$canonicalPageUri
    )) "Canonical GitHub Release URL is invalid."
$canonicalApkUri = $null
Assert-Condition ([System.Uri]::TryCreate(
        $canonicalApkUrl,
        [System.UriKind]::Absolute,
        [ref]$canonicalApkUri
    )) "Canonical GitHub APK URL is invalid."

$sourceNotes = [System.IO.File]::ReadAllText($releaseNotesFullPath)
$sourceNotesHash = (Get-FileHash `
    -LiteralPath $releaseNotesFullPath `
    -Algorithm SHA256).Hash
$sourceApkHash = (Get-FileHash -LiteralPath $apkFullPath -Algorithm SHA256).Hash
$sourceApkSize = [long](Get-Item -LiteralPath $apkFullPath).Length

$notesBuilder = [System.Text.StringBuilder]::new($sourceNotes)
if (-not $sourceNotes.EndsWith("`n")) {
    $null = $notesBuilder.Append([Environment]::NewLine)
}
$null = $notesBuilder.Append([Environment]::NewLine)
$null = $notesBuilder.AppendLine("## 下载与校验")
$null = $notesBuilder.AppendLine()
$null = $notesBuilder.AppendLine("- GitHub 官方发布页（canonical）：<$canonicalReleaseUrl>")
$null = $notesBuilder.AppendLine("- GitHub APK 资产：<$canonicalApkUrl>")
$null = $notesBuilder.AppendLine("- 版本：``$($resolvedMetadata.VersionName)`` / versionCode ``$VersionCode``")
$null = $notesBuilder.AppendLine("- Git 提交：``$headCommit``")
$null = $notesBuilder.AppendLine("- APK SHA-256：``$sourceApkHash``")
$null = $notesBuilder.AppendLine("- APK 大小：``$sourceApkSize`` bytes")
if ($null -ne $resolvedMirror) {
    $null = $notesBuilder.AppendLine(
        "- 中国大陆 HTTPS 镜像（运营者提供，非 GitHub 官方）：<$($resolvedMirror.Url)>"
    )
    $null = $notesBuilder.AppendLine(
        "- 镜像主机：``$($resolvedMirror.Host)``。发布脚本只执行 URL 和主机策略校验，不托管或探测镜像内容。"
    )
} else {
    $null = $notesBuilder.AppendLine(
        "- 中国大陆镜像：未配置。GitHub Release 仍是唯一官方下载源。"
    )
}
$effectiveNotes = $notesBuilder.ToString()

$stagingDirectory = Join-Path ([System.IO.Path]::GetTempPath()) (
    "PeriodicTableMaintain-safe-release-" + [guid]::NewGuid().ToString("N")
)
$resolvedTempRoot = [System.IO.Path]::GetFullPath([System.IO.Path]::GetTempPath())
$resolvedStagingDirectory = [System.IO.Path]::GetFullPath($stagingDirectory)
$safeStagingPrefix = "PeriodicTableMaintain-safe-release-"
Assert-Condition (
    $resolvedStagingDirectory.StartsWith(
        $resolvedTempRoot,
        [System.StringComparison]::OrdinalIgnoreCase
    ) -and
    (Split-Path -Path $resolvedStagingDirectory -Leaf).StartsWith(
        $safeStagingPrefix,
        [System.StringComparison]::Ordinal
    )
) "Refusing to use an unsafe release staging directory."

try {
    if (-not $DryRun) {
        Assert-Condition ($null -ne (Get-Command gh -ErrorAction SilentlyContinue)) `
            "GitHub CLI (gh) is required for publishing."
        Assert-RemoteTagBinding
        $existingRelease = Invoke-GhRead `
            -Arguments @("api", "/repos/$Repository/releases/tags/$Tag") `
            -Description "Existing release lookup" `
            -NotFoundAsNull
        Assert-Condition ($null -eq $existingRelease) `
            "GitHub release already exists for tag '$Tag'."
    }

    [System.IO.Directory]::CreateDirectory($stagingDirectory) | Out-Null
    $stagedApk = Join-Path $stagingDirectory $resolvedMetadata.AssetName
    $effectiveNotesPath = Join-Path $stagingDirectory "release-notes.md"
    $manifestPath = Join-Path $stagingDirectory "update.json"

    [System.IO.File]::Copy($apkFullPath, $stagedApk, $false)
    $stagedApkHash = (Get-FileHash -LiteralPath $stagedApk -Algorithm SHA256).Hash
    $stagedApkSize = [long](Get-Item -LiteralPath $stagedApk).Length
    $afterCopyHash = (Get-FileHash -LiteralPath $apkFullPath -Algorithm SHA256).Hash
    $afterCopySize = [long](Get-Item -LiteralPath $apkFullPath).Length
    Assert-Condition (
        $sourceApkHash -ceq $stagedApkHash -and
        $sourceApkHash -ceq $afterCopyHash -and
        $sourceApkSize -eq $stagedApkSize -and
        $sourceApkSize -eq $afterCopySize
    ) "APK changed while it was being staged."
    $apkHash = $stagedApkHash
    $apkSize = $stagedApkSize

    & (Join-Path $PSScriptRoot "verify-release.ps1") `
        -ApkPath $stagedApk `
        -Mode $Mode `
        -ExpectedPackage $resolvedMetadata.ApplicationId `
        -ExpectedSignerSha256 $normalizedSigner `
        -ExpectedVersionCode $VersionCode `
        -ExpectedVersionName $resolvedMetadata.VersionName
    Assert-Condition ($?) "APK verification failed."

    [System.IO.File]::WriteAllText(
        $effectiveNotesPath,
        $effectiveNotes,
        $script:Utf8NoBom
    )
    & (Join-Path $PSScriptRoot "create-update-manifest.ps1") `
        -ApkPath $stagedApk `
        -VersionCode $VersionCode `
        -VersionName $resolvedMetadata.VersionName `
        -ApplicationId $resolvedMetadata.ApplicationId `
        -Tag $Tag `
        -ReleaseNotesPath $effectiveNotesPath `
        -OutputPath $manifestPath
    Assert-Condition ($?) "Update manifest generation failed."

    $manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
    $manifest | Add-Member `
        -NotePropertyName "releaseMode" `
        -NotePropertyValue $Mode `
        -Force
    $manifest | Add-Member `
        -NotePropertyName "releaseCommit" `
        -NotePropertyValue $headCommit `
        -Force
    $manifest | Add-Member `
        -NotePropertyName "canonicalReleaseUrl" `
        -NotePropertyValue $canonicalReleaseUrl `
        -Force
    $manifest | Add-Member `
        -NotePropertyName "canonicalApkUrl" `
        -NotePropertyValue $canonicalApkUrl `
        -Force
    if ($null -ne $resolvedMirror) {
        $manifest | Add-Member `
            -NotePropertyName "downloadMirrorUrl" `
            -NotePropertyValue $resolvedMirror.Url `
            -Force
        $manifest | Add-Member `
            -NotePropertyName "downloadMirrorHost" `
            -NotePropertyValue $resolvedMirror.Host `
            -Force
    }
    $manifestJson = $manifest | ConvertTo-Json -Depth 6
    [System.IO.File]::WriteAllText(
        $manifestPath,
        $manifestJson + [Environment]::NewLine,
        $script:Utf8NoBom
    )

    $manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
    Assert-Condition ($manifest.schemaVersion -eq $expectedManifestSchemaVersion) `
        "Generated manifest has the wrong schemaVersion."
    Assert-Condition ($manifest.versionCode -eq $VersionCode) `
        "Generated manifest has the wrong versionCode."
    Assert-Condition ($manifest.versionName -ceq $resolvedMetadata.VersionName) `
        "Generated manifest has the wrong versionName."
    Assert-Condition ($manifest.applicationId -ceq $resolvedMetadata.ApplicationId) `
        "Generated manifest has the wrong applicationId."
    Assert-Condition ($manifest.apkAssetName -ceq $resolvedMetadata.AssetName) `
        "Generated manifest has the wrong APK asset name."
    Assert-Condition ($manifest.sha256 -ceq $apkHash) `
        "Generated manifest has the wrong APK SHA-256."
    Assert-Condition ([long]$manifest.apkByteSize -eq $apkSize) `
        "Generated manifest has the wrong APK byte size."
    Assert-Condition ($manifest.tagName -ceq $Tag) `
        "Generated manifest has the wrong tagName."
    Assert-Condition ($manifest.releaseMode -ceq $Mode) `
        "Generated manifest has the wrong releaseMode."
    Assert-Condition ($manifest.releaseCommit -ieq $headCommit) `
        "Generated manifest has the wrong releaseCommit."
    Assert-Condition ($manifest.canonicalReleaseUrl -ceq $canonicalReleaseUrl) `
        "Generated manifest has the wrong canonicalReleaseUrl."
    Assert-Condition ($manifest.canonicalApkUrl -ceq $canonicalApkUrl) `
        "Generated manifest has the wrong canonicalApkUrl."
    Assert-Condition ($manifest.releaseNotes -ceq $effectiveNotes) `
        "Generated manifest did not preserve the canonical and mirror fallback notes."
    if ($null -ne $resolvedMirror) {
        Assert-Condition ($manifest.downloadMirrorUrl -ceq $resolvedMirror.Url) `
            "Generated manifest has the wrong mirror URL."
        Assert-Condition ($manifest.downloadMirrorHost -ceq $resolvedMirror.Host) `
            "Generated manifest has the wrong mirror host."
    }

    $manifestHash = (Get-FileHash -LiteralPath $manifestPath -Algorithm SHA256).Hash
    $manifestSize = [long](Get-Item -LiteralPath $manifestPath).Length
    Assert-Condition ((Get-FileHash `
            -LiteralPath $releaseNotesFullPath `
            -Algorithm SHA256).Hash -ceq $sourceNotesHash) `
        "Source release notes changed during preparation."

    $metadataSummary = [ordered]@{
        mode = $Mode
        tag = $Tag
        commit = $headCommit
        versionCode = $VersionCode
        versionName = $resolvedMetadata.VersionName
        applicationId = $resolvedMetadata.ApplicationId
        assetName = $resolvedMetadata.AssetName
        apkSha256 = $apkHash
        apkByteSize = $apkSize
        manifestSha256 = $manifestHash
        manifestByteSize = $manifestSize
        canonicalReleaseUrl = $canonicalReleaseUrl
        mirrorUrl = if ($null -eq $resolvedMirror) { $null } else { $resolvedMirror.Url }
        mirrorHost = if ($null -eq $resolvedMirror) { $null } else { $resolvedMirror.Host }
    }
    $metadataSummary.GetEnumerator() | ForEach-Object {
        Write-Host ("{0}: {1}" -f $_.Key, $_.Value)
    }

    if ($DryRun) {
        Write-Host ""
        Write-Host "DRY RUN: no GitHub API mutation was attempted."
        Write-Host (
            "Planned create: " +
            (Format-Arguments -Arguments @(
                "gh",
                "release",
                "create",
                $Tag,
                $stagedApk,
                $manifestPath,
                "--repo",
                $Repository,
                "--title",
                $Tag,
                "--notes-file",
                $effectiveNotesPath,
                "--draft",
                "--verify-tag",
                "--fail-on-no-commits"
            ))
        )
        Write-Host (
            "Planned publish: " +
            (Format-Arguments -Arguments @(
                "gh",
                "release",
                "edit",
                $Tag,
                "--repo",
                $Repository,
                "--draft=false",
                "--latest"
            ))
        )
    } else {
        $createResult = Invoke-GhCapture -Arguments @(
            "release",
            "create",
            $Tag,
            $stagedApk,
            $manifestPath,
            "--repo",
            $Repository,
            "--title",
            $Tag,
            "--notes-file",
            $effectiveNotesPath,
            "--draft",
            "--verify-tag",
            "--fail-on-no-commits"
        )
        if ($createResult.ExitCode -ne 0) {
            throw "Draft release creation failed; no public release was published.`n$($createResult.Text)"
        }

        try {
            $null = Wait-ReleaseContract -ExpectedDraft $true
        } catch {
            throw (
                "Draft release '$Tag' did not pass verification and was left unpublished. " +
                $_.Exception.Message
            )
        }
        Assert-RemoteTagBinding

        $publishResult = Invoke-GhCapture -Arguments @(
            "release",
            "edit",
            $Tag,
            "--repo",
            $Repository,
            "--draft=false",
            "--latest"
        )
        if ($publishResult.ExitCode -ne 0) {
            throw (
                "Draft verification passed, but publishing the draft failed. " +
                "The draft was not removed.`n$($publishResult.Text)"
            )
        }

        $null = Wait-ReleaseContract -ExpectedDraft $false
        Assert-RemoteTagBinding
        $latestTag = (Invoke-GhRead `
            -Arguments @(
                "api",
                "/repos/$Repository/releases/latest",
                "--jq",
                ".tag_name"
            ) `
            -Description "Latest release lookup").Trim()
        Assert-Condition ($latestTag -ceq $Tag) `
            "Latest release tag is '$latestTag', expected '$Tag'."
        Write-Host "Published verified GitHub release: $canonicalReleaseUrl"
    }
} finally {
    if (Test-Path -LiteralPath $stagingDirectory) {
        $cleanupPath = [System.IO.Path]::GetFullPath($stagingDirectory)
        if ($cleanupPath.StartsWith(
                $resolvedTempRoot,
                [System.StringComparison]::OrdinalIgnoreCase
            ) -and
            (Split-Path -Path $cleanupPath -Leaf).StartsWith(
                $safeStagingPrefix,
                [System.StringComparison]::Ordinal
            )) {
            Remove-Item -LiteralPath $cleanupPath -Recurse -Force
        }
    }
}
