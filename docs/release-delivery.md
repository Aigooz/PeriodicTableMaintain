# 发布与交付

## 适用范围

正式发布使用 [scripts/publish-release-safe.ps1](../scripts/publish-release-safe.ps1)。它只发布 GitHub Release，不构建 APK、不部署镜像、不修改 Gradle，也不保存签名口令或镜像凭据。

仓库原有的 `scripts/publish-github-release.ps1` 已被另一项更新交付工作修改并冻结。审计确认它仍硬编码 Debug 身份、未绑定干净工作树与 `HEAD`、没有发布参数化的生产签名门禁，也没有镜像策略。因此不要把原脚本用于生产发布；保留它仅为兼容现有历史流程。本文件记录的流程全部使用 `publish-release-safe.ps1`。

当前构建元数据为 versionCode `12`、versionName `2.1.7`（语义化版本 `主.次.修订`，规则见 [VERSIONING.md](../VERSIONING.md)）；Debug 变体实际为 `io.github.periodictable.maintain.debug` / `2.1.7`，与 Release 共用同一版本号，靠 `.debug` 包名和 Debug APK 资产名区分。2.1.7 仍按预览版处理：仓库中的公开流程可发布明确标注的 Debug 测试包，但生产发布必须改用独立 release keystore、release 包名和 `-Mode Release` 门禁。

## 发布前固定事实

一次发布必须同时满足以下条件：

- 工作树完全干净。`git status --porcelain=v1 --untracked-files=normal` 必须为空；`-DryRun` 也执行同一检查。
- 发布标签已经创建、已经推送到 GitHub，并且标签解析出的 commit 与本地 `HEAD` 完全相同。
- `Tag` 与版本一致，统一为 `v<VersionName>`（`VersionName` 是纯语义化版本，如 `2.1.7` 对应 `v2.1.7`，Debug 与 Release 相同）。
- `VersionCode`、`VersionName`、`applicationId` 和 APK 资产名与当前 commit 的 `app/build.gradle.kts` 一致。
- APK 由同一个干净 commit 构建。脚本会重新读取 APK 的实际包名、版本、SDK、组件、权限、随包文档、ZIP 对齐和签名证书。
- 生产模式必须显式提供发布证书 SHA-256；缺失时立即失败，不允许回退到 Debug 证书。
- 生成的 `update.json` 必须与 APK 的资产名、精确字节数、SHA-256、版本和标签逐项一致。

推荐顺序：

```powershell
git status --porcelain=v1 --untracked-files=normal
git rev-parse HEAD
git tag -a v<release-version> -m "Release v<release-version>"
git push origin v<release-version>
```

标签必须在发布前推送。脚本不会替操作者创建或推送标签。

## 身份与签名参数

Debug 发布：

- `-Mode Debug`
- 包名必须以 `.debug` 结尾
- `VersionName` 必须是合法语义化版本（`主.次.修订`，仅数字），与 Release 共用，不带后缀
- APK 资产名默认取 Debug 构建配置，且必须包含 `debug`

生产发布：

- `-Mode Release`
- 包名不得以 `.debug` 结尾
- `VersionName` 必须是合法语义化版本（`主.次.修订`，仅数字），不带后缀
- APK 资产名不得包含 `debug`
- `-ExpectedSignerSha256` 必填
- `verify-release.ps1` 会拒绝 `CN=Android Debug`、`android:debuggable=true` 和多签名者 APK

证书指纹来自实际签名 APK，不从仓库文件猜测：

```powershell
& "$env:ANDROID_SDK_ROOT\build-tools\36.0.0\apksigner.bat" `
  verify --verbose --print-certs .\dist\periodic-table-maintain.apk |
  Select-String "certificate SHA-256 digest"
