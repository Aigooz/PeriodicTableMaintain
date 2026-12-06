package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.MolarMassResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoleCalculatorScreenInputTest {
    @Test
    fun acceptsPastedAndChineseNumericPunctuationWithoutDroppingCharacters() {
        assertEquals(12.5, accepted("１２，５"), 1e-12)
        assertEquals(1000.5, accepted(" 1 000，5 "), 1e-12)
        assertEquals(1234.5, accepted("1,234.5"), 1e-12)
        assertEquals(1234.5, accepted("1.234,5"), 1e-12)
        assertEquals(1000.0, accepted("1,000"), 1e-12)
        assertEquals(0.001, accepted("0,001"), 1e-15)
        assertEquals(6.02e23, accepted("６．０２ｅ＋２３"), 1e9)
    }

    @Test
    fun reportsMalformedInputInsteadOfSilentlyCoercingIt() {
        assertNull(parseCalculatorNumber("1,2,3"))
        assertNull(parseCalculatorNumber("１２a３"))
        assertNull(parseCalculatorNumber("6e"))
        assertNull(parseCalculatorNumber("NaN"))
        assertNull(parseCalculatorNumber("Infinity"))
    }

    @Test
    fun calculatesAtomCountsAndMassSharesFromCurrentFormula() {
        val shares = calculateElementalComposition(
            atoms = mapOf("H" to 2.0, "O" to 1.0),
            atomicWeights = mapOf("H" to 1.008, "O" to 15.999),
            totalMass = 18.015,
        )

        assertEquals(listOf("O", "H"), shares.map { it.symbol })
        assertEquals(2.0, shares.first { it.symbol == "H" }.atomCount, 0.0)
        assertEquals(11.190674, shares.first { it.symbol == "H" }.massPercent ?: 0.0, 1e-6)
        assertEquals(88.809326, shares.first { it.symbol == "O" }.massPercent ?: 0.0, 1e-6)
    }

    @Test
    fun leavesShareVisibleAsUnavailableWhenAnAtomicWeightIsMissing() {
        val shares = calculateElementalComposition(
            atoms = mapOf("Xx" to 1.0),
            atomicWeights = emptyMap(),
        )

        assertEquals(1, shares.size)
        assertNull(shares.single().massPercent)
    }

    @Test
    fun displaysMolarMassRangesWithoutCollapsingThemToOneValue() {
        val result = MolarMassResult(
            massMin = 1.0,
            massMax = 2.0,
            atoms = emptyMap(),
            formula = "X",
        )

        assertEquals("1.0000–2.0000 g/mol", molarMassDisplayText(result))
    }

    @Test
    fun formulaMassHandoffTracksTheCurrentResultAndRejectsUnusableValues() {
        val water = MolarMassResult(
            massMin = 18.015,
            massMax = 18.015,
            atoms = mapOf("H" to 2.0, "O" to 1.0),
            formula = "H2O",
        )
        val unusable = MolarMassResult(
            massMin = 0.0,
            massMax = 0.0,
            atoms = emptyMap(),
            formula = "X",
        )

        assertEquals("18.015", formulaMassForResult(water))
        assertEquals("", formulaMassForResult(unusable))
        assertEquals(
            "result:H2O:18.015:18.015",
            formulaMassContextKey("H2O", water),
        )
        assertEquals("draft:CuSO4", formulaMassContextKey("CuSO4", null))
        assertEquals("empty", formulaMassContextKey("", null))
    }

    @Test
    fun resettingOneCalculatorModeDoesNotInvalidateOtherSavedModes() {
        val afterDilutionReset = incrementCalculatorPanelResetVersion("", "DILUTION")
        val afterGasReset = incrementCalculatorPanelResetVersion(
            afterDilutionReset,
            "GAS",
        )

        assertEquals(
            mapOf("DILUTION" to 1, "GAS" to 1),
            decodeCalculatorPanelResetVersions(afterGasReset),
        )
        assertEquals(
            mapOf("DILUTION" to 2, "GAS" to 1),
            decodeCalculatorPanelResetVersions(
                incrementCalculatorPanelResetVersion(afterGasReset, "DILUTION"),
            ),
        )
    }

    private fun accepted(raw: String): Double = requireNotNull(parseCalculatorNumber(raw))
}
