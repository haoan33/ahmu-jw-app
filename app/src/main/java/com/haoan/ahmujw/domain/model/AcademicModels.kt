package com.haoan.ahmujw.domain.model

import kotlinx.serialization.Serializable

enum class GlassLevel {
    FULL,
    MEDIUM,
    OFF
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
data class CountdownItem(
    val id: Long,
    val title: String,
    val targetDate: String,
    val tag: String = "自定义"
)

@Serializable
data class BellPeriod(
    val unit: Int,
    val startTime: String,
    val endTime: String
)

@Serializable
data class SemesterInfo(
    val id: String,
    val code: String,
    val year: String,
    val termNumber: String,
    val season: String,
    val startDate: String,
    val endDate: String,
    val weekStartDay: Int = 1,
    val isCurrent: Boolean = false
)

@Serializable
data class CourseScheduleItem(
    val lessonId: Long,
    val lessonNo: String,
    val courseCode: String,
    val courseName: String,
    val date: String,
    val startUnit: Int,
    val endUnit: Int,
    val startTime: String,
    val endTime: String,
    val roomName: String,
    val buildingName: String,
    val fullAddress: String,
    val teacherNames: List<String>,
    val weeksText: String,
    val weekState: String
)

@Serializable
data class ExamGradeDetail(
    val type: String,
    val scoreText: String,
    val passed: Boolean
)

@Serializable
data class CourseGradeItem(
    val id: Long,
    val code: String,
    val courseCode: String,
    val courseName: String,
    val credit: Double,
    val gpa: Double?,
    val scoreText: String,
    val passed: Boolean,
    val isDelay: Boolean,
    val details: List<ExamGradeDetail>
)

@Serializable
data class SemesterGradeGroup(
    val semesterId: Long,
    val semesterCode: String,
    val semesterCredits: String,
    val semesterGpa: String,
    val lessons: List<CourseGradeItem>
)

@Serializable
data class GradeSummary(
    val totalCredits: String,
    val totalGpa: String,
    val semesters: List<SemesterGradeGroup>
)

@Serializable
data class ExamTaskItem(
    val examTaskId: String,
    val lessonId: Long,
    val lessonNo: String,
    val courseCode: String,
    val courseName: String,
    val date: String,
    val timeStart: String,
    val timeEnd: String,
    val placeName: String,
    val examType: Int,
    val examTypeName: String,
    val finished: Boolean
)

@Serializable
data class BuildingInfo(
    val id: String,
    val code: String,
    val name: String
)

@Serializable
data class CampusInfo(
    val id: String,
    val code: String,
    val name: String,
    val buildings: List<BuildingInfo>
)

@Serializable
data class ClassroomOccupancyItem(
    val roomId: String,
    val roomCode: String,
    val roomName: String,
    val roomType: String,
    val buildingCode: String,
    val buildingName: String,
    val campusCode: String,
    val campusName: String,
    val floor: String,
    val capacity: Int,
    val occupyUnits: String,
    val maxUnit: Int
) {
    fun isFreeAt(unit: Int): Boolean {
        if (unit < 1 || unit > occupyUnits.length) return false
        return occupyUnits[unit - 1] == '0'
    }

    fun isFreeInRange(startUnit: Int, endUnit: Int): Boolean {
        if (startUnit < 1 || endUnit < startUnit || endUnit > occupyUnits.length) return false
        return (startUnit..endUnit).all { occupyUnits[it - 1] == '0' }
    }
}

@Serializable
data class OtherExamSignedUp(
    val signUpId: String,
    val subject: String,
    val startDateTime: String,
    val endDateTime: String,
    val campus: String,
    val location: String,
    val paymentStatus: String,
    val signUpDate: String,
    val allowCancel: Boolean
)

@Serializable
data class OtherExamGrade(
    val projectName: String,
    val semesterName: String,
    val subject: String,
    val scoreText: String,
    val passed: Boolean
)

@Serializable
data class StudyPlanCourse(
    val category: String,
    val courseCode: String,
    val seqIndex: String,
    val courseName: String,
    val credits: Double,
    val totalHours: Int,
    val lectureHours: Int,
    val labHours: Int,
    val practiceHours: Int,
    val discussionHours: Int,
    val outsideHours: Int,
    val suggestedTerms: List<Int>,
    val examMode: String,
    val isRequired: Boolean,
    val department: String,
    val teachingGroup: String
)

@Serializable
data class StudyPlanGroup(
    val category: String,
    val subtotalCredits: Double?,
    val subtotalHours: Int?,
    val courses: List<StudyPlanCourse>
)

@Serializable
data class PlanCompletionCourse(
    val seq: String,
    val courseCode: String,
    val courseName: String,
    val requiredCredits: Double,
    val earnedCredits: Double,
    val scoreText: String,
    val passed: Boolean,
    val remark: String
)

@Serializable
data class PlanCompletionGroup(
    val title: String,
    val requiredCredits: Double,
    val earnedCredits: Double,
    val gapText: String,
    val courses: List<PlanCompletionCourse>
)

@Serializable
data class PlanCompletionSummary(
    val requiredCredits: String,
    val earnedCredits: String,
    val gpa: String,
    val auditStatus: String,
    val auditTime: String,
    val groups: List<PlanCompletionGroup>
)

@Serializable
data class CalendarWeekRow(
    val monthLabel: String,
    val dayCells: List<String>,
    val weekLabel: String,
    val weekNumber: Int?
)

@Serializable
data class SchoolCalendarInfo(
    val semesterLabel: String,
    val dateRangeLabel: String,
    val startDateText: String,
    val endDateText: String,
    val totalWeeks: Int?,
    val weeks: List<CalendarWeekRow>,
    val startDateIso: String = "",
    val endDateIso: String = "",
    val holidayDates: List<String> = emptyList()
)

@Serializable
data class ElectiveCourseStatus(
    val isOpen: Boolean,
    val message: String,
    val roundTitles: List<String> = emptyList()
)

@Serializable
data class CustomScheduleItem(
    val id: Long,
    val title: String,
    val date: String,
    val allDay: Boolean = false,
    val time: String = "",
    val place: String = "",
    val tag: String = "日程"
)

@Serializable
enum class WidgetBgStyle {
    SOLID,
    FROSTED,
    TRANSPARENT
}

@Serializable
enum class WidgetColorScheme {
    MINIMAL,
    SOFT_BLUE,
    COLORFUL
}

@Serializable
data class WidgetStyleConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val bgStyle: WidgetBgStyle = WidgetBgStyle.FROSTED,
    val bgOpacity: Float = 0.88f,
    val cornerRadiusDp: Int = 20,
    val colorScheme: WidgetColorScheme = WidgetColorScheme.SOFT_BLUE,
    val fontScale: Float = 1.0f,
    val showTeacher: Boolean = true,
    val showExamFooter: Boolean = true,
    val tomorrowSwitchHour: Int = 0
)
