package io.github.periodictable.maintain.data

import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.security.MessageDigest
import java.util.UUID

/**
 * Writes a complete backup and verifies it by reading the destination back.
 *
 * SAF does not expose a portable atomic-replace operation. Before touching an
 * existing destination, this helper streams it into a private temporary file
 * and tries to restore that snapshot if the new write or verification fails.
 * Process death can still interrupt a provider write; callers must not claim
 * full atomicity.
 */
internal class BackupFileWriter(
    private val openInput: () -> InputStream?,
    private val openOutput: () -> OutputStream,
    private val maxBytes: Int = UserDataLimits.MAX_BACKUP_BYTES,
    private val tempDirectory: File = File(
        System.getProperty("java.io.tmpdir") ?: ".",
    ),
) {
    fun write(payload: ByteArray) {
        require(payload.size <= maxBytes) { "备份文件超过大小限制" }
        writeInternal { output -> output.write(payload) }
    }

    fun writeUtf8(text: String) {
        writeInternal { output ->
            val writer = OutputStreamWriter(output, Charsets.UTF_8)
            writer.write(text)
            writer.flush()
        }
    }

    private fun writeInternal(writePayload: (OutputStream) -> Unit) {
        val previous = snapshotExisting()
        var keepSnapshot = false
        try {
            writeAndVerify(writePayload)
        } catch (error: Exception) {
            val recoveryMessage = when {
                previous == null -> {
                    if (runCatching { truncateDestination() }.isSuccess) {
                        "目标文件此前不存在，未完成的空文件已清空。"
                    } else {
                        "目标文件此前不存在，且无法清理未完成文件，请检查目标位置。"
                    }
                }

                runCatching { restore(previous) }.isSuccess -> "已恢复原有文件。"
                else -> {
                    keepSnapshot = true
                    "未能恢复原有文件。旧内容快照已保留在应用私有缓存中，请检查备份目标。"
                }
            }
            throw IOException("备份写入或校验失败。$recoveryMessage", error)
        } finally {
            if (!keepSnapshot) previous?.delete()
        }
    }

    private fun snapshotExisting(): File? {
        val input = try {
            openInput()
        } catch (error: IOException) {
            throw IOException("目标文件已存在，但无法读取以保护旧内容", error)
        } ?: return null
        if (!tempDirectory.isDirectory && !tempDirectory.mkdirs()) {
            input.close()
            throw IOException("无法创建临时备份目录")
        }
        val snapshot = File(
            tempDirectory,
            "periodic-backup-${UUID.randomUUID()}.snapshot",
        )
        try {
            input.use { source ->
                FileOutputStream(snapshot).use { destination ->
                    copyLimited(source, destination)
                }
            }
            return snapshot
        } catch (error: Exception) {
            snapshot.delete()
            if (error is IOException) throw error
            throw IOException("无法保存目标文件的安全快照", error)
        }
    }

    private fun writeAndVerify(writePayload: (OutputStream) -> Unit) {
        val expected = measureWrittenBytes(writePayload)
        val actual = measureInput {
            openInput() ?: throw IOException("无法回读备份文件")
        }
        if (actual != expected) {
            throw IOException("备份文件回读校验不一致")
        }
    }

    private fun measureWrittenBytes(writePayload: (OutputStream) -> Unit): FileDigest {
        val digest = MessageDigest.getInstance("SHA-256")
        var count = 0L
        openOutput().use { output ->
            val limited = LimitedOutputStream(output, maxBytes)
            val digestOutput = java.security.DigestOutputStream(limited, digest)
            writePayload(digestOutput)
            digestOutput.flush()
            count = limited.count
        }
        return FileDigest(count, digest.digest())
    }

    private fun restore(snapshot: File) {
        writeAndVerify { output ->
            snapshot.inputStream().use { source ->
                copyLimited(source, output)
            }
        }
    }

    private fun truncateDestination() {
        openOutput().use { }
    }

    private fun measureInput(open: () -> InputStream): FileDigest {
        val digest = MessageDigest.getInstance("SHA-256")
        var count = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        open().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                count += read
                if (count > maxBytes) {
                    throw IOException("文件超过 ${maxBytes / (1024 * 1024)} MiB 处理上限")
                }
                digest.update(buffer, 0, read)
            }
        }
        return FileDigest(count, digest.digest())
    }

    private fun copyLimited(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw IOException("文件超过 ${maxBytes / (1024 * 1024)} MiB 处理上限")
            }
            output.write(buffer, 0, read)
        }
        output.flush()
    }

    private data class FileDigest(
        val byteCount: Long,
        val digest: ByteArray,
    ) {
        override fun equals(other: Any?): Boolean =
            other is FileDigest &&
                byteCount == other.byteCount &&
                digest.contentEquals(other.digest)

        override fun hashCode(): Int =
            31 * byteCount.hashCode() + digest.contentHashCode()
    }

    private class LimitedOutputStream(
        output: OutputStream,
        private val maxBytes: Int,
    ) : FilterOutputStream(output) {
        var count: Long = 0L
            private set

        override fun write(value: Int) {
            ensureCapacity(1)
            out.write(value)
            count++
        }

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            ensureCapacity(length)
            out.write(bytes, offset, length)
            count += length
        }

        private fun ensureCapacity(incoming: Int) {
            if (incoming < 0 || count + incoming > maxBytes) {
                throw IOException("备份文件超过 ${maxBytes / (1024 * 1024)} MiB 处理上限")
            }
        }
    }
}
