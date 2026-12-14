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
import com.haoan.ahmujw.domain.schedule.ClassReminderPolicy
import com.haoan.ahmujw.domain.schedule.NextOrCurrentCourse
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class LiveNotificationDiagnostic(
    val hasNotificationPermission: Boolean,
    val isAndroid16OrAbove: Boolean,
    val canPostPromoted: Boolean?,
    val promotableBySystem: Boolean?,
    val canScheduleExactAlarms: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val isTestPreviewActive: Boolean
)

/**
 * Manages class reminder notifications using Android 16+ Promoted Live Updates
 * (`NotificationCompat.ProgressStyle` + `setRequestPromotedOngoing(true)`), backed by
 * persistent test-preview state and minute-by-minute [ClassReminderScheduler] updates.
 */
object LiveClassNotificationManager {

    private const val CHANNEL_ID = "ahmu_live_class_channel"
    private const val CHANNEL_NAME = "上课实况提醒"
    private const val NOTIFICATION_ID = 20261

    private const val PREFS_NAME = "ahmu_live_reminder_prefs"
    private const val KEY_TEST_ACTIVE = "test_active"
    private const val KEY_TEST_START_MS = "test_start_ms"
    private const val KEY_TEST_END_MS = "test_end_ms"
    private const val KEY_TEST_TITLE = "test_title"
    private const val KEY_TEST_ROOM = "test_room"
    private const val KEY_TEST_TEACHER = "test_teacher"

    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

    @Volatile
    private var cachedAppBadgeBitmap: Bitmap? = null