```

`-ApplicationId` 和 `-ExpectedAssetName` 可以显式传入，但必须与 `app/build.gradle.kts` 推导值完全一致。通常省略这两个参数，让脚本从构建文件读取后自动对照 APK。

## 中国大陆镜像

GitHub Release 始终是 canonical 官方源。非 GitHub 镜像只是可选的下载回退，不会改变 canonical 元数据。

启用镜像时必须同时提供：

- `-MirrorUrl`：运营者控制的、可直接下载同一 APK 的公开 HTTPS URL
- `-TrustedMirrorHost`：与 `MirrorUrl` 主机完全一致的显式信任域名

策略规则：

- 只接受 HTTPS，且只允许默认 443 端口
- 不接受用户名、密码、查询字符串或 fragment；这些位置容易携带凭据或临时 token
- 不接受通配符、子域自动匹配或“未知域名默认放行”
- 镜像域名必须与 `TrustedMirrorHost` 完全一致
- GitHub 官方域不能作为可选镜像
- 仓库不内置任何第三方镜像域名

镜像地址和主机名会写入生成的发布说明与 `update.json`，所以它们会公开可见。不要把签名口令、GitHub token、私有下载 token 或短期签名参数放进 URL。

推荐由 CI 的 secret store 注入公开镜像配置，进程内只保留变量引用：

```powershell
$env:PERIODIC_TABLE_MIRROR_URL = "<public-https-mirror-url-from-secret-store>"
$env:PERIODIC_TABLE_MIRROR_HOST = "<exact-dns-host-from-secret-store>"

.\scripts\publish-release-safe.ps1 `
  -Tag v<release-version> `
  -VersionCode <version-code> `
  -VersionName <version-name> `
  -Mode Release `
  -ApkPath .\dist\periodic-table-maintain.apk `
  -ReleaseNotesPath .\release-notes\v<release-version>.md `
  -ExpectedSignerSha256 $env:RELEASE_CERT_SHA256 `
  -MirrorUrl $env:PERIODIC_TABLE_MIRROR_URL `
  -TrustedMirrorHost $env:PERIODIC_TABLE_MIRROR_HOST `
  -DryRun
```

不要提交包含实际值的 `.env`、脚本常量、发布说明或 CI 日志。如果镜像服务需要鉴权，应使用公开稳定落地页或运营者自己的公开分发页，不要把短期凭据嵌入公开 Release 元数据。

未配置镜像时省略 `-MirrorUrl` 和 `-TrustedMirrorHost`。只传其中一个会失败。发布说明会明确写明 GitHub 是唯一官方下载源。

镜像内容由运营者独立托管。本脚本只校验 URL 和主机策略，不部署镜像、不探测镜像内容，也不确认镜像与 GitHub 资产同步。上线前，运营者应自行将 `update.json` 和 APK 放到镜像，并核对同一 SHA-256 与字节数。

脚本会把 `-MirrorUrl` 写入 `update.json` 的 `downloadMirrorUrl`。应用接受 `downloadMirrorUrl` 字符串或 `downloadMirrorUrls` 字符串数组，并依次尝试清单镜像、GitHub Release 资产和 GitHub API 资产。镜像只在通过非 GitHub 公开 DNS 域名、HTTPS、默认端口、无凭据/查询参数/片段以及可选构建期 `UPDATE_MIRROR_HOST` 精确匹配后才会使用。重定向同样受允许主机限制；任一镜像失败都继续 GitHub 回退。APK 下载后仍必须通过精确字节数、SHA-256、包名、版本和签名证书校验。

构建期 `UPDATE_LATEST_RELEASE_API_MIRROR` / `UPDATE_MIRROR_HOST` 只用于先读取 Release 元数据；日常国内下载镜像不需要硬编码到源码，直接由 `update.json` 的可选字段声明。仓库不内置任何 CDN 或第三方镜像域名。

## 更新检查与隐私

当前 `AppViewModel` 会在应用启动约 1.2 秒后发起更新检查；如果上次成功检查距今不足 24 小时，则跳过。自动检查只读取 Release 和清单元数据，发现新版本时显示提示，不自动下载或安装。用户也可手动检查；下载和安装始终需要后续操作。

网络访问目标为 GitHub 发布 API/资产，或清单明确声明且通过上述校验的镜像。应用不收集设备使用数据，也不因更新检查上传本地笔记或用户资料。应用内“隐私说明”、README 与本文件均记录同一行为：启动后按 24 小时间隔自动检查，手动检查可随时发起，自动检查不会下载或安装更新。

`schemaVersion` 保持为 1，新增镜像字段是可忽略的可选字段。当前客户端也把缺失 `schemaVersion` 的旧 schema-1 清单视为版本 1。因此 versionCode 4 的 `2.0.0` 仍可发现 versionCode 5 的 `2.1.0`，前提是 Release 已发布、非草稿、非预发布，且包名/证书可覆盖升级。

## Dry Run

先执行 dry run。脚本会完成全部本地门禁、APK 校验、更新清单生成、大小与 SHA-256 复核以及镜像策略检查，但不会调用任何 GitHub API 变更：

```powershell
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

