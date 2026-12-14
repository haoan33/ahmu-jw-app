package com.haoan.ahmujw.ui.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.data.local.db.AhmuDatabase
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.schedule.WidgetScheduleResolver
import com.haoan.ahmujw.ui.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Coordinates background wake-ups for live class reminders, exam reminders,
 * and automatic WakeUp-style widget rollovers when today's classes finish.
 */
object ClassReminderScheduler {

    const val ACTION_REFRESH_CLASS_REMINDER = "com.haoan.ahmujw.ACTION_REFRESH_CLASS_REMINDER"
    private const val ALARM_REQUEST_CODE = 20262

    suspend fun refreshFromDatabaseAndSchedule(context: Context) {
        val appContext = context.applicationContext
        val prefs = EncryptedSessionStore(appContext).preferencesFlow.first()
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)
        val dao = AhmuDatabase.getInstance(appContext).academicDao()

        val entities = runCatching {
            dao.observeCoursesInRange(today.toString(), tomorrow.toString()).first()
        }.getOrDefault(emptyList())

        val courses = entities.map { c ->
            CourseScheduleItem(
                lessonId = c.lessonId,
                lessonNo = c.lessonNo,
                courseCode = c.courseCode,
                courseName = c.courseName,
                date = c.date,
                startUnit = c.startUnit,
                endUnit = c.endUnit,
                startTime = c.startTime,
                endTime = c.endTime,
                roomName = c.roomName,
                buildingName = c.buildingName,
                fullAddress = c.fullAddress,
                teacherNames = c.teacherNamesJoined.split("|").filter(String::isNotBlank),
                weeksText = c.weeksText,
                weekState = c.weekState
            )
        }

        val nextClassWake = LiveClassNotificationManager.updateFromCourses(
            context = appContext,
            courses = courses,
            enabled = prefs.liveClassReminderEnabled,
            preClassMinutes = prefs.preClassReminderMinutes,
            now = now
        )

        // Update upcoming exam reminder
        val semesters = runCatching { dao.observeSemesters().first() }.getOrDefault(emptyList())
        val currentSem = semesters.firstOrNull { it.isCurrent } ?: semesters.firstOrNull()
        val upcomingExamPair = if (currentSem != null && prefs.examReminderEnabled) {
            val exams = runCatching { dao.observeExamTasks(currentSem.id).first() }.getOrDefault(emptyList())
            exams.filter { !it.finished }
                .mapNotNull { e ->
                    val date = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                    if (date.isBefore(today)) return@mapNotNull null
                    val item = ExamTaskItem(
                        examTaskId = e.examTaskId,
                        lessonId = e.lessonId,
                        lessonNo = e.lessonNo,
                        courseCode = e.courseCode,
                        courseName = e.courseName,
                        date = e.date,
                        timeStart = e.timeStart,
                        timeEnd = e.timeEnd,
                        placeName = e.placeName,
                        examType = e.examType,
                        examTypeName = e.examTypeName,
                        finished = e.finished
                    )
                    item to ChronoUnit.DAYS.between(today, date)
                }
                .minByOrNull { it.second }
        } else {
            null
        }
        LiveClassNotificationManager.updateExamReminder(
            context = appContext,
            upcomingExam = upcomingExamPair?.first,
            daysLeft = upcomingExamPair?.second,
            enabled = prefs.examReminderEnabled
        )

        // Refresh desktop widgets so they roll over to tomorrow as soon as today's classes finish
        WidgetUpdater.updateAllWidgets(appContext)

        if (!prefs.backgroundReminderWakeEnabled) {
            scheduleWakeUpAt(appContext, null)
            return
        }

        val todayCourses = courses.filter { it.date == today.toString() }
        val widgetTransition = WidgetScheduleResolver.nextWidgetTransitionAt(
            todayCourses = todayCourses,
            now = now,
            tomorrowSwitchHour = prefs.widgetStyle.tomorrowSwitchHour
        )
        val earliestWake = listOfNotNull(nextClassWake, widgetTransition).minOrNull()
        scheduleWakeUpAt(appContext, earliestWake)
    }

    fun scheduleWakeUpAt(context: Context, wakeUpAt: LocalDateTime?) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildAlarmPendingIntent(appContext)
        alarmManager.cancel(pending)

        if (wakeUpAt == null) return

        val triggerAtMs = wakeUpAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            .coerceAtLeast(System.currentTimeMillis() + 5_000L)

        if (alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
        }
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ClassReminderReceiver::class.java).apply {
            action = ACTION_REFRESH_CLASS_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Lightweight wake-up receiver triggered by [AlarmManager], device reboot, or app upgrade.
 */
class ClassReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AhmuJw:ClassReminderWake")?.apply {
                acquire(10_000L)
            }
        }.getOrNull()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                ClassReminderScheduler.refreshFromDatabaseAndSchedule(context)
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                }
                pendingResult.finish()
            }
        }
    }
}
