package io.github.periodictable.maintain.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.storage.StorageManager
import com.google.gson.JsonParser
import io.github.periodictable.maintain.BuildConfig
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Collections
import java.util.Locale
import java.util.concurrent.CancellationException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class UpdateClient(
    private val context: Context,
    private val latestReleaseApi: String,
    private val currentVersionCode: Int,
    private val applicationId: String,
    private val manifestAssetName: String,
    private val apkAssetName: String,
    private val mirrorReleaseApi: String = BuildConfig.UPDATE_LATEST_RELEASE_API_MIRROR,
    private val trustedMirrorHost: String = BuildConfig.UPDATE_MIRROR_HOST,
    private val fallbackReleasePageUrl: String = BuildConfig.UPDATE_RELEASES_URL,
) {
    private val activeDownloadConnections =
        Collections.synchronizedSet(mutableSetOf<HttpURLConnection>())

    @Volatile
    private var downloadEpoch = 0L

    fun cancelActiveDownload() {
        synchronized(this) {
            downloadEpoch++
            val connections = synchronized(activeDownloadConnections) {
                activeDownloadConnections.toList()
            }
            connections.forEach { connection ->
                runCatching { connection.disconnect() }
            }
        }
    }

    fun checkForUpdate(): ReleaseLookupResult {
        GitHubUpdateUrls.validateReleasePage(fallbackReleasePageUrl, "GitHub 发布页")
        val sourcePlan = GitHubUpdateUrls.updateMetadataSourcePlan(
            primaryUrl = latestReleaseApi,
            mirrorUrl = mirrorReleaseApi,
            trustedMirrorHost = trustedMirrorHost,
        )
        val failures = mutableListOf<Exception>()
        var schemaFailure: UpdateSchemaException? = null
        var available: ReleaseLookupResult.UpdateAvailable? = null
        var upToDate: ReleaseLookupResult.UpToDate? = null

        sourcePlan.forEach { sourceUrl ->
            try {
                val releaseJson = requestText(
                    url = sourceUrl,
                    accept = "application/vnd.github+json",
                    description = "检查 GitHub Release",
                    cacheKey = metadataCacheKey("release-api", sourceUrl),
                )
                val release = GitHubReleaseParser.parseRelease(releaseJson, trustedMirrorHost)
                val manifestAsset = GitHubReleaseParser.asset(release, manifestAssetName)
                val manifestFailures = mutableListOf<Exception>()
                val manifestJson = GitHubUpdateUrls
                    .assetDownloadUrlPlan(manifestAsset, trustedMirrorHost)
                    .firstNotNullOfOrNull { manifestUrl ->
                        try {
                            requestText(
                                url = manifestUrl,
                                accept = "application/octet-stream",
                                description = "读取更新清单",
                                cacheKey = metadataCacheKey(
                                    "update-manifest",
                                    manifestUrl,
                                ),
                            )
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            manifestFailures += error
                            null
                        }
                    }
                    ?: throw UpdateException(
                        "无法读取更新清单：" + manifestFailures
                            .mapNotNull { it.message?.takeIf(String::isNotBlank) }
                            .distinct()
                            .joinToString("；")
                            .ifBlank { "下载源均不可用" },
                        manifestFailures.lastOrNull(),
                    )
                when (
                    val result = GitHubReleaseParser.resolveRelease(
                        release = release,
                        manifestJson = manifestJson,
                        currentVersionCode = currentVersionCode,
                        applicationId = applicationId,
                        apkAssetName = apkAssetName,
                        trustedMirrorHost = trustedMirrorHost,
                    )
                ) {
                    is ReleaseLookupResult.UpdateAvailable -> {
                        if (
                            available == null ||
                            result.manifest.versionCode > available!!.manifest.versionCode
                        ) {
                            available = result
                        }
                    }
                    is ReleaseLookupResult.UpToDate -> {
                        if (upToDate == null) upToDate = result
                    }
                }
            } catch (error: UpdateSchemaException) {
                schemaFailure = error
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failures += error
            }
        }

        available?.let { return it }
        upToDate?.let { return it }
        schemaFailure?.let { throw it }
        val failureDetail = failures
            .mapNotNull { it.message?.takeIf { message -> message.isNotBlank() } }
            .distinct()
            .take(3)
            .joinToString("；")
        val message = buildString {
            append("检查更新失败，已尝试所有可信源。")
            if (failureDetail.isNotBlank()) {
                append("原因：")
                append(failureDetail)
                append("。")
            }
            append("请检查网络，或打开 GitHub 发布页手动下载：")
            append(fallbackReleasePageUrl)
        }
        throw UpdateException(
            message,
            failures.firstOrNull(),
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
            .filter { it.isFile && it.name != finalFile.name }
        previousStaleFiles.forEach { it.delete() }

        try {
            val downloaded = AtomicLong(0L)
            val lastReportAt = AtomicLong(0L)
            val reportLock = Any()
            onProgress(0L, manifest.apkByteSize)

            fun reportProgress(force: Boolean = false) {
                val current = downloaded.get()
                val now = System.nanoTime()
                synchronized(reportLock) {
                    if (
                        force ||
                        now - lastReportAt.get() >= PROGRESS_REPORT_INTERVAL_NS
                    ) {
                        lastReportAt.set(now)
                        onProgress(current, manifest.apkByteSize)
                    }
                }
            }

            val allowedMirrorHosts = GitHubUpdateUrls.downloadMirrorHosts(
                downloadMirrorUrls = manifest.downloadMirrorUrls,
                trustedMirrorHost = trustedMirrorHost,
            )
            val downloadUrls = GitHubUpdateUrls.assetDownloadUrlPlan(
                asset = asset,
                trustedMirrorHost = trustedMirrorHost,
                downloadMirrorUrls = manifest.downloadMirrorUrls,
            )
            var downloadFailure: Exception? = null
            for (sourceUrl in downloadUrls) {
                try {
                    ensureDownloadActive(requestEpoch)
                    partialFile.delete()
                    downloaded.set(0L)
                    reportProgress(force = true)
                    val useParallelRanges = shouldUseParallelRanges(
                        apkByteSize = manifest.apkByteSize,
                        serverSupportsRanges = supportsByteRanges(
                            url = sourceUrl,
                            requestEpoch = requestEpoch,
                            additionalTrustedHosts = allowedMirrorHosts,
                        ),
                    )
                    if (useParallelRanges) {
                        try {
                            downloadParallel(
                                url = sourceUrl,
                                destination = partialFile,
                                totalBytes = manifest.apkByteSize,
                                requestEpoch = requestEpoch,
                                downloaded = downloaded,
                                reportProgress = ::reportProgress,
                                additionalTrustedHosts = allowedMirrorHosts,
                            )
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            ensureDownloadActive(requestEpoch)
                            partialFile.delete()
                            downloaded.set(0L)
                            reportProgress(force = true)
                            downloadSequential(
                                url = sourceUrl,
                                destination = partialFile,
                                totalBytes = manifest.apkByteSize,
                                requestEpoch = requestEpoch,
                                downloaded = downloaded,
                                reportProgress = ::reportProgress,
                                additionalTrustedHosts = allowedMirrorHosts,
                            )
                        }
                    } else {
                        downloadSequential(
                            url = sourceUrl,
                            destination = partialFile,
                            totalBytes = manifest.apkByteSize,
                            requestEpoch = requestEpoch,
                            downloaded = downloaded,
                            reportProgress = ::reportProgress,
                            additionalTrustedHosts = allowedMirrorHosts,
                        )
                    }
                    downloadFailure = null
                    break
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    downloadFailure = error
                    partialFile.delete()
                    downloaded.set(0L)
                    reportProgress(force = true)
                }
            }
            if (downloadFailure != null) {
                throw downloadFailure
            }
            reportProgress(force = true)
            if (downloaded.get() != manifest.apkByteSize || partialFile.length() != manifest.apkByteSize) {
                throw UpdateException(
                    "下载字节数不匹配：收到 ${downloaded.get()}，期望 ${manifest.apkByteSize}。",
                )
            }
            onVerifying()
            val digest = MessageDigest.getInstance("SHA-256")
            BufferedInputStream(partialFile.inputStream()).use { input ->
                val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read > 0) digest.update(buffer, 0, read)
                }
            }
            val actualSha256 = digest.digest().joinToString("") { byte ->
                "%02X".format(Locale.ROOT, byte.toInt() and 0xff)
            }
            if (actualSha256 != manifest.normalizedSha256()) {
                throw UpdateException("安装包完整性校验失败，请重新下载。")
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
        }
    }

    private fun downloadSequential(
        url: String,
        destination: File,
        totalBytes: Long,
        requestEpoch: Long,
        downloaded: AtomicLong,
        reportProgress: (Boolean) -> Unit,
        additionalTrustedHosts: Set<String>,
    ) {
        var attempt = 0
        while (true) {
            attempt++
            ensureDownloadActive(requestEpoch)
            destination.delete()
            downloaded.set(0L)
            try {
                downloadSequentialAttempt(
                    url = url,
                    destination = destination,
                    totalBytes = totalBytes,
                    requestEpoch = requestEpoch,
                    downloaded = downloaded,
                    reportProgress = reportProgress,
                    additionalTrustedHosts = additionalTrustedHosts,
                )
                return
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (attempt >= MAX_TRANSIENT_RETRIES || !isTransientDownloadFailure(error)) {
                    throw UpdateException(
                        transientFailureMessage(
                            description = "下载安装包",
                            attempts = attempt,
                            failure = error,
                        ),
                        error,
                    )
                }
                destination.delete()
                downloaded.set(0L)
                reportProgress(true)
                sleepForRetry(retryDelayMillis(attempt, error))
            }
        }
    }

    private fun downloadSequentialAttempt(
        url: String,
        destination: File,
        totalBytes: Long,
        requestEpoch: Long,
        downloaded: AtomicLong,
        reportProgress: (Boolean) -> Unit,
        additionalTrustedHosts: Set<String>,
    ) {
        val connection = openConnection(
            url = url,
            accept = "application/octet-stream",
            connectTimeout = DOWNLOAD_CONNECT_TIMEOUT_MS,
            readTimeout = DOWNLOAD_READ_TIMEOUT_MS,
            trackAsActiveDownload = true,
            requestEpoch = requestEpoch,
            range = null,
            additionalTrustedHosts = additionalTrustedHosts,
        )
        try {
            ensureDownloadActive(requestEpoch)
            val status = connection.responseCode
            if (isTransientHttpStatus(status)) {
                throw TransientUpdateException(
                    message = "下载安装包失败：HTTP $status。",
                    retryAfterSeconds = retryAfterSeconds(connection),
                )
            }
            if (status !in 200..299) {
                throw UpdateException("下载安装包失败：HTTP $status。")
            }
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    while (downloaded.get() < totalBytes) {
                        ensureDownloadActive(requestEpoch)
                        val remaining = totalBytes - downloaded.get()
                        val requestedBytes = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = input.read(buffer, 0, requestedBytes)
                        if (read < 0) break
                        if (read == 0) continue
                        output.write(buffer, 0, read)
                        downloaded.addAndGet(read.toLong())
                        reportProgress(false)
                    }
                    output.fd.sync()
                }
            }
        } finally {
            untrackConnection(connection)
        }
    }

    private fun downloadParallel(
        url: String,
        destination: File,
        totalBytes: Long,
        requestEpoch: Long,
        downloaded: AtomicLong,
        reportProgress: (Boolean) -> Unit,
        additionalTrustedHosts: Set<String>,
    ) {
        val ranges = downloadByteRanges(totalBytes, DOWNLOAD_CONNECTION_COUNT)
        RandomAccessFile(destination, "rw").use { file ->
            file.setLength(totalBytes)
        }
        val executor = Executors.newFixedThreadPool(ranges.size) { runnable ->
            Thread(runnable, "periodic-update-range").apply { isDaemon = true }
        }
        try {
            val futures = ranges.map { range ->
                executor.submit {
                    downloadRange(
                        url = url,
                        destination = destination,
                        range = range,
                        requestEpoch = requestEpoch,
                        downloaded = downloaded,
                        reportProgress = reportProgress,
                        additionalTrustedHosts = additionalTrustedHosts,
                    )
                }
            }
            try {
                futures.forEach { future ->
                    future.get()
                }
            } catch (error: java.util.concurrent.ExecutionException) {
                val cause = error.cause
                disconnectActiveDownloads()
                when (cause) {
                    is CancellationException -> throw cause
                    is UpdateException -> throw cause
                    else -> throw UpdateException(
                        networkMessage(cause as? Exception ?: Exception(cause)),
                        cause,
                    )
                }
            } catch (error: CancellationException) {
                disconnectActiveDownloads()
                throw error
            } catch (error: Exception) {
                disconnectActiveDownloads()
                throw error
            }
        } finally {
            executor.shutdownNow()
            runCatching {
                executor.awaitTermination(
                    PARALLEL_SHUTDOWN_WAIT_SECONDS,
                    TimeUnit.SECONDS,
                )
            }
        }
    }

    private fun downloadRange(
        url: String,
        destination: File,
        range: LongRange,
        requestEpoch: Long,
        downloaded: AtomicLong,
        reportProgress: (Boolean) -> Unit,
        additionalTrustedHosts: Set<String>,
    ) {
        val connection = openConnection(
            url = url,
            accept = "application/octet-stream",
            connectTimeout = DOWNLOAD_CONNECT_TIMEOUT_MS,
            readTimeout = DOWNLOAD_READ_TIMEOUT_MS,
            trackAsActiveDownload = true,
            requestEpoch = requestEpoch,
            range = range,
            additionalTrustedHosts = additionalTrustedHosts,
        )
        try {
            ensureDownloadActive(requestEpoch)
            val status = connection.responseCode
            if (isTransientHttpStatus(status)) {
                throw TransientUpdateException(
                    message = "下载服务器未接受分段请求：HTTP $status。",
                    retryAfterSeconds = retryAfterSeconds(connection),
                )
            }
            if (status != HttpURLConnection.HTTP_PARTIAL) {
                throw UpdateException("下载服务器未接受分段请求：HTTP $status。")
            }
            val contentRange = connection.getHeaderField("Content-Range").orEmpty()
            if (!contentRange.startsWith("bytes ${range.first}-", ignoreCase = true)) {
                throw UpdateException("下载服务器返回了不匹配的分段范围。")
            }
            BufferedInputStream(connection.inputStream).use { input ->
                RandomAccessFile(destination, "rw").use { output ->
                    output.seek(range.first)
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    var received = 0L
                    val expected = range.last - range.first + 1L
                    while (received < expected) {
                        ensureDownloadActive(requestEpoch)
                        val read = input.read(
                            buffer,
                            0,
                            minOf(buffer.size.toLong(), expected - received).toInt(),
                        )
                        if (read < 0) break
                        if (read == 0) continue
                        output.write(buffer, 0, read)
                        received += read
                        downloaded.addAndGet(read.toLong())
                        reportProgress(false)
                    }
                    if (received != expected) {
                        throw UpdateException(
                            "分段下载不完整：收到 $received，期望 $expected。",
                        )
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } finally {
            untrackConnection(connection)
        }
    }

    private fun supportsByteRanges(
        url: String,
        requestEpoch: Long,
        additionalTrustedHosts: Set<String>,
    ): Boolean {
        var attempt = 0
        while (true) {
            attempt++
            try {
                val probe = openConnection(
                    url = url,
                    accept = "application/octet-stream",
                    connectTimeout = DOWNLOAD_CONNECT_TIMEOUT_MS,
                    readTimeout = DOWNLOAD_READ_TIMEOUT_MS,
                    trackAsActiveDownload = true,
                    requestEpoch = requestEpoch,
                    range = 0L..0L,
                    additionalTrustedHosts = additionalTrustedHosts,
                )
                try {
                    val status = probe.responseCode
                    if (isTransientHttpStatus(status)) {
                        throw TransientUpdateException(
                            message = "探测分段下载能力失败：HTTP $status。",
                            retryAfterSeconds = retryAfterSeconds(probe),
                        )
                    }
                    return status == HttpURLConnection.HTTP_PARTIAL
                } finally {
                    untrackConnection(probe)
                }
            } catch (error: Exception) {
                if (attempt >= MAX_TRANSIENT_RETRIES || !isTransientDownloadFailure(error)) {
                    return false
                }
                sleepForRetry(retryDelayMillis(attempt, error))
            }
        }
    }

    private fun requestText(
        url: String,
        accept: String,
        description: String,
        cacheKey: String,
    ): String {
        val bodyFile = metadataCacheFile(cacheKey, "body")
        val etagFile = metadataCacheFile(cacheKey, "etag")
        return runTransientRetry(description) {
            val cachedBody = bodyFile.takeIf { it.isFile }?.readText(Charsets.UTF_8)
            val cachedEtag = etagFile.takeIf { it.isFile }
                ?.readText(Charsets.UTF_8)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            val connection = openConnection(
                url = url,
                accept = accept,
                connectTimeout = METADATA_CONNECT_TIMEOUT_MS,
                readTimeout = METADATA_READ_TIMEOUT_MS,
                trackAsActiveDownload = false,
                requestEpoch = null,
                range = null,
                ifNoneMatch = cachedEtag,
            )
            try {
                val status = connection.responseCode
                if (status == HttpURLConnection.HTTP_NOT_MODIFIED) {
                    return@runTransientRetry cachedBody ?: throw UpdateException(
                        "$description 返回未修改，但本机没有可用缓存。请稍后重试。",
                    )
                }
                if (status !in 200..299) {
                    val detail = readGitHubError(connection)
                    val message =
                        "$description 失败：HTTP $status${detail?.let { "，$it" }.orEmpty()}。"
                    if (isTransientHttpStatus(status)) {
                        throw TransientUpdateException(
                            message = message,
                            retryAfterSeconds = retryAfterSeconds(connection),
                        )
                    }
                    throw UpdateException(message)
                }
                val body = connection.inputStream
                    .bufferedReader(Charsets.UTF_8)
                    .use { reader -> readLimitedText(reader, description) }
                writeCacheTextAtomically(bodyFile, body)
                val etag = connection.getHeaderField("ETag")?.trim()
                if (etag.isNullOrBlank()) {
                    etagFile.delete()
                } else {
                    writeCacheTextAtomically(etagFile, etag)
                }
                body
            } finally {
                untrackConnection(connection)
            }
        }
    }

    private inline fun <T> runTransientRetry(
        description: String,
        block: () -> T,
    ): T {
        var lastFailure: Exception? = null
        for (attempt in 1..MAX_TRANSIENT_RETRIES) {
            try {
                return block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                lastFailure = error
                val retryable = isTransientDownloadFailure(error)
                if (!retryable || attempt >= MAX_TRANSIENT_RETRIES) {
                    if (error is UpdateException && error !is TransientUpdateException) {
                        throw error
                    }
                    throw UpdateException(
                        message = transientFailureMessage(description, attempt, error),
                        cause = error,
                    )
                }
                sleepForRetry(retryDelayMillis(attempt, error))
            }
        }
        throw UpdateException(
            transientFailureMessage(
                description = description,
                attempts = MAX_TRANSIENT_RETRIES,
                failure = lastFailure ?: Exception("unknown network failure"),
            ),
        )
    }

    private fun metadataCacheFile(cacheKey: String, suffix: String): File {
        val cacheDirectory = File(context.cacheDir, "updates/metadata")
        if (!cacheDirectory.exists() && !cacheDirectory.mkdirs()) {
            throw UpdateException("无法创建更新元数据缓存目录。")
        }
        if (!cacheDirectory.isDirectory) {
            throw UpdateException("更新元数据缓存路径不是目录。")
        }
        val safeKey = cacheKey.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(cacheDirectory, "$safeKey.$suffix")
    }

    private fun metadataCacheKey(prefix: String, url: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(Locale.ROOT, byte.toInt() and 0xff) }
        return "$prefix-$digest"
    }

    private fun writeCacheTextAtomically(destination: File, text: String) {
        val temporary = File(destination.parentFile, "${destination.name}.tmp")
        temporary.writeText(text, Charsets.UTF_8)
        if (destination.exists() && !destination.delete()) {
            temporary.delete()
            throw UpdateException("无法替换旧的更新元数据缓存。")
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete()
            throw UpdateException("无法保存更新元数据缓存。")
        }
    }

    private fun openConnection(
        url: String,
        accept: String,
        connectTimeout: Int,
        readTimeout: Int,
        trackAsActiveDownload: Boolean,
        requestEpoch: Long?,
        range: LongRange?,
        ifNoneMatch: String? = null,
        additionalTrustedHosts: Set<String> = emptySet(),
    ): HttpURLConnection {
        var currentUrl = url
        repeat(MAX_REDIRECTS + 1) { redirectCount ->
            GitHubUpdateUrls.validate(
                value = currentUrl,
                label = "更新下载源",
                trustedMirrorHost = trustedMirrorHost,
                additionalTrustedHosts = additionalTrustedHosts,
            )
            val targetUrl = URL(currentUrl)
            val connection = (targetUrl.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                this.connectTimeout = connectTimeout
                this.readTimeout = readTimeout
                setRequestProperty("Accept", accept)
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", "PeriodicTableMaintain-Updater")
                if (accept.contains("github") ||
                    targetUrl.host.equals("api.github.com", ignoreCase = true)
                ) {
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
                range?.let { setRequestProperty("Range", "bytes=${it.first}-${it.last}") }
                ifNoneMatch?.let { setRequestProperty("If-None-Match", it) }
            }
            if (trackAsActiveDownload && requestEpoch != null) {
                synchronized(this) {
                    if (requestEpoch != downloadEpoch) {
                        connection.disconnect()
                        throw CancellationException("更新下载已取消。")
                    }
                    synchronized(activeDownloadConnections) {
                        activeDownloadConnections += connection
                    }
                }
            }
            val status = runCatching { connection.responseCode }.getOrElse { error ->
                untrackConnection(connection)
                throw error
            }
            if (status !in REDIRECT_STATUS_CODES) {
                return connection
            }
            if (redirectCount == MAX_REDIRECTS) {
                untrackConnection(connection)
                throw UpdateException("更新重定向次数过多。")
            }
            val nextUrl = GitHubUpdateUrls.resolveRedirect(
                currentUrl = currentUrl,
                location = connection.getHeaderField("Location"),
                trustedMirrorHost = trustedMirrorHost,
                additionalTrustedHosts = additionalTrustedHosts,
            )
            untrackConnection(connection)
            currentUrl = nextUrl
        }
        throw UpdateException("更新重定向次数过多。")
    }

    private fun untrackConnection(connection: HttpURLConnection) {
        synchronized(activeDownloadConnections) {
            activeDownloadConnections.remove(connection)
        }
        runCatching { connection.disconnect() }
    }

    private fun disconnectActiveDownloads() {
        val connections = synchronized(activeDownloadConnections) {
            activeDownloadConnections.toList()
        }
        connections.forEach { connection ->
            runCatching { connection.disconnect() }
        }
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
            ?: throw UpdateException("无法读取下载安装包的包信息。")
        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            archive.versionCode.toLong()
        }
        if (archive.packageName != applicationId ||
            archiveVersionCode != manifest.versionCode.toLong() ||
            archive.versionName != manifest.versionName
        ) {
            throw UpdateException("安装包包名或版本与更新清单不一致。")
        }

        val installed = packageManager.getPackageInfo(applicationId, flags)
        val archiveCertificates = signingCertificateSha256(archive)
        val installedCertificates = signingCertificateSha256(installed)
        if (archiveCertificates.isEmpty() ||
            installedCertificates.isEmpty() ||
            archiveCertificates != installedCertificates
        ) {
            throw UpdateException("安装包签名证书与当前应用不一致。")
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

    private fun retryAfterSeconds(connection: HttpURLConnection): Long? =
        connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()

    private fun sleepForRetry(delayMillis: Long) {
        try {
            Thread.sleep(delayMillis)
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw CancellationException("更新操作已中断。").apply { initCause(error) }
        }
    }

    private fun isTransientDownloadFailure(error: Exception): Boolean =
        error is TransientUpdateException ||
            error is java.net.SocketTimeoutException ||
            error is java.net.ConnectException ||
            error is java.net.UnknownHostException ||
            error is java.net.SocketException ||
            error is java.io.InterruptedIOException

    private fun transientFailureMessage(
        description: String,
        attempts: Int,
        failure: Exception,
    ): String {
        val detail = failure.message?.takeIf { it.isNotBlank() }
        return buildString {
            append(description)
            append(" 在尝试 ")
            append(attempts)
            append(" 次后仍失败")
            if (detail != null) {
                append("：")
                append(detail)
            }
            append("。请检查网络或稍后重试；若持续失败，请打开 GitHub 发布页手动下载：")
            append(fallbackReleasePageUrl)
        }
    }

    companion object {
        private const val METADATA_CONNECT_TIMEOUT_MS = 20_000
        private const val METADATA_READ_TIMEOUT_MS = 30_000
        private const val DOWNLOAD_CONNECT_TIMEOUT_MS = 20_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
        private const val MAX_TRANSIENT_RETRIES = 3
        private const val PROGRESS_REPORT_INTERVAL_NS = 100_000_000L
        private const val MAX_REDIRECTS = 10
        private const val MAX_METADATA_CHARACTERS = 2 * 1024 * 1024
        private const val MAX_ERROR_BODY_CHARACTERS = 64 * 1024
        private const val DOWNLOAD_BUFFER_BYTES = 1024 * 1024
        private const val DOWNLOAD_CONNECTION_COUNT = 4
        private const val MIN_PARALLEL_DOWNLOAD_BYTES = 4L * 1024L * 1024L
        private const val PARALLEL_SHUTDOWN_WAIT_SECONDS = 3L
        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
    }
}

internal class TransientUpdateException(
    message: String,
    cause: Throwable? = null,
    val retryAfterSeconds: Long? = null,
) : UpdateException(message, cause)

private val TRANSIENT_HTTP_STATUSES = setOf(408, 425, 429, 500, 502, 503, 504)

internal fun isTransientHttpStatus(status: Int): Boolean =
    status in TRANSIENT_HTTP_STATUSES

internal fun retryDelayMillis(
    attempt: Int,
    retryAfterSeconds: Long? = null,
): Long {
    val exponential = 1_000L shl minOf(attempt - 1, 5).coerceAtLeast(0)
    val headerDelay = retryAfterSeconds?.coerceIn(0L, 30L)?.times(1_000L) ?: 0L
    return minOf(maxOf(exponential, headerDelay), 30_000L)
}

internal fun retryDelayMillis(attempt: Int, error: Exception): Long =
    retryDelayMillis(
        attempt = attempt,
        retryAfterSeconds = (error as? TransientUpdateException)?.retryAfterSeconds,
    )

internal fun downloadByteRanges(totalBytes: Long, parts: Int = 4): List<LongRange> {
    require(totalBytes >= 0L) { "totalBytes must not be negative" }
    if (totalBytes == 0L) return emptyList()
    val requestedParts = parts.coerceIn(1, 8)
    val partCount = minOf(requestedParts.toLong(), totalBytes).toInt()
    val baseSize = totalBytes / partCount
    val remainder = totalBytes % partCount
    var start = 0L
    return (0 until partCount).map { index ->
        val size = baseSize + if (index < remainder) 1L else 0L
        val end = start + size - 1L
        val range = start..end
        start = end + 1L
        range
    }
}

internal fun shouldUseParallelRanges(
    apkByteSize: Long,
    serverSupportsRanges: Boolean,
): Boolean = apkByteSize >= 4L * 1024L * 1024L && serverSupportsRanges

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
