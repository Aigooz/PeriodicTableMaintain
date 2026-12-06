package io.github.periodictable.maintain.update

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.URI
import java.util.Locale

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val byteSize: Long,
    val apiDownloadUrl: String? = null,
)

data class ReleaseInfo(
    val tagName: String,
    val pageUrl: String,
    val publishedAt: String,
    val body: String,
    val assets: List<ReleaseAsset>,
)

data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val applicationId: String,
    val apkAssetName: String,
    val sha256: String,
    val apkByteSize: Long,
    val releaseNotes: String,
    val downloadMirrorUrls: List<String> = emptyList(),
    val schemaVersion: Int = CURRENT_UPDATE_SCHEMA_VERSION,
) {
    fun normalizedSha256(): String = sha256.replace(":", "").uppercase(Locale.ROOT)
}

data class PendingUpdate(
    val manifest: UpdateManifest,
    val asset: ReleaseAsset,
    val release: ReleaseInfo,
    val apkFile: java.io.File,
)

enum class UpdatePhase {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    INSTALLING,
    UP_TO_DATE,
    FAILED,
}

data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val currentVersionName: String = "",
    val currentVersionCode: Int = 0,
    val releaseTag: String = "",
    val latestVersionName: String = "",
    val latestVersionCode: Int = 0,
    val releaseNotes: String = "",
    val releaseUrl: String = "",
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val message: String? = null,
    val pending: PendingUpdate? = null,
) {
    val isBusy: Boolean
        get() = phase == UpdatePhase.CHECKING ||
            phase == UpdatePhase.DOWNLOADING ||
            phase == UpdatePhase.VERIFYING ||
            phase == UpdatePhase.INSTALLING
}

sealed interface ReleaseLookupResult {
    data class UpdateAvailable(
        val release: ReleaseInfo,
        val manifest: UpdateManifest,
        val asset: ReleaseAsset,
    ) : ReleaseLookupResult

    data class UpToDate(val release: ReleaseInfo) : ReleaseLookupResult
}

open class UpdateException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal class UpdateSchemaException(message: String) : UpdateException(message)

object GitHubReleaseParser {
    fun parseRelease(
        json: String,
        trustedMirrorHost: String? = null,
    ): ReleaseInfo {
        val releaseObject = parseObject(json, "GitHub Release")
        val draft = releaseObject.optionalBoolean("draft") ?: false
        val prerelease = releaseObject.optionalBoolean("prerelease") ?: false
        if (draft) {
            throw UpdateException("最新发布不能是草稿。")
        }
        if (prerelease) {
            throw UpdateException("当前更新通道不接受预发布版本。")
        }

        val tagName = releaseObject.requiredString("tag_name")
        val pageUrl = releaseObject.requiredString("html_url")
        GitHubUpdateUrls.validateReleasePage(pageUrl, "Release 页面", trustedMirrorHost)
        return ReleaseInfo(
            tagName = tagName,
            pageUrl = pageUrl,
            publishedAt = releaseObject.optionalString("published_at").orEmpty(),
            body = releaseObject.optionalString("body").orEmpty(),
            assets = parseAssets(releaseObject, trustedMirrorHost),
        )
    }

    fun asset(release: ReleaseInfo, name: String): ReleaseAsset =
        release.assets.singleAsset(name)

    fun resolveRelease(
        release: ReleaseInfo,
        manifestJson: String,
        currentVersionCode: Int,
        applicationId: String,
        apkAssetName: String,
        trustedMirrorHost: String? = null,
    ): ReleaseLookupResult {
        val apkAsset = release.assets.singleAsset(apkAssetName)
        val manifest = parseUpdateManifest(manifestJson, trustedMirrorHost)
        validateManifest(manifest, applicationId, apkAssetName)
        validateAsset(apkAsset, manifest)

        return if (manifest.versionCode > currentVersionCode) {
            ReleaseLookupResult.UpdateAvailable(
                release = release,
                manifest = manifest,
                asset = apkAsset,
            )
        } else {
            ReleaseLookupResult.UpToDate(release)
        }
    }

    fun parseUpdateManifest(
        json: String,
        trustedMirrorHost: String? = null,
    ): UpdateManifest {
        val root = parseObject(json, "update.json")
        // schemaVersion is optional for schema 1 so 2.1.x clients can consume
        // manifests produced before the field was introduced.
        val schemaVersion = root.optionalInt("schemaVersion")
            ?: CURRENT_UPDATE_SCHEMA_VERSION
        validateUpdateSchema(schemaVersion)
        val downloadMirrorUrls = root.parseDownloadMirrorUrls(trustedMirrorHost)
        return UpdateManifest(
            versionCode = root.requiredInt("versionCode"),
            versionName = root.requiredString("versionName"),
            applicationId = root.requiredString("applicationId"),
            apkAssetName = root.requiredString("apkAssetName"),
            sha256 = root.requiredString("sha256"),
            apkByteSize = root.requiredLong("apkByteSize"),
            releaseNotes = root.optionalString("releaseNotes").orEmpty(),
            downloadMirrorUrls = downloadMirrorUrls,
            schemaVersion = schemaVersion,
        )
    }

