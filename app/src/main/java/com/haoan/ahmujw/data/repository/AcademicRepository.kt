package com.haoan.ahmujw.data.repository

import com.haoan.ahmujw.core.network.SessionExpiredException
import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.data.local.db.AcademicDao
import com.haoan.ahmujw.data.local.db.CachedDocumentEntity
import com.haoan.ahmujw.data.local.db.CourseScheduleEntity
import com.haoan.ahmujw.data.local.db.ExamTaskEntity
import com.haoan.ahmujw.data.local.db.GradeEntity
import com.haoan.ahmujw.data.local.db.SemesterEntity
import com.haoan.ahmujw.data.remote.jwgl.JwglWebService
import com.haoan.ahmujw.data.remote.jwwx.JwwxApiException
import com.haoan.ahmujw.data.remote.jwwx.JwwxApiService
import com.haoan.ahmujw.domain.model.CourseGradeItem
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ExamGradeDetail
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GradeSummary
import com.haoan.ahmujw.domain.model.SemesterGradeGroup
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

sealed interface SyncOutcome {
    data class Success(val syncedAtMs: Long) : SyncOutcome
    data class AuthExpired(val reason: String) : SyncOutcome
    data class NetworkFailure(val message: String) : SyncOutcome
}

@Serializable
private data class StoredExamDetail(
    val type: String,
    val scoreText: String,
    val passed: Boolean
)

/**
 * Offline-first repository combining mobile `jwwx` JSON endpoints (primary)
 * and desktop `jwgl` HTML pages (supplement). Cached Room data is never cleared
 * when authentication expires.
 */
