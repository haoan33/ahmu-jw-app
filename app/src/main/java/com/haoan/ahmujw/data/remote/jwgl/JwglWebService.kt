package com.haoan.ahmujw.data.remote.jwgl

import com.haoan.ahmujw.core.network.AhmuHttpClient
import com.haoan.ahmujw.domain.model.ElectiveCourseStatus
import com.haoan.ahmujw.domain.model.OtherExamGrade
import com.haoan.ahmujw.domain.model.OtherExamSignedUp
import com.haoan.ahmujw.domain.model.PlanCompletionSummary
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.domain.model.StudyPlanGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Read-only client for desktop `jwgl.ahmu.edu.cn` pages (automatically routed through
 * WebVPN when off-campus). Directly queries concrete business actions rather than `homeExt.action`.
 */
class JwglWebService(
    private val httpClient: AhmuHttpClient
) {
    suspend fun fetchStudyPlan(useWebVpn: Boolean): List<StudyPlanGroup> =
        withContext(Dispatchers.IO) {
            val html = httpClient.getJwglHtml("/eams/myPlan.action", useWebVpn)
            JwglHtmlParser.parseStudyPlan(html)
        }

    suspend fun fetchPlanCompletion(useWebVpn: Boolean): PlanCompletionSummary =
        withContext(Dispatchers.IO) {
            val html = httpClient.getJwglHtml("/eams/myPlanCompl.action", useWebVpn)
            JwglHtmlParser.parsePlanCompletion(html)
        }

    suspend fun fetchOtherExams(useWebVpn: Boolean): Pair<List<OtherExamSignedUp>, List<OtherExamGrade>> =
        withContext(Dispatchers.IO) {
            val html = httpClient.getJwglHtml("/eams/stdOtherExamSignUp.action", useWebVpn)
            JwglHtmlParser.parseOtherExams(html)
        }

    suspend fun fetchSchoolCalendar(semesterId: String, useWebVpn: Boolean): SchoolCalendarInfo =
        withContext(Dispatchers.IO) {
            val html = httpClient.getJwglHtml(
                "/eams/schoolCalendar!search.action?semester.id=$semesterId",
                useWebVpn
            )
            JwglHtmlParser.parseSchoolCalendar(html)
        }

    suspend fun fetchElectiveStatus(useWebVpn: Boolean): ElectiveCourseStatus =
        withContext(Dispatchers.IO) {
            val html = httpClient.getJwglHtml("/eams/stdElectCourse.action", useWebVpn)
            JwglHtmlParser.parseElectiveStatus(html)
        }
}
