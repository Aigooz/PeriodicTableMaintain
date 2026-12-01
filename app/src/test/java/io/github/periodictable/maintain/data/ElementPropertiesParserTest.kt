package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ElementPropertiesParserTest {
    @Test
    fun bundledPropertiesHaveCompleteIdentityAndResolvableSources() {
        val data = ElementPropertiesParser.parse(locateAsset("elements_properties.json").readText())

        assertEquals((1..118).toSet(), data.byElement.keys)
        assertEquals(9, data.sources.size)
        data.byElement.values.forEach { properties ->
            assertTrue(
                "Element ${properties.atomicNumber} references an unknown source",
                data.sources.keys.containsAll(properties.sourceIds),
            )
        }
    }

    @Test
    fun bundledPropertiesExposeStructuredFieldsUsedByDetails() {
        val data = ElementPropertiesParser.parse(locateAsset("elements_properties.json").readText())

        val iron = data.byElement.getValue(26)
        assertEquals("cubic", iron.crystalSystem)
        assertEquals("Im-3m (No. 229)", iron.spaceGroup)
        assertEquals(229, iron.spaceGroupNumber)
        assertEquals(287.0, iron.latticeParameterPm ?: Double.NaN, 0.01)
        assertEquals(4.0, iron.groundStateMagneticMomentBm ?: Double.NaN, 0.01)
        assertEquals("13.8 kJ/mol", iron.fusionHeat)
        assertEquals("340 kJ/mol", iron.vaporizationHeat)
        assertEquals("0.449 J/(g K)", iron.specificHeat)
        assertEquals("1.18e-05 1/K", iron.thermalExpansion)
        assertTrue(iron.predictionFlags.isEmpty())

        val hydrogen = data.byElement.getValue(1)
        assertEquals("hexagonal", hydrogen.crystalSystem)
        assertEquals("P63/mmc (No. 194)", hydrogen.spaceGroup)
        assertEquals(194, hydrogen.spaceGroupNumber)
        assertEquals(375.0, hydrogen.latticeParameterPm ?: Double.NaN, 0.01)
        assertEquals("a = 375 pm", hydrogen.latticeParameters)
        assertTrue(hydrogen.structureNote.contains("low-temperature solid-phase reference"))

        val mercury = data.byElement.getValue(80)
        assertEquals("Liquid", mercury.standardState)
        assertEquals("trigonal", mercury.crystalSystem)
        assertEquals("R-3m (No. 166)", mercury.spaceGroup)
        assertEquals(299.0, mercury.latticeParameterPm ?: Double.NaN, 0.01)
        assertTrue(mercury.structureNote.contains("low-temperature solid-phase reference"))

        val oganesson = data.byElement.getValue(118)
        assertEquals("Expected to be a Gas", oganesson.standardState)
        assertTrue("standardState" in oganesson.predictionFlags)
        assertTrue("oxidationStates" in oganesson.predictionFlags)
    }

    @Test
    fun parserRejectsUnsupportedPropertyShapesWithoutDroppingTheDataset() {
        val parsed = ElementPropertiesParser.parse(
            """
            {
              "metadata": {
                "sources": [{
                  "id": "source",
                  "title": "Source",
                  "url": "https://example.test",
                  "license": "test"
                }]
              },
              "elements": [{
                "atomicNumber": 1,
                "spaceGroup": "P1 (No. 1)",
                "latticeParameterPm": "not-a-number",
                "predictionFlags": ["standardState"],
                "sourceIds": ["source"]
              }]
            }
            """.trimIndent(),
        )

        assertTrue(parsed.byElement.isEmpty())
        assertEquals(1, parsed.sources.size)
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
