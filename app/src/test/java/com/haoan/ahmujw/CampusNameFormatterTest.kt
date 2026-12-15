package com.haoan.ahmujw

import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.schedule.CampusNameFormatter
import com.haoan.ahmujw.domain.schedule.CustomSchedulePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class CampusNameFormatterTest {

    @Test
    fun `normalize replaces verbose XinYiKe campus names with Xinglin Road Campus`() {
        assertEquals(
            "杏林路校区 知源楼-南楼 A204",
            CampusNameFormatter.normalize("新医科中心（杏林路校区） 知源楼-南楼 A204")
        )
        assertEquals(
            "杏林路校区",
            CampusNameFormatter.normalize("新医科中心(杏林路校区)")
        )
        assertEquals(
            "杏林路校区",
            CampusNameFormatter.normalize("新医科中心（杏林路）")
        )
        assertEquals(
            "杏林路校区 A101",
            CampusNameFormatter.normalize("新医科中心 A101")
        )
        assertEquals(
            "梅山路校区 教学楼 201",
            CampusNameFormatter.normalize("梅山路校区 教学楼 201")
        )
    }

    @Test
    fun `custom schedule expiry checks both date and timed window`() {
        val now = LocalDateTime.of(2026, 12, 15, 22, 0)
        val pastDay = CustomScheduleItem(1L, "值班", "2026-12-14", false, "10:00", "", "工作")
        val passedToday = CustomScheduleItem(2L, "打扫卫生", "2026-12-15", false, "21:00", "", "勤工俭学")
        val ongoingToday = CustomScheduleItem(3L, "晚自习", "2026-12-15", false, "21:45", "", "学业")
        val allDayToday = CustomScheduleItem(4L, "全天活动", "2026-12-15", true, "", "", "社团")
        val tomorrow = CustomScheduleItem(5L, "培训", "2026-12-16", false, "10:00", "", "勤工俭学")

        assertTrue(CustomSchedulePolicy.isExpired(pastDay, now))
        assertTrue(CustomSchedulePolicy.isExpired(passedToday, now))
        assertFalse(CustomSchedulePolicy.isExpired(ongoingToday, now))
        assertFalse(CustomSchedulePolicy.isExpired(allDayToday, now))
        assertFalse(CustomSchedulePolicy.isExpired(tomorrow, now))
    }
}
