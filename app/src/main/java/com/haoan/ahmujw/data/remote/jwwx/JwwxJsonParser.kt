package com.haoan.ahmujw.data.remote.jwwx

import com.haoan.ahmujw.core.storage.JwwxSession
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.BuildingInfo
import com.haoan.ahmujw.domain.model.CampusInfo
import com.haoan.ahmujw.domain.model.ClassroomOccupancyItem
import com.haoan.ahmujw.domain.model.CourseGradeItem
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ExamGradeDetail
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GradeSummary
import com.haoan.ahmujw.domain.model.OtherExamGrade
import com.haoan.ahmujw.domain.model.OtherExamSignedUp
import com.haoan.ahmujw.domain.model.SemesterGradeGroup
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.BellScheduleDefaults
import com.haoan.ahmujw.domain.schedule.CampusNameFormatter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.Base64

class JwwxApiException(
    val errCode: String,
    val errMsg: String
) : IOException("jwwx error [$errCode]: $errMsg") {
    fun isAuthExpired(): Boolean =
        errCode != "00000" && (
            errMsg.contains("登录", ignoreCase = true) ||
                errMsg.contains("token", ignoreCase = true) ||
                errMsg.contains("失效") ||
                errMsg.contains("过期") ||
                errCode == "10001" ||
                errCode == "401"
            )
}

@Serializable
internal data class JwwxEnvelope(
    @SerialName("business_data") val businessData: String = "",
    @SerialName("err_code") val errCode: String = "",
    @SerialName("err_msg") val errMsg: String = ""
)

@Serializable
internal data class OidcLoginBizTypeDto(
    val id: String = "",
    val name: String = "",
    @SerialName("campus_id") val campusId: String = ""
)

@Serializable
internal data class OidcLoginUserInfoDto(
    @SerialName("user_code") val userCode: String = "",
    @SerialName("user_name") val userName: String = "",
    @SerialName("depart_name") val departName: String = "",
    @SerialName("biz_type_infos") val bizTypeInfos: List<OidcLoginBizTypeDto> = emptyList()
)

@Serializable
internal data class OidcLoginDataDto(
    val token: String = "",
    val secret: String = "",
    @SerialName("cur_identity") val curIdentity: String = "0",
    val roleId: String = "1",
    @SerialName("user_info") val userInfo: OidcLoginUserInfoDto? = null
)

@Serializable
internal data class SemesterDto(
    val id: String = "",
    val code: String = "",
    val year: String = "",
    val name: String = "",
    val season: String = "",
    @SerialName("start_date") val startDate: String = "",
    @SerialName("end_date") val endDate: String = "",
    @SerialName("week_start_day") val weekStartDay: Int = 1
)

@Serializable
internal data class SemesterResponseDto(
    @SerialName("cur_semester_id") val curSemesterId: String = "",
    val semesters: List<SemesterDto> = emptyList()
)

@Serializable
internal data class RoomRefDto(
    val id: Long = 0L,
    val code: String = "",
    val name: String = "",
    val building: String = "",
    val address: String = ""
)

@Serializable
internal data class TeacherRefDto(
    val id: Long = 0L,
    val code: String = "",
    val name: String = ""
)

@Serializable
internal data class CourseTableDto(
    @SerialName("lesson_id") val lessonId: Long = 0L,
    @SerialName("lesson_no") val lessonNo: String = "",
    @SerialName("course_code") val courseCode: String = "",
    @SerialName("course_name") val courseName: String = "",
    val date: String = "",
    @SerialName("start_unit") val startUnit: Int = 1,
    @SerialName("end_unit") val endUnit: Int = 1,
    @SerialName("start_time") val startTime: String = "",
    @SerialName("end_time") val endTime: String = "",
    val rooms: List<RoomRefDto> = emptyList(),
    val teachers: List<TeacherRefDto> = emptyList(),
    val weeks: String = "",
    val weekstate: String = ""
)

@Serializable
internal data class ExamGradeDetailDto(
    val type: String = "",
    @SerialName("score_text") val scoreText: String = "",
    val passed: String = ""
)

