package com.exammate.data.local.dao

import androidx.room.*
import com.exammate.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import com.exammate.util.NormalizationUtils

@Dao
interface ExamMateDao {
    @Transaction
    suspend fun replaceImport(scheduleId: Long, courses: List<CourseEntity>, slots: List<ExamSlotEntity>, exams: List<ExamEntity>) {
        checkNotNull(getScheduleById(scheduleId))
        val manual = getExamsByScheduleSync(scheduleId)
            .filter { it.matchMethod == "MANUAL" && it.courseCode.isNotBlank() }
            .groupBy { NormalizationUtils.normalizeCourseCode(it.courseCode) }
        deleteExamsBySchedule(scheduleId)
        deleteExamSlotsBySchedule(scheduleId)
        deleteCoursesBySchedule(scheduleId)
        val courseIds = insertCourses(courses)
        val slotIds = insertExamSlots(slots)
        insertExams(exams.map { exam ->
            val courseId = courseIds[(exam.courseId - 1).toInt()]
            val edited = manual[NormalizationUtils.normalizeCourseCode(exam.courseCode)]?.singleOrNull()
            // Slot IDs belong to the previous import. A manual appointment keeps its reviewed details.
            edited?.copy(courseId = courseId, sourceSlotId = 0L) ?: exam.copy(
                courseId = courseId,
                sourceSlotId = slotIds.getOrNull((exam.sourceSlotId - 1).toInt()) ?: 0L
            )
        })
    }

    @Transaction
    suspend fun discardDraft(id: Long) {
        val draft = getScheduleById(id) ?: return
        if (draft.isComplete) return
        deleteExamsBySchedule(id)
        deleteExamSlotsBySchedule(id)
        deleteCoursesBySchedule(id)
        deleteSchedule(draft)
    }

    @Transaction
    suspend fun confirmReview(id: Long, changes: List<ExamEntity>) {
        val schedule = checkNotNull(getScheduleById(id))
        changes.forEach { updateExam(it) }
        updateSchedule(schedule.copy(isComplete = true, updatedAt = System.currentTimeMillis()))
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: ScheduleEntity): Long

    @Query("SELECT * FROM schedules WHERE isComplete = 1 ORDER BY createdAt DESC")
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

    @Query("SELECT * FROM exams WHERE scheduleId = :scheduleId AND matchStatus != 'EXCLUDED' ORDER BY CASE WHEN examDate = '' THEN 1 ELSE 0 END, examDate ASC, examStart ASC")
    fun getExamsBySchedule(scheduleId: Long): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE scheduleId = :scheduleId AND matchStatus != 'EXCLUDED' ORDER BY CASE WHEN examDate = '' THEN 1 ELSE 0 END, examDate ASC, examStart ASC")
    suspend fun getExamsByScheduleSync(scheduleId: Long): List<ExamEntity>

    @Update
    suspend fun updateExam(exam: ExamEntity)

    @Delete
    suspend fun deleteExam(exam: ExamEntity)

    @Query("DELETE FROM exams WHERE scheduleId = :scheduleId")
    suspend fun deleteExamsBySchedule(scheduleId: Long)
}
