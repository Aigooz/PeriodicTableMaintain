# 维护者指南

## 目录

- `app/src/main/assets/elements_base.json`：1–118 主数据，字段和使用边界见 `DATA_SOURCES.md`。
- `app/src/main/assets/elements_properties.json`：晶格、热学、原子、光谱与磁场等验证字段。
- `app/src/main/assets/elements_extended_properties.json`：60 项材料、电磁、核安全与丰度字段。
- `app/src/main/assets/element_images.json` 与 `images/elements/`：逐图署名和本地 WebP 样品图。
- `app/src/main/assets/isotopes_clean.json`：清洗后的同位素数据。
- `app/src/main/assets/isotope_audit.json`：逐条清洗变更证据。
- `app/src/main/assets/DATA_SOURCES.md`：应用内数据来源说明。
- `THIRD_PARTY_NOTICES.md`、`ISOTOPE_AUDIT.md`：构建时复制为应用 assets，不要只修改 APK 内的副本。
- `app/src/main/java/.../data/`：JSON 解析、摩尔质量和 SQLite 访问。
- `app/src/main/java/.../ui/`：Compose 页面和状态。
- `app/src/main/java/.../update/`：固定 GitHub Release 协议、完整下载、大小和 SHA-256 校验。
- `app/src/main/java/.../widget/`：桌面 Widget；点击通过带显式 action 的 PendingIntent 打开主界面。
- `scripts/create-update-manifest.ps1`、`scripts/publish-github-release.ps1`：生成 `update.json` 并通过 `gh` 发布资产。
- `app/src/androidTest/...`：SQLite 迁移和恢复测试。

## 数据更新

