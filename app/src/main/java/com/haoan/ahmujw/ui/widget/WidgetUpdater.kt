package com.haoan.ahmujw.ui.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Triggers sequential, receiver-isolated refreshes across all three home-screen Glance widgets.
 * Queries AppWidgetManager per exact Receiver ComponentName to guarantee 2x2, 4x2, and 4x4
 * instances never overwrite one another, and serializes updates with a Mutex.
 */
object WidgetUpdater {
    private val updateMutex = Mutex()

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        updateMutex.withLock {
            val appWidgetManager = AppWidgetManager.getInstance(appContext)
            val glanceManager = GlanceAppWidgetManager(appContext)

            updateReceiverWidgets(appContext, appWidgetManager, glanceManager, NextClassWidgetReceiver::class.java, NextClassWidget())
            updateReceiverWidgets(appContext, appWidgetManager, glanceManager, TodayClassesWidgetReceiver::class.java, TodayClassesWidget())
            updateReceiverWidgets(appContext, appWidgetManager, glanceManager, WeekScheduleWidgetReceiver::class.java, WeekScheduleWidget())
        }
    }

    private suspend fun updateReceiverWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        glanceManager: GlanceAppWidgetManager,
        receiverClass: Class<*>,
        widget: GlanceAppWidget
    ) {
        val appWidgetIds = runCatching {
            appWidgetManager.getAppWidgetIds(ComponentName(context, receiverClass))
        }.getOrDefault(IntArray(0))

        for (appWidgetId in appWidgetIds) {
            runCatching {
                val glanceId = glanceManager.getGlanceIdBy(appWidgetId)
                widget.update(context, glanceId)
            }
        }
    }
}
