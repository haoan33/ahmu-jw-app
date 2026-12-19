package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CountdownItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class UpcomingExamNotice(
    val title: String,
    val daysLeft: Long,
    val date: String = "",
    val timeStart: String = "",
    val timeEnd: String = "",
    val placeName: String = "",
    val examTypeName: String = "",
    val isFromCountdown: Boolean = false
)

enum class WidgetAgendaKind {
    CLASS,
    EXAM,
    SCHEDULE
}

data class WidgetAgendaItem(
    val kind: WidgetAgendaKind,
    val title: String,
    val timeRange: String,
    val place: String,
    val teacher: String = "",
    val statusBadge: String = "",
    val unitLabel: String = "",
    val isFinished: Boolean = false,
    val isOngoing: Boolean = false,
    val sortKey: String = "99:99"
)

data class WidgetDayScheduleState(
    val isShowingTomorrow: Boolean,
    val displayWeek: Int,
    val displayCourses: List<CourseScheduleItem>,
    val displayAgenda: List<WidgetAgendaItem>,
    val nextOrCurrentToday: NextOrCurrentCourse?,
    val tomorrowFirstCourse: CourseScheduleItem?,
    val remainingTodayCount: Int
)

/**
 * Resolves whether 2x2 and 4x2 widgets show today's courses/exams/schedules or seamlessly roll over
 * to tomorrow's schedule (WakeUp-style: when today has no remaining courses/events or once the
 * configured evening preview hour is reached).
 */
object WidgetScheduleResolver {

    fun resolve(
        todayCourses: List<CourseScheduleItem>,
        tomorrowCourses: List<CourseScheduleItem>,
        currentWeek: Int,
        tomorrowWeek: Int,
        now: LocalDateTime,
        tomorrowSwitchHour: Int,
        todayExams: List<ExamTaskItem> = emptyList(),
        tomorrowExams: List<ExamTaskItem> = emptyList(),
        todaySchedules: List<CustomScheduleItem> = emptyList(),
        tomorrowSchedules: List<CustomScheduleItem> = emptyList()
    ): WidgetDayScheduleState {
        val sortedToday = todayCourses.sortedBy { it.startTime }
        val sortedTomorrow = tomorrowCourses.sortedBy { it.startTime }
        val nextOrCurrentToday = ScheduleCalculator.findCurrentOrNextCourse(sortedToday, now)
        val nowTime = now.toLocalTime()

        val remainingTodayClassCount = sortedToday.count { c ->
            val end = parseTimeOrNull(c.endTime) ?: return@count false
            nowTime.isBefore(end)
        }

        val hasRemainingTodayExam = todayExams.any { ex ->
            if (ex.finished) return@any false
            val end = parseTimeOrNull(ex.timeEnd)
            end == null || nowTime.isBefore(end)
        }

        val hasRemainingTimedSchedule = todaySchedules.any { sc ->
            if (sc.allDay) return@any false
            val st = parseTimeOrNull(sc.time) ?: return@any true
            nowTime.isBefore(st.plusHours(1))
        }

        val eveningSwitchThreshold = if (tomorrowSwitchHour in 18..23) tomorrowSwitchHour else 21
        val hasActiveAllDaySchedule = todaySchedules.any { it.allDay } &&
            now.hour < eveningSwitchThreshold &&
            (sortedTomorrow.isEmpty() || nextOrCurrentToday != null || sortedToday.isEmpty())

        val todayStillActive = (nextOrCurrentToday != null) ||
            hasRemainingTodayExam ||
            hasRemainingTimedSchedule ||
            hasActiveAllDaySchedule

        val eveningPreviewTriggered =
            tomorrowSwitchHour in 18..23 &&
                now.hour >= tomorrowSwitchHour &&
                nextOrCurrentToday?.isOngoing != true &&
                (sortedTomorrow.isNotEmpty() || tomorrowExams.isNotEmpty() || tomorrowSchedules.isNotEmpty())

        val shouldShowTomorrow = !todayStillActive || eveningPreviewTriggered

        val agenda = if (shouldShowTomorrow) {
            buildDayAgenda(
                courses = sortedTomorrow,
                exams = tomorrowExams,
                schedules = tomorrowSchedules,
                isTomorrow = true,
                nowTime = nowTime
            )
        } else {
            buildDayAgenda(
                courses = sortedToday,
                exams = todayExams,
                schedules = todaySchedules,
                isTomorrow = false,
                nowTime = nowTime
            )
        }

        return if (shouldShowTomorrow) {
            WidgetDayScheduleState(
                isShowingTomorrow = true,
                displayWeek = tomorrowWeek,
                displayCourses = sortedTomorrow,
                displayAgenda = agenda,
                nextOrCurrentToday = null,
                tomorrowFirstCourse = sortedTomorrow.firstOrNull(),
                remainingTodayCount = 0
            )
        } else {
            WidgetDayScheduleState(
                isShowingTomorrow = false,
                displayWeek = currentWeek,
                displayCourses = sortedToday,
                displayAgenda = agenda,
                nextOrCurrentToday = nextOrCurrentToday,
                tomorrowFirstCourse = null,
                remainingTodayCount = remainingTodayClassCount
            )
        }
    }

