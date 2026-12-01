package io.github.periodictable.maintain.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.widget.RemoteViews
import io.github.periodictable.maintain.MainActivity
import io.github.periodictable.maintain.R
import io.github.periodictable.maintain.data.ElementRepository
import io.github.periodictable.maintain.widget.WidgetContract.ACTION_OPEN_ELEMENT
import io.github.periodictable.maintain.widget.WidgetContract.ACTION_REFRESH_WIDGET
import io.github.periodictable.maintain.widget.WidgetContract.ELEMENT_NUMBER_EXTRA
import java.util.Calendar
import java.util.TimeZone

class PeriodicTableWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        // Renew the retry chain even if assets are temporarily unreadable.
        runCatching { scheduleNextMidnight(context.applicationContext) }
        val repository = ElementRepository(context.applicationContext)
        val elements = runCatching { repository.elements }.getOrNull() ?: return
        if (elements.size != 118) return
        val dayIndex = dailyElementIndex(
            timestampMillis = System.currentTimeMillis(),
            timeZone = TimeZone.getDefault(),
            elementCount = elements.size,
        )
        appWidgetIds.forEach { widgetId ->
            updateWidget(
                context = context,
                manager = manager,
                widgetId = widgetId,
                element = elements[dayIndex],
            )
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        val repository = ElementRepository(context.applicationContext)
        val elements = runCatching { repository.elements }.getOrNull() ?: return
        if (elements.size != 118) return
        val dayIndex = dailyElementIndex(
            timestampMillis = System.currentTimeMillis(),
            timeZone = TimeZone.getDefault(),
            elementCount = elements.size,
        )
        updateWidget(context, manager, widgetId, elements[dayIndex])
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_WIDGET -> updateAllWidgets(context)
            Intent.ACTION_BOOT_COMPLETED -> updateAllWidgets(context)
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> updateAllWidgets(context)
        }
    }

    override fun onEnabled(context: Context) {
        scheduleNextMidnight(context.applicationContext)
    }

    override fun onDisabled(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.cancel(refreshPendingIntent(context.applicationContext))
    }

    private fun updateAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context.applicationContext)
        val component = ComponentName(
            context.applicationContext,
            PeriodicTableWidgetProvider::class.java,
        )
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isNotEmpty()) {
            onUpdate(context.applicationContext, manager, widgetIds)
        }
    }

    private fun scheduleNextMidnight(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC,
            nextLocalMidnight(
                timestampMillis = System.currentTimeMillis(),
                timeZone = TimeZone.getDefault(),
            ),
            refreshPendingIntent(context),
        )
    }

    private fun refreshPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REFRESH_REQUEST_CODE,
            Intent(context, PeriodicTableWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun updateWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        element: io.github.periodictable.maintain.data.Element,
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_periodic_table)
        val options = manager.getAppWidgetOptions(widgetId)
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val compact = minWidth in 1..149 || minHeight in 1..149
        val minimal = (minWidth in 1..109) || (minHeight in 1..109)
        val userTextScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
        fun textSizeSp(normalSp: Float, compactSp: Float): Float {
            val base = if (compact) compactSp else normalSp
            return base / userTextScale.coerceAtMost(1.35f)
        }
        views.setTextViewTextSize(
            R.id.widget_number,
            TypedValue.COMPLEX_UNIT_SP,
            if (minimal) 8f else textSizeSp(normalSp = 11f, compactSp = 8f),
        )
        views.setTextViewTextSize(
            R.id.widget_symbol,
            TypedValue.COMPLEX_UNIT_SP,
            if (minimal) 18f else textSizeSp(normalSp = 24f, compactSp = 20f),
        )
        views.setTextViewTextSize(
            R.id.widget_name,
            TypedValue.COMPLEX_UNIT_SP,
            if (minimal) 8f else textSizeSp(normalSp = 12f, compactSp = 9f),
        )
        views.setTextViewTextSize(
            R.id.widget_mass,
            TypedValue.COMPLEX_UNIT_SP,
            if (minimal) 7f else textSizeSp(normalSp = 11f, compactSp = 8f),
        )
        views.setTextViewText(R.id.widget_number, element.atomicNumber.toString())
        views.setTextViewText(R.id.widget_symbol, element.symbol)
        views.setTextViewText(R.id.widget_name, element.nameZh)
        views.setTextViewText(
            R.id.widget_mass,
            element.atomicMass.ifBlank { "原子量暂缺" },
        )
        views.setViewVisibility(
            R.id.widget_number,
            if (minimal) android.view.View.GONE else android.view.View.VISIBLE,
        )
        views.setViewVisibility(
            R.id.widget_mass,
            if (minimal) android.view.View.GONE else android.view.View.VISIBLE,
        )
        views.setContentDescription(
            R.id.widget_root,
            "元素 ${element.atomicNumber}，${element.nameZh}，${element.symbol}",
        )
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_ELEMENT
            putExtra(ELEMENT_NUMBER_EXTRA, element.atomicNumber)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            element.atomicNumber,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
        manager.updateAppWidget(widgetId, views)
    }

    companion object {
        fun dailyElementIndex(
            timestampMillis: Long,
            timeZone: TimeZone,
            elementCount: Int,
        ): Int {
            require(elementCount > 0)
            val calendar = Calendar.getInstance(timeZone).apply {
                timeInMillis = timestampMillis
            }
            val offsetMillis = calendar.get(Calendar.ZONE_OFFSET) +
                calendar.get(Calendar.DST_OFFSET)
            val localEpochDay = Math.floorDiv(
                timestampMillis + offsetMillis,
                MILLIS_PER_DAY,
            )
            return Math.floorMod(localEpochDay, elementCount.toLong()).toInt()
        }

        fun nextLocalMidnight(timestampMillis: Long, timeZone: TimeZone): Long {
            val calendar = Calendar.getInstance(timeZone).apply {
                timeInMillis = timestampMillis
            }
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            return calendar.timeInMillis
        }

        private const val REFRESH_REQUEST_CODE = 118
        private const val MILLIS_PER_DAY = 86_400_000L
    }
}
