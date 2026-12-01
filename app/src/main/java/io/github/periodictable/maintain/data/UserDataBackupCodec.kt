package io.github.periodictable.maintain.data

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader
import java.nio.charset.StandardCharsets

private const val BACKUP_FORMAT = "periodic-table-maintain-backup"
private const val BACKUP_VERSION = 1
private const val MAX_JSON_ARRAY_ELEMENTS = 118
private const val MIN_REASONABLE_TIMESTAMP_MS = 0L
private const val MAX_REASONABLE_TIMESTAMP_MS = 253_402_300_799_999L // 9999-12-31T23:59:59.999Z
private val INTEGER_LITERAL = Regex("""-?(?:0|[1-9][0-9]*)""")

private val ROOT_FIELDS = setOf(
    "format",
    "version",
    "exportedAtEpochMs",
    "favorites",
    "notes",
    "preferences",
)
private val NOTE_FIELDS = setOf("elementNumber", "text", "updatedAtEpochMs")
private val GSON = Gson()

data class UserDataBackup(
    val format: String = BACKUP_FORMAT,
    val version: Int = BACKUP_VERSION,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val favorites: Set<Int> = emptySet(),
    val notes: List<UserDataBackupNote> = emptyList(),
    val preferences: Map<String, String> = emptyMap(),
)

data class UserDataBackupNote(
    val elementNumber: Int,
    val text: String,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)

object UserDataBackupCodec {
    fun validateForImport(backup: UserDataBackup) {
        validateBackup(backup)
    }

    fun encode(backup: UserDataBackup): String {
        validateBackup(backup)

        val root = JsonObject().apply {
            addProperty("format", BACKUP_FORMAT)
            addProperty("version", BACKUP_VERSION)
            addProperty("exportedAtEpochMs", backup.exportedAtEpochMs)

            add(
                "favorites",
                JsonArray().apply {
                    backup.favorites.sorted().forEach { add(it) }
                },
            )
            add(
                "notes",
                JsonArray().apply {
                    backup.notes
                        .sortedBy { it.elementNumber }
                        .forEach { note ->
                            add(
                                JsonObject().apply {
                                    addProperty("elementNumber", note.elementNumber)
                                    addProperty("text", note.text)
                                    addProperty("updatedAtEpochMs", note.updatedAtEpochMs)
                                },
                            )
                        }
                },
            )
            add(
                "preferences",
                JsonObject().apply {
                    backup.preferences.keys.sorted().forEach { key ->
                        addProperty(key, backup.preferences.getValue(key))
                    }
                },
            )
        }
        val encoded = GSON.toJson(root)
        val encodedBytes = encoded.toByteArray(StandardCharsets.UTF_8)
        if (encodedBytes.size > UserDataLimits.MAX_BACKUP_BYTES) {
            throw IllegalArgumentException("备份内容过大，无法形成可再次导入的文件")
        }
        return encoded
    }