    private fun buildDayAgenda(
        courses: List<CourseScheduleItem>,
        exams: List<ExamTaskItem>,
        schedules: List<CustomScheduleItem>,
        isTomorrow: Boolean,
        nowTime: LocalTime
    ): List<WidgetAgendaItem> {
        val items = mutableListOf<WidgetAgendaItem>()

        courses.forEach { c ->
            val st = parseTimeOrNull(c.startTime)
            val ed = parseTimeOrNull(c.endTime)
            val ongoing = !isTomorrow && st != null && ed != null && !nowTime.isBefore(st) && nowTime.isBefore(ed)
            val finished = !isTomorrow && ed != null && !nowTime.isBefore(ed)
            val status = when {
                isTomorrow -> "明日"
                ongoing -> "上课中"
                finished -> "已结"
                st != null -> {
                    val mins = Duration.between(nowTime, st).toMinutes()
                    if (mins in 1..60) "${mins}分后" else "待上"
                }
                else -> "待上"
            }
            items.add(
                WidgetAgendaItem(
                    kind = WidgetAgendaKind.CLASS,
                    title = c.courseName,
                    timeRange = "${c.startTime}–${c.endTime}",
                    place = c.roomName.ifBlank { "待定教室" },
                    teacher = c.teacherNames.firstOrNull().orEmpty(),
                    statusBadge = status,
                    unitLabel = "${c.startUnit}-${c.endUnit}节",
                    isFinished = finished,
                    isOngoing = ongoing,
                    sortKey = c.startTime.ifBlank { "12:00" }
                )
            )
        }

        exams.forEach { e ->
            val ed = parseTimeOrNull(e.timeEnd)
            val finished = e.finished || (!isTomorrow && ed != null && !nowTime.isBefore(ed))
            items.add(
                WidgetAgendaItem(
                    kind = WidgetAgendaKind.EXAM,
                    title = e.courseName,
                    timeRange = "${e.timeStart}–${e.timeEnd}",
                    place = e.placeName.ifBlank { "考场待定" },
                    statusBadge = if (isTomorrow) "明晚开考".takeIf { e.timeStart >= "18:00" } ?: "明日考试" else if (finished) "已考" else "考试",
                    unitLabel = e.examTypeName.ifBlank { "考试" },
                    isFinished = finished,
                    sortKey = e.timeStart.ifBlank { "12:00" }
                )
            )
        }

        schedules.forEach { s ->
            val st = if (s.allDay) null else parseTimeOrNull(s.time)
            val finished = !isTomorrow && st != null && !nowTime.isBefore(st.plusHours(1))
            val tagLabel = s.tag.ifBlank { "日程" }
            items.add(
                WidgetAgendaItem(
                    kind = WidgetAgendaKind.SCHEDULE,
                    title = s.title,
                    timeRange = if (s.allDay) "全天" else s.time.ifBlank { "全天" },
                    place = s.place.trim(),
                    statusBadge = tagLabel,
                    unitLabel = tagLabel,
                    isFinished = finished,
                    sortKey = if (s.allDay) "23:59" else s.time.ifBlank { "12:00" }
                )
            )
        }

        // Prioritize active/upcoming items before already-finished items when showing today
        return if (isTomorrow) {
            items.sortedBy { it.sortKey }
        } else {
            items.sortedWith(compareBy<WidgetAgendaItem> { it.isFinished }.thenBy { it.sortKey })
        }
    }

