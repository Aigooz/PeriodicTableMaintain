package io.github.periodictable.maintain.data

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteDraftPersistenceTest {
    @Test
    fun debouncedWritesKeepOnlyTheLatestText() = runTest {
        val operations = mutableListOf<String>()
        val coordinator = coordinator(operations)

        coordinator.scheduleLatest(26, "一", delayMillis = 600)
        advanceTimeBy(300)
        coordinator.scheduleLatest(26, "二", delayMillis = 600)
        advanceTimeBy(599)
        runCurrent()
        assertTrue(operations.isEmpty())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("write:26:二"), operations)
    }

    @Test
    fun deleteCancelsPendingWriteAndCannotBeUndoneByIt() = runTest {
        val operations = mutableListOf<String>()
        val coordinator = coordinator(operations)

        coordinator.scheduleLatest(26, "待放弃", delayMillis = 600)
        advanceTimeBy(200)
        coordinator.deleteNow()
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(listOf("delete"), operations)
    }

    @Test
    fun aStartedOlderWriteIsSerializedBeforeTheLatestWrite() = runTest {
        val operations = mutableListOf<String>()
        val coordinator = coordinator(operations)

        coordinator.scheduleLatest(26, "旧", delayMillis = 0)
        runCurrent()
        coordinator.scheduleLatest(26, "新", delayMillis = 0)
        runCurrent()

        assertEquals(listOf("write:26:旧", "write:26:新"), operations)
    }

    @Test
    fun failureIsReportedOnlyForTheLatestRequest() = runTest {
        val results = mutableListOf<Result<Unit>>()
        val coordinator = NoteDraftPersistence(
            scope = this,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            writeDraft = { _, _ -> error("磁盘不可写") },
            deleteDrafts = {},
        )

        coordinator.scheduleLatest(26, "草稿", delayMillis = 0) { results += it }
        runCurrent()

        assertEquals(1, results.size)
        assertEquals("磁盘不可写", results.single().exceptionOrNull()?.message)
    }

    private fun TestScope.coordinator(
        operations: MutableList<String>,
    ): NoteDraftPersistence = NoteDraftPersistence(
        scope = this,
        ioDispatcher = StandardTestDispatcher(testScheduler),
        writeDraft = { number, text -> operations += "write:$number:$text" },
        deleteDrafts = { operations += "delete" },
    )
}
