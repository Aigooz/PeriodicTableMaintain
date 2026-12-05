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
}
