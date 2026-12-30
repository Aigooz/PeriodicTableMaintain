# 元素周期表维护版

这是一个基于原 `元素周期表专业版.apk` 静态 REA 结果重建的独立维护工程。它保留 1–118 号元素的核心离线浏览能力，并修复了原始包中可确认的结构、权限、隐私和本地数据问题。

## 当前范围

- 周期表网格与列表、搜索、分类筛选、收藏、完整分区元素详情和对比。
- 详情页包含电子层图、相态图、晶系/晶格示意、元素谱线、60 项扩展物性、NFPA 四象限、同位素、笔记与来源署名。
- 1–104 号元素随包提供可追溯的本地样品图；105–118 号没有可核验的公开样品照片，使用明确标注的原子示意图形，不伪造实物照片。
- 本机笔记、SQLite 收藏/笔记数据库、主题和显示方式持久化；未提交笔记会防抖写入单份草稿并在进程重启后恢复。
- 化学计量计算台：质量/物质的量/粒子数双向换算，溶液浓度、稀释、理想气体、pH、产率、限制试剂、质量分数与 ppm。
- “化学”离线索引：72 种常用有机/无机化学物质，可按化学式、中文名、英文名和别名检索，并从物质卡片直达摩尔质量计算。
- 4 种周期表视图：IUPAC 18 族表、短式表、分组长式表和列表；默认 IUPAC，可在设置中切换，镧系/锕系可折叠展开。
- 周期表支持捏合缩放而不显示放大按钮，格子数据可在相对原子质量、电子层、电负性、密度、熔点、沸点、原子半径、共价半径和第一电离能之间切换。
- 可按原子序数、相对原子质量、质子/电子/代表性中子数、原子半径、共价半径、电负性、液态密度、密度、布氏硬度、莫氏硬度、第一电离能、熔点、沸点和中子截面排序。
- 清洗后的 3385 条同位素数据展示与跨元素同位素搜索，以及普通桌面 Widget。
- 112 条按 14 类组织的教学反应样本和任意合法化学方程式配平器；配平器只核对用户给定方程的元素与电荷守恒，不推断产物、条件、机理或产率。术语词典覆盖原子分子、化学键、热力学、电化学、有机与分析化学。
- 15 张交互式实用参考表：电负性、第一电离能、电子排布、元素发射光谱、酸碱指示剂、定性检验、溶解性矩阵、烷烃、多环芳烃、标准电极电位、标准还原半反应序、元素级中子截面（条件未区分）、普适常数、分子电偶极矩和元素密度概览；另有独立的化学术语词典。
- 核心浏览与数据依赖本地 assets；更新检查会访问固定 GitHub Releases，另可按 `update.json` 中声明的 HTTPS 镜像尝试下载 APK。
- 软件内更新支持自动/手动检查版本、镜像与 GitHub 回退下载、完整大小/SHA-256 校验和调用 Android 系统安装器。
- APK 随包附带 `DATA_SOURCES.md`、`THIRD_PARTY_NOTICES.md` 和 `ISOTOPE_AUDIT.md`，可在“关于与隐私”中阅读。

维护版不是原 APK 的无损全功能复刻。原应用的远程 locale split、Firebase 分析及其他未公开授权内容没有移植。反应库是经过追溯的常用教学子集，不是对所有有机与无机反应的穷举；应用提供通用配平器处理用户输入的合法方程式。远程图片管线改为离线图片资产；原 APK 的无授权晶体动画素材没有直接复制，维护版只对来源明确且结构原型可核验的晶胞绘制示意。

## 软件内更新

固定更新源：

- 仓库：<https://github.com/Aigooz/PeriodicTableMaintain>
- 最新 Release API：`https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/latest`
- Release 资产：`update.json` 与 `periodic-table-maintain-debug.apk`

当前应用会在启动约 1.2 秒后检查更新；如果上次成功检查距今不足 24 小时，则跳过。用户也可在“关于与隐私”中主动点击“检查更新”。自动检查失败时不会弹出下载页，手动检查失败会显示具体原因。检查阶段读取最新非草稿、非预发布 Release 和 `update.json`，按 `versionCode` 判断是否有新版本；`2.0.0` 的 versionCode 4 能发现并下载 versionCode 5 的 `2.1.0`。

