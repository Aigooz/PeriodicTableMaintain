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
    fun hexagonalClosePackedCellFitsEveryAtomInsideSafePadding() {
        val width = 320f
        val height = 190f
        val padding = 16f
        val geometry = hexagonalClosePackedCellGeometry(width, height, padding)

        assertTrue(
            geometry.atomCenters.all { point ->
                point.x in padding..(width - padding) &&
                    point.y in padding..(height - padding)
            },
        )
        assertEquals(17, geometry.atomCenters.size)
    }

    @Test
    fun graphiteLayersFitEveryAtomAndBondEndpointInsideSafePadding() {
        val width = 320f
        val height = 190f
        val padding = 16f
        val radiusX = 1f
        val radiusY = 0.84f
        val lower = honeycombLayerGeometry(Offset.Zero, radiusX, radiusY)
        val upperCenter = graphiteAbLayerOffset(radiusX, radiusY)
        val upper = honeycombLayerGeometry(upperCenter, radiusX, radiusY)
        val fitted = fitGraphiteLayers(lower, upper, width, height, padding)
        val allPoints = fitted.lower.atomCenters + fitted.upper.atomCenters +
            fitted.lower.bonds.flatMap { (start, end) -> listOf(start, end) } +
            fitted.upper.bonds.flatMap { (start, end) -> listOf(start, end) }

        assertTrue(
            allPoints.all { point ->
                point.x.isFinite() &&
                    point.y.isFinite() &&
                    point.x >= padding - 0.01f &&
                    point.x <= width - padding + 0.01f &&
                    point.y >= padding - 0.01f &&
                    point.y <= height - padding + 0.01f
            },
        )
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
    fun projectedCellGeometryFitsEveryVertexInsideTheDiagramBounds() {
        val width = 320f
        val height = 112f
        val padding = 12f
        val motifs = listOf(
            LatticeMotif.CUBIC_LATTICE,
            LatticeMotif.SIMPLE_CUBIC,
            LatticeMotif.BODY_CENTERED,
            LatticeMotif.FACE_CENTERED,
            LatticeMotif.DIAMOND,
            LatticeMotif.BODY_CENTERED_TETRAGONAL,
            LatticeMotif.GENERIC_TETRAGONAL,
            LatticeMotif.GENERIC_ORTHORHOMBIC,
            LatticeMotif.RHOMBOHEDRAL,
            LatticeMotif.GENERIC_MONOCLINIC,
            LatticeMotif.GENERIC_TRICLINIC,
        )

        motifs.forEach { motif ->
            val geometry = projectedCellGeometry(motif, width, height, padding)
            assertEquals("$motif should have eight cell vertices", 8, geometry.vertices.size)
            assertTrue(
                "$motif vertices must stay inside the canvas",
                geometry.vertices.all { point ->
                    point.x >= padding - 0.01f &&
                        point.x <= width - padding + 0.01f &&
                        point.y >= padding - 0.01f &&
                        point.y <= height - padding + 0.01f
                },
            )
            val interiorSamples = buildList {
                for (x in 0..1) {
                    for (y in 0..1) {
                        for (z in 0..1) {
                            add(geometry.pointAt(x.toFloat(), y.toFloat(), z.toFloat()))
                        }
                    }
                }
            }
            assertTrue(
                "$motif interpolation must remain inside the same bounds",
                interiorSamples.all { point ->
                    point.x >= padding - 0.01f &&
                        point.x <= width - padding + 0.01f &&
                        point.y >= padding - 0.01f &&
                        point.y <= height - padding + 0.01f
                },
            )
            val sitePoints = cubicLatticeSites(motif).map { site ->
                geometry.pointAt(site.x, site.y, site.z)
            }
            assertTrue(
                "$motif atomic sites must stay inside the same bounds",
                sitePoints.all { point ->
                    point.x >= padding - 0.01f &&
                        point.x <= width - padding + 0.01f &&
                        point.y >= padding - 0.01f &&
                        point.y <= height - padding + 0.01f
                },
            )
        }
    }

    @Test
    fun pointFittingHandlesTinyAndDegenerateViewportsWithoutInvalidCoordinates() {
        val singlePoint = fitProjectedPoints(
            points = listOf(Offset(7f, 11f)),
            canvasWidth = 0f,
            canvasHeight = 0f,
            padding = 20f,
        )
        assertEquals(1, singlePoint.points.size)
        assertTrue(singlePoint.points.single().x.isFinite())
        assertTrue(singlePoint.points.single().y.isFinite())

        val regular = fitProjectedPoints(
            points = listOf(
                Offset(0f, 0f),
                Offset(100f, 40f),
            ),
            canvasWidth = 200f,
            canvasHeight = 80f,
            padding = 10f,
        )
        assertTrue(regular.points.all { it.x.isFinite() && it.y.isFinite() })
        assertTrue(regular.points.all { it.x in 10f..190f && it.y in 10f..70f })
        assertEquals(1.5f, regular.scale, 0.001f)
    }

    @Test
    fun visibleSpectrumMapsTheFull380To780NanometreRange() {
        assertEquals(0f, visibleSpectrumFraction(380.0), 0.0001f)
        assertEquals((370.0 / 400.0).toFloat(), visibleSpectrumFraction(750.0), 0.0001f)
        assertEquals(1f, visibleSpectrumFraction(780.0), 0.0001f)
        assertTrue(visibleSpectrumFraction(750.0) < visibleSpectrumFraction(780.0))

        assertEquals(
            listOf(380.0, 750.0, 780.0),
            visibleSpectrumLines(
                listOf(200.0, 380.0, 750.0, 780.0, 900.0, Double.NaN),
            ),
        )
    }

    @Test
    fun crystalProjectionDistinguishesAtomicMotifsAxisOnlyAndUnsupportedStates() {
        assertEquals(
            CrystalProjectionMode.ATOMIC_MOTIF,
            crystalProjectionMode(CrystalKind.CUBIC, LatticeMotif.FACE_CENTERED),
        )
        assertEquals(
            CrystalProjectionMode.AXIS_ONLY,
            crystalProjectionMode(CrystalKind.CUBIC, LatticeMotif.CUBIC_LATTICE),
        )
        assertEquals(
            CrystalProjectionMode.UNSUPPORTED,
            crystalProjectionMode(CrystalKind.UNKNOWN, LatticeMotif.GENERIC),
        )
    }

    @Test
    fun detailSectionOrderAndNavigatorTargetsRemainMonotonic() {
        assertEquals(
            listOf(
                DetailSectionKey.ELECTRON,
                DetailSectionKey.INSIGHT,
                DetailSectionKey.COMPOUNDS,
                DetailSectionKey.OVERVIEW,
                DetailSectionKey.PROPERTIES,
                DetailSectionKey.THERMODYNAMICS,
                DetailSectionKey.ATOMIC,
                DetailSectionKey.CRYSTAL,
                DetailSectionKey.SPECTRUM,
                DetailSectionKey.ELECTROMAGNETIC,
                DetailSectionKey.MATERIAL,
                DetailSectionKey.REACTIVITY,
                DetailSectionKey.NUCLEAR,
                DetailSectionKey.ISOTOPES,
                DetailSectionKey.PREVALENCE,
                DetailSectionKey.NOTES,
                DetailSectionKey.SOURCES,
            ),
            DETAIL_SECTION_ORDER,
        )
        assertTrue(DETAIL_SECTION_ORDER.map { it.index }.zipWithNext().all { (a, b) -> a < b })

        val noNotice = detailNavigatorTargets(hasPredictionNotice = false)
        val withNotice = detailNavigatorTargets(hasPredictionNotice = true)
        assertTrue(noNotice.zipWithNext().all { (a, b) -> a.itemIndex < b.itemIndex })
        assertTrue(withNotice.zipWithNext().all { (a, b) -> a.itemIndex < b.itemIndex })
        assertTrue(withNotice.first().itemIndex > noNotice.first().itemIndex)
    }

    @Test
    fun detailInsetsKeepContentClearOfSystemBars() {
        val statusBarInset = 28f
        val navigationInset = 32f

        assertTrue(detailHeroContentTopPaddingDp(statusBarInset) > statusBarInset)
        assertTrue(
            detailNavigationSafeBottomPaddingDp(navigationInset) > navigationInset,
        )
    }
}
