package com.haoan.ahmujw.data.repository

import com.haoan.ahmujw.core.auth.RefreshTarget
import com.haoan.ahmujw.core.auth.SilentRefreshOutcome
import com.haoan.ahmujw.core.network.SessionExpiredException
import com.haoan.ahmujw.core.storage.EncryptedSessionStore
import com.haoan.ahmujw.core.storage.JwwxSession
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
import com.haoan.ahmujw.domain.schedule.CampusNameFormatter
import com.haoan.ahmujw.domain.schedule.ScheduleCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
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
    private val jwglWeb: JwglWebService,
    private val silentReauth: (suspend (RefreshTarget) -> SilentRefreshOutcome)? = null,
    private val campusDirectCheck: (suspend () -> Boolean)? = null,
    private val onClearExternalSessions: (suspend () -> Unit)? = null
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
        }.flowOn(Dispatchers.Default)

    fun observeCoursesInRange(startDate: String, endDate: String): Flow<List<CourseScheduleItem>> =
        dao.observeCoursesInRange(startDate, endDate).map { rows ->
            rows.map { it.toDomain() }
        }.flowOn(Dispatchers.Default)

    fun observeCoursesForSemester(semesterId: String): Flow<List<CourseScheduleItem>> =
        dao.observeCoursesForSemester(semesterId).map { rows ->
            rows.map { it.toDomain() }
        }.flowOn(Dispatchers.Default)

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
        roomName = CampusNameFormatter.normalize(roomName),
        buildingName = CampusNameFormatter.normalize(buildingName),
        fullAddress = CampusNameFormatter.normalize(fullAddress),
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
        }.flowOn(Dispatchers.Default)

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
                    placeName = CampusNameFormatter.normalize(it.placeName),
                    examType = it.examType,
                    examTypeName = it.examTypeName,
                    finished = it.finished
                )
            }
        }.flowOn(Dispatchers.Default)

    fun observeCampuses(): Flow<List<CampusInfo>> =
        observeJsonDocument<CampusInfo>("campuses_buildings").map { list ->
            list.map { c ->
                c.copy(
                    name = CampusNameFormatter.normalize(c.name),
                    buildings = c.buildings.map { b -> b.copy(name = CampusNameFormatter.normalize(b.name)) }
                )
            }
        }

    fun observeBuildingOccupancy(buildingId: String, date: String): Flow<List<ClassroomOccupancyItem>> =
        observeJsonDocument<ClassroomOccupancyItem>("occupancy_${buildingId}_$date").map { list ->
            list.map { r ->
                r.copy(
                    buildingName = CampusNameFormatter.normalize(r.buildingName),
                    campusName = CampusNameFormatter.normalize(r.campusName)
                )
            }
        }

    fun observeStudyPlanBundle(): Flow<StudyPlanBundle?> =
        observeJsonDocumentNullable("study_plan_bundle")

    fun observeOtherExams(): Flow<OtherExamsBundle?> =
        observeJsonDocumentNullable("other_exams_bundle")

    fun observeSchoolCalendar(semesterId: String): Flow<SchoolCalendarInfo?> =
        observeJsonDocumentNullable("school_calendar_$semesterId")

    private suspend fun withJwwxAutoReauth(
        block: suspend (JwwxSession) -> SyncOutcome
    ): SyncOutcome {
        val initialSession = sessionStore.loadJwwxSession()
            ?: return SyncOutcome.AuthExpired("尚未登录")

        return try {
            block(initialSession)
        } catch (e: JwwxApiException) {
            if (!e.isAuthExpired()) {
                return SyncOutcome.NetworkFailure(e.errMsg.ifBlank { "教务接口返回异常" })
            }
            handleJwwxAuthExpired(e, block)
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络连接失败")
        }
    }

    private suspend fun handleJwwxAuthExpired(
        originalError: JwwxApiException,
        retryBlock: suspend (JwwxSession) -> SyncOutcome
    ): SyncOutcome {
        val refresher = silentReauth
        if (refresher == null) {
            sessionStore.markSessionExpired(true)
            return SyncOutcome.AuthExpired(originalError.errMsg.ifBlank { "登录已过期" })
        }
        return when (refresher(RefreshTarget.JWWX)) {
            SilentRefreshOutcome.REFRESHED -> {
                val freshSession = sessionStore.loadJwwxSession()
                    ?: return SyncOutcome.AuthExpired("登录已过期，请重新登录")
                try {
                    retryBlock(freshSession)
                } catch (retryErr: JwwxApiException) {
                    if (retryErr.isAuthExpired()) {
                        sessionStore.markSessionExpired(true)
                        SyncOutcome.AuthExpired("登录已过期，请重新登录")
                    } else {
                        SyncOutcome.NetworkFailure(retryErr.errMsg.ifBlank { "教务接口返回异常" })
                    }
                } catch (retryErr: Exception) {
                    SyncOutcome.NetworkFailure(retryErr.message ?: "网络连接失败")
                }
            }
            SilentRefreshOutcome.NEEDS_USER_LOGIN -> {
                sessionStore.markSessionExpired(true)
                SyncOutcome.AuthExpired("登录已过期，请重新登录")
            }
            SilentRefreshOutcome.FAILED -> {
                SyncOutcome.NetworkFailure("网络连接不佳，已保留离线缓存")
            }
        }
    }

    private suspend fun withJwglAutoReauth(
        block: suspend (useWebVpn: Boolean) -> SyncOutcome
    ): SyncOutcome {
        val hasAnyLogin = sessionStore.loadJwwxSession() != null || sessionStore.loadJwglSession() != null
        if (!hasAnyLogin) {
            return SyncOutcome.AuthExpired("尚未登录")
        }

        val onCampus = campusDirectCheck?.invoke() ?: false
        val existingSession = sessionStore.loadJwglSession()
        val routeMismatch = existingSession != null && (
            (onCampus && existingSession.useWebVpn) ||
                (!onCampus && !existingSession.useWebVpn)
            )

        if (existingSession == null || routeMismatch) {
            val refresher = silentReauth
            if (refresher == null) {
                if (existingSession == null) {
                    sessionStore.markJwglSessionExpired(true)
                    return SyncOutcome.AuthExpired("请先连接电脑版教务")
                }
            } else {
                when (refresher(RefreshTarget.JWGL)) {
                    SilentRefreshOutcome.REFRESHED -> Unit
                    SilentRefreshOutcome.NEEDS_USER_LOGIN -> {
                        if (existingSession == null || !onCampus) {
                            sessionStore.markJwglSessionExpired(true)
                            return SyncOutcome.AuthExpired("电脑版教务连接已过期，请重新验证")
                        }
                    }
                    SilentRefreshOutcome.FAILED -> {
                        if (existingSession == null) {
                            return SyncOutcome.NetworkFailure("网络连接不佳，稍后会自动重试")
                        }
                    }
                }
            }
        }

        val activeUseWebVpn = sessionStore.loadJwglSession()?.useWebVpn ?: !onCampus
        return try {
            val outcome = block(activeUseWebVpn)
            sessionStore.markJwglSessionExpired(false)
            outcome
        } catch (e: SessionExpiredException) {
            val refresher = silentReauth
            if (refresher == null) {
                sessionStore.markJwglSessionExpired(true)
                return SyncOutcome.AuthExpired(e.message ?: "电脑版教务连接已过期")
            }
            when (refresher(RefreshTarget.JWGL)) {
                SilentRefreshOutcome.REFRESHED -> {
                    val retryUseWebVpn = sessionStore.loadJwglSession()?.useWebVpn ?: !onCampus
                    try {
                        val retryOutcome = block(retryUseWebVpn)
                        sessionStore.markJwglSessionExpired(false)
                        retryOutcome
                    } catch (retryErr: SessionExpiredException) {
                        sessionStore.markJwglSessionExpired(true)
                        SyncOutcome.AuthExpired("电脑版教务连接已过期，请重新验证")
                    } catch (retryErr: Exception) {
                        SyncOutcome.NetworkFailure(retryErr.message ?: "网络异常")
                    }
                }
                SilentRefreshOutcome.NEEDS_USER_LOGIN -> {
                    sessionStore.markJwglSessionExpired(true)
                    SyncOutcome.AuthExpired("电脑版教务连接已过期，请重新验证")
                }
                SilentRefreshOutcome.FAILED -> {
                    SyncOutcome.NetworkFailure("网络连接不佳，稍后会自动重试")
                }
            }
        } catch (e: Exception) {
            SyncOutcome.NetworkFailure(e.message ?: "网络异常")
        }
    }

    suspend fun syncJwwxAll(today: LocalDate = LocalDate.now()): SyncOutcome = withJwwxAutoReauth { session ->
        val prefs = sessionStore.preferencesFlow.first()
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
            // Always query jwwx in safe 7-day chunks (the mobile endpoint can truncate/drop longer spans)
            syncCoursesInWeeklyChunks(
                session = session,
                semester = currentSem,
                startDate = weekRangeStart,
                endDate = weekRangeEnd,
                customBellPeriods = prefs.customBellPeriods
            )
            refreshExamTasksSilent(currentSem.id)
        }

        refreshGradesSilent()
        refreshOtherExamsSilent()

        val nowMs = System.currentTimeMillis()
        sessionStore.markSessionExpired(false)
        sessionStore.updateLastSyncTime(nowMs)
        SyncOutcome.Success(nowMs)
    }

    suspend fun refreshGradesSilent(): SyncOutcome = withJwwxAutoReauth { session ->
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
    }

    suspend fun refreshExamTasksSilent(semesterId: String): SyncOutcome = withJwwxAutoReauth { session ->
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
    }

    suspend fun refreshCampusesAndOccupancySilent(buildingId: String, date: String): SyncOutcome =
        withJwwxAutoReauth { session ->
            val campuses = jwwxApi.getCampusesAndBuildings(session)
            saveJsonDocument("campuses_buildings", campuses)
            if (buildingId.isNotBlank()) {
                val occ = jwwxApi.getClassroomOccupancy(session, date, date, buildingId)
                saveJsonDocument("occupancy_${buildingId}_$date", occ[date].orEmpty())
            }
            SyncOutcome.Success(System.currentTimeMillis())
        }

    suspend fun refreshOtherExamsSilent(): SyncOutcome = withJwwxAutoReauth { session ->
        val signed = jwwxApi.getOtherExamSignedUp(session)
        val grades = jwwxApi.getOtherExamGrades(session)
        saveJsonDocument("other_exams_bundle", OtherExamsBundle(signed, grades))
        SyncOutcome.Success(System.currentTimeMillis())
    }

    suspend fun refreshStudyPlanSilent(): SyncOutcome = withJwglAutoReauth { useWebVpn ->
        val groups = jwglWeb.fetchStudyPlan(useWebVpn = useWebVpn)
        val compl = runCatching { jwglWeb.fetchPlanCompletion(useWebVpn = useWebVpn) }.getOrNull()
        saveJsonDocument("study_plan_bundle", StudyPlanBundle(groups, compl))
        SyncOutcome.Success(System.currentTimeMillis())
    }

    suspend fun refreshSchoolCalendarSilent(semesterId: String): SyncOutcome = withJwglAutoReauth { useWebVpn ->
        val calendar = jwglWeb.fetchSchoolCalendar(semesterId, useWebVpn = useWebVpn)
        saveJsonDocument("school_calendar_$semesterId", calendar)
        SyncOutcome.Success(System.currentTimeMillis())
    }

    suspend fun fetchElectiveStatus(): Result<ElectiveCourseStatus> {
        var fetched: ElectiveCourseStatus? = null
        return when (val outcome = withJwglAutoReauth { useWebVpn ->
            fetched = jwglWeb.fetchElectiveStatus(useWebVpn = useWebVpn)
            SyncOutcome.Success(System.currentTimeMillis())
        }) {
            is SyncOutcome.Success -> Result.success(fetched!!)
            is SyncOutcome.AuthExpired -> Result.failure(SessionExpiredException(outcome.reason))
            is SyncOutcome.NetworkFailure -> Result.failure(IllegalStateException(outcome.message))
        }
    }

    /**
     * When the device is connected to campus network (direct `jwgl.ahmu.edu.cn` reachable),
     * silently refreshes study plan, school calendar, other exams, and elective status via
     * direct Unified Identity Auth without ever touching WebVPN.
     */
    suspend fun syncJwglOnCampusSilent(semesterId: String?): ElectiveCourseStatus? {
        if (campusDirectCheck?.invoke() != true) return null
        if (sessionStore.loadJwwxSession() == null && sessionStore.loadJwglSession() == null) return null

        val planOutcome = refreshStudyPlanSilent()
        if (planOutcome is SyncOutcome.AuthExpired) return null

        if (!semesterId.isNullOrBlank()) {
            runCatching { refreshSchoolCalendarSilent(semesterId) }
        }
        runCatching { refreshOtherExamsSilent() }
        return runCatching { fetchElectiveStatus().getOrNull() }.getOrNull()
    }

    suspend fun syncCoursesForDateRange(
        semester: SemesterInfo,
        startDate: LocalDate,
        endDate: LocalDate
    ): Boolean {
        val prefs = sessionStore.preferencesFlow.first()
        val outcome = withJwwxAutoReauth { session ->
            syncCoursesInWeeklyChunks(
                session = session,
                semester = semester,
                startDate = startDate,
                endDate = endDate,
                customBellPeriods = prefs.customBellPeriods
            )
            SyncOutcome.Success(System.currentTimeMillis())
        }
        return outcome is SyncOutcome.Success
    }

    /**
     * Queries `jwwx` `/get-course-tables` strictly in full Monday..Sunday 7-day weeks.
     * Aligning every chunk to Monday..Sunday prevents both long-range truncation and the
     * school backend's weekday-shift bug when `start_date` is not a Monday.
     */
    private suspend fun syncCoursesInWeeklyChunks(
        session: com.haoan.ahmujw.core.storage.JwwxSession,
        semester: SemesterInfo,
        startDate: LocalDate,
        endDate: LocalDate,
        customBellPeriods: List<com.haoan.ahmujw.domain.model.BellPeriod>
    ) {
        val chunks = ScheduleCalculator.alignedWeeklyChunks(startDate, endDate)
        for ((chunkStart, chunkEnd) in chunks) {
            val courses = jwwxApi.getCourseTables(
                session = session,
                semesterId = semester.id,
                startDate = chunkStart.toString(),
                endDate = chunkEnd.toString(),
                customBellPeriods = customBellPeriods
            )
            dao.replaceCoursesInRange(
                semesterId = semester.id,
                startDate = chunkStart.toString(),
                endDate = chunkEnd.toString(),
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
        }
    }

    suspend fun syncWeekCourses(semester: SemesterInfo, weekNumber: Int): List<CourseScheduleItem> {
        val prefs = sessionStore.preferencesFlow.first()
        val range = ScheduleCalculator.weekDateRange(semester.startDate, weekNumber) ?: return emptyList()
        var loaded: List<CourseScheduleItem> = emptyList()
        withJwwxAutoReauth { session ->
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
            loaded = courses
            SyncOutcome.Success(System.currentTimeMillis())
        }
        return loaded
    }

    suspend fun logout(clearOfflineCache: Boolean) {
        sessionStore.clearAllSessions()
        onClearExternalSessions?.invoke()
        if (clearOfflineCache) {
            dao.clearSemesters()
            dao.clearGrades()
        }
    }

    private inline fun <reified T> observeJsonDocument(key: String): Flow<List<T>> =
        dao.observeDocument(key).map { doc ->
            doc?.let { runCatching { json.decodeFromString<List<T>>(it.jsonPayload) }.getOrDefault(emptyList()) }
                ?: emptyList()
        }.flowOn(Dispatchers.Default)

    private inline fun <reified T> observeJsonDocumentNullable(key: String): Flow<T?> =
        dao.observeDocument(key).map { doc ->
            doc?.let { runCatching { json.decodeFromString<T>(it.jsonPayload) }.getOrNull() }
        }.flowOn(Dispatchers.Default)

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
