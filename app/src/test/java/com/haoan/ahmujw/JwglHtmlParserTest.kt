package com.haoan.ahmujw.data.remote.jwgl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JwglHtmlParserTest {

    @Test
    fun `parseStudyPlan parses grouped courses, term checkmarks, and subtotals`() {
        val html = """
            <html><body>
            <table id="planInfoTable1904" class="planTable">
              <tr><th>分类</th><th>课程代码</th><th>课程名称</th><th>学分</th><th>总学时</th><th>学时分配</th><th>1</th><th>2</th><th>考核方式</th><th>是否必修</th><th>开课院系</th><th>开课教研室</th></tr>
              <tr><td>通识教育</td><td>04004C17</td><td>1 高等数学</td><td>1.5</td><td>24</td><td>24</td><td>0</td><td>0</td><td>0</td><td>0</td><td>√</td><td></td><td>考试</td><td>是</td><td>公共学院</td><td>数学系</td></tr>
              <tr><td>通识教育</td><td>学分小计</td><td>1.5</td><td>24</td></tr>
              <tr><td>专业拓展</td><td>06006D01</td><td>92 波谱解析</td><td>2</td><td>32</td><td>26</td><td>0</td><td>0</td><td>6</td><td>0</td><td></td><td>√</td><td>考查</td><td>否</td><td>药学院</td><td>分析教研室</td></tr>
            </table>
            </body></html>
        """.trimIndent()

        val groups = JwglHtmlParser.parseStudyPlan(html)
        assertEquals(2, groups.size)
        assertEquals("通识教育", groups[0].category)
        assertEquals(1.5, groups[0].subtotalCredits ?: 0.0, 0.01)
        assertEquals("高等数学", groups[0].courses[0].courseName)
        assertEquals(listOf(1), groups[0].courses[0].suggestedTerms)
        assertEquals("考试", groups[0].courses[0].examMode)
        assertTrue(groups[0].courses[0].isRequired)
        assertFalse(groups[1].courses[0].isRequired)
        assertEquals(listOf(2), groups[1].courses[0].suggestedTerms)
        assertEquals("考查", groups[1].courses[0].examMode)
    }

    @Test
    fun `parseStudyPlan handles rowspan category and colspan multi-row headers with 8 semesters`() {
        val html = """
            <html><body>
            <table class="planTable">
              <tr>
                <th rowspan="2">分类</th><th rowspan="2">课程代码</th><th rowspan="2">课程名称</th>
                <th rowspan="2">学分</th><th rowspan="2">总学时</th>
                <th colspan="5">学时分配</th><th colspan="8">建议修读学期</th>
                <th rowspan="2">考核方式</th><th rowspan="2">是否必修</th><th rowspan="2">开课院系</th><th rowspan="2">开课教研室</th><th rowspan="2">备注</th>
              </tr>
              <tr>
                <th>讲授</th><th>实验</th><th>实践</th><th>讨论</th><th>课外</th>
                <th>1</th><th>2</th><th>3</th><th>4</th><th>5</th><th>6</th><th>7</th><th>8</th>
              </tr>
              <tr>
                <td rowspan="2">通识教育</td>
                <td>04004C17</td><td>1 高等数学</td><td>1.5</td><td>24</td>
                <td>24</td><td>0</td><td>0</td><td>0</td><td>0</td>
                <td>√</td><td></td><td></td><td></td><td></td><td></td><td></td><td></td>
                <td>考试</td><td>是</td><td>公共学院</td><td>数学系</td><td></td>
              </tr>
              <tr>
                <td>04001D01</td><td>2 大学英语（一）</td><td>2.0</td><td>32</td>
                <td>32</td><td>0</td><td>0</td><td>0</td><td>0</td>
                <td>√</td><td></td><td></td><td></td><td></td><td></td><td></td><td></td>
                <td>考试</td><td>是</td><td>外语学院</td><td>大学英语</td><td></td>
              </tr>
            </table>
            </body></html>
        """.trimIndent()

        val groups = JwglHtmlParser.parseStudyPlan(html)
        assertEquals(1, groups.size)
        assertEquals("通识教育", groups[0].category)
        assertEquals(2, groups[0].courses.size)
        assertEquals(listOf(1), groups[0].courses[0].suggestedTerms)
        assertEquals("考试", groups[0].courses[0].examMode)
        assertEquals(listOf(1), groups[0].courses[1].suggestedTerms)
        assertEquals("考试", groups[0].courses[1].examMode)
    }

    @Test
    fun `parsePlanCompletion extracts credit summary and grouped courses`() {
        val html = """
            <html><body>
            <table class="infoTable">
              <tr><td>专业/专业方向:</td><td>测试专业</td><td>要求学分/实修学分:</td><td>203 / 63.75</td><td>GPA:</td><td>3.43</td></tr>
              <tr><td>审核结果:</td><td>未通过 预审，有在读课程</td><td>审核时间:</td><td>2026-12-12 01:00:00</td></tr>
            </table>
            <table class="formTable">
              <tr><th>序号</th><th>课程序号</th><th>课程名称</th><th>要求学分</th><th>实修学分</th><th>成绩</th><th>是否通过</th><th>备注</th></tr>
              <tr class="darkColumn"><td>一 专业选修课</td><td>15</td><td>0</td><td></td><td>缺 15 学分</td><td></td></tr>
              <tr><td>1</td><td>04002D39</td><td>示例选修课</td><td>1</td><td>0</td><td>--</td><td>否</td><td></td></tr>
              <tr class="darkColumn"><td>二 通识教育</td><td>30.5</td><td>28</td><td></td><td>缺 2.5 学分</td><td></td></tr>
              <tr><td>1</td><td>19001D01</td><td>安全教育</td><td>1</td><td>1</td><td>优秀</td><td>是</td><td></td></tr>
            </table>
            </body></html>
        """.trimIndent()

        val summary = JwglHtmlParser.parsePlanCompletion(html)
        assertEquals("203", summary.requiredCredits)
        assertEquals("63.75", summary.earnedCredits)
        assertEquals("3.43", summary.gpa)
        assertEquals(2, summary.groups.size)
        assertFalse(summary.groups[0].courses[0].passed)
        assertTrue(summary.groups[1].courses[0].passed)
    }

    @Test
    fun `parseOtherExams extracts both signed up exams and score records`() {
        val html = """
            <html><body>
            <table id="grid1" class="gridtable">
              <tr><th>报名科目</th><th>考试时间</th><th>报名语言</th><th>考试校区</th><th>考试地点</th><th>缴费状态</th><th>操作</th></tr>
              <tr><td>计算机二级</td><td>2026-12-27 10:15:00-2026-12-27 11:45:00</td><td></td><td>新校区</td><td>机房A</td><td>已缴费</td><td></td></tr>
            </table>
            <table id="grid2" class="gridtable">
              <tr><th>科目名称</th><th>成绩</th><th>是否通过</th><th>学年度(学期)</th></tr>
              <tr><td>英语四级</td><td>560</td><td>已通过</td><td>2025-2026学年1学期</td></tr>
            </table>
            </body></html>
        """.trimIndent()

        val (signedUp, grades) = JwglHtmlParser.parseOtherExams(html)
        assertEquals(1, signedUp.size)
        assertEquals("计算机二级", signedUp[0].subject)
        assertEquals("2026-12-27 10:15:00", signedUp[0].startDateTime)
        assertEquals("机房A", signedUp[0].location)
        assertEquals(1, grades.size)
        assertTrue(grades[0].passed)
        assertEquals("560", grades[0].scoreText)
    }

    @Test
    fun `parseSchoolCalendar extracts range, week count, weekly rows, and holiday dates`() {
        val html = """
            <html><body>
            <table class="infoTable">
              <tr><td>学年度/学期：</td><td>2026-2027 1</td><td>开始/结束日期：</td><td>Aug 31, 2026~Jan 17, 2027 (20)</td></tr>
              <tr><td colspan="4">图例：<span style="background-color:#ffd24d"></span>今日 <span style="background-color:#fff3cc"></span>节假日</td></tr>
            </table>
            <table class="infoTable">
              <tr><th>月份</th><th>星期一</th><th>星期二</th><th>星期三</th><th>星期四</th><th>星期五</th><th>星期六</th><th>星期日</th><th>教学周</th></tr>
              <tr><td>8月</td><td>31</td><td></td><td></td><td></td><td></td><td></td><td></td><td>第1周</td></tr>
              <tr><td>9月</td><td></td><td>1</td><td>2</td><td>3</td><td>4</td><td style="background-color:#fff3cc">5</td><td style="background-color:#fff3cc">6</td></tr>
              <tr><td>7</td><td>8</td><td>9</td><td>10</td><td>11</td><td>12</td><td>13</td><td>第2周</td></tr>
              <tr><td>2027年01月</td><td></td><td></td><td></td><td></td><td class="holiday">1</td><td class="holiday">2</td><td class="holiday">3</td><td>第18周</td></tr>
            </table>
            </body></html>
        """.trimIndent()

        val cal = JwglHtmlParser.parseSchoolCalendar(html)
        assertEquals("2026-2027 1", cal.semesterLabel)
        assertEquals(20, cal.totalWeeks)
        assertEquals("Aug 31, 2026", cal.startDateText)
        assertEquals("Jan 17, 2027", cal.endDateText)
        assertEquals("2026-08-31", cal.startDateIso)
        assertEquals("2027-01-17", cal.endDateIso)
        assertEquals(4, cal.weeks.size)
        assertEquals(1, cal.weeks[0].weekNumber)
        assertEquals(2, cal.weeks[2].weekNumber)
        assertTrue(cal.holidayDates.contains("2026-09-05"))
        assertTrue(cal.holidayDates.contains("2026-09-06"))
        assertTrue(cal.holidayDates.contains("2027-01-01"))
        assertTrue(cal.holidayDates.contains("2027-01-03"))
        assertFalse(cal.holidayDates.contains("2026-09-07"))
    }

    @Test
    fun `parseElectiveStatus detects closed selection window`() {
        val html = """<html><body><div>现在未到选课时间，无法选课！</div></body></html>"""
        val status = JwglHtmlParser.parseElectiveStatus(html)
        assertFalse(status.isOpen)
        assertTrue(status.message.contains("未到选课时间"))
    }
}
