package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CompoundReferenceTest {
    @Test
    fun bundledCompoundIndexIsCompleteAndUnique() {
        val data = CompoundReferenceParser.parse(locateAsset("compound_references.json").readText())

        assertEquals(0, data.rejectedRecords)
        assertTrue(data.rejections.isEmpty())
        assertTrue(
            "expected a large offline compound library, found ${data.compounds.size}",
            data.compounds.size >= 1200,
        )
        assertTrue(
            "expected broad inorganic coverage",
            data.compounds.count { it.kind == CompoundKind.INORGANIC } >= 900,
        )
        assertTrue(
            "expected broad organic coverage",
            data.compounds.count { it.kind == CompoundKind.ORGANIC } >= 200,
        )
        assertEquals(data.compounds.size, data.compounds.map { it.id }.distinct().size)
    }

    @Test
    fun everyBundledFormulaCanBeUsedByTheMolarMassCalculator() {
        val elements = bundledElements()
        val data = CompoundReferenceParser.parse(locateAsset("compound_references.json").readText())

        data.compounds.forEach { compound ->
            listOf(compound.formula, compound.molecularFormula)
                .filter { it.isNotBlank() }
                .plus(compound.formulaAliases)
                .forEach { formula ->
                    val result = MolarMassCalculator.calculate(formula, elements)
                    assertTrue(
                        "${compound.id} has an unparseable formula: $formula (${result.exceptionOrNull()?.message})",
                        result.isSuccess,
                    )
                }
        }
    }

    @Test
    fun searchSupportsFormulaSubscriptChineseEnglishAndAliasQueries() {
        val compounds = CompoundReferenceParser
            .parse(locateAsset("compound_references.json").readText())
            .compounds

        assertEquals("water", filter(compounds, "H2O").first().id)
        assertEquals("water", filter(compounds, "H₂O").first().id)
        assertEquals("ethanol", filter(compounds, "乙醇").first().id)
        assertEquals("ethanol", filter(compounds, "ethanol").first().id)
        assertEquals("ethanol", filter(compounds, "C2H5OH").first().id)
        assertEquals("ethanol", filter(compounds, "C2H6O").first().id)
        assertEquals("hydrogen-peroxide", filter(compounds, "双氧水").first().id)
        assertEquals("copper-ii-sulfate-pentahydrate", filter(compounds, "CuSO4·5H2O").first().id)
        assertEquals("copper-ii-sulfate-pentahydrate", filter(compounds, "CuSO4.5H2O").first().id)
        assertEquals("copper-ii-sulfate-pentahydrate", filter(compounds, "CuSO45H2O").first().id)
        assertEquals("copper-ii-sulfate-pentahydrate", filter(compounds, "CuSO₄·5H₂O").first().id)
        assertEquals("copper-ii-sulfate-pentahydrate", filter(compounds, "ＣｕＳＯ₄．５Ｈ₂Ｏ").first().id)
        assertEquals("copper-ii-sulfate-pentahydrate", filter(compounds, "cuso₄ ⋅ 5h₂o").first().id)
        assertTrue(filter(compounds, "C₆H₁₂O₆").any { it.id == "glucose" })
        assertTrue(filter(compounds, "C₆H₁₂O₆").any { it.id == "fructose" })
    }

    @Test
    fun kindFilterOnlyReturnsTheRequestedCategory() {
        val compounds = CompoundReferenceParser
            .parse(locateAsset("compound_references.json").readText())
            .compounds

        val organic = CompoundReferenceSearch.filter(compounds, "C", CompoundKind.ORGANIC)
        val inorganic = CompoundReferenceSearch.filter(compounds, "C", CompoundKind.INORGANIC)

        assertTrue(organic.isNotEmpty())
        assertTrue(inorganic.isNotEmpty())
        assertTrue(organic.all { it.kind == CompoundKind.ORGANIC })
        assertTrue(inorganic.all { it.kind == CompoundKind.INORGANIC })
    }

    @Test
    fun malformedDuplicateUnknownAndInvalidRecordsAreRejected() {
        val valid = compoundJson(id = "valid", formula = "H2O", kind = "INORGANIC")
        val duplicate = compoundJson(id = "valid", formula = "H2O2", kind = "INORGANIC")
        val unknownKind = compoundJson(id = "unknown-kind", formula = "NaCl", kind = "ORGANOMETALLIC")
        val invalidFormula = compoundJson(id = "invalid-formula", formula = "H₂O", kind = "INORGANIC")
        val invalidMolecularFormula = compoundJson(
            id = "invalid-molecular-formula",
            formula = "H2O",
            kind = "INORGANIC",
            molecularFormula = "H2O.",
        )
        val invalidFormulaAliases = compoundJson(
            id = "invalid-formula-aliases",
            formula = "H2O",
            kind = "INORGANIC",
            formulaAliases = listOf("c2h6o"),
        )
        val data = CompoundReferenceParser.parse(
            """{"compounds":[$valid,$duplicate,$unknownKind,$invalidFormula,$invalidMolecularFormula,$invalidFormulaAliases]}""",
        )

        assertEquals(1, data.compounds.size)
        assertEquals("valid", data.compounds.single().id)
        assertEquals(5, data.rejectedRecords)
        assertEquals(data.rejectedRecords, data.rejections.size)
        assertTrue(data.rejections.any { "duplicate" in it.reason })
        assertTrue(data.rejections.any { "unknown compound kind" in it.reason })
        assertTrue(data.rejections.any { "formula" in it.reason })
        assertTrue(data.rejections.any { "molecularFormula" in it.reason })
        assertTrue(data.rejections.any { "formulaAliases" in it.reason })
    }

    @Test
    fun malformedJsonFailsInsteadOfBeingSilentlyIgnored() {
        assertThrows(Exception::class.java) {
            CompoundReferenceParser.parse("""{"compounds":[""")
        }
    }

    @Test
    fun malformedRootAndCompoundsObjectFailExplicitly() {
        assertThrows(IllegalArgumentException::class.java) {
            CompoundReferenceParser.parse("{}")
        }
        assertThrows(IllegalArgumentException::class.java) {
            CompoundReferenceParser.parse("""{"compounds":{}}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            CompoundReferenceParser.parse("[]")
        }
    }

    @Test
    fun malformedRecordsAreSkippedWithDiagnostics() {
        val valid = compoundJson(id = "valid")
        val data = CompoundReferenceParser.parse(
            """{"compounds":[$valid,42,{"id":"missing-formula"}]}""",
        )

        assertEquals(1, data.compounds.size)
        assertEquals(2, data.rejectedRecords)
        assertEquals(data.rejectedRecords, data.rejections.size)
        assertTrue(data.rejections.any { "record must be an object" in it.reason })
        assertTrue(data.rejections.any { "formula" in it.reason })
    }

    @Test
    fun rejectedRecordDoesNotReserveItsIdForALaterValidRecord() {
        val invalid = compoundJson(id = "shared", formula = "H₂O", kind = "INORGANIC")
        val valid = compoundJson(id = "shared", formula = "H2O", kind = "INORGANIC")
        val data = CompoundReferenceParser.parse("""{"compounds":[$invalid,$valid]}""")

        assertEquals(1, data.compounds.size)
        assertEquals("shared", data.compounds.single().id)
        assertEquals(1, data.rejectedRecords)
    }

    @Test
    fun unicodeFormulaDisplayKeepsSymbolsAndSubscriptsDigits() {
        assertEquals("CuSO₄·5H₂O", CompoundReferenceSearch.displayFormula("CuSO4·5H2O"))
    }

    private fun filter(compounds: List<CompoundReference>, query: String) =
        CompoundReferenceSearch.filter(compounds, query, kind = null)

    private fun compoundJson(
        id: String = "record",
        formula: String = "H2O",
        kind: String = "INORGANIC",
        molecularFormula: String = "",
        formulaAliases: List<String> = emptyList(),
        aliases: List<String> = emptyList(),
    ) = """
        {
          "id": "$id",
          "formula": "$formula",
          "molecularFormula": "$molecularFormula",
          "formulaAliases": ${formulaAliases.toJsonArray()},
          "nameZh": "测试物质",
          "nameEn": "Test compound",
          "aliases": ${aliases.toJsonArray()},
          "kind": "$kind",
          "tags": ["测试"],
          "phase": "未知",
          "summary": "测试记录。",
          "commonUse": "测试。",
          "safetyNote": ""
        }
    """.trimIndent()

    private fun List<String>.toJsonArray(): String =
        joinToString(prefix = "[", postfix = "]") { "\"$it\"" }

    private fun bundledElements(): List<Element> =
        ElementJsonParser.parse(locateAsset("elements_base.json").readText())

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
