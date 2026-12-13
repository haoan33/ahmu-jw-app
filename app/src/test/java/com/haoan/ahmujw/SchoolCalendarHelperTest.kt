package com.haoan.ahmujw

import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.CalendarDayKind
import com.haoan.ahmujw.domain.schedule.SchoolCalendarHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SchoolCalendarHelperTest {

    private val semester = SemesterInfo(
        id = "320",
        code = "2026-2027-1",
        year = "2026-2027",
        termNumber = "1",
        season = "秋",
        startDate = "2026-08-31",
        endDate = "2027-01-17",
        weekStartDay = 1,
        isCurrent = true
    )

    private val schoolCal = SchoolCalendarInfo(
        semesterLabel = "2026-2027 1",
        dateRangeLabel = "Aug 31, 2026~Jan 17, 2027 (20)",
        startDateText = "Aug 31, 2026",
        endDateText = "Jan 17, 2027",
        totalWeeks = 20,
        weeks = emptyList(),
        startDateIso = "2026-08-31",
        endDateIso = "2027-01-17",
        holidayDates = listOf("2026-09-25", "2026-10-01", "2026-12-13", "2027-01-01")
    )

    @Test
    fun `resolveBounds derives 6 months and 20 teaching weeks for autumn semester`() {
        val bounds = SchoolCalendarHelper.resolveBounds(semester, schoolCal)!!
        assertEquals(20, bounds.totalWeeks)
        assertEquals(
            listOf(
                YearMonth.of(2026, 8),
                YearMonth.of(2026, 9),
                YearMonth.of(2026, 10),
                YearMonth.of(2026, 11),
                YearMonth.of(2026, 12),
                YearMonth.of(2027, 1)
            ),
            bounds.months
        )
        assertEquals(1, SchoolCalendarHelper.computeTeachingWeek(bounds, LocalDate.of(2026, 8, 31)))
        assertEquals(15, SchoolCalendarHelper.computeTeachingWeek(bounds, LocalDate.of(2026, 12, 13)))
        assertEquals(20, SchoolCalendarHelper.computeTeachingWeek(bounds, LocalDate.of(2027, 1, 17)))
        assertNull(SchoolCalendarHelper.computeTeachingWeek(bounds, LocalDate.of(2027, 1, 18)))
    }

    @Test
    fun `summarizeDay distinguishes exam, class, holiday, and free days`() {
        val bounds = SchoolCalendarHelper.resolveBounds(semester, schoolCal)!!
        val holidays = schoolCal.holidayDates.map(LocalDate::parse).toSet()

        val sampleCourse = CourseScheduleItem(
            lessonId = "1",
            lessonNo = "01",
            courseCode = "MED101",
            courseName = "生理学",
            date = "2026-12-14",
            startUnit = 1,
            endUnit = 2,
            startTime = "08:00",
            endTime = "09:40",
            roomName = "A101",
            buildingName = "教学楼",
            fullAddress = "教学楼 A101",
            teacherNames = listOf("张老师"),
            weeksText = "1-16",
            weekState = "1"
        )
        val sampleExam = ExamTaskItem(
            examTaskId = "e1",
            lessonId = "1",
            lessonNo = "01",
            courseCode = "MED101",
            courseName = "生理学",
            date = "2026-12-11",
            timeStart = "19:00",
            timeEnd = "21:00",
            placeName = "知源楼 A204",
            examType = "1",
            examTypeName = "期末考试",
            finished = false
        )

        val examDay = SchoolCalendarHelper.summarizeDay(
            date = LocalDate.of(2026, 12, 11),
            bounds = bounds,
            schoolHolidaySet = holidays,
            coursesByDate = mapOf(LocalDate.of(2026, 12, 14) to listOf(sampleCourse)),
            examsByDate = mapOf(LocalDate.of(2026, 12, 11) to listOf(sampleExam)),
            isMonthSynced = true
        )
        assertEquals(CalendarDayKind.EXAM, examDay.kind)

        val classDay = SchoolCalendarHelper.summarizeDay(
            date = LocalDate.of(2026, 12, 14),
            bounds = bounds,
            schoolHolidaySet = holidays,
            coursesByDate = mapOf(LocalDate.of(2026, 12, 14) to listOf(sampleCourse)),
            examsByDate = emptyMap(),
            isMonthSynced = true
        )
        assertEquals(CalendarDayKind.HAS_CLASS, classDay.kind)

        val nationalDay = SchoolCalendarHelper.summarizeDay(
            date = LocalDate.of(2026, 10, 1),
            bounds = bounds,
            schoolHolidaySet = holidays,
            coursesByDate = emptyMap(),
            examsByDate = emptyMap(),
            isMonthSynced = true
        )
        assertEquals(CalendarDayKind.HOLIDAY, nationalDay.kind)
        assertEquals("国庆", nationalDay.festivalShortName)
        assertTrue(nationalDay.isSchoolHoliday)

        val freeWeekday = SchoolCalendarHelper.summarizeDay(
            date = LocalDate.of(2026, 12, 15),
            bounds = bounds,
            schoolHolidaySet = holidays,
            coursesByDate = emptyMap(),
            examsByDate = emptyMap(),
            isMonthSynced = true
        )
        assertEquals(CalendarDayKind.WEEKDAY_FREE, freeWeekday.kind)
    }

    @Test
    fun `buildMonthGrid aligns Dec 2026 starting on Tuesday`() {
        val grid = SchoolCalendarHelper.buildMonthGrid(YearMonth.of(2026, 12))
        assertEquals(5, grid.size)
        assertNull(grid[0][0]) // Mon is empty
        assertEquals(LocalDate.of(2026, 12, 1), grid[0][1]) // Tue is Dec 1
        assertEquals(LocalDate.of(2026, 12, 31), grid[4][3]) // Thu is Dec 31
    }
}
