package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.BellPeriod

/**
 * Default AHMU 1..13 period bell schedule verified against live `jwwx` `start_time`/`end_time`
 * responses (40-minute classes with 10-minute breaks, lunch break after 4th, dinner after 8th).
 * User-customized overrides from settings take precedence when supplied.
 */
object BellScheduleDefaults {
    val defaultPeriods: List<BellPeriod> = listOf(
        BellPeriod(1, "08:30", "09:10"),
        BellPeriod(2, "09:20", "10:00"),
        BellPeriod(3, "10:10", "10:50"),
        BellPeriod(4, "11:00", "11:40"),
        BellPeriod(5, "14:00", "14:40"),
        BellPeriod(6, "14:50", "15:30"),
        BellPeriod(7, "15:40", "16:20"),
        BellPeriod(8, "16:30", "17:10"),
        BellPeriod(9, "19:00", "19:40"),
        BellPeriod(10, "19:50", "20:30"),
        BellPeriod(11, "20:40", "21:20"),
        BellPeriod(12, "21:30", "22:10"),
        BellPeriod(13, "22:20", "23:00")
    )

    fun resolvePeriods(customOverrides: List<BellPeriod>): List<BellPeriod> {
        if (customOverrides.isEmpty()) return defaultPeriods
        val overrideMap = customOverrides.associateBy { it.unit }
        return defaultPeriods.map { overrideMap[it.unit] ?: it }
    }

    fun resolveTimeRange(
        startUnit: Int,
        endUnit: Int,
        apiStartTime: String?,
        apiEndTime: String?,
        customOverrides: List<BellPeriod> = emptyList()
    ): Pair<String, String> {
        val cleanApiStart = apiStartTime?.trim().orEmpty()
        val cleanApiEnd = apiEndTime?.trim().orEmpty()
        if (cleanApiStart.isNotEmpty() && cleanApiEnd.isNotEmpty()) {
            return cleanApiStart to cleanApiEnd
        }
        val periods = resolvePeriods(customOverrides)
        val start = periods.firstOrNull { it.unit == startUnit }?.startTime ?: cleanApiStart
        val end = periods.firstOrNull { it.unit == endUnit }?.endTime ?: cleanApiEnd
        return start to end
    }
}
