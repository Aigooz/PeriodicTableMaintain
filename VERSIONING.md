# 版本号规范（Semantic Versioning）

本项目**强制**使用语义化版本（Semantic Versioning），格式固定为：

```
主版本号（Major）.次版本号（Minor）.修订号（Patch）
```

例如 `2.1.7`。这条规则已经写死进构建流程，不符合规则的版本号会直接导致构建失败，因此每一次提交、打包、发布都必须遵守。

## 硬性规则

- 只能由三段非负整数组成，用英文句点分隔：`MAJOR.MINOR.PATCH`。
- 只允许数字，不允许前导零（`2.01.0` 非法，`2.1.0` 合法）。
- 不允许带 `v` 前缀、`-debug` / `-beta` 之类后缀或其它字符。
- `versionCode` 每次发布必须比上一次大（本仓库约定每次 `+1`），单调递增。

合规示例：`1.0.0`、`2.1.7`、`10.0.3`
不合规示例：`v2.1.7`、`2.1`、`2.1.7-debug`、`2.01.0`、`2.1.7.1`

> 调试包与正式包不再靠版本号后缀区分，而是靠包名后缀 `.debug` 和 APK 资产名 `periodic-table-maintain-debug.apk` 区分。Debug 与 Release 共用同一个语义化版本号。

## 什么时候升哪一段

- **Major（主版本）**：做了不兼容的改动，例如数据格式、更新协议、包结构发生破坏性变化。
- **Minor（次版本）**：向下兼容地新增功能。
- **Patch（修订号）**：向下兼容的问题修复、文案与样式微调。

## 版本号写死在哪里

单一数据源在 `app/build.gradle.kts` 顶部的两个常量：

```kotlin
val appVersionCode = 12
val appVersionName = "2.1.7"
```

- `appVersionName` 会被 `requireSemanticVersion(...)` 在配置阶段校验，不符合 SemVer 直接抛 `GradleException`，任何 Gradle 任务（包括 `assemble`、`help`）都会失败。
- `defaultConfig` 里的 `versionCode` / `versionName` 都引用这两个常量，同时生成 `BuildConfig.APP_SEMVER`。
- `:app:verifySemanticVersion` 任务可单独做二次确认。
- 发布脚本 `scripts/publish-release-safe.ps1` 与 `scripts/verify-release.ps1` 会再次用同样的正则校验，防止绕过。

## 如何升级版本

用仓库内置脚本，永远不要手改数字（手改也逃不过构建期校验）：

```powershell
# 修订号 +1，例如 2.1.7 -> 2.1.8
pwsh -NoProfile -ExecutionPolicy Bypass -File .\scripts\bump-version.ps1 -Type patch

# 次版本号 +1，例如 2.1.7 -> 2.2.0
pwsh -NoProfile -ExecutionPolicy Bypass -File .\scripts\bump-version.ps1 -Type minor

# 主版本号 +1，例如 2.1.7 -> 3.0.0
pwsh -NoProfile -ExecutionPolicy Bypass -File .\scripts\bump-version.ps1 -Type major

# 只看结果、不写文件
pwsh -NoProfile -ExecutionPolicy Bypass -File .\scripts\bump-version.ps1 -Type patch -DryRun
```

脚本会同时把 `versionCode` 加 1，并校验递增后的版本号仍然是合法 SemVer。

## 发布前自检

```powershell
.\gradlew.bat :app:verifySemanticVersion
```

输出 `Semantic version OK: 2.1.7 (versionCode 12)` 表示版本号合规。随后按 `docs/release-delivery.md` 的流程打 tag（`v` + 版本号，例如 `v2.1.7`）并发布。
