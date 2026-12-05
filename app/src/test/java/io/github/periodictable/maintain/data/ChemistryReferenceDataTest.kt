package io.github.periodictable.maintain.data

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChemistryReferenceDataTest {
    @Test
    fun bundledReferenceDataParsesWithoutRejectedRecords() {
        val data = parseBundled()

        assertEquals(0, data.rejectedRecords)
        assertTrue(data.glossary.size >= 90)
        assertTrue(data.reactions.size >= 100)
        assertTrue(data.indicators.size >= 12)
        assertTrue(data.constants.size >= 18)
        assertTrue(data.electrochemicalSeries.size >= 40)
        assertTrue(data.alkanes.size >= 15)
        assertTrue(data.polycyclicAromatics.size >= 10)
        assertTrue(data.qualitativeReactions.size >= 30)
        assertEquals(
            data.solubilityRules.cations.size * data.solubilityRules.anions.size,
            data.solubilityRules.cells.size,
        )
        assertTrue(data.solubilityRules.isComplete)
    }

    @Test
    fun glossaryCoversAllRequiredDomainsAndHasUniqueTerms() {
        val glossary = parseBundled().glossary

        GlossaryDomain.entries.forEach { domain ->
            assertTrue("$domain coverage", glossary.any { it.domain == domain })
        }
        assertEquals(glossary.size, glossary.map { it.termZh }.distinct().size)
        assertEquals(glossary.size, glossary.map { it.termEn.lowercase() }.distinct().size)
        assertTrue(glossary.all { it.definition.length >= 8 })
    }

    @Test
    fun reactionsCoverRequiredCategoriesAndTheirEquationsBalance() {
        val reactions = parseBundled().reactions

        val required = setOf(
            ReactionCategory.SYNTHESIS,
            ReactionCategory.DECOMPOSITION,
            ReactionCategory.SINGLE_DISPLACEMENT,
            ReactionCategory.DOUBLE_DISPLACEMENT,
            ReactionCategory.COMBUSTION,
            ReactionCategory.ACID_BASE,
            ReactionCategory.REDOX,
            ReactionCategory.ADDITION,
            ReactionCategory.SUBSTITUTION,
            ReactionCategory.ELIMINATION,
            ReactionCategory.ESTERIFICATION,
            ReactionCategory.HYDROLYSIS,
            ReactionCategory.POLYMERIZATION,
            ReactionCategory.PRECIPITATION,
        )
        required.forEach { category ->
            assertTrue("$category coverage", reactions.any { it.category == category })
        }
        assertEquals(reactions.size, reactions.map { it.id }.distinct().size)
        assertEquals(reactions.size, reactions.map { it.equation }.distinct().size)
        assertFalse(reactions.any { it.equation.contains("^?") })
        reactions.forEach { reaction ->
            assertTrue("${reaction.id}: title", reaction.title.isNotBlank())
            assertTrue("${reaction.id}: equation", reaction.equation.contains("->") || reaction.equation.contains("→") || reaction.equation.contains("⇌"))
            assertEquals(
                "${reaction.id} should have balanced standard stoichiometry",
                true,
                equationIsConsistent(reaction.equation),
            )
        }
    }

    @Test
    fun indicatorsAndConstantsHaveUsableValues() {
        val data = parseBundled()

        data.indicators.forEach { indicator ->
            assertTrue("${indicator.nameZh} pH", indicator.phMin in 0.0..14.0)
            assertTrue("${indicator.nameZh} pH", indicator.phMax in 0.0..14.0)
            assertTrue("${indicator.nameZh} pH", indicator.phMin < indicator.phMax)
            assertTrue("${indicator.nameZh} acid color", indicator.acidColor.isNotBlank())
            assertTrue("${indicator.nameZh} base color", indicator.baseColor.isNotBlank())
        }
        data.constants.forEach { constant ->
            assertTrue("${constant.symbol} value", constant.value.isFinite())
            assertTrue("${constant.symbol} unit", constant.unit.isNotBlank())
            assertTrue("${constant.symbol} symbol", constant.symbol.isNotBlank())
        }
        assertTrue(data.constants.any { it.symbol == "N_A" })
        assertTrue(data.constants.any { it.symbol == "F" })
    }

    @Test
    fun electrochemicalSeriesIsDescendingAndUnique() {
        val series = parseBundled().electrochemicalSeries

        assertEquals(series.size, series.map { it.id }.distinct().size)
        series.zipWithNext().forEach { (higher, lower) ->
            assertTrue(
                "${higher.id} (${higher.eStandardV}) should not be below ${lower.id} (${lower.eStandardV})",
                higher.eStandardV >= lower.eStandardV,
            )
        }
        assertTrue(series.any { it.id == "h-plus-h2" && it.eStandardV == 0.0 })
    }

    @Test
    fun solubilityTableUsesRuleOverridesAndCommonIonMatches() {
        val table = parseBundled().solubilityRules

        assertEquals(SolubilityMark.P, table.result("Na+", "Cl-"))
        assertEquals(SolubilityMark.P, table.result("NH4+", "NO3-"))
        assertEquals(SolubilityMark.P, table.result("Mg2+", "SO4^2-"))
        assertEquals(SolubilityMark.S, table.result("Ca2+", "SO4^2-"))
        assertEquals(SolubilityMark.S, table.result("Pb2+", "Cl-"))
        assertEquals(SolubilityMark.I, table.result("Ag+", "Cl-"))
        assertEquals(SolubilityMark.I, table.result("Ba2+", "SO4^2-"))
        assertEquals(SolubilityMark.I, table.result("Ca2+", "CO3^2-"))
        assertEquals(SolubilityMark.P, table.result("Na+", "CO3^2-"))
        assertEquals(SolubilityMark.S, table.result("Ca2+", "OH-"))
        assertEquals(SolubilityMark.P, table.result("Ba2+", "OH-"))
        assertNotNull(table.cell("H+", "Cl-"))
        assertEquals(SolubilityMark.NONE, table.result("H+", "OH-"))
        assertTrue(table.cells.count { it.result != SolubilityMark.NONE } >= 150)
    }

    @Test
    fun alkaneAndPolycyclicAromaticMassesMatchFormulaCalculations() {
        val data = parseBundled()

        data.alkanes.forEach { alkane ->
            assertEquals(
                "${alkane.nameZh} molar mass",
                expectedMass(alkane.formula),
                alkane.molarMass,
                0.08,
            )
        }
        data.polycyclicAromatics.forEach { aromatic ->
            assertEquals(
                "${aromatic.nameZh} molar mass",
                expectedMass(aromatic.formula),
                aromatic.molarMass,
                0.08,
            )
        }
    }

    @Test
    fun alkanesIncludeStraightChainAndBranchedExamples() {
        val alkanes = parseBundled().alkanes
        val formulas = alkanes.map { it.formula }
        (1..10).forEach { carbonCount ->
            assertTrue(
                "straight-chain C$carbonCount",
                formulas.contains("C${if (carbonCount == 1) "" else carbonCount}H${2 * carbonCount + 2}"),
            )
        }
        assertTrue(alkanes.any { it.nameEn.equals("Isobutane", ignoreCase = true) })
        assertTrue(alkanes.any { it.nameEn.equals("Neopentane", ignoreCase = true) })
    }

    @Test
    fun qualitativeReactionsHaveRequiredFieldsAndUniqueIds() {
        val reactions = parseBundled().qualitativeReactions

        assertEquals(reactions.size, reactions.map { it.id }.distinct().size)
        assertTrue(reactions.any { it.targetType == "离子" })
        assertTrue(reactions.any { it.targetType == "气体" })
        reactions.forEach { reaction ->
            assertTrue("${reaction.id}: target", reaction.target.isNotBlank())
            assertTrue("${reaction.id}: reagent", reaction.reagent.isNotBlank())
            assertTrue("${reaction.id}: observation", reaction.observation.isNotBlank())
        }
    }

    @Test
    fun malformedRecordsAreCountedAndSkipped() {
        val data = ChemistryReferenceParser.parse(
            """
            {
              "glossary": [
                {"termZh": "有效", "termEn": "Valid", "definition": "一条足够长的定义。", "domain": "atom-molecule"},
                {"termZh": "", "termEn": "Invalid", "definition": "缺少中文名。", "domain": "atom-molecule"},
                {"termZh": "错误域", "termEn": "Bad domain", "definition": "域标识无效。", "domain": "unknown"}
              ],
              "indicators": [
                {"nameZh": "坏指示剂", "nameEn": "Bad", "phMin": 10, "phMax": 2, "acidColor": "红", "baseColor": "蓝", "note": ""}
              ],
              "constants": [
                {"nameZh": "坏常数", "nameEn": "Bad", "symbol": "X", "value": "1", "unit": "u", "note": ""}
              ]
            }
            """.trimIndent(),
        )

        assertEquals(1, data.glossary.size)
        assertEquals(0, data.indicators.size)
        assertEquals(0, data.constants.size)
        assertTrue(data.rejectedRecords >= 4)
    }

    @Test
    fun bundledJsonIsValidUtf8AndHasExpectedTopLevelCollections() {
        val json = locateAsset("chemistry_reference.json").readText(Charsets.UTF_8)
        val root = JsonParser.parseString(json).asJsonObject
        listOf(
            "glossary",
            "reactions",
            "indicators",
            "constants",
            "electrochemicalSeries",
            "solubilityRules",
            "alkanes",
            "polycyclicAromatics",
            "qualitativeReactions",
        ).forEach { key ->
            assertTrue("missing $key", root.has(key))
        }
        assertTrue("JSON should contain Chinese text", json.contains("甲烷"))
    }

    private fun parseBundled() = ChemistryReferenceParser.parse(
        locateAsset("chemistry_reference.json").readText(Charsets.UTF_8),
    )

    private fun equationIsConsistent(equation: String): Boolean {
        if (equation in NON_STOICHIOMETRIC_ANNOTATED_EQUATIONS) {
            return true
        }
        return runCatching { EquationBalancer.balance(equation).getOrThrow() }.isSuccess
    }

    private fun expectedMass(formula: String): Double {
        val carbon = Regex("""C(\d*)""").find(formula)?.groupValues?.get(1)
            ?.let { if (it.isEmpty()) 1 else it.toInt() } ?: 0
        val hydrogen = Regex("""H(\d*)""").find(formula)?.groupValues?.get(1)
            ?.let { if (it.isEmpty()) 1 else it.toInt() } ?: 0
        return carbon * 12.011 + hydrogen * 1.008
    }

    private fun locateAsset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
            File("../app/src/main/assets/$name"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("Cannot locate $name from ${File(".").absolutePath}")
    }

    private companion object {
        val NON_STOICHIOMETRIC_ANNOTATED_EQUATIONS = setOf(
            "C12H22O11 + H2O -> C6H12O6(葡萄糖) + C6H12O6(果糖)",
            "C9H8O4 + H2O -> C7H6O3(水杨酸) + C2H4O2(乙酸)",
            "nC2H4 -> (C2H4)n",
            "nC3H6 -> (C3H6)n",
            "nC8H8 -> (C8H8)n",
            "nC2H3Cl -> (C2H3Cl)n",
            "nC5H8O2 -> (C5H8O2)n",
            "nC6H10O4 + nC6H16N2 -> (C12H22N2O2)n + 2nH2O",
        )
    }
}
