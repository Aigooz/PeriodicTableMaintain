package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UserDataTextTest {
    @Test
    fun countsUtf8BytesForAsciiBmpAndSurrogatePairs() {
        assertEquals(1L, UserDataText.utf8ByteCount("a", "test"))
        assertEquals(3L, UserDataText.utf8ByteCount("中", "test"))
        assertEquals(4L, UserDataText.utf8ByteCount("😀", "test"))
        assertEquals(8L, UserDataText.utf8ByteCount("a中😀", "test"))
    }

    @Test
    fun rejectsEitherKindOfUnpairedSurrogate() {
        assertThrows(IllegalArgumentException::class.java) {
            UserDataText.utf8ByteCount("\uD800", "test")
        }
        assertThrows(IllegalArgumentException::class.java) {
            UserDataText.utf8ByteCount("\uDC00", "test")
        }
        assertThrows(IllegalArgumentException::class.java) {
            UserDataText.utf8ByteCount("\uD800a", "test")
        }
    }
}
