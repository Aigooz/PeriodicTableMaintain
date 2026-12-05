$ErrorActionPreference = "Stop"
$scriptPath = Join-Path $PSScriptRoot "..\verify-release.ps1"
. $scriptPath

$script:TestFailures = [System.Collections.Generic.List[string]]::new()
$script:TestCount = 0
$script:BaselineBadging = @(
    "package: name='io.github.periodictable.maintain.debug' versionCode='2' versionName='1.1.0-debug' platformBuildVersionName='16' platformBuildVersionCode='36' compileSdkVersion='36' compileSdkVersionCodename='16'"
    "minSdkVersion:'23'"
    "targetSdkVersion:'36'"
    "uses-permission: name='android.permission.INTERNET'"
    "uses-permission: name='android.permission.RECEIVE_BOOT_COMPLETED'"
    "uses-permission: name='android.permission.REQUEST_INSTALL_PACKAGES'"
    "uses-permission: name='io.github.periodictable.maintain.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'"
) -join "`n"

$script:BaselineResources = @(
    "type xml id=0c entryCount=3"
    "    resource 0x7f0c0000 xml/data_extraction_rules"
    "      () (file) res/xml/data_extraction_rules.xml type=XML"
    "    resource 0x7f0c0001 xml/widget_info"
    "      () (file) res/xml/widget_info.xml type=XML"
    "    resource 0x7f0c0002 xml/update_file_paths"
    "      () (file) res/xml/update_file_paths.xml type=XML"
)

$script:BaselineManifest = @'
E: manifest (line=2)
  A: http://schemas.android.com/apk/res/android:versionCode(0x0101021b)=1
  E: uses-permission (line=11)
    A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.permission.RECEIVE_BOOT_COMPLETED" (Raw: "android.permission.RECEIVE_BOOT_COMPLETED")
  E: application (line=19)
    A: http://schemas.android.com/apk/res/android:allowBackup(0x01010280)=false
    A: http://schemas.android.com/apk/res/android:fullBackupContent(0x010104eb)=false
    A: http://schemas.android.com/apk/res/android:dataExtractionRules(0x0101063e)=@0x7f0c0000
    E: activity (line=31)
      A: http://schemas.android.com/apk/res/android:name(0x01010003)="io.github.periodictable.maintain.MainActivity" (Raw: "io.github.periodictable.maintain.MainActivity")
      A: http://schemas.android.com/apk/res/android:exported(0x01010010)=true
      E: intent-filter (line=35)
        E: action (line=36)
          A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.intent.action.MAIN" (Raw: "android.intent.action.MAIN")
        E: category (line=38)
          A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.intent.category.LAUNCHER" (Raw: "android.intent.category.LAUNCHER")
    E: receiver (line=42)
      A: http://schemas.android.com/apk/res/android:name(0x01010003)="io.github.periodictable.maintain.widget.PeriodicTableWidgetProvider" (Raw: "io.github.periodictable.maintain.widget.PeriodicTableWidgetProvider")
      A: http://schemas.android.com/apk/res/android:exported(0x01010010)=false
      E: intent-filter (line=46)
        E: action (line=47)
          A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.appwidget.action.APPWIDGET_UPDATE" (Raw: "android.appwidget.action.APPWIDGET_UPDATE")
        E: action (line=48)
          A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.intent.action.DATE_CHANGED" (Raw: "android.intent.action.DATE_CHANGED")
        E: action (line=49)
          A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.intent.action.TIMEZONE_CHANGED" (Raw: "android.intent.action.TIMEZONE_CHANGED")
        E: action (line=50)
          A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.intent.action.TIME_SET" (Raw: "android.intent.action.TIME_SET")
        E: action (line=51)
          A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.intent.action.BOOT_COMPLETED" (Raw: "android.intent.action.BOOT_COMPLETED")
      E: meta-data (line=54)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.appwidget.provider" (Raw: "android.appwidget.provider")
        A: http://schemas.android.com/apk/res/android:resource(0x01010025)=@0x7f0c0001
    E: provider (line=59)
      A: http://schemas.android.com/apk/res/android:name(0x01010003)="androidx.startup.InitializationProvider" (Raw: "androidx.startup.InitializationProvider")
      A: http://schemas.android.com/apk/res/android:exported(0x01010010)=false
      E: meta-data (line=63)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)="androidx.emoji2.text.EmojiCompatInitializer" (Raw: "androidx.emoji2.text.EmojiCompatInitializer")
        A: http://schemas.android.com/apk/res/android:value(0x01010024)="androidx.startup" (Raw: "androidx.startup")
    E: provider (line=67)
      A: http://schemas.android.com/apk/res/android:name(0x01010003)="androidx.core.content.FileProvider" (Raw: "androidx.core.content.FileProvider")
      A: http://schemas.android.com/apk/res/android:authorities(0x01010018)="io.github.periodictable.maintain.debug.update_files" (Raw: "io.github.periodictable.maintain.debug.update_files")
      A: http://schemas.android.com/apk/res/android:exported(0x01010010)=false
      A: http://schemas.android.com/apk/res/android:grantUriPermissions(0x0101001b)=true
      E: meta-data (line=72)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.support.FILE_PROVIDER_PATHS" (Raw: "android.support.FILE_PROVIDER_PATHS")
        A: http://schemas.android.com/apk/res/android:resource(0x01010025)=@0x7f0c0002
    E: receiver (line=74)
      A: http://schemas.android.com/apk/res/android:name(0x01010003)="androidx.profileinstaller.ProfileInstallReceiver" (Raw: "androidx.profileinstaller.ProfileInstallReceiver")
      A: http://schemas.android.com/apk/res/android:exported(0x01010010)=true
      A: http://schemas.android.com/apk/res/android:permission(0x01010006)="android.permission.DUMP" (Raw: "android.permission.DUMP")
