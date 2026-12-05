package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.ElementSortField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TablePreferencesTest {
    @Test
    fun defaultsToIupacWithBothFBlockRowsExpanded() {
        val preferences = PeriodicTablePreferences.fromStorageString(null)

        assertEquals(PeriodicTableForm.IUPAC, preferences.form)
        assertTrue(preferences.lanthanidesExpanded)
        assertTrue(preferences.actinidesExpanded)
    }

    @Test
    fun savesAndRestoresCollapsedRowsAndOtherTablePreferences() {
        val preferences = PeriodicTablePreferences(
            form = PeriodicTableForm.SHORT,
            cellMetric = ElementCellMetric.ATOMIC_MASS,
            lanthanidesExpanded = false,
            actinidesExpanded = false,
            sortField = ElementSortField.LIQUID_DENSITY,
            sortAscending = false,
            zoom = 1.65f,
        )

        assertEquals(
            preferences,
            PeriodicTablePreferences.fromStorageString(preferences.toStorageString()),
        )
    }

    @Test
    fun invalidZoomValuesAreClampedAndNonFiniteValuesReset() {
        val aboveMaximum = PeriodicTablePreferences(zoom = 10f).normalized()
        val invalid = PeriodicTablePreferences(zoom = Float.NaN).normalized()

        assertEquals(PeriodicTablePreferences.MAX_ZOOM, aboveMaximum.zoom)
        assertFalse(invalid.zoom.isNaN())
        assertEquals(PeriodicTablePreferences.DEFAULT_ZOOM, invalid.zoom)
    }
}