修改元素或同位素资产后，至少运行：

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug --no-daemon
```

资产契约测试会检查元素数量、编号连续性、字段存在性、同位素去重、单位集合、稳定标志一致性、异常值和字段类型。不要为了“看起来完整”补造缺失的原子量、质量、半衰期、Debye 温度或 NFPA 特殊代码；缺失值应保持空值并在 UI 中说明边界。

## 本地数据库

`UserDataStore` 使用版本 2 schema：

- `notes(element_number INTEGER PRIMARY KEY, text TEXT NOT NULL, updated_at INTEGER NOT NULL)`
- `favorites(element_number INTEGER PRIMARY KEY, created_at INTEGER NOT NULL)`
- `preferences(key TEXT PRIMARY KEY, value TEXT NOT NULL)`

旧版无约束表在打开时由 `SQLiteOpenHelper` 事务迁移，按元素保留时间戳最大的一条，时间戳相同则保留较大的 `_id`。不要手工删除或修改迁移失败用户的数据库；UI 提供显式重置入口，但应保留错误提示和重试路径。

用户可见备份使用 `UserDataBackupCodec` 和格式 `periodic-table-maintain-backup` 版本 1。导入会先完整校验，再在单个事务中清空并写入收藏、笔记和偏好；任何写入失败都应整体回滚。SAF 文件选择器不申请旧式存储权限。新建/编辑笔记上限为 10,000 个 UTF-16 单元；旧库迁移和导入单条笔记放宽到 8 MiB，备份文件总上限为 32 MiB。不要混淆这些边界，也不要只放宽其中一层。

未提交笔记另存为应用私有目录 `files/drafts` 下的单份草稿，600 ms 防抖，写入和删除串行化；它不进入 JSON 备份。超长草稿仍完整恢复到内存，只有 `SavedStateHandle` 使用 64 KiB 可恢复长度上限。进程重启恢复、放弃草稿、切换元素和保存完成后的清理都应由 `NoteDraftPersistence` 与 instrumented tests 覆盖。

### 原版 `user_notes.db` 一次性迁移

`scripts/convert_legacy_notes.py` 只转换**已关闭、已复制到可读目录**的原库。脚本要求同目录不存在非空 `-wal`、`-shm` 或 `-journal` 文件，否则应停止原应用后重新复制，不能把运行中数据库当成静止快照。

处理顺序：

1. 在维护版先导出当前备份，保存为基准备份。
2. 确认旧库元素编号。原版常见为 `1..118`，保持默认偏移 `0`；若实际为 `0..117`，使用 `--element-offset 1`。
3. 执行转换并核对输出的笔记数量、元素编号、文本和 SHA-256。
4. 在维护版导入输出文件，逐条检查旧笔记、收藏、主题和网格偏好。
5. 原始数据库和基准备份至少保留到迁移验收完成；不要删改原库。

同一元素在基准备份和旧库中都有内容时，默认 `--conflict-policy newest` 保留时间较新的记录；可用 `legacy` 或 `base` 强制选择。旧库没有 `timestamp` 时使用源文件修改时间，也可通过 `--timestamp-ms` 指定。转换器保留原笔记的 HTML 标记，不擅自做富文本降级。

Python 转换器属于维护工具，不进入 APK 运行时；应用本身不会扫描其他应用私有目录，也不会申请相关权限。

主工程已包含 Gradle 8.9 Wrapper。若中文路径仍导致构建工具的 argfile 编码问题，可复制到 ASCII 目录后运行同一个 `gradlew.bat`，最终验证以主工程和交付 APK 为准。

## UI 约束

- 底栏使用 Material 3 `NavigationBar`，不要退回到固定高度的普通 `BottomAppBar`。
- 列表符号框使用 `ListSymbolBadge`，尺寸随 `fontScale` 增长；固定 `44.dp` 会截断双字母符号。
- 详情页属性行在 `fontScale > 1.3` 时使用上下排列；不要把标签固定在约占 45% 宽度的单行里。
- 详情页同位素区在 `fontScale > 1.3` 时使用带标签的卡片；普通字号可保留横向滚动表格。
- 详情页顶栏在大字号时使用单行“元素名 · 符号”；Hero 使用内容驱动的最小高度，不要恢复固定高度。
- 小屏周期表在大字号时使用横向滚动大单元格，不要通过隐藏周期表入口来“解决”换行。
- 晶胞 Canvas 只表示晶系/结构原型，必须保留“结构示意”说明；没有可靠原子坐标时不得冒充真实晶体模型。
- 计算错误必须绑定输入框的 `isError`、语义 `error` 和 `supportingText`，不要只显示旁白。

## 安全与发布

- Widget 与主表内部共享元素跳转；`MainActivity` 只接受显式 action，且只把 `elementNumber` 当作 1–118 的选择提示，不对它授予额外数据能力。
- Debug 构建的 `PreviewActivity` 已通过 source-set manifest 的 `tools:node="remove"` 移除；发布门禁仍要检查最终合并 Manifest。
- `scripts/verify-release.ps1` 会核对 `allowBackup=false`、`fullBackupContent=false`、备份规则目标与精确排除域、Widget metadata 目标及完整 action 集合；相关负向夹具由 `scripts/tests/verify-release.Tests.ps1` 覆盖。
- 禁止重新引入 Firebase、自动轮询更新、远程图片 URL、日志中的笔记内容、外部存储或唤醒锁权限。网络权限只允许服务固定 `Aigooz/PeriodicTableMaintain` GitHub Releases 更新。
- 更新 APK 不得设置人为文件大小上限、总时间熔断或速度淘汰阈值。清单中的精确字节数是完整性边界，不是大小熔断。只能因网络、磁盘、完整性校验、用户取消或系统安装失败而停止；完整下载后必须校验 `applicationId`、`versionCode`、`versionName`、证书指纹、资产名、字节数和 SHA-256，再由 Android 系统执行安装校验。
- GitHub 重定向必须逐跳校验；只允许固定 GitHub Release 主机及其官方资产域，并禁止降级为 HTTP。元数据可有独立的小上限，不得把该上限应用到 APK 本体。
- FileProvider 必须保持 `exported=false`、`grantUriPermissions=true`，authority 必须为当前包名加 `.update_files`，只允许 `cache-path` 的 `updates/`。
- 当前工程没有 release keystore。正式发布必须独立注入签名配置，并确认 `apksigner` 不显示 `CN=Android Debug`。
- 不要提交 keystore、口令、Firebase token、API key 或签名私钥。

## 验证顺序

1. `:app:testDebugUnitTest`
2. `python -B -m unittest discover -s scripts\tests -p "test_convert_legacy_notes.py" -v`
3. `:app:connectedDebugAndroidTest`（只影响 Debug 测试设备）
4. `:app:lintDebug`
5. `:app:assembleDebug` 和 `:app:assembleDebugAndroidTest`
6. `pwsh -NoProfile -ExecutionPolicy Bypass -File .\scripts\tests\verify-release.Tests.ps1`（要求 PowerShell 7）
7. `pwsh -NoProfile -ExecutionPolicy Bypass -File .\scripts\tests\update-manifest.Tests.ps1`
8. `pwsh -NoProfile -File .\scripts\verify-release.ps1 -Mode Debug -ApkPath <debug-apk>`
9. `pwsh -NoProfile -File .\scripts\verify-release.ps1 -Mode Release -ApkPath <release-apk> -ExpectedVersionCode <code> -ExpectedVersionName <name> -ExpectedSignerSha256 <fingerprint>`（仅正式签名包）
10. 模拟器的字体/横屏/Widget/笔记/搜索、草稿进程恢复、备份导出/导入、GitHub 更新完整下载与系统安装验收

`verify-release.ps1` 未传版本参数时默认核对 `12` / `2.1.7`（Debug 与 Release 共用语义化版本号，规则见 `VERSIONING.md`）；发布其他版本时应显式传入 `-ExpectedVersionCode` 和 `-ExpectedVersionName`。

对真实设备进行 TalkBack 检查；没有实际启用读屏时，不要声称无障碍流程已通过完整验收。

Debug 和 Release 门禁还会确认 APK 内 `assets/DATA_SOURCES.md`、`assets/THIRD_PARTY_NOTICES.md`、`assets/ISOTOPE_AUDIT.md` 均存在、非空且可读。正式发布前仍需完成 NuDat 再分发授权、SBOM/完整依赖许可清单和独立 release 签名。
