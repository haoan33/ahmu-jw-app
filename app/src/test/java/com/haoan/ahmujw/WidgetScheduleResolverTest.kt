package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CountdownItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class WidgetScheduleResolverTest {

    private fun sampleCourse(date: String, start: String, end: String, name: String) = CourseScheduleItem(
        lessonId = 1L,
        lessonNo = "01",
        courseCode = "C01",
        courseName = name,
        date = date,
        startUnit = 1,
        endUnit = 2,
        startTime = start,
        endTime = end,
        roomName = "C301",
        buildingName = "知源楼",
        fullAddress = "知源楼 C301",
        teacherNames = listOf("王老师"),
        weeksText = "1-16",
        weekState = ""
    )

    @Test
    fun `rolls over to tomorrow once today's classes finish`() {
        val nowAfterClass = LocalDateTime.of(2026, 12, 10, 17, 30)
        val today = listOf(sampleCourse("2026-12-10", "10:10", "11:40", "药理学"))
        val tomorrow = listOf(sampleCourse("2026-12-11", "08:00", "09:40", "医学英语"))
        val tomorrowSchedules = listOf(
            CustomScheduleItem(id = 1L, title = "学生会例会", date = "2026-12-11", time = "16:30", place = "活动中心")
        )

        val resolved = WidgetScheduleResolver.resolve(
            todayCourses = today,
            tomorrowCourses = tomorrow,
            currentWeek = 15,
            tomorrowWeek = 15,
            now = nowAfterClass,
            tomorrowSwitchHour = 0,
            tomorrowSchedules = tomorrowSchedules
        )

        assertTrue(resolved.isShowingTomorrow)
        assertEquals(2, resolved.displayAgenda.size)
        assertEquals(WidgetAgendaKind.CLASS, resolved.displayAgenda[0].kind)
        assertEquals(WidgetAgendaKind.SCHEDULE, resolved.displayAgenda[1].kind)
    }

    @Test
    fun `keeps today visible when an upcoming custom schedule or exam remains today`() {
        val now = LocalDateTime.of(2026, 12, 10, 17, 30)
        val todayFinishedCourse = listOf(sampleCourse("2026-12-10", "10:10", "11:40", "药理学"))
        val todayEveningSchedule = listOf(
            CustomScheduleItem(id = 2L, title = "文献汇报", date = "2026-12-10", time = "19:30", place = "308")
        )
        val todayExam = listOf(
            ExamTaskItem("e1", 1L, "01", "BIO", "生化期末", "2026-12-10", "19:00", "21:00", "A101", 1, "期末", false)
        )

        val resolved = WidgetScheduleResolver.resolve(
            todayCourses = todayFinishedCourse,
            tomorrowCourses = listOf(sampleCourse("2026-12-11", "08:00", "09:40", "医学英语")),
            currentWeek = 15,
            tomorrowWeek = 15,
            now = now,
            tomorrowSwitchHour = 0,
            todayExams = todayExam,
            todaySchedules = todayEveningSchedule
        )

        assertFalse(resolved.isShowingTomorrow)
        // Pending exam and schedule come before finished morning class
        assertEquals(WidgetAgendaKind.EXAM, resolved.displayAgenda[0].kind)
        assertEquals(WidgetAgendaKind.SCHEDULE, resolved.displayAgenda[1].kind)
        assertTrue(resolved.displayAgenda[2].isFinished)
    }

    @Test
    fun `shows empty tomorrow state when neither today nor tomorrow has classes or events`() {
        val now = LocalDateTime.of(2026, 12, 12, 10, 0)
        val resolved = WidgetScheduleResolver.resolve(
            todayCourses = emptyList(),
            tomorrowCourses = emptyList(),
            currentWeek = 15,
            tomorrowWeek = 15,
            now = now,
            tomorrowSwitchHour = 0
        )

        assertTrue(resolved.isShowingTomorrow)
        assertTrue(resolved.displayAgenda.isEmpty())
    }

    @Test
    fun `upcoming exam notice merges user exam countdowns and hides when none exist`() {
        val today = LocalDate.of(2026, 12, 15)
        val holiday = CountdownItem(id = 1L, title = "寒假", targetDate = "2027-01-20", tag = "放假")
        val userExam = CountdownItem(id = 2L, title = "生化", targetDate = "2027-01-13", tag = "考试")
        val certExam = CountdownItem(id = 3L, title = "英语六级", targetDate = "2026-12-20", tag = "考证")
        val schoolExam = ExamTaskItem("e1", 1L, "01", "PHARM", "药理学", "2027-01-05", "09:00", "11:00", "A101", 1, "期末", false)

        assertNull(WidgetScheduleResolver.resolveUpcomingExamNotice(emptyList(), listOf(holiday), today))

        val fromUserOnly = WidgetScheduleResolver.resolveUpcomingExamNotice(emptyList(), listOf(holiday, userExam), today)
        assertNotNull(fromUserOnly)
        assertEquals("生化", fromUserOnly!!.title)
        assertEquals(29L, fromUserOnly.daysLeft)

        val nearestMerged = WidgetScheduleResolver.resolveUpcomingExamNotice(listOf(schoolExam), listOf(userExam, certExam), today)
        assertNotNull(nearestMerged)
        assertEquals("英语六级", nearestMerged!!.title)
        assertEquals(5L, nearestMerged.daysLeft)
        assertTrue(nearestMerged.isFromCountdown)
        assertEquals("", nearestMerged.placeName)
    }

    @Test
    fun `appendUpcomingExamCardIfNeeded formats school exams with room and countdown exams without room`() {
        val today = LocalDate.of(2026, 12, 17)
        val now = LocalDateTime.of(2026, 12, 17, 10, 30)
        val dayState = WidgetScheduleResolver.resolve(
            todayCourses = listOf(sampleCourse("2026-12-17", "10:10", "11:40", "职业发展")),
            tomorrowCourses = emptyList(),
            currentWeek = 16,
            tomorrowWeek = 16,
            now = now,
            tomorrowSwitchHour = 0,
            todaySchedules = listOf(
                CustomScheduleItem(id = 1L, title = "团日活动", date = "2026-12-17", time = "00:00", tag = "社团")
            )
        )

        val schoolExam = ExamTaskItem("e1", 1L, "01", "BIO", "生化", "2027-01-13", "09:00", "11:00", "新医科中心（杏林路校区）A201", 1, "期末", false)
        val schoolNotice = WidgetScheduleResolver.resolveUpcomingExamNotice(listOf(schoolExam), emptyList(), today)
        val withSchoolCard = WidgetScheduleResolver.appendUpcomingExamCardIfNeeded(dayState, schoolNotice, showExamCard = true)
        assertEquals(3, withSchoolCard.size)
        val schoolCard = withSchoolCard.last()
        assertEquals(WidgetAgendaKind.EXAM, schoolCard.kind)
        assertEquals("生化考试", schoolCard.title)
        assertEquals("1月13日 09:00–11:00", schoolCard.timeRange)
        assertEquals("杏林路校区A201", schoolCard.place)
        assertEquals("27天后", schoolCard.statusBadge)

        val userCountdown = CountdownItem(id = 2L, title = "生化", targetDate = "2027-01-13", tag = "考试")
        val countdownNotice = WidgetScheduleResolver.resolveUpcomingExamNotice(emptyList(), listOf(userCountdown), today)
        val withCountdownCard = WidgetScheduleResolver.appendUpcomingExamCardIfNeeded(dayState, countdownNotice, showExamCard = true)
        assertEquals(3, withCountdownCard.size)
        val countdownCard = withCountdownCard.last()
        assertEquals(WidgetAgendaKind.EXAM, countdownCard.kind)
        assertEquals("生化考试", countdownCard.title)
        assertEquals("1月13日", countdownCard.timeRange)
        assertEquals("", countdownCard.place)
        assertEquals("27天后", countdownCard.statusBadge)

        val alreadyNamed = CountdownItem(id = 3L, title = "生化期末考试", targetDate = "2027-01-13", tag = "考试")
        val alreadyNamedNotice = WidgetScheduleResolver.resolveUpcomingExamNotice(emptyList(), listOf(alreadyNamed), today)
        val withAlreadyNamedCard = WidgetScheduleResolver.appendUpcomingExamCardIfNeeded(dayState, alreadyNamedNotice, showExamCard = true)
        assertEquals("生化期末考试", withAlreadyNamedCard.last().title)

        val certCountdown = CountdownItem(id = 4L, title = "英语六级", targetDate = "2026-12-20", tag = "考证")
        val certNotice = WidgetScheduleResolver.resolveUpcomingExamNotice(emptyList(), listOf(certCountdown), today)
        val withCertCard = WidgetScheduleResolver.appendUpcomingExamCardIfNeeded(dayState, certNotice, showExamCard = true)
        assertEquals("英语六级", withCertCard.last().title)
        assertEquals("3天后", withCertCard.last().statusBadge)

        val disabled = WidgetScheduleResolver.appendUpcomingExamCardIfNeeded(dayState, schoolNotice, showExamCard = false)
        assertEquals(2, disabled.size)
    }

    @Test
    fun `appendUpcomingExamCardIfNeeded avoids duplicating exams already shown today and skips ended today exams`() {
        val today = LocalDate.of(2026, 12, 17)
        val morningNow = LocalDateTime.of(2026, 12, 17, 8, 30)
        val todayExam = ExamTaskItem("e1", 1L, "01", "BIO", "生化", "2026-12-17", "09:00", "11:00", "A201", 1, "期末", false)
        val dayState = WidgetScheduleResolver.resolve(
            todayCourses = emptyList(),
            tomorrowCourses = emptyList(),
            currentWeek = 16,
            tomorrowWeek = 16,
            now = morningNow,
            tomorrowSwitchHour = 0,
            todayExams = listOf(todayExam)
        )
        val notice = WidgetScheduleResolver.resolveUpcomingExamNotice(listOf(todayExam), emptyList(), today, morningNow.toLocalTime())
        val merged = WidgetScheduleResolver.appendUpcomingExamCardIfNeeded(dayState, notice, showExamCard = true)
        assertEquals(1, merged.size)

        // After 11:00, today's exam should no longer appear as an upcoming exam notice
        val eveningNotice = WidgetScheduleResolver.resolveUpcomingExamNotice(listOf(todayExam), emptyList(), today, LocalTime.of(19, 0))
        assertNull(eveningNotice)
    }

    @Test
    fun `appendUpcomingExamCardsIfNeeded prioritizes courses and fills remaining slots with all upcoming exams`() {
        val today = LocalDate.of(2026, 12, 17)
        val now = LocalDateTime.of(2026, 12, 17, 10, 0)
        val exams = listOf(
            ExamTaskItem("e1", 1L, "01", "BIO", "生化", "2027-01-10", "09:00", "11:00", "A201", 1, "期末", false),
            ExamTaskItem("e2", 2L, "02", "PHY", "生理学", "2027-01-12", "14:00", "16:00", "B102", 1, "期末", false),
            ExamTaskItem("e3", 3L, "03", "PAT", "病理学", "2027-01-15", "09:00", "11:00", "C301", 1, "期末", false)
        )
        val countdowns = listOf(
            // Same date & subject as e1 -> should deduplicate and keep school exam e1 with room/time
            CountdownItem(id = 1L, title = "生化", targetDate = "2027-01-10", tag = "考试"),
            CountdownItem(id = 2L, title = "英语四级", targetDate = "2027-01-18", tag = "考试")
        )
        val notices = WidgetScheduleResolver.resolveUpcomingExamNotices(exams, countdowns, today)
        assertEquals(4, notices.size)
        assertFalse(notices[0].isFromCountdown)
        assertEquals("A201", notices[0].placeName)

        // Case 1: 2 classes today + 4 upcoming exams -> fills remaining 2 slots with earliest 2 exams
        val twoClassState = WidgetScheduleResolver.resolve(
            todayCourses = listOf(
                sampleCourse("2026-12-17", "10:10", "11:40", "解剖学"),
                sampleCourse("2026-12-17", "14:00", "15:40", "组织学")
            ),
            tomorrowCourses = emptyList(),
            currentWeek = 16,
            tomorrowWeek = 16,
            now = now,
            tomorrowSwitchHour = 0
        )
        val mixedFour = WidgetScheduleResolver.appendUpcomingExamCardsIfNeeded(twoClassState, notices, showExamCards = true)
        assertEquals(4, mixedFour.size)
        assertEquals("解剖学", mixedFour[0].title)
        assertEquals("组织学", mixedFour[1].title)
        assertEquals("生化考试", mixedFour[2].title)
        assertEquals("生理学考试", mixedFour[3].title)

        // Case 2: 4 classes today -> courses take all 4 slots, no upcoming exams added
        val fourClassState = WidgetScheduleResolver.resolve(
            todayCourses = listOf(
                sampleCourse("2026-12-17", "08:00", "09:40", "课1"),
                sampleCourse("2026-12-17", "10:10", "11:40", "课2"),
                sampleCourse("2026-12-17", "14:00", "15:40", "课3"),
                sampleCourse("2026-12-17", "16:30", "18:00", "课4")
            ),
            tomorrowCourses = emptyList(),
            currentWeek = 16,
            tomorrowWeek = 16,
            now = now,
            tomorrowSwitchHour = 0
        )
        val fullClasses = WidgetScheduleResolver.appendUpcomingExamCardsIfNeeded(fourClassState, notices, showExamCards = true)
        assertEquals(4, fullClasses.size)
        assertTrue(fullClasses.all { it.kind == WidgetAgendaKind.CLASS })

        // Case 3: 0 classes today/tomorrow -> keeps all upcoming exams so widget displays up to 4 and counts all
        val emptyState = WidgetScheduleResolver.resolve(
            todayCourses = emptyList(),
            tomorrowCourses = emptyList(),
            currentWeek = 16,
            tomorrowWeek = 16,
            now = now,
            tomorrowSwitchHour = 0
        )
        val allExams = WidgetScheduleResolver.appendUpcomingExamCardsIfNeeded(emptyState, notices, showExamCards = true)
        assertEquals(4, allExams.size)
        assertEquals("英语四级考试", allExams[3].title)
    }

    @Test
    fun `resolveWidgetHeaderTitle simplifies to 今日 or 将来 and stripCampusPrefix preserves room`() {
        val now = LocalDateTime.of(2026, 12, 19, 12, 0)
        val todayState = WidgetScheduleResolver.resolve(
            todayCourses = listOf(sampleCourse("2026-12-19", "14:00", "15:40", "生理学")),
            tomorrowCourses = emptyList(),
            currentWeek = 16,
            tomorrowWeek = 16,
            now = now,
            tomorrowSwitchHour = 0
        )
        assertEquals("今日 · 第 16 周", WidgetScheduleResolver.resolveWidgetHeaderTitle(todayState))
        assertEquals("今日", WidgetScheduleResolver.resolveWidgetHeaderTitle(todayState, includeWeek = false))

        val futureState = WidgetScheduleResolver.resolve(
            todayCourses = emptyList(),
            tomorrowCourses = emptyList(),
            currentWeek = 16,
            tomorrowWeek = 16,
            now = now,
            tomorrowSwitchHour = 0
        )
        assertEquals("将来 · 第 16 周", WidgetScheduleResolver.resolveWidgetHeaderTitle(futureState))
        assertEquals("将来", WidgetScheduleResolver.resolveWidgetHeaderTitle(futureState, includeWeek = false))

        assertEquals("A201", CampusNameFormatter.stripCampusPrefix("杏林路校区 A201"))
        assertEquals("知源楼C301", CampusNameFormatter.stripCampusPrefix("新医科中心（杏林路校区）知源楼C301"))
        assertEquals("东一阶", CampusNameFormatter.stripCampusPrefix("梅山路校区 · 东一阶"))
        assertEquals("杏林路校区", CampusNameFormatter.stripCampusPrefix("杏林路校区"))
        assertEquals("C301", CampusNameFormatter.stripCampusPrefix("C301"))

        assertEquals("A204", CampusNameFormatter.toCompactRoomLabel("新医科中心（杏林路校区） 知源楼-南楼 A204"))
        assertEquals("A204", CampusNameFormatter.toCompactRoomLabel("杏林路校区 知源楼-南楼 A204"))
        assertEquals("A401", CampusNameFormatter.toCompactRoomLabel("杏林路校区 知源楼-南楼 A401（第1考场）"))
        assertEquals("E201", CampusNameFormatter.toCompactRoomLabel("新医科中心（杏林路校区）知源楼东E201"))
        assertEquals("A201", CampusNameFormatter.toCompactRoomLabel("杏林路校区知源楼 A201（第3考场）"))
        assertEquals("C302", CampusNameFormatter.toCompactRoomLabel("杏林路校区 知源楼东区 C302教室"))
        assertEquals("B105", CampusNameFormatter.toCompactRoomLabel("梅山路校区 · 教学楼B105"))
        assertEquals("知301", CampusNameFormatter.toCompactRoomLabel("杏林路校区知源楼301"))
        assertEquals("知东301", CampusNameFormatter.toCompactRoomLabel("杏林路校区知源楼东301"))
        assertEquals("知南301", CampusNameFormatter.toCompactRoomLabel("杏林路校区 知源楼-南楼 301"))
        assertEquals("东一阶", CampusNameFormatter.toCompactRoomLabel("梅山路校区 · 东一阶"))
        assertEquals("图书馆 3 楼", CampusNameFormatter.toCompactRoomLabel("图书馆 3 楼"))

        assertEquals("1/4 08:30", WidgetScheduleResolver.toCompactTimeText("1月4日 08:30–10:30"))
        assertEquals("1/13", WidgetScheduleResolver.toCompactTimeText("1月13日"))
        assertEquals("10:10", WidgetScheduleResolver.toCompactTimeText("10:10–11:40"))
        assertEquals("全天", WidgetScheduleResolver.toCompactTimeText("全天"))
    }
}
