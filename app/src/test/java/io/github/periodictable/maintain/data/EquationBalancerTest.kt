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

    private fun assertBalanced(input: String, expected: List<Int>) {
        val balanced = EquationBalancer.balance(input).getOrThrow()
        val actual = balanced.reactantCoefficients + balanced.productCoefficients
        assertEquals("$input coefficients", expected, actual)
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
