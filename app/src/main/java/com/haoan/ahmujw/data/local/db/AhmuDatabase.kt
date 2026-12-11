package com.haoan.ahmujw.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SemesterEntity::class,
        CourseScheduleEntity::class,
        GradeEntity::class,
        ExamTaskEntity::class,
        CachedDocumentEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AhmuDatabase : RoomDatabase() {
    abstract fun academicDao(): AcademicDao

    companion object {
        @Volatile
        private var instance: AhmuDatabase? = null

        fun getInstance(context: Context): AhmuDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AhmuDatabase::class.java,
                    "ahmu_jw_offline.db"
                ).build().also { instance = it }
            }
        }
    }
}
