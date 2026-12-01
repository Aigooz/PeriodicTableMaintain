package io.github.periodictable.maintain.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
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
import java.util.concurrent.CancellationException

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

    @Volatile
    private var downloadEpoch = 0L

    fun cancelActiveDownload() {
        synchronized(this) {
            downloadEpoch++
            activeDownloadConnection?.disconnect()
        }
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
            url = manifestAsset.apiDownloadUrl ?: manifestAsset.downloadUrl,
            accept = "application/octet-stream",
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
        val requestEpoch = synchronized(this) { downloadEpoch }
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

        val finalFile = File(
            updatesDirectory,
            "periodic-table-${manifest.versionCode}-$requestEpoch.apk",
        )
        val partialFile = File(updatesDirectory, "${finalFile.name}.part")
        if (partialFile.exists() && !partialFile.delete()) {
            throw UpdateException("无法清理旧的未完成更新文件。")
        }
        val previousStaleFiles = updatesDirectory.listFiles()
            .orEmpty()
            .filter { it.name != finalFile.name }
        previousStaleFiles.forEach { it.delete() }

        val connection = openConnection(
            url = asset.apiDownloadUrl ?: asset.downloadUrl,
            accept = "application/octet-stream",
            connectTimeout = 0,
            readTimeout = 0,
            trackAsActiveDownload = true,
            requestEpoch = requestEpoch,
        )
        try {
            ensureDownloadActive(requestEpoch)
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
                    while (downloaded < manifest.apkByteSize) {
                        ensureDownloadActive(requestEpoch)
                        val remaining = manifest.apkByteSize - downloaded
                        val requestedBytes = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = input.read(buffer, 0, requestedBytes)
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
            verifyDownloadedApk(partialFile, manifest)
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
        } catch (error: CancellationException) {
            partialFile.delete()
            throw error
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
        val connection = openConnection(
            url = url,
            accept = accept,
            connectTimeout = METADATA_CONNECT_TIMEOUT_MS,
            readTimeout = METADATA_READ_TIMEOUT_MS,
            trackAsActiveDownload = false,
            requestEpoch = null,
        )
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = readGitHubError(connection)
                throw UpdateException(
                    "$description 失败：HTTP $status${detail?.let { "，$it" }.orEmpty()}。",
                )
            }
            return connection.inputStream
                .bufferedReader(Charsets.UTF_8)
                .use { reader -> readLimitedText(reader, description) }
        } catch (error: UpdateException) {
            throw error
        } catch (error: Exception) {
            throw UpdateException(networkMessage(error), error)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(
        url: String,
        accept: String,
        connectTimeout: Int,
        readTimeout: Int,
        trackAsActiveDownload: Boolean,
        requestEpoch: Long?,
    ): HttpURLConnection {
        var currentUrl = url
        repeat(MAX_REDIRECTS + 1) { redirectCount ->
            GitHubUpdateUrls.validate(currentUrl, "GitHub 下载源")
            val targetUrl = URL(currentUrl)
            val connection = (targetUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                this.connectTimeout = connectTimeout
                this.readTimeout = readTimeout
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "PeriodicTableMaintain-Updater")
                if (accept.contains("github") ||
                    targetUrl.host.equals("api.github.com", ignoreCase = true)
                ) {
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
            }
            if (trackAsActiveDownload && requestEpoch != null) {
                synchronized(this) {
                    if (requestEpoch != downloadEpoch) {
                        connection.disconnect()
                        throw CancellationException("更新下载已取消。")
                    }
                    activeDownloadConnection = connection
                }
            }
            val status = runCatching { connection.responseCode }.getOrElse { error ->
                connection.disconnect()
                throw error
            }
            if (status !in REDIRECT_STATUS_CODES) {
                return connection
            }
            if (redirectCount == MAX_REDIRECTS) {
                connection.disconnect()
                throw UpdateException("GitHub 重定向次数过多。")
            }
            val nextUrl = GitHubUpdateUrls.resolveRedirect(
                currentUrl = currentUrl,
                location = connection.getHeaderField("Location"),
            )
            connection.disconnect()
            currentUrl = nextUrl
        }
        throw UpdateException("GitHub 重定向次数过多。")
    }

    private fun ensureDownloadActive(requestEpoch: Long) {
        if (synchronized(this) { requestEpoch != downloadEpoch }) {
            throw CancellationException("更新下载已取消。")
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

    @Suppress("DEPRECATION")
    private fun verifyDownloadedApk(apkFile: File, manifest: UpdateManifest) {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val packageManager = context.packageManager
        val archive = packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: throw UpdateException("无法读取下载的 APK 包信息。")
        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            archive.versionCode.toLong()
        }
        if (archive.packageName != applicationId ||
            archiveVersionCode != manifest.versionCode.toLong() ||
            archive.versionName != manifest.versionName
        ) {
            throw UpdateException("APK 包名或版本与 update.json 不一致。")
        }

        val installed = packageManager.getPackageInfo(applicationId, flags)
        val archiveCertificates = signingCertificateSha256(archive)
        val installedCertificates = signingCertificateSha256(installed)
        if (archiveCertificates.isEmpty() ||
            installedCertificates.isEmpty() ||
            archiveCertificates != installedCertificates
        ) {
            throw UpdateException("APK 签名证书与当前应用不一致。")
        }
    }

    @Suppress("DEPRECATION")
    private fun signingCertificateSha256(
        packageInfo: PackageInfo,
    ): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.apkContentsSigners
        } else {
            packageInfo.signatures
        }.orEmpty()
        return signatures.mapTo(mutableSetOf()) { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") { byte -> "%02X".format(Locale.ROOT, byte.toInt() and 0xff) }
        }
    }

    private fun readGitHubError(connection: HttpURLConnection): String? {
        return runCatching {
            val body = connection.errorStream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { reader ->
                    readLimitedText(
                        reader = reader,
                        description = "GitHub 错误响应",
                        maxCharacters = MAX_ERROR_BODY_CHARACTERS,
                    )
                }
                ?: return@runCatching null
            val objectValue = JsonParser.parseString(body).asJsonObject
            objectValue.get("message")?.asString
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun readLimitedText(
        reader: java.io.Reader,
        description: String,
        maxCharacters: Int = MAX_METADATA_CHARACTERS,
    ): String {
        val output = StringBuilder()
        val buffer = CharArray(16 * 1024)
        while (true) {
            val read = reader.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            if (output.length + read > maxCharacters) {
                throw UpdateException("$description 超过允许的元数据大小。")
            }
            output.append(buffer, 0, read)
        }
        return output.toString()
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
        private const val MAX_REDIRECTS = 10
        private const val MAX_METADATA_CHARACTERS = 2 * 1024 * 1024
        private const val MAX_ERROR_BODY_CHARACTERS = 64 * 1024
        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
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
