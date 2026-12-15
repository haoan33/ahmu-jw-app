package com.haoan.ahmujw.ui.notification

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.haoan.ahmujw.MainActivity
import com.haoan.ahmujw.R
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.schedule.ActiveLiveReminder
import com.haoan.ahmujw.domain.schedule.ClassReminderPlan
import com.haoan.ahmujw.domain.schedule.ClassReminderPolicy
import com.haoan.ahmujw.domain.schedule.LiveReminderKind
import java.time.LocalDateTime
import java.time.ZoneId

data class LiveNotificationDiagnostic(
    val hasNotificationPermission: Boolean,
    val isAndroid16OrAbove: Boolean,
    val canPostPromoted: Boolean?,
    val canScheduleExactAlarms: Boolean,
    val isIgnoringBatteryOptimizations: Boolean
)

/**
 * Manages class reminder notifications (Android 16+ Live Updates / ColorOS Fluid Cloud)
 * and upcoming exam reminders, plus system permission diagnostics and settings launchers.
 */
object LiveClassNotificationManager {

    private const val CHANNEL_ID = "ahmu_live_class_channel"
    private const val CHANNEL_NAME = "上课实况提醒"
    private const val NOTIFICATION_ID = 20261

    private const val EXAM_CHANNEL_ID = "ahmu_exam_reminder_channel"
    private const val EXAM_CHANNEL_NAME = "近期考试提醒"
    private const val EXAM_NOTIFICATION_ID = 20263

    @Volatile
    private var cachedAppBadgeBitmap: Bitmap? = null

    fun updateFromCourses(
        context: Context,
        courses: List<CourseScheduleItem>,
        enabled: Boolean,
        preClassMinutes: Int = 60,
        now: LocalDateTime = LocalDateTime.now(),
        customSchedules: List<CustomScheduleItem> = emptyList()
    ): LocalDateTime? = updateFromCoursesWithPlan(
        context = context,
        courses = courses,
        enabled = enabled,
        preClassMinutes = preClassMinutes,
        now = now,
        customSchedules = customSchedules
    ).nextWakeUpAt

    fun updateFromCoursesWithPlan(
        context: Context,
        courses: List<CourseScheduleItem>,
        enabled: Boolean,
        preClassMinutes: Int = 60,
        now: LocalDateTime = LocalDateTime.now(),
        customSchedules: List<CustomScheduleItem> = emptyList()
    ): ClassReminderPlan {
        if (!enabled) {
            cancelClassReminder(context)
            return ClassReminderPlan(activeReminder = null, elapsedPercent = 0, nextWakeUpAt = null)
        }
        val plan = ClassReminderPolicy.evaluate(
            courses = courses,
            now = now,
            preClassWindowMinutes = preClassMinutes.toLong(),
            customSchedules = customSchedules
        )
        val boundaryEpochMs = plan.boundaryTime
            ?.atZone(ZoneId.systemDefault())
            ?.toInstant()
            ?.toEpochMilli()
        postReminderInternal(
            context = context,
            reminder = plan.activeLiveReminder,
            progressPercentOverride = plan.elapsedPercent,
            boundaryEpochMs = boundaryEpochMs
        )
        return plan
    }

    fun cancelClassReminder(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.cancel(NOTIFICATION_ID)
    }

