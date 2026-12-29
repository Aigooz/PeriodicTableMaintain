package io.github.periodictable.maintain.ui

import androidx.compose.ui.unit.dp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementSortField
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

    @Test
    fun scientificSortUsesRankedOrderWithoutChangingSelectedForm() {
        val elements = listOf(
            element(3, "6.941", "0.98"),
            element(1, "1.008", "2.20"),
            element(2, "", ""),
        )

        PeriodicTableForm.entries.forEach { form ->
            val state = periodicTableRenderState(
                elements = elements,
                form = form,
                sortField = ElementSortField.ATOMIC_MASS,
                sortAscending = true,
                properties = emptyMap(),
                extendedProperties = emptyMap(),
            )

            assertEquals(form, state.form)
            assertEquals(PeriodicTableContentMode.RANKED_ORDER, state.contentMode)
            assertEquals(listOf(1, 3, 2), state.elements.map { it.atomicNumber })
        }
    }

    @Test
    fun unsortedGridUsesAtomicNumberCoordinates() {
        val state = periodicTableRenderState(
            elements = listOf(
                element(3, "6.941", "0.98"),
                element(1, "1.008", "2.20"),
                element(2, "4.0026", ""),
            ),
            form = PeriodicTableForm.IUPAC,
            sortField = null,
            sortAscending = true,
            properties = emptyMap(),
            extendedProperties = emptyMap(),
        )

        assertEquals(PeriodicTableForm.IUPAC, state.form)
        assertEquals(PeriodicTableContentMode.POSITIONED_GRID, state.contentMode)
        assertEquals(listOf(1, 2, 3), state.elements.map { it.atomicNumber })
    }

    @Test
    fun iupacGroupCoordinatesDoNotDependOnStaleShortFormData() {
        assertEquals(1, iupacGroupForAtomicNumber(1))
        assertEquals(18, iupacGroupForAtomicNumber(2))
        assertEquals(13, iupacGroupForAtomicNumber(13))
        assertEquals(14, iupacGroupForAtomicNumber(14))
        assertEquals(15, iupacGroupForAtomicNumber(15))
        assertEquals(16, iupacGroupForAtomicNumber(16))
        assertEquals(17, iupacGroupForAtomicNumber(17))
        assertEquals(18, iupacGroupForAtomicNumber(18))
        assertEquals(3, iupacGroupForAtomicNumber(21))
        assertEquals(13, iupacGroupForAtomicNumber(31))
        assertNull(iupacGroupForAtomicNumber(57))
        assertNull(iupacGroupForAtomicNumber(71))
        assertEquals(4, iupacGroupForAtomicNumber(72))
        assertNull(iupacGroupForAtomicNumber(89))
        assertEquals(4, iupacGroupForAtomicNumber(104))
        assertEquals(18, iupacGroupForAtomicNumber(118))
        assertNull(iupacGroupForAtomicNumber(0))
        assertNull(iupacGroupForAtomicNumber(119))
    }

    private fun ShortFormCell.atomicNumber(): Int? =
        (this as? ShortFormCell.ElementCell)?.atomicNumber

    private fun element(
        atomicNumber: Int,
        atomicMass: String,
        electronegativity: String,
    ) = Element(
        atomicNumber = atomicNumber,
        symbol = "X$atomicNumber",
        nameZh = "测试$atomicNumber",
        nameEn = "Test $atomicNumber",
        atomicMass = atomicMass,
        category = ElementCategory.REACTIVE_NONMETAL,
        period = 1,
        group = atomicNumber,
        block = "s",
        electronConfiguration = "1s1",
        description = "",
        electronegativity = electronegativity,
    )
}
