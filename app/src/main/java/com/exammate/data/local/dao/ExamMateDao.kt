package com.exammate.data.local.dao

import androidx.room.*
import com.exammate.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ExamMateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: ScheduleEntity): Long

    @Query("SELECT * FROM schedules ORDER BY createdAt DESC")
    fun getAllSchedules(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE id = :id")
    suspend fun getScheduleById(id: Long): ScheduleEntity?

    @Update
    suspend fun updateSchedule(schedule: ScheduleEntity)

    @Delete
    suspend fun deleteSchedule(schedule: ScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(courses: List<CourseEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Query("SELECT * FROM courses WHERE scheduleId = :scheduleId")
    fun getCoursesBySchedule(scheduleId: Long): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE scheduleId = :scheduleId")
    suspend fun getCoursesByScheduleSync(scheduleId: Long): List<CourseEntity>

    @Update
    suspend fun updateCourse(course: CourseEntity)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Query("DELETE FROM courses WHERE scheduleId = :scheduleId")
    suspend fun deleteCoursesBySchedule(scheduleId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamSlots(slots: List<ExamSlotEntity>): List<Long>

    @Query("SELECT * FROM exam_slots WHERE scheduleId = :scheduleId")
    suspend fun getExamSlotsBySchedule(scheduleId: Long): List<ExamSlotEntity>

    @Query("DELETE FROM exam_slots WHERE scheduleId = :scheduleId")
    suspend fun deleteExamSlotsBySchedule(scheduleId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExams(exams: List<ExamEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: ExamEntity): Long

    @Query("SELECT * FROM exams WHERE scheduleId = :scheduleId ORDER BY CASE WHEN examDate = '' THEN 1 ELSE 0 END, examDate ASC, examStart ASC")
    fun getExamsBySchedule(scheduleId: Long): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE scheduleId = :scheduleId ORDER BY CASE WHEN examDate = '' THEN 1 ELSE 0 END, examDate ASC, examStart ASC")
    suspend fun getExamsByScheduleSync(scheduleId: Long): List<ExamEntity>

    @Update
    suspend fun updateExam(exam: ExamEntity)

    @Delete
    suspend fun deleteExam(exam: ExamEntity)

    @Query("DELETE FROM exams WHERE scheduleId = :scheduleId")
    suspend fun deleteExamsBySchedule(scheduleId: Long)
}
