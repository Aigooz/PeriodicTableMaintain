<#
.SYNOPSIS
按语义化版本 (Semantic Versioning) 规则升级 app/build.gradle.kts 中的版本号。

.DESCRIPTION
读取 app/build.gradle.kts 中集中的 appVersionCode / appVersionName 常量，
按 MAJOR.MINOR.PATCH 规则递增，并同步把 versionCode 加 1：
  - major: X.Y.Z -> (X+1).0.0
  - minor: X.Y.Z -> X.(Y+1).0
  - patch: X.Y.Z -> X.Y.(Z+1)
递增后的版本号会再次用 SemVer 正则校验，非法则报错且不写入文件。

.EXAMPLE
.\scripts\bump-version.ps1 -Type patch

.EXAMPLE
.\scripts\bump-version.ps1 -Type minor -DryRun
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("major", "minor", "patch")]
    [string]$Type,

    [string]$BuildGradlePath = "app/build.gradle.kts",

    [switch]$DryRun
)

$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..")).Path
$gradlePath = if ([System.IO.Path]::IsPathRooted($BuildGradlePath)) {
    $BuildGradlePath
} else {
    Join-Path $repoRoot $BuildGradlePath
}
if (-not (Test-Path -LiteralPath $gradlePath -PathType Leaf)) {
    throw "找不到 app/build.gradle.kts：$gradlePath"
}

$semVerPattern = '^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$'
$text = [System.IO.File]::ReadAllText($gradlePath)

$codeMatch = [regex]::Match($text, '(?m)^[ \t]*val[ \t]+appVersionCode[ \t]*=[ \t]*(?<value>\d+)[ \t]*$')
if (-not $codeMatch.Success) {
    throw "无法从 app/build.gradle.kts 读取 appVersionCode 常量。"
}
$nameMatch = [regex]::Match($text, '(?m)^[ \t]*val[ \t]+appVersionName[ \t]*=[ \t]*"(?<value>[^"]+)"[ \t]*$')
if (-not $nameMatch.Success) {
    throw "无法从 app/build.gradle.kts 读取 appVersionName 常量。"
}

$currentCode = [int]$codeMatch.Groups["value"].Value
$currentName = $nameMatch.Groups["value"].Value
if ($currentName -notmatch $semVerPattern) {
    throw "当前 appVersionName '$currentName' 不符合 Semantic Versioning（主.次.修订，仅数字）。"
}

$parts = $currentName.Split(".")
$major = [int]$parts[0]
$minor = [int]$parts[1]
$patch = [int]$parts[2]
switch ($Type) {
    "major" { $major++; $minor = 0; $patch = 0 }
    "minor" { $minor++; $patch = 0 }
    "patch" { $patch++ }
}

$newName = "$major.$minor.$patch"
if ($newName -notmatch $semVerPattern) {
    throw "计算得到的新版本号 '$newName' 不符合 Semantic Versioning。"
}
$newCode = $currentCode + 1

Write-Host ("当前版本: {0} (versionCode {1})" -f $currentName, $currentCode)
Write-Host ("新版本:   {0} (versionCode {1})" -f $newName, $newCode)

if ($DryRun) {
    Write-Host "DryRun：未写入任何文件。" -ForegroundColor Yellow
    return
}

$newText = [regex]::Replace(
    $text,
    '(?m)^([ \t]*val[ \t]+appVersionCode[ \t]*=[ \t]*)\d+([ \t]*)$',
    ('${1}' + $newCode + '${2}')
)
$newText = [regex]::Replace(
    $newText,
    '(?m)^([ \t]*val[ \t]+appVersionName[ \t]*=[ \t]*")[^"]+("[ \t]*)$',
    ('${1}' + $newName + '${2}')
)
if ($newText -eq $text) {
    throw "写入失败：未在 app/build.gradle.kts 中匹配到需要更新的版本常量。"
}

[System.IO.File]::WriteAllText($gradlePath, $newText, [System.Text.UTF8Encoding]::new($false))
Write-Host "已更新 app/build.gradle.kts。" -ForegroundColor Green
Write-Host "下一步：git commit 后按 VERSIONING.md 发布 v$newName。" -ForegroundColor Cyan
