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

class UpdateException(message: String, cause: Throwable? = null) : Exception(message, cause)

object GitHubReleaseParser {
    fun parseRelease(json: String): ReleaseInfo {
        val releaseObject = parseObject(json, "GitHub Release")
        val draft = releaseObject.optionalBoolean("draft") ?: false
        val prerelease = releaseObject.optionalBoolean("prerelease") ?: false
        if (draft || prerelease) {
            throw UpdateException("最新发布不能是草稿或预发布。")
        }

        val tagName = releaseObject.requiredString("tag_name")
        val pageUrl = releaseObject.requiredString("html_url")
        validateHttpsUrl(pageUrl, "Release 页面")
        return ReleaseInfo(
            tagName = tagName,
            pageUrl = pageUrl,
            publishedAt = releaseObject.optionalString("published_at").orEmpty(),
            body = releaseObject.optionalString("body").orEmpty(),
            assets = parseAssets(releaseObject),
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
    ): ReleaseLookupResult {
        val apkAsset = release.assets.singleAsset(apkAssetName)
        val manifest = parseUpdateManifest(manifestJson)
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

    fun parseUpdateManifest(json: String): UpdateManifest {
        val root = parseObject(json, "update.json")
        return UpdateManifest(
            versionCode = root.requiredInt("versionCode"),
            versionName = root.requiredString("versionName"),
            applicationId = root.requiredString("applicationId"),
            apkAssetName = root.requiredString("apkAssetName"),
            sha256 = root.requiredString("sha256"),
            apkByteSize = root.requiredLong("apkByteSize"),
            releaseNotes = root.optionalString("releaseNotes").orEmpty(),
        )
    }

    private fun parseAssets(releaseObject: JsonObject): List<ReleaseAsset> {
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
            validateReleaseAssetUrl(downloadUrl)
            val apiDownloadUrl = asset.optionalString("url")
                ?.also { validateReleaseAssetUrl(it) }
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
        if (manifest.versionCode < 1) {
            throw UpdateException("update.json 的 versionCode 无效。")
        }
        if (manifest.versionName.isBlank()) {
            throw UpdateException("update.json 的 versionName 不能为空。")
        }
        if (manifest.applicationId != applicationId) {
            throw UpdateException("update.json 的 applicationId 与当前安装包不匹配。")
        }
        if (manifest.apkAssetName != apkAssetName) {
            throw UpdateException("update.json 指向了错误的 APK 资产。")
        }
        if (manifest.apkByteSize < 1) {
            throw UpdateException("update.json 的 apkByteSize 无效。")
        }
        if (!manifest.normalizedSha256().matches(Regex("[0-9A-F]{64}"))) {
            throw UpdateException("update.json 的 SHA-256 格式无效。")
        }
    }

    private fun validateAsset(asset: ReleaseAsset, manifest: UpdateManifest) {
        if (asset.byteSize != manifest.apkByteSize) {
            throw UpdateException(
                "GitHub 资产大小与 update.json 不一致：" +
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

    private fun JsonObject.requiredInt(name: String): Int {
        val value = requiredLong(name)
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

    private fun validateHttpsUrl(value: String, label: String) {
        val uri = runCatching { URI(value) }.getOrElse {
            throw UpdateException("$label URL 无效。")
        }
        if (uri.scheme?.lowercase(Locale.ROOT) != "https" || uri.host.isNullOrBlank()) {
            throw UpdateException("$label 必须使用 HTTPS。")
        }
    }

    private fun validateReleaseAssetUrl(value: String) {
        GitHubUpdateUrls.validate(value, "Release 资产")
    }
}

internal object GitHubUpdateUrls {
    private val allowedHosts = setOf(
        "github.com",
        "api.github.com",
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
    )

    fun validate(value: String, label: String) {
        val uri = runCatching { URI(value) }.getOrElse {
            throw UpdateException("$label URL 无效。")
        }
        if (uri.scheme?.lowercase(Locale.ROOT) != "https") {
            throw UpdateException("$label 必须使用 HTTPS。")
        }
        if (uri.userInfo != null || (uri.port != -1 && uri.port != 443)) {
            throw UpdateException("$label 使用了不允许的端口或用户信息。")
        }
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        if (host !in allowedHosts) {
            throw UpdateException("$label 主机不在允许列表中：$host")
        }
    }

    fun resolveRedirect(currentUrl: String, location: String?): String {
        if (location.isNullOrBlank()) {
            throw UpdateException("GitHub 重定向缺少 Location。")
        }
        val resolved = runCatching {
            URI(currentUrl).resolve(location).toString()
        }.getOrElse {
            throw UpdateException("GitHub 重定向地址无效。", it)
        }
        validate(resolved, "GitHub 重定向")
        return resolved
    }
}
