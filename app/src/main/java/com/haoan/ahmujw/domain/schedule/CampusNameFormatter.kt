package com.haoan.ahmujw.domain.schedule

import com.haoan.ahmujw.domain.model.CustomScheduleItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Normalizes verbose AHMU campus labels globally so "新医科中心（杏林路校区）" / "新医科中心"
 * always renders concisely as "杏林路校区" across exams, timetable, empty rooms, widgets, and alerts.
 */
object CampusNameFormatter {
    private val XIN_YI_KE_PATTERNS = listOf(
        Regex("""新医科中心\s*[（(]\s*杏林路(?:校区)?\s*[）)]"""),
        Regex("""新医科中心\s*杏林路(?:校区)?"""),
        Regex("""新医科中心""")
    )

    private val COMPACT_CAMPUS_PREFIXES = listOf(
        Regex("""^杏林路校区[\s·\-—–/]*"""),
        Regex("""^梅山路校区[\s·\-—–/]*"""),
        Regex("""^翡翠路校区[\s·\-—–/]*"""),
        Regex("""^巢湖校区[\s·\-—–/]*""")
    )

    fun normalize(raw: String): String {
        if (raw.isBlank() || !raw.contains("新医科中心")) return raw
        var result = raw
        for (pattern in XIN_YI_KE_PATTERNS) {
            result = pattern.replace(result, "杏林路校区")
        }
        return result.replace("杏林路校区校区", "杏林路校区").trim()
    }

    /**
     * Strips verbose campus prefixes in compact 2-column widget tiles so the actual building/room
     * name stays legible instead of being truncated to "杏...".
     */
    fun stripCampusPrefix(raw: String): String {
        val normalized = normalize(raw).trim()
        if (normalized.isBlank()) return ""
        var result = normalized
        for (pattern in COMPACT_CAMPUS_PREFIXES) {
            result = pattern.replace(result, "")
        }
        return result.trim().ifBlank { normalized }
    }
}

object CustomSchedulePolicy {
    fun parseClock(raw: String): LocalTime? {
        val parts = raw.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }

    /**
     * A custom schedule is expired once its date has passed, or (for timed schedules today)
     * once its 30-minute default window after start time has elapsed.
     */
    fun isExpired(sc: CustomScheduleItem, now: LocalDateTime): Boolean {
        val scDate = runCatching { LocalDate.parse(sc.date.take(10)) }.getOrNull() ?: return false
        val today = now.toLocalDate()
        if (scDate.isBefore(today)) return true
        if (scDate.isAfter(today)) return false
        if (sc.allDay) return false
        val startTime = parseClock(sc.time) ?: return false
        return now.isAfter(LocalDateTime.of(scDate, startTime).plusMinutes(30))
    }
}