class AcademicRepository(
    private val dao: AcademicDao,
    private val sessionStore: EncryptedSessionStore,
    private val jwwxApi: JwwxApiService,
    private val jwglWeb: JwglWebService
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeSemesters(): Flow<List<SemesterInfo>> =
        dao.observeSemesters().map { rows ->
            rows.map {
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
        }

    fun observeCoursesInRange(startDate: String, endDate: String): Flow<List<CourseScheduleItem>> =
        dao.observeCoursesInRange(startDate, endDate).map { rows ->
            rows.map {
                CourseScheduleItem(
                    lessonId = it.lessonId,
                    lessonNo = it.lessonNo,
                    courseCode = it.courseCode,
                    courseName = it.courseName,
                    date = it.date,
                    startUnit = it.startUnit,
                    endUnit = it.endUnit,
                    startTime = it.startTime,
                    endTime = it.endTime,
                    roomName = it.roomName,
                    buildingName = it.buildingName,
                    fullAddress = it.fullAddress,
                    teacherNames = it.teacherNamesJoined.split("|").filter(String::isNotBlank),
                    weeksText = it.weeksText,
                    weekState = it.weekState
                )
            }
        }

    fun observeGrades(): Flow<GradeSummary?> =
        dao.observeGrades().map { rows ->
            if (rows.isEmpty()) return@map null
            val first = rows.first()
            val grouped = rows.groupBy { it.semesterId }.map { (semId, items) ->
                val head = items.first()
                SemesterGradeGroup(
                    semesterId = semId,
                    semesterCode = head.semesterCode,
                    semesterCredits = head.semesterCredits,
                    semesterGpa = head.semesterGpa,
                    lessons = items.map { g ->
                        val details = runCatching {
                            json.decodeFromString<List<StoredExamDetail>>(g.detailsJson)
                        }.getOrDefault(emptyList()).map {
                            ExamGradeDetail(it.type, it.scoreText, it.passed)
                        }
                        CourseGradeItem(
                            id = g.lessonId,
                            code = g.code,
                            courseCode = g.courseCode,
                            courseName = g.courseName,
                            credit = g.credit,
                            gpa = g.gpa,
                            scoreText = g.scoreText,
                            passed = g.passed,
                            isDelay = g.isDelay,
                            details = details
                        )
                    }
                )
            }
            GradeSummary(
                totalCredits = first.totalCredits,
                totalGpa = first.totalGpa,
                semesters = grouped
            )
        }

    fun observeExamTasks(semesterId: String): Flow<List<ExamTaskItem>> =
        dao.observeExamTasks(semesterId).map { rows ->
            rows.map {
                ExamTaskItem(
                    examTaskId = it.examTaskId,
                    lessonId = it.lessonId,
                    lessonNo = it.lessonNo,
                    courseCode = it.courseCode,
                    courseName = it.courseName,
                    date = it.date,
                    timeStart = it.timeStart,
                    timeEnd = it.timeEnd,
                    placeName = it.placeName,
                    examType = it.examType,
                    examTypeName = it.examTypeName,
                    finished = it.finished
                )
            }
        }

    suspend fun syncJwwxAll(today: LocalDate = LocalDate.now()): SyncOutcome {
        val session = sessionStore.loadJwwxSession()
            ?: return SyncOutcome.AuthExpired("尚未登录手机版教务")
        val prefs = sessionStore.preferencesFlow.first()

        return try {
            val semesters = jwwxApi.getSemesters(session)
            dao.replaceSemesters(
                semesters.map {
                    SemesterEntity(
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
            )

            val currentSem = semesters.firstOrNull { it.isCurrent } ?: semesters.firstOrNull()
            if (currentSem != null) {
                val weekRangeStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
                val weekRangeEnd = weekRangeStart.plusDays(13) // current + next week
                val courses = jwwxApi.getCourseTables(
                    session = session,
                    semesterId = currentSem.id,
                    startDate = weekRangeStart.toString(),
                    endDate = weekRangeEnd.toString(),
                    customBellPeriods = prefs.customBellPeriods
                )
                dao.replaceCoursesInRange(
                    semesterId = currentSem.id,
                    startDate = weekRangeStart.toString(),
                    endDate = weekRangeEnd.toString(),
                    items = courses.map { c ->
                        CourseScheduleEntity(
                            cacheKey = "${currentSem.id}_${c.lessonId}_${c.date}_${c.startUnit}",
                            semesterId = currentSem.id,
                            lessonId = c.lessonId,
                            lessonNo = c.lessonNo,
                            courseCode = c.courseCode,
                            courseName = c.courseName,
                            date = c.date,
                            startUnit = c.startUnit,
                            endUnit = c.endUnit,
                            startTime = c.startTime,
                            endTime = c.endTime,
                            roomName = c.roomName,
                            buildingName = c.buildingName,
                            fullAddress = c.fullAddress,
                            teacherNamesJoined = c.teacherNames.joinToString("|"),
                            weeksText = c.weeksText,
                            weekState = c.weekState
                        )
                    }
                )

                val exams = jwwxApi.getExamTasks(session, currentSem.id)
                dao.replaceExamTasks(
                    semesterId = currentSem.id,
                    items = exams.map { e ->
                        ExamTaskEntity(
                            examTaskId = e.examTaskId,
                            semesterId = currentSem.id,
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
                    }
                )
            }

            val grades = jwwxApi.getGrades(session)
            val gradeRows = grades.semesters.flatMap { sem ->
                sem.lessons.map { lesson ->
                    GradeEntity(
                        cacheKey = "${sem.semesterId}_${lesson.id}_${lesson.courseCode}",
                        semesterId = sem.semesterId,
                        semesterCode = sem.semesterCode,
                        semesterCredits = sem.semesterCredits,
                        semesterGpa = sem.semesterGpa,
                        totalCredits = grades.totalCredits,
                        totalGpa = grades.totalGpa,
                        lessonId = lesson.id,
                        code = lesson.code,
                        courseCode = lesson.courseCode,
                        courseName = lesson.courseName,
                        credit = lesson.credit,
                        gpa = lesson.gpa,
                        scoreText = lesson.scoreText,
                        passed = lesson.passed,
                        isDelay = lesson.isDelay,
                        detailsJson = json.encodeToString(
                            lesson.details.map { StoredExamDetail(it.type, it.scoreText, it.passed) }
                        )
                    )
                }
            }
            dao.replaceGrades(gradeRows)

            val nowMs = System.currentTimeMillis()
            sessionStore.markSessionExpired(false)
            sessionStore.updateLastSyncTime(nowMs)
            SyncOutcome.Success(nowMs)
        } catch (e: JwwxApiException) {
            if (e.isAuthExpired()) {
                sessionStore.markSessionExpired(true)
                SyncOutcome.AuthExpired(e.errMsg.ifBlank { "登录已过期" })
            } else {
                SyncOutcome.NetworkFailure(e.message ?: "教务接口返回异常")
            }
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络连接失败")
        }
    }

    suspend fun syncJwglWeekCalendar(semesterId: String): SyncOutcome {
        val jwglSession = sessionStore.loadJwglSession()
            ?: return SyncOutcome.AuthExpired("尚未登录电脑版教务")
        return try {
            val calendar = jwglWeb.fetchSchoolCalendar(semesterId, jwglSession.useWebVpn)
            val nowMs = System.currentTimeMillis()
            dao.upsertDocument(
                CachedDocumentEntity(
                    docKey = "school_calendar_$semesterId",
                    jsonPayload = "${calendar.semesterLabel}|${calendar.dateRangeLabel}",
                    updatedAtMs = nowMs
                )
            )
            SyncOutcome.Success(nowMs)
        } catch (e: SessionExpiredException) {
            sessionStore.markSessionExpired(true)
            SyncOutcome.AuthExpired(e.message ?: "电脑版教务登录已过期")
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "电脑版教务请求失败")
        }
    }

    suspend fun fetchWeekCourses(semester: SemesterInfo, weekNumber: Int): List<CourseScheduleItem> {
        val session = sessionStore.loadJwwxSession() ?: return emptyList()
        val prefs = sessionStore.preferencesFlow.first()
        val range = ScheduleCalculator.weekDateRange(semester.startDate, weekNumber) ?: return emptyList()
        return jwwxApi.getCourseTables(
            session = session,
            semesterId = semester.id,
            startDate = range.first.toString(),
            endDate = range.second.toString(),
            customBellPeriods = prefs.customBellPeriods
        )
    }
}
