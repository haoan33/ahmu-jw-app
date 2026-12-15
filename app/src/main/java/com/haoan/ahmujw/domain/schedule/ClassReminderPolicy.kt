package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class LiveReminderKind {
    COURSE,
    CUSTOM_SCHEDULE
}

data class ActiveLiveReminder(
    val kind: LiveReminderKind,
    val title: String,
    val startTime: String,
    val endTime: String,
    val place: String,
    val extraLabel: String,
    val isOngoing: Boolean,
    val minutesUntilBoundary: Long
)

data class ClassReminderPlan(
    val activeReminder: NextOrCurrentCourse?,
    val elapsedPercent: Int,
    val nextWakeUpAt: LocalDateTime?,
    val boundaryTime: LocalDateTime? = null,
    val isCriticalBoundaryWake: Boolean = false,
    val activeLiveReminder: ActiveLiveReminder? = activeReminder?.let {
        ActiveLiveReminder(
            kind = LiveReminderKind.COURSE,
            title = it.course.courseName,
            startTime = it.course.startTime,
            endTime = it.course.endTime,
            place = it.course.roomName,
            extraLabel = it.course.teacherNames.joinToString("/"),
            isOngoing = it.isOngoing,
            minutesUntilBoundary = it.minutesUntilBoundary
        )
    }
)

private sealed interface ReminderCandidate {
    val startDt: LocalDateTime
    val endDt: LocalDateTime

    data class Course(
        val item: CourseScheduleItem,
        override val startDt: LocalDateTime,
        override val endDt: LocalDateTime
    ) : ReminderCandidate

    data class Schedule(
        val item: CustomScheduleItem,
        override val startDt: LocalDateTime,
        override val endDt: LocalDateTime
    ) : ReminderCandidate
}

/**
 * Pure scheduling policy deciding:
 * 1) Whether a course or timed custom schedule live notification should currently be displayed.
 * 2) Exact ceil-minute countdown, boundary timestamp for live chronometer, and progress percentage.
 * 3) Exact next alarm wake-up timestamp and whether it is a critical boundary transition
 *    (window open, start, or end) requiring high-priority AlarmClock wake-up.
 */
object ClassReminderPolicy {

    const val PRE_CLASS_WINDOW_MINUTES: Long = 60L
    const val DEFAULT_SCHEDULE_DURATION_MINUTES: Long = 30L

