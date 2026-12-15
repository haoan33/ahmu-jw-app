package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ClassReminderPolicyTest {

    private fun sampleCourse(
        date: String,
        start: String,
        end: String,
        name: String = "药理学"
    ) = CourseScheduleItem(
        lessonId = 1L,
        lessonNo = "01",
        courseCode = "PHARM01",
        courseName = name,
        date = date,
        startUnit = 1,
        endUnit = 2,
        startTime = start,
        endTime = end,
        roomName = "C301",
        buildingName = "知源楼南",
        fullAddress = "知源楼南 C301",
        teacherNames = listOf("王老师"),
        weeksText = "1-16周",
        weekState = ""
    )

    @Test
    fun `before 60-minute window hides notification and schedules exact wake-up at window start`() {
        val now = LocalDateTime.of(2026, 12, 14, 7, 15, 0)
        val morning = sampleCourse("2026-12-14", "10:10", "11:40")

        val plan = ClassReminderPolicy.evaluate(listOf(morning), now)

        assertNull(plan.activeReminder)
        assertEquals(LocalDateTime.of(2026, 12, 14, 9, 10, 1), plan.nextWakeUpAt)
        assertEquals(LocalDateTime.of(2026, 12, 14, 10, 10, 0), plan.boundaryTime)
        assertTrue(plan.isCriticalBoundaryWake)
    }

    @Test
    fun `inside 60-minute pre-class window computes ceil minutes and 1-minute wake ticks`() {
        val now = LocalDateTime.of(2026, 12, 14, 19, 17, 20)
        val evening = sampleCourse("2026-12-14", "19:29", "21:00")

        val plan = ClassReminderPolicy.evaluate(listOf(evening), now)

        assertNotNull(plan.activeReminder)
        assertFalse(plan.activeReminder!!.isOngoing)
        assertEquals(12L, plan.activeReminder!!.minutesUntilBoundary)
        assertEquals(22, plan.elapsedPercent)
        // 19:17:20 -> next whole-minute boundary past 19:18:00 (+1s buffer)
        assertEquals(LocalDateTime.of(2026, 12, 14, 19, 18, 1), plan.nextWakeUpAt)
        assertEquals(LocalDateTime.of(2026, 12, 14, 19, 29, 0), plan.boundaryTime)
        assertFalse(plan.isCriticalBoundaryWake)
    }

    @Test
    fun `ongoing class advances progress and schedules end-of-class wake-up`() {
        val now = LocalDateTime.of(2026, 12, 14, 19, 15, 0)
        val ongoing = sampleCourse("2026-12-14", "18:30", "19:15:30".take(5)) // 18:30..19:15 ends at 19:15 -> already ended
        assertNull(ClassReminderPolicy.evaluate(listOf(ongoing), now).activeReminder)

        val activeNow = LocalDateTime.of(2026, 12, 14, 19, 14, 30)
        val activeCourse = sampleCourse("2026-12-14", "18:30", "19:15")
        val plan = ClassReminderPolicy.evaluate(listOf(activeCourse), activeNow)
        assertTrue(plan.activeReminder!!.isOngoing)
        assertEquals(1L, plan.activeReminder!!.minutesUntilBoundary)
        assertEquals(LocalDateTime.of(2026, 12, 14, 19, 15, 1), plan.nextWakeUpAt)
        assertEquals(LocalDateTime.of(2026, 12, 14, 19, 15, 0), plan.boundaryTime)
        assertTrue(plan.isCriticalBoundaryWake)
    }

    @Test
    fun `timed custom schedule activates live reminder and punctual window wake-up`() {
        val schedule = CustomScheduleItem(
            id = 10L,
            title = "打扫卫生",
            date = "2026-12-15",
            allDay = false,
            time = "21:00",
            place = "宿舍",
            tag = "提醒"
        )
        val allDay = CustomScheduleItem(
            id = 11L,
            title = "全天备忘",
            date = "2026-12-15",
            allDay = true,
            time = "",
            tag = "生活"
        )

        val beforeWindow = ClassReminderPolicy.evaluate(
            courses = emptyList(),
            now = LocalDateTime.of(2026, 12, 15, 19, 0, 0),
            preClassWindowMinutes = 45L,
            customSchedules = listOf(allDay, schedule)
        )
        assertNull(beforeWindow.activeLiveReminder)
        assertEquals(LocalDateTime.of(2026, 12, 15, 20, 15, 1), beforeWindow.nextWakeUpAt)
        assertTrue(beforeWindow.isCriticalBoundaryWake)

        val insideWindow = ClassReminderPolicy.evaluate(
            courses = emptyList(),
            now = LocalDateTime.of(2026, 12, 15, 20, 20, 0),
            preClassWindowMinutes = 45L,
            customSchedules = listOf(allDay, schedule)
        )
        assertNotNull(insideWindow.activeLiveReminder)
        assertEquals(LiveReminderKind.CUSTOM_SCHEDULE, insideWindow.activeLiveReminder!!.kind)
        assertEquals("打扫卫生", insideWindow.activeLiveReminder!!.title)
        assertEquals("提醒", insideWindow.activeLiveReminder!!.extraLabel)
        assertEquals(40L, insideWindow.activeLiveReminder!!.minutesUntilBoundary)
        assertFalse(insideWindow.activeLiveReminder!!.isOngoing)

        val ongoing = ClassReminderPolicy.evaluate(
            courses = emptyList(),
            now = LocalDateTime.of(2026, 12, 15, 21, 10, 0),
            preClassWindowMinutes = 45L,
            customSchedules = listOf(schedule)
        )
        assertNotNull(ongoing.activeLiveReminder)
        assertTrue(ongoing.activeLiveReminder!!.isOngoing)
        assertEquals(20L, ongoing.activeLiveReminder!!.minutesUntilBoundary)
        assertEquals(LocalDateTime.of(2026, 12, 15, 21, 30, 0), ongoing.boundaryTime)
    }
}