'@

$script:BaselineRules = @'
E: data-extraction-rules (line=2)
    E: cloud-backup (line=3)
      A: disableIfNoEncryptionCapabilities=true
        E: exclude (line=4)
          A: domain="database" (Raw: "database")
          A: path="." (Raw: ".")
        E: exclude (line=5)
          A: domain="sharedpref" (Raw: "sharedpref")
          A: path="." (Raw: ".")
        E: exclude (line=6)
          A: domain="file" (Raw: "file")
          A: path="." (Raw: ".")
        E: exclude (line=7)
          A: domain="root" (Raw: "root")
          A: path="." (Raw: ".")
        E: exclude (line=8)
          A: domain="external" (Raw: "external")
          A: path="." (Raw: ".")
    E: device-transfer (line=10)
        E: exclude (line=11)
          A: domain="database" (Raw: "database")
          A: path="." (Raw: ".")
        E: exclude (line=12)
          A: domain="sharedpref" (Raw: "sharedpref")
          A: path="." (Raw: ".")
        E: exclude (line=13)
          A: domain="file" (Raw: "file")
          A: path="." (Raw: ".")
        E: exclude (line=14)
          A: domain="root" (Raw: "root")
          A: path="." (Raw: ".")
        E: exclude (line=15)
          A: domain="external" (Raw: "external")
          A: path="." (Raw: ".")
'@

$script:BaselineUpdatePaths = @'
E: paths (line=2)
  E: cache-path (line=3)
    A: name="updates" (Raw: "updates")
    A: path="updates" (Raw: "updates")
'@

function Add-TestResult {
    param(
        [string]$Name,
        [bool]$Passed,
        [string]$Detail
    )
    $script:TestCount++
    if ($Passed) {
        Write-Host "PASS $Name" -ForegroundColor Green
        return
    }
    $message = "FAIL $Name`: $Detail"
    Write-Host $message -ForegroundColor Red
    $script:TestFailures.Add($message)
}

function Expect-NoThrow {
    param(
        [string]$Name,
        [scriptblock]$Action
    )
    try {
        & $Action
        Add-TestResult -Name $Name -Passed $true
    } catch {
        Add-TestResult -Name $Name -Passed $false -Detail $_.Exception.Message
    }
}

function Expect-Throw {
    param(
        [string]$Name,
        [scriptblock]$Action,
        [string]$ExpectedMessage
    )
    try {
        & $Action
        Add-TestResult -Name $Name -Passed $false -Detail "预期失败，但命令成功执行。"
    } catch {
        $message = $_.Exception.Message
        if ((-not [string]::IsNullOrWhiteSpace($ExpectedMessage)) -and ($message -notmatch [regex]::Escape($ExpectedMessage))) {
            Add-TestResult -Name $Name -Passed $false -Detail "抛出了错误信息，但不匹配 '$ExpectedMessage'：$message"
            return
        }
        Add-TestResult -Name $Name -Passed $true
    }
}

function Set-ComponentAttribute {
    param(
        [string]$Manifest,
        [string]$Kind,
        [string]$ComponentName,
        [string]$AttributeName,
        [string]$Value
    )
    $component = @(Get-ComponentBlocks `
        -ManifestLines @($Manifest -split "\n") `
        -Kind $Kind) | Where-Object { $_.Name -ceq $ComponentName } | Select-Object -First 1
    Assert-Condition ($null -ne $component) "测试 fixture 中未找到组件：$Kind $ComponentName"

    $escapedAttribute = [regex]::Escape($AttributeName)
    $updatedBlock = [regex]::Replace(
        $component.Block,
        "(?m)(android:${escapedAttribute}(?:\([^)]*\))?\s*=\s*)(?:true|false)",
        ('${1}' + $Value)
    )
    Assert-Condition ($updatedBlock -ne $component.Block) "测试 fixture 中未找到可更新的属性：$AttributeName"
    return $Manifest.Replace($component.Block, $updatedBlock)
}

