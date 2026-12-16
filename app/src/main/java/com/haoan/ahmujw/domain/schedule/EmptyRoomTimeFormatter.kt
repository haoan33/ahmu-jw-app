package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.ClassroomOccupancyItem

data class RoomFreeTimeSegment(
    val startUnit: Int,
    val endUnit: Int,
    val startTime: String,
    val endTime: String,
    val startMinutes: Int,
    val endMinutes: Int
)

/**
 * Converts per-period classroom occupancy flags into human-readable clock time ranges
 * based on the active bell schedule (default or user-customized).
 */
object EmptyRoomTimeFormatter {
    fun resolvePeriodsForUnits(
        unitCount: Int,
        customOverrides: List<BellPeriod>
    ): List<BellPeriod> {
        val count = unitCount.coerceIn(10, 14)
        val base = BellScheduleDefaults.resolvePeriods(customOverrides)
        return if (count <= base.size) {
            base.take(count)
        } else {
            val period14 = customOverrides.firstOrNull { it.unit == 14 } ?: BellPeriod(14, "23:10", "23:50")
            base + period14
        }
    }

    fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun formatMinutes(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        return "%02d:%02d".format(clamped / 60, clamped % 60)
    }

    fun computeFreeSegments(
        room: ClassroomOccupancyItem,
        periods: List<BellPeriod>
    ): List<RoomFreeTimeSegment> {
        if (periods.isEmpty()) return emptyList()
        val ordered = periods.sortedBy { it.unit }
        val segments = mutableListOf<RoomFreeTimeSegment>()
        var runStart: BellPeriod? = null
        var runEnd: BellPeriod? = null

        for (period in ordered) {
            if (room.isFreeAt(period.unit)) {
                if (runStart == null) {
                    runStart = period
                    runEnd = period
                } else {
                    runEnd = period
                }
            } else if (runStart != null && runEnd != null) {
                buildSegment(runStart, runEnd)?.let(segments::add)
                runStart = null
                runEnd = null
            }
        }
        if (runStart != null && runEnd != null) {
            buildSegment(runStart, runEnd)?.let(segments::add)
        }
        return segments
    }

    private fun buildSegment(start: BellPeriod, end: BellPeriod): RoomFreeTimeSegment? {
        val sMin = parseMinutes(start.startTime) ?: return null
        val eMin = parseMinutes(end.endTime) ?: return null
        if (eMin <= sMin) return null
        return RoomFreeTimeSegment(
            startUnit = start.unit,
            endUnit = end.unit,
            startTime = start.startTime.trim(),
            endTime = end.endTime.trim(),
            startMinutes = sMin,
            endMinutes = eMin
        )
    }

    fun isAllDayFree(
        segments: List<RoomFreeTimeSegment>,
        periods: List<BellPeriod>
    ): Boolean {
        if (segments.size != 1 || periods.isEmpty()) return false
        val firstUnit = periods.minOf { it.unit }
        val lastUnit = periods.maxOf { it.unit }
        return segments[0].startUnit == firstUnit && segments[0].endUnit == lastUnit
    }

    fun formatStatusBadge(
        segments: List<RoomFreeTimeSegment>,
        periods: List<BellPeriod>,
        nowMinutes: Int?
    ): String {
        if (segments.isEmpty()) return "今日已满"
        val allDay = isAllDayFree(segments, periods)
        if (nowMinutes != null) {
            val active = segments.firstOrNull { nowMinutes in it.startMinutes until it.endMinutes }
            if (active != null) {
                return if (allDay) "全天可去" else "可用至 ${active.endTime}"
            }
            val next = segments.firstOrNull { it.startMinutes > nowMinutes }
            if (next != null) {
                return "${next.startTime} 起空"
            }
            return "今日后续无空"
        }
        if (allDay) return "全天空闲"
        val totalMinutes = segments.sumOf { (it.endMinutes - it.startMinutes).coerceAtLeast(0) }
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "空闲 ${hours}小时${mins}分"
            hours > 0 -> "空闲 ${hours}小时"
            else -> "空闲 ${mins}分钟"
        }
    }
}
