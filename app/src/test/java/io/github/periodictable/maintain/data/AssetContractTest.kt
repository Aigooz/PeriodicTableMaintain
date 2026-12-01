package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import com.google.gson.JsonParser

class AssetContractTest {
    @Test
    fun bundledElementDatasetHasRequiredShape() {
        val array = JsonParser.parseString(locateAsset("elements_base.json").readText()).asJsonArray
        assertEquals(118, array.size())
        assertEquals(
            (1..118).toList(),
            array.map { it.asJsonObject.get("atomicNumber").asInt },
        )
        assertEquals(118, array.map { it.asJsonObject.get("symbol").asString }.distinct().size)
        array.forEachIndexed { index, element ->
            val item = element.asJsonObject
            listOf("symbol", "nameZh", "nameEn", "category", "source").forEach { key ->
                assertTrue("Element ${index + 1} missing $key", item.has(key))
            }
        }
    }

    @Test
    fun bundledIsotopesAreBoundedAndDeduplicated() {
        val array = JsonParser.parseString(locateAsset("isotopes_clean.json").readText())
            .asJsonObject
            .get("isotopes")
            .asJsonArray
        assertEquals(3385, array.size())
        val keys = mutableSetOf<String>()
        val groundByElement = mutableSetOf<Int>()
        var stableCount = 0
        val allowedUnits = setOf(
            "year", "day", "hour", "minute", "second",
            "millisecond", "microsecond", "nanosecond", "picosecond",
            "attosecond", "zeptosecond", "yoctosecond", "stable", "unknown",
        )
        val allowedQualifiers = setOf("<", ">", ">=", "~")
        array.forEach { isotope ->
            val item = isotope.asJsonObject
            val number = item.get("elementNumber").asInt
            assertTrue(number in 1..118)
            val mass = item.get("mass")?.takeUnless { it.isJsonNull }?.asDouble
            assertTrue(mass == null || mass in 0.0..400.0)
            val nucleid = item.get("nucleid").asString
            assertTrue(
                "$number:$nucleid has a noncanonical nucleid",
                nucleid.matches(Regex("""[1-9]\d*[a-z]?""")),
            )
            if (nucleid.last().isDigit()) groundByElement += number
            assertTrue(keys.add("$number:$nucleid"))
            assertTrue(item.get("stable").isJsonPrimitive)
            val stable = item.get("stable").asBoolean
            if (stable) stableCount++
            val period = item.get("period")?.takeUnless { it.isJsonNull }?.asDouble
            val unit = item.get("periodUnit")?.takeUnless { it.isJsonNull }?.asString
            val unitLabel = item.get("periodUnitLabel")?.takeUnless { it.isJsonNull }?.asString
            assertTrue("$number:$nucleid has no periodUnit", unit != null)
            assertTrue("$number:$nucleid has no periodUnitLabel", !unitLabel.isNullOrBlank())
            assertTrue("$number:$nucleid has unknown unit $unit", unit == null || unit in allowedUnits)
            assertTrue(
                "$number:$nucleid stable/unit must agree in both directions",
                (unit == "stable") == stable,
            )
            assertTrue("$number:$nucleid is stable without a validated mass", !stable || mass != null)
            assertTrue(
                "$number:$nucleid has a mass but no finite unit-compatible value",
                mass == null || (mass.isFinite() && mass > 0.0),
            )
            assertTrue(
                "$number:$nucleid cannot be stable for a radioactive element",
                !stable || (number < 84 && number !in setOf(43, 61)),
            )
            assertTrue("$number:$nucleid has period without unit label", period == null || !unitLabel.isNullOrBlank())
            assertTrue("$number:$nucleid has non-finite period", period == null || period.isFinite())
            assertTrue("$number:$nucleid has a non-positive period", period == null || period > 0.0)
            assertTrue("$number:$nucleid is missing periodQualifier", item.has("periodQualifier"))
            val qualifier = item.get("periodQualifier")
                ?.takeUnless { it.isJsonNull }
                ?.asString
            assertTrue(
                "$number:$nucleid has invalid qualifier $qualifier",
                qualifier == null || qualifier in allowedQualifiers,
            )
            assertTrue(
                "$number:$nucleid stable records must not carry a half-life",
                !stable || (period == null && qualifier == null),
            )
            assertTrue(
                "$number:$nucleid unknown half-life must not carry a value",
                unit != "unknown" || (period == null && qualifier == null),
            )
        }
        assertEquals((1..118).toSet(), groundByElement)
        assertEquals(253, stableCount)
        assertEquals(
            true,
            array.any {
                val item = it.asJsonObject
                item.get("elementNumber").asInt == 92 &&
                    item.get("nucleid").asString == "239n" &&
                    item.get("mass").isJsonNull &&
                    !item.get("stable").asBoolean
            },
        )
    }

    @Test
    fun isotopeParserSkipsMalformedRecordsWithoutDiscardingValidOnes() {
        val elements = ElementJsonParser.parse(locateAsset("elements_base.json").readText())
        val json = """
            {
              "isotopes": [
                {
                  "elementNumber": 1,
                  "symbol": "H",
                  "nucleid": "1",
                  "mass": 1.007825,
                  "period": null,
                  "periodUnit": "stable",
                  "periodUnitLabel": "稳定",
                  "stable": true,
                  "spin": "1/2+"
                },
                {
                  "elementNumber": "bad",
                  "symbol": "H",
                  "nucleid": "2"
                }
              ]
            }
        """.trimIndent()

        val parsed = ElementJsonParser.parseIsotopes(json, elements)

        assertEquals(1, parsed.rejectedRecords)
        assertEquals(1, parsed.byElement.getValue(1).size)
        assertEquals("1", parsed.byElement.getValue(1).single().nucleid)
    }

