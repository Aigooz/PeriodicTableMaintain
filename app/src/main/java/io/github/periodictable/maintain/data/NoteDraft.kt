package io.github.periodictable.maintain.data

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.UUID

data class RestoredNoteDraft(
    val elementNumber: Int,
    val text: String,
)

/**
 * Stores one unsaved note draft in private app storage. The file is replaced
 * only after a complete write and checksum verification. Drafts are excluded
 * from the formal user-data backup.
 */
class NoteDraftStore(context: Context) {
    private val directory = File(context.applicationContext.filesDir, "drafts")

    fun read(elementNumber: Int): RestoredNoteDraft? {
        require(elementNumber in 1..118) { "笔记元素编号不合法" }
        val file = draftFile(elementNumber)
        if (!file.isFile) return null
        return runCatching {
            parse(
                expectedElementNumber = elementNumber,
                bytes = file.inputStream().use {
                    readLimited(
                        it,
                        MAGIC.size + 4 + CHECKSUM_BYTES +
                            UserDataLimits.MAX_STORED_NOTE_BYTES,
                    )
                },
            )
        }.onFailure {
            runCatching { file.delete() }
        }.getOrNull()
    }

    fun write(elementNumber: Int, text: String) {
        require(elementNumber in 1..118) { "笔记元素编号不合法" }
        UserDataText.requireWellFormedUtf16(text, "笔记草稿")
        require(text.isNotBlank()) { "空白草稿不应写入本机" }
        val normalised = normaliseNewlines(text)
        val payload = envelope(elementNumber, normalised).toByteArray(Charsets.UTF_8)
        require(payload.size <= UserDataLimits.MAX_STORED_NOTE_BYTES) {
            "笔记草稿超过本机存储上限"
        }
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IOException("无法创建笔记草稿目录")
        }

        val target = draftFile(elementNumber)
        val temporary = File(directory, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(frame(payload))
                output.fd.sync()
            }
            val verified = temporary.inputStream().use {
                readLimited(
                    it,
                    MAGIC.size + 4 + CHECKSUM_BYTES +
                        UserDataLimits.MAX_STORED_NOTE_BYTES,
                )
            }.let { parse(elementNumber, it) }
            require(verified.text == normalised) { "笔记草稿回读校验失败" }
            if (!temporary.renameTo(target)) {
                throw IOException("无法替换笔记草稿文件")
            }
            deleteOtherDrafts(target.name)
        } catch (error: Exception) {
            runCatching { temporary.delete() }
            throw IOException("笔记草稿写入失败", error)
        }
    }

    fun delete() {
        if (!directory.isDirectory) return
        directory.listFiles().orEmpty().forEach { file ->
            if (file.isFile) file.delete()
        }
    }

    private fun frame(payload: ByteArray): ByteArray {
        val checksum = MessageDigest.getInstance("SHA-256").digest(payload)
        return ByteBuffer.allocate(MAGIC.size + 4 + CHECKSUM_BYTES + payload.size)
            .put(MAGIC)
            .putInt(payload.size)
            .put(checksum)
            .put(payload)
            .array()
    }

    private fun parse(expectedElementNumber: Int, bytes: ByteArray): RestoredNoteDraft {
        require(bytes.size >= MAGIC.size + 4 + CHECKSUM_BYTES) {
            "草稿文件过短"
        }
        require(bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            "草稿文件头无效"
        }
        var offset = MAGIC.size
        val payloadLength = ByteBuffer.wrap(bytes, offset, 4).int
        offset += 4
        require(
            payloadLength in 1..UserDataLimits.MAX_STORED_NOTE_BYTES,
        ) { "草稿长度无效" }
        require(bytes.size == offset + CHECKSUM_BYTES + payloadLength) {
            "草稿长度不一致"
        }
        val expectedChecksum = bytes.copyOfRange(offset, offset + CHECKSUM_BYTES)
        offset += CHECKSUM_BYTES
        val payload = bytes.copyOfRange(offset, bytes.size)
        require(
            MessageDigest.getInstance("SHA-256").digest(payload)
                .contentEquals(expectedChecksum),
        ) { "草稿校验失败" }

        val root = try {
            JsonParser.parseString(decodeUtf8(payload)).asJsonObject
        } catch (error: Exception) {
            throw IllegalArgumentException("草稿正文格式无效", error)
        }
        require(root.keySet() == DRAFT_FIELDS) { "草稿字段无效" }
        val version = root.get("version").asInt
        val elementNumber = root.get("elementNumber").asInt
        val text = root.get("text").asString
        require(version == DRAFT_VERSION) { "草稿版本无效" }
        require(elementNumber == expectedElementNumber) { "草稿元素编号不匹配" }
        require(text.isNotBlank()) { "草稿正文为空" }
        UserDataText.requireWellFormedUtf16(text, "笔记草稿")
        return RestoredNoteDraft(elementNumber = elementNumber, text = text)
    }

    private fun envelope(elementNumber: Int, text: String): String =
        JsonObject().apply {
            addProperty("version", DRAFT_VERSION)
            addProperty("elementNumber", elementNumber)
            addProperty("text", text)
        }.toString()

    private fun readLimited(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream(minOf(maxBytes, 1024 * 1024))
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            count += read
            require(count <= maxBytes) { "笔记草稿超过大小上限" }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun decodeUtf8(bytes: ByteArray): String {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (error: CharacterCodingException) {
            throw IllegalArgumentException("草稿正文不是有效 UTF-8", error)
        }
    }

    private fun draftFile(elementNumber: Int): File =
        File(directory, "note-$elementNumber-$DIRECTORY_VERSION.json")

    private fun deleteOtherDrafts(keepName: String) {
        directory.listFiles().orEmpty().forEach { file ->
            if (file.isFile &&
                file.name.startsWith("note-") &&
                file.name != keepName
            ) {
                file.delete()
            }
        }
    }

    private fun normaliseNewlines(value: String): String =
        value.replace("\r\n", "\n").replace('\r', '\n')

    private companion object {
        const val DIRECTORY_VERSION = "v1"
        const val DRAFT_VERSION = 1
        const val CHECKSUM_BYTES = 32
        val MAGIC = "PTNDRFT1".toByteArray(Charsets.US_ASCII)
        val DRAFT_FIELDS = setOf("version", "elementNumber", "text")
    }
}
