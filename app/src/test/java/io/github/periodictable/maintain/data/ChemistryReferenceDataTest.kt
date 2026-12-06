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
        assertEquals(150, data.glossary.size)
        assertEquals(112, data.reactions.size)
        assertEquals(15, data.indicators.size)
        assertEquals(22, data.constants.size)
        assertEquals(45, data.electrochemicalSeries.size)
        assertEquals(14, data.alkanes.size)
        assertEquals(18, data.polycyclicAromatics.size)
        assertEquals(35, data.qualitativeReactions.size)
        assertEquals(
            data.solubilityRules.cations.size * data.solubilityRules.anions.size,
            data.solubilityRules.cells.size,
        )
        assertTrue(data.solubilityRules.isComplete)
        assertEquals(586, data.primaryEntryCount)
        assertEquals(
            mapOf(
                GlossaryDomain.ATOM_MOLECULE to 31,
                GlossaryDomain.CHEMICAL_BOND to 20,
                GlossaryDomain.THERMODYNAMICS to 30,
                GlossaryDomain.ELECTROCHEMISTRY to 15,
                GlossaryDomain.ORGANIC to 21,
                GlossaryDomain.ANALYTICAL to 17,
                GlossaryDomain.ACID_BASE to 16,
            ),
            data.glossary.groupingBy { it.domain }.eachCount(),
        )
    }

    @Test
    fun glossaryScreensCoverTheSameBundledTermsAndAllCategories() {
        val jsonGlossary = parseBundled().glossary
        val sourceGlossary = ChemicalGlossary.entries

        GlossaryDomain.entries.forEach { domain ->
            assertTrue("$domain coverage", jsonGlossary.any { it.domain == domain })
        }
        ChemicalGlossaryCategory.entries.forEach { category ->
            assertTrue("$category coverage", sourceGlossary.any { it.category == category })
        }
        assertEquals(7, GlossaryDomain.entries.size)
        assertEquals(16, ChemicalGlossaryCategory.entries.size)
        assertEquals(150, jsonGlossary.size)
        assertEquals(368, sourceGlossary.size)
        assertEquals(sourceGlossary.size, sourceGlossary.map { it.id }.distinct().size)

        val sourceSearchTerms = sourceGlossary.flatMap { entry ->
            buildList {
                add(entry.chineseName)
                add(entry.englishName)
                addAll(entry.aliases)
            }
        }.map(::normalizeGlossarySearchText).toSet()
        jsonGlossary.forEach { entry ->
            assertTrue(
                "${entry.termZh}/${entry.termEn} is missing from ChemicalGlossary",
                normalizeGlossarySearchText(entry.termZh) in sourceSearchTerms ||
                    normalizeGlossarySearchText(entry.termEn) in sourceSearchTerms,
            )
        }
        assertTrue(jsonGlossary.all { it.definition.length >= 8 })
        assertTrue(sourceGlossary.all { it.definition.length >= 8 })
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
    fun chlorineThiosulfateReactionHasBalancedStoichiometry() {
        val reaction = parseBundled().reactions.single {
            it.id == "redox-thiosulfate-chlorine"
        }

        assertEquals(
            "4Cl2 + S2O3^2- + 5H2O -> 8Cl^- + 2SO4^2- + 10H+",
            reaction.equation,
        )
        assertEquals(ReactionCategory.REDOX, reaction.category)
        val balanced = EquationBalancer.balance(reaction.equation).getOrThrow()
        assertEquals(
            listOf(4, 1, 5, 8, 2, 10),
            balanced.reactantCoefficients + balanced.productCoefficients,
        )
    }

    @Test
    fun explicitProductCoefficientsAreNormalizedDuringBalancing() {
        val balanced = EquationBalancer.balance(
            "Cl2 + S2O3^2- + H2O -> 2Cl^- + SO4^2- + 2H+",
        ).getOrThrow()

        assertEquals(
            listOf(4, 1, 5, 8, 2, 10),
            balanced.reactantCoefficients + balanced.productCoefficients,
        )
        assertEquals(
            "4Cl2 + S2O3^2- + 5H2O → 8Cl^- + 2SO4^2- + 10H^+",
            balanced.text,
        )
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
            indicator.colorStops.forEach { stop ->
                assertTrue("${indicator.nameZh} stop pH", stop.ph in 0.0..14.0)
                assertTrue("${indicator.nameZh} stop color", stop.color.isNotBlank())
            }
            indicator.colorStops.zipWithNext().forEach { (left, right) ->
                assertTrue("${indicator.nameZh} stops must be ordered", left.ph < right.ph)
            }
        }
        val universal = data.indicators.single { it.nameEn == "Universal indicator" }
        assertEquals(5, universal.colorStops.size)
        assertTrue(universal.colorStops.first().ph < universal.colorStops.last().ph)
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
        val data = parseBundled()
        val series = data.electrochemicalSeries

        assertEquals(series.size, series.map { it.id }.distinct().size)
        series.zipWithNext().forEach { (higher, lower) ->
            assertTrue(
                "${higher.id} (${higher.eStandardV}) should not be below ${lower.id} (${lower.eStandardV})",
                higher.eStandardV >= lower.eStandardV,
            )
        }
        assertTrue(series.any { it.id == "h-plus-h2" && it.eStandardV == 0.0 })
        assertEquals(
            listOf("K", "Ca", "Na", "Mg", "Al", "Zn", "Fe", "Sn", "Pb", "H", "Cu", "Hg", "Ag", "Pt", "Au"),
            data.metalActivitySeries.order.map { it.symbol },
        )
        assertTrue(data.metalActivitySeries.title.isNotBlank())
        assertTrue(data.metalActivitySeries.note.contains("不等同"))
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
        assertEquals(SolubilityMark.S, table.result("Li+", "CO3^2-"))
        assertEquals(SolubilityMark.I, table.result("Li+", "PO4^3-"))
        assertEquals(SolubilityMark.NONE, table.result("Li+", "S^2-"))
        assertNotNull(table.cell("H+", "Cl-"))
        assertEquals(SolubilityMark.NONE, table.result("H+", "OH-"))
        assertEquals(160, table.cells.size)
        assertEquals(155, table.cells.count { it.result != SolubilityMark.NONE })
        assertEquals(5, table.cells.count { it.result == SolubilityMark.NONE })
        assertEquals(
            table.cells.size,
            table.cells.map { it.cation to it.anion }.distinct().size,
        )
        assertEquals(
            table.cations.size * table.anions.size,
            table.cells.size,
        )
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
        assertTrue(alkanes.none { it.nameEn == "2-Methylpropane" })
        assertTrue(alkanes.none { it.nameEn == "2-Methylbutane" })
        assertTrue(alkanes.none { it.nameEn == "2,2-Dimethylpropane" })
        assertTrue(alkanes.single { it.nameEn == "Isobutane" }.synonyms.contains("2-methylpropane"))
        assertTrue(alkanes.single { it.nameEn == "Isopentane" }.synonyms.contains("2-methylbutane"))
        assertTrue(alkanes.single { it.nameEn == "Neopentane" }.synonyms.contains("2,2-dimethylpropane"))
    }

    @Test
    fun polycyclicAromaticsCoverTheOriginalSourceSet() {
        val names = parseBundled().polycyclicAromatics
            .map { normalizePahName(it.nameEn) }
            .toSet()
        val sourceNames = setOf(
            "Naphthalene",
            "Acenaphthene",
            "Fluorene",
            "Phenanthrene",
            "Anthracene",
            "Fluoranthene",
            "Pyrene",
            "Benzo(α)anthracene",
            "Chrysene",
            "Benzo(b)Fluoranthene",
            "Benzo(k)Fluoranthene",
            "Dibenzo(a,h)anthracene",
            "Benzo(ghi)perylene",
            "Indeno(1,2,3-cd)pyrene",
        ).map { normalizePahName(it) }.toSet()

        assertTrue(names.containsAll(sourceNames))
    }

    @Test
    fun stableIdentifiersAreUniqueAcrossCollections() {
        val data = parseBundled()

        assertEquals(data.glossary.size, data.glossary.map { it.termZh }.distinct().size)
        assertEquals(data.glossary.size, data.glossary.map { it.termEn.lowercase() }.distinct().size)
        assertEquals(data.reactions.size, data.reactions.map { it.id }.distinct().size)
        assertEquals(data.indicators.size, data.indicators.map { it.nameZh }.distinct().size)
        assertEquals(data.indicators.size, data.indicators.map { it.nameEn.lowercase() }.distinct().size)
        assertEquals(
            data.constants.size,
            data.constants.map { it.symbol to it.nameEn.lowercase() }.distinct().size,
        )
        assertEquals(data.constants.size, data.constants.map { it.nameEn.lowercase() }.distinct().size)
        assertEquals(
            data.electrochemicalSeries.size,
            data.electrochemicalSeries.map { it.id }.distinct().size,
        )
        assertEquals(
            data.solubilityRules.cells.size,
            data.solubilityRules.cells.map { it.cation to it.anion }.distinct().size,
        )
        assertEquals(data.alkanes.size, data.alkanes.map { it.nameEn.lowercase() }.distinct().size)
        assertEquals(
            data.polycyclicAromatics.size,
            data.polycyclicAromatics.map { it.nameEn.lowercase() }.distinct().size,
        )
        assertEquals(
            data.qualitativeReactions.size,
            data.qualitativeReactions.map { it.id }.distinct().size,
        )
        assertEquals(
            data.metalActivitySeries.order.size,
            data.metalActivitySeries.order.map { it.symbol }.distinct().size,
        )
    }

    @Test
    fun qualitativeReactionsHaveRequiredFieldsAndUniqueIds() {
        val reactions = parseBundled().qualitativeReactions
        val allowedTargetTypes = setOf("离子", "分子", "气体", "元素")

        assertEquals(reactions.size, reactions.map { it.id }.distinct().size)
        assertEquals(allowedTargetTypes, reactions.map { it.targetType }.toSet())
        reactions.forEach { reaction ->
            assertTrue("${reaction.id}: target", reaction.target.isNotBlank())
            assertTrue("${reaction.id}: target type", reaction.targetType in allowedTargetTypes)
            assertTrue("${reaction.id}: reagent", reaction.reagent.isNotBlank())
            assertTrue("${reaction.id}: observation", reaction.observation.isNotBlank())
            assertTrue("${reaction.id}: note", reaction.note.isNotBlank())
            if (reaction.equation.isNotBlank()) {
                assertTrue(
                    "${reaction.id}: equation arrow",
                    reaction.equation.contains("->") ||
                        reaction.equation.contains("→") ||
                        reaction.equation.contains("⇌"),
                )
                assertTrue(
                    "${reaction.id}: equation should balance",
                    equationIsConsistent(reaction.equation),
                )
            }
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
            "metalActivitySeries",
        ).forEach { key ->
            assertTrue("missing $key", root.has(key))
        }
        assertTrue(root.getAsJsonObject("solubilityRules").has("cells"))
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

    private fun normalizePahName(name: String): String =
        name.replace('(', '[').replace(')', ']').replace('α', 'a').lowercase()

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
