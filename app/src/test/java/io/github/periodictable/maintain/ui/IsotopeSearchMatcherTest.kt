package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.Isotope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IsotopeSearchMatcherTest {
    private val hydrogen = element(
        atomicNumber = 1,
        symbol = "H",
        nameZh = "氢",
        nameEn = "Hydrogen",
    )
    private val uranium = element(
        atomicNumber = 92,
        symbol = "U",
        nameZh = "铀",
        nameEn = "Uranium",
        category = ElementCategory.ACTINIDE,
    )
    private val hydrogen1 = isotope(hydrogen, nucleid = "1")
    private val hydrogen2 = isotope(hydrogen, nucleid = "2")
    private val hydrogen3 = isotope(hydrogen, nucleid = "3")
    private val uranium235 = isotope(uranium, nucleid = "235")

    @Test
    fun elementAliasesMatchEveryIsotopeInTheExpectedElementSet() {
        listOf(hydrogen1, hydrogen2, hydrogen3).forEach { isotope ->
            listOf("H", "hydrogen", "Hydrogen", "氢", "1").forEach { query ->
                assertTrue(
                    "$query should match every hydrogen isotope",
                    isotopeMatchesQuery(isotope, hydrogen, query),
                )
            }
        }
        assertTrue(isotopeMatchesQuery(hydrogen2, hydrogen, "hydr"))
    }

    @Test
    fun elementAndMassAcceptSpacesCommonDashesAndUnicodeNormalization() {
        listOf(
            "hydrogen 2",
            "hydrogen-2",
            "Hydrogen–2",
            "氢 2",
            "氢—2",
            "H 2",
            "H-2",
            "H2",
            "2H",
            "2 H",
            "hydrogen\u00A02",
            "hydrogen\u200B2",
            "氢\u30002",
            "Ｈ－２",
        ).forEach { query ->
            assertTrue(
                "$query should identify hydrogen-2",
                isotopeMatchesQuery(hydrogen2, hydrogen, query),
            )
            assertFalse(
                "$query must not match another hydrogen isotope",
                isotopeMatchesQuery(hydrogen3, hydrogen, query),
            )
        }
    }

    @Test
    fun hydrogenTwoIsSearchableByChineseEnglishAndNuclideNotation() {
        listOf("hydrogen 2", "氢 2", "H-2").forEach { query ->
            assertTrue(
                "$query should find hydrogen-2",
                isotopeMatchesSearch(hydrogen2, hydrogen, query),
            )
            assertFalse(
                "$query should not find hydrogen-3",
                isotopeMatchesSearch(hydrogen3, hydrogen, query),
            )
        }
    }

    @Test
    fun stableAndUnstableFiltersPartitionSearchResults() {
        val unstableHydrogen2 = hydrogen2.copy(
            stable = false,
            period = 12.32,
            periodUnit = "year",
            periodUnitLabel = "年",
        )
        val isotopes = listOf(hydrogen1, unstableHydrogen2, hydrogen3)
        val elementMap = mapOf(hydrogen.atomicNumber to hydrogen)

        assertEquals(
            listOf(hydrogen1, hydrogen3),
            filterIsotopeSearchResults(
                isotopes = isotopes,
                elementByNumber = elementMap,
                query = "",
                massNumberQuery = "",
                stabilityFilter = IsotopeStabilityFilter.STABLE,
                categoryFilter = null,
            ),
        )
        assertEquals(
            listOf(unstableHydrogen2),
            filterIsotopeSearchResults(
                isotopes = isotopes,
                elementByNumber = elementMap,
                query = "H-2",
                massNumberQuery = "",
                stabilityFilter = IsotopeStabilityFilter.UNSTABLE,
                categoryFilter = null,
            ),
        )
    }

    @Test
    fun loadFailureCopyDoesNotClaimTheDatasetIsEmpty() {
        val copy = isotopeEmptyCopy(
            hasData = false,
            hasFilters = false,
            loadError = "asset read failed",
        )

        assertEquals("同位素数据加载失败", copy.title)
        assertTrue(copy.message.contains("asset read failed"))
        assertFalse(copy.message.contains("暂无可搜索"))
    }

    @Test
    fun elementOnlyQueryReturnsItsSetWhileMassFieldFiltersTheExactNucleid() {
        assertTrue(isotopeMatchesSearch(hydrogen1, hydrogen, "hydrogen", "1"))
        assertTrue(isotopeMatchesSearch(hydrogen2, hydrogen, "H", "2"))
        assertTrue(isotopeMatchesSearch(hydrogen2, hydrogen, "H", "２"))
        assertFalse(isotopeMatchesSearch(hydrogen3, hydrogen, "H", "2"))
        assertFalse(isotopeMatchesSearch(hydrogen2, hydrogen, "H-2", "3"))
    }

    @Test
    fun bareAtomicNumbersSelectElementsAndLargerNumbersSelectExactNuclides() {
        assertTrue(isotopeMatchesQuery(uranium235, uranium, "92"))
        assertTrue(isotopeMatchesQuery(uranium235, uranium, "235"))
        assertFalse(isotopeMatchesQuery(hydrogen2, hydrogen, "2"))
        assertFalse(
            isotopeMatchesQuery(uranium235.copy(nucleid = "238"), uranium, "235"),
        )
    }

    @Test
    fun arbitraryTextAndUnsupportedPunctuationDoNotProduceFalseMatches() {
        listOf("gen", "hydrogen2extra", "H!!2", "H2O", "xyz", "---").forEach { query ->
            assertFalse(
                "$query should not be a partial-name or loose punctuation match",
                isotopeMatchesQuery(hydrogen2, hydrogen, query),
            )
        }
    }

    @Test
    fun completeNuclideSuffixesRemainExact() {
        val uranium239n = uranium235.copy(nucleid = "239n")

        assertTrue(isotopeMatchesQuery(uranium239n, uranium, "U239n"))
        assertTrue(isotopeMatchesQuery(uranium239n, uranium, "U-239n"))
        assertFalse(isotopeMatchesQuery(uranium239n, uranium, "U239"))
    }

    private fun isotope(element: Element, nucleid: String) = Isotope(
        elementNumber = element.atomicNumber,
        symbol = element.symbol,
        nucleid = nucleid,
        mass = null,
        period = null,
        periodUnit = "stable",
        periodUnitLabel = "稳定",
        stable = true,
        spin = "—",
    )

    private fun element(
        atomicNumber: Int,
        symbol: String,
        nameZh: String,
        nameEn: String,
        category: ElementCategory = ElementCategory.REACTIVE_NONMETAL,
    ) = Element(
        atomicNumber = atomicNumber,
        symbol = symbol,
        nameZh = nameZh,
        nameEn = nameEn,
        atomicMass = "1",
        category = category,
        period = if (atomicNumber <= 2) 1 else 7,
        group = if (atomicNumber == 1) 1 else null,
        block = if (atomicNumber == 1) "s" else "f",
        electronConfiguration = "1s1",
        description = "",
    )
}
