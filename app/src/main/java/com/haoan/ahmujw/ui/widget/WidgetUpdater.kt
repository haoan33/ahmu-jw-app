package com.haoan.ahmujw.ui.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

/**
 * Triggers refreshes across all three home-screen Glance widgets (2x2, 4x2, 4x4).
 */
object WidgetUpdater {
    suspend fun updateAllWidgets(context: Context) {
        runCatching { NextClassWidget().updateAll(context) }
        runCatching { TodayClassesWidget().updateAll(context) }
        runCatching { WeekScheduleWidget().updateAll(context) }
    }
}
