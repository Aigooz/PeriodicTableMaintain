package io.github.periodictable.maintain.data

import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * Reads a user-data backup without first buffering a second copy of every
 * byte. The byte cap applies to the provider stream, including a UTF-8 BOM.
 */
internal object UserDataBackupReader {
    fun readUtf8(input: InputStream, maxBytes: Int): String {
        require(maxBytes > 0) { "备份大小上限必须为正数" }
        val limited = LimitedInputStream(input, maxBytes)
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val result = try {
            InputStreamReader(limited, decoder).use { reader ->
                val builder = StringBuilder(minOf(maxBytes / 2, 1024 * 1024))
                val buffer = CharArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (count > 0) {
                        if (builder.length + count > maxBytes) {
                            throw IOException("备份文本字符数超过字节上限")
                        }
                        builder.append(buffer, 0, count)
                    }
                }
                builder.toString()
            }
        } catch (error: CharacterCodingException) {
            throw IOException("备份文件不是有效的 UTF-8 编码", error)
        }
        runCatching {
            UserDataBackupSize.requireWithinLimit(result)
        }.exceptionOrNull()?.let { error ->
            throw IOException(error.message ?: "备份内容超过大小限制", error)
        }
        return result.removePrefix("\uFEFF")
    }

    private class LimitedInputStream(
        input: InputStream,
        private val maxBytes: Int,
    ) : InputStream() {
        private val delegate = input
        private var count = 0L

        override fun read(): Int {
            if (count >= maxBytes) {
                val extra = delegate.read()
                if (extra < 0) return -1
                throw limitException()
            }
            val value = delegate.read()
            if (value >= 0) count++
            return value
        }

        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (count >= maxBytes) {
                val extra = delegate.read()
                if (extra < 0) return -1
                throw limitException()
            }
            val allowed = minOf(length.toLong(), maxBytes - count).toInt()
            val read = delegate.read(bytes, offset, allowed)
            if (read > 0) count += read
            return read
        }

        override fun close() = delegate.close()

        private fun limitException(): IOException =
            IOException("备份文件超过 ${maxBytes / (1024 * 1024)} MiB 限制")
    }
}