    @Test
    fun isotopeParserRejectsStableFlagWithoutStableUnitOrMass() {
        val elements = ElementJsonParser.parse(locateAsset("elements_base.json").readText())
        fun isotope(unit: String, mass: String, stable: Boolean) = """
            {
              "elementNumber": 6,
              "symbol": "C",
              "nucleid": "12",
              "mass": $mass,
              "period": null,
              "periodUnit": "$unit",
              "periodUnitLabel": "test",
              "stable": $stable,
              "spin": "0+"
            }
        """.trimIndent()

        listOf(
            isotope("unknown", "12.0", true),
            isotope("stable", "null", true),
            isotope("stable", "12.0", false),
        ).forEach { record ->
            val parsed = ElementJsonParser.parseIsotopes("""{"isotopes":[$record]}""", elements)
            assertEquals(1, parsed.rejectedRecords)
            assertTrue(parsed.byElement.isEmpty())
        }
    }

    @Test
    fun isotopeParserRejectsIdentityAndMassMismatches() {
        val elements = ElementJsonParser.parse(locateAsset("elements_base.json").readText())
        fun isotope(
            number: Int,
            symbol: String,
            nucleid: String,
            mass: String,
        ) = """
            {
              "elementNumber": $number,
              "symbol": "$symbol",
              "nucleid": "$nucleid",
              "mass": $mass,
              "period": 1.0,
              "periodUnit": "second",
              "periodUnitLabel": "秒",
              "stable": false,
              "spin": ""
            }
        """.trimIndent()

        listOf(
            isotope(1, "He", "1", "1.0"),
            isotope(1, "H", "1", "2.2"),
            isotope(1, "H", "hydrogen", "1.0"),
            isotope(1, "H", "01", "1.0"),
            isotope(0, "H", "1", "1.0"),
        ).forEach { record ->
            val parsed = ElementJsonParser.parseIsotopes("""{"isotopes":[$record]}""", elements)
            assertEquals(1, parsed.rejectedRecords)
            assertTrue(parsed.byElement.isEmpty())
        }
    }

    @Test
    fun isotopeParserRejectsMissingHalfLifeAndAcceptQualifiers() {
        val elements = ElementJsonParser.parse(locateAsset("elements_base.json").readText())
        fun isotope(unit: String, period: String, qualifier: String, mass: String = "12.0") = """
            {
              "elementNumber": 6,
              "symbol": "C",
              "nucleid": "12",
              "mass": $mass,
              "period": $period,
              "periodUnit": "$unit",
              "periodUnitLabel": "测试",
              "periodQualifier": $qualifier,
              "stable": false,
              "spin": "0+"
            }
        """.trimIndent()

        listOf(
            isotope("second", "null", "null"),
            isotope("unknown", "3.0", "\"~\""),
            isotope("second", "3.0", "\"=\""),
        ).forEach { record ->
            val parsed = ElementJsonParser.parseIsotopes("""{"isotopes":[$record]}""", elements)
            assertEquals(1, parsed.rejectedRecords)
            assertTrue(parsed.byElement.isEmpty())
        }

        val valid = ElementJsonParser.parseIsotopes(
            """{"isotopes":[${isotope("second", "3.0", "\">=\"")}]}""",
            elements,
        )
        assertEquals(0, valid.rejectedRecords)
        assertEquals(">=", valid.byElement.getValue(6).single().periodQualifier)
    }

    @Test
    fun isotopeParserRejectsDuplicateIdentityAndDisguisedScalars() {
        val elements = ElementJsonParser.parse(locateAsset("elements_base.json").readText())
        fun record(
            mass: String = "12.0",
            stable: String = "false",
            symbol: String = "\"C\"",
            number: String = "6",
        ) = """
            {
              "elementNumber": $number,
              "symbol": $symbol,
              "nucleid": "12",
              "mass": $mass,
              "period": 1.0,
              "periodUnit": "second",
              "periodUnitLabel": "秒",
              "periodQualifier": null,
              "stable": $stable,
              "spin": ""
            }
        """.trimIndent()

        val duplicate = ElementJsonParser.parseIsotopes(
            """{"isotopes":[${record()},${record()}]}""",
            elements,
        )
        assertEquals(1, duplicate.rejectedRecords)
        assertEquals(1, duplicate.byElement.getValue(6).size)

        val invalidThenValid = ElementJsonParser.parseIsotopes(
            """{"isotopes":[${record(symbol = "\"He\"")},${record()}]}""",
            elements,
        )
        assertEquals(1, invalidThenValid.rejectedRecords)
        assertEquals(1, invalidThenValid.byElement.getValue(6).size)

        listOf(
            record(mass = "\"12.0\""),
            record(stable = "\"false\""),
            record(number = "\"6\""),
            record(symbol = "6"),
            record().replace("\"period\": 1.0", "\"period\": \"1.0\""),
            record().replace("\"periodUnitLabel\": \"秒\"", "\"periodUnitLabel\": false"),
        ).forEach { malformed ->
            val parsed = ElementJsonParser.parseIsotopes(
                """{"isotopes":[$malformed]}""",
                elements,
            )
            assertEquals(1, parsed.rejectedRecords)
            assertTrue(parsed.byElement.isEmpty())
        }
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
}
