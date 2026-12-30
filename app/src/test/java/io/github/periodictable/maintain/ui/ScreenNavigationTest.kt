package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.CompoundKind
import io.github.periodictable.maintain.hasMainNavigation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenNavigationTest {
    @Test
    fun bottomNavigationBelongsToTopLevelScreensOnly() {
        assertEquals(
            setOf(AppScreen.TABLE, AppScreen.SEARCH, AppScreen.LIST, AppScreen.REFERENCE_TABLES, AppScreen.TOOLS),
            AppScreen.entries.filter { it.hasMainNavigation() }.toSet(),
        )
        assertFalse(AppScreen.REFERENCE_TABLES.hasMainNavigation(referenceOpenedFromShortcut = true))
        assertFalse(AppScreen.REFERENCE_TABLES.hasMainNavigation(referenceTableDetailOpen = true))
        assertTrue(AppScreen.TOOLS.hasMainNavigation(referenceTableDetailOpen = true))
    }

    @Test
    fun calculatorReturnsToItsLaunchingMainScreen() {
        assertEquals(AppScreen.CHEMISTRY, calculatorReturnTarget(AppScreen.CHEMISTRY, false))
        assertEquals(AppScreen.SAVED, calculatorReturnTarget(AppScreen.SAVED, false))
        assertEquals(AppScreen.SETTINGS, calculatorReturnTarget(AppScreen.SETTINGS, false))
        assertEquals(AppScreen.ABOUT, calculatorReturnTarget(AppScreen.ABOUT, false))
        assertEquals(AppScreen.TABLE, calculatorReturnTarget(AppScreen.TABLE, false))
    }

    @Test
    fun toolScreensReturnToSettingsChemistryOrTheirDetailOrigin() {
        assertEquals(AppScreen.SETTINGS, toolReturnTarget(AppScreen.SETTINGS, false))
        assertEquals(AppScreen.ABOUT, toolReturnTarget(AppScreen.ABOUT, false))
        assertEquals(AppScreen.CHEMISTRY, toolReturnTarget(AppScreen.CHEMISTRY, false))
        assertEquals(AppScreen.ISOTOPES, toolReturnTarget(AppScreen.ISOTOPES, false))
        assertEquals(AppScreen.DETAIL, toolReturnTarget(AppScreen.DETAIL, true))
        assertEquals(AppScreen.TABLE, toolReturnTarget(AppScreen.COMPARE, false))
    }

    @Test
    fun routesWithMissingElementFallBackToTheTable() {
        assertEquals(AppScreen.TABLE, calculatorReturnTarget(AppScreen.DETAIL, false))
        assertEquals(AppScreen.TABLE, toolReturnTarget(AppScreen.DETAIL, false))
    }

    @Test
    fun detailBackLabelReflectsActualOrigin() {
        assertEquals("返回周期表", detailBackLabel(AppScreen.TABLE))
        assertEquals("返回元素搜索", detailBackLabel(AppScreen.SEARCH))
        assertEquals("返回元素列表", detailBackLabel(AppScreen.LIST))
        assertEquals("返回收藏", detailBackLabel(AppScreen.SAVED))
        assertEquals("返回同位素", detailBackLabel(AppScreen.ISOTOPES))
        assertEquals("返回更多", detailBackLabel(AppScreen.TOOLS))
        assertEquals("返回工具", detailBackLabel(AppScreen.REFERENCE_TABLES))
        assertEquals("返回工具", detailBackLabel(AppScreen.REACTIONS))
        assertEquals("返回设置", detailBackLabel(AppScreen.SETTINGS))
        assertEquals("返回关于与隐私", detailBackLabel(AppScreen.ABOUT))
    }

    @Test
    fun savedChemistryAboutAndAllToolsShareTheToolBackRoute() {
        listOf(
            AppScreen.SAVED,
            AppScreen.CHEMISTRY,
            AppScreen.ISOTOPES,
            AppScreen.REFERENCE_TABLES,
            AppScreen.REACTIONS,
            AppScreen.SETTINGS,
            AppScreen.ABOUT,
        ).forEach { screen ->
            assertEquals(ScreenBackAction.TOOL_ORIGIN, screenBackAction(screen))
        }
        assertEquals(ScreenBackAction.CALCULATOR_ORIGIN, screenBackAction(AppScreen.CALCULATOR))
        assertEquals(ScreenBackAction.DETAIL_ORIGIN, screenBackAction(AppScreen.DETAIL))
        assertEquals(ScreenBackAction.COMPARE_ORIGIN, screenBackAction(AppScreen.COMPARE))
        assertEquals(ScreenBackAction.NOTE_EDITOR, screenBackAction(AppScreen.NOTES))
    }

    @Test
    fun nestedToolOriginsUnwindInLaunchOrder() {
        var stack = emptyList<AppScreen>()
        stack = pushToolOrigin(stack, AppScreen.TOOLS)
        stack = pushToolOrigin(stack, AppScreen.SETTINGS)

        val settings = popToolOrigin(stack)
        assertEquals(AppScreen.SETTINGS, settings.origin)
        assertEquals(listOf(AppScreen.TOOLS), settings.remaining)
        assertEquals(
            AppScreen.SETTINGS,
            toolReturnTarget(settings.origin ?: AppScreen.TABLE, hasSelectedElement = false),
        )

        val tools = popToolOrigin(settings.remaining)
        assertEquals(AppScreen.TOOLS, tools.origin)
        assertEquals(emptyList<AppScreen>(), tools.remaining)
        assertEquals(
            AppScreen.TOOLS,
            toolReturnTarget(tools.origin ?: AppScreen.TABLE, hasSelectedElement = false),
        )
        assertNull(popToolOrigin(emptyList()).origin)
    }

    @Test
    fun toolOriginStackIsBounded() {
        val stack = (1..20).fold(emptyList<AppScreen>()) { origins, index ->
            pushToolOrigin(
                stack = origins,
                origin = if (index % 2 == 0) AppScreen.SETTINGS else AppScreen.ISOTOPES,
                maxSize = 3,
            )
        }

        assertEquals(3, stack.size)
        assertEquals(listOf(AppScreen.SETTINGS, AppScreen.ISOTOPES, AppScreen.SETTINGS), stack)
    }

    @Test
    fun chemistryKindRestoresOnlyKnownFilters() {
        assertEquals(
            CompoundKind.INORGANIC,
            chemistryKindFromStorage(CompoundKind.INORGANIC.name),
        )
        assertNull(chemistryKindFromStorage(null))
        assertNull(chemistryKindFromStorage("unknown-filter"))
    }
}
