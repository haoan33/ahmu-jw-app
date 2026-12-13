package com.haoan.ahmujw.data.remote.jwgl

import com.haoan.ahmujw.domain.model.CalendarWeekRow
import com.haoan.ahmujw.domain.model.ElectiveCourseStatus
import com.haoan.ahmujw.domain.model.OtherExamGrade
import com.haoan.ahmujw.domain.model.OtherExamSignedUp
import com.haoan.ahmujw.domain.model.PlanCompletionCourse
import com.haoan.ahmujw.domain.model.PlanCompletionGroup
import com.haoan.ahmujw.domain.model.PlanCompletionSummary
import com.haoan.ahmujw.domain.model.SchoolCalendarInfo
import com.haoan.ahmujw.domain.model.StudyPlanCourse
import com.haoan.ahmujw.domain.model.StudyPlanGroup
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Pure Jsoup HTML parsers for desktop `jwgl.ahmu.edu.cn` pages
 * (`myPlan.action`, `myPlanCompl.action`, `stdOtherExamSignUp.action`,
 * `schoolCalendar!search.action`, `stdElectCourse.action`).
 */
object JwglHtmlParser {

    fun parseStudyPlan(html: String): List<StudyPlanGroup> {
        val doc = Jsoup.parse(html)
        val table = doc.selectFirst("table.planTable")
            ?: doc.select("table").firstOrNull { t ->
                val text = t.text()
                text.contains("课程代码") && text.contains("课程名称")
            }
            ?: return emptyList()

        val matrix = expandTableWithSpans(table)
        if (matrix.isEmpty()) return emptyList()

        // Detect header rows at the top (before first real course row)
        val headerRowEndIdx = matrix.indexOfFirst { row ->
            row.any { it.contains("课程代码") || it.contains("课程名称") }
        }.let { start ->
            if (start < 0) 0 else {
                var end = start + 1
                while (end < matrix.size && end <= start + 2) {
                    val row = matrix[end]
                    val looksLikeSubHeader = row.any { c ->
                        c == "1" || c == "讲授" || c == "讲授学时" || c == "理论" || c == "实验"
                    }
                    if (looksLikeSubHeader) end++ else break
                }
                end
            }
        }

        val colCount = matrix.maxOfOrNull { it.size } ?: 0
        val headerLabels = Array(colCount) { col ->
            (0 until headerRowEndIdx)
                .mapNotNull { r -> matrix[r].getOrNull(col)?.trim()?.takeIf { it.isNotEmpty() } }
                .distinct()
        }

        val catCol = findColIndex(headerLabels) { it.contains("分类") || it.contains("类别") } ?: 0
        val codeCol = findColIndex(headerLabels) { it.contains("课程代码") || it == "代码" } ?: 1
        val nameCol = findColIndex(headerLabels) { it.contains("课程名称") } ?: 2
        val creditCol = findColIndex(headerLabels) { it == "学分" } ?: 3
        val totalHoursCol = findColIndex(headerLabels) { it.contains("总学时") } ?: 4
        val lectureCol = findColIndex(headerLabels) { it.contains("讲授") || it.contains("理论") } ?: 5
        val labCol = findColIndex(headerLabels) { it.contains("实验") } ?: 6
        val practiceCol = findColIndex(headerLabels) { it.contains("实践") || it.contains("实习") } ?: 7
        val discCol = findColIndex(headerLabels) { it.contains("讨论") } ?: 8
        val outsideCol = findColIndex(headerLabels) { it.contains("课外") } ?: 9

        val termCols = mutableListOf<Pair<Int, Int>>()
        for (col in 0 until colCount) {
            val digitTerm = headerLabels[col].lastOrNull()?.toIntOrNull()
            if (digitTerm != null && digitTerm in 1..12) {
                termCols.add(col to digitTerm)
            }
        }

        val useHeaderTerms = termCols.isNotEmpty() && termCols.first().first >= 9
        val examCol = if (useHeaderTerms) findColIndex(headerLabels) { it.contains("考核") || it.contains("考试方式") } else null
        val reqCol = if (useHeaderTerms) findColIndex(headerLabels) { it.contains("必修") || it.contains("性质") } else null
        val deptCol = if (useHeaderTerms) findColIndex(headerLabels) { it.contains("院系") || it.contains("开课单位") || it.contains("学院") } else null
        val groupCol = if (useHeaderTerms) findColIndex(headerLabels) { it.contains("教研室") } else null

        val groups = LinkedHashMap<String, MutableList<StudyPlanCourse>>()
        val subtotals = HashMap<String, Pair<Double?, Int?>>()

        for (rowIdx in headerRowEndIdx until matrix.size) {
            val cells = matrix[rowIdx]
            if (cells.isEmpty()) continue
            val first = cells.firstOrNull().orEmpty()
            if (first == "分类" || first == "讲授学时" || cells.any { it == "学时分配" || it == "课程代码" }) {
                continue
            }
            if (cells.any { it.contains("学分小计") || it.contains("应修学分") }) {
                val category = first.ifBlank { "未分类" }
                val nums = cells.drop(2).mapNotNull { it.toDoubleOrNull() }
                subtotals[category] = nums.getOrNull(0) to nums.getOrNull(1)?.toInt()
                continue
            }
            if (cells.any { it.contains("学分总计") || it.contains("学时总计") }) {
                continue
            }
            if (cells.size < 8) continue

            val category = cells.getOrNull(catCol).orEmpty().ifBlank { "未分类" }
            val courseCode = cells.getOrNull(codeCol).orEmpty()
            val rawNameCell = cells.getOrNull(nameCol).orEmpty()
            if (courseCode.isBlank() && rawNameCell.isBlank()) continue
            val (seqIndex, courseName) = splitSeqAndName(rawNameCell)
            val credits = cells.getOrNull(creditCol)?.toDoubleOrNull() ?: 0.0
            val totalHours = cells.getOrNull(totalHoursCol)?.toIntOrNull() ?: 0
            val lectureHours = cells.getOrNull(lectureCol)?.toIntOrNull() ?: 0
            val labHours = cells.getOrNull(labCol)?.toIntOrNull() ?: 0
            val practiceHours = cells.getOrNull(practiceCol)?.toIntOrNull() ?: 0
            val discussionHours = cells.getOrNull(discCol)?.toIntOrNull() ?: 0
            val outsideHours = cells.getOrNull(outsideCol)?.toIntOrNull() ?: 0

            val suggestedTerms = mutableListOf<Int>()
            if (useHeaderTerms) {
                for ((colIdx, termNum) in termCols) {
                    val mark = cells.getOrNull(colIdx).orEmpty().trim()
                    if (mark.contains("√") || mark.contains("✓") || mark.contains("✔") || mark == "*" || mark == "是") {
                        suggestedTerms.add(termNum)
                    }
                }
            } else {
                val termEndIdx = minOf(cells.size - 4, 20)
                for (idx in 10 until termEndIdx) {
                    if (cells[idx].contains("√") || cells[idx].contains("✓")) {
                        suggestedTerms.add(idx - 9)
                    }
                }
            }

            val fallbackTailStart = maxOf(
                if (useHeaderTerms) 10 + termCols.size else minOf(cells.size - 4, 20),
                cells.size - 4
            )
            val rawExam = (examCol?.let { cells.getOrNull(it) } ?: cells.getOrNull(fallbackTailStart)).orEmpty().trim()
            val examMode = when {
                rawExam.contains("考试") -> "考试"
                rawExam.contains("考查") || rawExam.contains("考察") -> "考查"
                rawExam.isNotBlank() && !rawExam.matches(Regex("[√✓是否]")) -> rawExam
                courseCode.length >= 6 && courseCode[5].uppercaseChar() == 'C' -> "考试"
                else -> "考查"
            }

            val rawReq = (reqCol?.let { cells.getOrNull(it) } ?: cells.getOrNull(fallbackTailStart + 1)).orEmpty().trim()
            val isRequired = rawReq == "是" || rawReq.contains("必修")
            val department = (deptCol?.let { cells.getOrNull(it) } ?: cells.getOrNull(fallbackTailStart + 2)).orEmpty()
            val teachingGroup = (groupCol?.let { cells.getOrNull(it) } ?: cells.getOrNull(fallbackTailStart + 3)).orEmpty()

            groups.getOrPut(category) { mutableListOf() }.add(
                StudyPlanCourse(
                    category = category,
                    courseCode = courseCode,
                    seqIndex = seqIndex,
                    courseName = courseName,
                    credits = credits,
                    totalHours = totalHours,
                    lectureHours = lectureHours,
                    labHours = labHours,
                    practiceHours = practiceHours,
                    discussionHours = discussionHours,
                    outsideHours = outsideHours,
                    suggestedTerms = suggestedTerms.distinct().sorted(),
                    examMode = examMode,
                    isRequired = isRequired,
                    department = department,
                    teachingGroup = teachingGroup
                )
            )
        }

        return groups.map { (cat, courses) ->
            val sub = subtotals[cat]
            StudyPlanGroup(
                category = cat,
                subtotalCredits = sub?.first,
                subtotalHours = sub?.second,
                courses = courses
            )
        }
    }

