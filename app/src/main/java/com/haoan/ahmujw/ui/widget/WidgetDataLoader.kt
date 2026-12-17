package com.haoan.ahmujw.ui.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.haoan.ahmujw.MainActivity
import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.data.local.db.AhmuDatabase
import com.haoan.ahmujw.data.local.db.CourseScheduleEntity
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.CustomScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.model.ThemeMode
import com.haoan.ahmujw.domain.model.WidgetBgStyle
import com.haoan.ahmujw.domain.model.WidgetColorScheme
import com.haoan.ahmujw.domain.model.WidgetStyleConfig
import com.haoan.ahmujw.domain.schedule.BellScheduleDefaults
import com.haoan.ahmujw.domain.schedule.CampusNameFormatter
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import com.haoan.ahmujw.domain.schedule.UpcomingExamNotice
import com.haoan.ahmujw.domain.schedule.WidgetDayScheduleState
import com.haoan.ahmujw.domain.schedule.WidgetScheduleResolver
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

internal data class WidgetSnapshot(
    val dayState: WidgetDayScheduleState,
    val weekCourses: List<CourseScheduleItem>,
    val weekExams: List<ExamTaskItem>,
    val weekSchedules: List<CustomScheduleItem>,
    val customBellPeriods: List<BellPeriod>,
    val currentWeek: Int,
    val showWeekend: Boolean,
    val upcomingExamNotices: List<UpcomingExamNotice>,
    val style: WidgetStyleConfig
)

internal data class WidgetGlancePalette(
    val surfaceBg: GlanceColorProvider,
    val subtleBg: GlanceColorProvider,
    val primaryText: GlanceColorProvider,
    val secondaryText: GlanceColorProvider,
    val blueAccent: GlanceColorProvider,
    val examWarningText: GlanceColorProvider,
    val examAccent: GlanceColorProvider,
    val examTintBg: GlanceColorProvider,
    val scheduleAccent: GlanceColorProvider,
    val scheduleTintBg: GlanceColorProvider
)

internal object WidgetDataLoader {

    private val colorfulAccents = listOf(
        Color(0xFF2563EB),
        Color(0xFF0D9488),
        Color(0xFFD97706),
        Color(0xFF7C3AED),
        Color(0xFFDB2777),
        Color(0xFF059669)
    )

    private val softBlueAccents = listOf(
        Color(0xFF2563EB),
        Color(0xFF3B82F6),
        Color(0xFF4F46E5),
        Color(0xFF0284C7),
        Color(0xFF6366F1)
    )

    private val colorfulLightBlocks = listOf(
        Color(0xFFDBEAFE),
        Color(0xFFCCFBF1),
        Color(0xFFFEF3C7),
        Color(0xFFEDE9FE),
        Color(0xFFFCE7F3),
        Color(0xFFD1FAE5)
    )

    private val colorfulDarkBlocks = listOf(
        Color(0xFF1E3A8A),
        Color(0xFF134E4A),
        Color(0xFF78350F),
        Color(0xFF4C1D95),
        Color(0xFF831843),
        Color(0xFF064E3B)
    )

    private val softBlueLightBlocks = listOf(
        Color(0xFFDBEAFE),
        Color(0xFFE0E7FF),
        Color(0xFFE0F2FE),
        Color(0xFFEDE9FE)
    )

    private val softBlueDarkBlocks = listOf(
        Color(0xFF1E3A8A),
        Color(0xFF312E81),
        Color(0xFF0C4A6E),
        Color(0xFF3B2F63)
    )

