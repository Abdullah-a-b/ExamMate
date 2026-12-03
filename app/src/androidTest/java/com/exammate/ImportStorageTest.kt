package com.exammate

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.exammate.data.local.ExamMateDatabase
import com.exammate.data.local.entity.ExamEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ImportStorageTest {
    @Test fun abandonedDraftStaysHiddenAcrossReopenAndConfirmationSurvivesBack() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val file = "draft-${java.util.UUID.randomUUID()}.db"
        fun open() = Room.databaseBuilder(ctx,ExamMateDatabase::class.java,file).build()
        try {
            val first = open()
            val id = try {
                val db = first
                val dao=db.examMateDao()
                val draft=dao.insertSchedule(com.exammate.data.local.entity.ScheduleEntity())
                assertTrue(dao.getAllSchedules().first().isEmpty())
                draft
            } finally { first.close() }
            val db = open()
            try {
                val dao=db.examMateDao()
                assertTrue(dao.getAllSchedules().first().isEmpty())
                dao.discardDraft(id)
                assertNull(dao.getScheduleById(id))
                val saved=dao.insertSchedule(com.exammate.data.local.entity.ScheduleEntity())
                dao.confirmReview(saved,emptyList())
                dao.discardDraft(saved)
                assertEquals(listOf(saved),dao.getAllSchedules().first().map { it.id })
            } finally { db.close() }
        } finally { ctx.deleteDatabase(file) }
        Unit
    }

    @Test
    fun migrationPreservesExistingRowsAndFailedReplacementRollsBack() = runBlocking {
        val test = InstrumentationRegistry.getInstrumentation()
        val context = test.targetContext
        val name = "migration-${java.util.UUID.randomUUID()}.db"
        try {
            context.openOrCreateDatabase(name, 0, null).use { db ->
                test.context.assets.open("schema-v1.sql").bufferedReader().useLines { lines ->
                    lines.forEach { db.execSQL(it) }
                }
                db.execSQL(
                    "INSERT INTO schedules VALUES(1,'legacy',0,0,'exam.pdf','courses.png',4,1)"
                )
                db.execSQL(
                    "INSERT INTO courses VALUES(1,'011610800','11610800','قبل التحديث','','','UNKNOWN','','',0,'','',0,0,1)"
                )
                db.execSQL(
                    "INSERT INTO exam_slots VALUES(1,2,'','','','','2026-12-05','09:00','10:00','DIRECT','11610800','',1)"
                )
                db.execSQL(
                    "INSERT INTO exams VALUES(1,1,'قبل التحديث','011610800','2026-12-05','','09:00','10:00','MANUAL','MATCHED',1,2,1,'تعديل يدوي',1)"
                )
                db.version = 1
            }
            val db =
                Room.databaseBuilder(context, ExamMateDatabase::class.java, name)
                    .addMigrations(ExamMateDatabase.migration1To2)
                    .build()
            try {
                val dao = db.examMateDao()
                assertEquals("", dao.getExamSlotsBySchedule(1).single().sectionNumber)
                val failure = runCatching {
                    dao.replaceImport(1, emptyList(), emptyList(), listOf(ExamEntity(courseId = 1)))
                }
                assertTrue(failure.isFailure)
                assertEquals("legacy", dao.getScheduleById(1)!!.name)
                assertEquals("011610800", dao.getCoursesByScheduleSync(1).single().courseCodeRaw)
                assertEquals("11610800", dao.getExamSlotsBySchedule(1).single().courseCode)
                assertEquals("تعديل يدوي", dao.getExamsByScheduleSync(1).single().notes)
                val course = dao.getCoursesByScheduleSync(1).single().copy(id = 0)
                val slot = dao.getExamSlotsBySchedule(1).single().copy(id = 0)
                dao.replaceImport(
                    1,
                    listOf(course),
                    listOf(slot),
                    listOf(
                        ExamEntity(
                            courseId = 1,
                            courseCode = "011610800",
                            examDate = "2026-12-15",
                            scheduleId = 1,
                        )
                    ),
                )
                val edited = dao.getExamsByScheduleSync(1).single()
                assertEquals("2026-12-05", edited.examDate)
                assertEquals("تعديل يدوي", edited.notes)
                assertEquals(dao.getCoursesByScheduleSync(1).single().id, edited.courseId)
            } finally {
                db.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