`update.json` 可选择提供 `downloadMirrorUrl`（单个字符串）或 `downloadMirrorUrls`（字符串数组）。镜像必须是非 GitHub 的公开 DNS 域名、HTTPS、默认 443 端口，且不得包含用户信息、查询参数或片段；如构建配置了 `UPDATE_MIRROR_HOST`，镜像域名还必须与其完全一致。下载顺序是清单中的镜像、GitHub Release 资产、GitHub API 资产回退；重定向同样受 GitHub 和本次已验证镜像主机限制。仓库不内置任何第三方镜像地址。

下载阶段不设置人为 APK 大小上限、总下载时限、超时竞速或速度淘汰阈值；对至少 4 MiB 且服务器支持字节范围的 APK 使用 4 路 HTTP Range 并行下载，任一并行链路真实失败时清理进度并顺序重试。镜像失败会继续尝试下一个来源。APK 完整落盘后先核对资产名、精确字节数和 SHA-256，再读取 APK 本体的实际包名、`versionCode`、`versionName` 和签名证书集合；全部匹配后才交给系统安装器，由 Android 再执行一次签名和升级校验。

清单 `schemaVersion` 仍为 1。新客户端把缺失 `schemaVersion` 的旧清单视为 schema 1，未知字段忽略，因此当前清单新增可选镜像字段不会影响 versionCode 4 的旧客户端。

首次从 `1.0.0` 升级需要手动安装一次带更新入口的 `1.1.1`。从该版本起，后续同包名、同签名 Debug 测试包可在应用内更新。不同 Debug 证书仍会被 Android 拒绝覆盖安装。

## 原版笔记迁移

维护版使用独立包名，不能直接读取原应用私有目录中的 `user_notes.db`。工程提供只读转换工具 `scripts/convert_legacy_notes.py`：

- 原库只以 SQLite `mode=ro&immutable=1` 打开；转换前后会核对 SHA-256，任一变化都会拒绝输出。
- 默认假定元素编号为原版常见的 `1..118`；若库内是 `0..117`，显式加 `--element-offset 1`。
- 先用维护版“导出备份”生成基准备份，再通过 `--base-backup` 合并，可保留当前收藏、外观偏好和非冲突笔记。
- 输出采用临时文件、回读校验和原子替换；默认拒绝覆盖现有文件，确认后才可加 `--force`。

```powershell
python -B .\scripts\convert_legacy_notes.py `
  --source .\user_notes.db `
  --base-backup .\maintain_backup.json `
  --output .\legacy_notes_migration.json
```

若没有提供基准备份，输出只含旧笔记，导入时会按维护版备份语义清空并替换收藏与偏好。无论是否提供基准备份，导入前都应再次确认提示并保留原始数据库副本。

## 身份与分发边界

- Debug 包名：`io.github.periodictable.maintain.debug`
- 源码中的发布包名：`io.github.periodictable.maintain`
- 当前 Debug 版本：`12 / 2.1.7`（版本号遵循语义化版本 `主.次.修订`，Debug 与 Release 共用版本号，靠 `.debug` 包名区分；规则见 [VERSIONING.md](VERSIONING.md)）
- 当前交付物是 **Debug 签名**，只用于本地评审和测试。
- 它使用独立签名、独立包名，不能覆盖安装、升级或以原 `august.mendeleev.pro` 身份发布。
- 不同机器或 CI 生成的 Debug 证书可能不同；只有同一证书签出的 `.debug` 包才能覆盖升级。
- 若要正式发布，需要在安全环境中配置独立 release keystore，并重新做发布门禁检查；不得把 Debug 证书当正式证书。
- 公开 GitHub Release 目前只发布明确标注的 Debug 测试包；仓库未声明项目许可证，不能把源码默认视为开源许可授权。

## 构建与验证

工程使用 JDK 17、Gradle 8.9、Android SDK 36/build-tools 36.0.0。为避免中文路径导致 Gradle argfile 编码问题，建议复制到纯 ASCII 路径后构建：

```powershell
$source = (Resolve-Path .).Path
$buildRoot = Join-Path $env:TEMP "PeriodicTableMaintain-build"
robocopy $source $buildRoot /MIR /XD .gradle .kotlin build app\build dist /NFL /NDL /NJH /NJS
Push-Location $buildRoot
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest --no-daemon
Pop-Location
```

Debug 产物静态门禁：

```powershell
.\scripts\verify-release.ps1 `
  -Mode Debug `
  -ApkPath .\app\build\outputs\apk\debug\app-debug.apk
