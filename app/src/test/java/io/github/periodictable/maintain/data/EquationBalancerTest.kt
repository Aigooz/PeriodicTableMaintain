package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class EquationBalancerTest {
    @Test
    fun balancesCommonInorganicAndOrganicEquations() {
        assertBalanced(
            "H2 + O2 -> H2O",
            listOf(2, 1, 2),
        )
        assertBalanced(
            "Fe + O2 = Fe2O3",
            listOf(4, 3, 2),
        )
        assertBalanced(
            "C3H8 + O2 → CO2 + H2O",
            listOf(1, 5, 3, 4),
        )
        assertBalanced(
            "C2H5OH + O2 -> CO2 + H2O",
            listOf(1, 3, 2, 3),
        )
        assertBalanced(
            "Al2(SO4)3 + Ca(OH)2 -> Al(OH)3 + CaSO4",
            listOf(1, 3, 2, 3),
        )
    }

    @Test
    fun balancesIonicChargeAndHydrateEquations() {
        val ionic = EquationBalancer.balance(
            "Fe^2+ + MnO4^- + H+ -> Fe^3+ + Mn^2+ + H2O",
        ).getOrThrow()
        assertEquals(listOf(5, 1, 8, 5, 1, 4), ionic.reactantCoefficients + ionic.productCoefficients)
        assertEquals(2, ionic.reactants[0].charge)

        val hydrate = EquationBalancer.balance(
            "CuSO4·5H2O -> CuSO4 + H2O",
        ).getOrThrow()
        assertEquals(listOf(1, 1, 5), hydrate.reactantCoefficients + hydrate.productCoefficients)
        assertEquals(mapOf("Cu" to 1, "H" to 10, "O" to 9, "S" to 1), hydrate.reactants.single().atoms)
    }

    @Test
    fun supportsAllDocumentedArrowsAndUnicodeInput() {
        listOf(
            "N2 + H2 -> NH3",
            "N₂ + H₂ → NH₃",
            "N2 + H2 = NH3",
            "N2 + H2 ⇌ NH3",
        ).forEach { input ->
            val balanced = EquationBalancer.balance(input).getOrThrow()
            assertEquals(listOf(1, 3, 2), balanced.reactantCoefficients + balanced.productCoefficients)
        }
        val reversible = EquationBalancer.balance("N2 + H2 ⇌ NH3").getOrThrow()
        assertEquals(EquationArrow.REVERSIBLE, reversible.arrow)
        assertTrue(reversible.text.contains("⇌"))
    }

    @Test
    fun disambiguatesSuperoxideOxideAndCompactPolyatomicIons() {
        assertFailureContains(
            "O2- + H2O -> HO2^- + OH^-",
            "无法区分",
        )

        val superoxide = EquationBalancer.balance(
            "O2^- -> O2 + e^-",
        ).getOrThrow()
        val superoxideIon = superoxide.reactants.single()
        assertEquals("O2", superoxideIon.formula)
        assertEquals(-1, superoxideIon.charge)
        assertEquals(mapOf("O" to 2), superoxideIon.atoms)
        assertEquals(listOf(1, 1, 1), superoxide.reactantCoefficients + superoxide.productCoefficients)

        val oxide = EquationBalancer.balance(
            "O^2- -> O + 2e^-",
        ).getOrThrow()
        assertEquals("O", oxide.reactants.single().formula)
        assertEquals(-2, oxide.reactants.single().charge)

        val sulfate = EquationBalancer.balance(
            "SO4^2- + Ba^2+ -> BaSO4",
        ).getOrThrow()
        assertEquals(-2, sulfate.reactants.first().charge)
        assertEquals(mapOf("S" to 1, "O" to 4), sulfate.reactants.first().atoms)

        val ferricyanide = EquationBalancer.balance(
            "Fe(CN)6^3- -> Fe^3+ + 6CN^-",
        ).getOrThrow()
        assertEquals(-3, ferricyanide.reactants.single().charge)
        assertEquals(
            mapOf("Fe" to 1, "C" to 6, "N" to 6),
            ferricyanide.reactants.single().atoms,
        )
        assertEquals(listOf(1, 1, 6), ferricyanide.reactantCoefficients + ferricyanide.productCoefficients)
    }

    @Test
    fun acceptsNormalNoCaretMonatomicIonCharges() {
        val chloride = EquationBalancer.balance(
            "Ca2+ + 2Cl^- -> CaCl2",
        ).getOrThrow()
        assertEquals(2, chloride.reactants.first().charge)
        assertEquals(-1, chloride.reactants.last().charge)
        assertEquals(listOf(1, 2, 1), chloride.reactantCoefficients + chloride.productCoefficients)

        val ferrous = EquationBalancer.balance(
            "Fe3+ + 3Cl^- -> FeCl3",
        ).getOrThrow()
        assertEquals(3, ferrous.reactants.first().charge)
        assertEquals(listOf(1, 3, 1), ferrous.reactantCoefficients + ferrous.productCoefficients)
    }

    @Test
    fun normalizesCompleteUnicodeSuperscriptCharges() {
        val ferrous = EquationBalancer.balance(
            "Fe²⁺ + 2e⁻ -> Fe",
        ).getOrThrow()
        assertEquals(2, ferrous.reactants.first().charge)
        assertEquals(-1, ferrous.reactants.last().charge)
        assertEquals(listOf(1, 2, 1), ferrous.reactantCoefficients + ferrous.productCoefficients)

        val sulfate = EquationBalancer.balance(
            "SO₄²⁻ + Ba²⁺ -> BaSO₄",
        ).getOrThrow()
        assertEquals(-2, sulfate.reactants.first().charge)
        assertEquals(2, sulfate.reactants.last().charge)
        assertEquals(listOf(1, 1, 1), sulfate.reactantCoefficients + sulfate.productCoefficients)
        assertEquals(mapOf("S" to 1, "O" to 4), sulfate.reactants.first().atoms)

        val ferric = EquationBalancer.balance(
            "Fe³⁺ + e⁻ -> Fe²⁺",
        ).getOrThrow()
        assertEquals(listOf(1, 1, 1), ferric.reactantCoefficients + ferric.productCoefficients)
        assertEquals(listOf(3, -1, 2), (ferric.reactants + ferric.products).map { it.charge })
        assertTrue((ferric.reactants + ferric.products).none { "^" in it.formula })

        val mixedCaretAndUnicode = EquationBalancer.balance(
            "Fe^2⁺ -> Fe^3⁺ + e⁻",
        ).getOrThrow()
        assertEquals(listOf(1, 1, 1), (
            mixedCaretAndUnicode.reactantCoefficients + mixedCaretAndUnicode.productCoefficients
        ))
        assertEquals("Fe", mixedCaretAndUnicode.reactants.single().formula)
        assertEquals(listOf(2, 3, -1), (
            mixedCaretAndUnicode.reactants + mixedCaretAndUnicode.products
        ).map { it.charge })
    }

    @Test
    fun parsesStateSymbolsInputCoefficientsAndElectronTerms() {
        val parsed = EquationBalancer.parseEquation(
            "2Na(s) + Cl2(g) -> 2NaCl(s)",
        ).getOrThrow()
        assertEquals(listOf(2, null), parsed.reactants.map { it.inputCoefficient })
        assertEquals(listOf("s", "g", "s"), (
            parsed.reactants + parsed.products
        ).map { it.phase })

        val iron = EquationBalancer.balance(
            "Fe + 2Fe^3+ -> 3Fe^2+",
        ).getOrThrow()
        assertEquals(listOf(1, 2, 3), iron.reactantCoefficients + iron.productCoefficients)

        val electron = EquationBalancer.balance(
            "Fe^2+ -> Fe^3+ + e^-",
        ).getOrThrow()
        assertEquals(listOf(1, 1, 1), electron.reactantCoefficients + electron.productCoefficients)
        assertTrue(electron.products.last().isElectron)
    }

    @Test
    fun formatEquationCanBeUsedDirectlyByUi() {
        val balanced = EquationBalancer.balance("Ca(OH)2 + H3PO4 -> Ca3(PO4)2 + H2O")
            .getOrThrow()
        assertEquals(
            "3Ca(OH)2 + 2H3PO4 → Ca3(PO4)2 + 6H2O",
            EquationBalancer.formatEquation(balanced),
        )

        val parsed = EquationBalancer.parseEquation("H2 + O2 -> H2O").getOrThrow()
        assertEquals(
            "2H2 + O2 → 2H2O",
            EquationBalancer.formatEquation(parsed, listOf(2, 1, 2)).getOrThrow(),
        )
    }

    @Test
    fun acceptsMixedWhitespaceAroundPlusSeparators() {
        listOf(
            "H2 +O2 -> H2O",
            "H2+ O2 -> H2O",
            "H2+O2 -> H2O",
        ).forEach { input ->
            assertBalanced(input, listOf(2, 1, 2))
        }
    }

    @Test
    fun normalizesArrowVariantsAndFullWidthSymbols() {
        listOf(
            "N2 + H2 ⟶ NH3" to EquationArrow.FORWARD,
            "N2 + H2 ⇒ NH3" to EquationArrow.FORWARD,
            "N2 + H2 ↔ NH3" to EquationArrow.REVERSIBLE,
            "N₂ ＋ H₂ ＝ NH₃" to EquationArrow.FORWARD,
            "Ｎ２ + Ｈ２ ⟹ ＮＨ３" to EquationArrow.FORWARD,
        ).forEach { (input, expectedArrow) ->
            val balanced = assertBalanced(input, listOf(1, 3, 2))
            assertEquals(expectedArrow, balanced.arrow)
            assertEquals(mapOf("N" to 1, "H" to 3), balanced.products.single().atoms)
        }
    }

    @Test
    fun rejectsBareClusterChargeWithoutGuessing() {
        assertFailureContains(
            "H3+ + H2O -> H5O+",
            "无法区分",
        )
        assertFailureContains(
            "O3- + H2O -> O3H^- + OH^-",
            "无法区分",
        )
    }

    @Test
    fun preservesInputStateWhenFormattingBalancedEquation() {
        val balanced = EquationBalancer.balance(
            "CH4(g) + O2(g) -> CO2(g) + H2O(l)",
        ).getOrThrow()
        assertEquals(
            "CH4(g) + 2O2(g) → CO2(g) + 2H2O(l)",
            balanced.text,
        )
    }

    @Test
    fun rejectsAmbiguousImpossibleAndMalformedEquationsInChinese() {
        assertFailureContains(
            "H2 + O2 -> H2O + H2O2",
            "多个独立配平解",
        )
        assertFailureContains(
            "H2 -> O2",
            "无法配平",
        )
    }

    @Test
    fun rejectsMalformedSyntaxWithActionableMessages() {
        listOf(
            "H2 + O2" to "反应箭头",
            "H2 + O2 ->" to "生成物",
            "-> H2O" to "反应物",
            "H2 + O2 -> H2O +" to "加号两侧",
            "Ca(OH2 + O2 -> CaO + H2O" to "括号",
            "Xx2 + H2 -> XxH" to "未知元素符号",
            "Na^21+ + Cl^- -> NaCl" to "电荷",
        ).forEach { (input, expectedMessage) ->
            assertFailureContains(input, expectedMessage)
        }
    }

    @Test
    fun enforcesInputSpeciesFormulaAndChargeLimits() {
        assertFailureContains("H".repeat(EquationBalancer.MAX_INPUT_LENGTH + 1) + " -> H", "过长")

        val tooManySpecies = buildString {
            repeat(21) { index ->
                if (index > 0) append(" + ")
                append("H2")
            }
            append(" -> ")
            repeat(21) { index ->
                if (index > 0) append(" + ")
                append("H2")
            }
        }
        assertFailureContains(tooManySpecies, "物质过多")

        assertFailureContains("${"H".repeat(600)} -> H2", "化学式过长")
        assertFailureContains("10000H2 -> H2", "计数")
        assertFailureContains("Na^21+ + Cl^- -> NaCl", "电荷")
    }

    @Test
    fun recognizesEverySupportedForwardAndReversibleArrowAlias() {
        val forwardAliases = listOf(
            "->",
            "-->",
            "==>",
            "=>",
            "⟶",
            "⟹",
            "⇒",
            "➔",
            "➜",
            "➝",
            "➞",
            "➡",
            "⇀",
            "⇾",
            "⭢",
            "=",
        )
        val reversibleAliases = listOf(
            "<-->",
            "<==>",
            "<->",
            "<=>",
            "⇌",
            "⇄",
            "↔",
        )

        (forwardAliases.map { it to EquationArrow.FORWARD } +
            reversibleAliases.map { it to EquationArrow.REVERSIBLE })
            .forEach { (arrow, expected) ->
                val balanced = assertBalanced("H2 + Cl2 $arrow HCl", listOf(1, 1, 2))
                assertEquals(arrow, expected, balanced.arrow)
            }
    }

    private fun assertBalanced(input: String, expected: List<Int>): BalancedEquation {
        val balanced = EquationBalancer.balance(input).getOrThrow()
        val actual = balanced.reactantCoefficients + balanced.productCoefficients
        assertEquals("$input coefficients", expected, actual)
        assertTrue("$input coefficients must be positive", actual.all { it > 0 })

        val elements = (balanced.reactants + balanced.products)
            .flatMap { it.atoms.keys }
            .distinct()
        elements.forEach { element ->
            val reactantAtoms = balanced.reactants
                .zip(balanced.reactantCoefficients)
                .sumOf { (species, coefficient) ->
                    coefficient.toLong() * (species.atoms[element] ?: 0)
                }
            val productAtoms = balanced.products
                .zip(balanced.productCoefficients)
                .sumOf { (species, coefficient) ->
                    coefficient.toLong() * (species.atoms[element] ?: 0)
                }
            assertEquals("$input $element atoms", reactantAtoms, productAtoms)
        }

        val reactantCharge = balanced.reactants
            .zip(balanced.reactantCoefficients)
            .sumOf { (species, coefficient) -> coefficient.toLong() * species.charge }
        val productCharge = balanced.products
            .zip(balanced.productCoefficients)
            .sumOf { (species, coefficient) -> coefficient.toLong() * species.charge }
        assertEquals("$input charge", reactantCharge, productCharge)
        return balanced
    }

    private fun assertFailureContains(input: String, text: String) {
        val error = runCatching {
            EquationBalancer.balance(input).getOrThrow()
        }.exceptionOrNull()

        assertTrue("$input should fail", error != null)
        val message = error?.message.orEmpty()
        assertTrue(
            "$input error should mention $text, actual: $message",
            message.contains(text),
        )
    }
}
