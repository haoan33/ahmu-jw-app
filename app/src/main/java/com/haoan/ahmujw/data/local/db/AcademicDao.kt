package com.haoan.ahmujw.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AcademicDao {

    @Query("SELECT * FROM semesters ORDER BY startDate DESC")
    fun observeSemesters(): Flow<List<SemesterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSemesters(items: List<SemesterEntity>)

    @Query("DELETE FROM semesters")
    suspend fun clearSemesters()

    @Transaction
    suspend fun replaceSemesters(items: List<SemesterEntity>) {
        clearSemesters()
        if (items.isNotEmpty()) insertSemesters(items)
    }

    @Query("SELECT * FROM course_schedules WHERE semesterId = :semesterId ORDER BY date ASC, startUnit ASC")
    fun observeCoursesForSemester(semesterId: String): Flow<List<CourseScheduleEntity>>

    @Query("SELECT * FROM course_schedules WHERE date = :date ORDER BY startUnit ASC")
    fun observeCoursesForDate(date: String): Flow<List<CourseScheduleEntity>>

    @Query("SELECT * FROM course_schedules WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, startUnit ASC")
    fun observeCoursesInRange(startDate: String, endDate: String): Flow<List<CourseScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(items: List<CourseScheduleEntity>)

    @Query("DELETE FROM course_schedules WHERE semesterId = :semesterId AND date BETWEEN :startDate AND :endDate")
    suspend fun deleteCoursesInRange(semesterId: String, startDate: String, endDate: String)

    @Transaction
    suspend fun replaceCoursesInRange(
        semesterId: String,
        startDate: String,
        endDate: String,
        items: List<CourseScheduleEntity>
    ) {
        deleteCoursesInRange(semesterId, startDate, endDate)
        if (items.isNotEmpty()) insertCourses(items)
    }

    @Query("SELECT * FROM grade_records ORDER BY semesterId DESC, courseCode ASC")
    fun observeGrades(): Flow<List<GradeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrades(items: List<GradeEntity>)

    @Query("DELETE FROM grade_records")
    suspend fun clearGrades()

    @Transaction
    suspend fun replaceGrades(items: List<GradeEntity>) {
        clearGrades()
        if (items.isNotEmpty()) insertGrades(items)
    }

    @Query("SELECT * FROM exam_tasks WHERE semesterId = :semesterId ORDER BY date ASC, timeStart ASC")
    fun observeExamTasks(semesterId: String): Flow<List<ExamTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamTasks(items: List<ExamTaskEntity>)

    @Query("DELETE FROM exam_tasks WHERE semesterId = :semesterId")
    suspend fun deleteExamTasksForSemester(semesterId: String)

    @Transaction
    suspend fun replaceExamTasks(semesterId: String, items: List<ExamTaskEntity>) {
        deleteExamTasksForSemester(semesterId)
        if (items.isNotEmpty()) insertExamTasks(items)
    }

    @Query("SELECT * FROM cached_documents WHERE docKey = :key LIMIT 1")
    fun observeDocument(key: String): Flow<CachedDocumentEntity?>

    @Query("SELECT * FROM cached_documents WHERE docKey = :key LIMIT 1")
    suspend fun getDocumentOnce(key: String): CachedDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(doc: CachedDocumentEntity)
}
