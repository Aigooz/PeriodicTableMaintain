# 验证记录

## 构建与自动化验证

本轮验证日期：2026-12-01。构建直接在项目目录完成。

| 检查 | 结果 |
| --- | --- |
| `:app:testDebugUnitTest` | 120 项通过，0 失败、0 错误、0 跳过（18 个测试套件） |
| `:app:connectedDebugAndroidTest` | 20 项通过，0 失败、0 错误、0 跳过 |
| `:app:lintDebug` | `No issues found.` |
| `:app:assembleDebug`、`:app:assembleDebugAndroidTest` | 通过 |
| `scripts/tests/verify-release.Tests.ps1` | 22 项通过 |
| `scripts/tests/update-manifest.Tests.ps1` | 1 项通过 |
| `scripts/verify-release.ps1 -Mode Debug` | 通过 |
| `test_convert_legacy_notes.py` | 6 项通过 |

插桩测试运行在既有 API 35 AVD `Codex_Standard_API35`（`emulator-5554`）上。测试结束后已恢复系统字号 `1.0`，并逐个恢复验收期间临时停用的测试应用；未删除这些应用的数据。

## 交付 APK

- 路径：`dist/周期表维护版-debug.apk`
- 包名：`io.github.periodictable.maintain.debug`
- 版本：`3 / 1.1.1-debug`
- 目标 SDK：36
- 大小：`21740157` bytes
- SHA-256：`9A48D934CD0E3F2EAA3785F089671EBB615E7143C0E3F3BE0D4A787520ACA88A`
- 签名：Android Debug RSA 2048，APK Signature Scheme v1 与 v2 验证通过

这是 **Debug 签名**，只用于本地评审和测试，不是正式发布包。

## 资源与功能核对

- `element_images.json` 共 118 条记录；1–104 号有 104 条本地 WebP 引用，文件逐条存在，无缺失。
- 105–118 号没有可核验的实物照片，详情页显示原子示意图形并明确标注为示意图，不伪造照片。
- 详情页保留 15 个信息区块：电子层、元素概览、基础物性、热力学、原子与化学、晶体与晶格、发射光谱、电磁性质、材料与力学、电化学、核性质、环境丰度、同位素、笔记、数据与图片署名。
- 电子层使用 Canvas 图形展示；晶体页按晶系绘制通用晶胞示意，支持 BCC、FCC、金刚石、HCP 和石墨双层蜂窝，并明确说明晶胞图不代表真实原子坐标、键长或晶胞尺寸。
- NFPA 第四象限和特殊危害字段已接入 UI；缺少可靠来源的值保持空值，不自行推断。
- `compound_references.json` 共 72 种化学物质：无机 36 种、有机 36 种；ID 唯一，所有化学式均通过现有摩尔质量解析器。
- “化学”页支持化学式、中文名、英文名和别名检索，支持无机/有机筛选，并可从卡片直接带入摩尔质量计算。
- 五水硫酸铜不使用无水式 `CuSO4` 作为别名；氧气不再使用会与过氧化氢混淆的“双氧”别名。O₂、O₃、N₂ 计入“化学物质”而非“化合物”。
- 物理状态、简要用途和安全提示是教育性索引内容；`compound_references.json` 的内容许可标记为 `TBD`，正式发布前仍需权利复核。

## 模拟器人工验收

## 软件内更新验收

