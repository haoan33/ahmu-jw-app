package com.haoan.ahmujw.ui.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.haoan.ahmujw.MainActivity
import com.haoan.ahmujw.R
import com.haoan.ahmujw.domain.schedule.NextOrCurrentCourse
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Manages class reminder notifications using Android 16+ Promoted Live Updates
 * (`Notification.ProgressStyle` + `setRequestPromotedOngoing(true)`) when running on
 * API 36+ and gracefully falling back to standard `NotificationCompat` on Android 13–15.
 */
object LiveClassNotificationManager {

    private const val CHANNEL_ID = "ahmu_live_class_channel"
    private const val CHANNEL_NAME = "上课实况提醒"
    private const val NOTIFICATION_ID = 20261

    fun updateClassReminder(context: Context, nextOrCurrent: NextOrCurrentCourse?) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        ensureChannel(manager)

        if (nextOrCurrent == null) {
            manager.cancel(NOTIFICATION_ID)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val item = nextOrCurrent.course
        val title = if (nextOrCurrent.isOngoing) {
            "正在上课 · ${item.courseName}"
        } else {
            "即将上课 · ${item.courseName}"
        }

        val detailLine = buildString {
            append(item.startTime)
            append("–")
            append(item.endTime)
            if (item.roomName.isNotBlank()) {
                append(" · ")
                append(item.roomName)
            }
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

        val progressPercent = computeProgressPercent(nextOrCurrent)

        if (Build.VERSION.SDK_INT >= 36 && manager.canPostPromotedNotifications()) {
            val style = Notification.ProgressStyle()
                .setStyledByProgress(true)
                .setProgress(progressPercent)
                .setProgressSegments(
                    listOf(
                        Notification.ProgressStyle.Segment(progressPercent.coerceAtLeast(1))
                            .setColor(Color.parseColor("#2563EB")),
                        Notification.ProgressStyle.Segment((100 - progressPercent).coerceAtLeast(1))
                            .setColor(Color.parseColor("#CBD5E1"))
                    )
                )

            val notification = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_class)
                .setContentTitle(title)
                .setContentText(detailLine)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setRequestPromotedOngoing(true)
                .setShortCriticalText(shortText)
                .setStyle(style)
                .build()

            manager.notify(NOTIFICATION_ID, notification)
            return
        }

        val fallback = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_class)
            .setContentTitle(title)
            .setContentText("$shortText · $detailLine")
            .setContentIntent(contentIntent)
            .setOngoing(nextOrCurrent.isOngoing)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setProgress(100, progressPercent, false)
            .build()

        manager.notify(NOTIFICATION_ID, fallback)
    }

    private fun computeProgressPercent(target: NextOrCurrentCourse): Int {
        if (!target.isOngoing) return 5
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
