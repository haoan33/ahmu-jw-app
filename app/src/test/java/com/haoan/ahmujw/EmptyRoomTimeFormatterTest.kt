package com.haoan.ahmujw

import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.ClassroomOccupancyItem
import com.haoan.ahmujw.domain.schedule.BellScheduleDefaults
import com.haoan.ahmujw.domain.schedule.EmptyRoomTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmptyRoomTimeFormatterTest {

    private val periods13 = BellScheduleDefaults.defaultPeriods

    private fun room(occ: String) = ClassroomOccupancyItem(
        roomId = "r1",
        roomCode = "A401",
        roomName = "A401",
        roomType = "多媒体",
        buildingCode = "ZYN",
        buildingName = "知源楼-南楼",
        campusCode = "XL",
        campusName = "新医科中心",
        floor = "4",
        capacity = 96,
        occupyUnits = occ,
        maxUnit = occ.length
    )

    @Test
    fun `computeFreeSegments merges consecutive free periods into clock spans`() {
        val segs = EmptyRoomTimeFormatter.computeFreeSegments(
            room = room("1100001100000"),
            periods = periods13
        )
        assertEquals(2, segs.size)
        assertEquals("10:10", segs[0].startTime)
        assertEquals("15:30", segs[0].endTime)
        assertEquals("19:00", segs[1].startTime)
        assertEquals("23:00", segs[1].endTime)
        assertFalse(EmptyRoomTimeFormatter.isAllDayFree(segs, periods13))
    }

    @Test
    fun `all-day free room formats consistently for today and future dates`() {
        val segs = EmptyRoomTimeFormatter.computeFreeSegments(
            room = room("0000000000000"),
            periods = periods13
        )
        assertTrue(EmptyRoomTimeFormatter.isAllDayFree(segs, periods13))
        assertEquals("08:30", segs.single().startTime)
        assertEquals("23:00", segs.single().endTime)
        assertEquals("全天可去", EmptyRoomTimeFormatter.formatStatusBadge(segs, periods13, 9 * 60 + 41))
        assertEquals("全天空闲", EmptyRoomTimeFormatter.formatStatusBadge(segs, periods13, null))
    }

    @Test
    fun `formatStatusBadge reports live availability, next free time, and future duration`() {
        val segs = EmptyRoomTimeFormatter.computeFreeSegments(
            room = room("1100001100000"),
            periods = periods13
        )
        assertEquals("10:10 起空", EmptyRoomTimeFormatter.formatStatusBadge(segs, periods13, 9 * 60 + 41))
        assertEquals("可用至 15:30", EmptyRoomTimeFormatter.formatStatusBadge(segs, periods13, 10 * 60 + 30))
        assertEquals("19:00 起空", EmptyRoomTimeFormatter.formatStatusBadge(segs, periods13, 16 * 60))
        assertEquals("空闲 9小时20分", EmptyRoomTimeFormatter.formatStatusBadge(segs, periods13, null))
    }

    @Test
    fun `custom bell overrides are respected when computing segments`() {
        val overrides = listOf(BellPeriod(1, "08:00", "08:45"))
        val resolved = EmptyRoomTimeFormatter.resolvePeriodsForUnits(13, overrides)
        val segs = EmptyRoomTimeFormatter.computeFreeSegments(room("0111111111111"), resolved)
        assertEquals("08:00", segs.single().startTime)
        assertEquals("08:45", segs.single().endTime)
    }
}