@Serializable
internal data class LessonGradeDto(
    val id: Long = 0L,
    val code: String = "",
    @SerialName("course_code") val courseCode: String = "",
    @SerialName("course_name") val courseName: String = "",
    @SerialName("course_credit") val courseCredit: String = "0",
    @SerialName("course_gp") val courseGp: String = "",
    @SerialName("score_text") val scoreText: String = "",
    val passed: String = "",
    val delay: String = "",
    @SerialName("exam_grades") val examGrades: List<ExamGradeDetailDto> = emptyList()
)

@Serializable
internal data class SemesterGradeDto(
    val id: Long = 0L,
    val code: String = "",
    @SerialName("semester_credits") val semesterCredits: String = "0",
    @SerialName("semester_gp") val semesterGp: String = "0",
    val lessons: List<LessonGradeDto> = emptyList()
)

@Serializable
internal data class GradesResponseDto(
    @SerialName("total_credits") val totalCredits: String = "0",
    @SerialName("total_gp") val totalGp: String = "0",
    @SerialName("semester_lessons") val semesterLessons: List<SemesterGradeDto> = emptyList()
)

@Serializable
internal data class ExamTaskDto(
    @SerialName("exam_task_id") val examTaskId: String = "",
    @SerialName("lesson_id") val lessonId: Long = 0L,
    @SerialName("lesson_no") val lessonNo: String = "",
    @SerialName("course_code") val courseCode: String = "",
    @SerialName("course_name") val courseName: String = "",
    val date: String = "",
    @SerialName("time_start") val timeStart: String = "",
    @SerialName("time_end") val timeEnd: String = "",
    @SerialName("place_name") val placeName: String = "",
    @SerialName("exam_type") val examType: Int = 0,
    @SerialName("exam_type_name") val examTypeName: String = "",
    val finished: Boolean = false
)

@Serializable
internal data class BuildingDto(
    val id: String = "",
    val code: String = "",
    val name: String = ""
)

@Serializable
internal data class CampusDto(
    val id: String = "",
    val code: String = "",
    val name: String = "",
    val buildings: List<BuildingDto> = emptyList()
)

@Serializable
internal data class RoomOccupancyDto(
    @SerialName("room_id") val roomId: String = "",
    @SerialName("room_code") val roomCode: String = "",
    @SerialName("room_name") val roomName: String = "",
    @SerialName("room_type") val roomType: String = "",
    @SerialName("building_code") val buildingCode: String = "",
    @SerialName("building_name") val buildingName: String = "",
    @SerialName("campus_code") val campusCode: String = "",
    @SerialName("campus_name") val campusName: String = "",
    val floor: String = "",
    @SerialName("room_capacity") val roomCapacity: Int = 0,
    @SerialName("occupy_units") val occupyUnits: String = ""
)

@Serializable
internal data class DateOccupancyDto(
    val date: String = "",
    @SerialName("max_unit") val maxUnit: Int = 13,
    val rooms: List<RoomOccupancyDto> = emptyList()
)

@Serializable
internal data class OtherExamSignedUpDto(
    @SerialName("sign_up_id") val signUpId: String = "",
    val subject: String = "",
    @SerialName("exam_start_date_time") val examStartDateTime: String = "",
    @SerialName("exam_end_date_time") val examEndDateTime: String = "",
    val campus: String = "",
    @SerialName("sign_up_date") val signUpDate: String = "",
    @SerialName("is_allow_cancel") val isAllowCancel: Boolean = false
)

@Serializable
internal data class OtherExamGradeItemDto(
    val subject: String = "",
    @SerialName("score_text") val scoreText: String = "",
    val passed: Boolean = false
)

@Serializable
internal data class OtherExamSemesterGradeDto(
    @SerialName("semester_id") val semesterId: String = "",
    @SerialName("semester_name") val semesterName: String = "",
    @SerialName("semester_year") val semesterYear: String = "",
    val grades: List<OtherExamGradeItemDto> = emptyList()
)

@Serializable
internal data class OtherExamProjectDto(
    @SerialName("project_id") val projectId: String = "",
    @SerialName("project_name") val projectName: String = "",
    @SerialName("semester_grades") val semesterGrades: List<OtherExamSemesterGradeDto> = emptyList()
)