- 固定发布源：`Aigooz/PeriodicTableMaintain` 的 GitHub Releases。
- 仅在用户点击“检查更新”时访问网络；启动、小组件和后台流程不会自动轮询。
- APK 下载不使用大小上限、总下载时长限制或速度淘汰阈值；下载连接和读取超时为无限。
- 下载过程逐跳校验 HTTPS 与 GitHub 官方主机，允许 `release-assets.githubusercontent.com` 等 Release 资产域。
- 完整下载后核对资产名、精确字节数、SHA-256、APK 内实际包名、`versionCode`、`versionName` 和签名证书集合，再交给 Android 系统安装器。
- FileProvider 仅暴露 `cache/updates/`；权限页返回、安装器返回、缓存丢失和取消后重试均有恢复路径。
- 更新协议单测 14 项通过。
- GitHub `/releases/latest` 返回 `v1.1.1`；Release 为正式发布状态，包含且仅包含 `periodic-table-maintain-debug.apk` 与 `update.json`。APK 资产为 `21740157` bytes、SHA-256 `9a48d934cd0e3f2eaa3785f089671ebb615e7143c0e3f3be0d4a787520aca88a`。
- 2026-12-01 在既有 API 35 AVD `Codex_Standard_API35`（`emulator-5554`）完成真实端到端升级：从 `1.1.0-debug (2)` 点击“检查更新”，发现 `1.1.1-debug (v1.1.1)`，下载完整 APK 并通过应用内大小、SHA-256、包名、版本与签名预检；首次点击安装进入系统“允许安装未知应用”页，授权返回后由系统安装器确认升级。
- 系统安装成功后版本为 `3 / 1.1.1-debug`；`firstInstallTime` 始终为 `2026-11-30 18:26:45`，说明是原位覆盖升级而非全新安装，应用数据目录未清除。再次点击“检查更新”显示“已是最新版本。”

更新端到端截图位于 `evidence/update-e2e/`：

- `10-about-page.png`
- `12-check-result.png`
- `13-download-start.png`
- `14-download-progress.png`
- `16-system-installer.png`
- `17-system-installer-stage.png`
- `18-post-install.png`
- `21-updated-about.png`
- `22-already-latest.png`

在 `emulator-5554` 上使用显式 action `io.github.periodictable.maintain.action.OPEN_ELEMENT` 直达元素详情，分别检查 1.0 与 2.0 系统字号：

- 1.0 字号首页完整显示 18 族和镧系/锕系。
- 2.0 字号首页使用可横向滚动的 60×96dp 大单元格，保留周期表/列表切换，不显示无效的缩放按钮。
- 2.0 字号氢详情顶栏单行显示“氢 · H”，Hero、相对原子质量和电子层指标没有截断。
- Fe 体心立方图顶部 `a/b/c` 轴标签已分离。
- C 石墨结构显示双层蜂窝示意。
- H 的低温参考相、Hg 的液态与低温柔态参考结构、105 号无实物图回退均已实机检查。
- 化学页搜索 `H2O` 时水位于首位；`NaCl` 返回氯化钠，有机筛选返回 36 种物质。
- 搜索 `C2H5OH` 返回乙醇，点击“计算摩尔质量”后计算器自动带入该式并显示 `46.0653 – 46.0716 g/mol`。
- 2.0 字号下“化学物质与化学式”标题、搜索框、筛选条和五项底栏均无截断或重叠。

最终截图位于 `evidence/detail-redesign/`：

- `59-main-final.png`
- `60-fe-final-hero.png`
- `61-fe-crystal-final.png`
- `63-c-graphite-final.png`
- `64-main-font2-final.png`
- `65-h-font2-final.png`

化学检索截图位于 `evidence/chemistry/`：

- `23-chemistry-final-1x.png`
- `24-chemistry-final-2x.png`
- `26-calculator-final.png`

## 仍待或未执行

- Debye 温度仍为 `0/118` 可追溯覆盖；完整六参数晶胞与部分热力学字段的来源覆盖不足，未用估算值或未授权表格补齐。
- NFPA 特殊危害代码仍为 `0/118` 可追溯覆盖，UI 已支持，但没有可靠来源时保持空白。
- 晶体 Canvas 是晶系结构示意，不是从授权原子坐标数据生成的真实晶体可视化。
- 化学物质索引是教育性离线集合，不替代实验、医疗、危险品处置或精密分析资料；同一化学式可能对应多个异构体或水合状态。
- NIST ASD 离线再分发、Taha 上游编译来源、Mendeleev 字段上游权利、ASE 参考表权利以及 Bowser/PubChem 记录级许可仍需在正式发布前逐项确认。
- 未构建、签名或分发 release APK。
- GitHub 软件内更新当前为 Debug 测试通道，使用 Android Debug 证书；不能视为正式生产发布通道。正式发布前仍需独立 Release keystore 和签名迁移方案。
- 未执行完整 TalkBack 语音顺序、焦点落点和真实手势测试。
- 未执行依赖 CVE 扫描、SBOM 生成或所有 Android API 级别的设备矩阵。
- 未验证 Widget 在桌面实际添加、点击和跨午夜刷新中的完整端到端表现。
