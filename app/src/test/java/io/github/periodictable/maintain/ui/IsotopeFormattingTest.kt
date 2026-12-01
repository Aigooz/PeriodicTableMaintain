package io.github.periodictable.maintain.ui

import org.junit.Assert.assertEquals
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
}
