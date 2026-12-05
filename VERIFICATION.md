# 验证记录

## 最近一次源码检查

验证日期：2026-12-05。

| 检查 | 结果 |
| --- | --- |
| `:app:testDebugUnitTest` | 222 项通过，0 失败、0 错误、0 跳过 |
| `:app:connectedDebugAndroidTest` | 21 项通过，0 失败、0 错误、0 跳过；API 35 既有 AVD `emulator-5554` |
| `:app:lintDebug` | `No issues found.` |
| `:app:assembleDebug`、`:app:assembleDebugAndroidTest` | 通过 |
| 周期表文字布局缓存 | 各元素格的文字测量现在由绘制缓存复用，保留点击、缩放和无障碍语义 |
| 设置文案 | 隐私与更新说明改为中文功能表述，保留项目标识 |
| 冷启动对照 | 同一 AVD 下旧包 5 次中位数 1378 ms，新包 5 次中位数 1277 ms；仍有波动，未视为优化完成 |
| `scripts/tests/verify-release.Tests.ps1` | 22 项通过 |
| `scripts/tests/update-manifest.Tests.ps1` | 1 项通过 |
| `python -B scripts/tests/test_convert_legacy_notes.py` | 6 项通过 |
| `scripts/verify-release.ps1` | Debug APK 静态门禁通过，版本 `4 / 2.0.0-debug`，包名、权限、组件、签名、ZIP 对齐和随包文档检查通过 |

所有列出的 Android 检查均在最终源码上运行。PowerShell 发布门禁、更新清单和笔记迁移测试也通过。

## 设备抽查

- 在字号 1.0、深色模式下检查周期表与元素详情。镧系和锕系均能分别折叠、展开。
- 电子图明确说明是玻尔式简化电子层示意，不代表真实电子轨道或概率云。硅显示电子层 `2、8、4`；铀显示 `2、8、18、32、21、9、2`。
- 元素无障碍树包含中文标题、电子层说明、质子数和代表性中子数。
- 旧交付 APK 冷启动采样为 1450、1204、1303、1378、1407 ms；更新 APK 为 1823、1298、1219、1277、1189 ms。中位数从 1378 ms 降至 1277 ms；样本量有限且首轮波动明显，冷启动优化仍需继续。
- 验收未导出或上传截图；使用本机测试结果完成核验。
- 验收使用的字号已恢复为 1.0。曾暂时停用的 `com.nasoft.socmark` 和 `com.ai.rankboard` 已恢复启用。
- 首页 IUPAC 周期表及镧系、锕系展开状态可见；周期表支持双指缩放。
- 设置页保持四种表格形式选择和属性下拉菜单；设置进入参考工具后可返回设置。
- 在设备上检查了参考工具目录与谱线视图。轨道组态表的轨道记法另由单元测试覆盖。
- 晶胞绘图有结构原型、共享占位数和结构示意的源码/单测覆盖；本轮没有逐元素检查全部晶体画面。

## Debug APK 状态

- 项目构建产物：`app/build/outputs/apk/debug/app-debug.apk`
- 版本：`4 / 2.0.0-debug`
- 包名：`io.github.periodictable.maintain.debug`
- `targetSdk`：36
- SHA-256：`173F269F28F5F86DF27FBF2D607AD19182E6F8444322482951E353963FDABCFB`
- `dist/周期表维护版-debug.apk` 与 `dist/periodic-table-maintain-debug.apk` 均已更新为同一 APK，大小为 `22,198,347` 字节。

这是 Debug 签名测试包，不是正式生产发布包。正式发布仍需要独立 Release keystore、签名验证与数据分发许可复核。

## 功能与数据边界

- 反应库包含 112 条、14 类教学样本，不是对所有有机和无机反应的穷举；通用配平器只检查用户输入方程的元素和电荷守恒，不推断产物、条件或机理。
- 启动性能已有小幅改善，但仍有明显波动，尚未达到稳定、快速启动的验收目标。
- 晶胞图是理想化结构示意，不是实验原子坐标、键长或真实晶胞尺寸的重建。
- 数据来源、覆盖和许可边界见 `app/src/main/assets/DATA_SOURCES.md`、`THIRD_PARTY_NOTICES.md` 和 `ISOTOPE_AUDIT.md`。
- 本轮未运行 Release 构建、TalkBack 全流程、依赖漏洞扫描或多设备兼容矩阵。