    private fun findColIndex(
        headerLabels: Array<List<String>>,
        predicate: (String) -> Boolean
    ): Int? {
        for (i in headerLabels.indices) {
            if (headerLabels[i].any(predicate)) return i
        }
        return null
    }

    /**
     * Expands HTML table `rowspan` and `colspan` attributes into a dense 2D string grid
     * so grouped rows like AHMU's `myPlan.action` keep aligned column indices.
     */
    private fun expandTableWithSpans(table: Element): List<List<String>> {
        val grid = mutableListOf<MutableList<String?>>()
        val rows = table.select("tr")
        rows.forEachIndexed { rowIdx, tr ->
            while (grid.size <= rowIdx) grid.add(mutableListOf())
            var colIdx = 0
            for (cell in tr.children()) {
                val text = cell.cleanText()
                val rowspan = cell.attr("rowspan").toIntOrNull()?.coerceAtLeast(1) ?: 1
                val colspan = cell.attr("colspan").toIntOrNull()?.coerceAtLeast(1) ?: 1
                while (colIdx < grid[rowIdx].size && grid[rowIdx][colIdx] != null) {
                    colIdx++
                }
                for (rOffset in 0 until rowspan) {
                    val targetRow = rowIdx + rOffset
                    while (grid.size <= targetRow) grid.add(mutableListOf())
                    for (cOffset in 0 until colspan) {
                        val targetCol = colIdx + cOffset
                        while (grid[targetRow].size <= targetCol) grid[targetRow].add(null)
                        grid[targetRow][targetCol] = text
                    }
                }
                colIdx += colspan
            }
        }
        return grid.map { row -> row.map { it.orEmpty() } }
    }

