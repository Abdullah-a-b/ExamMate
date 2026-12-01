package com.exammate.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.exammate.data.local.dao.ExamMateDao
import com.exammate.data.local.entity.*

@Database(
    entities =
        [ScheduleEntity::class, CourseEntity::class, ExamSlotEntity::class, ExamEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class ExamMateDatabase : RoomDatabase() {
    abstract fun examMateDao(): ExamMateDao

    companion object {
        val migration1To2 =
            object : androidx.room.migration.Migration(1, 2) {
                override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE exam_slots ADD COLUMN sectionNumber TEXT NOT NULL DEFAULT ''"
                    )
                }
            }

        @Volatile private var INSTANCE: ExamMateDatabase? = null

        fun getInstance(context: Context): ExamMateDatabase {
            return INSTANCE
                ?: synchronized(this) {
                    val instance =
                        Room.databaseBuilder(
                                context.applicationContext,
                                ExamMateDatabase::class.java,
                                "exammate_database",
                            )
                            .addMigrations(migration1To2)
                            .build()
                    INSTANCE = instance
                    instance
                }
        }
    }
}
