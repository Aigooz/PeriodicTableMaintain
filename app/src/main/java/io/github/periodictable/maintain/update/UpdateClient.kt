package io.github.periodictable.maintain.update

import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import com.google.gson.JsonParser
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

class UpdateClient(
    private val context: Context,
    private val latestReleaseApi: String,
    private val currentVersionCode: Int,
    private val applicationId: String,
    private val manifestAssetName: String,
    private val apkAssetName: String,
) {
    @Volatile
    private var activeDownloadConnection: HttpURLConnection? = null

    fun cancelActiveDownload() {
        activeDownloadConnection?.disconnect()
    }

    fun checkForUpdate(): ReleaseLookupResult {
        val releaseJson = requestText(
            url = latestReleaseApi,
            accept = "application/vnd.github+json",
            description = "检查 GitHub Release",
        )
        val release = GitHubReleaseParser.parseRelease(releaseJson)
        val manifestAsset = GitHubReleaseParser.asset(release, manifestAssetName)
        val manifestJson = requestText(
            url = manifestAsset.downloadUrl,
            accept = "application/json",
            description = "读取 update.json",
        )
        return GitHubReleaseParser.resolveRelease(
            release = release,
            manifestJson = manifestJson,
            currentVersionCode = currentVersionCode,
            applicationId = applicationId,
            apkAssetName = apkAssetName,
        )
    }

    fun downloadAndVerify(
        result: ReleaseLookupResult.UpdateAvailable,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onVerifying: () -> Unit,
    ): PendingUpdate {
        val manifest = result.manifest
        val asset = result.asset
        val updatesDirectory = File(context.cacheDir, "updates")
        if (!updatesDirectory.exists() && !updatesDirectory.mkdirs()) {
            throw UpdateException("无法创建更新缓存目录。")
        }
        if (!updatesDirectory.isDirectory) {
            throw UpdateException("更新缓存路径不是目录。")
        }
        ensureStorageCapacity(
            requiredBytes = manifest.apkByteSize,
            allocationDirectory = updatesDirectory,
        )
        if (!updatesDirectory.exists() && !updatesDirectory.mkdirs()) {
            throw UpdateException("无法重新创建更新缓存目录。")
        }

        val finalFile = File(updatesDirectory, "periodic-table-${manifest.versionCode}.apk")
        val partialFile = File(updatesDirectory, "${finalFile.name}.part")
        if (partialFile.exists() && !partialFile.delete()) {
            throw UpdateException("无法清理旧的未完成更新文件。")
        }
        val previousStaleFiles = updatesDirectory.listFiles()
            .orEmpty()
            .filter { it.name != finalFile.name }
        previousStaleFiles.forEach { it.delete() }

        val connection = (URL(asset.downloadUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 0
            readTimeout = 0
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", "PeriodicTableMaintain-Updater")
        }
        activeDownloadConnection = connection
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                throw UpdateException("下载 APK 失败：HTTP $status。")
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            onProgress(0L, manifest.apkByteSize)
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(partialFile).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    var lastReportAt = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        val now = System.nanoTime()
                        if (downloaded == manifest.apkByteSize ||
                            now - lastReportAt >= PROGRESS_REPORT_INTERVAL_NS
                        ) {
                            lastReportAt = now
                            onProgress(downloaded, manifest.apkByteSize)
                        }
                    }
                    output.fd.sync()
                }
            }
            if (downloaded != manifest.apkByteSize) {
                throw UpdateException(
                    "下载字节数不匹配：收到 $downloaded，期望 ${manifest.apkByteSize}。",
                )
            }
            onVerifying()
            val actualSha256 = digest.digest().joinToString("") { byte ->
                "%02X".format(Locale.ROOT, byte.toInt() and 0xff)
            }
            if (actualSha256 != manifest.normalizedSha256()) {
                throw UpdateException("APK SHA-256 校验失败，请重新下载。")
            }
            if (finalFile.exists() && !finalFile.delete()) {
                throw UpdateException("无法替换旧的更新缓存文件。")
            }
            if (!partialFile.renameTo(finalFile)) {
                throw UpdateException("无法保存已校验的更新文件。")
            }
            return PendingUpdate(
                manifest = manifest,
                asset = asset,
                release = result.release,
                apkFile = finalFile,
            )
        } catch (error: UpdateException) {
            partialFile.delete()
            throw error
        } catch (error: Exception) {
            partialFile.delete()
            throw UpdateException(networkMessage(error), error)
        } finally {
            connection.disconnect()
            if (activeDownloadConnection === connection) {
                activeDownloadConnection = null
            }
        }
    }

    private fun requestText(url: String, accept: String, description: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = METADATA_CONNECT_TIMEOUT_MS
            readTimeout = METADATA_READ_TIMEOUT_MS
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "PeriodicTableMaintain-Updater")
            if (accept.contains("github")) {
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = readGitHubError(connection)
                throw UpdateException(
                    "$description 失败：HTTP $status${detail?.let { "，$it" }.orEmpty()}。",
                )
            }
            if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                throw UpdateException("$description 被重定向到非 HTTPS 地址。")
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (error: UpdateException) {
            throw error
        } catch (error: Exception) {
            throw UpdateException(networkMessage(error), error)
        } finally {
            connection.disconnect()
        }
    }

    private fun ensureStorageCapacity(requiredBytes: Long, allocationDirectory: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val storageManager = context.getSystemService(StorageManager::class.java)
            if (storageManager != null) {
                val storageUuid = storageManager.getUuidForPath(allocationDirectory)
                val allocatableBytes = storageManager.getAllocatableBytes(storageUuid)
                if (allocatableBytes < requiredBytes) {
                    throw UpdateException(
                        "本机可用空间不足，需要至少 ${formatBytes(requiredBytes)}。",
                    )
                }
                storageManager.allocateBytes(storageUuid, requiredBytes)
                return
            }
        }
        if (allocationDirectory.usableSpace < requiredBytes) {
            throw UpdateException(
                "本机可用空间不足，需要至少 ${formatBytes(requiredBytes)}。",
            )
        }
    }

    private fun readGitHubError(connection: HttpURLConnection): String? {
        return runCatching {
            val body = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: return@runCatching null
            val objectValue = JsonParser.parseString(body).asJsonObject
            objectValue.get("message")?.asString
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun networkMessage(error: Exception): String {
        val detail = error.message?.takeIf { it.isNotBlank() }
        return if (detail == null) {
            "网络请求失败，请检查连接后重试。"
        } else {
            "网络请求失败：$detail"
        }
    }

    companion object {
        private const val METADATA_CONNECT_TIMEOUT_MS = 20_000
        private const val METADATA_READ_TIMEOUT_MS = 30_000
        private const val PROGRESS_REPORT_INTERVAL_NS = 100_000_000L
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KiB", "MiB", "GiB", "TiB")
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return if (value >= 10) {
        "%.1f %s".format(Locale.ROOT, value, units[unitIndex])
    } else {
        "%.2f %s".format(Locale.ROOT, value, units[unitIndex])
    }
}
