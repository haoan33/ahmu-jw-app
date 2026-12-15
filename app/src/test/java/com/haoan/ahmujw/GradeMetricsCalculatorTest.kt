package com.haoan.ahmujw.domain.grade

import com.haoan.ahmujw.domain.model.CourseGradeItem
import com.haoan.ahmujw.domain.model.GradeSummary
import com.haoan.ahmujw.domain.model.SemesterGradeGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeMetricsCalculatorTest {

    private fun grade(code: String, credit: Double, score: String, gpa: Double): CourseGradeItem =
        CourseGradeItem(
            id = code.hashCode().toLong(),
            code = "$code.01",
            courseCode = code,
            courseName = "课程-$code",
            credit = credit,
            gpa = gpa,
            scoreText = score,
            passed = true,
            isDelay = false,
            details = emptyList()
        )

    @Test
    fun `isExamCourse identifies C-coded courses vs D or B non-exam courses`() {
        assertTrue(GradeMetricsCalculator.isExamCourse(grade("07006C10", 3.0, "90", 4.0)))
        assertFalse(GradeMetricsCalculator.isExamCourse(grade("11003D01", 1.0, "88", 3.8)))
        assertFalse(GradeMetricsCalculator.isExamCourse(grade("12001B01", 0.5, "优秀", 4.0)))
    }

    @Test
    fun `computeMetrics matches AHMU arithmetic exam score average (智育基本分)`() {
        val sem1 = SemesterGradeGroup(
            semesterId = 280L,
            semesterCode = "2025-2026-1",
            semesterCredits = "12.0",
            semesterGpa = "3.10",
            lessons = listOf(
                grade("04004C17", 1.5, "80", 3.0),
                grade("11002C06", 2.0, "82", 3.2),
                grade("07002C19", 2.0, "80", 3.0),
                grade("07004C12", 1.5, "78", 2.8),
                grade("08002C01", 3.0, "84", 3.4),
                grade("11003D01", 1.0, "95", 4.0) // non-exam ignored in exam basic score
            )
        )
        val sem2 = SemesterGradeGroup(
            semesterId = 300L,
            semesterCode = "2025-2026-2",
            semesterCredits = "14.0",
            semesterGpa = "3.90",
            lessons = listOf(
                grade("11002C07", 2.0, "88", 3.8),
                grade("11001C10", 2.5, "90", 4.0),
                grade("07002C10", 3.0, "92", 4.0),
                grade("07005C07", 1.5, "88", 3.8),
                grade("08004C01", 3.0, "90", 4.0),
                grade("11003D02", 1.0, "94", 4.0) // non-exam ignored
            )
        )
        // sem1 exam avg = (80+82+80+78+84)/5 = 80.8; sem2 = (88+90+92+88+90)/5 = 89.6; year = 85.2
        val summary = GradeSummary("26.0", "3.55", listOf(sem2, sem1))
        val metrics = GradeMetricsCalculator.computeMetrics(summary)

        assertEquals("85.2", metrics.universityExamBasicScore)
        assertEquals("85.2", metrics.currentYearExamBasicScore)
        assertEquals("3.55", metrics.totalGpa)
        assertEquals("3.50", metrics.examCourseAvgGpa)
        assertEquals("3.08", GradeMetricsCalculator.computeExamCourseAvgGpa(sem1.lessons))
        assertEquals("3.92", GradeMetricsCalculator.computeExamCourseAvgGpa(sem2.lessons))
        assertEquals(12, metrics.totalPassedCount)
        assertEquals(0, metrics.totalFailedCount)
    }
}
