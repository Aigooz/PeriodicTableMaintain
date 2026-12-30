# 第三方许可与数据使用边界

本文件记录维护版的依赖、数据和发布责任。它不是法律意见，也不改变上游许可。当前 GitHub 公开渠道只提供明确标注的 Debug 测试构建，不能视为正式生产分发，也不能替代逐项权利确认。

## 发布阻断

- IAEA NuDat 快照的逐条再分发许可尚未确认。取得书面授权或确认适用条款前，不要公开发布包含 `nuclide_reference_authority.json` 派生数据的正式包。
- 工程自身未声明许可证。作者或权利人必须独立选择并添加项目许可证，不能由维护者代选。
- Release keystore、证书指纹和正式发布渠道尚未配置；Debug 证书不能作为正式签名。
- GitHub 上的 Debug 测试 Release 用于验证应用内更新链路。它不会清除上述第三方数据再分发风险；正式生产发布仍应取得必要授权或替换高风险数据。

## 运行时依赖

当前 APK 会随包附带本文件、`DATA_SOURCES.md` 和 `ISOTOPE_AUDIT.md`。Gradle 合并 AAR 时主要保留 `META-INF` 的版本元数据，不能据此假定所有上游 LICENSE/NOTICE 都已完整打包；发布前应生成完整依赖树和 SBOM，并逐项核对 Apache-2.0、BSD、MIT 等通知要求，再合并成正式 NOTICE 交付物。

常用本地检查：

```powershell
.\gradlew.bat :app:dependencies --configuration debugRuntimeClasspath
```

## 更新网络与安装

- 默认数据浏览保持离线。只有用户主动点击“检查更新”时，应用才访问 `https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/latest` 和该仓库的 GitHub Release 资产。
- GitHub 会按自身隐私政策接收常规 HTTP 请求信息，例如 IP 地址、User-Agent 和请求时间。应用不附带账号、设备唯一标识、笔记、收藏或分析 ID。
- 下载器不使用第三方分析或广告 SDK，不设置人为 APK 大小上限、总下载时限或速度淘汰阈值。APK 完整下载后核对字节数、SHA-256、包名和版本，再交给 Android 系统安装器。
- 安装权限只用于用户手动确认的更新；FileProvider 不导出，并且只暴露应用私有缓存中的 `updates/` 目录。
- GitHub Release 和 API 受 GitHub 服务条款、可用性与限流策略约束。应用不内置回退下载站。

## 数据来源

- NUBASE2020：CC BY 3.0；再分发应保留 Kondev et al., Chin. Phys. C 45, 030001 (2021), DOI `10.1088/1674-1137/abddae` 的作者、标题、期刊引用和 DOI。
- IAEA NuDat：用于质量、半衰期和基态身份；本地快照未附逐条再分发许可，是正式发布阻断项。
- CIAAW / IUPAC：标准原子量，使用前复核当前条款和版本。
- PubChem PUG REST：电子排布、电负性、熔点、沸点、密度等字段，使用前复核 PubChem 当前条款。
- Taha Ahmed, *Properties of the elements*：固定快照按 CC BY 4.0 署名，DOI `10.6084/m9.figshare.1295585.v1`；上游编译来源仍需在公开发布前单独核验。
- Mendeleev open element database：代码仓库为 MIT，但字段元数据引用 CRC Handbook、Slater 1964、Cordero 2008 等上游材料；MIT 声明不自动清除这些数据本身的权利，公开发布前仍需逐字段核验。
- ASE elemental reference states：仓库按 LGPL-2.1-or-later 提供，但代码许可证不当然覆盖其参考表和上游教材数据的再分发权。
- NIST Atomic Spectra Database v5.12 / SRD 78：工程保留查询来源、观测谱线与 DOI；离线再分发许可尚未确认，是正式发布阻断项。
- NIST Computational Chemistry Comparison and Benchmark Database（CCCBDB）SRD 101 Release 22（2022-05）：用于 `molecular_dipoles.json` 中 40 种常见分子的偶极矩教学摘录，单位为 Debye，换算为 `1 D = 3.335641×10⁻³⁰ C·m`。查询来源为 <https://cccbdb.nist.gov/diplistx.asp>，单位说明为 <https://cccbdb.nist.gov/dipunitsx.asp>。本应用不复制完整数据库，也不表示 NIST 认可本项目；正式公开发布前需复核 CCCBDB 当前使用与再分发条款。
- 元素名称、符号和分类来自原 APK 的静态解析；这些字段的独立再分发边界仍需权利人确认。
- 化学物质与化学式索引：`compound_references.json` 是工程维护的 72 种教育性离线索引，包含 O₂、O₃、N₂ 等单质；中文简介、用途和安全提示为独立撰写的简短内容，未复制 PubChem、百科或厂商目录的正文、图片或实验数据。2026-12-01 使用 PubChem PUG REST 对英文名/分子式身份做过检索性交叉核对，但 PubChem 记录可能混合政府数据与贡献者数据，正式发布前仍需逐条复核记录级条款；文件内 `license` 明确标为 `TBD`，本索引不宣称已获得 PubChem 数据集的再分发许可。

