package com.haoan.ahmujw.domain.grade

import com.haoan.ahmujw.domain.model.CourseGradeItem
import com.haoan.ahmujw.domain.model.GradeSummary

data class GradeMetrics(
    val totalGpa: String,
    val examCourseAvgGpa: String,
    val universityExamBasicScore: String,
    val currentYearExamBasicScore: String,
    val examWeightedScore: String,
    val totalPassedCount: Int,
    val totalFailedCount: Int
)

/**
 * Computes AHMU grade metrics including 智育基本分 (arithmetic average of exam courses,
 * identified by course code 6th char == 'C' or matching study plan) and credit-weighted averages.
 */
object GradeMetricsCalculator {

    private val LEVEL_SCORE_MAP = mapOf(
        "优秀" to 95.0,
        "良好" to 85.0,
        "中等" to 75.0,
        "及格" to 65.0,
        "合格" to 80.0,
        "通过" to 80.0,
        "不及格" to 50.0
    )

    fun isExamCourse(item: CourseGradeItem, examCourseCodesFromPlan: Set<String> = emptySet()): Boolean {
        if (examCourseCodesFromPlan.isNotEmpty() && item.courseCode in examCourseCodesFromPlan) {
            return true
        }
        // In AHMU course coding, character at index 5 ('C' vs 'D'/'B') denotes exam vs assessment
        return item.courseCode.length >= 6 && item.courseCode[5].uppercaseChar() == 'C'
    }

    fun parseNumericScore(scoreText: String): Double? {
        val trimmed = scoreText.trim()
        return trimmed.toDoubleOrNull() ?: LEVEL_SCORE_MAP[trimmed]
    }

    fun computeExamCourseAvgGpa(
        lessons: List<CourseGradeItem>,
        examCourseCodesFromPlan: Set<String> = emptySet()
    ): String {
        val examGpas = lessons
            .filter { isExamCourse(it, examCourseCodesFromPlan) }
            .mapNotNull { it.gpa }
        return if (examGpas.isNotEmpty()) "%.2f".format(examGpas.average()) else "--"
    }

    fun computeMetrics(
        summary: GradeSummary?,
        examCourseCodesFromPlan: Set<String> = emptySet()
    ): GradeMetrics {
        if (summary == null || summary.semesters.isEmpty()) {
            return GradeMetrics(
                totalGpa = "--",
                examCourseAvgGpa = "--",
                universityExamBasicScore = "--",
                currentYearExamBasicScore = "--",
                examWeightedScore = "--",
                totalPassedCount = 0,
                totalFailedCount = 0
            )
        }

        val allLessons = summary.semesters.flatMap { it.lessons }
        val examLessons = allLessons.filter { isExamCourse(it, examCourseCodesFromPlan) }
        val examGpaAvg = computeExamCourseAvgGpa(allLessons, examCourseCodesFromPlan)

        val examScores = examLessons.mapNotNull { l -> parseNumericScore(l.scoreText)?.let { l to it } }
        val univBasic = if (examScores.isNotEmpty()) {
            "%.1f".format(examScores.map { it.second }.average())
        } else {
            "--"
        }

        val creditSum = examScores.sumOf { it.first.credit }
        val weighted = if (creditSum > 0.0) {
            "%.1f".format(examScores.sumOf { it.second * it.first.credit } / creditSum)
        } else {
            "--"
        }

        // Latest academic year: extract prefix year (e.g. "2026-2027" from "2026-2027-1")
        val latestYearPrefix = summary.semesters.firstOrNull()?.semesterCode?.substringBeforeLast("-")
        val yearExamScores = if (latestYearPrefix != null) {
            summary.semesters
                .filter { it.semesterCode.startsWith(latestYearPrefix) }
                .flatMap { it.lessons }
                .filter { isExamCourse(it, examCourseCodesFromPlan) }
                .mapNotNull { parseNumericScore(it.scoreText) }
        } else {
            emptyList()
        }
        val yearBasic = if (yearExamScores.isNotEmpty()) {
            "%.1f".format(yearExamScores.average())
        } else {
            univBasic
        }

        val passed = allLessons.count { it.passed }
        val failed = allLessons.count { !it.passed }

        return GradeMetrics(
            totalGpa = summary.totalGpa.ifBlank { "--" },
            examCourseAvgGpa = examGpaAvg,
            universityExamBasicScore = univBasic,
            currentYearExamBasicScore = yearBasic,
            examWeightedScore = weighted,
            totalPassedCount = passed,
            totalFailedCount = failed
        )
    }
}
