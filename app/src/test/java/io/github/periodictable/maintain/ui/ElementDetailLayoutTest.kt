package io.github.periodictable.maintain.ui

import androidx.compose.ui.geometry.Offset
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
        assertEquals(
            LatticeMotif.BODY_CENTERED_TETRAGONAL,
            latticeMotif("body-centered tetragonal (bct)"),
        )
        assertEquals(LatticeMotif.RHOMBOHEDRAL, latticeMotif("rhombohedral lattice"))
        assertEquals(LatticeMotif.HEXAGONAL_CLOSE_PACKED, latticeMotif("hexagonal close-packed (hcp)"))
        assertEquals(LatticeMotif.DIAMOND, latticeMotif("diamond cubic"))
        assertEquals(LatticeMotif.GRAPHITE, latticeMotif("graphite (standard-state allotrope)"))
        assertEquals(LatticeMotif.GENERIC, latticeMotif("cubic (source does not specify a unique prototype)"))
        assertEquals(
            LatticeMotif.GENERIC,
            latticeMotif("cubic (source-reported reference phase)"),
        )
    }

    @Test
    fun cubicLatticeSitesMatchTheRequestedPrototype() {
        assertEquals(8, cubicLatticeSites(LatticeMotif.SIMPLE_CUBIC).size)
        assertEquals(9, cubicLatticeSites(LatticeMotif.BODY_CENTERED).size)
        assertEquals(14, cubicLatticeSites(LatticeMotif.FACE_CENTERED).size)
        assertEquals(18, cubicLatticeSites(LatticeMotif.DIAMOND).size)

        val bcc = cubicLatticeSites(LatticeMotif.BODY_CENTERED)
        assertEquals(8, bcc.count { it.role == LatticeSiteRole.CORNER })
        assertEquals(1, bcc.count { it.role == LatticeSiteRole.INTERIOR })
        assertTrue(
            bcc.any {
                it.x == 0.5f &&
                    it.y == 0.5f &&
                    it.z == 0.5f &&
                    it.role == LatticeSiteRole.INTERIOR
            },
        )
    }

    @Test
    fun predictedStandardStatesStillSelectTheirPhysicalPhase() {
        assertEquals(PhaseKind.SOLID, phaseKind("Expected to be a Solid"))
        assertEquals(PhaseKind.GAS, phaseKind("Expected to be a Gas"))
        assertEquals(PhaseKind.LIQUID, phaseKind("Expected to be a Liquid"))
        assertEquals(PhaseKind.UNKNOWN, phaseKind("Unknown"))
    }

    @Test
    fun knownCrystalSystemsReceiveAccurateAxisOnlyFallbackDiagrams() {
        assertEquals(
            LatticeMotif.CUBIC_LATTICE,
            preferredLatticeMotif(
                CrystalKind.CUBIC,
                "cubic (source does not specify a unique prototype)",
            ),
        )
        assertEquals(
            LatticeMotif.HEXAGONAL_LATTICE,
            preferredLatticeMotif(
                CrystalKind.HEXAGONAL,
                "hexagonal (source-reported reference phase)",
            ),
        )
        assertEquals(
            LatticeMotif.GENERIC_TRIGONAL,
            preferredLatticeMotif(
                CrystalKind.TRIGONAL,
                "trigonal chain structure (allotrope-dependent)",
            ),
        )
        assertEquals(
            LatticeMotif.RHOMBOHEDRAL,
            preferredLatticeMotif(CrystalKind.TRIGONAL, "rhombohedral lattice"),
        )
    }

    @Test
    fun nonCubicMotifsOnlyMatchTheirOwnCrystalSystem() {
        assertTrue(
            latticeMotifCompatible(
                CrystalKind.TETRAGONAL,
                LatticeMotif.BODY_CENTERED_TETRAGONAL,
            ),
        )
        assertFalse(
            latticeMotifCompatible(
                CrystalKind.CUBIC,
                LatticeMotif.BODY_CENTERED_TETRAGONAL,
            ),
        )
        assertTrue(
            latticeMotifCompatible(
                CrystalKind.TRIGONAL,
                LatticeMotif.RHOMBOHEDRAL,
            ),
        )
    }

    @Test
    fun graphiteGeometryUsesUniqueSharedEdgesAndDeduplicatedAtoms() {
        val geometry = honeycombLayerGeometry(
            center = Offset(100f, 100f),
            radiusX = 18f,
            radiusY = 15f,
        )

        assertTrue(geometry.bonds.isNotEmpty())
        assertEquals("four joined hexagons have 19 unique bonds", 19, geometry.bonds.size)
        assertEquals(
            geometry.bonds.size,
            geometry.bonds.map { (start, end) ->
                val first = "${start.x.toInt()}:${start.y.toInt()}"
                val second = "${end.x.toInt()}:${end.y.toInt()}"
                if (first < second) "$first|$second" else "$second|$first"
            }.distinct().size,
        )
        assertEquals(
            geometry.atomCenters.size,
            geometry.atomCenters.distinctBy { it.x.toInt() to it.y.toInt() }.size,
        )
    }

    @Test
    fun graphiteUpperLayerUsesTheABSublatticeOffset() {
        val offset = graphiteAbLayerOffset(radiusX = 18f, radiusY = 15f)

        assertEquals(18.0 * kotlin.math.sqrt(3.0) / 2.0, offset.x.toDouble(), 0.001)
        assertEquals(7.5f, offset.y, 0.001f)
    }

    @Test
    fun diamondBasisHasFourTetrahedralBondsForEveryInteriorAtom() {
        val sites = cubicLatticeSites(LatticeMotif.DIAMOND)
        val bonds = diamondTetrahedralBondIndices(sites)
        val interiorIndices = sites.indices.filter {
            sites[it].role == LatticeSiteRole.INTERIOR
        }

        assertEquals(4, interiorIndices.size)
        assertEquals(16, bonds.size)
        interiorIndices.forEach { interior ->
            assertEquals(4, bonds.count { (start, end) -> start == interior || end == interior })
        }
    }

    @Test
    fun electronOrbitRadiusKeepsElectronsOutsideTheNucleusAndOnTheirShells() {
        val center = Offset(50f, 50f)
        val inner = 30f
        val outer = 150f
        val shellCount = 7

        val radii = (0 until shellCount).map {
            electronOrbitRadius(it, shellCount, inner, outer)
        }
        assertEquals(inner, radii.first(), 0.001f)
        assertEquals(outer, radii.last(), 0.001f)
        assertTrue(radii.all { it > 22f })
        assertTrue(radii.zipWithNext().all { (left, right) -> right > left })

        val point = orbitPoint(center, radii[3], Math.toRadians(137.0))
        val distance = kotlin.math.hypot(
            (point.x - center.x).toDouble(),
            (point.y - center.y).toDouble(),
        )
        assertEquals(radii[3].toDouble(), distance, 0.001)
    }
}