Expect-NoThrow "baseline manifest and FileProvider contract" {
    Assert-ManifestContract `
        -ManifestLines @($script:BaselineManifest -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
}

Expect-NoThrow "baseline FileProvider path contract" {
    Assert-FileProviderPathsContract -PathLines @($script:BaselineUpdatePaths -split "\n")
}

Expect-NoThrow "baseline backup exclusion contract" {
    Assert-DataExtractionRules -RuleLines @($script:BaselineRules -split "\n")
}

Expect-NoThrow "baseline badging allows GitHub update permissions" {
    $null = Assert-BadgingContract `
        -Badging $script:BaselineBadging `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug" `
        -ExpectedVersionCode 2 `
        -ExpectedVersionName "1.1.0-debug" `
        -ExpectedMinSdk 23 `
        -ExpectedTargetSdk 36
}

Expect-Throw "missing bundled data disclosure is rejected" {
    $missingDocumentApk = Join-Path ([System.IO.Path]::GetTempPath()) "verify-release-missing-docs-$([guid]::NewGuid()).apk"
    try {
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        $archive = [System.IO.Compression.ZipFile]::Open(
            $missingDocumentApk,
            [System.IO.Compression.ZipArchiveMode]::Create
        )
        try {
            foreach ($name in @("assets/DATA_SOURCES.md", "assets/ISOTOPE_AUDIT.md")) {
                $entry = $archive.CreateEntry($name)
                $writer = [System.IO.StreamWriter]::new($entry.Open())
                try { $writer.Write("# test document") } finally { $writer.Dispose() }
            }
        } finally {
            $archive.Dispose()
        }
        Assert-BundledDocuments -Apk $missingDocumentApk
    } finally {
        if (Test-Path -LiteralPath $missingDocumentApk) {
            Remove-Item -LiteralPath $missingDocumentApk -Force
        }
    }
} "随包文档"

Expect-Throw "wrong version name is rejected" {
    $null = Assert-BadgingContract `
        -Badging $script:BaselineBadging `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug" `
        -ExpectedVersionCode 2 `
        -ExpectedVersionName "9.9.9" `
        -ExpectedMinSdk 23 `
        -ExpectedTargetSdk 36
} "versionName 不匹配"

Expect-Throw "wrong version code is rejected" {
    $null = Assert-BadgingContract `
        -Badging $script:BaselineBadging `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug" `
        -ExpectedVersionCode 42 `
        -ExpectedVersionName "1.1.0-debug" `
        -ExpectedMinSdk 23 `
        -ExpectedTargetSdk 36
} "versionCode 不匹配"

Expect-Throw "extra permission is rejected" {
    $extraPermissionBadging = $script:BaselineBadging +
        "`nuses-permission: name='android.permission.READ_CONTACTS'"
    $null = Assert-BadgingContract `
        -Badging $extraPermissionBadging `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug" `
        -ExpectedVersionCode 2 `
        -ExpectedVersionName "1.1.0-debug" `
        -ExpectedMinSdk 23 `
        -ExpectedTargetSdk 36
} "权限"

Expect-Throw "extra component is rejected" {
    $extraComponentManifest = $script:BaselineManifest + @'

    E: service (line=100)
      A: http://schemas.android.com/apk/res/android:name(0x01010003)="com.example.BackgroundService" (Raw: "com.example.BackgroundService")
      A: http://schemas.android.com/apk/res/android:exported(0x01010010)=false
'@
    Assert-ManifestContract `
        -ManifestLines @($extraComponentManifest -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "组件白名单"

Expect-Throw "FileProvider exported=true is rejected" {
    $exportedFileProvider = Set-ComponentAttribute `
        -Manifest $script:BaselineManifest `
        -Kind provider `
        -ComponentName "androidx.core.content.FileProvider" `
        -AttributeName "exported" `
        -Value "true"
    Assert-ManifestContract `
        -ManifestLines @($exportedFileProvider -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "exported"

Expect-Throw "FileProvider grantUriPermissions=false is rejected" {
    $noUriGrantsFileProvider = Set-ComponentAttribute `
        -Manifest $script:BaselineManifest `
        -Kind provider `
        -ComponentName "androidx.core.content.FileProvider" `
        -AttributeName "grantUriPermissions" `
        -Value "false"
    Assert-ManifestContract `
        -ManifestLines @($noUriGrantsFileProvider -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "grantUriPermissions"

Expect-Throw "wrong FileProvider authority is rejected" {
    $wrongFileProviderAuthority = $script:BaselineManifest.Replace(
        "io.github.periodictable.maintain.debug.update_files",
        "io.github.periodictable.maintain.debug.other_files"
    )
    Assert-ManifestContract `
        -ManifestLines @($wrongFileProviderAuthority -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "FileProvider authority"

Expect-Throw "FileProvider path resource retargeting is rejected" {
    $wrongFileProviderResource = $script:BaselineManifest.Replace(
        "=@0x7f0c0002",
        "=@0x7f0c0000"
    )
    Assert-ManifestContract `
        -ManifestLines @($wrongFileProviderResource -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "res/xml/update_file_paths.xml"

Expect-Throw "FileProvider cache path redirection is rejected" {
    $redirectedUpdatePath = $script:BaselineUpdatePaths.Replace(
        'path="updates"',
        'path="other"'
    )
    Assert-FileProviderPathsContract -PathLines @($redirectedUpdatePath -split "\n")
} "cache-path 的 path"

Expect-Throw "external or root path exposure is rejected" {
    $exposedUpdatePaths = $script:BaselineUpdatePaths + @'
  E: external-path (line=6)
    A: name="downloads" (Raw: "downloads")
    A: path="." (Raw: ".")
  E: root-path (line=9)
    A: name="sdcard" (Raw: "sdcard")
    A: path="." (Raw: ".")
'@
    Assert-FileProviderPathsContract -PathLines @($exposedUpdatePaths -split "\n")
} "FileProvider path 元素"

Expect-Throw "missing Widget action is rejected" {
    $missingActionManifest = $script:BaselineManifest.Replace(
        '        E: action (line=48)
          A: http://schemas.android.com/apk/res/android:name(0x01010003)="android.intent.action.DATE_CHANGED" (Raw: "android.intent.action.DATE_CHANGED")
',
        ""
    )
    Assert-ManifestContract `
        -ManifestLines @($missingActionManifest -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "Widget receiver intent-filter action"

Expect-Throw "Widget provider metadata retargeting is rejected" {
    $wrongMetadataManifest = $script:BaselineManifest.Replace(
        "=@0x7f0c0001",
        "=@0x7f0c0000"
    )
    Assert-ManifestContract `
        -ManifestLines @($wrongMetadataManifest -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "Widget provider metadata"

Expect-Throw "cloud backup exclusion removal is rejected" {
    $missingCloudRule = $script:BaselineRules.Replace(
        '        E: exclude (line=6)
          A: domain="file" (Raw: "file")
          A: path="." (Raw: ".")
',
        ""
    )
    Assert-DataExtractionRules -RuleLines @($missingCloudRule -split "\n")
} "cloud-backup 排除域"

Expect-Throw "device transfer exclusion removal is rejected" {
    $missingTransferRule = $script:BaselineRules.Replace(
        '        E: exclude (line=13)
          A: domain="file" (Raw: "file")
          A: path="." (Raw: ".")
',
        ""
    )
    Assert-DataExtractionRules -RuleLines @($missingTransferRule -split "\n")
} "device-transfer 排除域"

Expect-Throw "missing allowBackup=false is rejected" {
    $missingAllowBackup = $script:BaselineManifest.Replace(
        "    A: http://schemas.android.com/apk/res/android:allowBackup(0x01010280)=false
",
        ""
    )
    Assert-ManifestContract `
        -ManifestLines @($missingAllowBackup -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "allowBackup"

Expect-Throw "missing fullBackupContent=false is rejected" {
    $missingFullBackup = $script:BaselineManifest.Replace(
        "    A: http://schemas.android.com/apk/res/android:fullBackupContent(0x010104eb)=false
",
        ""
    )
    Assert-ManifestContract `
        -ManifestLines @($missingFullBackup -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "fullBackupContent"

Expect-Throw "data extraction rules resource retargeting is rejected" {
    $wrongRuleResource = $script:BaselineManifest.Replace(
        "=@0x7f0c0000",
        "=@0x7f0c0001"
    )
    Assert-ManifestContract `
        -ManifestLines @($wrongRuleResource -split "\n") `
        -ResourceLines $script:BaselineResources `
        -Mode Debug `
        -ExpectedPackage "io.github.periodictable.maintain.debug"
} "dataExtractionRules"

if ($script:TestFailures.Count -gt 0) {
    Write-Host "FAILED: $($script:TestFailures.Count) test(s)" -ForegroundColor Red
    exit 1
}

Write-Host "PASSED: $($script:TestCount) tests" -ForegroundColor Green
exit 0