    fun parsePlanCompletion(html: String): PlanCompletionSummary {
        val doc = Jsoup.parse(html)
        var requiredCredits = ""
        var earnedCredits = ""
        var gpa = ""
        var auditStatus = ""
        var auditTime = ""

        val infoTable = doc.selectFirst("table.infoTable")
        if (infoTable != null) {
            val cells = infoTable.select("td, th").map { it.cleanText() }
            for (i in 0 until cells.size - 1) {
                val label = cells[i]
                val value = cells[i + 1]
                when {
                    label.contains("要求学分/实修学分") -> {
                        val parts = value.split('/')
                        requiredCredits = parts.getOrNull(0)?.trim().orEmpty()
                        earnedCredits = parts.getOrNull(1)?.trim().orEmpty()
                    }
                    label.startsWith("GPA") -> gpa = value
                    label.contains("审核结果") -> auditStatus = value
                    label.contains("审核时间") -> auditTime = value
                }
            }
        }

        val groups = mutableListOf<PlanCompletionGroup>()
        val formTable = doc.selectFirst("table.formTable")
        if (formTable != null) {
            var currentTitle = "培养方案"
            var currentReq = 0.0
            var currentEarned = 0.0
            var currentGap = ""
            var currentCourses = mutableListOf<PlanCompletionCourse>()

            fun flushGroup() {
                if (currentCourses.isNotEmpty() || currentGap.isNotEmpty()) {
                    groups.add(
                        PlanCompletionGroup(
                            title = currentTitle,
                            requiredCredits = currentReq,
                            earnedCredits = currentEarned,
                            gapText = currentGap,
                            courses = currentCourses
                        )
                    )
                    currentCourses = mutableListOf()
                }
            }

            for (row in formTable.select("tr")) {
                val cells = row.children().map { it.cleanText() }
                if (cells.isEmpty() || cells.first() == "序号") continue
                if (row.hasClass("darkColumn")) {
                    flushGroup()
                    currentTitle = cells.getOrNull(0).orEmpty()
                    currentReq = cells.getOrNull(1)?.toDoubleOrNull() ?: 0.0
                    currentEarned = cells.getOrNull(2)?.toDoubleOrNull() ?: 0.0
                    currentGap = cells.firstOrNull { it.contains("缺") || it.contains("已修") }
                        ?: cells.getOrNull(4).orEmpty()
                } else if (cells.size >= 7) {
                    currentCourses.add(
                        PlanCompletionCourse(
                            seq = cells[0],
                            courseCode = cells[1],
                            courseName = cells[2],
                            requiredCredits = cells[3].toDoubleOrNull() ?: 0.0,
                            earnedCredits = cells[4].toDoubleOrNull() ?: 0.0,
                            scoreText = cells[5],
                            passed = cells[6] == "是",
                            remark = cells.getOrNull(7).orEmpty()
                        )
                    )
                }
            }
            flushGroup()
        }

        return PlanCompletionSummary(
            requiredCredits = requiredCredits,
            earnedCredits = earnedCredits,
            gpa = gpa,
            auditStatus = auditStatus,
            auditTime = auditTime,
            groups = groups
        )
    }

