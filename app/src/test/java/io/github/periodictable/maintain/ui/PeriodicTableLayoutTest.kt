package io.github.periodictable.maintain.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodicTableLayoutTest {
    @Test
    fun shortFormUsesReadableCompactCells() {
        listOf(32.dp, 40.dp, 48.dp, 72.dp).forEach { width ->
            val height = compactTableRowHeight(width)
            assertTrue(height.value >= width.value * 0.7f)
            assertTrue(height.value <= width.value)
        }
        assertEquals(24.dp, compactTableRowHeight(18.dp))
        assertEquals(54.dp, compactTableRowHeight(80.dp))
    }

    @Test
    fun shortFormContainsEveryElementExactlyOnce() {
        val atomicNumbers = (shortsFormRows + shortFormSeriesRows)
            .flatMap { it.cells }
            .filterIsInstance<ShortFormCell.ElementCell>()
            .map { it.atomicNumber }

        assertEquals((1..118).toList(), atomicNumbers.sorted())
        assertEquals(118, atomicNumbers.distinct().size)
    }

    @Test
    fun shortFormGridHasUniqueInBoundsCoordinates() {
        val coordinates = mutableSetOf<Pair<Int, Int>>()
        (shortsFormRows + shortFormSeriesRows).forEachIndexed { row, entry ->
            assertEquals(10, entry.cells.size)
            entry.cells.forEachIndexed { column, cell ->
                if (cell !is ShortFormCell.Empty) {
                    assertTrue(
                        "row $row column $column is outside the grid",
                        column in 0 until SHORT_FORM_COLUMNS,
                    )
                    assertTrue(
                        "row $row column $column appears more than once",
                        coordinates.add(row to column),
                    )
                }
            }
        }
        assertTrue(coordinates.isNotEmpty())
    }

    @Test
    fun shortFormKeepsImportantLandmarksAndSeriesEntries() {
        assertEquals(1, shortAtomicNumber(1, 1))
        assertEquals(2, shortAtomicNumber(1, 10))
        assertEquals(3, shortAtomicNumber(2, 1))
        assertEquals(11, shortAtomicNumber(3, 1))
        assertEquals(19, shortAtomicNumber(4, 1))
        assertEquals(37, shortAtomicNumber(6, 1))
        assertEquals(55, shortAtomicNumber(8, 1))
        assertEquals(87, shortAtomicNumber(10, 1))
        assertEquals(72, shortAtomicNumber(8, 4))
        assertEquals(104, shortAtomicNumber(10, 4))
        assertEquals(118, shortAtomicNumber(11, 8))
        assertNull(shortAtomicNumber(1, 2))
        assertNull(shortAtomicNumber(1, 9))
        assertEquals(57, shortFormSeriesRows[0].cells[1].atomicNumber())
        assertEquals(64, shortFormSeriesRows[0].cells[8].atomicNumber())
        assertEquals(65, shortFormSeriesRows[1].cells[1].atomicNumber())
        assertEquals(71, shortFormSeriesRows[1].cells[7].atomicNumber())
        assertEquals(89, shortFormSeriesRows[2].cells[1].atomicNumber())
        assertEquals(96, shortFormSeriesRows[2].cells[8].atomicNumber())
        assertEquals(97, shortFormSeriesRows[3].cells[1].atomicNumber())
        assertEquals(103, shortFormSeriesRows[3].cells[7].atomicNumber())

        assertTrue(
            shortFormRow(8).cells[2] ==
                ShortFormCell.SeriesEntry("镧系", SHORT_FORM_LANTHANIDE_RANGE),
        )
        assertTrue(
            shortFormRow(10).cells[2] ==
                ShortFormCell.SeriesEntry("锕系", SHORT_FORM_ACTINIDE_RANGE),
        )
    }

    private fun ShortFormCell.atomicNumber(): Int? =
        (this as? ShortFormCell.ElementCell)?.atomicNumber
}