    /**
     * Computes when the widgets should next refresh automatically (e.g. when the current class ends,
     * next class starts, or at the configured evening preview hour).
     */
    fun nextWidgetTransitionAt(
        todayCourses: List<CourseScheduleItem>,
        now: LocalDateTime,
        tomorrowSwitchHour: Int,
        todaySchedules: List<CustomScheduleItem> = emptyList()
    ): LocalDateTime? {
        val today = now.toLocalDate()
        val candidates = mutableListOf<LocalDateTime>()
        for (c in todayCourses) {
            val start = parseTimeOrNull(c.startTime)
            val end = parseTimeOrNull(c.endTime)
            if (start != null) {
                val sdt = LocalDateTime.of(today, start).plusSeconds(2)
                if (sdt.isAfter(now)) candidates.add(sdt)
            }
            if (end != null) {
                val edt = LocalDateTime.of(today, end).plusSeconds(2)
                if (edt.isAfter(now)) candidates.add(edt)
            }
        }
        for (s in todaySchedules) {
            if (s.allDay) continue
            val start = parseTimeOrNull(s.time) ?: continue
            val sdt = LocalDateTime.of(today, start).plusSeconds(2)
            if (sdt.isAfter(now)) candidates.add(sdt)
            val edt = LocalDateTime.of(today, start).plusHours(1).plusSeconds(2)
            if (edt.isAfter(now)) candidates.add(edt)
        }
        if (tomorrowSwitchHour in 18..23) {
            val eveningDt = LocalDateTime.of(today, LocalTime.of(tomorrowSwitchHour, 0)).plusSeconds(2)
            if (eveningDt.isAfter(now)) candidates.add(eveningDt)
        }
        val midnightDt = today.plusDays(1).atStartOfDay().plusSeconds(2)
        candidates.add(midnightDt)
        return candidates.minOrNull()
    }

    fun resolveUpcomingExamNotice(
        exams: List<ExamTaskItem>,
        countdowns: List<CountdownItem>,
        today: LocalDate,
        nowTime: LocalTime? = null
    ): UpcomingExamNotice? = resolveUpcomingExamNotices(exams, countdowns, today, nowTime).firstOrNull()

