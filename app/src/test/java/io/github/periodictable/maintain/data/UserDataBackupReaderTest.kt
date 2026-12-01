package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

class UserDataBackupReaderTest {
    @Test
    fun readsUtf8AndRemovesByteOrderMark() {
        val text = "{\"note\":\"中文 😀\"}"
        val bytes = byteArrayOf(
            0xEF.toByte(),
            0xBB.toByte(),
            0xBF.toByte(),
        ) + text.toByteArray(StandardCharsets.UTF_8)

        assertEquals(
            text,
            UserDataBackupReader.readUtf8(ByteArrayInputStream(bytes), bytes.size),
        )
    }

    @Test
    fun acceptsInputExactlyAtTheByteLimit() {
        val bytes = "12345678".toByteArray()

        assertEquals("12345678", UserDataBackupReader.readUtf8(ByteArrayInputStream(bytes), 8))
    }

    @Test
    fun rejectsInputOneByteOverTheLimit() {
        val error = assertThrows(IOException::class.java) {
            UserDataBackupReader.readUtf8(ByteArrayInputStream("123456789".toByteArray()), 8)
        }

        assertTrue(error.message.orEmpty().contains("超过"))
    }

    @Test
    fun rejectsMalformedUtf8InsteadOfReplacingIt() {
        val error = assertThrows(IOException::class.java) {
            UserDataBackupReader.readUtf8(
                ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28)),
                maxBytes = 2,
            )
        }

        assertTrue(error.message.orEmpty().contains("UTF-8"))
    }

    @Test
    fun enforcesTheByteLimitForMultibyteText() {
        val text = "中".repeat(4)
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        assertTrue(bytes.size > 8)

        val error = assertThrows(IOException::class.java) {
            UserDataBackupReader.readUtf8(ByteArrayInputStream(bytes), maxBytes = 8)
        }

        assertTrue(error.message.orEmpty().contains("超过"))
    }

    @Test
    fun rejectsUtf8EncodedUnpairedSurrogate() {
        val decoder = StandardCharsets.UTF_8.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
        assertThrows(java.nio.charset.CharacterCodingException::class.java) {
            decoder.encode(java.nio.CharBuffer.wrap("\uD800"))
        }
    }
}
