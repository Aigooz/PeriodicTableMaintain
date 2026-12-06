package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.ElementJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ElementOrbitalVisualTest {
    @Test
    fun parsesHydrogenAndCarbonSubshellOccupancy() {
        val hydrogen = parseOrbitalConfiguration("1s1", atomicNumber = 1)
        assertTrue(hydrogen.isValid)
        assertEquals(
            listOf(OrbitalSubshell(1, 's', 1, 2)),
            hydrogen.subshells,
        )

        val helium = parseOrbitalConfiguration("1s2", atomicNumber = 2)
        assertTrue(helium.isValid)
        assertEquals("↑↓", orbitalSpinText(2, 2))

        val carbon = parseOrbitalConfiguration("[He] 2s2 2p2", atomicNumber = 6)
        assertTrue(carbon.isValid)
        assertEquals(3, carbon.subshells.size)
        assertSubshell(carbon.subshells, principal = 1, orbital = 's', occupancy = 2, capacity = 2)
        assertSubshell(carbon.subshells, principal = 2, orbital = 's', occupancy = 2, capacity = 2)
        assertSubshell(carbon.subshells, principal = 2, orbital = 'p', occupancy = 2, capacity = 6)
        assertEquals("↑↑·", orbitalSpinText(2, 6))
    }

    @Test
    fun preservesIronAndLanthanideSubshellExceptions() {
        val iron = parseOrbitalConfiguration("[Ar]4s2 3d6", atomicNumber = 26)
        assertTrue(iron.isValid)
        assertSubshell(iron.subshells, principal = 3, orbital = 'd', occupancy = 6, capacity = 10)
        assertSubshell(iron.subshells, principal = 4, orbital = 's', occupancy = 2, capacity = 2)

        val cerium = parseOrbitalConfiguration("[Xe]6s2 4f1 5d1", atomicNumber = 58)
        assertTrue(cerium.isValid)
        assertSubshell(cerium.subshells, principal = 4, orbital = 'f', occupancy = 1, capacity = 14)
        assertSubshell(cerium.subshells, principal = 5, orbital = 'd', occupancy = 1, capacity = 10)
        assertSubshell(cerium.subshells, principal = 6, orbital = 's', occupancy = 2, capacity = 2)

        val uranium = parseOrbitalConfiguration("[Rn]7s2 5f3 6d1", atomicNumber = 92)
        assertTrue(uranium.isValid)
        assertSubshell(uranium.subshells, principal = 5, orbital = 'f', occupancy = 3, capacity = 14)
        assertSubshell(uranium.subshells, principal = 6, orbital = 'd', occupancy = 1, capacity = 10)
        assertSubshell(uranium.subshells, principal = 7, orbital = 's', occupancy = 2, capacity = 2)
    }

    @Test
    fun infersShellOccupancyWithoutExceedingSubshellCapacity() {
        val hydrogen = inferOrbitalConfiguration(listOf(1), atomicNumber = 1)
        assertSubshell(hydrogen, principal = 1, orbital = 's', occupancy = 1, capacity = 2)

        val iron = inferOrbitalConfiguration(listOf(2, 8, 14, 2), atomicNumber = 26)
        assertSubshell(iron, principal = 3, orbital = 'd', occupancy = 6, capacity = 10)
        assertSubshell(iron, principal = 4, orbital = 's', occupancy = 2, capacity = 2)

        iron.forEach { subshell ->
            assertTrue(
                "${subshell.label} occupancy ${subshell.occupancy} exceeds ${subshell.capacity}",
                subshell.occupancy <= subshell.capacity,
            )
        }
    }

    @Test
    fun spinSlotsFollowHundFillingOrder() {
        assertEquals(listOf(1, 1, 0), orbitalSlotOccupancies(2, 6))
        assertEquals("↑↑·", orbitalSpinText(2, 6))
        assertEquals(listOf(2, 1, 1, 1, 1), orbitalSlotOccupancies(6, 10))
        assertEquals("↑↓↑↑↑↑", orbitalSpinText(6, 10))
    }

    @Test
    fun electronVisualizationUsesOccupancySemanticsInsteadOfClassicalOrbits() {
        val semantics = electronVisualizationSemantics()

        assertEquals(ElectronVisualizationKind.SUBSHELL_OCCUPANCY, semantics.kind)
        assertTrue(semantics.description.contains("占据"))
        assertTrue(semantics.description.contains("不绘制"))
        assertTrue(semantics.description.contains("经典轨道"))
    }

    @Test
    fun shellRowsUseSubshellOccupancyAndExposeKToQLabels() {
        val carbon = parseOrbitalConfiguration("[He] 2s2 2p2", atomicNumber = 6)
        val rows = electronShellOccupancyRows(
            shells = listOf(2, 4),
            subshells = carbon.subshells,
        )

        assertEquals(listOf("K", "L"), rows.map { it.label })
        assertEquals(listOf(2, 4), rows.map { it.electronCount })
        assertEquals(listOf(2, 8), rows.map { it.capacity })
        assertEquals(6, rows.sumOf { it.electronCount })
        assertEquals(listOf(2, 4), rows.map { it.reportedShellElectronCount })
    }

    @Test
    fun occupancyAuditRejectsShellAndSubshellTotalMismatches() {
        val carbon = parseOrbitalConfiguration("[He] 2s2 2p2", atomicNumber = 6)
        val valid = auditElectronOccupancy(
            atomicNumber = 6,
            shells = listOf(2, 4),
            subshells = carbon.subshells,
        )
        val brokenShells = auditElectronOccupancy(
            atomicNumber = 6,
            shells = listOf(2, 5),
            subshells = carbon.subshells,
        )
        val brokenSubshells = auditElectronOccupancy(
            atomicNumber = 6,
            shells = listOf(2, 4),
            subshells = listOf(OrbitalSubshell(1, 's', 2, 2)),
        )

        assertTrue(valid.isConsistent)
        assertFalse(brokenShells.isConsistent)
        assertTrue(ElectronOccupancyIssue.SHELL_TOTAL_MISMATCH in brokenShells.issues)
        assertFalse(brokenSubshells.isConsistent)
        assertTrue(ElectronOccupancyIssue.SUBSHELL_TOTAL_MISMATCH in brokenSubshells.issues)
    }

    @Test
    fun rejectsPartialOverCapacityAndElectronCountMismatches() {
        val partial = parseOrbitalConfiguration("1s2 2p", atomicNumber = 4)
        assertFalse(partial.isValid)
        assertEquals(OrbitalConfigurationIssue.MALFORMED_CONFIGURATION, partial.issue)

        val overCapacity = parseOrbitalConfiguration("1s3", atomicNumber = 3)
        assertFalse(overCapacity.isValid)
        assertEquals(OrbitalConfigurationIssue.OVER_CAPACITY, overCapacity.issue)
        assertTrue(overCapacity.subshells.isEmpty())

        val countMismatch = parseOrbitalConfiguration("1s2", atomicNumber = 3)
        assertFalse(countMismatch.isValid)
        assertEquals(OrbitalConfigurationIssue.ELECTRON_COUNT_MISMATCH, countMismatch.issue)

        val unknownCore = parseOrbitalConfiguration("[Xx]2s1", atomicNumber = 3)
        assertFalse(unknownCore.isValid)
        assertEquals(OrbitalConfigurationIssue.UNKNOWN_NOBLE_GAS_CORE, unknownCore.issue)
    }

    @Test
    fun invalidConfigurationIsMarkedAsAnExplicitFallback() {
        val resolution = resolveOrbitalConfiguration(
            configuration = "1s2",
            shells = listOf(2, 1),
            atomicNumber = 3,
        )

        assertEquals(OrbitalConfigurationSource.ELECTRON_SHELLS, resolution.source)
        assertEquals(OrbitalConfigurationIssue.ELECTRON_COUNT_MISMATCH, resolution.issue)
        assertEquals(3, resolution.subshells.sumOf { it.occupancy })
        assertSubshell(resolution.subshells, principal = 2, orbital = 's', occupancy = 1, capacity = 2)
    }

    @Test
    fun everyBundledElementProducesACompleteOrbitalConfiguration() {
        val elements = ElementJsonParser.parse(locateAsset().readText())
        assertTrue("expected the complete periodic table", elements.size >= 118)
        elements.forEach { element ->
            val parsed = parseOrbitalConfiguration(
                configuration = element.electronConfiguration,
                atomicNumber = element.atomicNumber,
            )
            assertTrue(
                "${element.symbol}: configuration failed with ${parsed.issue}",
                parsed.isValid,
            )
            val subshells = parsed.subshells
            assertEquals(
                "${element.symbol}: orbital occupancy must equal atomic number",
                element.atomicNumber,
                subshells.sumOf { it.occupancy },
            )
            subshells.forEach { subshell ->
                assertTrue(
                    "${element.symbol}: ${subshell.label} exceeds capacity",
                    subshell.occupancy <= subshell.capacity,
                )
            }
            val inferred = inferOrbitalConfiguration(
                shells = element.electronShells,
                atomicNumber = element.atomicNumber,
            )
            assertEquals(
                "${element.symbol}: fallback orbital occupancy must equal atomic number",
                element.atomicNumber,
                inferred.sumOf { it.occupancy },
            )
        }
    }

    @Test
    fun crystalAxisLabelsDescribeTheActualLattice() {
        assertEquals(
            "a = b ≠ c · α = β = γ = 90°",
            crystalAxisLegend(CrystalKind.TETRAGONAL, LatticeMotif.GENERIC_TETRAGONAL),
        )
        assertEquals(
            "a = b ≠ c · γ = 120°",
            crystalAxisLegend(CrystalKind.HEXAGONAL, LatticeMotif.HEXAGONAL_LATTICE),
        )
        assertEquals(
            "a = b = c · α = β = γ ≠ 90°",
            crystalAxisLegend(CrystalKind.TRIGONAL, LatticeMotif.RHOMBOHEDRAL),
        )
        assertEquals(
            "a = b ≠ c · α = β = 90°，γ = 120°",
            crystalAxisLegend(CrystalKind.TRIGONAL, LatticeMotif.GENERIC_TRIGONAL),
        )
    }

    private fun locateAsset(): File {
        val candidates = listOf(
            File("src/main/assets/elements_base.json"),
            File("app/src/main/assets/elements_base.json"),
            File("../app/src/main/assets/elements_base.json"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("Cannot locate elements_base.json from ${File(".").absolutePath}")
    }

    private fun assertSubshell(
        subshells: List<OrbitalSubshell>,
        principal: Int,
        orbital: Char,
        occupancy: Int,
        capacity: Int,
    ) {
        val actual = subshells.firstOrNull {
            it.principalQuantumNumber == principal && it.orbital == orbital
        }
        assertEquals(
            "$principal$orbital occupancy",
            OrbitalSubshell(principal, orbital, occupancy, capacity),
            actual,
        )
    }
}
