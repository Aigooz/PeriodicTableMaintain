package io.github.periodictable.maintain.ui

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import io.github.periodictable.maintain.MainActivity
import io.github.periodictable.maintain.data.ElementCategory
import io.github.periodictable.maintain.data.ElementRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ZoomableTableCanvasInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun pinchAndScrollKeepRulersPinnedAndAligned() {
        showDefaultTable()
        val canvas = composeRule.onNodeWithContentDescription("可缩放的周期表")
        val toolbar = composeRule.onNodeWithText("元素周期表")
        val groups = composeRule.onNodeWithTag("iupac-group-ruler")
        val periods = composeRule.onNodeWithTag("iupac-period-ruler")
        val groupBounds = groups.fetchSemanticsNode().boundsInRoot
        val periodBounds = periods.fetchSemanticsNode().boundsInRoot
        val toolbarBounds = toolbar.fetchSemanticsNode().boundsInRoot

        canvas.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "100%"))
        canvas.performTouchInput {
            val near = Offset(width * 0.08f, 0f)
            val far = Offset(width * 0.24f, 0f)
            pinch(center - near, center - far, center + near, center + far)
        }
        val reset = composeRule.onNodeWithContentDescription("复位周期表缩放", substring = true)
        reset.assertIsDisplayed()
        val zoomedIn = canvas.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertTrue(zoomedIn.removeSuffix("%").toInt() > 100)

        fun assertPinned() {
            assertEquals(toolbarBounds, toolbar.fetchSemanticsNode().boundsInRoot)
            assertEquals(groupBounds, groups.fetchSemanticsNode().boundsInRoot)
            assertEquals(periodBounds, periods.fetchSemanticsNode().boundsInRoot)
        }
        assertPinned()

        val columns = composeRule.onNodeWithTag("iupac-column-scroll")
        columns.performSemanticsAction(SemanticsActions.ScrollBy) { it(50_000f, 0f) }
        val lastGroup = composeRule.onNodeWithContentDescription("第 18 族").assertIsDisplayed()
        val helium = composeRule.onNodeWithContentDescription("2，氦，He").assertIsDisplayed()
        assertEquals(
            lastGroup.fetchSemanticsNode().boundsInRoot.center.x,
            helium.fetchSemanticsNode().boundsInRoot.center.x,
            1f,
        )
        assertPinned()

        columns.performSemanticsAction(SemanticsActions.ScrollBy) { it(-50_000f, 0f) }
        composeRule.onNodeWithTag("iupac-row-scroll")
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 50_000f) }
        val lastSeries = composeRule.onNodeWithContentDescription("锕系元素").assertIsDisplayed()
        val actinium = composeRule.onNodeWithContentDescription("89，锕，Ac")
            .performScrollTo().assertIsDisplayed()
        assertEquals(
            lastSeries.fetchSemanticsNode().boundsInRoot.center.y,
            actinium.fetchSemanticsNode().boundsInRoot.center.y,
            1f,
        )
        assertPinned()

        canvas.performTouchInput {
            val near = Offset(width * 0.06f, 0f)
            val far = Offset(width * 0.30f, 0f)
            pinch(center - far, center - near, center + far, center + near)
        }
        val zoomedOut = canvas.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertTrue(zoomedOut.removeSuffix("%").toInt() < 100)
        assertPinned()

        reset.performClick()
        canvas.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "100%"))
        reset.assertDoesNotExist()
        assertPinned()
    }

    @Test
    fun categoryAndPropertyControlsKeepElementPositions() {
        showDefaultTable()
        val lithium = composeRule.onNodeWithContentDescription("3，锂，Li")
        val initialBounds = lithium.fetchSemanticsNode().boundsInRoot

        composeRule.onNodeWithContentDescription("元素分类").performClick()
        composeRule.onNodeWithText("碱金属").performClick()
        assertEquals(initialBounds, lithium.fetchSemanticsNode().boundsInRoot)
        composeRule.onNodeWithContentDescription("1，氢，H").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("清除元素分类").performClick()
        composeRule.onNodeWithContentDescription("清除元素分类").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("表格属性").performClick()
        composeRule.onNodeWithText("相对原子质量").performClick()
        assertTrue(lithium.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
            .contains("相对原子质量"))
        assertEquals(initialBounds, lithium.fetchSemanticsNode().boundsInRoot)
    }

    private fun showDefaultTable() {
        val activity = composeRule.activity
        val elements = ElementRepository(activity.applicationContext).elements
        composeRule.runOnUiThread {
            activity.setContent {
                var preferences by remember { mutableStateOf(PeriodicTablePreferences()) }
                var category by remember { mutableStateOf<ElementCategory?>(null) }
                PeriodicTableTheme(darkTheme = true) {
                    PeriodicTableScreen(
                        elements = elements,
                        query = "",
                        selectedCategory = category,
                        favorites = emptySet(),
                        onQueryChange = {},
                        onCategoryChange = { category = it },
                        onElementClick = {},
                        onToggleFavorite = {},
                        cellMetric = preferences.cellMetric,
                        tableZoom = preferences.zoom,
                        onPreferencesChange = { preferences = it },
                    )
                }
            }
        }
    }
}