    fun buildGlancePalette(config: WidgetStyleConfig): WidgetGlancePalette {
        val bgAlpha = when (config.bgStyle) {
            WidgetBgStyle.SOLID -> 1.0f
            WidgetBgStyle.FROSTED -> config.bgOpacity.coerceIn(0.18f, 0.96f)
            WidgetBgStyle.TRANSPARENT -> 0.0f
        }
        val subtleAlpha = when (config.bgStyle) {
            WidgetBgStyle.SOLID -> 1.0f
            WidgetBgStyle.FROSTED -> (bgAlpha * 0.72f + 0.16f).coerceIn(0.28f, 0.92f)
            WidgetBgStyle.TRANSPARENT -> 0.56f
        }

        val lightSurface = Color(0xFFFFFFFF).copy(alpha = bgAlpha)
        val darkSurface = Color(0xFF16181D).copy(alpha = bgAlpha)
        val lightSubtle = Color(0xFFF3F5F9).copy(alpha = subtleAlpha)
        val darkSubtle = Color(0xFF22252D).copy(alpha = subtleAlpha)

        val lightPrimary = Color(0xFF0F172A)
        val darkPrimary = Color(0xFFF1F5F9)
        val lightSecondary = if (config.bgStyle == WidgetBgStyle.TRANSPARENT) Color(0xFF334155) else Color(0xFF64748B)
        val darkSecondary = if (config.bgStyle == WidgetBgStyle.TRANSPARENT) Color(0xFFCBD5E1) else Color(0xFF94A3B8)

        val lightAccent = when (config.colorScheme) {
            WidgetColorScheme.MINIMAL -> Color(0xFF0F172A)
            WidgetColorScheme.SOFT_BLUE, WidgetColorScheme.COLORFUL -> Color(0xFF2563EB)
        }
        val darkAccent = when (config.colorScheme) {
            WidgetColorScheme.MINIMAL -> Color(0xFFE2E8F0)
            WidgetColorScheme.SOFT_BLUE, WidgetColorScheme.COLORFUL -> Color(0xFF60A5FA)
        }

        fun pairProvider(light: Color, dark: Color): GlanceColorProvider = when (config.themeMode) {
            ThemeMode.LIGHT -> ColorProvider(day = light, night = light)
            ThemeMode.DARK -> ColorProvider(day = dark, night = dark)
            ThemeMode.SYSTEM -> ColorProvider(day = light, night = dark)
        }

        return WidgetGlancePalette(
            surfaceBg = pairProvider(lightSurface, darkSurface),
            subtleBg = pairProvider(lightSubtle, darkSubtle),
            primaryText = pairProvider(lightPrimary, darkPrimary),
            secondaryText = pairProvider(lightSecondary, darkSecondary),
            blueAccent = pairProvider(lightAccent, darkAccent),
            examWarningText = pairProvider(
                if (config.colorScheme == WidgetColorScheme.MINIMAL) Color(0xFF334155) else Color(0xFFB45309),
                if (config.colorScheme == WidgetColorScheme.MINIMAL) Color(0xFFCBD5E1) else Color(0xFFFBBF24)
            ),
            examAccent = pairProvider(Color(0xFFDC2626), Color(0xFFF87171)),
            examTintBg = pairProvider(
                Color(0xFFFEE2E2).copy(alpha = if (config.bgStyle == WidgetBgStyle.TRANSPARENT) 0.78f else 0.92f),
                Color(0xFF451A1A).copy(alpha = if (config.bgStyle == WidgetBgStyle.TRANSPARENT) 0.78f else 0.92f)
            ),
            scheduleAccent = pairProvider(Color(0xFF059669), Color(0xFF34D399)),
            scheduleTintBg = pairProvider(
                Color(0xFFD1FAE5).copy(alpha = if (config.bgStyle == WidgetBgStyle.TRANSPARENT) 0.78f else 0.92f),
                Color(0xFF0D3327).copy(alpha = if (config.bgStyle == WidgetBgStyle.TRANSPARENT) 0.78f else 0.92f)
            )
        )
    }

    fun accentColor(courseName: String, scheme: WidgetColorScheme): Color {
        val hash = courseName.hashCode() and 0x7FFFFFFF
        return when (scheme) {
            WidgetColorScheme.MINIMAL -> Color(0xFF64748B)
            WidgetColorScheme.SOFT_BLUE -> softBlueAccents[hash % softBlueAccents.size]
            WidgetColorScheme.COLORFUL -> colorfulAccents[hash % colorfulAccents.size]
        }
    }

