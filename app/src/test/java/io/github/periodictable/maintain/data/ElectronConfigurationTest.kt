package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ElectronConfigurationTest {
    @Test
    fun derivesKnownShellOccupancies() {
        assertEquals(listOf(1), ElectronConfiguration.shells("1s1", 1))
        assertEquals(listOf(2, 8), ElectronConfiguration.shells("[He] 2s2 2p6", 10))
        assertEquals(
            listOf(2, 8, 18, 32, 18, 6),
            ElectronConfiguration.shells("[Xe] 4f14 5d10 6s2 6p4", 84),
        )
        assertEquals(
            listOf(2, 8, 18, 32, 32, 18, 8),
            ElectronConfiguration.shells("[Rn] 5f14 6d10 7s2 7p6", 118),
        )
    }

    @Test
    fun preservesConfigurationQualifierWithoutCorruptingShells() {
        assertEquals("预测值", ElectronConfiguration.qualifier("[Rn] 5f14 6d10 7s2 7p6 (predicted)"))
        assertEquals("计算值", ElectronConfiguration.qualifier("1s1 (calculated)"))
        assertNull(ElectronConfiguration.qualifier("1s1"))
        assertEquals(
            listOf(2, 8, 18, 32, 32, 18, 8),
            ElectronConfiguration.shells("[Rn] 5f14 6d10 7s2 7p6 (predicted)", 118),
        )
    }

    @Test
    fun formatsOrbitalOccupancyWithSuperscriptElectrons() {
        assertEquals(
            "1s² 2s² 2p²",
            ElectronConfiguration.displayConfiguration("1s2 2s2 2p2"),
        )
        assertEquals(
            "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p⁶（预测值）",
            ElectronConfiguration.displayConfiguration("[Rn] 5f14 6d10 7s2 7p6 (predicted)"),
        )
        assertEquals(
            "[Rn] 5f¹⁴ 6d¹⁰ 7s² 7p⁶",
            ElectronConfiguration.displayConfiguration(
                "[Rn] 5f14 6d10 7s2 7p6 (predicted)",
                includeQualifier = false,
            ),
        )
    }

    @Test
    fun bundledElementsAllProduceElectronCountsMatchingAtomicNumber() {
        val elements = ElementJsonParser.parse(locateAsset().readText())
        elements.forEach { element ->
            assertEquals(
                "${element.atomicNumber} ${element.symbol}: ${element.electronConfiguration}",
                element.atomicNumber,
                element.electronShells.sum(),
            )
            assertTrue("${element.symbol} has no shell data", element.electronShells.isNotEmpty())
        }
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
}
