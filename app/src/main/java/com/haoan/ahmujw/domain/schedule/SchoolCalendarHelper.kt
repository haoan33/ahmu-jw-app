package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.data.remote.jwgl.JwglHtmlParser
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.domain.model.SemesterInfo
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class CalendarDayKind {
    EXAM,
    HAS_CLASS,
    HOLIDAY,
    WEEKEND_FREE,
    WEEKDAY_FREE,
    TEACHING_UNSYNCED,
    OUTSIDE_TERM
}

data class CalendarMilestone(
    val label: String,
    val date: LocalDate,
    val isHoliday: Boolean = false
)

data class CalendarDaySummary(
    val date: LocalDate,
    val inSemester: Boolean,
    val teachingWeek: Int?,
    val isSchoolHoliday: Boolean,
    val festivalShortName: String?,
    val festivalFullName: String?,
    val courses: List<CourseScheduleItem>,
    val exams: List<ExamTaskItem>,
    val customSchedules: List<CustomScheduleItem> = emptyList(),
    val kind: CalendarDayKind
) {
    val isWeekend: Boolean
        get() = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
}

data class SemesterCalendarBounds(
    val semesterTitle: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalWeeks: Int,
    val months: List<YearMonth>
)

/**
 * Pure domain calculations for the monthly school calendar:
 * resolves semester bounds, teaching weeks, official & statutory holidays,
 * per-day class/exam status ("上不上课"), and quick-jump milestones.
 */
object SchoolCalendarHelper {

    private data class HolidayEntry(
        val shortName: String,
        val fullName: String
    )

    // Primary festival day labels (short label shown in calendar cell, full name in detail card)
    private val primaryFestivals: Map<LocalDate, HolidayEntry> = mapOf(
        // 2025
        LocalDate.of(2025, 1, 1) to HolidayEntry("元旦", "元旦"),
        LocalDate.of(2025, 1, 28) to HolidayEntry("除夕", "除夕"),
        LocalDate.of(2025, 1, 29) to HolidayEntry("春节", "春节"),
        LocalDate.of(2025, 4, 4) to HolidayEntry("清明", "清明节"),
        LocalDate.of(2025, 5, 1) to HolidayEntry("劳动", "劳动节"),
        LocalDate.of(2025, 5, 31) to HolidayEntry("端午", "端午节"),
        LocalDate.of(2025, 10, 1) to HolidayEntry("国庆", "国庆节"),
        LocalDate.of(2025, 10, 6) to HolidayEntry("中秋", "中秋节"),
        // 2026
        LocalDate.of(2026, 1, 1) to HolidayEntry("元旦", "元旦"),
        LocalDate.of(2026, 2, 16) to HolidayEntry("除夕", "除夕"),
        LocalDate.of(2026, 2, 17) to HolidayEntry("春节", "春节"),
        LocalDate.of(2026, 4, 5) to HolidayEntry("清明", "清明节"),
        LocalDate.of(2026, 5, 1) to HolidayEntry("劳动", "劳动节"),
        LocalDate.of(2026, 6, 19) to HolidayEntry("端午", "端午节"),
        LocalDate.of(2026, 9, 25) to HolidayEntry("中秋", "中秋节"),
        LocalDate.of(2026, 10, 1) to HolidayEntry("国庆", "国庆节"),
        // 2027
        LocalDate.of(2027, 1, 1) to HolidayEntry("元旦", "元旦"),
        LocalDate.of(2027, 2, 5) to HolidayEntry("除夕", "除夕"),
        LocalDate.of(2027, 2, 6) to HolidayEntry("春节", "春节"),
        LocalDate.of(2027, 4, 5) to HolidayEntry("清明", "清明节"),
        LocalDate.of(2027, 5, 1) to HolidayEntry("劳动", "劳动节"),
        LocalDate.of(2027, 6, 9) to HolidayEntry("端午", "端午节"),
        LocalDate.of(2027, 9, 15) to HolidayEntry("中秋", "中秋节"),
        LocalDate.of(2027, 10, 1) to HolidayEntry("国庆", "国庆节"),
        // 2028
        LocalDate.of(2028, 1, 1) to HolidayEntry("元旦", "元旦"),
        LocalDate.of(2028, 1, 25) to HolidayEntry("除夕", "除夕"),
        LocalDate.of(2028, 1, 26) to HolidayEntry("春节", "春节"),
        LocalDate.of(2028, 4, 4) to HolidayEntry("清明", "清明节"),
        LocalDate.of(2028, 5, 1) to HolidayEntry("劳动", "劳动节"),
        LocalDate.of(2028, 5, 28) to HolidayEntry("端午", "端午节"),
        LocalDate.of(2028, 10, 1) to HolidayEntry("国庆", "国庆节"),
        LocalDate.of(2028, 10, 3) to HolidayEntry("中秋", "中秋节")
    )

