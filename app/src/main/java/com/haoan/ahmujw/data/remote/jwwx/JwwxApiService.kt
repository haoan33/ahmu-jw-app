package com.haoan.ahmujw.data.remote.jwwx

import com.haoan.ahmujw.core.network.AhmuHttpClient
import com.haoan.ahmujw.core.network.JwwxSigner
import com.haoan.ahmujw.core.storage.JwwxSession
import com.haoan.ahmujw.domain.model.BellPeriod
import com.haoan.ahmujw.domain.model.CampusInfo
import com.haoan.ahmujw.domain.model.ClassroomOccupancyItem
import com.haoan.ahmujw.domain.model.CourseScheduleItem
import com.haoan.ahmujw.domain.model.ExamTaskItem
import com.haoan.ahmujw.domain.model.GradeSummary
import com.haoan.ahmujw.domain.model.OtherExamGrade
import com.haoan.ahmujw.domain.model.OtherExamSignedUp
import com.haoan.ahmujw.domain.model.SemesterInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Read-only client for all mobile `jwwx.ahmu.edu.cn` endpoints.
 */
class JwwxApiService(
    private val httpClient: AhmuHttpClient
) {
    suspend fun exchangeOidcSecretKey(secretKey: String): JwwxSession = withContext(Dispatchers.IO) {
        val body = JwwxSigner.buildSignedFormBody(
            params = mapOf("secretKey" to secretKey),
            secret = JwwxSigner.DEFAULT_LOGIN_SECRET
        )
        val raw = httpClient.postJwwxForm(
            url = "${AhmuHttpClient.JWWX_API_BASE}/oidc/app/login",
            token = "",
            signedFormBody = body
        )
        JwwxJsonParser.parseOidcLogin(raw)
    }

    suspend fun getSemesters(session: JwwxSession): List<SemesterInfo> = withContext(Dispatchers.IO) {
        val raw = postSigned(
            path = "/common/get-semester",
            session = session,
            params = mapOf("biz_type_id" to session.bizTypeId)
        )
        JwwxJsonParser.parseSemesters(raw)
    }

    suspend fun getCourseTables(
        session: JwwxSession,
        semesterId: String,
        startDate: String,
        endDate: String,
        customBellPeriods: List<BellPeriod> = emptyList()
    ): List<CourseScheduleItem> = withContext(Dispatchers.IO) {
        val raw = postSigned(
            path = "/student/course/schedule/get-course-tables",
            session = session,
            params = mapOf(
                "semester_id" to semesterId,
                "biz_type_id" to session.bizTypeId,
                "start_date" to startDate,
                "end_date" to endDate
            )
        )
        JwwxJsonParser.parseCourseTables(raw, customBellPeriods)
    }

    suspend fun getGrades(session: JwwxSession, kind: String = "all"): GradeSummary =
        withContext(Dispatchers.IO) {
            val raw = postSigned(
                path = "/student/exam/grade/get-grades",
                session = session,
                params = mapOf(
                    "biz_type_id" to session.bizTypeId,
                    "kind" to kind
                )
            )
            JwwxJsonParser.parseGrades(raw)
        }

    suspend fun getExamTasks(session: JwwxSession, semesterId: String): List<ExamTaskItem> =
        withContext(Dispatchers.IO) {
            val raw = postSigned(
                path = "/student/exam/schedule/lesson/get-exam-tasks",
                session = session,
                params = mapOf(
                    "biz_type_id" to session.bizTypeId,
                    "semester_id" to semesterId
                )
            )
            JwwxJsonParser.parseExamTasks(raw)
        }

    suspend fun getCampusesAndBuildings(session: JwwxSession): List<CampusInfo> =
        withContext(Dispatchers.IO) {
            val raw = postSigned(
                path = "/room/borrow/campus/building/search",
                session = session,
                params = mapOf("authorized" to "false")
            )
            JwwxJsonParser.parseCampusesAndBuildings(raw)
        }

    suspend fun getClassroomOccupancy(
        session: JwwxSession,
        startDate: String,
        endDate: String,
        buildingId: String
    ): Map<String, List<ClassroomOccupancyItem>> = withContext(Dispatchers.IO) {
        val raw = postSigned(
            path = "/room/borrow/occupancy/search",
            session = session,
            params = mapOf(
                "start_date" to startDate,
                "end_date" to endDate,
                "building_id" to buildingId
            )
        )
        JwwxJsonParser.parseClassroomOccupancy(raw)
    }

    suspend fun getOtherExamSignedUp(session: JwwxSession): List<OtherExamSignedUp> =
        withContext(Dispatchers.IO) {
            val raw = postSigned(
                path = "/student/other/exam/signed-up",
                session = session,
                params = emptyMap()
            )
            JwwxJsonParser.parseOtherExamSignedUp(raw)
        }

    suspend fun getOtherExamGrades(session: JwwxSession): List<OtherExamGrade> =
        withContext(Dispatchers.IO) {
            val raw = postSigned(
                path = "/student/other/exam/grade",
                session = session,
                params = emptyMap()
            )
            JwwxJsonParser.parseOtherExamGrades(raw)
        }

    private fun postSigned(
        path: String,
        session: JwwxSession,
        params: Map<String, String>
    ): String {
        val fullParams = LinkedHashMap<String, String>(params.size + 1)
        fullParams.putAll(params)
        fullParams["token"] = session.token
        val signedBody = JwwxSigner.buildSignedFormBody(fullParams, session.dynamicSecret)
        return httpClient.postJwwxForm(
            url = "${AhmuHttpClient.JWWX_API_BASE}$path",
            token = session.token,
            signedFormBody = signedBody
        )
    }
}
