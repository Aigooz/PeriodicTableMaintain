param(
    [string]$ApkPath,
    [ValidateSet("Debug", "Release")]
    [string]$Mode = "Debug",
    [string]$ExpectedPackage,
    [string]$ExpectedSignerSha256,
    [int]$ExpectedMinSdk = 23,
    [int]$ExpectedTargetSdk = 36,
    [int]$ExpectedVersionCode,
    [string]$ExpectedVersionName
)

$ErrorActionPreference = "Stop"

function Assert-Condition {
    param(
        [bool]$Condition,
        [string]$Message
    )
    if (-not $Condition) {
        throw $Message
    }
}

function Get-AttributeValue {
    param(
        [string]$Block,
        [string]$AttributeName,
        [bool]$AndroidNamespace = $true
    )
    $escapedName = [regex]::Escape($AttributeName)
    $prefix = if ($AndroidNamespace) { "android:" } else { "(?:android:)?" }
    $match = [regex]::Match(
        $Block,
        "(?s)${prefix}${escapedName}(?:\([^)]*\))?\s*=\s*(?:\`"([^\`"]*)\`"|([^\s]+))",
        [System.Text.RegularExpressions.RegexOptions]::IgnoreCase
    )
    if (-not $match.Success) {
        return $null
    }
    if ($match.Groups[1].Success) {
        return $match.Groups[1].Value
    }
    return $match.Groups[2].Value
}

function Get-BooleanAttributeValue {
    param(
        [string]$Block,
        [string]$AttributeName
    )
    $value = Get-AttributeValue -Block $Block -AttributeName $AttributeName
    if ($null -eq $value) {
        return $null
    }
    if ($value -ceq "true") {
        return $true
    }
    if ($value -ceq "false") {
        return $false
    }
    if ($value -match "^0x[0-9A-Fa-f]+$") {
        return ([Convert]::ToUInt64($value.Substring(2), 16) -ne 0)
    }
    return $null
}

function Get-ElementBlocks {
    param(
        [string[]]$Lines,
        [string]$ElementName
    )
    $blocks = [System.Collections.Generic.List[string]]::new()
    $escapedName = [regex]::Escape($ElementName)
    for ($i = 0; $i -lt $Lines.Count; $i++) {
        $header = [regex]::Match($Lines[$i], "^\s*E: $escapedName(?:\s|\(|$)")
        if (-not $header.Success) {
            continue
        }
        $indent = $Lines[$i].IndexOf("E:", [StringComparison]::Ordinal)
        $end = $Lines.Count - 1
        for ($j = $i + 1; $j -lt $Lines.Count; $j++) {
            $nextIndent = $Lines[$j].IndexOf("E:", [StringComparison]::Ordinal)
            if ($nextIndent -ge 0 -and $nextIndent -le $indent) {
                $end = $j - 1
                break
            }
        }
        $blocks.Add(($Lines[$i..$end] -join "`n"))
    }
    return $blocks.ToArray()
}

function Get-ComponentBlocks {
    param(
        [string[]]$ManifestLines,
        [ValidateSet("activity", "receiver", "provider", "service")]
        [string]$Kind
    )
    $blocks = [System.Collections.Generic.List[object]]::new()
    foreach ($block in @(Get-ElementBlocks -Lines $ManifestLines -ElementName $Kind)) {
        $name = Get-AttributeValue -Block $block -AttributeName "name"
        if ([string]::IsNullOrWhiteSpace($name)) {
            continue
        }
        $blocks.Add([pscustomobject]@{
            Kind = $Kind
            Name = $name
            Block = $block
        })
    }
    return $blocks.ToArray()
}

function Get-ActionNamesFromBlock {
    param([string]$Block)
    $names = [regex]::Matches(
        $Block,
        "(?s)android:name(?:\([^)]*\))?\s*=\s*\`"([^\`"]+)\`"",
        [System.Text.RegularExpressions.RegexOptions]::IgnoreCase
    ) | ForEach-Object { $_.Groups[1].Value }
    return @($names | Where-Object { $_ -match "\.action\." } | Sort-Object -Unique)
}

function Get-MetadataResourceEntries {
    param([string]$ComponentBlock)
    $entries = [System.Collections.Generic.List[object]]::new()
    $metadataBlocks = @(Get-ElementBlocks -Lines @($ComponentBlock -split "\n") -ElementName "meta-data")
    foreach ($metadataBlock in $metadataBlocks) {
        $name = Get-AttributeValue -Block $metadataBlock -AttributeName "name"
        $resource = Get-AttributeValue -Block $metadataBlock -AttributeName "resource"
        if ([string]::IsNullOrWhiteSpace($name) -or [string]::IsNullOrWhiteSpace($resource)) {
            continue
        }
        $entries.Add([pscustomobject]@{
            Name = $name
            Resource = $resource
        })
    }
    return $entries.ToArray()
}

function Get-ResourceFileMap {
    param([string[]]$ResourceLines)
    $map = @{}
    $text = $ResourceLines -join "`n"
    $matches = [regex]::Matches(
        $text,
        "(?m)^\s*resource\s+(0x[0-9A-Fa-f]+)\s+\S+\s*\r?\n\s*\([^)]*\)\s+\(file\)\s+(\S+)"
    )
    foreach ($match in $matches) {
        $map[$match.Groups[1].Value.ToLowerInvariant()] = $match.Groups[2].Value
    }
    return $map
}

function Resolve-ManifestResourcePath {
    param(
        [string]$Reference,
        [hashtable]$ResourceFileMap,
        [string]$AttributeName
    )
    Assert-Condition (-not [string]::IsNullOrWhiteSpace($Reference)) "APK 的 application 缺少 $AttributeName 属性。"
    Assert-Condition ($Reference -match "^@0x[0-9A-Fa-f]+$") "APK 的 $AttributeName 不是可解析的资源引用：$Reference。"
    $key = $Reference.Substring(1).ToLowerInvariant()
    Assert-Condition ($ResourceFileMap.ContainsKey($key)) "APK 的 $AttributeName 引用了 APK 中不存在的资源：$Reference。"
    return [string]$ResourceFileMap[$key]
}

function Assert-FileProviderPathsContract {
    param([string[]]$PathLines)

    $pathsRoots = @(Get-ElementBlocks -Lines $PathLines -ElementName "paths")
    Assert-Condition ($pathsRoots.Count -eq 1) "update_file_paths.xml 必须包含唯一的 paths 根节点。"

    $pathElementNames = @([regex]::Matches(
        $pathsRoots[0],
        "(?m)^\s*E:\s+([A-Za-z0-9_-]*path)(?:\s|\(|$)",
        [System.Text.RegularExpressions.RegexOptions]::IgnoreCase
    ) | ForEach-Object { $_.Groups[1].Value })
    Assert-ExactStringSet `
        -Actual $pathElementNames `
        -Expected @("cache-path") `
        -Description "FileProvider path 元素"

    $cachePaths = @(Get-ElementBlocks -Lines @($pathsRoots[0] -split "\n") -ElementName "cache-path")
    Assert-Condition ($cachePaths.Count -eq 1) "update_file_paths.xml 必须包含且只包含一个 cache-path。"
    $name = Get-AttributeValue -Block $cachePaths[0] -AttributeName "name" -AndroidNamespace $false
    $path = Get-AttributeValue -Block $cachePaths[0] -AttributeName "path" -AndroidNamespace $false
    Assert-Condition ($name -ceq "updates") "FileProvider cache-path 的 name 必须为 'updates'，实际为 '$name'。"
    Assert-Condition ($path -ceq "updates") "FileProvider cache-path 的 path 必须为 'updates'，实际为 '$path'。"
}

function Get-BackupExclusionDomains {
    param(
        [string]$ContainerBlock,
        [string]$ContainerName
    )
    $containers = @(Get-ElementBlocks -Lines @($ContainerBlock -split "\n") -ElementName $ContainerName)
    Assert-Condition ($containers.Count -eq 1) "dataExtractionRules 必须包含且只包含一个 $ContainerName。"
    Assert-Condition ($containers[0] -notmatch "(?m)^\s*E: include(?:\s|\(|$)") "$ContainerName 不允许使用 include 规则。"

    $domains = [System.Collections.Generic.List[string]]::new()
    foreach ($excludeBlock in @(Get-ElementBlocks -Lines @($containers[0] -split "\n") -ElementName "exclude")) {
        $domain = Get-AttributeValue -Block $excludeBlock -AttributeName "domain" -AndroidNamespace $false
        $path = Get-AttributeValue -Block $excludeBlock -AttributeName "path" -AndroidNamespace $false
        Assert-Condition (-not [string]::IsNullOrWhiteSpace($domain)) "$ContainerName 存在缺少 domain 的 exclude 规则。"
        Assert-Condition ($path -ceq ".") "$ContainerName 的 $domain 排除路径必须为 '.'，实际为 '$path'。"
        $domains.Add($domain)
    }
    return $domains.ToArray()
}

function Assert-ExactStringSet {
    param(
        [string[]]$Actual,
        [string[]]$Expected,
        [string]$Description
    )
    $actualSorted = @($Actual | Sort-Object -Unique)
    $expectedSorted = @($Expected | Sort-Object -Unique)
    $unexpected = @($actualSorted | Where-Object { $_ -cnotin $expectedSorted })
    $missing = @($expectedSorted | Where-Object { $_ -cnotin $actualSorted })
    Assert-Condition ($unexpected.Count -eq 0) "$Description 包含未允许的项：$($unexpected -join ', ')。"
    Assert-Condition ($missing.Count -eq 0) "$Description 缺少要求的项：$($missing -join ', ')。"
    Assert-Condition ($Actual.Count -eq $Expected.Count) "$Description 数量不一致：实际 $($Actual.Count)，期望 $($Expected.Count)。"
}

function Assert-DataExtractionRules {
    param([string[]]$RuleLines)
    $ruleBlocks = @(Get-ElementBlocks -Lines $RuleLines -ElementName "data-extraction-rules")
    Assert-Condition ($ruleBlocks.Count -eq 1) "无法在 APK 中找到唯一的 data-extraction-rules 根节点。"

    $expectedDomains = @("database", "sharedpref", "file", "root", "external")
    $cloudExclusions = @(Get-BackupExclusionDomains -ContainerBlock $ruleBlocks[0] -ContainerName "cloud-backup")
    $transferExclusions = @(Get-BackupExclusionDomains -ContainerBlock $ruleBlocks[0] -ContainerName "device-transfer")
    Assert-ExactStringSet -Actual $cloudExclusions -Expected $expectedDomains -Description "cloud-backup 排除域"
    Assert-ExactStringSet -Actual $transferExclusions -Expected $expectedDomains -Description "device-transfer 排除域"

    $cloudBlock = @(Get-ElementBlocks -Lines @($ruleBlocks[0] -split "\n") -ElementName "cloud-backup")[0]
    Assert-Condition ($cloudBlock -match "(?s)disableIfNoEncryptionCapabilities\s*=\s*true\b") "cloud-backup 必须禁用无加密能力的备份。"
}

function Assert-BadgingContract {
    param(
        [string]$Badging,
        [string]$Mode,
        [string]$ExpectedPackage,
        [int]$ExpectedVersionCode,
        [string]$ExpectedVersionName,
        [int]$ExpectedMinSdk,
        [int]$ExpectedTargetSdk
    )
    $packageMatch = [regex]::Match(
        $Badging,
        "(?m)^package: name='([^']+)'\s+versionCode='([^']+)'\s+versionName='([^']+)'"
    )
    Assert-Condition $packageMatch.Success "无法从 aapt2 badging 输出中解析 APK 包名和版本信息。"

    $actualPackage = $packageMatch.Groups[1].Value
    $actualVersionCode = $packageMatch.Groups[2].Value
    $actualVersionName = $packageMatch.Groups[3].Value
    if ($Mode -eq "Release" -and $actualPackage.EndsWith(".debug", [StringComparison]::OrdinalIgnoreCase)) {
        throw "Release 模式拒绝带 .debug 后缀的包名：$actualPackage"
    }
    Assert-Condition ($actualPackage -ceq $ExpectedPackage) "$Mode 模式期望包名为 '$ExpectedPackage'，实际包名为 '$actualPackage'。"
    Assert-Condition ($actualVersionCode -ceq [string]$ExpectedVersionCode) "APK versionCode 不匹配：期望 $ExpectedVersionCode，实际 $actualVersionCode。"
    Assert-Condition ($actualVersionName -ceq $ExpectedVersionName) "APK versionName 不匹配：期望 '$ExpectedVersionName'，实际 '$actualVersionName'。"
    Assert-Condition ($Badging -match "(?m)^minSdkVersion:'$ExpectedMinSdk'$") "APK 的 minSdkVersion 与期望值 $ExpectedMinSdk 不一致。"
    Assert-Condition ($Badging -match "(?m)^targetSdkVersion:'$ExpectedTargetSdk'$") "APK 的 targetSdkVersion 与期望值 $ExpectedTargetSdk 不一致。"

    $permissions = @([regex]::Matches(
        $Badging,
        "uses-permission(?:-sdk-23)?: name='([^']+)'"
    ) | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique)
    $allowedPermissions = @(
        "android.permission.INTERNET",
        "android.permission.RECEIVE_BOOT_COMPLETED",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "$actualPackage.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
    ) | Sort-Object -Unique
    Assert-ExactStringSet -Actual $permissions -Expected @($allowedPermissions) -Description "APK 权限"

    return [pscustomobject]@{
        Package = $actualPackage
        VersionCode = $actualVersionCode
        VersionName = $actualVersionName
    }
}

function Assert-Component {
    param(
        [object]$Component,
        [bool]$ExpectedExported,
        [string]$ExpectedPermission,
        [object]$ExpectedGrantUriPermissions = $null
    )
    $actualExported = Get-BooleanAttributeValue -Block $Component.Block -AttributeName "exported"
    Assert-Condition ($null -ne $actualExported) "组件未显式声明 exported：$($Component.Kind) $($Component.Name)"
    Assert-Condition ($actualExported -eq $ExpectedExported) "组件 $($Component.Kind) $($Component.Name) 的 exported 值为 $actualExported，与期望值 $ExpectedExported 不一致。"

    if ($null -ne $ExpectedGrantUriPermissions) {
        $actualGrantUriPermissions = Get-BooleanAttributeValue -Block $Component.Block -AttributeName "grantUriPermissions"
        Assert-Condition ($null -ne $actualGrantUriPermissions) "组件未显式声明 grantUriPermissions：$($Component.Kind) $($Component.Name)"
        Assert-Condition ($actualGrantUriPermissions -eq [bool]$ExpectedGrantUriPermissions) "组件 $($Component.Kind) $($Component.Name) 的 grantUriPermissions 值为 $actualGrantUriPermissions，与期望值 $ExpectedGrantUriPermissions 不一致。"
    }

    $actualPermission = Get-AttributeValue -Block $Component.Block -AttributeName "permission"
    if ($ExpectedPermission -eq "<none>") {
        Assert-Condition ($null -eq $actualPermission) "组件 $($Component.Kind) $($Component.Name) 不应声明组件权限。"
        return
    }
    Assert-Condition ($actualPermission -ceq $ExpectedPermission) "组件 $($Component.Kind) $($Component.Name) 的权限为 '$actualPermission'，与期望值 '$ExpectedPermission' 不一致。"
}

function Assert-ManifestContract {
    param(
        [string[]]$ManifestLines,
        [string[]]$ResourceLines,
        [string]$Mode,
        [string]$ExpectedPackage
    )
    Assert-Condition (-not [string]::IsNullOrWhiteSpace($ExpectedPackage)) "ExpectedPackage 不能为空。"
    $manifestText = $ManifestLines -join "`n"
    Assert-Condition ($manifestText -notmatch "androidx\.compose\.ui\.tooling\.PreviewActivity") "APK 仍声明 PreviewActivity，验证门禁未通过。"
    if ($Mode -eq "Release") {
        Assert-Condition ($manifestText -notmatch "android:debuggable(?:\([^)]*\))?=(?:true|\(type 0x12\)0xffffffff)") "Release 模式拒绝 android:debuggable=true 的 APK。"
    }

    $applicationBlocks = @(Get-ElementBlocks -Lines $ManifestLines -ElementName "application")
    Assert-Condition ($applicationBlocks.Count -eq 1) "最终 APK 必须包含唯一的 application 节点。"
    $applicationBlock = $applicationBlocks[0]
    Assert-Condition ((Get-BooleanAttributeValue -Block $applicationBlock -AttributeName "allowBackup") -eq $false) "APK application.allowBackup 必须为 false。"
    Assert-Condition ((Get-BooleanAttributeValue -Block $applicationBlock -AttributeName "fullBackupContent") -eq $false) "APK application.fullBackupContent 必须为 false。"

    $resourceMap = Get-ResourceFileMap -ResourceLines $ResourceLines
    $dataExtractionReference = Get-AttributeValue -Block $applicationBlock -AttributeName "dataExtractionRules"
    $dataExtractionPath = Resolve-ManifestResourcePath `
        -Reference $dataExtractionReference `
        -ResourceFileMap $resourceMap `
        -AttributeName "dataExtractionRules"
    Assert-Condition ($dataExtractionPath -ceq "res/xml/data_extraction_rules.xml") "APK 的 dataExtractionRules 必须指向 res/xml/data_extraction_rules.xml，实际为 '$dataExtractionPath'。"

    $components = @(
        foreach ($kind in @("activity", "receiver", "provider", "service")) {
            Get-ComponentBlocks -ManifestLines $ManifestLines -Kind $kind
        }
    )
    $expectedComponents = @(
        [pscustomobject]@{
            Kind = "activity"
            Name = "io.github.periodictable.maintain.MainActivity"
            Exported = $true
            Permission = "<none>"
            GrantUriPermissions = $null
        },
        [pscustomobject]@{
            Kind = "receiver"
            Name = "io.github.periodictable.maintain.widget.PeriodicTableWidgetProvider"
            Exported = $false
            Permission = "<none>"
            GrantUriPermissions = $null
        },
        [pscustomobject]@{
            Kind = "provider"
            Name = "androidx.startup.InitializationProvider"
            Exported = $false
            Permission = "<none>"
            GrantUriPermissions = $null
        },
        [pscustomobject]@{
            Kind = "provider"
            Name = "androidx.core.content.FileProvider"
            Exported = $false
            Permission = "<none>"
            GrantUriPermissions = $true
        },
        [pscustomobject]@{
            Kind = "receiver"
            Name = "androidx.profileinstaller.ProfileInstallReceiver"
            Exported = $true
            Permission = "android.permission.DUMP"
            GrantUriPermissions = $null
        }
    )
    $actualComponentKeys = @($components | ForEach-Object { "$($_.Kind):$($_.Name)" } | Sort-Object)
    $expectedComponentKeys = @($expectedComponents | ForEach-Object { "$($_.Kind):$($_.Name)" } | Sort-Object)
    Assert-ExactStringSet -Actual $actualComponentKeys -Expected $expectedComponentKeys -Description "最终 APK 组件白名单"

    foreach ($expected in $expectedComponents) {
        $component = $components | Where-Object {
            $_.Kind -eq $expected.Kind -and $_.Name -eq $expected.Name
        } | Select-Object -First 1
        Assert-Condition ($null -ne $component) "最终 APK Manifest 中未找到组件：$($expected.Kind) $($expected.Name)"
        Assert-Component `
            -Component $component `
            -ExpectedExported $expected.Exported `
            -ExpectedPermission $expected.Permission `
            -ExpectedGrantUriPermissions $expected.GrantUriPermissions
    }

    $fileProvider = ($components | Where-Object {
        $_.Kind -eq "provider" -and $_.Name -ceq "androidx.core.content.FileProvider"
    }).Block
    $expectedAuthority = "$ExpectedPackage.update_files"
    $actualAuthority = Get-AttributeValue -Block $fileProvider -AttributeName "authorities"
    Assert-Condition ($actualAuthority -ceq $expectedAuthority) "FileProvider authority 必须为 '$expectedAuthority'，实际为 '$actualAuthority'。"

    $fileProviderMetadata = @(Get-MetadataResourceEntries -ComponentBlock $fileProvider)
    Assert-Condition ($fileProviderMetadata.Count -eq 1) "FileProvider 必须包含且只包含一个 path metadata。"
    Assert-Condition ($fileProviderMetadata[0].Name -ceq "android.support.FILE_PROVIDER_PATHS") "FileProvider path metadata 名称必须为 android.support.FILE_PROVIDER_PATHS，实际为 '$($fileProviderMetadata[0].Name)'。"
    $fileProviderPathXml = Resolve-ManifestResourcePath `
        -Reference $fileProviderMetadata[0].Resource `
        -ResourceFileMap $resourceMap `
        -AttributeName "android.support.FILE_PROVIDER_PATHS"
    Assert-Condition ($fileProviderPathXml -ceq "res/xml/update_file_paths.xml") "FileProvider path metadata 必须指向 res/xml/update_file_paths.xml，实际为 '$fileProviderPathXml'。"

    $mainActivity = ($components | Where-Object {
        $_.Kind -eq "activity" -and $_.Name -eq "io.github.periodictable.maintain.MainActivity"
    }).Block
    Assert-Condition ($mainActivity -match "android\.intent\.category\.LAUNCHER" -and
        $mainActivity -match "android\.intent\.action\.MAIN") "MainActivity 缺少 MAIN/LAUNCHER 启动声明。"

    $widgetReceiver = ($components | Where-Object {
        $_.Kind -eq "receiver" -and $_.Name -eq "io.github.periodictable.maintain.widget.PeriodicTableWidgetProvider"
    }).Block
    $expectedWidgetActions = @(
        "android.appwidget.action.APPWIDGET_UPDATE",
        "android.intent.action.DATE_CHANGED",
        "android.intent.action.TIMEZONE_CHANGED",
        "android.intent.action.TIME_SET",
        "android.intent.action.BOOT_COMPLETED"
    )
    $actualWidgetActions = @(Get-ActionNamesFromBlock -Block $widgetReceiver)
    Assert-ExactStringSet -Actual $actualWidgetActions -Expected $expectedWidgetActions -Description "Widget receiver intent-filter action"

    $widgetMetadata = @(Get-MetadataResourceEntries -ComponentBlock $widgetReceiver | Where-Object {
        $_.Name -eq "android.appwidget.provider"
    })
    Assert-Condition ($widgetMetadata.Count -eq 1) "Widget receiver 必须包含且只包含一个 android.appwidget.provider metadata。"
    $widgetInfoPath = Resolve-ManifestResourcePath `
        -Reference $widgetMetadata[0].Resource `
        -ResourceFileMap $resourceMap `
        -AttributeName "android.appwidget.provider"
    Assert-Condition ($widgetInfoPath -ceq "res/xml/widget_info.xml") "Widget provider metadata 必须指向 res/xml/widget_info.xml，实际为 '$widgetInfoPath'。"

    $startupProvider = ($components | Where-Object {
        $_.Kind -eq "provider" -and $_.Name -eq "androidx.startup.InitializationProvider"
    }).Block
    Assert-Condition ($startupProvider -match "androidx\.emoji2\.text\.EmojiCompatInitializer") "Startup Provider 的初始化白名单发生变化，请人工审计。"
}

function Assert-BundledDocuments {
    param(
        [string]$Apk
    )
    $requiredDocuments = @(
        "assets/DATA_SOURCES.md",
        "assets/ISOTOPE_AUDIT.md",
        "assets/THIRD_PARTY_NOTICES.md"
    )
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::OpenRead($Apk)
    try {
        $entriesByName = @{}
        foreach ($entry in $archive.Entries) {
            $entriesByName[$entry.FullName] = $entry
        }
        foreach ($name in $requiredDocuments) {
            Assert-Condition ($entriesByName.ContainsKey($name)) "最终 APK 缺少随包文档：$name"
            $entry = $entriesByName[$name]
            Assert-Condition ($entry.Length -gt 0) "最终 APK 的随包文档为空：$name"
            $stream = $entry.Open()
            $reader = $null
            try {
                $reader = [System.IO.StreamReader]::new(
                    $stream,
                    [System.Text.Encoding]::UTF8,
                    $true,
                    4096,
                    $true
                )
                $text = $reader.ReadToEnd()
            } finally {
                if ($null -ne $reader) { $reader.Dispose() } else { $stream.Dispose() }
            }
            Assert-Condition (-not [string]::IsNullOrWhiteSpace($text)) "最终 APK 的随包文档不可读：$name"
        }
    } finally {
        $archive.Dispose()
    }
}

function Invoke-VerifyRelease {
    param(
        [string]$ApkPath,
        [string]$Mode,
        [string]$ExpectedPackage,
        [string]$ExpectedSignerSha256,
        [int]$ExpectedMinSdk,
        [int]$ExpectedTargetSdk,
        [int]$ExpectedVersionCode,
        [string]$ExpectedVersionName
    )
    $boundParameters = $PSBoundParameters
    $modeValue = if ($boundParameters.ContainsKey("Mode")) { $Mode } else { "Debug" }
    $minSdkValue = if ($boundParameters.ContainsKey("ExpectedMinSdk")) { $ExpectedMinSdk } else { 23 }
    $targetSdkValue = if ($boundParameters.ContainsKey("ExpectedTargetSdk")) { $ExpectedTargetSdk } else { 36 }
    $versionCodeValue = if ($boundParameters.ContainsKey("ExpectedVersionCode")) {
        $ExpectedVersionCode
    } else {
        4
    }
    $versionNameValue = if ($boundParameters.ContainsKey("ExpectedVersionName")) {
        $ExpectedVersionName
    } elseif ($modeValue -eq "Release") {
        "2.0.0"
    } else {
        "2.0.0-debug"
    }
    $packageValue = if (-not [string]::IsNullOrWhiteSpace($ExpectedPackage)) {
        $ExpectedPackage
    } elseif ($modeValue -eq "Release") {
        "io.github.periodictable.maintain"
    } else {
        "io.github.periodictable.maintain.debug"
    }

    Assert-Condition (-not [string]::IsNullOrWhiteSpace($ApkPath)) "必须提供 -ApkPath。"
    Assert-Condition ($versionCodeValue -ge 1) "ExpectedVersionCode 必须大于等于 1。"
    Assert-Condition (-not [string]::IsNullOrWhiteSpace($versionNameValue)) "ExpectedVersionName 不能为空。"

    $signerWasProvided = $boundParameters.ContainsKey("ExpectedSignerSha256")
    if ($modeValue -eq "Release" -and (
            -not $signerWasProvided -or
            [string]::IsNullOrWhiteSpace($ExpectedSignerSha256)
        )) {
        throw "Release 模式必须显式提供 -ExpectedSignerSha256，以核对发布证书。"
    }
    if ($signerWasProvided) {
        Assert-Condition (-not [string]::IsNullOrWhiteSpace($ExpectedSignerSha256)) "ExpectedSignerSha256 不能为空。"
        $ExpectedSignerSha256 = $ExpectedSignerSha256.Replace(":", "").Trim().ToUpperInvariant()
        Assert-Condition ($ExpectedSignerSha256 -match "^[0-9A-F]{64}$") "ExpectedSignerSha256 必须是 64 位十六进制 SHA-256 指纹（可包含冒号分隔符）。"
    }

    try {
        $apk = (Resolve-Path -LiteralPath $ApkPath -ErrorAction Stop).Path
        Assert-Condition ((Test-Path -LiteralPath $apk -PathType Leaf)) "APK 路径不是文件：$ApkPath"
    } catch {
        throw "APK 文件不存在或无法访问：$ApkPath"
    }

    $sdkCandidates = @(
        $env:ANDROID_SDK_ROOT,
        $env:ANDROID_HOME,
        "D:\Android\Sdk",
        "C:\Users\Aigooz\AppData\Local\Android\Sdk"
    ) | Where-Object { $_ -and (Test-Path -LiteralPath $_) }
    $sdk = $sdkCandidates | Select-Object -First 1
    Assert-Condition (-not [string]::IsNullOrWhiteSpace($sdk)) "未找到 Android SDK，请设置 ANDROID_SDK_ROOT，或安装到脚本支持的标准目录。"

    $buildTools = Join-Path $sdk "build-tools\36.0.0"
    $aapt2 = Join-Path $buildTools "aapt2.exe"
    $zipalign = Join-Path $buildTools "zipalign.exe"
    $apksigner = Join-Path $buildTools "apksigner.bat"
    foreach ($tool in @($aapt2, $zipalign, $apksigner)) {
        Assert-Condition ((Test-Path -LiteralPath $tool)) "未找到 Android 构建工具：$tool"
    }

    $badgingLines = & $aapt2 dump badging $apk 2>&1
    Assert-Condition ($LASTEXITCODE -eq 0) "aapt2 无法读取 APK 的 badging 信息。"
    $badging = $badgingLines -join "`n"
    $packageInfo = Assert-BadgingContract `
        -Badging $badging `
        -Mode $modeValue `
        -ExpectedPackage $packageValue `
        -ExpectedVersionCode $versionCodeValue `
        -ExpectedVersionName $versionNameValue `
        -ExpectedMinSdk $minSdkValue `
        -ExpectedTargetSdk $targetSdkValue

    $manifestLines = @(& $aapt2 dump xmltree --file AndroidManifest.xml $apk 2>&1)
    Assert-Condition ($LASTEXITCODE -eq 0) "aapt2 无法读取 APK 的 AndroidManifest.xml。"
    $resourceLines = @(& $aapt2 dump resources $apk 2>&1)
    Assert-Condition ($LASTEXITCODE -eq 0) "aapt2 无法读取 APK 的资源表。"
    $fileProviderPathLines = @(& $aapt2 dump xmltree --file res/xml/update_file_paths.xml $apk 2>&1)
    Assert-Condition ($LASTEXITCODE -eq 0) "aapt2 无法读取 APK 的 update_file_paths.xml。"
    $ruleLines = @(& $aapt2 dump xmltree --file res/xml/data_extraction_rules.xml $apk 2>&1)
    Assert-Condition ($LASTEXITCODE -eq 0) "aapt2 无法读取 APK 的 data_extraction_rules.xml。"

    Assert-ManifestContract -ManifestLines $manifestLines -ResourceLines $resourceLines -Mode $modeValue -ExpectedPackage $packageValue
    Assert-FileProviderPathsContract -PathLines $fileProviderPathLines
    Assert-DataExtractionRules -RuleLines $ruleLines
    Assert-BundledDocuments -Apk $apk

    $apkHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $apk).Hash
    $apkSize = (Get-Item -LiteralPath $apk).Length

    & $zipalign -c -v 4 $apk | Out-Null
    Assert-Condition ($LASTEXITCODE -eq 0) "zipalign 检查失败，APK 未按 4 字节边界对齐。"

    $sign = & $apksigner verify --verbose --print-certs $apk 2>&1
    Assert-Condition ($LASTEXITCODE -eq 0) "apksigner 签名校验失败。`n$($sign -join "`n")"
    $signText = $sign -join "`n"
    $signerMatches = [regex]::Matches(
        $signText,
        "(?im)^Signer #\d+ certificate SHA-256 digest:\s*([0-9A-Fa-f:]+)\s*$"
    )
    Assert-Condition ($signerMatches.Count -gt 0) "未从 apksigner 输出中读取到证书 SHA-256 指纹。"
    $signerSha256s = @($signerMatches | ForEach-Object {
        $_.Groups[1].Value.Replace(":", "").ToUpperInvariant()
    })
    Assert-Condition ($signerSha256s.Count -eq 1) "APK 包含 $($signerSha256s.Count) 个签名者，门禁只接受单签名者。"

    $isDebugCertificate = $signText -match "(?im)^Signer #\d+ certificate DN:\s*CN=Android Debug(?:,|\s*$)"
    if ($modeValue -eq "Release") {
        Assert-Condition (-not $isDebugCertificate) "Release 模式拒绝 Debug 证书，请使用专用发布证书重新签名。"
        Assert-Condition ($signerSha256s[0] -ceq $ExpectedSignerSha256) "Release 证书 SHA-256 不匹配：期望 $ExpectedSignerSha256，实际 $($signerSha256s[0])。"
    } elseif ($signerWasProvided) {
        Assert-Condition ($signerSha256s[0] -ceq $ExpectedSignerSha256) "证书 SHA-256 不匹配：期望 $ExpectedSignerSha256，实际 $($signerSha256s[0])。"
    }

    if ($modeValue -eq "Debug" -and $isDebugCertificate) {
        Write-Warning "该 APK 使用 Android Debug 证书，仅适用于本地调试。"
    }

    "验证模式：$modeValue"
    "期望包名：$packageValue"
    "期望版本：$versionCodeValue / $versionNameValue"
    "APK: $apk"
    "签名证书 SHA-256：$($signerSha256s[0])"
    "APK SHA-256：$apkHash"
    "APK 大小：$apkSize bytes"
    $badgingLines | Select-String "^(package|sdkVersion|targetSdkVersion|uses-permission|application-label:)"
}

if ($MyInvocation.InvocationName -ne ".") {
    Invoke-VerifyRelease @PSBoundParameters
}
