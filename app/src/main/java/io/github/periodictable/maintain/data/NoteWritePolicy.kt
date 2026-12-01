package io.github.periodictable.maintain.data

internal data class NoteWrite(
    val elementNumber: Int,
    val text: String,
    val updatedAt: Long,
)

internal object NoteWritePolicy {
    fun create(elementNumber: Int, text: String, updatedAt: Long): NoteWrite? {
        if (elementNumber !in 1..118 || text.isBlank()) return null
        if (text.length > UserDataLimits.MAX_NOTE_LENGTH) return null
        val utf8Bytes = runCatching {
            UserDataText.utf8ByteCount(text, "笔记内容")
        }.getOrNull() ?: return null
        if (utf8Bytes > UserDataLimits.MAX_NEW_EDIT_NOTE_TEXT_BYTES) return null
        return NoteWrite(
            elementNumber = elementNumber,
            text = text,
            updatedAt = updatedAt,
        )
    }

    fun createPersisted(elementNumber: Int, text: String, updatedAt: Long): NoteWrite? {
        if (elementNumber !in 1..118 ||
            text.isBlank() ||
            text.length > UserDataLimits.MAX_STORED_NOTE_LENGTH
        ) {
            return null
        }
        val utf8Bytes = runCatching {
            UserDataText.utf8ByteCount(text, "笔记内容")
        }.getOrNull() ?: return null
        if (utf8Bytes > UserDataLimits.MAX_STORED_NOTE_BYTES) return null
        return NoteWrite(
            elementNumber = elementNumber,
            text = text,
            updatedAt = updatedAt,
        )
    }

    fun limitForEditor(value: String): String {
        if (value.length <= UserDataLimits.MAX_NOTE_LENGTH) return value
        var end = UserDataLimits.MAX_NOTE_LENGTH
        if (end < value.length &&
            value[end - 1].isHighSurrogate() &&
            value[end].isLowSurrogate()
        ) {
            end--
        }
        return value.substring(0, end)
    }
}
