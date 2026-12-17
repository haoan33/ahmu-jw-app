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
}