更完整的字段约定与逐条来源见 [DATA_SOURCES.md](app/src/main/assets/DATA_SOURCES.md) 和 [ISOTOPE_AUDIT.md](ISOTOPE_AUDIT.md)。`elements_extended_properties.json` 的 `metadata.sources` 内还保留每个来源的固定快照、许可文本和逐字段来源映射。

## 元素样品图片

- 图片索引和逐图 attribution 来自 Bowserinator/Periodic-Table-JSON 的固定提交 `a4859536499c2cb7ddf2666d8273e4ec98084d0a`，仓库为 <https://github.com/Bowserinator/Periodic-Table-JSON>。该数据集整体按 [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) 提供；由该数据集字段生成的 `element_images.json` 元数据应保留数据集署名、来源链接和相同许可条件。
- 本地 Hero 图覆盖原子序数 1–104，位于 `app/src/main/assets/images/elements/001.webp` 至 `104.webp`。这些 WebP 是对公开源图进行中心裁切、缩放和重新编码后的衍生版本，不是上游原图的无损副本；逐图标题、真实 `sourceUrl`、完整 attribution 和许可见 `app/src/main/assets/element_images.json`。
- Wikimedia Commons 原图按逐图记录混合使用 Public domain、CC BY 1.0/2.0/3.0、CC BY-SA 2.5/3.0/4.0 等许可。再分发时必须保留 JSON 中的作者、许可和来源；对 CC BY-SA 源图制作的裁切/缩放 WebP 应按对应 CC BY-SA 版本或兼容许可传播。当前受限网络下，部分 Wikimedia 直链不可达或已返回 404，构建脚本通过 `wsrv.nl` 仅作公开图片传输/缓存，并在回退时记录真实图片 URL。
- Images of Elements 托管的图片按 [CC BY 3.0 Unported](https://creativecommons.org/licenses/by/3.0/) 提供，并按元素页外链署名。数据集中有 36 张图的原始 URL 不可用，或上游记录缺少明确许可；这些记录已替换为同一数据集署名字段所指向的 Images of Elements 公开图片。相应 JSON 同时保留实际图片 URL、元素页和原始上游记录，不能误称为原 Wikimedia 文件。
- 原子序数 105–118 没有可核验的公开样品照片。`element_images.json` 对这些记录的 `assetPath` 留空，`title` 明确为 `No public sample photograph`；APK 不应把数据集中的 `transactinoid.png` 通用占位图包装成样品照片。
- 上游 attribution 是单行摘要，不等同于权威许可清单；公开分发前仍应逐图核对源页面，并复核肖像、商标、实物摄影场地及数据库权利。本段不构成法律意见。

## 安全材料

原始 APK、`REA_ARTIFACT/` 和解包目录可能包含 Firebase 配置、远程图片 token、个人联系方式和反编译代码。公开仓库或发布包不得原样包含这些材料；只交付脱敏结论、必要摘录和哈希。

## 字体资源

- Open Sans（`opensans_regular.ttf`、`opensans_medium.ttf`、`opensans_semi_bold.ttf`、`opensans_bold.ttf`）用于正文与界面文字，按 [SIL Open Font License 1.1](https://openfontlicense.org/) 分发。该字体取自原应用解包产物 `res/font/`，仅用于还原参考应用的中文/西文排版。
- Nunito SemiBold（`nunito_semibold.ttf`）用于元素符号显示，按 [SIL Open Font License 1.1](https://openfontlicense.org/) 分发，来源同上。

两套字体均为可自由再分发的开源字体；发布时如替换或新增字重，应同步更新本段并保留各自的许可证文本。
