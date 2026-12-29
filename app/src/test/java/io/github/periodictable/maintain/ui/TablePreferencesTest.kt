package io.github.periodictable.maintain.ui

import io.github.periodictable.maintain.data.ElementSortField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TablePreferencesTest {
    @Test
    fun defaultsToIupacWithBothFBlockRowsExpanded() {
        val preferences = PeriodicTablePreferences.fromStorageString(null)

        assertEquals(PeriodicTableForm.IUPAC, preferences.form)
        assertTrue(preferences.lanthanidesExpanded)
        assertTrue(preferences.actinidesExpanded)
        assertEquals(PeriodicTablePreferences.DEFAULT_ZOOM, preferences.zoom)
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
        val belowMinimum = PeriodicTablePreferences(zoom = 0.1f).normalized()
        val aboveMaximum = PeriodicTablePreferences(zoom = 10f).normalized()
        val invalid = PeriodicTablePreferences(zoom = Float.NaN).normalized()

        assertEquals(0.6f, belowMinimum.zoom)
        assertEquals(5f, aboveMaximum.zoom)
        assertEquals(PeriodicTablePreferences.MAX_ZOOM, aboveMaximum.zoom)
        assertFalse(invalid.zoom.isNaN())
        assertEquals(PeriodicTablePreferences.DEFAULT_ZOOM, invalid.zoom)
    }

    @Test
    fun malformedStorageFallsBackPerFieldWithoutDiscardingValidChoices() {
        val preferences = PeriodicTablePreferences.fromStorageString(
            "v=999;form=short;metric=unknown;lanthanides=maybe;" +
                "actinides=no;sort=NOT_A_SORT;sortAscending=no;zoom=NaN",
        )

        assertEquals(PeriodicTableForm.SHORT, preferences.form)
        assertEquals(ElementCellMetric.NONE, preferences.cellMetric)
        assertTrue(preferences.lanthanidesExpanded)
        assertFalse(preferences.actinidesExpanded)
        assertNull(preferences.sortField)
        assertFalse(preferences.sortAscending)
        assertEquals(PeriodicTablePreferences.DEFAULT_ZOOM, preferences.zoom)
    }

    @Test
    fun normalizedPreferencePayloadChangesOnlyOutOfRangeZoom() {
        val preferences = PeriodicTablePreferences(
            form = PeriodicTableForm.GROUPED,
            cellMetric = ElementCellMetric.DENSITY,
            lanthanidesExpanded = false,
            actinidesExpanded = true,
            sortField = ElementSortField.DENSITY,
            sortAscending = false,
            zoom = -10f,
        )

        val normalized = preferences.normalized()

        assertEquals(preferences.copy(zoom = PeriodicTablePreferences.MIN_ZOOM), normalized)
    }
}