/**
 * Decodes Base64 `business_data` payloads from `jwwx.ahmu.edu.cn` JSON envelopes
 * and maps them into clean domain models.
 */
object JwwxJsonParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun unwrapBusinessData(rawResponseJson: String): String {
        val envelope = json.decodeFromString<JwwxEnvelope>(rawResponseJson)
        if (envelope.errCode != "00000") {
            throw JwwxApiException(envelope.errCode, envelope.errMsg)
        }
        if (envelope.businessData.isBlank()) return "[]"
        val decodedBytes = Base64.getDecoder().decode(envelope.businessData.trim())
        return String(decodedBytes, Charsets.UTF_8)
    }

    fun parseOidcLogin(rawResponseJson: String): JwwxSession {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val dto = json.decodeFromString<OidcLoginDataDto>(bizJson)
        val firstBiz = dto.userInfo?.bizTypeInfos?.firstOrNull()
        return JwwxSession(
            token = dto.token,
            dynamicSecret = dto.secret,
            userCode = dto.userInfo?.userCode.orEmpty(),
            userName = dto.userInfo?.userName.orEmpty(),
            departName = dto.userInfo?.departName.orEmpty(),
            bizTypeId = firstBiz?.id?.ifBlank { "1" } ?: "1",
            campusId = firstBiz?.campusId.orEmpty(),
            roleId = dto.roleId.toIntOrNull() ?: 1,
            identity = dto.curIdentity.toIntOrNull() ?: 0
        )
    }

    fun parseSemesters(rawResponseJson: String): List<SemesterInfo> {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val dto = json.decodeFromString<SemesterResponseDto>(bizJson)
        return dto.semesters.map { item ->
            SemesterInfo(
                id = item.id,
                code = item.code,
                year = item.year,
                termNumber = item.name,
                season = item.season,
                startDate = item.startDate,
                endDate = item.endDate,
                weekStartDay = item.weekStartDay,
                isCurrent = item.id == dto.curSemesterId
            )
        }
    }

    fun parseCourseTables(
        rawResponseJson: String,
        customBellPeriods: List<BellPeriod> = emptyList()
    ): List<CourseScheduleItem> {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val list = json.decodeFromString<List<CourseTableDto>>(bizJson)
        return list.mapNotNull { item ->
            if (item.courseName.isBlank()) return@mapNotNull null
            val firstRoom = item.rooms.firstOrNull()
            val (startTime, endTime) = BellScheduleDefaults.resolveTimeRange(
                startUnit = item.startUnit,
                endUnit = item.endUnit,
                apiStartTime = item.startTime,
                apiEndTime = item.endTime,
                customOverrides = customBellPeriods
            )
            CourseScheduleItem(
                lessonId = item.lessonId,
                lessonNo = item.lessonNo,
                courseCode = item.courseCode,
                courseName = item.courseName,
                date = item.date,
                startUnit = item.startUnit,
                endUnit = item.endUnit,
                startTime = startTime,
                endTime = endTime,
                roomName = CampusNameFormatter.normalize(firstRoom?.name.orEmpty()),
                buildingName = CampusNameFormatter.normalize(firstRoom?.building.orEmpty()),
                fullAddress = CampusNameFormatter.normalize(firstRoom?.address.orEmpty()),
                teacherNames = item.teachers.mapNotNull { it.name.takeIf(String::isNotBlank) },
                weeksText = item.weeks,
                weekState = item.weekstate
            )
        }
    }

    fun parseGrades(rawResponseJson: String): GradeSummary {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val dto = json.decodeFromString<GradesResponseDto>(bizJson)
        return GradeSummary(
            totalCredits = dto.totalCredits,
            totalGpa = dto.totalGp,
            semesters = dto.semesterLessons.map { sem ->
                SemesterGradeGroup(
                    semesterId = sem.id,
                    semesterCode = sem.code,
                    semesterCredits = sem.semesterCredits,
                    semesterGpa = sem.semesterGp,
                    lessons = sem.lessons.map { lesson ->
                        CourseGradeItem(
                            id = lesson.id,
                            code = lesson.code,
                            courseCode = lesson.courseCode,
                            courseName = lesson.courseName,
                            credit = lesson.courseCredit.toDoubleOrNull() ?: 0.0,
                            gpa = lesson.courseGp.toDoubleOrNull(),
                            scoreText = lesson.scoreText,
                            passed = parseBooleanFlag(lesson.passed),
                            isDelay = parseBooleanFlag(lesson.delay),
                            details = lesson.examGrades.map { g ->
                                ExamGradeDetail(
                                    type = g.type,
                                    scoreText = g.scoreText,
                                    passed = parseBooleanFlag(g.passed)
                                )
                            }
                        )
                    }
                )
            }
        )
    }

    fun parseExamTasks(rawResponseJson: String): List<ExamTaskItem> {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val list = json.decodeFromString<List<ExamTaskDto>>(bizJson)
        return list.map { dto ->
            ExamTaskItem(
                examTaskId = dto.examTaskId,
                lessonId = dto.lessonId,
                lessonNo = dto.lessonNo,
                courseCode = dto.courseCode,
                courseName = dto.courseName,
                date = dto.date,
                timeStart = dto.timeStart,
                timeEnd = dto.timeEnd,
                placeName = CampusNameFormatter.normalize(dto.placeName),
                examType = dto.examType,
                examTypeName = dto.examTypeName,
                finished = dto.finished
            )
        }
    }

    fun parseCampusesAndBuildings(rawResponseJson: String): List<CampusInfo> {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val list = json.decodeFromString<List<CampusDto>>(bizJson)
        return list.map { campus ->
            CampusInfo(
                id = campus.id,
                code = campus.code,
                name = CampusNameFormatter.normalize(campus.name),
                buildings = campus.buildings.map { b ->
                    BuildingInfo(id = b.id, code = b.code, name = CampusNameFormatter.normalize(b.name))
                }
            )
        }
    }

    fun parseClassroomOccupancy(rawResponseJson: String): Map<String, List<ClassroomOccupancyItem>> {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val list = json.decodeFromString<List<DateOccupancyDto>>(bizJson)
        return list.associate { day ->
            day.date to day.rooms.map { r ->
                ClassroomOccupancyItem(
                    roomId = r.roomId,
                    roomCode = r.roomCode,
                    roomName = r.roomName,
                    roomType = r.roomType,
                    buildingCode = r.buildingCode,
                    buildingName = CampusNameFormatter.normalize(r.buildingName),
                    campusCode = r.campusCode,
                    campusName = CampusNameFormatter.normalize(r.campusName),
                    floor = r.floor,
                    capacity = r.roomCapacity,
                    occupyUnits = r.occupyUnits,
                    maxUnit = day.maxUnit
                )
            }
        }
    }

    fun parseOtherExamSignedUp(rawResponseJson: String): List<OtherExamSignedUp> {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val list = json.decodeFromString<List<OtherExamSignedUpDto>>(bizJson)
        return list.map { dto ->
            OtherExamSignedUp(
                signUpId = dto.signUpId,
                subject = dto.subject,
                startDateTime = dto.examStartDateTime,
                endDateTime = dto.examEndDateTime,
                campus = CampusNameFormatter.normalize(dto.campus),
                location = "",
                paymentStatus = "",
                signUpDate = dto.signUpDate,
                allowCancel = dto.isAllowCancel
            )
        }
    }

    fun parseOtherExamGrades(rawResponseJson: String): List<OtherExamGrade> {
        val bizJson = unwrapBusinessData(rawResponseJson)
        val projects = json.decodeFromString<List<OtherExamProjectDto>>(bizJson)
        val result = mutableListOf<OtherExamGrade>()
        for (proj in projects) {
            for (sem in proj.semesterGrades) {
                for (g in sem.grades) {
                    result.add(
                        OtherExamGrade(
                            projectName = proj.projectName,
                            semesterName = sem.semesterName,
                            subject = g.subject,
                            scoreText = g.scoreText,
                            passed = g.passed
                        )
                    )
                }
            }
        }
        return result
    }

    private fun parseBooleanFlag(raw: String): Boolean {
        val normalized = raw.trim().lowercase()
        return normalized == "true" || normalized == "1" || normalized == "是" || normalized == "已通过"
    }
}
