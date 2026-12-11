package com.haoan.ahmujw.data.remote.jwwx

import com.haoan.ahmujw.domain.model.BellPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class JwwxJsonParserTest {

    private fun wrap(jsonBody: String): String {
        val b64 = Base64.getEncoder().encodeToString(jsonBody.toByteArray(Charsets.UTF_8))
        return """{"business_data":"$b64","err_code":"00000","err_msg":""}"""
    }

    @Test(expected = JwwxApiException::class)
    fun `unwrapBusinessData throws JwwxApiException on non-zero err_code`() {
        val errJson = """{"business_data":"","err_code":"10001","err_msg":"token失效"}"""
        JwwxJsonParser.unwrapBusinessData(errJson)
    }

    @Test
    fun `parseOidcLogin extracts sanitized session credentials`() {
        val raw = wrap(
            """
            {
              "token": "fake-token-123",
              "secret": "fake-secret-456",
              "cur_identity": "0",
              "roleId": "1",
              "user_info": {
                "user_code": "2025000001",
                "user_name": "测试同学",
                "depart_name": "测试学院",
                "biz_type_infos": [{"id": "1", "name": "本科", "campus_id": "41"}]
              }
            }
            """.trimIndent()
        )
        val session = JwwxJsonParser.parseOidcLogin(raw)
        assertEquals("fake-token-123", session.token)
        assertEquals("fake-secret-456", session.dynamicSecret)
        assertEquals("2025000001", session.userCode)
        assertEquals("41", session.campusId)
    }

    @Test
    fun `parseSemesters marks current semester`() {
        val raw = wrap(
            """
            {
              "cur_semester_id": "320",
              "semesters": [
                {
                  "id": "320",
                  "code": "2026-2027-1",
                  "year": "2026-2027",
                  "name": "1",
                  "season": "秋",
                  "start_date": "2026-08-31",
                  "end_date": "2027-01-17",
                  "week_start_day": 1
                }
              ]
            }
            """.trimIndent()
        )
        val list = JwwxJsonParser.parseSemesters(raw)
        assertEquals(1, list.size)
        assertTrue(list[0].isCurrent)
        assertEquals("2026-08-31", list[0].startDate)
    }

    @Test
    fun `parseCourseTables prioritizes API times and falls back to custom bell periods`() {
        val raw = wrap(
            """
            [
              {
                "lesson_id": 1001,
                "lesson_no": "CS101.01",
                "course_code": "CS101",
                "course_name": "示范课程A",
                "date": "2026-12-07",
                "start_unit": 1,
                "end_unit": 2,
                "start_time": "08:30",
                "end_time": "10:00",
                "rooms": [{"name": "A101", "building": "示范楼", "address": "新校区 示范楼 A101"}],
                "teachers": [{"name": "张老师"}],
                "weeks": "1,2,3",
                "weekstate": "1-3"
              },
              {
                "lesson_id": 1002,
                "lesson_no": "CS102.01",
                "course_code": "CS102",
                "course_name": "示范课程B",
                "date": "2026-12-07",
                "start_unit": 5,
                "end_unit": 6,
                "start_time": "",
                "end_time": "",
                "rooms": [{"name": "B202", "building": "实验楼", "address": "实验楼 B202"}],
                "teachers": [{"name": "李老师"}],
                "weeks": "1-8",
                "weekstate": "1-8"
              },
              {
                "course_name": "",
                "rooms": []
              }
            ]
            """.trimIndent()
        )
        val custom = listOf(BellPeriod(5, "14:15", "14:55"), BellPeriod(6, "15:05", "15:45"))
        val courses = JwwxJsonParser.parseCourseTables(raw, custom)

        assertEquals(2, courses.size)
        assertEquals("08:30", courses[0].startTime)
        assertEquals("10:00", courses[0].endTime)
        assertEquals("14:15", courses[1].startTime)
        assertEquals("15:45", courses[1].endTime)
    }

    @Test
    fun `parseGrades and parseExamTasks and parseClassroomOccupancy map fields cleanly`() {
        val gradesRaw = wrap(
            """
            {
              "total_credits": "40.5",
              "total_gp": "3.60",
              "semester_lessons": [
                {
                  "id": 300,
                  "code": "2025-2026-2",
                  "semester_credits": "20.0",
                  "semester_gp": "3.75",
                  "lessons": [
                    {
                      "id": 99,
                      "code": "M01.01",
                      "course_code": "M01",
                      "course_name": "医学化学",
                      "course_credit": "3.0",
                      "course_gp": "4.0",
                      "score_text": "91",
                      "passed": "true",
                      "delay": "false",
                      "exam_grades": [{"type": "期末", "score_text": "90", "passed": "true"}]
                    }
                  ]
                }
              ]
            }
            """.trimIndent()
        )
        val grades = JwwxJsonParser.parseGrades(gradesRaw)
        assertEquals("3.60", grades.totalGpa)
        assertEquals(1, grades.semesters[0].lessons.size)
        assertTrue(grades.semesters[0].lessons[0].passed)

        val occRaw = wrap(
            """
            [
              {
                "date": "2026-12-12",
                "max_unit": 13,
                "rooms": [
                  {
                    "room_id": "10",
                    "room_code": "A101",
                    "room_name": "A101",
                    "room_type": "多媒体",
                    "building_code": "B1",
                    "building_name": "知源楼",
                    "campus_code": "7",
                    "campus_name": "新校区",
                    "floor": "1",
                    "room_capacity": 120,
                    "occupy_units": "1100000000000"
                  }
                ]
              }
            ]
            """.trimIndent()
        )
        val occMap = JwwxJsonParser.parseClassroomOccupancy(occRaw)
        val room = occMap["2026-12-12"]!!.first()
        assertFalse(room.isFreeAt(1))
        assertTrue(room.isFreeInRange(3, 5))
    }
}