    private fun parseAssets(
        releaseObject: JsonObject,
        trustedMirrorHost: String?,
    ): List<ReleaseAsset> {
        val array = releaseObject.get("assets")
            ?: throw UpdateException("GitHub Release 缺少 assets。")
        if (!array.isJsonArray) {
            throw UpdateException("GitHub Release 的 assets 格式无效。")
        }
        return array.asJsonArray.map { element ->
            if (!element.isJsonObject) {
                throw UpdateException("GitHub Release 的资产格式无效。")
            }
            val asset = element.asJsonObject
            val downloadUrl = asset.requiredString("browser_download_url")
            GitHubUpdateUrls.validate(downloadUrl, "Release 资产", trustedMirrorHost)
            val apiDownloadUrl = asset.optionalString("url")
                ?.also {
                    GitHubUpdateUrls.validate(it, "Release 资产 API", trustedMirrorHost)
                }
            ReleaseAsset(
                name = asset.requiredString("name"),
                downloadUrl = downloadUrl,
                byteSize = asset.requiredLong("size"),
                apiDownloadUrl = apiDownloadUrl,
            )
        }
    }

    private fun List<ReleaseAsset>.singleAsset(name: String): ReleaseAsset {
        val matches = filter { it.name == name }
        if (matches.size != 1) {
            throw UpdateException("Release 必须包含且只包含一个 $name。")
        }
        return matches.single()
    }

    private fun validateManifest(
        manifest: UpdateManifest,
        applicationId: String,
        apkAssetName: String,
    ) {
        validateUpdateSchema(manifest.schemaVersion)
        if (manifest.versionCode < 1) {
            throw UpdateException("更新清单中的版本代码无效。")
        }
        if (manifest.versionName.isBlank()) {
            throw UpdateException("更新清单中的版本名称不能为空。")
        }
        if (manifest.applicationId != applicationId) {
            throw UpdateException("更新清单中的应用标识与当前安装包不匹配。")
        }
        if (manifest.apkAssetName != apkAssetName) {
            throw UpdateException("更新清单指向了错误的安装包文件。")
        }
        if (manifest.apkByteSize < 1) {
            throw UpdateException("更新清单中的安装包大小无效。")
        }
        if (!manifest.normalizedSha256().matches(Regex("[0-9A-F]{64}"))) {
            throw UpdateException("更新清单中的安全摘要格式无效。")
        }
    }

    private fun validateAsset(asset: ReleaseAsset, manifest: UpdateManifest) {
        if (asset.byteSize != manifest.apkByteSize) {
            throw UpdateException(
                "GitHub 文件大小与更新清单不一致：" +
                    "${asset.byteSize} / ${manifest.apkByteSize} 字节。",
            )
        }
    }

    private fun parseObject(json: String, label: String): JsonObject {
        return runCatching { JsonParser.parseString(json) }
            .getOrElse { throw UpdateException("$label 不是有效 JSON。", it) }
            .let { element ->
                if (!element.isJsonObject) {
                    throw UpdateException("$label 必须是 JSON 对象。")
                }
                element.asJsonObject
            }
    }

    private fun JsonObject.requiredString(name: String): String =
        optionalString(name)?.takeIf { it.isNotBlank() }
            ?: throw UpdateException("JSON 缺少有效字段 $name。")

    private fun JsonObject.optionalString(name: String): String? {
        val element = get(name) ?: return null
        if (element.isJsonNull || !element.isJsonPrimitive || !element.asJsonPrimitive.isString) {
            return null
        }
        return element.asString
    }

    private fun JsonObject.parseDownloadMirrorUrls(
        trustedMirrorHost: String?,
    ): List<String> {
        val singular = optionalMirrorString("downloadMirrorUrl")
        val plural = optionalMirrorStringArray("downloadMirrorUrls")
        return (listOfNotNull(singular) + plural)
            .onEach { url ->
                GitHubUpdateUrls.validateDownloadMirror(
                    value = url,
                    label = "更新下载镜像",
                    trustedMirrorHost = trustedMirrorHost,
                )
            }
            .distinct()
    }