    // Statutory public holiday spans (fallback when jwgl school calendar HTML isn't synced yet)
    private val statutoryHolidaySpans: List<Triple<LocalDate, LocalDate, String>> = listOf(
        // 2025
        Triple(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1), "元旦假期"),
        Triple(LocalDate.of(2025, 4, 4), LocalDate.of(2025, 4, 6), "清明假期"),
        Triple(LocalDate.of(2025, 5, 1), LocalDate.of(2025, 5, 5), "五一假期"),
        Triple(LocalDate.of(2025, 5, 31), LocalDate.of(2025, 6, 2), "端午假期"),
        Triple(LocalDate.of(2025, 10, 1), LocalDate.of(2025, 10, 8), "国庆中秋假期"),
        // 2026
        Triple(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3), "元旦假期"),
        Triple(LocalDate.of(2026, 4, 4), LocalDate.of(2026, 4, 6), "清明假期"),
        Triple(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5), "五一假期"),
        Triple(LocalDate.of(2026, 6, 19), LocalDate.of(2026, 6, 21), "端午假期"),
        Triple(LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 27), "中秋假期"),
        Triple(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 7), "国庆假期"),
        // 2027
        Triple(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 3), "元旦假期"),
        Triple(LocalDate.of(2027, 4, 3), LocalDate.of(2027, 4, 5), "清明假期"),
        Triple(LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 5), "五一假期"),
        Triple(LocalDate.of(2027, 6, 9), LocalDate.of(2027, 6, 11), "端午假期"),
        Triple(LocalDate.of(2027, 9, 15), LocalDate.of(2027, 9, 17), "中秋假期"),
        Triple(LocalDate.of(2027, 10, 1), LocalDate.of(2027, 10, 7), "国庆假期"),
        // 2028
        Triple(LocalDate.of(2028, 1, 1), LocalDate.of(2028, 1, 3), "元旦假期"),
        Triple(LocalDate.of(2028, 4, 2), LocalDate.of(2028, 4, 4), "清明假期"),
        Triple(LocalDate.of(2028, 5, 1), LocalDate.of(2028, 5, 5), "五一假期"),
        Triple(LocalDate.of(2028, 5, 28), LocalDate.of(2028, 5, 30), "端午假期"),
        Triple(LocalDate.of(2028, 10, 1), LocalDate.of(2028, 10, 7), "国庆中秋假期")
    )

    fun resolveBounds(
        semester: SemesterInfo?,
        schoolCalendar: SchoolCalendarInfo?,
        fallbackToday: LocalDate = LocalDate.now()
    ): SemesterCalendarBounds? {
        val calStart = schoolCalendar?.startDateIso?.takeIf { it.isNotBlank() }?.let { parseIso(it) }
            ?: schoolCalendar?.startDateText?.let { JwglHtmlParser.parseEamsDate(it) }
        val calEnd = schoolCalendar?.endDateIso?.takeIf { it.isNotBlank() }?.let { parseIso(it) }
            ?: schoolCalendar?.endDateText?.let { JwglHtmlParser.parseEamsDate(it) }
        val semStart = semester?.startDate?.let { parseIso(it) }
        val semEnd = semester?.endDate?.let { parseIso(it) }

        val start = calStart ?: semStart ?: return null
        val end = calEnd ?: semEnd ?: start.plusWeeks(19).plusDays(6)
        val safeEnd = if (end.isBefore(start)) start.plusWeeks(19) else end

        val startMon = start.with(DayOfWeek.MONDAY)
        val endMon = safeEnd.with(DayOfWeek.MONDAY)
        val computedWeeks = (ChronoUnit.WEEKS.between(startMon, endMon).toInt() + 1).coerceAtLeast(1)
        val totalWeeks = schoolCalendar?.totalWeeks?.takeIf { it > 0 } ?: computedWeeks

        val months = buildList {
            var ym = YearMonth.from(start)
            val endYm = YearMonth.from(safeEnd)
            while (!ym.isAfter(endYm)) {
                add(ym)
                ym = ym.plusMonths(1)
            }
        }

        val title = when {
            semester != null && semester.year.isNotBlank() -> {
                val termText = if (semester.termNumber.isNotBlank()) "第${semester.termNumber}学期" else semester.season
                "${semester.year} $termText".trim()
            }
            !schoolCalendar?.semesterLabel.isNullOrBlank() -> schoolCalendar!!.semesterLabel
            else -> "${fallbackToday.year} 学期校历"
        }

        return SemesterCalendarBounds(
            semesterTitle = title,
            startDate = start,
            endDate = safeEnd,
            totalWeeks = totalWeeks,
            months = months
        )
    }

    fun initialMonthFor(bounds: SemesterCalendarBounds, today: LocalDate): YearMonth {
        val todayYm = YearMonth.from(today)
        return when {
            todayYm in bounds.months -> todayYm
            todayYm.isBefore(bounds.months.first()) -> bounds.months.first()
            else -> bounds.months.last()
        }
    }

    fun initialSelectedDate(bounds: SemesterCalendarBounds, today: LocalDate): LocalDate {
        return when {
            !today.isBefore(bounds.startDate) && !today.isAfter(bounds.endDate) -> today
            today.isBefore(bounds.startDate) -> bounds.startDate
            else -> bounds.endDate
        }
    }

    fun computeTeachingWeek(bounds: SemesterCalendarBounds, date: LocalDate): Int? {
        if (date.isBefore(bounds.startDate) || date.isAfter(bounds.endDate)) return null
        val startMon = bounds.startDate.with(DayOfWeek.MONDAY)
        val targetMon = date.with(DayOfWeek.MONDAY)
        val week = ChronoUnit.WEEKS.between(startMon, targetMon).toInt() + 1
        return week.takeIf { it in 1..bounds.totalWeeks }
    }

    /**
     * Builds Mon..Sun week rows covering [yearMonth]. Each row has 7 dates (dates outside [yearMonth]
     * are null so the grid stays crisp and uncluttered).
     */
    fun buildMonthGrid(yearMonth: YearMonth): List<List<LocalDate?>> {
        val firstDay = yearMonth.atDay(1)
        val leadingEmpty = firstDay.dayOfWeek.value - 1 // Monday = 1 -> 0 leading blanks
        val totalDays = yearMonth.lengthOfMonth()
        val cells = ArrayList<LocalDate?>(42)
        repeat(leadingEmpty) { cells.add(null) }
        for (d in 1..totalDays) {
            cells.add(yearMonth.atDay(d))
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells.chunked(7)
    }

    fun statutoryHolidaySpanName(date: LocalDate): String? {
        return statutoryHolidaySpans.firstOrNull { (s, e, _) ->
            !date.isBefore(s) && !date.isAfter(e)
        }?.third
    }

    fun festivalInfo(date: LocalDate): Pair<String, String>? {
        primaryFestivals[date]?.let { return it.shortName to it.fullName }
        // Generic solar fallback for years outside 2025-2028
        return when {
            date.monthValue == 1 && date.dayOfMonth == 1 -> "元旦" to "元旦"
            date.monthValue == 5 && date.dayOfMonth == 1 -> "劳动" to "劳动节"
            date.monthValue == 10 && date.dayOfMonth == 1 -> "国庆" to "国庆节"
            else -> null
        }
    }

    fun summarizeDay(
        date: LocalDate,
        bounds: SemesterCalendarBounds,
        schoolHolidaySet: Set<LocalDate>,
        coursesByDate: Map<LocalDate, List<CourseScheduleItem>>,
        examsByDate: Map<LocalDate, List<ExamTaskItem>>,
        customSchedulesByDate: Map<LocalDate, List<CustomScheduleItem>> = emptyMap(),
        isMonthSynced: Boolean
    ): CalendarDaySummary {
        val inTerm = !date.isBefore(bounds.startDate) && !date.isAfter(bounds.endDate)
        val week = if (inTerm) computeTeachingWeek(bounds, date) else null
        val courses = coursesByDate[date].orEmpty().sortedBy { it.startUnit }
        val exams = examsByDate[date].orEmpty().sortedBy { it.timeStart }
        val customSchedules = customSchedulesByDate[date].orEmpty().sortedWith(
            compareBy<CustomScheduleItem> { if (it.allDay) "" else it.time }.thenBy { it.id }
        )
        val fest = festivalInfo(date)
        val spanName = statutoryHolidaySpanName(date)
        val isHoliday = (date in schoolHolidaySet) || (spanName != null)
        val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

        val kind = when {
            !inTerm -> CalendarDayKind.OUTSIDE_TERM
            exams.isNotEmpty() -> CalendarDayKind.EXAM
            courses.isNotEmpty() -> CalendarDayKind.HAS_CLASS
            isHoliday -> CalendarDayKind.HOLIDAY
            isWeekend -> CalendarDayKind.WEEKEND_FREE
            isMonthSynced -> CalendarDayKind.WEEKDAY_FREE
            else -> CalendarDayKind.TEACHING_UNSYNCED
        }

        return CalendarDaySummary(
            date = date,
            inSemester = inTerm,
            teachingWeek = week,
            isSchoolHoliday = isHoliday,
            festivalShortName = fest?.first,
            festivalFullName = fest?.second ?: spanName,
            courses = courses,
            exams = exams,
            customSchedules = customSchedules,
            kind = kind
        )
    }

    fun buildMilestones(bounds: SemesterCalendarBounds): List<CalendarMilestone> {
        val list = mutableListOf<CalendarMilestone>()
        list.add(CalendarMilestone("开学 ${bounds.startDate.monthValue}/${bounds.startDate.dayOfMonth}", bounds.startDate))

        // Add major statutory holidays that fall inside the semester
        primaryFestivals.entries
            .filter { (d, _) -> !d.isBefore(bounds.startDate) && !d.isAfter(bounds.endDate) }
            .sortedBy { it.key }
            .forEach { (d, entry) ->
                if (entry.shortName != "除夕") {
                    list.add(CalendarMilestone("${entry.shortName} ${d.monthValue}/${d.dayOfMonth}", d, isHoliday = true))
                }
            }

        list.add(CalendarMilestone("结课 ${bounds.endDate.monthValue}/${bounds.endDate.dayOfMonth}", bounds.endDate))
        return list
    }

    private fun parseIso(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim().take(10)) }.getOrNull()
}
