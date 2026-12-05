package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ElementSortingTest {
    @Test
    fun representativeAtomicMassUsesIntervalMidpoint() {
        assertEquals(35.45, representativeAtomicMass("[35.446, 35.457]") ?: 0.0, 0.01)
    }

    @Test
    fun missingValuesStayAtEndInBothDirections() {
        val elements = listOf(
            element(1, "1.008", "2.20"),
            element(2, "", ""),
            element(3, "22.99", "0.98"),
        )
        val ascending = sortElements(elements, emptyMap(), emptyMap(), ElementSortField.ATOMIC_MASS, true)
        val descending = sortElements(elements, emptyMap(), emptyMap(), ElementSortField.ATOMIC_MASS, false)
        assertEquals(listOf(1, 3, 2), ascending.map { it.atomicNumber })
        assertEquals(listOf(3, 1, 2), descending.map { it.atomicNumber })
    }

    @Test
    fun malformedNumericStringsAreUnavailable() {
        assertNull(numericValue("not reported"))
        assertNull(temperatureKelvin(""))
    }

    @Test
    fun formattedSortValuesCarryOnlyTheCorrectUnits() {
        val element = element(26, "55.845", "1.83")
        val extended = ElementExtendedProperties(
            atomicNumber = 26,
            symbol = "Fe",
            name = "Iron",
            liquidDensity = "6980 kg/m³",
            brinellHardnessMpa = 490.0,
            mohsHardness = 4.0,
        )
        assertEquals(
            "4",
            ElementSortField.MOHs_HARDNESS.subtitleFor(element, null, extended),
        )
        assertEquals(
            "490 MPa",
            ElementSortField.BRINELL_HARDNESS.subtitleFor(element, null, extended),
        )
        assertEquals(
            "6.98 g/cm³（由 kg/m³ 换算）",
            ElementSortField.LIQUID_DENSITY.subtitleFor(element, null, extended),
        )
    }

    private fun element(number: Int, mass: String, electronegativity: String) = Element(
        atomicNumber = number,
        symbol = when (number) { 1 -> "H"; 2 -> "He"; else -> "Li" },
        nameZh = "测试",
        nameEn = "Test",
        atomicMass = mass,
        category = ElementCategory.REACTIVE_NONMETAL,
        period = 1,
        group = 1,
        block = "s",
        electronConfiguration = "1s1",
        description = "",
        electronegativity = electronegativity,
    )
}