    fun parseOtherExams(html: String): Pair<List<OtherExamSignedUp>, List<OtherExamGrade>> {
        val doc = Jsoup.parse(html)
        val signedUp = mutableListOf<OtherExamSignedUp>()
        val grades = mutableListOf<OtherExamGrade>()

        for (table in doc.select("table.gridtable, table")) {
            val rows = table.select("tr")
            if (rows.size < 2) continue
            val headers = rows.first()!!.children().map { it.cleanText() }
            if (headers.any { it.contains("报名科目") }) {
                for (row in rows.drop(1)) {
                    val cells = row.children().map { it.cleanText() }
                    if (cells.size < 2 || cells[0].isBlank()) continue
                    val timeRange = cells.getOrNull(1).orEmpty()
                    val (startDt, endDt) = splitTimeRange(timeRange)
                    signedUp.add(
                        OtherExamSignedUp(
                            signUpId = "",
                            subject = cells[0],
                            startDateTime = startDt,
                            endDateTime = endDt,
                            campus = cells.getOrNull(3).orEmpty(),
                            location = cells.getOrNull(4).orEmpty(),
                            paymentStatus = cells.getOrNull(5).orEmpty(),
                            signUpDate = "",
                            allowCancel = false
                        )
                    )
                }
            } else if (headers.any { it.contains("科目名称") } && headers.any { it.contains("成绩") }) {
                for (row in rows.drop(1)) {
                    val cells = row.children().map { it.cleanText() }
                    if (cells.size < 3 || cells[0].isBlank()) continue
                    val passedText = cells.getOrNull(2).orEmpty()
                    grades.add(
                        OtherExamGrade(
                            projectName = "校外考试",
                            semesterName = cells.getOrNull(3).orEmpty(),
                            subject = cells[0],
                            scoreText = cells[1],
                            passed = passedText.contains("通过") || passedText == "是"
                        )
                    )
                }
            }
        }
        return signedUp to grades
    }