    fun resolveUpcomingExamNotices(
        exams: List<ExamTaskItem>,
        countdowns: List<CountdownItem>,
        today: LocalDate,
        nowTime: LocalTime? = null
    ): List<UpcomingExamNotice> {
        val examNotices = exams
            .filter { !it.finished }
            .mapNotNull { item ->
                val date = runCatching { LocalDate.parse(item.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                if (date.isBefore(today)) return@mapNotNull null
                if (nowTime != null && date == today) {
                    val end = parseTimeOrNull(item.timeEnd)
                    if (end != null && !nowTime.isBefore(end)) return@mapNotNull null
                }
                UpcomingExamNotice(
                    title = item.courseName,
                    daysLeft = ChronoUnit.DAYS.between(today, date),
                    date = date.toString(),
                    timeStart = item.timeStart.trim(),
                    timeEnd = item.timeEnd.trim(),
                    placeName = CampusNameFormatter.normalize(item.placeName).trim(),
                    examTypeName = item.examTypeName.trim(),
                    isFromCountdown = false
                )
            }
        val countdownNotices = countdowns
            .filter { cd ->
                val tag = cd.tag.trim()
                tag == "考试" || tag == "考证" || tag.contains("考")
            }
            .mapNotNull { cd ->
                val date = runCatching { LocalDate.parse(cd.targetDate.take(10)) }.getOrNull() ?: return@mapNotNull null
                if (date.isBefore(today)) return@mapNotNull null
                UpcomingExamNotice(
                    title = cd.title,
                    daysLeft = ChronoUnit.DAYS.between(today, date),
                    date = date.toString(),
                    examTypeName = cd.tag.trim().ifBlank { "考试" },
                    isFromCountdown = true
                )
            }
        return (examNotices + countdownNotices)
            .sortedWith(
                compareBy<UpcomingExamNotice> { it.daysLeft }
                    .thenBy { it.timeStart.ifBlank { "99:99" } }
                    .thenBy { it.isFromCountdown }
                    .thenBy { it.title }
            )
            .distinctBy { it.date to it.title.trim().removeSuffix("考试") }
    }

    /**
     * Appends the nearest upcoming exam as an agenda card when [showExamCard] is enabled and it is
     * not already represented in [dayState.displayAgenda].
     */
    fun appendUpcomingExamCardIfNeeded(
        dayState: WidgetDayScheduleState,
        upcomingExamNotice: UpcomingExamNotice?,
        showExamCard: Boolean
    ): List<WidgetAgendaItem> = appendUpcomingExamCardsIfNeeded(
        dayState = dayState,
        upcomingExamNotices = listOfNotNull(upcomingExamNotice),
        showExamCards = showExamCard
    )

    /**
     * Prioritizes today's/tomorrow's courses and schedules in [dayState.displayAgenda], then fills
     * any remaining slots (up to [maxCards], or all exams when the day has no classes/schedules)
     * with upcoming exams ordered by soonest date.
     */
    fun appendUpcomingExamCardsIfNeeded(
        dayState: WidgetDayScheduleState,
        upcomingExamNotices: List<UpcomingExamNotice>,
        showExamCards: Boolean,
        maxCards: Int = 4
    ): List<WidgetAgendaItem> {
        if (!showExamCards || upcomingExamNotices.isEmpty()) return dayState.displayAgenda

        val filtered = upcomingExamNotices.filterNot { notice ->
            val coveredInDay = notice.daysLeft == 0L || (notice.daysLeft == 1L && dayState.isShowingTomorrow)
            coveredInDay && dayState.displayAgenda.any {
                it.kind == WidgetAgendaKind.EXAM &&
                    it.title.trim().removeSuffix("考试") == notice.title.trim().removeSuffix("考试")
            }
        }
        if (filtered.isEmpty()) return dayState.displayAgenda

        val selected = if (dayState.displayAgenda.isEmpty()) {
            filtered
        } else {
            val remainingSlots = (maxCards - dayState.displayAgenda.size).coerceAtLeast(0)
            if (remainingSlots == 0) return dayState.displayAgenda
            filtered.take(remainingSlots)
        }

        val examCards = selected.map { notice ->
            val dateLabel = formatMonthDay(notice.date)
            val timeText = buildString {
                if (dateLabel.isNotBlank()) append(dateLabel)
                if (notice.timeStart.isNotBlank()) {
                    if (isNotEmpty()) append(" ")
                    append(notice.timeStart)
                    if (notice.timeEnd.isNotBlank()) {
                        append("–")
                        append(notice.timeEnd)
                    }
                }
            }.ifBlank { "近期考试" }

            val placeText = if (notice.isFromCountdown) "" else notice.placeName.trim()

            val daysBadge = when (notice.daysLeft) {
                0L -> "今天"
                1L -> "明天"
                else -> "${notice.daysLeft}天后"
            }

            val rawTitle = notice.title.trim()
            val isExamLabeled = !notice.isFromCountdown || notice.examTypeName.contains("考试")
            val cardTitle = if (isExamLabeled && !rawTitle.contains("考试") && !rawTitle.endsWith("考")) {
                "${rawTitle}考试"
            } else {
                rawTitle
            }

            WidgetAgendaItem(
                kind = WidgetAgendaKind.EXAM,
                title = cardTitle,
                timeRange = timeText,
                place = placeText,
                statusBadge = daysBadge,
                unitLabel = notice.examTypeName.ifBlank { "考试" },
                isFinished = false,
                sortKey = "99:99"
            )
        }

        return dayState.displayAgenda + examCards
    }

    /**
     * Simplified header title for the 4x2 widget: "今日" when showing today's active/remaining
     * items, or "将来" once rolled over to tomorrow/upcoming exams.
     */
    fun resolveWidgetHeaderTitle(
        dayState: WidgetDayScheduleState,
        includeWeek: Boolean = true
    ): String {
        val base = if (dayState.isShowingTomorrow) "将来" else "今日"
        return if (includeWeek) "$base · 第 ${dayState.displayWeek} 周" else base
    }

    private val MONTH_DAY_REGEX = Regex("""(\d{1,2})月(\d{1,2})日""")

    /**
     * Shortens "1月4日 08:30–10:30" into "1/4 08:30" for compact 2-column widget tiles so the
     * room/building name has maximum horizontal space.
     */
    fun toCompactTimeText(rawTimeRange: String): String {
        val startPart = rawTimeRange.substringBefore("–").trim()
        return MONTH_DAY_REGEX.replace(startPart) { m ->
            "${m.groupValues[1]}/${m.groupValues[2]}"
        }
    }

    private fun formatMonthDay(rawDate: String): String {
        val parsed = runCatching { LocalDate.parse(rawDate.take(10)) }.getOrNull() ?: return rawDate.take(10)
        return "${parsed.monthValue}月${parsed.dayOfMonth}日"
    }

    private fun parseTimeOrNull(raw: String): LocalTime? =
        runCatching { LocalTime.parse(raw.trim()) }.getOrNull()
}
