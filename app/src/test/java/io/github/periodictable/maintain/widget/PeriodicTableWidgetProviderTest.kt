package io.github.periodictable.maintain.widget

import io.github.periodictable.maintain.widget.PeriodicTableWidgetProvider.Companion.dailyElementIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class PeriodicTableWidgetProviderTest {
    @Test
    fun utcEpochMapsToTheFirstElement() {
        assertEquals(
            0,
            dailyElementIndex(
                timestampMillis = 0L,
                timeZone = TimeZone.getTimeZone("UTC"),
                elementCount = 118,
            ),
        )
    }

    @Test
    fun fixedLocalDateUsesStableElementIndex() {
        val timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        val timestamp = localNoonMillis(
            timeZone,
            year = 2026,
            month = java.util.Calendar.JANUARY,
            day = 15,
        )

        assertEquals(54, dailyElementIndex(timestamp, timeZone, 118))
    }

    @Test
    fun localMidnightAdvancesTheDailyElement() {
        val shanghai = TimeZone.getTimeZone("Asia/Shanghai")
        val kiritimati = TimeZone.getTimeZone("Pacific/Kiritimati")
        val sydney = TimeZone.getTimeZone("Australia/Sydney")
        val timestamp = java.util.Calendar.getInstance(sydney).apply {
            set(2026, java.util.Calendar.JANUARY, 15, 23, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val beforeIndex = dailyElementIndex(timestamp, shanghai, 118)
        val afterIndex = dailyElementIndex(timestamp, kiritimati, 118)
        val nextDayIndex = dailyElementIndex(timestamp + 86_400_000L, shanghai, 118)

        assertTrue(beforeIndex in 0..117)
        assertTrue(afterIndex in 0..117)
        assertNotEquals(beforeIndex, nextDayIndex)
    }

    @Test
    fun timezoneCanChangeSelectedCalendarDate() {
        val timestamp = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, java.util.Calendar.JANUARY, 15, 23, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val shanghaiIndex = dailyElementIndex(timestamp, TimeZone.getTimeZone("Asia/Shanghai"), 118)
        val newYorkIndex = dailyElementIndex(timestamp, TimeZone.getTimeZone("America/New_York"), 118)

        assertTrue(shanghaiIndex in 0..117)
        assertTrue(newYorkIndex in 0..117)
        assertEquals(1, Math.floorMod(shanghaiIndex - newYorkIndex, 118))
    }

    @Test
    fun nonLeapYearBoundaryAdvancesExactlyOneElement() {
        val timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        val lastDay = localNoonMillis(timeZone, 2026, java.util.Calendar.DECEMBER, 31)
        val firstDay = localNoonMillis(timeZone, 2027, java.util.Calendar.JANUARY, 1)

        val previousIndex = dailyElementIndex(lastDay, timeZone, 118)
        val nextIndex = dailyElementIndex(firstDay, timeZone, 118)

        assertEquals(1, Math.floorMod(nextIndex - previousIndex, 118))
    }

    @Test
    fun leapYearBoundaryAdvancesExactlyOneElement() {
        val timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        val lastDay = localNoonMillis(timeZone, 2028, java.util.Calendar.DECEMBER, 31)
        val firstDay = localNoonMillis(timeZone, 2029, java.util.Calendar.JANUARY, 1)

        val previousIndex = dailyElementIndex(lastDay, timeZone, 118)
        val nextIndex = dailyElementIndex(firstDay, timeZone, 118)

        assertEquals(1, Math.floorMod(nextIndex - previousIndex, 118))
    }

    @Test
    fun nextMidnightIsInTheFutureAndLandsOnLocalMidnight() {
        val timeZone = TimeZone.getTimeZone("Asia/Shanghai")
        val midday = localNoonMillis(timeZone, 2026, java.util.Calendar.DECEMBER, 31)

        val nextMidnight = PeriodicTableWidgetProvider.nextLocalMidnight(midday, timeZone)
        val calendar = java.util.Calendar.getInstance(timeZone).apply {
            timeInMillis = nextMidnight
        }

        assertTrue(nextMidnight > midday)
        assertEquals(2027, calendar.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.JANUARY, calendar.get(java.util.Calendar.MONTH))
        assertEquals(1, calendar.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(0, calendar.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(0, calendar.get(java.util.Calendar.MINUTE))
        assertEquals(0, calendar.get(java.util.Calendar.SECOND))
        assertEquals(0, calendar.get(java.util.Calendar.MILLISECOND))
    }

    @Test
    fun nextMidnightAccountsForDaylightSavingFallBack() {
        val timeZone = TimeZone.getTimeZone("America/New_York")
        val afterMidnightBeforeFallBack = java.util.Calendar.getInstance(timeZone).apply {
            clear()
            set(2026, java.util.Calendar.NOVEMBER, 1, 0, 30, 0)
        }.timeInMillis

        val nextMidnight = PeriodicTableWidgetProvider.nextLocalMidnight(
            afterMidnightBeforeFallBack,
            timeZone,
        )
        val calendar = java.util.Calendar.getInstance(timeZone).apply {
            timeInMillis = nextMidnight
        }

        assertEquals(
            24 * 60 * 60 * 1000L + 30 * 60 * 1000L,
            nextMidnight - afterMidnightBeforeFallBack,
        )
        assertEquals(java.util.Calendar.NOVEMBER, calendar.get(java.util.Calendar.MONTH))
        assertEquals(2, calendar.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(0, calendar.get(java.util.Calendar.HOUR_OF_DAY))
    }

    private fun localNoonMillis(
        timeZone: TimeZone,
        year: Int,
        month: Int,
        day: Int,
    ): Long = java.util.Calendar.getInstance(timeZone).apply {
        clear()
        set(year, month, day, 12, 0, 0)
    }.timeInMillis
}
