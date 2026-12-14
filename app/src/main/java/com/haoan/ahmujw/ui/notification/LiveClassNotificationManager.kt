package com.haoan.ahmujw.ui.notification

import android.Manifest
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
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.haoan.ahmujw.MainActivity
import com.haoan.ahmujw.R
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.schedule.NextOrCurrentCourse
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class LiveNotificationDiagnostic(
    val hasNotificationPermission: Boolean,
    val isAndroid16OrAbove: Boolean,
    val canPostPromoted: Boolean?,
    val promotableBySystem: Boolean?,
    val isTestPreviewActive: Boolean
)

/**
 * Manages class reminder notifications using Android 16+ Promoted Live Updates
 * (`NotificationCompat.ProgressStyle` + `setRequestPromotedOngoing(true)`) with seamless
 * fallback on Android 13–15.
 */
object LiveClassNotificationManager {

    private const val CHANNEL_ID = "ahmu_live_class_channel"
    private const val CHANNEL_NAME = "上课实况提醒"
    private const val NOTIFICATION_ID = 20261
    private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")

    @Volatile
    var isTestPreviewActive: Boolean = false
        private set

    @Volatile
    private var cachedAppBadgeBitmap: Bitmap? = null

    fun updateClassReminder(context: Context, nextOrCurrent: NextOrCurrentCourse?) {
        if (isTestPreviewActive) return
        postReminderInternal(context, nextOrCurrent)
    }

    fun triggerTestReminder(context: Context, isOngoing: Boolean): LiveNotificationDiagnostic {
        val now = LocalTime.now()
        val sample = if (isOngoing) {
            val start = now.minusMinutes(25)
            val end = now.plusMinutes(20)
            NextOrCurrentCourse(
                course = CourseScheduleItem(
                    lessonId = -1L,
                    lessonNo = "DEMO-01",
                    courseCode = "DEMO01",
                    courseName = "药理学（测试演示）",
                    date = LocalDate.now().toString(),
                    startUnit = 3,
                    endUnit = 4,
                    startTime = start.format(TIME_FMT),
                    endTime = end.format(TIME_FMT),
                    roomName = "知源楼南 · C301",
                    buildingName = "知源楼-南楼",
                    fullAddress = "知源楼南 C301",
                    teacherNames = listOf("王老师"),
                    weeksText = "演示",
                    weekState = ""
                ),
                isOngoing = true,
                minutesUntilBoundary = 20
            )
        } else {
            val start = now.plusMinutes(12)
            val end = now.plusMinutes(102)
            NextOrCurrentCourse(
                course = CourseScheduleItem(
                    lessonId = -2L,
                    lessonNo = "DEMO-02",
                    courseCode = "DEMO02",
                    courseName = "内科学（测试演示）",
                    date = LocalDate.now().toString(),
                    startUnit = 5,
                    endUnit = 6,
                    startTime = start.format(TIME_FMT),
                    endTime = end.format(TIME_FMT),
                    roomName = "实验教学中心2区 · 302",
                    buildingName = "实验教学中心2区",
                    fullAddress = "实验教学中心2区 302",
                    teacherNames = listOf("李老师"),
                    weeksText = "演示",
                    weekState = ""
                ),
                isOngoing = false,
                minutesUntilBoundary = 12
            )
        }

        isTestPreviewActive = true
        val built = postReminderInternal(context, sample, forceElapsedPercent = if (isOngoing) 56 else 22)
        return inspectDiagnostic(context, built)
    }

    fun clearTestPreviewAndRestore(
        context: Context,
        realNextOrCurrent: NextOrCurrentCourse?
    ): LiveNotificationDiagnostic {
        isTestPreviewActive = false
        postReminderInternal(context, realNextOrCurrent)
        return inspectDiagnostic(context, null)
    }

    fun inspectDiagnostic(
        context: Context,
        lastBuiltNotification: Notification? = null
    ): LiveNotificationDiagnostic {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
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
        return LiveNotificationDiagnostic(
            hasNotificationPermission = hasPerm,
            isAndroid16OrAbove = isA16,
            canPostPromoted = canPromote,
            promotableBySystem = promotable,
            isTestPreviewActive = isTestPreviewActive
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

    private fun postReminderInternal(
        context: Context,
        nextOrCurrent: NextOrCurrentCourse?,
        forceElapsedPercent: Int? = null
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

        // Classroom first so students see where to go immediately on glance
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

        val progressPercent = forceElapsedPercent ?: computeProgressPercent(nextOrCurrent)
        val activeColor = when {
            nextOrCurrent.isOngoing && nextOrCurrent.minutesUntilBoundary <= 10 -> Color.parseColor("#10B981")
            nextOrCurrent.isOngoing -> Color.parseColor("#2563EB")
            else -> Color.parseColor("#38BDF8")
        }
        val trackColor = Color.parseColor("#64748B")

        val progressStyle = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(progressPercent)
            .setProgressTrackerIcon(
                IconCompat.createWithResource(context, R.drawable.ic_notification_tracker)
            )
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
                // Expand adaptive safe-zone foreground slightly so the dual-card emblem fills the badge crisply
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

    private fun computeProgressPercent(target: NextOrCurrentCourse): Int {
        if (!target.isOngoing) {
            return if (target.minutesUntilBoundary <= 15) 22 else 14
        }
        val now = LocalDateTime.now()
        val start = runCatching { LocalTime.parse(target.course.startTime.trim()) }.getOrNull() ?: return 50
        val end = runCatching { LocalTime.parse(target.course.endTime.trim()) }.getOrNull() ?: return 50
        val today = LocalDate.now()
        val startDt = LocalDateTime.of(today, start)
        val endDt = LocalDateTime.of(today, end)
        val totalMin = Duration.between(startDt, endDt).toMinutes().coerceAtLeast(1)
        val elapsedMin = Duration.between(startDt, now).toMinutes().coerceIn(0, totalMin)
        return ((elapsedMin * 100) / totalMin).toInt().coerceIn(5, 99)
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