    fun courseBlockProvider(courseName: String, config: WidgetStyleConfig): GlanceColorProvider {
        val hash = courseName.hashCode() and 0x7FFFFFFF
        val alpha = if (config.bgStyle == WidgetBgStyle.TRANSPARENT) 0.78f else 0.94f
        val (lightCol, darkCol) = when (config.colorScheme) {
            WidgetColorScheme.MINIMAL -> Color(0xFFF1F5F9) to Color(0xFF262A34)
            WidgetColorScheme.SOFT_BLUE -> softBlueLightBlocks[hash % softBlueLightBlocks.size] to softBlueDarkBlocks[hash % softBlueDarkBlocks.size]
            WidgetColorScheme.COLORFUL -> colorfulLightBlocks[hash % colorfulLightBlocks.size] to colorfulDarkBlocks[hash % colorfulDarkBlocks.size]
        }
        val l = lightCol.copy(alpha = alpha)
        val d = darkCol.copy(alpha = alpha)
        return when (config.themeMode) {
            ThemeMode.LIGHT -> ColorProvider(day = l, night = l)
            ThemeMode.DARK -> ColorProvider(day = d, night = d)
            ThemeMode.SYSTEM -> ColorProvider(day = l, night = d)
        }
    }

    suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val prefs = EncryptedSessionStore(context.applicationContext).preferencesFlow.first()
        val dao = AhmuDatabase.getInstance(context.applicationContext).academicDao()
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)

        val semesters = runCatching { dao.observeSemesters().first() }.getOrDefault(emptyList())
        val currentSem = semesters.firstOrNull { it.isCurrent } ?: semesters.firstOrNull()
        val semInfo = currentSem?.let {
            SemesterInfo(
                id = it.id,
                code = it.code,
                year = it.year,
                termNumber = it.termNumber,
                season = it.season,
                startDate = it.startDate,
                endDate = it.endDate,
                weekStartDay = it.weekStartDay,
                isCurrent = it.isCurrent
            )
        }

        val currentWeek = ScheduleCalculator.computeTeachingWeek(semInfo, today) ?: 1
        val tomorrowWeek = ScheduleCalculator.computeTeachingWeek(semInfo, tomorrow) ?: currentWeek

        val monday = today.with(DayOfWeek.MONDAY)
        val sunday = monday.plusDays(6)
        val rangeEnd = if (tomorrow.isAfter(sunday)) tomorrow else sunday

        val rangeEntities = runCatching {
            dao.observeCoursesInRange(monday.toString(), rangeEnd.toString()).first()
        }.getOrDefault(emptyList())

        val allCourses = rangeEntities.map { it.toDomain() }
        val todayStr = today.toString()
        val tomorrowStr = tomorrow.toString()

        val todayCourses = allCourses.filter { it.date == todayStr }
        val tomorrowCourses = allCourses.filter { it.date == tomorrowStr }
        val weekCourses = allCourses.filter {
            val d = runCatching { LocalDate.parse(it.date) }.getOrNull() ?: return@filter false
            !d.isBefore(monday) && !d.isAfter(sunday)
        }

        val exams = if (currentSem != null) {
            runCatching { dao.observeExamTasks(currentSem.id).first() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val examDomainList = exams.map { e ->
            ExamTaskItem(
                examTaskId = e.examTaskId,
                lessonId = e.lessonId,
                lessonNo = e.lessonNo,
                courseCode = e.courseCode,
                courseName = e.courseName,
                date = e.date,
                timeStart = e.timeStart,
                timeEnd = e.timeEnd,
                placeName = CampusNameFormatter.normalize(e.placeName),
                examType = e.examType,
                examTypeName = e.examTypeName,
                finished = e.finished
            )
        }

        val todayExams = examDomainList.filter { it.date.take(10) == todayStr }
        val tomorrowExams = examDomainList.filter { it.date.take(10) == tomorrowStr }
        val weekExams = examDomainList.filter { e ->
            val d = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull() ?: return@filter false
            !d.isBefore(monday) && !d.isAfter(sunday)
        }

        val todaySchedules = prefs.customSchedules.filter { it.date.take(10) == todayStr }
        val tomorrowSchedules = prefs.customSchedules.filter { it.date.take(10) == tomorrowStr }
        val weekSchedules = prefs.customSchedules.filter { s ->
            val d = runCatching { LocalDate.parse(s.date.take(10)) }.getOrNull() ?: return@filter false
            !d.isBefore(monday) && !d.isAfter(sunday)
        }

        val dayState = WidgetScheduleResolver.resolve(
            todayCourses = todayCourses,
            tomorrowCourses = tomorrowCourses,
            currentWeek = currentWeek,
            tomorrowWeek = tomorrowWeek,
            now = now,
            tomorrowSwitchHour = prefs.widgetStyle.tomorrowSwitchHour,
            todayExams = todayExams,
            tomorrowExams = tomorrowExams,
            todaySchedules = todaySchedules,
            tomorrowSchedules = tomorrowSchedules
        )

        val upcomingNotices = WidgetScheduleResolver.resolveUpcomingExamNotices(
            exams = examDomainList,
            countdowns = prefs.countdowns,
            today = today,
            nowTime = now.toLocalTime()
        )

        return WidgetSnapshot(
            dayState = dayState,
            weekCourses = weekCourses,
            weekExams = weekExams,
            weekSchedules = weekSchedules,
            customBellPeriods = prefs.customBellPeriods,
            currentWeek = currentWeek,
            showWeekend = prefs.showWeekend,
            upcomingExamNotices = upcomingNotices,
            style = prefs.widgetStyle
        )
    }

    fun openScheduleAction(context: Context): Action {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_TAB, MainActivity.TAB_SCHEDULE)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return actionStartActivity(intent)
    }

    fun resolveWeekGridBands(customBellPeriods: List<BellPeriod>): List<Pair<String, String>> {
        val resolved = BellScheduleDefaults.resolvePeriods(customBellPeriods)
        val t1 = resolved.firstOrNull { it.unit == 1 }?.startTime ?: "08:30"
        val t3 = resolved.firstOrNull { it.unit == 3 }?.startTime ?: "10:10"
        val t5 = resolved.firstOrNull { it.unit == 5 }?.startTime ?: "14:00"
        val t8 = resolved.firstOrNull { it.unit == 8 }?.startTime ?: "16:30"
        val t9 = resolved.firstOrNull { it.unit == 9 }?.startTime ?: "19:00"
        return listOf(
            "1-2" to t1,
            "3-4" to t3,
            "5-7" to t5,
            "8" to t8,
            "晚" to t9
        )
    }

    fun bandIndexForUnit(startUnit: Int): Int = when {
        startUnit <= 2 -> 0
        startUnit <= 4 -> 1
        startUnit <= 7 -> 2
        startUnit == 8 -> 3
        else -> 4
    }

    fun bandIndexForTime(timeStr: String, isAllDay: Boolean = false): Int {
        if (isAllDay) return 4
        val clean = timeStr.trim()
        return when {
            clean < "10:05" -> 0
            clean < "13:30" -> 1
            clean < "16:25" -> 2
            clean < "18:30" -> 3
            else -> 4
        }
    }

    private fun CourseScheduleEntity.toDomain() = CourseScheduleItem(
        lessonId = lessonId,
        lessonNo = lessonNo,
        courseCode = courseCode,
        courseName = courseName,
        date = date,
        startUnit = startUnit,
        endUnit = endUnit,
        startTime = startTime,
        endTime = endTime,
        roomName = CampusNameFormatter.normalize(roomName),
        buildingName = CampusNameFormatter.normalize(buildingName),
        fullAddress = CampusNameFormatter.normalize(fullAddress),
        teacherNames = teacherNamesJoined.split('|', ',').map { it.trim() }.filter { it.isNotEmpty() },
        weeksText = weeksText,
        weekState = weekState
    )
}
