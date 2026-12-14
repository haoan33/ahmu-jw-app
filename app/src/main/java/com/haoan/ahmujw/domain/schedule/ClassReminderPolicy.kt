package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.CourseScheduleItem
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class ClassReminderPlan(
    val activeReminder: NextOrCurrentCourse?,
    val elapsedPercent: Int,
    val nextWakeUpAt: LocalDateTime?
)

/**
 * Pure scheduling policy deciding:
 * 1) Whether a class live notification should currently be displayed (ongoing or within 60 min of start).
 * 2) Exact ceil-minute countdown and progress percentage.
 * 3) Exact next alarm wake-up timestamp (either 60 min before next class, or the next minute tick).
 */
object ClassReminderPolicy {

    const val PRE_CLASS_WINDOW_MINUTES: Long = 60L

    fun evaluate(
        courses: List<CourseScheduleItem>,
        now: LocalDateTime,
        preClassWindowMinutes: Long = PRE_CLASS_WINDOW_MINUTES
    ): ClassReminderPlan {
        val sortedCandidates = courses
            .mapNotNull { item ->
                val date = runCatching { LocalDate.parse(item.date.trim()) }.getOrNull() ?: return@mapNotNull null
                val start = runCatching { LocalTime.parse(item.startTime.trim()) }.getOrNull() ?: return@mapNotNull null
                val end = runCatching { LocalTime.parse(item.endTime.trim()) }.getOrNull() ?: return@mapNotNull null
                val startDt = LocalDateTime.of(date, start)
                val endDt = LocalDateTime.of(date, end)
                if (!now.isBefore(endDt)) return@mapNotNull null
                Triple(item, startDt, endDt)
            }
            .sortedBy { it.second }

        val target = sortedCandidates.firstOrNull()
            ?: return ClassReminderPlan(activeReminder = null, elapsedPercent = 0, nextWakeUpAt = null)

        val (item, startDt, endDt) = target

        if (!now.isBefore(startDt)) {
            // Class is currently ongoing
            val secRemaining = Duration.between(now, endDt).seconds.coerceAtLeast(1L)
            val totalSec = Duration.between(startDt, endDt).seconds.coerceAtLeast(1L)
            val elapsedSec = Duration.between(startDt, now).seconds.coerceIn(0L, totalSec)
            val percent = ((elapsedSec * 100L) / totalSec).toInt().coerceIn(5, 99)
            val displayMin = ((secRemaining + 59L) / 60L).coerceAtLeast(1L)

            val remSec = secRemaining % 60L
            val delayToNextTick = (if (remSec == 0L) 60L else remSec) + 1L
            val candidateWake = now.plusSeconds(delayToNextTick)
            val endWake = endDt.plusSeconds(1L)
            val nextWake = if (candidateWake.isAfter(endWake)) endWake else candidateWake

            return ClassReminderPlan(
                activeReminder = NextOrCurrentCourse(item, isOngoing = true, minutesUntilBoundary = displayMin),
                elapsedPercent = percent,
                nextWakeUpAt = nextWake
            )
        }

        // Class hasn't started yet
        val secUntilStart = Duration.between(now, startDt).seconds.coerceAtLeast(1L)
        val windowStart = startDt.minusMinutes(preClassWindowMinutes.coerceIn(15L, 120L))

        if (now.isBefore(windowStart)) {
            // Too early to show capsule; schedule single wake-up when 60-minute window opens
            return ClassReminderPlan(
                activeReminder = null,
                elapsedPercent = 0,
                nextWakeUpAt = windowStart.plusSeconds(1L)
            )
        }

        val displayMin = ((secUntilStart + 59L) / 60L).coerceAtLeast(1L)
        val percent = if (displayMin <= 15L) 22 else 14
        val remSec = secUntilStart % 60L
        val delayToNextTick = (if (remSec == 0L) 60L else remSec) + 1L
        val candidateWake = now.plusSeconds(delayToNextTick)
        val startWake = startDt.plusSeconds(1L)
        val nextWake = if (candidateWake.isAfter(startWake)) startWake else candidateWake

        return ClassReminderPlan(
            activeReminder = NextOrCurrentCourse(item, isOngoing = false, minutesUntilBoundary = displayMin),
            elapsedPercent = percent,
            nextWakeUpAt = nextWake
        )
    }
}
