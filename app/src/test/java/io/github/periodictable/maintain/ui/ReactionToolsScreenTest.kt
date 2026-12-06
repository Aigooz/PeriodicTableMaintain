package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.EquationBalancer
import io.github.periodictable.maintain.data.ReactionCategory
import io.github.periodictable.maintain.data.ReactionEntry
import io.github.periodictable.maintain.data.ReactionSearchMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionToolsScreenTest {
    private val hydrogenCombustion = reaction(
        id = "synthesis-water",
        category = ReactionCategory.SYNTHESIS,
        title = "氢气燃烧",
        equation = "H2 + O2 -> H2O",
    )
    private val ammoniaSynthesis = reaction(
        id = "synthesis-ammonia",
        category = ReactionCategory.SYNTHESIS,
        title = "合成氨",
        equation = "N2 + 3H2 ⇌ 2NH3",
    )
    private val entries = listOf(hydrogenCombustion, ammoniaSynthesis)

    @Test
    fun backendSearchModesAreCombinedWithFavoriteFiltering() {
        assertEquals(
            listOf(ammoniaSynthesis),
            reactionSearchResults(
                reactions = entries,
                query = "N2 + 3H2 ⇌ 2NH3",
                searchMode = ReactionSearchMode.WHOLE,
                category = null,
                favoriteIds = emptySet(),
                favoritesOnly = false,
            ),
        )
        assertEquals(
            listOf(hydrogenCombustion),
            reactionSearchResults(
                reactions = entries,
                query = "O2",
                searchMode = ReactionSearchMode.REAGENT,
                category = null,
                favoriteIds = emptySet(),
                favoritesOnly = false,
            ),
        )
        assertEquals(
            listOf(ammoniaSynthesis),
            reactionSearchResults(
                reactions = entries,
                query = "NH3",
                searchMode = ReactionSearchMode.PRODUCT,
                category = null,
                favoriteIds = emptySet(),
                favoritesOnly = false,
            ),
        )
        assertEquals(
            listOf(ammoniaSynthesis),
            reactionSearchResults(
                reactions = entries,
                query = "H2",
                searchMode = ReactionSearchMode.REAGENT,
                category = null,
                favoriteIds = setOf(ammoniaSynthesis.id),
                favoritesOnly = true,
            ),
        )
    }

    @Test
    fun balancedCoefficientsScaleEachSpeciesMolarMass() {
        val equation = EquationBalancer.balance("H2 + O2 -> H2O").getOrThrow()
        val rows = reactionSpeciesMassRows(equation, listOf(hydrogenElement(), oxygenElement()))

        assertEquals(listOf(2, 1, 2), rows.map { it.coefficient })
        assertEquals(4.032, rows[0].coefficientMassMin, 1e-9)
        assertEquals(31.998, rows[1].coefficientMassMin, 1e-9)
        assertEquals(36.030, rows[2].coefficientMassMin, 1e-9)
        assertTrue(reactionSpeciesMassText(rows[0]).contains("2 × M = 4.032 g/mol"))
        assertTrue(reactionSpeciesMassText(rows[2]).contains("2 × M = 36.030 g/mol"))
    }

    @Test
    fun emptyStatesNameTheReasonInChinese() {
        val noData = reactionEmptyCopy(
            hasEntries = false,
            query = "",
            searchMode = ReactionSearchMode.WHOLE,
            categoryLabel = null,
            favoritesOnly = false,
        )
        assertEquals("反应库暂无记录", noData.title)
        assertTrue(noData.message.contains("没有可用的反应记录"))

        val noSearchMatch = reactionEmptyCopy(
            hasEntries = true,
            query = "不存在",
            searchMode = ReactionSearchMode.PRODUCT,
            categoryLabel = "合成",
            favoritesOnly = false,
        )
        assertEquals("没有匹配的反应", noSearchMatch.title)
        assertTrue(noSearchMatch.message.contains("生成物"))
        assertTrue(noSearchMatch.message.contains("合成"))

        val noFavoriteMatch = reactionEmptyCopy(
            hasEntries = true,
            query = "",
            searchMode = ReactionSearchMode.REAGENT,
            categoryLabel = null,
            favoritesOnly = true,
        )
        assertEquals("没有匹配的收藏", noFavoriteMatch.title)
        assertTrue(noFavoriteMatch.message.contains("尚未收藏"))
    }

    @Test
    fun favoriteRepositorySurvivesRepositoryRecreation() {
        val storage = InMemoryReactionFavoriteStorage(
            initialIds = setOf(" synthesis-water ", "synthesis-ammonia", "synthesis-water"),
        )
        val repository = ReactionFavoriteRepository(storage)

        assertEquals(
            listOf("synthesis-ammonia", "synthesis-water"),
            repository.load(),
        )
        assertEquals(
            listOf("redox-demo", "synthesis-ammonia", "synthesis-water"),
            repository.toggle("redox-demo", repository.load()),
        )

        val recreated = ReactionFavoriteRepository(storage)
        assertEquals(
            listOf("redox-demo", "synthesis-ammonia", "synthesis-water"),
            recreated.load(),
        )
        assertEquals(
            listOf("synthesis-ammonia", "synthesis-water"),
            recreated.toggle("redox-demo", recreated.load()),
        )
    }

    @Test
    fun reactionLoadFailureIsNotReportedAsAnEmptyLibrary() {
        val copy = reactionEmptyCopy(
            hasEntries = false,
            query = "",
            searchMode = ReactionSearchMode.WHOLE,
            categoryLabel = null,
            favoritesOnly = false,
            loadError = "reference asset unavailable",
        )

        assertEquals("反应数据加载失败", copy.title)
        assertTrue(copy.message.contains("reference asset unavailable"))
        assertTrue(!copy.message.contains("暂无记录"))
    }

    @Test
    fun malformedEquationProducesExplicitChineseError() {
        val failure = EquationBalancer.balance("H2 + O2")
        val error = reactionEquationError(failure)

        assertNotNull(error)
        assertTrue(error.orEmpty().isNotBlank())
        assertTrue(error.orEmpty().contains("箭头"))
    }

    private fun reaction(
        id: String,
        category: ReactionCategory,
        title: String,
        equation: String,
    ) = ReactionEntry(
        id = id,
        category = category,
        title = title,
        equation = equation,
        conditions = "测试条件",
        note = "测试说明",
    )

    private fun hydrogenElement() = element(
        atomicNumber = 1,
        symbol = "H",
        nameZh = "氢",
        atomicMass = "1.008",
        period = 1,
        group = 1,
    )

    private fun oxygenElement() = element(
        atomicNumber = 8,
        symbol = "O",
        nameZh = "氧",
        atomicMass = "15.999",
        period = 2,
        group = 16,
    )

    private fun element(
        atomicNumber: Int,
        symbol: String,
        nameZh: String,
        atomicMass: String,
        period: Int,
        group: Int,
    ) = Element(
        atomicNumber = atomicNumber,
        symbol = symbol,
        nameZh = nameZh,
        nameEn = symbol,
        atomicMass = atomicMass,
        category = ElementCategory.REACTIVE_NONMETAL,
        period = period,
        group = group,
        block = "p",
        electronConfiguration = "",
        description = "",
    )

    private class InMemoryReactionFavoriteStorage(
        initialIds: Set<String> = emptySet(),
    ) : ReactionFavoriteStorage {
        private var ids = initialIds.toSet()

        override fun readFavoriteIds(): Set<String> = ids

        override fun writeFavoriteIds(ids: Set<String>) {
            this.ids = ids.toSet()
        }
    }
}