    fun updateExamReminder(
        context: Context,
        upcomingExam: ExamTaskItem?,
        daysLeft: Long?,
        enabled: Boolean
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (!enabled || upcomingExam == null || daysLeft == null || daysLeft !in 0L..3L) {
            manager.cancel(EXAM_NOTIFICATION_ID)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureExamChannel(manager)

        val dayLabel = when (daysLeft) {
            0L -> "今天"
            1L -> "明天"
            else -> "${daysLeft}天后"
        }
        val detail = buildString {
            append("${upcomingExam.date} ${upcomingExam.timeStart}–${upcomingExam.timeEnd}")
            if (upcomingExam.placeName.isNotBlank()) {
                append(" · ${upcomingExam.placeName}")
            }
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, EXAM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_class)
            .setColor(Color.parseColor("#D97706"))
            .setContentTitle("考试提醒（$dayLabel）· ${upcomingExam.courseName}")
            .setContentText(detail)
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        getAppBadgeBitmap(context)?.let { builder.setLargeIcon(it) }
        manager.notify(EXAM_NOTIFICATION_ID, builder.build())
    }

    fun inspectDiagnostic(context: Context): LiveNotificationDiagnostic {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

        val hasPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val isA16 = Build.VERSION.SDK_INT >= 36
        val canPromote = if (isA16 && manager != null) {
            runCatching {
                NotificationManager::class.java
                    .getMethod("canPostPromotedNotifications")
                    .invoke(manager) as? Boolean
            }.getOrNull()
        } else {
            null
        }
        val exactAlarmAllowed = alarmManager?.canScheduleExactAlarms() ?: false
        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return LiveNotificationDiagnostic(
            hasNotificationPermission = hasPerm,
            isAndroid16OrAbove = isA16,
            canPostPromoted = canPromote,
            canScheduleExactAlarms = exactAlarmAllowed,
            isIgnoringBatteryOptimizations = ignoringBattery
        )
    }

    fun openPromotionOrNotificationSettings(context: Context) {
        val packageName = context.packageName
        if (Build.VERSION.SDK_INT >= 36) {
            val promoIntent = Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(promoIntent) }.isSuccess) {
                return
            }
        }
        val appNotifIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(appNotifIntent) }
    }

    fun openNotificationSettings(context: Context) {
        val appNotifIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(appNotifIntent) }
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun openBatteryKeepAliveSettings(context: Context) {
        val colorOsStartup = Intent().apply {
            setClassName(
                "com.coloros.safecenter",
                "com.coloros.safecenter.permission.startup.StartupAppListActivity"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(colorOsStartup) }.isSuccess) {
            return
        }
        val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(batteryIntent) }.isFailure) {
            val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(detailsIntent) }
        }
    }

    private fun postReminderInternal(
        context: Context,
        reminder: ActiveLiveReminder?,
        progressPercentOverride: Int,
        boundaryEpochMs: Long? = null
    ): Notification? {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return null
        ensureChannel(manager)

        if (reminder == null) {
            manager.cancel(NOTIFICATION_ID)
            return null
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return null
        }

        val isSchedule = reminder.kind == LiveReminderKind.CUSTOM_SCHEDULE
        val title = when {
            isSchedule && reminder.isOngoing -> "日程进行中 · ${reminder.title}"
            isSchedule -> "即将开始 · ${reminder.title}"
            reminder.isOngoing -> "正在上课 · ${reminder.title}"
            else -> "即将上课 · ${reminder.title}"
        }

        val detailLine = if (isSchedule) {
            listOfNotNull(
                reminder.extraLabel.takeIf { it.isNotBlank() },
                reminder.startTime.takeIf { it.isNotBlank() },
                reminder.place.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
        } else {
            buildString {
                if (reminder.place.isNotBlank()) {
                    append(reminder.place)
                    append(" · ")
                }
                append(reminder.startTime)
                append("–")
                append(reminder.endTime)
                if (reminder.extraLabel.isNotBlank()) {
                    append(" · ")
                    append(reminder.extraLabel)
                }
            }
        }

        val shortText = if (reminder.isOngoing) {
            "余${reminder.minutesUntilBoundary}分"
        } else {
            "${reminder.minutesUntilBoundary}分后"
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val progressPercent = progressPercentOverride.coerceIn(5, 99)
        val activeColor = when {
            isSchedule -> Color.parseColor("#10B981")
            reminder.isOngoing && reminder.minutesUntilBoundary <= 10 -> Color.parseColor("#10B981")
            reminder.isOngoing -> Color.parseColor("#2563EB")
            else -> Color.parseColor("#38BDF8")
        }
        val trackColor = Color.parseColor("#64748B")

        val progressStyle = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(progressPercent)
            .setProgressSegments(
                listOf(
                    NotificationCompat.ProgressStyle.Segment(progressPercent.coerceAtLeast(1))
                        .setColor(activeColor),
                    NotificationCompat.ProgressStyle.Segment((100 - progressPercent).coerceAtLeast(1))
                        .setColor(trackColor)
                )
            )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_class)
            .setColor(activeColor)
            .setContentTitle(title)
            .setContentText(detailLine)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setRequestPromotedOngoing(true)
            .setShortCriticalText(shortText)
            .setStyle(progressStyle)

        if (boundaryEpochMs != null) {
            builder
                .setWhen(boundaryEpochMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }

        getAppBadgeBitmap(context)?.let { badge ->
            builder.setLargeIcon(badge)
        }

        builder.extras.putBoolean("android.requestPromotedOngoing", true)

        val built = builder.build()
        manager.notify(NOTIFICATION_ID, built)
        return built
    }

    private fun getAppBadgeBitmap(context: Context): Bitmap? {
        cachedAppBadgeBitmap?.let { return it }
        val bmp = runCatching {
            val sizePx = 128
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val corner = sizePx * 0.24f
            val clipPath = Path().apply {
                addRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), corner, corner, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)

            ContextCompat.getDrawable(context, R.drawable.ic_launcher_background)?.let { bg ->
                bg.setBounds(0, 0, sizePx, sizePx)
                bg.draw(canvas)
            }
            ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.let { fg ->
                val inset = -(sizePx * 0.16f).toInt()
                fg.setBounds(inset, inset, sizePx - inset, sizePx - inset)
                fg.draw(canvas)
            }
            out
        }.getOrNull()
        if (bmp != null) {
            cachedAppBadgeBitmap = bmp
        }
        return bmp
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "显示下一节课或当前正在进行课程的实时倒计时"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun ensureExamChannel(manager: NotificationManager) {
        if (manager.getNotificationChannel(EXAM_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            EXAM_CHANNEL_ID,
            EXAM_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "考前 3 天内温和提醒即将到来的考试"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }
}
