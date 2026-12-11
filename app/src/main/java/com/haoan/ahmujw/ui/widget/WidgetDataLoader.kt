package com.haoan.ahmujw.ui.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import com.haoan.ahmujw.data.local.db.AhmuDatabase
import com.haoan.ahmujw.data.local.db.CourseScheduleEntity
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

internal data class WidgetSnapshot(
    val todayCourses: List<CourseScheduleItem>,
    val weekCourses: List<CourseScheduleItem>,
    val currentWeek: Int,
    val upcomingExam: ExamTaskItem?,
    val upcomingExamDaysLeft: Long?
)

internal object WidgetDataLoader {

    private val accentPalette = listOf(
        Color(0xFF2563EB),
        Color(0xFF0D9488),
        Color(0xFFD97706),
        Color(0xFF7C3AED),
        Color(0xFFDB2777),
        Color(0xFF059669)
    )

    private val cardLightPalette = listOf(
        Color(0xFFDBEAFE),
        Color(0xFFCCFBF1),
        Color(0xFFFEF3C7),
        Color(0xFFEDE9FE),
        Color(0xFFFCE7F3),
        Color(0xFFD1FAE5)
    )

    private val cardDarkPalette = listOf(
        Color(0xFF1E3A8A),
        Color(0xFF134E4A),
        Color(0xFF78350F),
        Color(0xFF4C1D95),
        Color(0xFF831843),
        Color(0xFF064E3B)
    )

    val surfaceBg: GlanceColorProvider = ColorProvider(
        day = Color(0xFFFFFFFF),
        night = Color(0xFF16181D)
    )

    val subtleBg: GlanceColorProvider = ColorProvider(
        day = Color(0xFFF3F5F9),
        night = Color(0xFF22252D)
    )

    val primaryText: GlanceColorProvider = ColorProvider(
        day = Color(0xFF0F172A),
        night = Color(0xFFF1F5F9)
    )

    val secondaryText: GlanceColorProvider = ColorProvider(
        day = Color(0xFF64748B),
        night = Color(0xFF94A3B8)
    )

    val blueAccent: GlanceColorProvider = ColorProvider(
        day = Color(0xFF2563EB),
        night = Color(0xFF60A5FA)
    )

    val examWarningText: GlanceColorProvider = ColorProvider(
        day = Color(0xFFB45309),
        night = Color(0xFFFBBF24)
    )

    fun accentColor(courseName: String): Color {
        val idx = (courseName.hashCode() and 0x7FFFFFFF) % accentPalette.size
        return accentPalette[idx]
    }

    fun courseBlockProvider(courseName: String): GlanceColorProvider {
        val idx = (courseName.hashCode() and 0x7FFFFFFF) % cardLightPalette.size
        return ColorProvider(day = cardLightPalette[idx], night = cardDarkPalette[idx])
    }

    suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val dao = AhmuDatabase.getInstance(context).academicDao()
        val now = LocalDateTime.now()
        val today = now.toLocalDate()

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

        val weekNum = ScheduleCalculator.computeTeachingWeek(semInfo, today) ?: 1
        val monday = today.with(DayOfWeek.MONDAY)
        val sunday = monday.plusDays(6)

        val weekEntities = runCatching {
            dao.observeCoursesInRange(monday.toString(), sunday.toString()).first()
        }.getOrDefault(emptyList())

        val weekCourses = weekEntities.map { it.toDomain() }
        val todayStr = today.toString()
        val todayCourses = weekCourses.filter { it.date == todayStr }

        val exams = if (currentSem != null) {
            runCatching { dao.observeExamTasks(currentSem.id).first() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val upcoming = exams
            .filter { !it.finished }
            .mapNotNull { e ->
                val date = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull() ?: return@mapNotNull null
                if (date.isBefore(today)) return@mapNotNull null
                val item = ExamTaskItem(
                    examTaskId = e.examTaskId,
                    lessonId = e.lessonId,
                    lessonNo = e.lessonNo,
                    courseCode = e.courseCode,
                    courseName = e.courseName,
                    date = e.date,
                    timeStart = e.timeStart,
                    timeEnd = e.timeEnd,
                    placeName = e.placeName,
                    examType = e.examType,
                    examTypeName = e.examTypeName,
                    finished = e.finished
                )
                item to ChronoUnit.DAYS.between(today, date)
            }
            .minByOrNull { it.second }

        return WidgetSnapshot(
            todayCourses = todayCourses,
            weekCourses = weekCourses,
            currentWeek = weekNum,
            upcomingExam = upcoming?.first,
            upcomingExamDaysLeft = upcoming?.second
        )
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
        roomName = roomName,
        buildingName = buildingName,
        fullAddress = fullAddress,
        teacherNames = teacherNamesJoined.split('|', ',').map { it.trim() }.filter { it.isNotEmpty() },
        weeksText = weeksText,
        weekState = weekState
    )
}
