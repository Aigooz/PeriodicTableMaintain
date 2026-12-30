package io.github.periodictable.maintain.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import io.github.periodictable.maintain.MainActivity
import org.junit.Rule
import org.junit.Test

class ReferenceTablesNavigationInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun matrixDetailBackRestoresCatalogFiltersAndBottomNavigation() {
        composeRule.onNodeWithContentDescription("数据表").performClick()
        val category = composeRule.onNodeWithText("溶解性")
        category.performScrollTo().performClick()
        val search = composeRule.onNodeWithContentDescription("搜索分类、表名、列或内容")
        search.performTextInput(MATRIX_QUERY)
        search.performImeAction()
        composeRule.onNodeWithText(MATRIX_TITLE).performClick()

        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText(MATRIX_CORNER).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("返回数据表").assertIsDisplayed()
        composeRule.onNodeWithText(MATRIX_CORNER).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("周期表").assertDoesNotExist()

        dispatchBack()

        search.assertTextContains(MATRIX_QUERY)
        category.assertIsSelected()
        composeRule.onNodeWithText(MATRIX_TITLE).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("数据表，当前页面").assertIsDisplayed()
    }

    @Test
    fun toolsShortcutsReturnToMore() {
        composeRule.onNodeWithContentDescription("更多").performClick()
        openTool("打开同位素搜索")
        composeRule.onNodeWithText("同位素搜索").assertIsDisplayed()
        dispatchBack()
        composeRule.onNodeWithContentDescription("更多，当前页面").assertIsDisplayed()

        openTool("打开实用参考表")
        composeRule.onNodeWithContentDescription("返回上一页").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("周期表").assertDoesNotExist()
        dispatchBack()
        composeRule.onNodeWithContentDescription("更多，当前页面").assertIsDisplayed()
    }

    private fun openTool(label: String) {
        val destination = hasContentDescription(label)
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(destination)
        composeRule.onNode(destination).performClick()
    }

    private fun dispatchBack() {
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
    }

    private companion object {
        const val MATRIX_QUERY = "矩阵"
        const val MATRIX_TITLE = "溶解性矩阵"
        const val MATRIX_CORNER = "阳离子 \\ 阴离子"
    }
}