    fun isTestPreviewActive(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_TEST_ACTIVE, false)) return false
        val endMs = prefs.getLong(KEY_TEST_END_MS, 0L)
        if (System.currentTimeMillis() >= endMs) {
            clearStoredTestPreview(context)
            return false
        }
        return true
    }

    fun getActiveTestCourse(context: Context): CourseScheduleItem? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_TEST_ACTIVE, false)) return null
        val startMs = prefs.getLong(KEY_TEST_START_MS, 0L)
        val endMs = prefs.getLong(KEY_TEST_END_MS, 0L)
        if (System.currentTimeMillis() >= endMs || startMs <= 0L || endMs <= startMs) {
            clearStoredTestPreview(context)
            return null
        }
        val zone = ZoneId.systemDefault()
        val startDt = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDateTime()
        val endDt = Instant.ofEpochMilli(endMs).atZone(zone).toLocalDateTime()
        return CourseScheduleItem(
            lessonId = -1L,
            lessonNo = "DEMO",
            courseCode = "DEMO",
            courseName = prefs.getString(KEY_TEST_TITLE, null) ?: "药理学（测试演示）",
            date = startDt.toLocalDate().toString(),
            startUnit = 3,
            endUnit = 4,
            startTime = startDt.toLocalTime().format(TIME_FMT),
            endTime = endDt.toLocalTime().format(TIME_FMT),
            roomName = prefs.getString(KEY_TEST_ROOM, null) ?: "知源楼南 · C301",
            buildingName = "",
            fullAddress = "",
            teacherNames = listOf(prefs.getString(KEY_TEST_TEACHER, null) ?: "王老师"),
            weeksText = "演示",
            weekState = ""
        )
    }

    fun updateFromCourses(
        context: Context,
        courses: List<CourseScheduleItem>,
        now: LocalDateTime = LocalDateTime.now()
    ): LocalDateTime? {
        val testCourse = getActiveTestCourse(context)
        val effectiveCourses = if (testCourse != null) listOf(testCourse) else courses
        val plan = ClassReminderPolicy.evaluate(effectiveCourses, now)
        postReminderInternal(
            context = context,
            nextOrCurrent = plan.activeReminder,
            progressPercentOverride = plan.elapsedPercent
        )
        return plan.nextWakeUpAt
    }

    fun triggerTestReminder(context: Context, isOngoing: Boolean): LiveNotificationDiagnostic {
        val now = LocalDateTime.now().withSecond(0).withNano(0)
        val zone = ZoneId.systemDefault()
        val startDt = if (isOngoing) now.minusMinutes(25) else now.plusMinutes(12)
        val endDt = if (isOngoing) now.plusMinutes(20) else now.plusMinutes(102)

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_TEST_ACTIVE, true)
            .putLong(KEY_TEST_START_MS, startDt.atZone(zone).toInstant().toEpochMilli())
            .putLong(KEY_TEST_END_MS, endDt.atZone(zone).toInstant().toEpochMilli())
            .putString(KEY_TEST_TITLE, if (isOngoing) "药理学（测试演示）" else "内科学（测试演示）")
            .putString(KEY_TEST_ROOM, if (isOngoing) "知源楼南 · C301" else "实验教学中心2区 · 302")
            .putString(KEY_TEST_TEACHER, if (isOngoing) "王老师" else "李老师")
            .apply()

        val testCourse = getActiveTestCourse(context)
        val plan = ClassReminderPolicy.evaluate(listOfNotNull(testCourse), LocalDateTime.now())
        val built = postReminderInternal(
            context = context,
            nextOrCurrent = plan.activeReminder,
            progressPercentOverride = plan.elapsedPercent
        )
        ClassReminderScheduler.scheduleWakeUpAt(context, plan.nextWakeUpAt)
        return inspectDiagnostic(context, built)
    }

    fun clearTestPreviewAndRestore(
        context: Context,
        realCourses: List<CourseScheduleItem>
    ): LiveNotificationDiagnostic {
        clearStoredTestPreview(context)
        val plan = ClassReminderPolicy.evaluate(realCourses, LocalDateTime.now())
        val built = postReminderInternal(
            context = context,
            nextOrCurrent = plan.activeReminder,
            progressPercentOverride = plan.elapsedPercent
        )
        ClassReminderScheduler.scheduleWakeUpAt(context, plan.nextWakeUpAt)
        return inspectDiagnostic(context, built)
    }

    private fun clearStoredTestPreview(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_TEST_ACTIVE, false)
            .apply()
    }

    fun inspectDiagnostic(
        context: Context,
        lastBuiltNotification: Notification? = null
    ): LiveNotificationDiagnostic {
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
        val promotable = if (isA16 && lastBuiltNotification != null) {
            runCatching {
                Notification::class.java
                    .getMethod("hasPromotableCharacteristics")
                    .invoke(lastBuiltNotification) as? Boolean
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
            promotableBySystem = promotable,
            canScheduleExactAlarms = exactAlarmAllowed,
            isIgnoringBatteryOptimizations = ignoringBattery,
            isTestPreviewActive = isTestPreviewActive(context)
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
        nextOrCurrent: NextOrCurrentCourse?,
        progressPercentOverride: Int
    ): Notification? {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return null
        ensureChannel(manager)

        if (nextOrCurrent == null) {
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

        val item = nextOrCurrent.course
        val title = if (nextOrCurrent.isOngoing) {
            "正在上课 · ${item.courseName}"
        } else {
            "即将上课 · ${item.courseName}"
        }

        // Classroom first so students see where to go immediately
        val detailLine = buildString {
            if (item.roomName.isNotBlank()) {
                append(item.roomName)
                append(" · ")
            }
            append(item.startTime)
            append("–")
            append(item.endTime)
            if (item.teacherNames.isNotEmpty()) {
                append(" · ")
                append(item.teacherNames.joinToString("/"))
            }
        }

        val shortText = if (nextOrCurrent.isOngoing) {
            "余${nextOrCurrent.minutesUntilBoundary}分"
        } else {
            "${nextOrCurrent.minutesUntilBoundary}分后"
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
            nextOrCurrent.isOngoing && nextOrCurrent.minutesUntilBoundary <= 10 -> Color.parseColor("#10B981")
            nextOrCurrent.isOngoing -> Color.parseColor("#2563EB")
            else -> Color.parseColor("#38BDF8")
        }
        val trackColor = Color.parseColor("#64748B")

        // Omit setProgressTrackerIcon so ColorOS renders a clean symmetrical capsule progress bar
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
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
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
}
