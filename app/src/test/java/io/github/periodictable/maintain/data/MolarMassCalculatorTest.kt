package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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
    fun asciiAndUnicodeHydrateDotsSupportFractionalCoefficients() {
        val ascii = MolarMassCalculator.calculate("CuSO4.0.5H2O", elements).getOrThrow()
        val unicodeFullwidthComma = MolarMassCalculator
            .calculate("CuSO4·0，5H2O", elements)
            .getOrThrow()

        assertEquals(4.5, ascii.atoms.getValue("O"), 0.0001)
        assertEquals(1.0, ascii.atoms.getValue("H"), 0.0001)
        assertEquals(4.5, unicodeFullwidthComma.atoms.getValue("O"), 0.0001)
        assertEquals(1.0, unicodeFullwidthComma.atoms.getValue("H"), 0.0001)
        assertEquals(
            "CuSO4·0.5H2O",
            MolarMassCalculator.normalizeForInput("CuSO4·0，5H2O"),
        )
    }

    @Test
    fun asciiHydrateDotsDoNotChangeFractionalCoefficients() {
        val result = MolarMassCalculator.calculate("CuSO4.5H2O", elements).getOrThrow()
        val fractional = MolarMassCalculator
            .calculate("CuSO4·0.5H2O", elements)
            .getOrThrow()

        assertEquals(9.0, result.atoms.getValue("O"), 0.0001)
        assertEquals(10.0, result.atoms.getValue("H"), 0.0001)
        assertEquals(1.0, fractional.atoms.getValue("H"), 0.0001)
    }

    @Test
    fun intervalAtomicWeightsProduceAnExplicitRange() {
        val result = MolarMassCalculator.calculate("Pb2", elements).getOrThrow()

        assertTrue(result.hasMassRange)
        assertEquals(412.28, result.massMin, 0.0001)
        assertEquals(415.88, result.massMax, 0.0001)
        assertNull(result.singleValueMass)
        assertEquals(414.08, result.midpointMass, 0.0001)
        assertEquals(414.08, result.mass, 0.0001)
    }

    @Test
    fun exactLookupRejectsTrailingJunkEvenWhenThePrefixLooksNumeric() {
        val malformedElements = listOf(element("H", "12.01junk"))

        val result = MolarMassCalculator.calculate("H2", malformedElements)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("缺少可用"))
    }

    @Test
    fun parenthesizedAtomicWeightUncertaintyIsAccepted() {
        val uncertaintyElements = listOf(element("He", "4.002602(2)"))

        val result = MolarMassCalculator.calculate("He2", uncertaintyElements).getOrThrow()

        assertEquals(8.005204, result.mass, 1e-12)
    }

    @Test
    fun trailingJunkInAtomicWeightIsRejected() {
        val malformedElements = listOf(element("H", "1.008 (2) trailing"))

        val result = MolarMassCalculator.calculate("H2", malformedElements)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("缺少可用"))
    }

    @Test
    fun blankStandardMassesUseClearlyMarkedRepresentativeIsotopeMassNumbers() {
        val representativeElements = listOf(
            element("Tc", "", atomicNumber = 43),
            element("Pm", "", atomicNumber = 61),
            element("Po", "", atomicNumber = 84),
            element("Np", "", atomicNumber = 93),
            element("Og", "", atomicNumber = 118),
        )

        val result = MolarMassCalculator.calculate(
            "Tc2PmPoNpOg",
            representativeElements,
        ).getOrThrow()

        assertTrue(result.isApproximateMass)
        assertEquals(2.0, result.atoms.getValue("Tc"), 1e-12)
        assertEquals(
            98.0 * 2 + 145.0 + 209.0 + 237.0 + 294.0,
            result.mass,
            1e-12,
        )
        assertEquals(
            setOf("Tc", "Pm", "Po", "Np", "Og"),
            result.representativeIsotopeMassNumbers.keys,
        )
        assertEquals(98, result.representativeIsotopeMassNumbers.getValue("Tc"))
        assertEquals(294, result.representativeIsotopeMassNumbers.getValue("Og"))
    }

    @Test
    fun everyElementWithoutAStandardAtomicWeightHasACheckedFallback() {
        val fallbackElements = listOf(
            element("Tc", "", atomicNumber = 43) to 98,
            element("Pm", "", atomicNumber = 61) to 145,
            element("Po", "", atomicNumber = 84) to 209,
            element("At", "", atomicNumber = 85) to 210,
            element("Rn", "", atomicNumber = 86) to 222,
            element("Fr", "", atomicNumber = 87) to 223,
            element("Ra", "", atomicNumber = 88) to 226,
            element("Ac", "", atomicNumber = 89) to 227,
            element("Np", "", atomicNumber = 93) to 237,
            element("Pu", "", atomicNumber = 94) to 244,
            element("Am", "", atomicNumber = 95) to 243,
            element("Cm", "", atomicNumber = 96) to 247,
            element("Bk", "", atomicNumber = 97) to 247,
            element("Cf", "", atomicNumber = 98) to 251,
            element("Es", "", atomicNumber = 99) to 252,
            element("Fm", "", atomicNumber = 100) to 257,
            element("Md", "", atomicNumber = 101) to 258,
            element("No", "", atomicNumber = 102) to 259,
            element("Lr", "", atomicNumber = 103) to 266,
            element("Rf", "", atomicNumber = 104) to 267,
            element("Db", "", atomicNumber = 105) to 268,
            element("Sg", "", atomicNumber = 106) to 269,
            element("Bh", "", atomicNumber = 107) to 270,
            element("Hs", "", atomicNumber = 108) to 269,
            element("Mt", "", atomicNumber = 109) to 278,
            element("Ds", "", atomicNumber = 110) to 281,
            element("Rg", "", atomicNumber = 111) to 282,
            element("Cn", "", atomicNumber = 112) to 285,
            element("Nh", "", atomicNumber = 113) to 286,
            element("Fl", "", atomicNumber = 114) to 289,
            element("Mc", "", atomicNumber = 115) to 290,
            element("Lv", "", atomicNumber = 116) to 293,
            element("Ts", "", atomicNumber = 117) to 294,
            element("Og", "", atomicNumber = 118) to 294,
        )
        val bundledBlankSymbols = ElementJsonParser.parse(
            locateAsset("elements_base.json").readText(),
        ).filter { it.atomicMass.isBlank() }
            .map { it.symbol }
            .toSet()

        assertEquals(
            fallbackElements.map { it.first.symbol }.toSet(),
            bundledBlankSymbols,
        )

        fallbackElements.forEach { (element, expectedMassNumber) ->
            val result = MolarMassCalculator.calculate(
                element.symbol,
                listOf(element),
            ).getOrThrow()

            assertEquals(expectedMassNumber.toDouble(), result.mass, 1e-12)
            assertEquals(expectedMassNumber, result.representativeIsotopeMassNumbers[element.symbol])
            assertTrue(result.isApproximateMass)
        }
    }

    @Test
    fun missingStandardMassWithoutFallbackReportsUnsupportedAtomicMass() {
        val unsupportedElements = listOf(element("H", "", atomicNumber = 1))

        val result = MolarMassCalculator.calculate("H2", unsupportedElements)
        val message = result.exceptionOrNull()?.message.orEmpty()

        assertTrue(result.isFailure)
        assertTrue(message.contains("缺少可用的相对原子质量"))
        assertTrue(!message.contains("未知元素符号"))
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

    private fun element(
        symbol: String,
        mass: String,
        atomicNumber: Int = 1,
    ): Element = Element(
        atomicNumber = atomicNumber,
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

    private fun locateAsset(name: String): File = listOf(
        File("src/main/assets/$name"),
        File("app/src/main/assets/$name"),
        File("../app/src/main/assets/$name"),
    ).firstOrNull { it.isFile }
        ?: throw AssertionError("Cannot locate $name from ${File(".").absolutePath}")
}
