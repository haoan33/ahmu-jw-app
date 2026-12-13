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
import com.haoan.ahmujw.domain.model.CampusInfo
import com.haoan.ahmujw.domain.model.ClassroomOccupancyItem
import com.haoan.ahmujw.domain.model.CourseGradeItem
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ElectiveCourseStatus
import com.haoan.ahmujw.domain.model.ExamGradeDetail
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GradeSummary
import com.haoan.ahmujw.domain.model.OtherExamGrade
import com.haoan.ahmujw.domain.model.OtherExamSignedUp
import com.haoan.ahmujw.domain.model.PlanCompletionSummary
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.domain.model.SemesterGradeGroup
import com.haoan.ahmujw.domain.model.SemesterInfo
import com.haoan.ahmujw.domain.model.StudyPlanGroup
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

@Serializable
data class OtherExamsBundle(
    val signedUp: List<OtherExamSignedUp> = emptyList(),
    val grades: List<OtherExamGrade> = emptyList()
)

@Serializable
data class StudyPlanBundle(
    val groups: List<StudyPlanGroup> = emptyList(),
    val completion: PlanCompletionSummary? = null
)

/**
 * Offline-first repository combining mobile `jwwx` JSON endpoints (primary)
 * and desktop `jwgl` HTML pages (supplement). Supports stale-while-revalidate
 * silent refreshes on real-time views while keeping Room cache intact on expiry.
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
            rows.map { it.toDomain() }
        }

    fun observeCoursesForSemester(semesterId: String): Flow<List<CourseScheduleItem>> =
        dao.observeCoursesForSemester(semesterId).map { rows ->
            rows.map { it.toDomain() }
        }

    private fun CourseScheduleEntity.toDomain(): CourseScheduleItem = CourseScheduleItem(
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
        teacherNames = teacherNamesJoined.split("|").filter(String::isNotBlank),
        weeksText = weeksText,
        weekState = weekState
    )

    fun observeGrades(): Flow<GradeSummary?> =
        dao.observeGrades().map { rows ->
            if (rows.isEmpty()) return@map null
            val first = rows.first()
            val grouped = rows.groupBy { it.semesterId }.map { (semId, items) ->
                val head = items.first()
                val domainLessons = items.map { g ->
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
                val parsedGpa = head.semesterGpa.toDoubleOrNull() ?: 0.0
                val resolvedGpa = if (parsedGpa > 0.0) {
                    head.semesterGpa
                } else {
                    val gpaPairs = domainLessons.mapNotNull { l -> l.gpa?.let { l.credit to it } }
                    val cSum = gpaPairs.sumOf { it.first }
                    if (cSum > 0.0) "%.2f".format(gpaPairs.sumOf { it.first * it.second } / cSum)
                    else head.semesterGpa
                }
                SemesterGradeGroup(
                    semesterId = semId,
                    semesterCode = head.semesterCode,
                    semesterCredits = head.semesterCredits,
                    semesterGpa = resolvedGpa,
                    lessons = domainLessons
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

    fun observeCampuses(): Flow<List<CampusInfo>> =
        observeJsonDocument("campuses_buildings")

    fun observeBuildingOccupancy(buildingId: String, date: String): Flow<List<ClassroomOccupancyItem>> =
        observeJsonDocument("occupancy_${buildingId}_$date")

    fun observeStudyPlanBundle(): Flow<StudyPlanBundle?> =
        observeJsonDocumentNullable("study_plan_bundle")

    fun observeOtherExams(): Flow<OtherExamsBundle?> =
        observeJsonDocumentNullable("other_exams_bundle")

    fun observeSchoolCalendar(semesterId: String): Flow<SchoolCalendarInfo?> =
        observeJsonDocumentNullable("school_calendar_$semesterId")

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
                val weekRangeEnd = weekRangeStart.plusDays(13)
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
                refreshExamTasksSilent(currentSem.id)
            }

            refreshGradesSilent()
            refreshOtherExamsSilent()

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

    suspend fun refreshGradesSilent(): SyncOutcome {
        val session = sessionStore.loadJwwxSession() ?: return SyncOutcome.AuthExpired("尚未登录")
        return try {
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
            SyncOutcome.Success(System.currentTimeMillis())
        } catch (e: JwwxApiException) {
            if (e.isAuthExpired()) {
                sessionStore.markSessionExpired(true)
                SyncOutcome.AuthExpired("登录已过期")
            } else {
                SyncOutcome.NetworkFailure(e.errMsg)
            }
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络异常")
        }
    }

    suspend fun refreshExamTasksSilent(semesterId: String): SyncOutcome {
        val session = sessionStore.loadJwwxSession() ?: return SyncOutcome.AuthExpired("尚未登录")
        return try {
            val exams = jwwxApi.getExamTasks(session, semesterId)
            dao.replaceExamTasks(
                semesterId = semesterId,
                items = exams.map { e ->
                    ExamTaskEntity(
                        examTaskId = e.examTaskId,
                        semesterId = semesterId,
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
            SyncOutcome.Success(System.currentTimeMillis())
        } catch (e: JwwxApiException) {
            if (e.isAuthExpired()) {
                sessionStore.markSessionExpired(true)
                SyncOutcome.AuthExpired("登录已过期")
            } else SyncOutcome.NetworkFailure(e.errMsg)
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络异常")
        }
    }

    suspend fun refreshCampusesAndOccupancySilent(buildingId: String, date: String): SyncOutcome {
        val session = sessionStore.loadJwwxSession() ?: return SyncOutcome.AuthExpired("尚未登录")
        return try {
            val campuses = jwwxApi.getCampusesAndBuildings(session)
            saveJsonDocument("campuses_buildings", campuses)
            if (buildingId.isNotBlank()) {
                val occ = jwwxApi.getClassroomOccupancy(session, date, date, buildingId)
                saveJsonDocument("occupancy_${buildingId}_$date", occ[date].orEmpty())
            }
            SyncOutcome.Success(System.currentTimeMillis())
        } catch (e: JwwxApiException) {
            if (e.isAuthExpired()) {
                sessionStore.markSessionExpired(true)
                SyncOutcome.AuthExpired("登录已过期")
            } else SyncOutcome.NetworkFailure(e.errMsg)
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络异常")
        }
    }

    suspend fun refreshOtherExamsSilent(): SyncOutcome {
        val session = sessionStore.loadJwwxSession() ?: return SyncOutcome.AuthExpired("尚未登录")
        return try {
            val signed = jwwxApi.getOtherExamSignedUp(session)
            val grades = jwwxApi.getOtherExamGrades(session)
            saveJsonDocument("other_exams_bundle", OtherExamsBundle(signed, grades))
            SyncOutcome.Success(System.currentTimeMillis())
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络异常")
        }
    }

    suspend fun refreshStudyPlanSilent(): SyncOutcome {
        val jwglSession = sessionStore.loadJwglSession()
            ?: return SyncOutcome.AuthExpired("尚未登录电脑版教务")
        return try {
            val groups = jwglWeb.fetchStudyPlan(jwglSession.useWebVpn)
            val compl = runCatching { jwglWeb.fetchPlanCompletion(jwglSession.useWebVpn) }.getOrNull()
            saveJsonDocument("study_plan_bundle", StudyPlanBundle(groups, compl))
            SyncOutcome.Success(System.currentTimeMillis())
        } catch (e: SessionExpiredException) {
            sessionStore.markSessionExpired(true)
            SyncOutcome.AuthExpired(e.message ?: "登录已过期")
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络异常")
        }
    }

    suspend fun refreshSchoolCalendarSilent(semesterId: String): SyncOutcome {
        val jwglSession = sessionStore.loadJwglSession()
            ?: return SyncOutcome.AuthExpired("尚未登录电脑版教务")
        return try {
            val calendar = jwglWeb.fetchSchoolCalendar(semesterId, jwglSession.useWebVpn)
            saveJsonDocument("school_calendar_$semesterId", calendar)
            SyncOutcome.Success(System.currentTimeMillis())
        } catch (e: SessionExpiredException) {
            sessionStore.markSessionExpired(true)
            SyncOutcome.AuthExpired(e.message ?: "登录已过期")
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络异常")
        }
    }

    suspend fun fetchElectiveStatus(): Result<ElectiveCourseStatus> {
        val jwglSession = sessionStore.loadJwglSession()
            ?: return Result.failure(SessionExpiredException("尚未登录电脑版教务"))
        return runCatching { jwglWeb.fetchElectiveStatus(jwglSession.useWebVpn) }
    }

    suspend fun syncCoursesForDateRange(
        semester: SemesterInfo,
        startDate: LocalDate,
        endDate: LocalDate
    ): Boolean {
        val session = sessionStore.loadJwwxSession() ?: return false
        val prefs = sessionStore.preferencesFlow.first()
        return runCatching {
            val courses = jwwxApi.getCourseTables(
                session = session,
                semesterId = semester.id,
                startDate = startDate.toString(),
                endDate = endDate.toString(),
                customBellPeriods = prefs.customBellPeriods
            )
            dao.replaceCoursesInRange(
                semesterId = semester.id,
                startDate = startDate.toString(),
                endDate = endDate.toString(),
                items = courses.map { c ->
                    CourseScheduleEntity(
                        cacheKey = "${semester.id}_${c.lessonId}_${c.date}_${c.startUnit}",
                        semesterId = semester.id,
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
            true
        }.getOrDefault(false)
    }

    suspend fun syncWeekCourses(semester: SemesterInfo, weekNumber: Int): List<CourseScheduleItem> {
        val session = sessionStore.loadJwwxSession() ?: return emptyList()
        val prefs = sessionStore.preferencesFlow.first()
        val range = ScheduleCalculator.weekDateRange(semester.startDate, weekNumber) ?: return emptyList()
        val courses = jwwxApi.getCourseTables(
            session = session,
            semesterId = semester.id,
            startDate = range.first.toString(),
            endDate = range.second.toString(),
            customBellPeriods = prefs.customBellPeriods
        )
        dao.replaceCoursesInRange(
            semesterId = semester.id,
            startDate = range.first.toString(),
            endDate = range.second.toString(),
            items = courses.map { c ->
                CourseScheduleEntity(
                    cacheKey = "${semester.id}_${c.lessonId}_${c.date}_${c.startUnit}",
                    semesterId = semester.id,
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
        return courses
    }

    suspend fun logout(clearOfflineCache: Boolean) {
        sessionStore.clearAllSessions()
        if (clearOfflineCache) {
            dao.clearSemesters()
            dao.clearGrades()
        }
    }

    private inline fun <reified T> observeJsonDocument(key: String): Flow<List<T>> =
        dao.observeDocument(key).map { doc ->
            doc?.let { runCatching { json.decodeFromString<List<T>>(it.jsonPayload) }.getOrDefault(emptyList()) }
                ?: emptyList()
        }

    private inline fun <reified T> observeJsonDocumentNullable(key: String): Flow<T?> =
        dao.observeDocument(key).map { doc ->
            doc?.let { runCatching { json.decodeFromString<T>(it.jsonPayload) }.getOrNull() }
        }

    private suspend inline fun <reified T> saveJsonDocument(key: String, data: T) {
        dao.upsertDocument(
            CachedDocumentEntity(
                docKey = key,
                jsonPayload = json.encodeToString(data),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }
}
