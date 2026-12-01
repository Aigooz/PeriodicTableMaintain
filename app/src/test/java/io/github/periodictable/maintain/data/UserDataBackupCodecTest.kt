package io.github.periodictable.maintain.data

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDataBackupCodecTest {
    @Test
    fun constructorDefaultsAllowMetadataToBeGenerated() {
        val before = System.currentTimeMillis()
        val note = UserDataBackupNote(elementNumber = 26, text = "铁")
        val backup = UserDataBackup(
            favorites = setOf(26),
            notes = listOf(note),
            preferences = mapOf("theme" to "dark"),
        )
        val after = System.currentTimeMillis()

        assertEquals("periodic-table-maintain-backup", backup.format)
        assertEquals(1, backup.version)
        assertTrue(backup.exportedAtEpochMs in before..after)
        assertTrue(note.updatedAtEpochMs in before..after)
    }

    @Test
    fun roundTripPreservesDataAndEncodingIsDeterministic() {
        val original = UserDataBackup(
            format = "periodic-table-maintain-backup",
            version = 1,
            exportedAtEpochMs = FIXED_TIME,
            favorites = linkedSetOf(79, 1, 26),
            notes = listOf(
                UserDataBackupNote(79, "金笔记", FIXED_TIME - 2_000),
                UserDataBackupNote(1, "氢笔记", FIXED_TIME - 1_000),
            ),
            preferences = linkedMapOf("zeta" to "last", "alpha" to "first"),
        )

        val first = UserDataBackupCodec.encode(original)
        val second = UserDataBackupCodec.encode(original)
        val decoded = UserDataBackupCodec.decode(first)

        assertEquals(first, second)
        assertEquals(
            original.copy(notes = original.notes.sortedBy { it.elementNumber }),
            decoded,
        )
        assertTrue(first.indexOf("\"favorites\":[1,26,79]") >= 0)
        assertTrue(first.indexOf("\"notes\":[{\"elementNumber\":1") <
            first.indexOf("{\"elementNumber\":79"))
        assertTrue(first.indexOf("\"alpha\"") < first.indexOf("\"zeta\""))
    }

    @Test
    fun legacyLongNoteAndSurrogatePairsRoundTripWithoutTruncation() {
        val longText = "a".repeat(10_000) + "😀"
        val original = UserDataBackup(
            exportedAtEpochMs = FIXED_TIME,
            notes = listOf(UserDataBackupNote(26, longText, FIXED_TIME - 1_000)),
        )

        val decoded = UserDataBackupCodec.decode(UserDataBackupCodec.encode(original))

        assertEquals(longText, decoded.notes.single().text)
        assertTrue(longText.length > UserDataLimits.MAX_NOTE_LENGTH)
    }

    @Test
    fun decodeAcceptsValidEmptyBackup() {
        val decoded = UserDataBackupCodec.decode(
            validJson(favorites = "[]", notes = "[]", preferences = "{}"),
        )

        assertEquals("periodic-table-maintain-backup", decoded.format)
        assertEquals(1, decoded.version)
        assertEquals(emptySet<Int>(), decoded.favorites)
        assertEquals(emptyList<UserDataBackupNote>(), decoded.notes)
        assertEquals(emptyMap<String, String>(), decoded.preferences)
    }

    @Test
    fun decodeRejectsInvalidVersion() {
        assertRejected(validJson(version = "2"), "版本")
        assertRejected(validJson(version = "\"1\""), "整数")
        assertRejected(validJson(version = "1.5"), "整数")
    }

    @Test
    fun decodeRejectsForgedTypes() {
        listOf(
            validJson(exportedAt = "null"),
            validJson(favorites = """{"1":true}"""),
            validJson(favorites = "[1.5]"),
            validJson(notes = """{"elementNumber":1}"""),
            validJson(notes = noteJson(text = "123")),
            validJson(notes = noteJson(updatedAt = "\"1\"")),
            validJson(preferences = "[]"),
            validJson(preferences = """{"theme":1}"""),
        ).forEach(::assertRejected)
    }

    @Test
    fun decodeRejectsDuplicateFavoritesAndNotes() {
        assertRejected(validJson(favorites = "[1,1]"), "重复")
        assertRejected(
            validJson(
                notes = "[${noteJson()},${noteJson(text = "另一条")}]",
            ),
            "重复",
        )
    }

    @Test
    fun decodeRejectsOutOfRangeValuesAndBlankNotes() {
        assertRejected(validJson(favorites = "[0]"), "范围")
        assertRejected(validJson(favorites = "[119]"), "范围")
        assertRejected(
            validJson(notes = "[${noteJson(elementNumber = "119")}]"),
            "范围",
        )
        assertRejected(
            validJson(notes = "[${noteJson(text = "   ")}]"),
            "不能为空",
        )
        assertRejected(
            validJson(notes = "[${noteJson(updatedAt = "-1")}]"),
            "合理时间范围",
        )
    }

    @Test
    fun decodeRejectsUnknownFieldsAtEveryStructuredLevel() {
        assertRejected(
            validJson(extraRootFields = ",\"unexpected\":true"),
            "未知字段",
        )
        assertRejected(
            validJson(
                notes = "[${noteJson(extraFields = ",\"unexpected\":true")}]",
            ),
            "未知字段",
        )
        assertRejected(
            validJson().replaceFirst("\"version\":1,", ""),
            "缺少字段",
        )
    }

    @Test
    fun decodeRejectsDuplicateJsonKeysInsteadOfUsingTheLastValue() {
        assertRejected(
            validJson(extraRootFields = ",\"favorites\":[]"),
            "重复键",
        )
        assertRejected(
            validJson(
                notes = """[{"elementNumber":1,"text":"a","text":"b","updatedAtEpochMs":1}]""",
            ),
            "重复键",
        )
        assertRejected(
            validJson(preferences = """{"theme":"dark","theme":"light"}"""),
            "重复键",
        )
    }

    @Test
    fun decodeRejectsMalformedJsonAndNonObjectRoot() {
        assertRejected("""{"format":""")
        assertRejected("[]")
        assertRejected("""${validJson()} trailing""")
        assertRejected("""{"format":"periodic-table-maintain-backup",}""")
    }

    @Test
    fun decodeRejectsOversizedPreferenceFields() {
        val oversizedKey = "k".repeat(129)
        assertRejected(
            validJson(preferences = """{"$oversizedKey":"value"}"""),
            "过长",
        )

        val oversizedValue = "v".repeat(4_097)
        assertRejected(
            validJson(preferences = """{"key":"$oversizedValue"}"""),
            "过长",
        )
    }

    @Test
    fun decodeRejectsTooManyPreferences() {
        val tooManyPreferences = (0 until 129)
            .joinToString(",") { index -> "\"key$index\":\"value$index\"" }
        assertRejected(
            validJson(preferences = "{$tooManyPreferences}"),
            "偏好设置记录过多",
        )
    }

    @Test
    fun decodeAcceptsBackupFromADeviceWhoseClockWasAhead() {
        val future = System.currentTimeMillis() + 24 * 60 * 60 * 1_000L

        val decoded = UserDataBackupCodec.decode(
            validJson(
                exportedAt = future.toString(),
                notes = "[${noteJson(updatedAt = future.toString())}]",
            ),
        )

        assertEquals(future, decoded.exportedAtEpochMs)
        assertEquals(future, decoded.notes.single().updatedAtEpochMs)
    }

    @Test
    fun decodeRejectsTimestampsOutsideReasonableCalendarRange() {
        assertRejected(validJson(exportedAt = "-1"), "合理时间范围")
        assertRejected(
            validJson(exportedAt = "253402300800000"),
            "合理时间范围",
        )
        assertRejected(
            validJson(exportedAt = Long.MAX_VALUE.toString()),
            "合理时间范围",
        )
    }

    @Test
    fun decodeRejectsUnpairedUtf16SurrogatesInMetadataAndNotes() {
        assertRejected(
            validJson().replace("\"theme\"", "\"\\uD800\""),
            "未配对",
        )
        assertRejected(
            validJson(notes = "[${noteJson(text = "\\uD800")}]"),
            "未配对",
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun encodeRejectsUnpairedUtf16Surrogates() {
        UserDataBackupCodec.encode(
            UserDataBackup(
                notes = listOf(UserDataBackupNote(1, "\uDC00")),
            ),
        )
    }

    @Test(timeout = 1_000)
    fun decodeRejectsUnboundedScientificNotationWithoutExpandingIt() {
        assertRejected(
            validJson(exportedAt = "1e1000000000"),
            "整数",
        )
        assertRejected(
            validJson(version = "9".repeat(10_000)),
        )
    }

    @Test(timeout = 2_000)
    fun decodeRejectsOversizedArraysBeforeBuildingAJsonTree() {
        assertRejected(
            validJson(
                favorites = (1..119).joinToString(prefix = "[", postfix = "]"),
            ),
            "数组",
        )
    }

    @Test(timeout = 2_000)
    fun decodeRejectsOversizedObjectsBeforeBuildingAJsonTree() {
        val preferences = (1..257).joinToString(
            prefix = "{",
            postfix = "}",
        ) { index -> "\"key$index\":\"value\"" }

        assertRejected(
            validJson(preferences = preferences),
            "偏好设置记录过多",
        )
    }

    @Test(timeout = 10_000)
    fun largeNoteRoundTripsWithoutHittingTheJsonSizeLimit() {
        val text = "a".repeat(3 * 1024 * 1024)
        val original = UserDataBackup(
            exportedAtEpochMs = FIXED_TIME,
            notes = listOf(UserDataBackupNote(26, text, FIXED_TIME - 1_000)),
        )

        val decoded = UserDataBackupCodec.decode(UserDataBackupCodec.encode(original))

        assertEquals(text, decoded.notes.single().text)
    }

    @Test(timeout = 10_000)
    fun decodeAcceptsLegacyTotalsBeyondTheNewEditCapacity() {
        val notes = (1..5).joinToString(",") { number ->
            noteJson(
                elementNumber = number.toString(),
                text = "a".repeat(900_000),
            )
        }

        val decoded = UserDataBackupCodec.decode(validJson(notes = "[$notes]"))

        assertEquals(5, decoded.notes.size)
        assertTrue(
            decoded.notes.sumOf { it.text.toByteArray(Charsets.UTF_8).size.toLong() } >
                UserDataLimits.MAX_NEW_EDIT_NOTE_TEXT_BYTES,
        )
    }

    @Test(timeout = 10_000)
    fun encodeAllowsRestorableLegacyTotalsBeyondTheNewEditCapacity() {
        val backup = UserDataBackup(
            exportedAtEpochMs = FIXED_TIME,
            notes = (1..5).map { number ->
                UserDataBackupNote(
                    elementNumber = number,
                    text = "a".repeat(900_000),
                    updatedAtEpochMs = FIXED_TIME - 1_000,
                )
            },
        )

        val encoded = UserDataBackupCodec.encode(backup)

        assertTrue(encoded.length > UserDataLimits.MAX_NEW_EDIT_NOTE_TEXT_BYTES)
        assertEquals(5, UserDataBackupCodec.decode(encoded).notes.size)
    }

    @Test
    fun encodeRejectsInvalidBackupData() {
        assertEncodeRejected(
            UserDataBackup(
                format = "wrong",
                version = 1,
                exportedAtEpochMs = FIXED_TIME,
            ),
        )
        assertEncodeRejected(
            UserDataBackup(
                format = "periodic-table-maintain-backup",
                version = 2,
                exportedAtEpochMs = FIXED_TIME,
            ),
        )
        assertEncodeRejected(
            UserDataBackup(
                format = "periodic-table-maintain-backup",
                version = 1,
                exportedAtEpochMs = FIXED_TIME,
                notes = listOf(
                    UserDataBackupNote(1, "a", FIXED_TIME),
                    UserDataBackupNote(1, "b", FIXED_TIME),
                ),
            ),
        )
    }

    private fun validJson(
        version: String = "1",
        exportedAt: String = FIXED_TIME.toString(),
        favorites: String = "[3,1]",
        notes: String = "[${noteJson()}]",
        preferences: String = """{"theme":"dark","density":"compact"}""",
        extraRootFields: String = "",
    ): String = """
        {
          "format":"periodic-table-maintain-backup",
          "version":$version,
          "exportedAtEpochMs":$exportedAt,
          "favorites":$favorites,
          "notes":$notes,
          "preferences":$preferences$extraRootFields
        }
    """.trimIndent()

    private fun noteJson(
        elementNumber: String = "1",
        text: String = "氢笔记",
        updatedAt: String = (FIXED_TIME - 1_000).toString(),
        extraFields: String = "",
    ): String = """
        {
          "elementNumber":$elementNumber,
          "text":"$text",
          "updatedAtEpochMs":$updatedAt$extraFields
        }
    """.trimIndent()

    private fun assertRejected(json: String, messagePart: String? = null) {
        val error = assertThrows(IllegalArgumentException::class.java) {
            UserDataBackupCodec.decode(json)
        }
        val message = error.message.orEmpty()
        assertTrue("错误信息应为中文：$message", message.any { it in '\u4e00'..'\u9fff' })
        if (messagePart != null) {
            assertTrue("错误信息缺少“$messagePart”：$message", message.contains(messagePart))
        }
    }

    private fun assertEncodeRejected(backup: UserDataBackup) {
        val error = assertThrows(IllegalArgumentException::class.java) {
            UserDataBackupCodec.encode(backup)
        }
        assertTrue(error.message.orEmpty().any { it in '\u4e00'..'\u9fff' })
    }

    private companion object {
        const val FIXED_TIME = 1_700_000_000_000L
    }
}
