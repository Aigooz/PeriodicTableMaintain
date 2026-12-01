package io.github.periodictable.maintain.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

@RunWith(AndroidJUnit4::class)
class UserDataStoreInstrumentedTest {
    private lateinit var context: Context

    @Before
    fun clearDatabase() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(DATABASE_NAME)
    }

    @After
    fun releaseDatabase() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun noteUpsertKeepsOneCurrentRecordAndDeleteClearsIt() {
        UserDataStore(context).use { store ->
            store.saveNote(26, "第一版")
            store.saveNote(26, "第二版")

            assertEquals("第二版", store.note(26))
            assertEquals(1, store.notes().count { it.elementNumber == 26 })

            store.deleteNote(26)
            assertTrue(store.note(26).isEmpty())
            assertTrue(store.notes().none { it.elementNumber == 26 })
        }
    }

    @Test
    fun legacyMigrationWithoutTimestampKeepsHighestLegacyId() {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DATABASE_NAME), null).use { legacy ->
            legacy.execSQL(
                """
                CREATE TABLE notes (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    element_number TEXT,
                    text TEXT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "INSERT INTO notes(element_number, text) VALUES ('26', '旧笔记')",
            )
            legacy.execSQL(
                "INSERT INTO notes(element_number, text) VALUES ('26', '最新笔记')",
            )
            legacy.version = 1
        }

        UserDataStore(context).use { store ->
            assertEquals("最新笔记", store.note(26))
            assertEquals(1, store.notes().count { it.elementNumber == 26 })
        }
    }

    @Test
    fun legacyMigrationPreservesLongNotesAndSurrogatePairs() {
        val longNote = "a".repeat(10_000) + "😀"
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DATABASE_NAME), null).use { legacy ->
            legacy.execSQL(
                """
                CREATE TABLE notes (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    element_number TEXT,
                    text TEXT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "INSERT INTO notes(element_number, text) VALUES ('26', ?)",
                arrayOf(longNote),
            )
            legacy.version = 1
        }

        UserDataStore(context).use { store ->
            assertEquals(longNote, store.note(26))
            assertEquals(longNote.length, store.note(26).length)
            assertEquals("😀", store.note(26).takeLast(2))
        }
    }

    @Test(timeout = 30_000)
    fun legacyMigrationChunksTextLargerThanCursorWindow() {
        val longNote = "a".repeat(3 * 1024 * 1024)
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DATABASE_NAME), null).use { legacy ->
            legacy.execSQL(
                """
                CREATE TABLE notes (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    element_number TEXT,
                    text TEXT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "INSERT INTO notes(element_number, text) VALUES ('26', ?)",
                arrayOf(longNote),
            )
            legacy.version = 1
        }

        UserDataStore(context).use { store ->
            assertEquals(longNote, store.note(26))
            assertEquals(longNote, store.notes().single().text)
            assertEquals(longNote, store.exportBackup().notes.single().text)
        }
    }

    @Test(timeout = 60_000)
    fun legacyMigrationPreservesNotesBeyondNewEditCapacity() {
        val text = "a".repeat(900_000)
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DATABASE_NAME), null).use { legacy ->
            legacy.execSQL(
                """
                CREATE TABLE notes (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    element_number TEXT,
                    text TEXT
                )
                """.trimIndent(),
            )
            (1..5).forEach { elementNumber ->
                legacy.execSQL(
                    "INSERT INTO notes(element_number, text) VALUES (?, ?)",
                    arrayOf(elementNumber.toString(), text),
                )
            }
            legacy.version = 1
        }

        UserDataStore(context).use { store ->
            val notes = store.notes()

            assertEquals(5, notes.size)
            assertTrue(
                notes.sumOf { it.text.toByteArray(Charsets.UTF_8).size.toLong() } >
                    UserDataLimits.MAX_NEW_EDIT_NOTE_TEXT_BYTES,
            )
            assertEquals(5, store.exportBackup().notes.size)
        }
    }

    @Test
    fun unrecognizedLegacySchemaFailsClosedWithoutDestroyingNotes() {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DATABASE_NAME), null).use { legacy ->
            legacy.execSQL(
                """
                CREATE TABLE notes (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    atomic_number TEXT,
                    note TEXT
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "INSERT INTO notes(atomic_number, note) VALUES ('26', '受保护的旧笔记')",
            )
            legacy.version = 1
        }

        assertThrows(RuntimeException::class.java) {
            UserDataStore(context).use { store ->
                store.note(26)
            }
        }

        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DATABASE_NAME), null).use { db ->
            assertEquals("受保护的旧笔记", db.rawQuery(
                "SELECT note FROM notes WHERE atomic_number = '26'",
                null,
            ).use { cursor ->
                check(cursor.moveToFirst())
                cursor.getString(0)
            })
        }
    }

    @Test
    fun legacyMigrationUsesTimestampThenLegacyIdPerElement() {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DATABASE_NAME), null).use { legacy ->
            legacy.execSQL(
                """
                CREATE TABLE notes (
                    _id INTEGER PRIMARY KEY AUTOINCREMENT,
                    element_number TEXT,
                    text TEXT,
                    timestamp INTEGER
                )
                """.trimIndent(),
            )
            listOf(
                arrayOf("1", "H 较旧", "200"),
                arrayOf("1", "H 最新", "300"),
                arrayOf("2", "He 较旧", "200"),
                arrayOf("2", "He 较新", "300"),
                arrayOf("2", "He 同时间较早", "300"),
                arrayOf("2", "He 同时间较晚", "300"),
            ).forEach { row ->
                legacy.execSQL(
                    "INSERT INTO notes(element_number, text, timestamp) VALUES (?, ?, ?)",
                    row,
                )
            }
            val seeded = legacy.rawQuery(
                "SELECT element_number, text, timestamp FROM notes ORDER BY _id",
                null,
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add("${cursor.getString(0)}:${cursor.getString(1)}:${cursor.getLong(2)}")
                    }
                }
            }
            assertEquals(
                listOf(
                    "1:H 较旧:200",
                    "1:H 最新:300",
                    "2:He 较旧:200",
                    "2:He 较新:300",
                    "2:He 同时间较早:300",
                    "2:He 同时间较晚:300",
                ),
                seeded,
            )
            legacy.version = 1
        }

        UserDataStore(context).use { store ->
            assertEquals("H 最新", store.note(1))
            assertEquals("He 同时间较晚", store.note(2))
            assertEquals(2, store.notes().size)
        }
    }

    @Test
    fun legacyMigrationRebuildsTableWithMatchingColumnsButMissingConstraints() {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(DATABASE_NAME), null).use { legacy ->
            legacy.execSQL(
                """
                CREATE TABLE notes (
                    element_number INTEGER,
                    text TEXT,
                    updated_at INTEGER
                )
                """.trimIndent(),
            )
            legacy.execSQL(
                "INSERT INTO notes(element_number, text, updated_at) VALUES (26, '铁笔记', 100)",
            )
            legacy.version = 1
        }

        UserDataStore(context).use { store ->
            assertEquals("铁笔记", store.note(26))
            store.saveNote(26, "更新后的铁笔记")
            assertEquals("更新后的铁笔记", store.note(26))
            assertEquals(1, store.notes().count { it.elementNumber == 26 })
        }
    }

    @Test
    fun recoveryDeletesFavoritesAndNotesForFreshDatabase() {
        UserDataStore(context).use { store ->
            store.setFavorite(26, true)
            store.saveNote(26, "待恢复删除")
            store.setPreference("theme_mode", "dark")
            assertTrue(26 in store.favoriteNumbers())
            assertEquals("待恢复删除", store.note(26))
            assertEquals("dark", store.getPreference("theme_mode"))
        }

        UserDataStore(context).recoverCorruptedDatabase()

        UserDataStore(context).use { freshStore ->
            assertTrue(freshStore.favoriteNumbers().isEmpty())
            assertTrue(freshStore.notes().isEmpty())
            assertTrue(freshStore.allPreferences().isEmpty())
        }
    }

    @Test
    fun exportAndReplaceRoundTripRestoresFavoritesNotesAndPreferences() {
        UserDataStore(context).use { store ->
            store.setFavorite(1, true)
            store.setFavorite(79, true)
            store.saveNote(26, "铁的笔记")
            store.setPreference("theme_mode", "dark")
            store.setPreference("prefer_grid", "false")

            val backup = store.exportBackup()
            store.replaceUserData(UserDataBackup())
            assertTrue(store.favoriteNumbers().isEmpty())
            assertTrue(store.notes().isEmpty())
            assertTrue(store.allPreferences().isEmpty())

            store.replaceUserData(backup)

            assertEquals(setOf(1, 79), store.favoriteNumbers())
            assertEquals("铁的笔记", store.note(26))
            assertEquals("dark", store.getPreference("theme_mode"))
            assertEquals("false", store.getPreference("prefer_grid"))
        }
    }

    @Test
    fun largeImportedNoteCanBeReadThroughNoteListAndExport() {
        val text = "a".repeat(3 * 1024 * 1024)
        val backup = UserDataBackup(
            notes = listOf(UserDataBackupNote(1, text)),
        )

        UserDataStore(context).use { store ->
            store.replaceUserData(backup)

            assertEquals(text, store.note(1))
            assertEquals(text, store.notes().single().text)
            assertEquals(text, store.exportBackup().notes.single().text)
        }
    }

    @Test
    fun embeddedNulAndVeryLargeTextRoundTripWithoutSqliteTruncation() {
        val text = "\u0000前缀" + "a".repeat(2 * 1024 * 1024) + "\u0000后缀"
        val backup = UserDataBackup(
            notes = listOf(UserDataBackupNote(1, text)),
        )

        UserDataStore(context).use { store ->
            store.replaceUserData(backup)

            assertEquals(text, store.note(1))
            assertEquals(text, store.notes().single().text)
            assertEquals(text, store.exportBackup().notes.single().text)
        }
    }

    @Test
    fun multibyteTextSplitAcrossChunkBoundaryRoundTripsWithoutReplacementCharacters() {
        val text = "a".repeat(64 * 1024 - 1) + "中" + "😀" + "b".repeat(64 * 1024)
        val backup = UserDataBackup(
            notes = listOf(UserDataBackupNote(1, text)),
        )

        UserDataStore(context).use { store ->
            store.replaceUserData(backup)

            assertEquals(text, store.note(1))
            assertTrue(store.note(1).none { it == '\uFFFD' })
            assertEquals(text, store.notes().single().text)
            assertEquals(text, store.exportBackup().notes.single().text)
        }
    }

    @Test
    fun processWriteQueueSerializesMutationsAndWaitsForCommit() {
        UserDataStore(context).use { store ->
            UserDataWriteQueue(store).use { queue ->
                queue.setFavorite(26, true)
                queue.setPreference("theme_mode", "dark")
                queue.saveNote(26, "队列中的铁笔记")

                runBlocking { queue.awaitIdle() }

                assertEquals(setOf(26), store.favoriteNumbers())
                assertEquals("dark", store.getPreference("theme_mode"))
                assertEquals("队列中的铁笔记", store.note(26))
            }
        }
    }

    @Test(timeout = 15_000)
    fun closingWriteQueueDrainsAcceptedRequestsAndCompletesTheirDeferreds() {
        UserDataStore(context).use { store ->
            val queue = UserDataWriteQueue(store)
            val favoriteWrite = queue.setFavorite(26, true)
            val preferenceWrite = queue.setPreference("theme_mode", "dark")
            val noteWrite = queue.saveNote(26, "关闭队列前接受的笔记")

            queue.close()
            runBlocking {
                withTimeout(10_000) {
                    assertTrue(favoriteWrite.await().isSuccess)
                    assertTrue(preferenceWrite.await().isSuccess)
                    assertTrue(noteWrite.await().isSuccess)
                }
            }

            assertEquals(setOf(26), store.favoriteNumbers())
            assertEquals("dark", store.getPreference("theme_mode"))
            assertEquals("关闭队列前接受的笔记", store.note(26))
        }
    }

    @Test
    fun invalidReplacementLeavesExistingUserDataUntouched() {
        UserDataStore(context).use { store ->
            store.setFavorite(26, true)
            store.saveNote(26, "保留的笔记")
            store.setPreference("theme_mode", "light")

            val invalid = UserDataBackup(
                notes = listOf(
                    UserDataBackupNote(
                        elementNumber = 119,
                        text = "非法元素",
                    ),
                ),
                preferences = mapOf("theme_mode" to "dark"),
            )

            assertThrows(IllegalArgumentException::class.java) {
                store.replaceUserData(invalid)
            }

            assertEquals(setOf(26), store.favoriteNumbers())
            assertEquals("保留的笔记", store.note(26))
            assertEquals("light", store.getPreference("theme_mode"))
        }
    }

    private companion object {
        const val DATABASE_NAME = "maintain_user_data.db"
    }
}
