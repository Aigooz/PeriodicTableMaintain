package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MolarMassCalculatorTest {
    private val elements = listOf(
        element("H", "1.008"),
        element("O", "15.999"),
        element("Ca", "40.078"),
        element("Cu", "63.546"),
        element("S", "32.06"),
        element("Pb", "[206.14, 207.94]"),
    )

    @Test
    fun parenthesesApplyToBothMassAndAtomCounts() {
        val result = MolarMassCalculator.calculate("Ca(OH)2", elements).getOrThrow()

        assertEquals(2.0, result.atoms.getValue("O"), 0.0001)
        assertEquals(2.0, result.atoms.getValue("H"), 0.0001)
        assertEquals(1.0, result.atoms.getValue("Ca"), 0.0001)
        assertEquals(40.078 + 2 * (15.999 + 1.008), result.mass, 0.0001)
    }

    @Test
    fun hydrateSegmentsDoNotSwallowFollowingSegments() {
        val result = MolarMassCalculator.calculate("CuSO4·5H2O", elements).getOrThrow()

        assertEquals(1.0, result.atoms.getValue("Cu"), 0.0001)
        assertEquals(1.0, result.atoms.getValue("S"), 0.0001)
        assertEquals(9.0, result.atoms.getValue("O"), 0.0001)
        assertEquals(10.0, result.atoms.getValue("H"), 0.0001)
    }

    @Test
    fun unicodeSubscriptsAndWhitespaceAreAccepted() {
        val result = MolarMassCalculator.calculate(" Ca ( O H )₂ ", elements).getOrThrow()

        assertEquals(1.0, result.atoms.getValue("Ca"), 0.0001)
        assertEquals(2.0, result.atoms.getValue("O"), 0.0001)
        assertEquals(2.0, result.atoms.getValue("H"), 0.0001)
    }

    @Test
    fun editorNormalizationKeepsDeletionFriendlyAsciiDigits() {
        assertEquals(
            "Ca(OH)2·5H2O",
            MolarMassCalculator.normalizeForInput("Ca(OH)₂·5H₂O"),
        )
    }

    @Test
    fun fractionalHydrateCoefficientIsSupported() {
        val result = MolarMassCalculator.calculate("CuSO4·0.5H2O", elements).getOrThrow()

        assertEquals(1.0, result.atoms.getValue("Cu"), 0.0001)
        assertEquals(4.5, result.atoms.getValue("O"), 0.0001)
        assertEquals(1.0, result.atoms.getValue("H"), 0.0001)
    }

    @Test
    fun intervalAtomicWeightsProduceAnExplicitRange() {
        val result = MolarMassCalculator.calculate("Pb2", elements).getOrThrow()

        assertTrue(result.hasMassRange)
        assertEquals(412.28, result.massMin, 0.0001)
        assertEquals(415.88, result.massMax, 0.0001)
        assertEquals(414.08, result.mass, 0.0001)
    }

    @Test
    fun multipleHydrateSegmentsKeepTheirOwnCoefficients() {
        val result = MolarMassCalculator.calculate("CuSO4·5H2O·2H2O", elements).getOrThrow()

        assertEquals(1.0, result.atoms.getValue("Cu"), 0.0001)
        assertEquals(1.0, result.atoms.getValue("S"), 0.0001)
        assertEquals(11.0, result.atoms.getValue("O"), 0.0001)
        assertEquals(14.0, result.atoms.getValue("H"), 0.0001)
    }

    @Test
    fun malformedFormulasFailInsteadOfReturningPartialResult() {
        listOf("Ca(OH", "Ca(OH)₂·", "Xx2", "H0", "()", "Ca[]2").forEach { formula ->
            assertTrue(
                "Expected $formula to fail",
                MolarMassCalculator.calculate(formula, elements).isFailure,
            )
        }
    }

    @Test
    fun excessiveNestingFailsWithoutStackOverflow() {
        val formula = "(".repeat(40) + "H" + ")".repeat(40)

        val result = MolarMassCalculator.calculate(formula, elements)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("嵌套"))
    }

    @Test
    fun overlongFormulaFailsBeforeParsing() {
        val result = MolarMassCalculator.calculate("H".repeat(MolarMassCalculator.MAX_FORMULA_LENGTH + 1), elements)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("过长"))
    }

    @Test
    fun emptyGroupReportsMissingElementsInsideBrackets() {
        listOf("H()2", "H[]2").forEach { formula ->
            val result = MolarMassCalculator.calculate(formula, elements)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("括号内缺少元素"))
        }
    }

    @Test
    fun trailingSeparatorReturnsReadableFailure() {
        val result = MolarMassCalculator.calculate("H2O·", elements)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("点号后"))
    }

    private fun element(symbol: String, mass: String): Element = Element(
        atomicNumber = 1,
        symbol = symbol,
        nameZh = symbol,
        nameEn = symbol,
        atomicMass = mass,
        category = ElementCategory.UNKNOWN,
        period = 1,
        group = 1,
        block = "s",
        electronConfiguration = "",
        description = "",
    )
}
