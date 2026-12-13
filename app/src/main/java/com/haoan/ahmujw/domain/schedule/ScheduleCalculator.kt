package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.SemesterInfo
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class NextOrCurrentCourse(
    val course: CourseScheduleItem,
    val isOngoing: Boolean,
    val minutesUntilBoundary: Long
)

/**
 * Pure date/time calculations for teaching weeks, weekend visibility,
 * and current/upcoming class countdowns.
 */
object ScheduleCalculator {

    /**
     * Computes 1-based teaching week index for [targetDate] relative to [semester].
     * Returns `null` if [semester] has missing dates or [targetDate] falls outside the range.
     */
    fun computeTeachingWeek(semester: SemesterInfo?, targetDate: LocalDate): Int? {
        if (semester == null || semester.startDate.isBlank()) return null
        val start = runCatching { LocalDate.parse(semester.startDate) }.getOrNull() ?: return null
        val weekMonday = start.with(DayOfWeek.MONDAY)
        val targetMonday = targetDate.with(DayOfWeek.MONDAY)
        val diffWeeks = ChronoUnit.WEEKS.between(weekMonday, targetMonday).toInt()
        val weekNum = diffWeeks + 1
        if (weekNum < 1) return null
        val end = runCatching { LocalDate.parse(semester.endDate) }.getOrNull()
        if (end != null && targetDate.isAfter(end)) return null
        return weekNum
    }

    /**
     * Returns Monday..Sunday date range (`startDate` to `endDate`) for a given 1-based [weekNumber].
     */
    fun weekDateRange(semesterStartDate: String, weekNumber: Int): Pair<LocalDate, LocalDate>? {
        if (weekNumber < 1) return null
        val start = runCatching { LocalDate.parse(semesterStartDate) }.getOrNull() ?: return null
        val mondayOfWeek1 = start.with(DayOfWeek.MONDAY)
        val monday = mondayOfWeek1.plusWeeks((weekNumber - 1).toLong())
        return monday to monday.plusDays(6)
    }

    /**
     * Splits [startDate]..[endDate] into full Monday..Sunday 7-day weeks.
     * The mobile `jwwx` timetable endpoint shifts returned course dates by the weekday offset
     * whenever `start_date` is not a Monday (e.g., querying from Dec 1 Tuesday shifts every
     * course forward by +1 day). Always aligning chunks to Monday..Sunday avoids both range
     * truncation and weekday shifting.
     */
    fun alignedWeeklyChunks(startDate: LocalDate, endDate: LocalDate): List<Pair<LocalDate, LocalDate>> {
        if (endDate.isBefore(startDate)) return emptyList()
        val alignedStart = startDate.with(DayOfWeek.MONDAY)
        val alignedEnd = endDate.with(DayOfWeek.SUNDAY)
        val chunks = mutableListOf<Pair<LocalDate, LocalDate>>()
        var cursor = alignedStart
        while (!cursor.isAfter(alignedEnd)) {
            val sunday = cursor.plusDays(6)
            chunks.add(cursor to sunday)
            cursor = sunday.plusDays(1)
        }
        return chunks
    }

    /**
     * Finds the currently ongoing class or the earliest upcoming class on [now]'s date.
     */
    fun findCurrentOrNextCourse(
        courses: List<CourseScheduleItem>,
        now: LocalDateTime
    ): NextOrCurrentCourse? {
        val todayStr = now.toLocalDate().toString()
        val todayCourses = courses
            .filter { it.date == todayStr }
            .sortedBy { it.startTime }

        for (item in todayCourses) {
            val start = parseLocalTime(item.startTime) ?: continue
            val end = parseLocalTime(item.endTime) ?: continue
            val startDt = LocalDateTime.of(now.toLocalDate(), start)
            val endDt = LocalDateTime.of(now.toLocalDate(), end)
            if (!now.isBefore(startDt) && now.isBefore(endDt)) {
                val remaining = Duration.between(now, endDt).toMinutes().coerceAtLeast(0)
                return NextOrCurrentCourse(course = item, isOngoing = true, minutesUntilBoundary = remaining)
            }
            if (now.isBefore(startDt)) {
                val untilStart = Duration.between(now, startDt).toMinutes().coerceAtLeast(0)
                return NextOrCurrentCourse(course = item, isOngoing = false, minutesUntilBoundary = untilStart)
            }
        }
        return null
    }

    /**
     * Returns true if any course in the list falls on Saturday or Sunday.
     */
    fun hasWeekendCourses(courses: List<CourseScheduleItem>): Boolean =
        courses.any { item ->
            val d = runCatching { LocalDate.parse(item.date) }.getOrNull() ?: return@any false
            d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
        }

    private fun parseLocalTime(raw: String): LocalTime? =
        runCatching { LocalTime.parse(raw.trim()) }.getOrNull()
}