```

默认 Gradle 配置不会生成已签名 release APK。Release 门禁必须显式提供实际签名包路径、发布证书 SHA-256 和版本信息：

```powershell
.\scripts\verify-release.ps1 `
  -Mode Release `
  -ApkPath <signed-release.apk> `
  -ExpectedVersionCode <version-code> `
  -ExpectedVersionName <version-name> `
  -ExpectedSignerSha256 "<64-hex-release-certificate-sha256>"
```

该脚本直接读取最终 APK：检查包名、SDK 级别、权限白名单、`PreviewActivity`、组件导出状态、随包许可/来源/审计文档、ZIP 对齐和 APK 签名。Release 模式会拒绝 `.debug` 包名、Debug 证书和 `android:debuggable=true`。

合并 Manifest 会包含：

- 应用声明的 `RECEIVE_BOOT_COMPLETED`，只用于 Widget 在开机后恢复每日刷新。
- 仅用于用户主动 GitHub 更新的 `INTERNET` 和 `REQUEST_INSTALL_PACKAGES`。
- AndroidX 生成的同签名动态广播权限。
- 不导出的 `androidx.startup.InitializationProvider`。
- 不导出、仅暴露 `cache/updates/` 的 `androidx.core.content.FileProvider`。
- 由 AndroidX Profile Installer 提供、受系统 `android.permission.DUMP` 保护的 `ProfileInstallReceiver`；应用没有后台 Service。

更新清单和 Release 发布可复现执行：

```powershell
.\scripts\create-update-manifest.ps1 `
  -ApkPath .\dist\periodic-table-maintain-debug.apk `
  -VersionCode 12 `
  -VersionName 2.1.7 `
  -ReleaseNotesPath .\release-notes\v2.1.7.md

.\scripts\publish-release-safe.ps1 `
  -Tag v2.1.7 `
  -VersionCode 12 `
  -VersionName 2.1.7 `
  -Mode Debug `
  -ApkPath .\dist\periodic-table-maintain-debug.apk `
  -ReleaseNotesPath .\release-notes\v2.1.7.md `
  -ExpectedSignerSha256 $env:DEBUG_CERT_SHA256 `
  -DryRun
```

安全发布脚本要求工作树干净、标签已存在并指向当前 `HEAD`、APK/清单/版本/包名/证书逐项一致。先执行 `-DryRun`；只有门禁全部通过后才移除该参数。生产发布必须使用 `-Mode Release` 和 release 证书，不能复用 Debug 签名。详细流程见 [docs/release-delivery.md](docs/release-delivery.md)。

## 原始 APK 的边界

原始 APK 只完成了静态 REA、反编译、资源/SQLite 检查和 APK 签名/对齐检查。没有启动原始 APK、抓包、真机 UI 矩阵或完整 TalkBack 自动测试，因此不能把静态路径写成运行时已观察行为。

详细证据见父目录的 `REA_ARTIFACT/分析报告.md`，数据清洗见 [ISOTOPE_AUDIT.md](ISOTOPE_AUDIT.md) 与 [app/src/main/assets/DATA_SOURCES.md](app/src/main/assets/DATA_SOURCES.md)。

## 交付

当前受测 Debug APK 会复制到 `dist/周期表维护版-debug.apk`，旁边不应把 Debug 产物命名为 release 或正式版。GitHub Release 资产使用固定英文名 `periodic-table-maintain-debug.apk`。每次交付都应重新计算 SHA-256 并记录对应源码版本：

```powershell
Copy-Item .\app\build\outputs\apk\debug\app-debug.apk .\dist\周期表维护版-debug.apk -Force
Get-FileHash .\dist\周期表维护版-debug.apk -Algorithm SHA256
```

本轮交付的完整测试数量、APK 哈希、证据路径和未执行项见 [VERIFICATION.md](VERIFICATION.md)。
