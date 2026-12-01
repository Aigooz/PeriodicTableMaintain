package io.github.periodictable.maintain.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

class UserDataStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "maintain_user_data.db", null, DATABASE_VERSION) {
    private val context = context.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        createNotesTable(db)
        db.execSQL(
            """
            CREATE TABLE favorites (
                element_number INTEGER PRIMARY KEY,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        createPreferencesTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            migrateLegacySchema(db)
            createPreferencesTable(db)
        }
    }

    @Synchronized
    fun favoriteNumbers(): Set<Int> {
        val result = linkedSetOf<Int>()
        readableDatabase.query("favorites", arrayOf("element_number"), null, null, null, null, "element_number")
            .use { cursor ->
                while (cursor.moveToNext()) {
                    val number = cursor.getInt(0)
                    if (number in 1..118) result += number
                }
            }
        return result
    }

    @Synchronized
    fun setFavorite(elementNumber: Int, isFavorite: Boolean) {
        require(elementNumber in 1..118) { "收藏元素编号不合法" }
        if (isFavorite) {
            val rowId = writableDatabase.insertWithOnConflict(
                "favorites",
                null,
                ContentValues().apply {
                    put("element_number", elementNumber)
                    put("created_at", System.currentTimeMillis())
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            check(rowId != -1L) { "收藏元素 $elementNumber 未能写入本机数据库" }
        } else {
            writableDatabase.delete(
                "favorites",
                "element_number = ?",
                arrayOf(elementNumber.toString()),
            )
        }
    }

    @Synchronized
    fun note(elementNumber: Int): String {
        require(elementNumber in 1..118) { "笔记元素编号不合法" }
        val db = readableDatabase
        val noteId = db.rawQuery(
            "SELECT rowid FROM notes WHERE element_number = ?",
            arrayOf(elementNumber.toString()),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else null } ?: return ""
        val storedText = db.rawQuery(
            """
            SELECT length(CAST(text AS BLOB)),
                   CASE WHEN length(CAST(text AS BLOB)) <= $NOTE_TEXT_INLINE_BYTES THEN text ELSE NULL END
            FROM notes
            WHERE element_number = ?
            """.trimIndent(),
            arrayOf(elementNumber.toString()),
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                null
            } else {
                StoredNoteText(
                    byteLength = if (cursor.isNull(0)) 0L else cursor.getLong(0),
                    inline = if (cursor.isNull(1)) null else cursor.getString(1),
                )
            }
        } ?: return ""
        return materializeStoredText(db, noteId, storedText)
    }

    @Synchronized
    fun notes(): List<SavedNote> {
        val db = readableDatabase
        val rows = mutableListOf<StoredNoteRow>()
        db.rawQuery(
            """
            SELECT rowid,
                   element_number,
                   length(CAST(text AS BLOB)),
                   CASE WHEN length(CAST(text AS BLOB)) <= $NOTE_TEXT_INLINE_BYTES THEN text ELSE NULL END,
                   updated_at
            FROM notes
            ORDER BY updated_at DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val noteId = cursor.getLong(0)
                val elementNumber = cursor.getInt(1)
                if (elementNumber !in 1..118) continue
                rows += StoredNoteRow(
                    noteId = noteId,
                    elementNumber = elementNumber,
                    storedText = StoredNoteText(
                        byteLength = if (cursor.isNull(2)) 0L else cursor.getLong(2),
                        inline = if (cursor.isNull(3)) null else cursor.getString(3),
                    ),
                    updatedAt = cursor.getLong(4),
                )
            }
        }
        return rows.map { row ->
            SavedNote(
                elementNumber = row.elementNumber,
                text = materializeStoredText(db, row.noteId, row.storedText),
                updatedAt = row.updatedAt,
            )
        }
    }

    @Synchronized
    fun saveNote(elementNumber: Int, text: String) {
        val note = NoteWritePolicy.create(
            elementNumber = elementNumber,
            text = text,
            updatedAt = System.currentTimeMillis(),
        ) ?: throw IllegalArgumentException("笔记元素编号或内容不合法")
        val db = writableDatabase
        db.beginTransaction()
        try {
            val currentBytes = storedNoteBytes(db, excludedElementNumber = note.elementNumber)
            val replacementBytes = note.text.toByteArray(Charsets.UTF_8).size.toLong()
            require(currentBytes + replacementBytes <= UserDataLimits.MAX_NEW_EDIT_NOTE_TEXT_BYTES) {
                "笔记总容量已满，无法保存"
            }
            val rowId = db.insertWithOnConflict(
                "notes",
                null,
                ContentValues().apply {
                    put("element_number", note.elementNumber)
                    put("text", note.text)
                    put("updated_at", note.updatedAt)
                },
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            check(rowId != -1L) { "笔记未能写入本机数据库" }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun deleteNote(elementNumber: Int) {
        require(elementNumber in 1..118) { "笔记元素编号不合法" }
        writableDatabase.delete("notes", "element_number = ?", arrayOf(elementNumber.toString()))
    }

    @Synchronized
    fun getPreference(key: String): String? =
        readableDatabase.query(
            "preferences",
            arrayOf("value"),
            "key = ?",
            arrayOf(key),
            null,
            null,
            null,
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

    @Synchronized
    fun setPreference(key: String, value: String) {
        require(
            key.isNotBlank() &&
                key.length <= UserDataLimits.MAX_PREFERENCE_KEY_LENGTH
        ) { "偏好设置键不合法" }
        require(value.length <= UserDataLimits.MAX_PREFERENCE_VALUE_LENGTH) {
            "偏好设置值过长"
        }
        val rowId = writableDatabase.insertWithOnConflict(
            "preferences",
            null,
            ContentValues().apply {
                put("key", key)
                put("value", value)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        check(rowId != -1L) { "偏好设置未能写入本机数据库" }
    }

    @Synchronized
    fun allPreferences(): Map<String, String> {
        val result = linkedMapOf<String, String>()
        readableDatabase.query(
            "preferences",
            arrayOf("key", "value"),
            null,
            null,
            null,
            null,
            "key",
        ).use { cursor ->
            while (cursor.moveToNext()) result[cursor.getString(0)] = cursor.getString(1)
        }
        return result
    }

    @Synchronized
    fun recoverCorruptedDatabase() {
        close()
        check(context.deleteDatabase("maintain_user_data.db")) {
            "无法删除损坏的本地数据库"
        }
    }

    @Synchronized
    fun exportBackup(): UserDataBackup {
        ensureHealthyDatabase()
        return withTransaction(readOnly = true) { db ->
            UserDataBackup(
                favorites = queryFavorites(db),
                notes = queryNotes(db),
                preferences = queryPreferences(db),
            )
        }
    }

    @Synchronized
    fun replaceUserData(backup: UserDataBackup) {
        UserDataBackupCodec.validateForImport(backup)
        withTransaction(readOnly = false) { db ->
            db.delete("notes", null, null)
            db.delete("favorites", null, null)
            db.delete("preferences", null, null)

            backup.favorites.sorted().forEach { elementNumber ->
                insertFavoriteOrThrow(
                    db = db,
                    elementNumber = elementNumber,
                    createdAt = backup.exportedAtEpochMs,
                )
            }
            backup.notes.sortedBy { it.elementNumber }.forEach { note ->
                val rowId = db.insertOrThrow(
                    "notes",
                    null,
                    ContentValues().apply {
                        put("element_number", note.elementNumber)
                        put("text", note.text)
                        put("updated_at", note.updatedAtEpochMs)
                    },
                )
                check(rowId != -1L) { "导入笔记 ${note.elementNumber} 失败" }
            }
            backup.preferences.toSortedMap().forEach { (key, value) ->
                val rowId = db.insertOrThrow(
                    "preferences",
                    null,
                    ContentValues().apply {
                        put("key", key)
                        put("value", value)
                    },
                )
                check(rowId != -1L) { "导入偏好设置失败" }
            }
        }
    }

    private fun createPreferencesTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS preferences (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun ensureHealthyDatabase() {
        writableDatabase.rawQuery("PRAGMA quick_check", null).use { cursor ->
            check(cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)) {
                "本地数据库完整性检查失败"
            }
        }
    }

    private fun queryFavorites(db: SQLiteDatabase): Set<Int> {
        val result = linkedSetOf<Int>()
        db.query("favorites", arrayOf("element_number"), null, null, null, null, "element_number")
            .use { cursor ->
                while (cursor.moveToNext()) {
                    val number = cursor.getInt(0)
                    if (number in 1..118) result += number
                }
            }
        return result
    }

    private fun queryNotes(db: SQLiteDatabase): List<UserDataBackupNote> {
        val rows = mutableListOf<StoredNoteRow>()
        db.rawQuery(
            """
            SELECT rowid,
                   element_number,
                   length(CAST(text AS BLOB)),
                   CASE WHEN length(CAST(text AS BLOB)) <= $NOTE_TEXT_INLINE_BYTES THEN text ELSE NULL END,
                   updated_at
            FROM notes
            ORDER BY element_number
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val noteId = cursor.getLong(0)
                val number = cursor.getInt(1)
                if (number !in 1..118) continue
                rows += StoredNoteRow(
                    noteId = noteId,
                    elementNumber = number,
                    storedText = StoredNoteText(
                        byteLength = if (cursor.isNull(2)) 0L else cursor.getLong(2),
                        inline = if (cursor.isNull(3)) null else cursor.getString(3),
                    ),
                    updatedAt = cursor.getLong(4),
                )
            }
        }
        return rows.map { row ->
            UserDataBackupNote(
                elementNumber = row.elementNumber,
                text = materializeStoredText(db, row.noteId, row.storedText),
                updatedAtEpochMs = row.updatedAt,
            )
        }
    }

    private fun materializeStoredText(
        db: SQLiteDatabase,
        noteId: Long,
        storedText: StoredNoteText,
    ): String {
        if (storedText.byteLength <= 0) return storedText.inline.orEmpty()
        if (storedText.inline != null) return storedText.inline

        val result = ByteArrayOutputStream(
            minOf(storedText.byteLength / 2, 512L * 1024L).toInt(),
        )
        var offset = 0L
        while (offset < storedText.byteLength) {
            val remaining = storedText.byteLength - offset
            val chunkBytes = minOf(NOTE_TEXT_INLINE_BYTES.toLong(), remaining)
            val chunk = db.rawQuery(
                "SELECT substr(CAST(text AS BLOB), cast(? AS integer), cast(? AS integer)) " +
                    "FROM notes WHERE rowid = cast(? AS integer)",
                arrayOf(
                    (offset + 1).toString(),
                    chunkBytes.toString(),
                    noteId.toString(),
                ),
            ).use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getBlob(0) else null
            }
            if (chunk == null || chunk.isEmpty() || chunk.size.toLong() > remaining) {
                throw IllegalStateException("笔记分段读取失败")
            }
            result.write(chunk)
            offset += chunk.size
        }
        if (offset != storedText.byteLength) {
            throw IllegalStateException("笔记分段读取长度不一致")
        }
        return decodeUtf8(result.toByteArray())
    }

    private fun storedNoteBytes(
        db: SQLiteDatabase,
        excludedElementNumber: Int? = null,
    ): Long {
        val where = if (excludedElementNumber == null) "" else " WHERE element_number != ?"
        val args = excludedElementNumber?.let { arrayOf(it.toString()) } ?: emptyArray()
        return db.rawQuery(
            "SELECT COALESCE(SUM(length(CAST(text AS BLOB))), 0) FROM notes$where",
            args,
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }
    }

    private fun queryPreferences(db: SQLiteDatabase): Map<String, String> {
        val result = linkedMapOf<String, String>()
        db.query("preferences", arrayOf("key", "value"), null, null, null, null, "key")
            .use { cursor ->
                while (cursor.moveToNext()) result[cursor.getString(0)] = cursor.getString(1)
            }
        return result
    }

    private fun insertFavoriteOrThrow(
        db: SQLiteDatabase,
        elementNumber: Int,
        createdAt: Long,
    ) {
        val rowId = db.insertOrThrow(
            "favorites",
            null,
            ContentValues().apply {
                put("element_number", elementNumber)
                put("created_at", createdAt)
            },
        )
        check(rowId != -1L) { "收藏元素 $elementNumber 未能写入本机数据库" }
    }

    private fun <T> withTransaction(
        readOnly: Boolean,
        block: (SQLiteDatabase) -> T,
    ): T {
        val db = if (readOnly) readableDatabase else writableDatabase
        db.beginTransaction()
        return try {
            val result = block(db)
            db.setTransactionSuccessful()
            result
        } finally {
            db.endTransaction()
        }
    }

    private fun migrateLegacySchema(db: SQLiteDatabase) {
        ensureNotesSchema(db)
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS favorites (
                element_number INTEGER PRIMARY KEY,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun ensureNotesSchema(db: SQLiteDatabase) {
        val columns = notesTableInfo(db)
        if (columns.isEmpty()) {
            createNotesTable(db)
            return
        }
        if (isCurrentNotesSchema(columns) && notesSchemaIsConsistent(db)) return

        val legacyUpdatedColumn = when {
            "updated_at" in columns -> "updated_at"
            "timestamp" in columns -> "timestamp"
            else -> null
        }
        val legacyOrderColumn = if ("_id" in columns) "_id" else "rowid"
        val legacyElementColumn = when {
            "element_number" in columns -> "element_number"
            "element" in columns -> "element"
            else -> null
        }
        val legacyTextColumn = when {
            "text" in columns -> "text"
            else -> null
        }
        if (legacyElementColumn == null || legacyTextColumn == null) {
            throw IllegalStateException(
                "旧笔记表结构无法识别（缺少 element_number/element 或 text 列）；" +
                    "迁移已停止，原 notes 表保持不变。",
            )
        }
        if (tableExists(db, "notes_legacy")) {
            throw IllegalStateException(
                "检测到未完成的旧笔记迁移表 notes_legacy；已停止操作以保护原数据。",
            )
        }

        val sourceRowCount = countRows(db, "notes")
        db.execSQL("ALTER TABLE notes RENAME TO notes_legacy")
        createNotesTable(db)
        val timestamp = legacyUpdatedColumn ?: "0"
        val orderedRows = linkedMapOf<Long, LegacyNote>()
        db.rawQuery(
            """
            SELECT CAST($legacyElementColumn AS INTEGER) AS element_number,
                   length(CAST($legacyTextColumn AS BLOB)) AS text_bytes,
                   CAST($timestamp AS INTEGER) AS updated_at,
                   CAST($legacyOrderColumn AS INTEGER) AS legacy_order,
                   rowid AS legacy_rowid
            FROM notes_legacy
            WHERE CAST($legacyElementColumn AS INTEGER) BETWEEN 1 AND 118
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val elementNumber = cursor.getInt(0)
                val textBytes = if (cursor.isNull(1)) 0L else cursor.getLong(1)
                if (textBytes > 0) {
                    val candidate = LegacyNote(
                        elementNumber = elementNumber,
                        textBytes = textBytes,
                        updatedAt = cursor.getLong(2),
                        legacyOrder = cursor.getLong(3),
                        legacyRowId = cursor.getLong(4),
                    )
                    orderedRows[candidate.legacyRowId] = candidate
                }
            }
        }
        val newestByElement = orderedRows.values
            .groupBy { it.elementNumber }
            .mapValues { (_, candidates) ->
                candidates.maxWithOrNull(
                    compareBy<LegacyNote> { it.updatedAt }
                        .thenBy { it.legacyOrder }
                        .thenBy { it.legacyRowId },
                )!!
            }
        val migratedIds = newestByElement.values.map { it.legacyRowId }.sorted()
        migratedIds.forEach { legacyRowId ->
            db.execSQL(
                """
                INSERT INTO notes(element_number, text, updated_at)
                SELECT ?, $legacyTextColumn, CAST(COALESCE($timestamp, 0) AS INTEGER)
                FROM notes_legacy
                WHERE rowid = ?
                """.trimIndent(),
                arrayOf(orderedRows.getValue(legacyRowId).elementNumber, legacyRowId),
            )
        }
        val migratedRowCount = countRows(db, "notes")
        check(migratedRowCount == newestByElement.size.toLong()) {
            "旧笔记迁移数量校验失败；原 notes_legacy 表已保留"
        }

        val sourceHasOnlyLatestRows = sourceRowCount == newestByElement.size.toLong()
        if (sourceHasOnlyLatestRows) {
            db.execSQL("DROP TABLE notes_legacy")
        }
    }

    private fun isCurrentNotesSchema(columns: Map<String, TableColumn>): Boolean =
        columns["element_number"]?.matches(type = "INTEGER", primaryKey = 1) == true &&
            columns["text"]?.matches(type = "TEXT", notNull = true) == true &&
            columns["updated_at"]?.matches(type = "INTEGER", notNull = true) == true

    private fun notesSchemaIsConsistent(db: SQLiteDatabase): Boolean {
        val schema = db.query(
            "sqlite_master",
            arrayOf("sql"),
            "type = ? AND name = ?",
            arrayOf("table", "notes"),
            null,
            null,
            null,
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?: return false
        val normalized = schema
            .replace(Regex("""\s+"""), " ")
            .lowercase()
        return normalized.contains("element_number integer primary key") &&
            normalized.contains("text text not null") &&
            normalized.contains("updated_at integer not null")
    }

    private fun notesTableInfo(db: SQLiteDatabase): Map<String, TableColumn> {
        val columns = linkedMapOf<String, TableColumn>()
        db.rawQuery("PRAGMA table_info(notes)", null).use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)
                columns[name] = TableColumn(
                    type = cursor.getString(2).orEmpty(),
                    notNull = cursor.getInt(3) != 0,
                    primaryKey = cursor.getInt(5),
                )
            }
        }
        return columns
    }

    private fun tableExists(db: SQLiteDatabase, name: String): Boolean =
        db.query(
            "sqlite_master",
            arrayOf("name"),
            "type = ? AND name = ?",
            arrayOf("table", name),
            null,
            null,
            null,
        ).use { cursor -> cursor.moveToFirst() }

    private fun countRows(db: SQLiteDatabase, table: String): Long =
        db.rawQuery("SELECT COUNT(*) FROM $table", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }

    private fun createNotesTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS notes (
                element_number INTEGER PRIMARY KEY,
                text TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private fun Cursor.nullableString(index: Int): String =
        if (isNull(index)) "" else getString(index)

    private fun decodeUtf8(bytes: ByteArray): String {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (error: CharacterCodingException) {
            throw IllegalStateException("笔记不是有效的 UTF-8 文本", error)
        }
    }

    private companion object {
        const val DATABASE_VERSION = 2
    }
}

private data class LegacyNote(
    val elementNumber: Int,
    val textBytes: Long,
    val updatedAt: Long,
    val legacyOrder: Long,
    val legacyRowId: Long,
)

private data class StoredNoteText(
    val byteLength: Long,
    val inline: String?,
)

private data class StoredNoteRow(
    val noteId: Long,
    val elementNumber: Int,
    val storedText: StoredNoteText,
    val updatedAt: Long,
)

private data class TableColumn(
    val type: String,
    val notNull: Boolean,
    val primaryKey: Int,
) {
    fun matches(type: String, notNull: Boolean = false, primaryKey: Int = 0): Boolean =
        this.type.contains(type, ignoreCase = true) &&
            (!notNull || this.notNull) &&
            this.primaryKey == primaryKey
}

data class SavedNote(
    val elementNumber: Int,
    val text: String,
    val updatedAt: Long,
)

private const val NOTE_TEXT_INLINE_BYTES = 64 * 1024
