package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ElementExtendedPropertiesTest {
    @Test
    fun bundledDatasetContainsEveryElementAndExpectedCoverage() {
        val data = ElementExtendedPropertiesParser.parse(locateAsset().readText())

        assertEquals(118, data.byElement.size)
        assertEquals((1..118).toSet(), data.byElement.keys)
        assertEquals(98, data.byElement.values.count { it.emissionLinesNm.isNotEmpty() })
        assertEquals(107, data.byElement.values.count { it.valenceElectrons != null })
        assertEquals(118, data.byElement.values.count { it.pubchemCid != null })
        assertEquals(98, data.byElement.values.count { it.neutronCrossSectionBarns != null })
        assertEquals(117, data.byElement.values.count { it.crustAbundance.isNotBlank() })
        assertEquals(110, data.byElement.values.count { it.oceanAbundance.isNotBlank() })
        assertEquals(107, data.byElement.values.count { it.meteoriteAbundance.isNotBlank() })
        assertEquals(75, data.byElement.values.count { it.humanAbundance.isNotBlank() })
        assertEquals(118, data.byElement.values.count { it.casNumber.isNotBlank() })
        assertEquals(86, data.byElement.values.count { it.appearance.isNotBlank() })
        assertEquals(80, data.byElement.values.count { it.electricalConductivity != null })
        assertEquals(65, data.byElement.values.count { it.magneticOrdering.isNotBlank() })
        assertEquals(64, data.byElement.values.count { it.dotHazardClass.isNotBlank() })
        assertEquals(118, data.byElement.values.count { it.discoverer.isNotBlank() })
    }

    @Test
    fun representativeElementsRetainTheirDistinctProperties() {
        val data = ElementExtendedPropertiesParser.parse(locateAsset().readText())
        val iron = data.byElement.getValue(26)
        assertEquals(3, iron.valenceElectrons)
        assertEquals(4.0, iron.mohsHardness!!, 0.0)
        assertEquals(211.0, iron.youngModulusGpa!!, 0.0)
        assertEquals(23925, iron.pubchemCid)
        assertEquals("NO4565500", iron.rtecs)
        assertEquals(2.56, iron.neutronCrossSectionBarns!!, 0.0)
        assertEquals(listOf("Ferrum"), iron.alternativeNames)
        assertEquals("7439-89-6", iron.casNumber)
        assertEquals("lustrous metallic with a grayish tinge", iron.appearance)
        assertEquals(1043.0, iron.curiePoint!!, 0.0)
        assertEquals("22 % by mass", iron.meteoriteAbundance)
        assertEquals("0.006 % by mass", iron.humanAbundance)
        assertEquals("Known to the ancients.", iron.discoverer)
        assertTrue(iron.emissionLinesNm.size > 5)

        val oganesson = data.byElement.getValue(118)
        assertTrue(oganesson.radioactive)
        assertEquals("5 milliseconds", oganesson.halfLife)
        assertNull(oganesson.emissionLinesNm.firstOrNull())
        assertNull(oganesson.valenceElectrons)
    }

    @Test
    fun malformedRecordsAreSkippedWithoutDiscardingValidRecords() {
        val data = ElementExtendedPropertiesParser.parse(
            """
            {
              "elements": [
                {
                  "atomicNumber": 1,
                  "symbol": "H",
                  "name": "Hydrogen",
                  "emissionLinesNm": [656.279],
                  "emissionSpectrumSource": "NIST",
                  "emissionSpectrumNote": "observed",
                  "valenceElectrons": 1,
                  "magneticSusceptibilityVolume": null,
                  "magneticSusceptibilityMass": null,
                  "magneticSusceptibilityMolar": null,
                  "liquidDensity": null,
                  "molarVolume": "0.01121 m^3/mol",
                  "refractiveIndex": 1.000132,
                  "mohsHardness": null,
                  "brinellHardnessMpa": null,
                  "vickersHardnessMpa": null,
                  "bulkModulusGpa": null,
                  "youngModulusGpa": null,
                  "shearModulusGpa": null,
                  "poissonRatio": null,
                  "speedOfSoundMs": 1270.0,
                  "costPer100g": "0.139 USD/100 g",
                  "pricePerKgUsd": 1.39,
                  "pubchemCid": 783,
                  "rtecs": "MW8900000",
                  "nfpaHealth": 3,
                  "nfpaFlammability": 4,
                  "nfpaInstability": 0,
                  "nfpaSpecial": "W",
                  "neutronCrossSectionBarns": 0.332,
                  "halfLife": null,
                  "halfLifeSeconds": null,
                  "radioactive": false,
                  "universeAbundance": "75 % by mass",
                  "solarAbundance": "75 % by mass",
                  "crustAbundance": "1400 mg/kg",
                  "oceanAbundance": "108000 mg/L",
                  "meteoriteAbundance": "2.4 % by mass",
                  "humanAbundance": "10 % by mass",
                  "predictionFlags": [],
                  "sourceIds": ["nist-asd"]
                },
                {
                  "atomicNumber": 2,
                  "symbol": "He",
                  "name": "Helium",
                  "emissionLinesNm": [900.0],
                  "radioactive": false
                }
              ]
            }
            """.trimIndent(),
        )

        assertEquals(setOf(1), data.byElement.keys)
        assertEquals(783, data.byElement.getValue(1).pubchemCid)
        assertEquals("W", data.byElement.getValue(1).nfpaSpecial)
    }

    private fun locateAsset(): File {
        val candidates = listOf(
            File("src/main/assets/elements_extended_properties.json"),
            File("app/src/main/assets/elements_extended_properties.json"),
            File("../app/src/main/assets/elements_extended_properties.json"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("Cannot locate extended properties from ${File(".").absolutePath}")
    }
}
