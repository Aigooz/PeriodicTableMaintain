package io.github.periodictable.maintain.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import io.github.periodictable.maintain.MainActivity
import org.junit.Rule
import org.junit.Test

class ZoomableTableCanvasInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun pinchPansAndDoubleTapResets() {
        val canvas = composeRule.onNodeWithContentDescription("可缩放的周期表")
        canvas.assertExists()
        canvas.performTouchInput {
            pinch(
                start0 = center - Offset(36f, 0f),
                end0 = center - Offset(110f, 0f),
                start1 = center + Offset(36f, 0f),
                end1 = center + Offset(110f, 0f),
            )
        }
        waitForZoomIndicator(visible = true)

        canvas.performTouchInput {
            val leftStart = center - Offset(42f, 0f)
            val rightStart = center + Offset(42f, 0f)
            down(0, leftStart)
            down(1, rightStart)
            moveTo(0, leftStart + Offset(-24f, 14f), delayMillis = 120)
            moveTo(1, rightStart + Offset(-24f, 14f), delayMillis = 120)
            up(0)
            up(1)
        }
        composeRule.waitForIdle()

        canvas.performTouchInput {
            doubleClick(center)
        }
        waitForZoomIndicator(visible = false)
    }

    private fun waitForZoomIndicator(visible: Boolean) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("双指移动", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty() == visible
        }
    }
}
