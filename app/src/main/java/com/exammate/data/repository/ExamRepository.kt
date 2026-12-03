package com.exammate.data.repository

import com.exammate.data.local.dao.ExamMateDao
import com.exammate.data.local.entity.*
import com.exammate.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExamRepository(private val dao: ExamMateDao) {

    suspend fun createSchedule(name: String, pdfName: String, imageName: String, pageCount: Int): Long {
        return dao.insertSchedule(
            ScheduleEntity(
                name = name,
                pdfFileName = pdfName,
                imageFileName = imageName,
                pdfPageCount = pageCount
            )
        )
    }

    fun getAllSchedules(): Flow<List<ScheduleEntity>> = dao.getAllSchedules()

    suspend fun discardDraft(id: Long) = dao.discardDraft(id)
    suspend fun confirmReview(id: Long, changes: List<Exam>) =
        dao.confirmReview(id, changes.map { it.toEntity(id) })

    suspend fun getSchedule(id: Long) = dao.getScheduleById(id)

    suspend fun updateSchedule(schedule: ScheduleEntity) = dao.updateSchedule(schedule)

    suspend fun deleteSchedule(schedule: ScheduleEntity) {
        deleteAllForSchedule(schedule.id)
        dao.deleteSchedule(schedule)
    }

    suspend fun saveImport(scheduleId: Long, courses: List<Course>, slots: List<ExamSlot>, exams: List<Exam>) {
        dao.replaceImport(scheduleId, courses.map { it.toEntity(scheduleId) },
            slots.map { it.toEntity(scheduleId) }, exams.map { it.toEntity(scheduleId) })
    }

    suspend fun saveCourses(courses: List<Course>, scheduleId: Long) {
        dao.deleteCoursesBySchedule(scheduleId)
        dao.insertCourses(courses.map { it.toEntity(scheduleId) })
    }

    fun getCourses(scheduleId: Long): Flow<List<Course>> {
        return dao.getCoursesBySchedule(scheduleId).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun getCoursesSync(scheduleId: Long): List<Course> {
        return dao.getCoursesByScheduleSync(scheduleId).map { it.toDomain() }
    }

    suspend fun updateCourse(course: Course, scheduleId: Long) {
        dao.updateCourse(course.toEntity(scheduleId))
    }

    suspend fun saveExamSlots(slots: List<ExamSlot>, scheduleId: Long) {
        dao.deleteExamSlotsBySchedule(scheduleId)
        dao.insertExamSlots(slots.map { it.toEntity(scheduleId) })
    }

    suspend fun getExamSlots(scheduleId: Long): List<ExamSlot> {
        return dao.getExamSlotsBySchedule(scheduleId).map { it.toDomain() }
    }

    suspend fun saveExams(exams: List<Exam>, scheduleId: Long) {
        dao.deleteExamsBySchedule(scheduleId)
        dao.insertExams(exams.map { it.toEntity(scheduleId) })
    }

    fun getExams(scheduleId: Long): Flow<List<Exam>> {
        return dao.getExamsBySchedule(scheduleId).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun getExamsSync(scheduleId: Long): List<Exam> {
        return dao.getExamsByScheduleSync(scheduleId).map { it.toDomain() }
    }

    suspend fun updateExam(exam: Exam, scheduleId: Long) {
        dao.updateExam(exam.toEntity(scheduleId))
    }

    suspend fun deleteExam(exam: Exam, scheduleId: Long) {
        dao.deleteExam(exam.toEntity(scheduleId))
    }

    suspend fun deleteAllForSchedule(scheduleId: Long) {
        dao.deleteExamsBySchedule(scheduleId)
        dao.deleteCoursesBySchedule(scheduleId)
        dao.deleteExamSlotsBySchedule(scheduleId)
    }

    private fun Course.toEntity(scheduleId: Long) = CourseEntity(
        id = id,
        courseCodeRaw = courseCodeRaw,
        courseCodeNormalized = courseCodeNormalized,
        courseName = courseName,
        days = days,
        lectureStart = lectureStart,
        deliveryMode = deliveryMode.name,
        lectureEndCalculated = lectureEndCalculated,
        sectionNumber = sectionNumber,
        creditHours = creditHours,
        instructor = instructor,
        department = department,
        excluded = excluded,
        sourceImageId = sourceImageId,
        scheduleId = scheduleId
    )

    private fun CourseEntity.toDomain() = Course(
        id = id,
        courseCodeRaw = courseCodeRaw,
        courseCodeNormalized = courseCodeNormalized,
        courseName = courseName,
        days = days,
        lectureStart = lectureStart,
        deliveryMode = runCatching { DeliveryMode.valueOf(deliveryMode) }.getOrDefault(DeliveryMode.UNKNOWN),
        lectureEndCalculated = lectureEndCalculated,
        sectionNumber = sectionNumber,
        creditHours = creditHours,
        instructor = instructor,
        department = department,
        excluded = excluded,
        sourceImageId = sourceImageId
    )

    private fun ExamSlot.toEntity(scheduleId: Long) = ExamSlotEntity(
        id = id,
        timetablePage = timetablePage,
        dayGroup = dayGroup,
        dayGroupNormalized = dayGroupNormalized,
        lectureStart = lectureStart,
        lectureEnd = lectureEnd,
        examDate = examDate,
        examStart = examStart,
        examEnd = examEnd,
        sectionNumber = sectionNumber,
        tableType = tableType.name,
        courseCode = courseCode,
        courseName = courseName,
        scheduleId = scheduleId
    )

    private fun ExamSlotEntity.toDomain() = ExamSlot(
        id = id,
        timetablePage = timetablePage,
        dayGroup = dayGroup,
        dayGroupNormalized = dayGroupNormalized,
        lectureStart = lectureStart,
        lectureEnd = lectureEnd,
        examDate = examDate,
        examStart = examStart,
        examEnd = examEnd,
        sectionNumber = sectionNumber,
        tableType = runCatching { TableType.valueOf(tableType) }.getOrDefault(TableType.INDIRECT),
        courseCode = courseCode,
        courseName = courseName
    )

    private fun Exam.toEntity(scheduleId: Long) = ExamEntity(
        id = id,
        courseId = courseId,
        courseName = courseName,
        courseCode = courseCode,
        examDate = examDate,
        examDay = examDay,
        examStart = examStart,
        examEnd = examEnd,
        matchMethod = matchMethod.name,
        matchStatus = matchStatus.name,
        confidence = confidence,
        sourcePage = sourcePage,
        sourceSlotId = sourceSlotId,
        notes = notes,
        scheduleId = scheduleId
    )

    private fun ExamEntity.toDomain() = Exam(
        id = id,
        courseId = courseId,
        courseName = courseName,
        courseCode = courseCode,
        examDate = examDate,
        examDay = examDay,
        examStart = examStart,
        examEnd = examEnd,
        matchMethod = runCatching { MatchMethod.valueOf(matchMethod) }.getOrDefault(MatchMethod.NONE),
        matchStatus = runCatching { MatchStatus.valueOf(matchStatus) }.getOrDefault(MatchStatus.NOT_FOUND),
        confidence = confidence,
        sourcePage = sourcePage,
        sourceSlotId = sourceSlotId,
        notes = notes
    )
}
