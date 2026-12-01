package io.github.periodictable.maintain.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class NoteDraftStoreInstrumentedTest {
    private lateinit var context: Context
    private lateinit var store: NoteDraftStore

    @Before
    fun createStore() {
        context = ApplicationProvider.getApplicationContext()
        store = NoteDraftStore(context)
        store.delete()
    }

    @After
    fun clearDrafts() {
        store.delete()
    }

    @Test
    fun draftRoundTripsOnlyForItsElementAndNormalisesLineEndings() {
        store.write(26, "第一行\r\n第二行\r第三行")

        assertEquals(
            RestoredNoteDraft(26, "第一行\n第二行\n第三行"),
            store.read(26),
        )
        assertNull(store.read(27))
    }

    @Test
    fun writingANewDraftReplacesThePreviousElementDraft() {
        store.write(26, "旧草稿")
        store.write(1, "新草稿")

        assertNull(store.read(26))
        assertEquals("新草稿", store.read(1)?.text)
    }

    @Test
    fun corruptedChecksumIsRejectedAndRemoved() {
        store.write(26, "需要校验")
        val directory = File(context.filesDir, "drafts")
        val draft = directory.listFiles().orEmpty().single()
        val bytes = draft.readBytes()
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x01).toByte()
        Files.write(draft.toPath(), bytes)

        assertNull(store.read(26))
        assertNull(store.read(26))
    }

    @Test
    fun deleteRemovesEveryPrivateDraftArtifact() {
        store.write(26, "待删除")
        store.delete()

        assertNull(store.read(26))
        val directory = File(context.filesDir, "drafts")
        assertEquals(0, directory.listFiles().orEmpty().size)
    }
}