输出会显示：

- 发布模式、标签、commit、版本和包名
- APK 资产名、字节数和 SHA-256
- `update.json` 字节数和 SHA-256
- canonical GitHub URL
- 已接受的镜像 URL 与主机
- 实际将执行的 draft 创建和发布命令

任意一步失败都会返回非零退出码。dry run 不会因为工作树脏而跳过门禁。

## 正式发布

只有 dry run 成功后才移除 `-DryRun`：

```powershell
.\scripts\publish-release-safe.ps1 `
  -Tag v<release-version> `
  -VersionCode <version-code> `
  -VersionName <version-name> `
  -Mode Release `
  -ApkPath .\dist\periodic-table-maintain.apk `
  -ReleaseNotesPath .\release-notes\v<release-version>.md `
  -ExpectedSignerSha256 $env:RELEASE_CERT_SHA256
```

发布顺序：

1. 重新检查干净工作树、本地标签、`HEAD` 和远端标签 commit。
2. 重试读取远端标签，默认最多 5 次、每次间隔 2 秒。可用 `-LookupAttempts` 和 `-LookupDelaySeconds` 调整。
3. 创建私有 draft Release，并上传 APK 与 `update.json`。
4. 重试读取 draft，核对标签、非预发布状态、资产名、精确字节数和服务端 SHA-256 digest。
5. draft 全部通过后才执行 `gh release edit --draft=false --latest`。
6. 再次重试核对已发布资产、远端标签 commit 和 latest Release 标签。

如果 draft 校验失败，脚本保留 draft 并报错，不会删除它，也不会把它公开。操作者应检查 draft 或手动删除后重新准备。

## 发布后人工检查

- 打开 canonical Release 页面，确认标题、标签、发布说明和两个资产正确。
- 确认 `update.json` 中的 `sha256`、`apkByteSize`、`versionCode`、`versionName`、`applicationId`、`apkAssetName` 与 APK 一致。
- 如果配置镜像，确认镜像页面公开可访问，且镜像 APK 和清单的 SHA-256 与字节数同 GitHub 一致。
- 确认 Release 不是 draft，也没有被标记为 prerelease。
- 在“关于与隐私”中检查更新说明是否同时展示 GitHub canonical 与运营者镜像的非官方说明。

## 失败关闭原则

以下情况均应停止发布：

- 工作树脏或存在未跟踪文件
- 标签不存在、格式不合法、未推送或没有指向 `HEAD`
- 版本或包名与构建文件不一致
- 生产发布缺少证书 SHA-256
- APK 签名、包名、版本、权限、组件、随包文档或对齐检查失败
- 清单中的大小、摘要、资产名或标签不一致
- 镜像使用 HTTP、带凭据、带查询参数、端口异常或域名未经显式信任
- GitHub API 在重试后仍未返回稳定资产元数据
