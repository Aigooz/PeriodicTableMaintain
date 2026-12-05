package io.github.periodictable.maintain.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenNavigationTest {
    @Test
    fun calculatorReturnsToItsLaunchingMainScreen() {
        assertEquals(AppScreen.CHEMISTRY, calculatorReturnTarget(AppScreen.CHEMISTRY, false))
        assertEquals(AppScreen.SAVED, calculatorReturnTarget(AppScreen.SAVED, false))
        assertEquals(AppScreen.ABOUT, calculatorReturnTarget(AppScreen.ABOUT, false))
        assertEquals(AppScreen.TABLE, calculatorReturnTarget(AppScreen.TABLE, false))
    }

    @Test
    fun toolScreensReturnToSettingsChemistryOrTheirDetailOrigin() {
        assertEquals(AppScreen.ABOUT, toolReturnTarget(AppScreen.ABOUT, false))
        assertEquals(AppScreen.CHEMISTRY, toolReturnTarget(AppScreen.CHEMISTRY, false))
        assertEquals(AppScreen.DETAIL, toolReturnTarget(AppScreen.DETAIL, true))
        assertEquals(AppScreen.TABLE, toolReturnTarget(AppScreen.COMPARE, false))
    }

    @Test
    fun routesWithMissingElementFallBackToTheTable() {
        assertEquals(AppScreen.TABLE, calculatorReturnTarget(AppScreen.DETAIL, false))
        assertEquals(AppScreen.TABLE, toolReturnTarget(AppScreen.DETAIL, false))
    }
}
