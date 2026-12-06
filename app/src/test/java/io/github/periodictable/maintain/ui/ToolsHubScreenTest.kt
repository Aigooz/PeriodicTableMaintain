package io.github.periodictable.maintain.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolsHubScreenTest {
    @Test
    fun everyToolsHubDestinationAppearsExactlyOnceInStableSections() {
        val groups = buildToolsHubGroups()
        val destinations = toolsHubDestinations(groups)

        assertEquals(ToolsHubDestination.entries, destinations)
        assertEquals(destinations.size, destinations.distinct().size)
        assertEquals(
            listOf("常用", "化学工具", "应用"),
            groups.map { it.title },
        )
    }

    @Test
    fun actionsAreGroupedForDenseScanning() {
        val groups = buildToolsHubGroups()

        assertEquals(
            listOf(
                ToolsHubDestination.SAVED,
                ToolsHubDestination.CHEMISTRY,
                ToolsHubDestination.CALCULATOR,
            ),
            groups[0].destinations,
        )
        assertEquals(
            listOf(
                ToolsHubDestination.ISOTOPES,
                ToolsHubDestination.REFERENCE_TABLES,
                ToolsHubDestination.REACTIONS,
            ),
            groups[1].destinations,
        )
        assertEquals(
            listOf(
                ToolsHubDestination.SETTINGS,
                ToolsHubDestination.ABOUT_PRIVACY,
            ),
            groups[2].destinations,
        )
    }

    @Test
    fun settingsAndAboutPrivacyMapToDistinctDestinations() {
        assertEquals(
            AppScreen.SETTINGS,
            toolsHubDestinationScreen(ToolsHubDestination.SETTINGS),
        )
        assertEquals(
            AppScreen.ABOUT,
            toolsHubDestinationScreen(ToolsHubDestination.ABOUT_PRIVACY),
        )

        val screens = ToolsHubDestination.entries.map(::toolsHubDestinationScreen)
        assertEquals(screens.size, screens.distinct().size)
    }

    @Test
    fun statusCopyReflectsTheVisibleActionAndGroupCounts() {
        val groups = buildToolsHubGroups()

        assertEquals("8 个入口 · 3 组", toolsHubStatusText(groups))
    }

    @Test
    fun accessibleLabelsAreSpecificAndUnique() {
        val labels = ToolsHubDestination.entries.map { it.accessibilityLabel }

        assertTrue(labels.all { it.startsWith("打开") })
        assertEquals(labels.size, labels.distinct().size)
    }

    @Test
    fun columnCountAdaptsToPhonesTabletsAndLargeText() {
        assertEquals(1, toolsHubColumnCount(320f))
        assertEquals(2, toolsHubColumnCount(360f))
        assertEquals(2, toolsHubColumnCount(599f))
        assertEquals(3, toolsHubColumnCount(600f))
        assertEquals(4, toolsHubColumnCount(960f))
        assertEquals(1, toolsHubColumnCount(360f, fontScale = 1.8f))
        assertEquals(2, toolsHubColumnCount(800f, fontScale = 1.5f))
    }
}
