package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteWritePolicyTest {
    @Test
    fun blankNotesNeverProduceADatabaseWrite() {
        listOf("", " ", "\n\t", "  \r\n ").forEach { text ->
            assertNull(NoteWritePolicy.create(1, text, 123L))
        }
    }

    @Test
    fun nonBlankNotesPreserveOriginalContentAndTimestamp() {
        val write = NoteWritePolicy.create(26, "  实验现象：表面变蓝  ", 456L)

        assertEquals(26, write?.elementNumber)
        assertEquals("  实验现象：表面变蓝  ", write?.text)
        assertEquals(456L, write?.updatedAt)
    }

    @Test
    fun notesAtTheLimitAreAcceptedAndLongerNotesAreRejected() {
        val atLimit = "x".repeat(UserDataLimits.MAX_NOTE_LENGTH)
        assertEquals(atLimit, NoteWritePolicy.create(1, atLimit, 1L)?.text)
        assertNull(NoteWritePolicy.create(1, atLimit + "x", 1L))
    }

    @Test
    fun persistedLegacyNotesMayExceedTheEditorLimit() {
        val longNote = "x".repeat(UserDataLimits.MAX_NOTE_LENGTH + 1)

        assertNull(NoteWritePolicy.create(26, longNote, 1L))
        assertEquals(longNote, NoteWritePolicy.createPersisted(26, longNote, 1L)?.text)
    }

    @Test
    fun editorLimitDoesNotSplitASurrogatePair() {
        val prefix = "x".repeat(UserDataLimits.MAX_NOTE_LENGTH - 1)
        val text = prefix + "😀"

        val limited = NoteWritePolicy.limitForEditor(text)

        assertEquals(prefix, limited)
        assertEquals(false, limited.last().isHighSurrogate())
    }
}