    private fun JsonObject.optionalMirrorString(name: String): String? {
        val element = get(name) ?: return null
        if (element.isJsonNull) return null
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isString) {
            throw UpdateException("更新清单字段 $name 必须是字符串。")
        }
        return element.asString.trim().takeIf { it.isNotBlank() }
            ?: throw UpdateException("更新清单字段 $name 不能为空。")
    }

    private fun JsonObject.optionalMirrorStringArray(name: String): List<String> {
        val element = get(name) ?: return emptyList()
        if (element.isJsonNull) return emptyList()
        if (!element.isJsonArray) {
            throw UpdateException("更新清单字段 $name 必须是字符串数组。")
        }
        return element.asJsonArray.mapIndexed { index, item ->
            if (!item.isJsonPrimitive || !item.asJsonPrimitive.isString) {
                throw UpdateException("更新清单字段 $name[$index] 必须是字符串。")
            }
            item.asString.trim().takeIf { it.isNotBlank() }
                ?: throw UpdateException("更新清单字段 $name[$index] 不能为空。")
        }
    }

    private fun JsonObject.requiredInt(name: String): Int {
        val value = requiredLong(name)
        if (value !in Int.MIN_VALUE..Int.MAX_VALUE) {
            throw UpdateException("JSON 字段 $name 超出整数范围。")
        }
        return value.toInt()
    }

    private fun JsonObject.optionalInt(name: String): Int? {
        val element = get(name) ?: return null
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isNumber) {
            throw UpdateException("JSON 字段 $name 必须是整数。")
        }
        val value = runCatching { element.asLong }
            .getOrElse { throw UpdateException("JSON 字段 $name 必须是整数。") }
        if (value !in Int.MIN_VALUE..Int.MAX_VALUE) {
            throw UpdateException("JSON 字段 $name 超出整数范围。")
        }
        return value.toInt()
    }

    private fun JsonObject.requiredLong(name: String): Long {
        val element = get(name) ?: throw UpdateException("JSON 缺少字段 $name。")
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isNumber) {
            throw UpdateException("JSON 字段 $name 必须是数字。")
        }
        return runCatching { element.asLong }
            .getOrElse { throw UpdateException("JSON 字段 $name 必须是整数。") }
    }

    private fun JsonObject.optionalBoolean(name: String): Boolean? {
        val element = get(name) ?: return null
        if (!element.isJsonPrimitive || !element.asJsonPrimitive.isBoolean) return null
        return element.asBoolean
    }
}

const val CURRENT_UPDATE_SCHEMA_VERSION = 1
private const val SUPPORTED_UPDATE_SCHEMA_VERSION = CURRENT_UPDATE_SCHEMA_VERSION

internal fun validateUpdateSchema(schemaVersion: Int) {
    if (schemaVersion == SUPPORTED_UPDATE_SCHEMA_VERSION) {
        return
    }
    val direction = if (schemaVersion > SUPPORTED_UPDATE_SCHEMA_VERSION) {
        "当前客户端过旧"
    } else {
        "更新清单已过期"
    }
    throw UpdateSchemaException(
        "更新清单架构版本 $schemaVersion 不受支持（$direction，当前仅支持 " +
            "$SUPPORTED_UPDATE_SCHEMA_VERSION）。请从 GitHub 发布页下载最新完整安装包后重试。",
    )
}

internal object GitHubUpdateUrls {
    private val allowedHosts = setOf(
        "github.com",
        "api.github.com",
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
    )

    private val githubPageHosts = setOf("github.com")
    private val publicDnsHostPattern = Regex(
        "^(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+" +
            "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$",
    )

    private data class HttpsUrl(
        val host: String,
        val uri: URI,
    )

    fun validate(
        value: String,
        label: String,
        trustedMirrorHost: String? = null,
        additionalTrustedHosts: Set<String> = emptySet(),
    ) {
        val parsed = parseHttpsUrl(value, label)
        val mirrorHost = normalizedTrustedHost(trustedMirrorHost)
        val extraHosts = additionalTrustedHosts.mapNotNull(::normalizedTrustedHost).toSet()
        if (parsed.host !in allowedHosts &&
            parsed.host != mirrorHost &&
            parsed.host !in extraHosts
        ) {
            throw UpdateException("$label 主机不在允许列表中：${parsed.host}")
        }
    }

    fun validateReleasePage(
        value: String,
        label: String,
        trustedMirrorHost: String? = null,
    ) {
        val parsed = parseHttpsUrl(value, label)
        val mirrorHost = normalizedTrustedHost(trustedMirrorHost)
        if (parsed.host !in githubPageHosts && parsed.host != mirrorHost) {
            throw UpdateException("$label 主机不在允许列表中：${parsed.host}")
        }
    }

