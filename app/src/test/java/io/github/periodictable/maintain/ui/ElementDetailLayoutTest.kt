package io.github.periodictable.maintain.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElementDetailLayoutTest {
    @Test
    fun predictionFlagsUseReadableChineseLabels() {
        assertEquals("标准状态", predictionFieldLabel("standardState"))
        assertEquals("氧化态", predictionFieldLabel("oxidationStates"))
        assertEquals("customField", predictionFieldLabel("customField"))
    }

    @Test
    fun switchesToStackedInfoRowsAboveTheLargeTextThreshold() {
        assertFalse(usesLargeTextLayout(1.0f))
        assertFalse(usesLargeTextLayout(1.3f))
        assertTrue(usesLargeTextLayout(1.31f))
        assertTrue(usesLargeTextLayout(2.0f))
        assertTrue(isDenseTableLayout(1.0f, usesFitToWidth = true))
        assertFalse(isDenseTableLayout(1.0f, usesFitToWidth = false))
        assertFalse(isDenseTableLayout(2.0f, usesFitToWidth = true))
    }

    @Test
    fun temperatureConversionKeepsAllThreeScales() {
        assertEquals(
            "20.28 K · -252.87 °C · -423.17 °F",
            temperatureWithCelsius("20.28 K"),
        )
        assertEquals("20 °C", temperatureWithCelsius("20 °C"))
        assertEquals(
            "1043 K · 769.85 °C · 1417.73 °F",
            kelvinWithCelsius(1043.0),
        )
        assertEquals("1.293 MPa", pressureText(1_293_000.0))
        assertEquals("101.325 kPa", pressureText(101_325.0))
    }

    @Test
    fun representativeNeutronCountHandlesStandardAndIntervalWeights() {
        assertEquals(0, representativeNeutronCount("1.00784", 1))
        assertEquals(0, representativeNeutronCount("[1.00784, 1.00811]", 1))
        assertEquals(30, representativeNeutronCount("55.845", 26))
        assertEquals(null, representativeNeutronCount("", 26))
    }

    @Test
    fun crystalStructureSelectsTheMostSpecificLatticeMotif() {
        assertEquals(LatticeMotif.FACE_CENTERED, latticeMotif("face-centered cubic (fcc)"))
        assertEquals(LatticeMotif.BODY_CENTERED, latticeMotif("body-centered cubic (bcc)"))
        assertEquals(LatticeMotif.HEXAGONAL_CLOSE_PACKED, latticeMotif("hexagonal close-packed (hcp)"))
        assertEquals(LatticeMotif.DIAMOND, latticeMotif("diamond cubic"))
        assertEquals(LatticeMotif.GRAPHITE, latticeMotif("graphite (standard-state allotrope)"))
        assertEquals(LatticeMotif.GENERIC, latticeMotif("cubic (source does not specify a unique prototype)"))
    }
}
