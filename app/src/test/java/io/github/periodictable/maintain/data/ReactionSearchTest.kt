package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionSearchTest {
    private val hydrogenChloride = ReactionEntry(
        id = "synthesis-hydrogen-chloride",
        category = ReactionCategory.SYNTHESIS,
        title = "氯化氢合成",
        equation = "H2 + Cl2 → 2HCl",
        conditions = "点燃",
        note = "不能把 H2O 或 NaOH 当作本反应生成物。",
    )
    private val bariumSulfate = ReactionEntry(
        id = "precipitation-barium-sulfate",
        category = ReactionCategory.PRECIPITATION,
        title = "硫酸钡沉淀",
        equation = "SO4^2- + Ba^2+ -> BaSO4",
        conditions = "水溶液",
        note = "Ba2+ 与 SO42- 反应生成白色沉淀。",
    )
    private val ammonia = ReactionEntry(
        id = "synthesis-ammonia",
        category = ReactionCategory.SYNTHESIS,
        title = "HCl 与 NaOH 并不是本题",
        equation = "N2 + 3H2 ⇌ 2NH3",
        conditions = "高温高压、催化剂",
        note = "H2O、HCl、SO4^2-、BaSO4 这些文字只出现在说明中。",
    )
    private val entries = listOf(hydrogenChloride, bariumSulfate, ammonia)

    @Test
    fun wholeModeNormalizesArrowsOperatorsAndUnicodeFormulae() {
        assertEquals(
            listOf(hydrogenChloride),
            ReactionSearch.search(
                entries,
                "H₂ ＋ Cl₂ = 2HCl",
                ReactionSearchMode.WHOLE,
            ),
        )
        assertEquals(
            listOf(hydrogenChloride),
            ReactionSearch.search(
                entries,
                "H2+Cl2  ->  2HCl",
                ReactionSearchMode.WHOLE,
            ),
        )
        assertEquals(
            listOf(bariumSulfate),
            ReactionSearch.search(
                entries,
                "SO₄²⁻ + Ba2+ → BaSO₄(s)",
                ReactionSearchMode.WHOLE,
            ),
        )
        assertEquals(
            listOf(ammonia),
            ReactionSearch.search(
                entries,
                "N₂ + 3H₂ ⇌ 2NH₃",
                ReactionSearchMode.WHOLE,
            ),
        )
    }

    @Test
    fun reagentAndProductModesOnlySearchTheirEquationSide() {
        assertEquals(
            listOf(hydrogenChloride),
            ReactionSearch.search(entries, "Cl2", ReactionSearchMode.REAGENT),
        )
        assertTrue(
            ReactionSearch.search(entries, "HCl", ReactionSearchMode.REAGENT).isEmpty(),
        )
        assertEquals(
            listOf(hydrogenChloride),
            ReactionSearch.search(entries, "HCl", ReactionSearchMode.PRODUCT),
        )
        assertEquals(
            listOf(bariumSulfate),
            ReactionSearch.search(entries, "SO₄²⁻", ReactionSearchMode.REAGENT),
        )
        assertTrue(
            ReactionSearch.search(entries, "Ba^2+", ReactionSearchMode.PRODUCT).isEmpty(),
        )
    }

    @Test
    fun fullEquationQueryUsesOnlyTheSelectedSide() {
        assertEquals(
            listOf(hydrogenChloride),
            ReactionSearch.search(
                entries,
                "H2 + Cl2 -> unrelated product",
                ReactionSearchMode.REAGENT,
            ),
        )
        assertEquals(
            listOf(hydrogenChloride),
            ReactionSearch.search(
                entries,
                "unrelated reagent -> HCl",
                ReactionSearchMode.PRODUCT,
            ),
        )
    }

    @Test
    fun metadataNeverCausesReagentOrProductMatches() {
        listOf(ReactionSearchMode.REAGENT, ReactionSearchMode.PRODUCT).forEach { mode ->
            listOf("HCl", "NaOH", "H2O", "SO4^2-", "BaSO4").forEach { query ->
                assertTrue(
                    "$mode should ignore title and note for $query",
                    ReactionSearch.search(listOf(ammonia), query, mode).isEmpty(),
                )
            }
        }
    }

    @Test
    fun categoryFilterAndEmptyQueryReturnOnlyRequestedCategory() {
        assertEquals(
            listOf(bariumSulfate),
            ReactionSearch.search(
                entries,
                "",
                ReactionSearchMode.WHOLE,
                ReactionCategory.PRECIPITATION,
            ),
        )
    }

    @Test
    fun malformedReactionCannotCreateSideModeFalsePositives() {
        val malformed = ammonia.copy(
            id = "synthesis-malformed",
            equation = "N2 + 3H2",
        )

        assertTrue(
            ReactionSearch.search(listOf(malformed), "N2", ReactionSearchMode.REAGENT).isEmpty(),
        )
        assertTrue(
            ReactionSearch.search(listOf(malformed), "NH3", ReactionSearchMode.PRODUCT).isEmpty(),
        )
        assertEquals(
            listOf(malformed),
            ReactionSearch.search(listOf(malformed), "N2 + 3H2", ReactionSearchMode.WHOLE),
        )
    }
}