    fun decode(json: String): UserDataBackup {
        if (json.isBlank()) throw IllegalArgumentException("备份内容为空")
        UserDataText.requireWellFormedUtf16(json, "备份 JSON")
        UserDataBackupSize.requireWithinLimit(json)

        return try {
            val reader = JsonReader(StringReader(json))
            reader.setStrictness(Strictness.STRICT)
            val backup = parseBackup(reader)
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw IllegalArgumentException("备份 JSON 包含多余内容")
            }
            backup
        } catch (error: IllegalArgumentException) {
            throw error
        } catch (error: Exception) {
            throw IllegalArgumentException("备份 JSON 格式不合法", error)
        }
    }

    private fun parseBackup(reader: JsonReader): UserDataBackup {
        val format = parseRoot(reader)
        validateTimestamp(format.exportedAtEpochMs, "导出时间")
        validateBackup(format)
        return format
    }

    private fun parseRoot(reader: JsonReader): UserDataBackup {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            throw IllegalArgumentException("备份根节点必须是 JSON 对象")
        }
        reader.beginObject()
        val seen = linkedSetOf<String>()
        var format: String? = null
        var version: Long? = null
        var exportedAtEpochMs: Long? = null
        var favorites: Set<Int>? = null
        var notes: List<UserDataBackupNote>? = null
        var preferences: Map<String, String>? = null
        while (reader.hasNext()) {
            val key = reader.nextName()
            if (!seen.add(key)) {
                throw IllegalArgumentException("备份 JSON 存在重复键：$.$key")
            }
            when (key) {
                "format" -> format = parseRootString(reader, key)
                "version" -> version = parseRootInteger(reader, key)
                "exportedAtEpochMs" -> exportedAtEpochMs = parseRootInteger(reader, key)
                "favorites" -> favorites = parseFavorites(reader)
                "notes" -> notes = parseNotes(reader)
                "preferences" -> preferences = parsePreferences(reader)
                else -> throw IllegalArgumentException("备份根对象包含未知字段：$key")
            }
        }
        reader.endObject()
        if (seen != ROOT_FIELDS) {
            val missing = ROOT_FIELDS - seen
            throw IllegalArgumentException("备份根对象缺少字段：${missing.sorted().joinToString()}")
        }
        val checkedFormat = format
            ?: throw IllegalArgumentException("备份格式缺少字段")
        if (checkedFormat != BACKUP_FORMAT) {
            throw IllegalArgumentException("备份格式标识不受支持")
        }
        val checkedVersion = version
            ?: throw IllegalArgumentException("备份版本缺少字段")
        val checkedExportedAt = exportedAtEpochMs
            ?: throw IllegalArgumentException("导出时间缺少字段")
        if (checkedVersion != BACKUP_VERSION.toLong()) {
            throw IllegalArgumentException("备份版本不受支持：$checkedVersion")
        }
        val checkedFavorites = favorites
            ?: throw IllegalArgumentException("收藏缺少字段")
        val checkedNotes = notes
            ?: throw IllegalArgumentException("笔记缺少字段")
        val checkedPreferences = preferences
            ?: throw IllegalArgumentException("偏好设置缺少字段")
        val totalRecords = checkedFavorites.size.toLong() +
            checkedNotes.size +
            checkedPreferences.size
        if (totalRecords > UserDataLimits.MAX_TOTAL_RECORDS) {
            throw IllegalArgumentException("备份记录总数过多")
        }
        return UserDataBackup(
            format = checkedFormat,
            version = checkedVersion.toInt(),
            exportedAtEpochMs = checkedExportedAt,
            favorites = checkedFavorites,
            notes = checkedNotes,
            preferences = checkedPreferences,
        )
    }

    private fun parseRootString(reader: JsonReader, field: String): String =
        when (field) {
            "format" -> readString(reader, "备份格式")
            else -> readString(reader, field)
        }

    private fun parseRootInteger(reader: JsonReader, field: String): Long =
        when (field) {
            "version" -> readInteger(reader, "备份版本")
            "exportedAtEpochMs" -> readInteger(reader, "导出时间")
            else -> readInteger(reader, field)
        }

    private fun parseFavorites(reader: JsonReader): Set<Int> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            throw IllegalArgumentException("收藏必须是数组")
        }
        reader.beginArray()
        val favorites = linkedSetOf<Int>()
        while (reader.hasNext()) {
            if (favorites.size >= MAX_JSON_ARRAY_ELEMENTS) {
                throw IllegalArgumentException("收藏数组元素过多")
            }
            val number = readInteger(reader, "收藏元素编号")
            if (number !in 1L..118L) {
                throw IllegalArgumentException("收藏元素编号超出范围")
            }
            if (!favorites.add(number.toInt())) {
                throw IllegalArgumentException("收藏元素编号重复：$number")
            }
        }
        reader.endArray()
        return favorites
    }

    private fun parseNotes(reader: JsonReader): List<UserDataBackupNote> {
        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
            throw IllegalArgumentException("笔记必须是数组")
        }
        reader.beginArray()
        val notes = mutableListOf<UserDataBackupNote>()
        val noteNumbers = mutableSetOf<Int>()
        while (reader.hasNext()) {
            if (notes.size >= MAX_JSON_ARRAY_ELEMENTS) {
                throw IllegalArgumentException("笔记数组元素过多")
            }
            val index = notes.size
            val note = parseNote(reader, index)
            if (!noteNumbers.add(note.elementNumber)) {
                throw IllegalArgumentException("笔记元素编号重复：${note.elementNumber}")
            }
            notes += note
        }
        reader.endArray()
        return notes
    }

    private fun parseNote(reader: JsonReader, index: Int): UserDataBackupNote {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            throw IllegalArgumentException("notes[$index] 必须是 JSON 对象")
        }
        reader.beginObject()
        val seen = linkedSetOf<String>()
        var elementNumber: Long? = null
        var text: String? = null
        var updatedAtEpochMs: Long? = null
        while (reader.hasNext()) {
            val key = reader.nextName()
            if (!seen.add(key)) {
                throw IllegalArgumentException("备份 JSON 存在重复键：notes[$index].$key")
            }
            when (key) {
                "elementNumber" -> elementNumber =
                    readInteger(reader, "notes[$index].elementNumber")
                "text" -> text = readString(reader, "notes[$index].text")
                "updatedAtEpochMs" -> updatedAtEpochMs =
                    readInteger(reader, "notes[$index].updatedAtEpochMs")
                else -> throw IllegalArgumentException(
                    "notes[$index] 包含未知字段：$key",
                )
            }
        }
        reader.endObject()
        if (seen != NOTE_FIELDS) {
            val missing = NOTE_FIELDS - seen
            throw IllegalArgumentException(
                "notes[$index] 缺少字段：${missing.sorted().joinToString()}",
            )
        }
        val checkedElementNumber = elementNumber
            ?: throw IllegalArgumentException("notes[$index].elementNumber 缺少字段")
        if (checkedElementNumber !in 1L..118L) {
            throw IllegalArgumentException("笔记元素编号超出范围")
        }
        return UserDataBackupNote(
            elementNumber = checkedElementNumber.toInt(),
            text = text ?: throw IllegalArgumentException("notes[$index].text 缺少字段"),
            updatedAtEpochMs = updatedAtEpochMs
                ?: throw IllegalArgumentException(
                    "notes[$index].updatedAtEpochMs 缺少字段",
                ),
        )
    }

    private fun parsePreferences(reader: JsonReader): Map<String, String> {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            throw IllegalArgumentException("偏好设置必须是对象")
        }
        reader.beginObject()
        val preferences = linkedMapOf<String, String>()
        val keys = linkedSetOf<String>()
        while (reader.hasNext()) {
            val key = reader.nextName()
            if (preferences.size >= UserDataLimits.MAX_PREFERENCES) {
                throw IllegalArgumentException("偏好设置记录过多（对象字段超过上限）")
            }
            if (!keys.add(key)) {
                throw IllegalArgumentException("备份 JSON 存在重复键：preferences.$key")
            }
            if (key.isBlank()) throw IllegalArgumentException("偏好设置键不能为空")
            UserDataText.requireWellFormedUtf16(key, "偏好设置键")
            if (UserDataText.utf8ByteCount(key, "偏好设置键") >
                UserDataLimits.MAX_PREFERENCE_KEY_LENGTH
            ) {
                throw IllegalArgumentException("偏好设置键过长")
            }
            val value = readString(reader, "偏好设置值")
            UserDataText.requireWellFormedUtf16(value, "偏好设置值")
            if (UserDataText.utf8ByteCount(value, "偏好设置值") >
                UserDataLimits.MAX_PREFERENCE_VALUE_LENGTH
            ) {
                throw IllegalArgumentException("偏好设置值过长")
            }
            preferences[key] = value
        }
        reader.endObject()
        return preferences
    }

    private fun readString(reader: JsonReader, location: String): String {
        if (reader.peek() != JsonToken.STRING) {
            throw IllegalArgumentException("$location 必须是字符串")
        }
        return reader.nextString()
    }

    private fun readInteger(reader: JsonReader, location: String): Long {
        if (reader.peek() != JsonToken.NUMBER) {
            throw IllegalArgumentException("$location 必须是整数")
        }
        val raw = reader.nextString()
        if (!INTEGER_LITERAL.matches(raw)) {
            throw IllegalArgumentException("$location 必须是整数")
        }
        if (raw.length > 20) {
            throw IllegalArgumentException("$location 超出整数范围")
        }
        return raw.toLongOrNull()
            ?: throw IllegalArgumentException("$location 超出整数范围")
    }

    private fun validateBackup(backup: UserDataBackup) {
        if (backup.format != BACKUP_FORMAT) {
            throw IllegalArgumentException("只能导出受支持的备份格式")
        }
        if (backup.version != BACKUP_VERSION) {
            throw IllegalArgumentException("只能导出受支持的备份版本")
        }
        validateTimestamp(backup.exportedAtEpochMs, "导出时间")
        if (backup.preferences.size > UserDataLimits.MAX_PREFERENCES) {
            throw IllegalArgumentException("偏好设置记录过多")
        }
        val totalRecords = backup.favorites.size.toLong() +
            backup.notes.size +
            backup.preferences.size
        if (totalRecords > UserDataLimits.MAX_TOTAL_RECORDS) {
            throw IllegalArgumentException("备份记录总数过多")
        }

        val seenFavorites = mutableSetOf<Int>()
        backup.favorites.forEach { number ->
            if (number !in 1..118) throw IllegalArgumentException("收藏元素编号超出范围")
            if (!seenFavorites.add(number)) {
                throw IllegalArgumentException("收藏元素编号重复：$number")
            }
        }

        val seenNotes = mutableSetOf<Int>()
        backup.notes.forEach { note ->
            if (note.elementNumber !in 1..118) {
                throw IllegalArgumentException("笔记元素编号超出范围")
            }
            if (!seenNotes.add(note.elementNumber)) {
                throw IllegalArgumentException("笔记元素编号重复：${note.elementNumber}")
            }
            if (note.text.isBlank()) {
                throw IllegalArgumentException("元素 ${note.elementNumber} 的笔记内容不能为空")
            }
            UserDataText.requireWellFormedUtf16(
                note.text,
                "元素 ${note.elementNumber} 的笔记内容",
            )
            if (note.text.length > UserDataLimits.MAX_STORED_NOTE_LENGTH) {
                throw IllegalArgumentException("元素 ${note.elementNumber} 的笔记内容过长")
            }
            if (UserDataText.utf8ByteCount(
                    note.text,
                    "元素 ${note.elementNumber} 的笔记内容",
                ) > UserDataLimits.MAX_STORED_NOTE_BYTES
            ) {
                throw IllegalArgumentException("元素 ${note.elementNumber} 的笔记内容 UTF-8 字节数过大")
            }
            validateTimestamp(note.updatedAtEpochMs, "笔记更新时间")
        }

        backup.preferences.forEach { (key, value) ->
            if (key.isBlank()) throw IllegalArgumentException("偏好设置键不能为空")
            UserDataText.requireWellFormedUtf16(key, "偏好设置键")
            UserDataText.requireWellFormedUtf16(value, "偏好设置值")
            if (UserDataText.utf8ByteCount(key, "偏好设置键") >
                UserDataLimits.MAX_PREFERENCE_KEY_LENGTH
            ) {
                throw IllegalArgumentException("偏好设置键过长")
            }
            if (UserDataText.utf8ByteCount(value, "偏好设置值") >
                UserDataLimits.MAX_PREFERENCE_VALUE_LENGTH
            ) {
                throw IllegalArgumentException("偏好设置值过长")
            }
        }
    }

    private fun validateTimestamp(
        timestamp: Long,
        location: String,
    ) {
        if (timestamp !in MIN_REASONABLE_TIMESTAMP_MS..MAX_REASONABLE_TIMESTAMP_MS) {
            throw IllegalArgumentException("$location 超出合理时间范围")
        }
    }
}