    fun resolveRedirect(
        currentUrl: String,
        location: String?,
        trustedMirrorHost: String? = null,
        additionalTrustedHosts: Set<String> = emptySet(),
    ): String {
        if (location.isNullOrBlank()) {
            throw UpdateException("更新重定向缺少 Location。")
        }
        val resolved = runCatching {
            URI(currentUrl).resolve(location).toString()
        }.getOrElse {
            throw UpdateException("更新重定向地址无效。", it)
        }
        validate(
            value = resolved,
            label = "更新重定向",
            trustedMirrorHost = trustedMirrorHost,
            additionalTrustedHosts = additionalTrustedHosts,
        )
        return resolved
    }

    fun updateMetadataSourcePlan(
        primaryUrl: String,
        mirrorUrl: String?,
        trustedMirrorHost: String?,
    ): List<String> {
        validate(primaryUrl, "GitHub API")
        if (mirrorUrl.isNullOrBlank()) {
            return listOf(primaryUrl)
        }
        val host = trustedMirrorHost?.trim().orEmpty()
        if (host.isBlank()) {
            throw UpdateException("已配置更新镜像地址，但缺少可信镜像主机。")
        }
        validate(mirrorUrl, "更新镜像 API", host)
        return listOf(mirrorUrl, primaryUrl).distinct()
    }

    fun assetDownloadUrlPlan(
        asset: ReleaseAsset,
        trustedMirrorHost: String? = null,
        downloadMirrorUrls: List<String> = emptyList(),
    ): List<String> {
        validate(asset.downloadUrl, "Release 资产", trustedMirrorHost)
        val urls = mutableListOf<String>()
        downloadMirrorUrls.forEach { mirrorUrl ->
            validateDownloadMirror(
                value = mirrorUrl,
                label = "更新下载镜像",
                trustedMirrorHost = trustedMirrorHost,
            )
            urls += mirrorUrl
        }
        urls += asset.downloadUrl
        asset.apiDownloadUrl?.takeIf { it != asset.downloadUrl }?.let { apiUrl ->
            validate(apiUrl, "Release 资产 API", trustedMirrorHost)
            urls += apiUrl
        }
        return urls.distinct()
    }

    fun validateDownloadMirror(
        value: String,
        label: String,
        trustedMirrorHost: String? = null,
    ): String {
        val parsed = parseHttpsUrl(value, label)
        if (parsed.host in allowedHosts) {
            throw UpdateException("$label 必须是 GitHub 之外的独立镜像主机。")
        }
        if (!isPublicDnsHost(parsed.host)) {
            throw UpdateException("$label 主机必须是公开 DNS 域名：${parsed.host}")
        }
        if (parsed.uri.rawQuery != null || parsed.uri.rawFragment != null) {
            throw UpdateException("$label 不能包含查询参数或片段。")
        }
        val configuredHost = normalizedTrustedHost(trustedMirrorHost)
        if (configuredHost != null && parsed.host != configuredHost) {
            throw UpdateException(
                "$label 主机 ${parsed.host} 与配置的可信镜像主机 $configuredHost 不一致。",
            )
        }
        return parsed.host
    }

    fun downloadMirrorHosts(
        downloadMirrorUrls: List<String>,
        trustedMirrorHost: String?,
    ): Set<String> = downloadMirrorUrls.mapTo(linkedSetOf()) { mirrorUrl ->
        validateDownloadMirror(
            value = mirrorUrl,
            label = "更新下载镜像",
            trustedMirrorHost = trustedMirrorHost,
        )
    }

    private fun normalizedTrustedHost(value: String?): String? {
        val host = value?.trim()?.trimEnd('.')?.lowercase(Locale.ROOT)
        if (host.isNullOrBlank()) {
            return null
        }
        if (!isPublicDnsHost(host)) {
            throw UpdateException("可信更新镜像主机配置无效：$value")
        }
        return host
    }

    private fun isPublicDnsHost(host: String): Boolean =
        publicDnsHostPattern.matches(host) &&
            host.substringAfterLast('.').any { character -> !character.isDigit() }

    private fun parseHttpsUrl(value: String, label: String): HttpsUrl {
        val uri = runCatching { URI(value) }.getOrElse {
            throw UpdateException("$label URL 无效。")
        }
        if (uri.scheme?.lowercase(Locale.ROOT) != "https") {
            throw UpdateException("$label 必须使用 HTTPS。")
        }
        if (uri.userInfo != null || (uri.port != -1 && uri.port != 443)) {
            throw UpdateException("$label 使用了不允许的端口或用户信息。")
        }
        val host = uri.host
            ?.lowercase(Locale.ROOT)
            ?.trimEnd('.')
            ?.takeIf { it.isNotBlank() }
            ?: throw UpdateException("$label 缺少有效主机。")
        return HttpsUrl(host = host, uri = uri)
    }
}
