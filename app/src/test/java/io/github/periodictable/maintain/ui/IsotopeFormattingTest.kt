package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.Isotope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IsotopeFormattingTest {
    @Test
    fun displaysShortHalfLivesWithoutLosingSignificantDigits() {
        assertEquals("5.069307945237619", formatIsotopePeriodValue(5.069307945237619))
        assertEquals("1.2E-7", formatIsotopePeriodValue(0.00000012))
        assertEquals("1234567890", formatIsotopePeriodValue(1_234_567_890.0))
    }

    @Test
    fun preservesZeroAndIntegerLookWithoutTrailingDecimalNoise() {
        assertEquals("0", formatIsotopePeriodValue(0.0))
        assertEquals("3", formatIsotopePeriodValue(3.0))
    }

    @Test
    fun isotopeSearchAcceptsCanonicalAndCompactNuclideNotation() {
        val uranium235 = Isotope(
            elementNumber = 92,
            symbol = "U",
            nucleid = "235",
            mass = 235.04393,
            period = null,
            periodUnit = "years",
            periodUnitLabel = "年",
            stable = false,
            spin = "7/2+",
        )

        assertTrue(isotopeMatchesQuery(uranium235, element = null, query = "U-235"))
        assertTrue(isotopeMatchesQuery(uranium235, element = null, query = "U235"))
        assertTrue(isotopeMatchesQuery(uranium235, element = null, query = "235u"))
        assertTrue(isotopeMatchesQuery(uranium235, element = null, query = "92"))
        assertFalse(isotopeMatchesQuery(uranium235, element = null, query = "U238"))

        val plutonium235 = uranium235.copy(symbol = "Pu", elementNumber = 94)
        assertFalse(isotopeMatchesQuery(plutonium235, element = null, query = "U235"))
        assertTrue(isotopeMatchesQuery(plutonium235, element = null, query = "Pu235"))
    }
}
