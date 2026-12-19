package com.haoan.ahmujw.domain.space

import kotlin.math.roundToInt

/**
 * Pure time-range, step-snapping, conflict checking, and status helpers for `kjyy`.
 */
object SpaceTimeUtils {

    fun minsToHhmm(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 24 * 60)
        val h = clamped / 60
        val m = clamped % 60
        return "%02d:%02d".format(h, m)
    }

    fun hhmmToMins(raw: String, fallback: Int = 450): Int {
        val parts = raw.trim().split(":")
        if (parts.size < 2) return fallback
        val h = parts[0].toIntOrNull() ?: return fallback
        val m = parts[1].toIntOrNull() ?: return fallback
        return (h * 60 + m).coerceIn(0, 24 * 60)
    }

    fun snapToStep(
        rawMinutes: Float,
        stepMinutes: Int,
        minBound: Int,
        maxBound: Int
    ): Int {
        val safeStep = stepMinutes.coerceAtLeast(1)
        val snapped = (rawMinutes / safeStep).roundToInt() * safeStep
        return snapped.coerceIn(minBound, maxBound)
    }

    fun formatDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}小时${m}分"
            h > 0 -> "${h}小时"
            else -> "${m}分钟"
        }
    }

    fun hasOverlap(
        startMin: Int,
        endMin: Int,
        occupied: List<TimeRangeMinutes>
    ): Boolean {
        if (endMin <= startMin) return false
        return occupied.any { seg ->
            seg.endMin > startMin && seg.startMin < endMin
        }
    }

    fun parseSeatStatus(statusCode: String, statusName: String): SeatStatus {
        val name = statusName.trim()
        return when {
            statusCode == "1" || name.contains("空闲") || name.contains("可用") -> SeatStatus.FREE
            statusCode == "2" || name.contains("已预约") || name == "预约" -> SeatStatus.BOOKED
            statusCode == "3" || name.contains("使用") || name.contains("已用") -> SeatStatus.IN_USE
            statusCode == "4" || name.contains("暂离") || name.contains("临时离开") -> SeatStatus.TEMP_LEAVE
            statusCode == "5" || name.contains("停用") || name.contains("维护") || name.contains("关闭") -> SeatStatus.CLOSED
            else -> SeatStatus.UNAVAILABLE
        }
    }

    fun stripHtmlBasic(raw: String): String {
        return raw
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>|</div>|</li>|</h[1-6]>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}
