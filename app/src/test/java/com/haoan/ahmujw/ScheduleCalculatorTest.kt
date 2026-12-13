package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.SemesterInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleCalculatorTest {

    private val semester = SemesterInfo(
        id = "320",
        code = "2026-2027-1",
        year = "2026-2027",
        termNumber = "1",
        season = "秋",
        startDate = "2026-08-31",
        endDate = "2027-01-17",
        isCurrent = true
    )

    @Test
    fun `computeTeachingWeek calculates accurate 1-based week index`() {
        assertEquals(1, ScheduleCalculator.computeTeachingWeek(semester, LocalDate.of(2026, 8, 31)))
        assertEquals(15, ScheduleCalculator.computeTeachingWeek(semester, LocalDate.of(2026, 12, 12)))
        assertNull(ScheduleCalculator.computeTeachingWeek(semester, LocalDate.of(2027, 2, 1)))
    }

    @Test
    fun `findCurrentOrNextCourse distinguishes ongoing vs upcoming`() {
        val course = CourseScheduleItem(
            lessonId = 1L,
            lessonNo = "C1",
            courseCode = "C1",
            courseName = "生理学",
            date = "2026-12-12",
            startUnit = 1,
            endUnit = 2,
            startTime = "08:30",
            endTime = "10:00",
            roomName = "A101",
            buildingName = "教学楼",
            fullAddress = "教学楼 A101",
            teacherNames = listOf("王老师"),
            weeksText = "15",
            weekState = "15"
        )

        val before = ScheduleCalculator.findCurrentOrNextCourse(
            listOf(course),
            LocalDateTime.of(2026, 12, 12, 8, 0)
        )
        assertNotNull(before)
        assertFalse(before!!.isOngoing)
        assertEquals(30L, before.minutesUntilBoundary)

        val during = ScheduleCalculator.findCurrentOrNextCourse(
            listOf(course),
            LocalDateTime.of(2026, 12, 12, 9, 0)
        )
        assertNotNull(during)
        assertTrue(during!!.isOngoing)
        assertEquals(60L, during.minutesUntilBoundary)

        val after = ScheduleCalculator.findCurrentOrNextCourse(
            listOf(course),
            LocalDateTime.of(2026, 12, 12, 10, 5)
        )
        assertNull(after)
    }

    @Test
    fun `hasWeekendCourses detects Saturday or Sunday entries`() {
        val weekdayOnly = CourseScheduleItem(
            1L, "L1", "C1", "周五课", "2026-12-11", 1, 2, "08:30", "10:00",
            "A1", "B1", "B1 A1", emptyList(), "15", "15"
        )
        val saturday = weekdayOnly.copy(date = "2026-12-12", courseName = "周六课")
        assertFalse(ScheduleCalculator.hasWeekendCourses(listOf(weekdayOnly)))
        assertTrue(ScheduleCalculator.hasWeekendCourses(listOf(weekdayOnly, saturday)))
    }

    @Test
    fun `alignedWeeklyChunks always snaps non-Monday month spans to full Monday-Sunday weeks`() {
        // Dec 2026 starts on Tuesday (12/1) and ends on Thursday (12/31)
        val chunks = ScheduleCalculator.alignedWeeklyChunks(
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 12, 31)
        )
        assertEquals(
            listOf(
                LocalDate.of(2026, 11, 30) to LocalDate.of(2026, 12, 6),
                LocalDate.of(2026, 12, 7) to LocalDate.of(2026, 12, 13),
                LocalDate.of(2026, 12, 14) to LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 21) to LocalDate.of(2026, 12, 27),
                LocalDate.of(2026, 12, 28) to LocalDate.of(2027, 1, 3)
            ),
            chunks
        )
        assertTrue(ScheduleCalculator.alignedWeeklyChunks(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9)).isEmpty())
    }
}