    fun evaluate(
        courses: List<CourseScheduleItem>,
        now: LocalDateTime,
        preClassWindowMinutes: Long = PRE_CLASS_WINDOW_MINUTES,
        customSchedules: List<CustomScheduleItem> = emptyList()
    ): ClassReminderPlan {
        val candidates = mutableListOf<ReminderCandidate>()

        courses.forEach { item ->
            val date = runCatching { LocalDate.parse(item.date.trim()) }.getOrNull() ?: return@forEach
            val start = runCatching { LocalTime.parse(item.startTime.trim()) }.getOrNull() ?: return@forEach
            val end = runCatching { LocalTime.parse(item.endTime.trim()) }.getOrNull() ?: return@forEach
            val startDt = LocalDateTime.of(date, start)
            val endDt = LocalDateTime.of(date, end)
            if (now.isBefore(endDt)) {
                candidates.add(ReminderCandidate.Course(item, startDt, endDt))
            }
        }

        customSchedules.forEach { sc ->
            if (sc.allDay || sc.time.isBlank()) return@forEach
            val date = runCatching { LocalDate.parse(sc.date.take(10).trim()) }.getOrNull() ?: return@forEach
            val start = runCatching { LocalTime.parse(sc.time.trim()) }.getOrNull() ?: return@forEach
            val startDt = LocalDateTime.of(date, start)
            val endDt = startDt.plusMinutes(DEFAULT_SCHEDULE_DURATION_MINUTES)
            if (now.isBefore(endDt)) {
                candidates.add(ReminderCandidate.Schedule(sc, startDt, endDt))
            }
        }

        val target = candidates
            .sortedWith(
                compareBy<ReminderCandidate> { it.startDt }
                    .thenBy { if (it is ReminderCandidate.Course) 0 else 1 }
            )
            .firstOrNull()
            ?: return ClassReminderPlan(activeReminder = null, elapsedPercent = 0, nextWakeUpAt = null)

        val startDt = target.startDt
        val endDt = target.endDt

        if (!now.isBefore(startDt)) {
            // Event is currently ongoing
            val secRemaining = Duration.between(now, endDt).seconds.coerceAtLeast(1L)
            val totalSec = Duration.between(startDt, endDt).seconds.coerceAtLeast(1L)
            val elapsedSec = Duration.between(startDt, now).seconds.coerceIn(0L, totalSec)
            val percent = ((elapsedSec * 100L) / totalSec).toInt().coerceIn(5, 99)
            val displayMin = ((secRemaining + 59L) / 60L).coerceAtLeast(1L)

            val remSec = secRemaining % 60L
            val delayToNextTick = (if (remSec == 0L) 60L else remSec) + 1L
            val candidateWake = now.plusSeconds(delayToNextTick)
            val endWake = endDt.plusSeconds(1L)
            val hitsBoundary = !candidateWake.isBefore(endWake)
            val nextWake = if (hitsBoundary) endWake else candidateWake

            return buildPlan(
                candidate = target,
                isOngoing = true,
                displayMin = displayMin,
                percent = percent,
                nextWake = nextWake,
                boundaryTime = endDt,
                hitsBoundary = hitsBoundary
            )
        }

        // Event hasn't started yet
        val secUntilStart = Duration.between(now, startDt).seconds.coerceAtLeast(1L)
        val windowStart = startDt.minusMinutes(preClassWindowMinutes.coerceIn(15L, 120L))

        if (now.isBefore(windowStart)) {
            // Too early to show capsule; schedule high-priority wake-up when pre-window opens
            return ClassReminderPlan(
                activeReminder = null,
                elapsedPercent = 0,
                nextWakeUpAt = windowStart.plusSeconds(1L),
                boundaryTime = startDt,
                isCriticalBoundaryWake = true,
                activeLiveReminder = null
            )
        }

        val displayMin = ((secUntilStart + 59L) / 60L).coerceAtLeast(1L)
        val percent = if (displayMin <= 15L) 22 else 14
        val remSec = secUntilStart % 60L
        val delayToNextTick = (if (remSec == 0L) 60L else remSec) + 1L
        val candidateWake = now.plusSeconds(delayToNextTick)
        val startWake = startDt.plusSeconds(1L)
        val hitsBoundary = !candidateWake.isBefore(startWake)
        val nextWake = if (hitsBoundary) startWake else candidateWake

        return buildPlan(
            candidate = target,
            isOngoing = false,
            displayMin = displayMin,
            percent = percent,
            nextWake = nextWake,
            boundaryTime = startDt,
            hitsBoundary = hitsBoundary
        )
    }

    private fun buildPlan(
        candidate: ReminderCandidate,
        isOngoing: Boolean,
        displayMin: Long,
        percent: Int,
        nextWake: LocalDateTime,
        boundaryTime: LocalDateTime,
        hitsBoundary: Boolean
    ): ClassReminderPlan {
        return when (candidate) {
            is ReminderCandidate.Course -> {
                val courseRef = NextOrCurrentCourse(
                    course = candidate.item,
                    isOngoing = isOngoing,
                    minutesUntilBoundary = displayMin
                )
                ClassReminderPlan(
                    activeReminder = courseRef,
                    elapsedPercent = percent,
                    nextWakeUpAt = nextWake,
                    boundaryTime = boundaryTime,
                    isCriticalBoundaryWake = hitsBoundary
                )
            }
            is ReminderCandidate.Schedule -> {
                val sc = candidate.item
                ClassReminderPlan(
                    activeReminder = null,
                    elapsedPercent = percent,
                    nextWakeUpAt = nextWake,
                    boundaryTime = boundaryTime,
                    isCriticalBoundaryWake = hitsBoundary,
                    activeLiveReminder = ActiveLiveReminder(
                        kind = LiveReminderKind.CUSTOM_SCHEDULE,
                        title = sc.title,
                        startTime = sc.time.trim(),
                        endTime = "",
                        place = sc.place.trim(),
                        extraLabel = sc.tag.ifBlank { "日程" },
                        isOngoing = isOngoing,
                        minutesUntilBoundary = displayMin
                    )
                )
            }
        }
    }
}
