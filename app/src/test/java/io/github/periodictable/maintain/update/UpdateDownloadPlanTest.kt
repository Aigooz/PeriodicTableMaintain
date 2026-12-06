package io.github.periodictable.maintain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateDownloadPlanTest {
    @Test
    fun rangesCoverEveryByteExactlyOnce() {
        val ranges = downloadByteRanges(10_000_003L, 4)

        assertEquals(4, ranges.size)
        assertEquals(0L, ranges.first().first)
        assertEquals(10_000_002L, ranges.last().last)
        assertEquals(10_000_003L, ranges.sumOf { it.last - it.first + 1L })
        ranges.zipWithNext().forEach { (left, right) ->
            assertEquals(left.last + 1L, right.first)
        }
        assertTrue(ranges.all { it.first <= it.last })
    }

    @Test
    fun tinyAndEmptyDownloadsProduceSafePlans() {
        assertEquals(emptyList<LongRange>(), downloadByteRanges(0L, 4))
        assertEquals(listOf(0L..0L), downloadByteRanges(1L, 4))
        assertEquals(listOf(0L..1L, 2L..2L), downloadByteRanges(3L, 2))
    }

    @Test
    fun parallelRangesRequireEnoughBytesAndServerSupport() {
        assertTrue(shouldUseParallelRanges(8L * 1024L * 1024L, serverSupportsRanges = true))
        assertEquals(false, shouldUseParallelRanges(8L * 1024L * 1024L, serverSupportsRanges = false))
        assertEquals(false, shouldUseParallelRanges(1024L, serverSupportsRanges = true))
    }

    @Test
    fun transientHttpStatusesAreRetriedButPermanentStatusesAreNot() {
        assertTrue(isTransientHttpStatus(408))
        assertTrue(isTransientHttpStatus(425))
        assertTrue(isTransientHttpStatus(429))
        assertTrue(isTransientHttpStatus(500))
        assertTrue(isTransientHttpStatus(502))
        assertTrue(isTransientHttpStatus(503))
        assertTrue(isTransientHttpStatus(504))

        assertEquals(false, isTransientHttpStatus(200))
        assertEquals(false, isTransientHttpStatus(301))
        assertEquals(false, isTransientHttpStatus(404))
        assertEquals(false, isTransientHttpStatus(501))
    }

    @Test
    fun retryDelayUsesBoundedExponentialBackoffAndServerHint() {
        assertEquals(1_000L, retryDelayMillis(1))
        assertEquals(2_000L, retryDelayMillis(2))
        assertEquals(8_000L, retryDelayMillis(4))
        assertEquals(30_000L, retryDelayMillis(20))
        assertEquals(12_000L, retryDelayMillis(1, retryAfterSeconds = 12L))
    }
}