    fun parseSchoolCalendar(html: String): SchoolCalendarInfo {
        val doc = Jsoup.parse(html)
        var semesterLabel = ""
        var dateRangeLabel = ""
        var startDateText = ""
        var endDateText = ""
        var totalWeeks: Int? = null
        val weeks = mutableListOf<CalendarWeekRow>()
        val holidayDates = linkedSetOf<String>()

        // Detect holiday swatch class / background color from the legend ("图例： 今日 / 节假日")
        val legendHolidayClasses = mutableSetOf<String>()
        val legendHolidayColors = mutableSetOf<String>()
        val legendTodayColors = mutableSetOf<String>()
        doc.select("td, th, div, p, span").forEach { el ->
            val own = el.cleanText()
            if (own.contains("图例") && own.contains("节假日") && own.length <= 120) {
                val swatches = el.select("span, div, td, font, label, i, b")
                swatches.forEach { sw ->
                    val swBg = extractBgColor(sw)
                    val swClasses = sw.classNames().filter { it.isNotBlank() }
                    val nextText = sw.nextSibling()?.toString().orEmpty() + " " + sw.cleanText()
                    val prevText = sw.previousSibling()?.toString().orEmpty()
                    if (nextText.contains("节假日") || sw.cleanText().contains("节假日")) {
                        if (swBg != null) legendHolidayColors.add(swBg)
                        legendHolidayClasses.addAll(swClasses)
                    } else if (nextText.contains("今日") || sw.cleanText().contains("今日") || prevText.contains("今日")) {
                        if (swBg != null) legendTodayColors.add(swBg)
                    }
                }
            }
        }

        val tables = doc.select("table.infoTable, table")
        for (table in tables) {
            val text = table.text()
            if (text.contains("学年度/学期") || text.contains("开始/结束日期")) {
                val cells = table.select("td, th").map { it.cleanText() }
                for (i in 0 until cells.size - 1) {
                    if (cells[i].contains("学年度/学期")) semesterLabel = cells[i + 1]
                    if (cells[i].contains("开始/结束日期")) {
                        dateRangeLabel = cells[i + 1]
                        val match = Regex("""^(.+?)~(.+?)\s*\((\d+)\)$""").find(dateRangeLabel)
                        if (match != null) {
                            startDateText = match.groupValues[1].trim()
                            endDateText = match.groupValues[2].trim()
                            totalWeeks = match.groupValues[3].toIntOrNull()
                        }
                    }
                }
            }
        }

        val parsedStart = parseEamsDate(startDateText)
        val parsedEnd = parseEamsDate(endDateText)
        var currentYear = parsedStart?.year ?: java.time.LocalDate.now().year
        var currentMonthNum = parsedStart?.monthValue ?: 0

        for (table in tables) {
            val text = table.text()
            if (text.contains("月份") && text.contains("教学周")) {
                var currentMonth = ""
                for (row in table.select("tr").drop(1)) {
                    val rawCells = row.children()
                    if (rawCells.isEmpty()) continue
                    val cells = rawCells.map { it.cleanText() }
                    val first = cells[0]
                    val hasMonthCell = first.endsWith("月")
                    if (hasMonthCell) {
                        currentMonth = first
                        val ymMatch = Regex("""(?:(\d{4})年)?\s*(\d{1,2})月""").find(first)
                        if (ymMatch != null) {
                            val explicitYear = ymMatch.groupValues[1].toIntOrNull()
                            val m = ymMatch.groupValues[2].toIntOrNull() ?: currentMonthNum
                            if (explicitYear != null) {
                                currentYear = explicitYear
                            } else if (currentMonthNum > 0 && m < currentMonthNum) {
                                currentYear += 1
                            }
                            currentMonthNum = m
                        }
                    }
                    val last = cells.last()
                    val weekMatch = Regex("""第(\d+)周""").find(last)
                    val weekLabel = if (weekMatch != null) last else ""
                    val weekNumber = weekMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                    val dayStart = if (hasMonthCell) 1 else 0
                    val dayEnd = if (weekMatch != null) cells.size - 1 else cells.size
                    val dayCells = if (dayEnd > dayStart) cells.subList(dayStart, dayEnd) else emptyList()
                    val dayElements = if (dayEnd > dayStart) rawCells.subList(dayStart, dayEnd) else emptyList()

                    if (currentMonthNum in 1..12) {
                        dayElements.forEachIndexed { idx, td ->
                            val dayNum = dayCells.getOrNull(idx)?.toIntOrNull() ?: return@forEachIndexed
                            val date = runCatching {
                                java.time.LocalDate.of(currentYear, currentMonthNum, dayNum)
                            }.getOrNull() ?: return@forEachIndexed
                            if (isHolidayCell(td, legendHolidayClasses, legendHolidayColors, legendTodayColors)) {
                                holidayDates.add(date.toString())
                            }
                        }
                    }

                    weeks.add(
                        CalendarWeekRow(
                            monthLabel = currentMonth,
                            dayCells = dayCells,
                            weekLabel = weekLabel,
                            weekNumber = weekNumber
                        )
                    )
                }
            }
        }

        return SchoolCalendarInfo(
            semesterLabel = semesterLabel,
            dateRangeLabel = dateRangeLabel,
            startDateText = startDateText,
            endDateText = endDateText,
            totalWeeks = totalWeeks,
            weeks = weeks,
            startDateIso = parsedStart?.toString().orEmpty(),
            endDateIso = parsedEnd?.toString().orEmpty(),
            holidayDates = holidayDates.sorted()
        )
    }

