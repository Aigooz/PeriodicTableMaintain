package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.CompoundKind
import io.github.periodictable.maintain.data.CompoundReference
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementExtendedProperties
import io.github.periodictable.maintain.data.ElementJsonParser
import io.github.periodictable.maintain.data.ElementProperties
import io.github.periodictable.maintain.data.CompoundReferenceParser
import io.github.periodictable.maintain.data.MolarMassCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ElementDetailInsightsTest {
    private val elements = listOf(
        element(1, "H", "氢", category = ElementCategory.REACTIVE_NONMETAL),
        element(6, "C", "碳", category = ElementCategory.REACTIVE_NONMETAL),
        element(8, "O", "氧", category = ElementCategory.REACTIVE_NONMETAL),
        element(26, "Fe", "铁", category = ElementCategory.TRANSITION_METAL),
    )

    @Test
    fun relatedCompoundsUseParsedElementTokensInsteadOfRawLetterSubstrings() {
        val compounds = listOf(
            compound("water", "H2O", "水"),
            compound("organic", "CH4", "甲烷", CompoundKind.ORGANIC),
            compound("iron-oxide", "Fe2O3", "氧化铁"),
        )

        val hydrogenMatches = relatedCompoundsFor(elements[0], compounds, elements)
        val ironMatches = relatedCompoundsFor(elements[3], compounds, elements)

        assertEquals(listOf("water", "organic"), hydrogenMatches.map { it.id })
        assertEquals(listOf("iron-oxide"), ironMatches.map { it.id })
        assertFalse(hydrogenMatches.any { it.id == "iron-oxide" })
    }

    @Test
    fun relatedCompoundsSortInorganicBeforeOrganic() {
        val compounds = listOf(
            compound("organic", "CH4", "甲烷", CompoundKind.ORGANIC),
            compound("carbon-dioxide", "CO2", "二氧化碳"),
        )

        val carbonMatches = relatedCompoundsFor(elements[1], compounds, elements)

        assertEquals("carbon-dioxide", carbonMatches.first().id)
        assertTrue(carbonMatches.first().kind == CompoundKind.INORGANIC)
    }

    @Test
    fun insightUsesOnlyMissingSafeValues() {
        val iron = elements[3]
        val insight = buildElementInsight(iron, properties = null, extended = null)

        assertTrue(insight.shellSummary.contains("K:2"))
        assertEquals("价电子与常见氧化态暂无可靠数据", insight.valenceSummary)
        assertEquals("暂无可靠丰度数据", insight.abundanceSummary)
        assertEquals("暂无可靠晶体结构数据", insight.structureSummary)
    }

    @Test
    fun insightUsesActualValenceElectronsAndReviewedOxidationStates() {
        val iron = elements[3]
        val insight = buildElementInsight(
            iron,
            properties = ElementProperties(
                atomicNumber = 26,
                oxidationStates = "+2, +3",
            ),
            extended = ElementExtendedProperties(
                atomicNumber = 26,
                symbol = "Fe",
                name = "Iron",
                valenceElectrons = 8,
            ),
        )

        assertEquals("价电子 8 · 常见氧化态 +2, +3", insight.valenceSummary)
    }

    @Test
    fun insightLocalizesAbundanceUnitsInsteadOfShowingRawEnglish() {
        val carbon = elements[1]
        val insight = buildElementInsight(
            carbon,
            properties = null,
            extended = ElementExtendedProperties(
                atomicNumber = 6,
                symbol = "C",
                name = "Carbon",
                crustAbundance = "200 mg/kg",
                oceanAbundance = "28 mg/L",
                humanAbundance = "23 % by mass",
            ),
        )

        assertEquals(
            "地壳 200 mg/kg · 海洋 28 mg/L · 人体 23（质量分数）%",
            insight.abundanceSummary,
        )
        assertFalse(insight.abundanceSummary.contains("% by mass"))
    }

    @Test
    fun bundledCompoundIndexFindsRealRelatedCompoundsForIron() {
        val officialElements = ElementJsonParser.parse(
            locateAsset("elements_base.json").readText(),
        )
        val officialCompounds = CompoundReferenceParser.parse(
            locateAsset("compound_references.json").readText(),
        ).compounds
        val iron = officialElements.first { it.symbol == "Fe" }

        val matches = relatedCompoundsFor(iron, officialCompounds, officialElements)

        assertTrue(matches.any { it.formula == "Fe2O3" })
        assertTrue(matches.all { compound ->
            MolarMassCalculator.calculate(compound.formula, officialElements)
                .getOrNull()
                ?.atoms
                ?.get("Fe") != null
        })
    }

    private fun element(
        atomicNumber: Int,
        symbol: String,
        nameZh: String,
        category: ElementCategory,
    ) = Element(
        atomicNumber = atomicNumber,
        symbol = symbol,
        nameZh = nameZh,
        nameEn = symbol,
        atomicMass = when (symbol) {
            "H" -> "1.008"
            "C" -> "12.011"
            "O" -> "15.999"
            "Fe" -> "55.845"
            else -> "1"
        },
        category = category,
        period = when (symbol) {
            "H" -> 1
            "O" -> 2
            "Fe" -> 4
            else -> 2
        },
        group = when (symbol) {
            "H" -> 1
            "C" -> 14
            "O" -> 16
            "Fe" -> 8
            else -> null
        },
        block = if (symbol == "Fe") "d" else "p",
        electronConfiguration = when (symbol) {
            "H" -> "1s1"
            "C" -> "[He] 2s2 2p2"
            "O" -> "[He] 2s2 2p4"
            "Fe" -> "[Ar] 3d6 4s2"
            else -> "1s1"
        },
        description = "",
        standardState = "solid",
    )

    private fun compound(
        id: String,
        formula: String,
        nameZh: String,
        kind: CompoundKind = CompoundKind.INORGANIC,
    ) = CompoundReference(
        id = id,
        formula = formula,
        molecularFormula = "",
        formulaAliases = emptyList(),
        nameZh = nameZh,
        nameEn = id,
        aliases = emptyList(),
        kind = kind,
        tags = listOf("test"),
        phase = "gas",
        summary = "summary",
        commonUse = "use",
        safetyNote = "",
    )

    private fun locateAsset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
            File("../app/src/main/assets/$name"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("Cannot locate $name from ${File(".").absolutePath}")
    }
}
