package com.haoan.ahmujw.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "semesters")
data class SemesterEntity(
    @PrimaryKey val id: String,
    val code: String,
    val year: String,
    val termNumber: String,
    val season: String,
    val startDate: String,
    val endDate: String,
    val weekStartDay: Int,
    val isCurrent: Boolean
)

@Entity(tableName = "course_schedules")
data class CourseScheduleEntity(
    @PrimaryKey val cacheKey: String,
    val semesterId: String,
    val lessonId: Long,
    val lessonNo: String,
    val courseCode: String,
    val courseName: String,
    val date: String,
    val startUnit: Int,
    val endUnit: Int,
    val startTime: String,
    val endTime: String,
    val roomName: String,
    val buildingName: String,
    val fullAddress: String,
    val teacherNamesJoined: String,
    val weeksText: String,
    val weekState: String
)

@Entity(tableName = "grade_records")
data class GradeEntity(
    @PrimaryKey val cacheKey: String,
    val semesterId: Long,
    val semesterCode: String,
    val semesterCredits: String,
    val semesterGpa: String,
    val totalCredits: String,
    val totalGpa: String,
    val lessonId: Long,
    val code: String,
    val courseCode: String,
    val courseName: String,
    val credit: Double,
    val gpa: Double?,
    val scoreText: String,
    val passed: Boolean,
    val isDelay: Boolean,
    val detailsJson: String
)

@Entity(tableName = "exam_tasks")
data class ExamTaskEntity(
    @PrimaryKey val examTaskId: String,
    val semesterId: String,
    val lessonId: Long,
    val lessonNo: String,
    val courseCode: String,
    val courseName: String,
    val date: String,
    val timeStart: String,
    val timeEnd: String,
    val placeName: String,
    val examType: Int,
    val examTypeName: String,
    val finished: Boolean
)

@Entity(tableName = "cached_documents")
data class CachedDocumentEntity(
    @PrimaryKey val docKey: String,
    val jsonPayload: String,
    val updatedAtMs: Long
)