    internal fun parseEamsDate(raw: String): java.time.LocalDate? {
        val cleaned = raw.trim().replace("Sept ", "Sep ")
        if (cleaned.isBlank()) return null
        val patterns = listOf(
            java.time.format.DateTimeFormatter.ISO_LOCAL_DATE,
            java.time.format.DateTimeFormatter.ofPattern("yyyy/M/d", java.util.Locale.ENGLISH),
            java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.ENGLISH),
            java.time.format.DateTimeFormatter.ofPattern("MMMM d, yyyy", java.util.Locale.ENGLISH),
            java.time.format.DateTimeFormatter.ofPattern("yyyy-M-d", java.util.Locale.ENGLISH)
        )
        for (fmt in patterns) {
            val parsed = runCatching { java.time.LocalDate.parse(cleaned, fmt) }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun isHolidayCell(
        td: Element,
        legendHolidayClasses: Set<String>,
        legendHolidayColors: Set<String>,
        legendTodayColors: Set<String>
    ): Boolean {
        val classStr = (td.className() + " " + td.select("*").joinToString(" ") { it.className() }).lowercase()
        if (legendHolidayClasses.any { it.isNotBlank() && classStr.contains(it.lowercase()) }) return true
        if (classStr.contains("holiday") || classStr.contains("vacation") || classStr.contains("festival") || classStr.contains("restday")) {
            return true
        }
        val title = td.attr("title")
        if (title.contains("节") || title.contains("假") || title.contains("休")) return true

        val bg = extractBgColor(td) ?: td.children().firstNotNullOfOrNull { extractBgColor(it) } ?: return false
        if (legendHolidayColors.contains(bg)) return true
        if (legendTodayColors.contains(bg)) return false
        return isWarmYellowHighlight(bg)
    }

    private fun extractBgColor(el: Element): String? {
        val style = el.attr("style")
        val styleMatch = Regex("""background(?:-color)?\s*:\s*([^;]+)""", RegexOption.IGNORE_CASE).find(style)
        val raw = styleMatch?.groupValues?.getOrNull(1)?.trim()
            ?: el.attr("bgcolor").trim().takeIf { it.isNotBlank() }
            ?: return null
        return normalizeCssColor(raw)
    }

    private fun normalizeCssColor(raw: String): String? {
        val lower = raw.trim().lowercase()
        if (lower.isBlank() || lower == "transparent" || lower == "none" || lower == "inherit") return null
        if (lower == "yellow" || lower == "lightyellow" || lower == "lemonchiffon" || lower == "cornsilk") return "#ffffcc"
        val hex6 = Regex("""#([0-9a-f]{6})\b""").find(lower)
        if (hex6 != null) return "#${hex6.groupValues[1]}"
        val hex3 = Regex("""#([0-9a-f]{3})\b""").find(lower)
        if (hex3 != null) {
            val s = hex3.groupValues[1]
            return "#${s[0]}${s[0]}${s[1]}${s[1]}${s[2]}${s[2]}"
        }
        val rgb = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""").find(lower)
        if (rgb != null) {
            val r = rgb.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val g = rgb.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val b = rgb.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return null
            return String.format(java.util.Locale.US, "#%02x%02x%02x", r, g, b)
        }
        return null
    }

    private fun isWarmYellowHighlight(hex: String): Boolean {
        if (!hex.startsWith("#") || hex.length != 7) return false
        val r = hex.substring(1, 3).toIntOrNull(16) ?: return false
        val g = hex.substring(3, 5).toIntOrNull(16) ?: return false
        val b = hex.substring(5, 7).toIntOrNull(16) ?: return false
        // Soft yellow/cream holiday highlight (e.g. #fff2cc, #ffffcc, #fdf5ce, #fff3c4, #fef2cb)
        // Excludes white (#ffffff), neutral greys (r≈g≈b), and deep orange/amber "今日" (g < 210 or b < 130)
        return r >= 242 && g >= 220 && b in 140..235 && (r - b) >= 18
    }

    fun parseElectiveStatus(html: String): ElectiveCourseStatus {
        val doc = Jsoup.parse(html)
        val bodyText = doc.body().cleanText()
        if (bodyText.contains("未到选课时间") || bodyText.contains("无法选课")) {
            val line = doc.select("table, div, p, td")
                .map { it.cleanText() }
                .firstOrNull { it.contains("未到选课时间") && it.length <= 80 }
                ?: "现在未到选课时间，无法选课！"
            return ElectiveCourseStatus(isOpen = false, message = line)
        }
        val roundTitles = doc.select("h2, h3, .electTabTitle, .title")
            .map { it.cleanText() }
            .filter { it.isNotBlank() }
            .distinct()
        return ElectiveCourseStatus(
            isOpen = true,
            message = if (roundTitles.isNotEmpty()) "当前开放选课" else "已进入选课页面",
            roundTitles = roundTitles
        )
    }

    private fun splitSeqAndName(raw: String): Pair<String, String> {
        val match = Regex("""^(\d+)\s+(.+)$""").find(raw.trim())
        return if (match != null) {
            match.groupValues[1] to match.groupValues[2].trim()
        } else {
            "" to raw.trim()
        }
    }

    private fun splitTimeRange(raw: String): Pair<String, String> {
        val match = Regex("""^(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}(?::\d{2})?)\s*[-~]\s*(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}(?::\d{2})?)$""")
            .find(raw.trim())
        return if (match != null) {
            match.groupValues[1] to match.groupValues[2]
        } else {
            raw.trim() to ""
        }
    }

    private fun Element.cleanText(): String =
        text().replace('\u00A0', ' ').trim().replace(Regex("\\s+"), " ")
}
