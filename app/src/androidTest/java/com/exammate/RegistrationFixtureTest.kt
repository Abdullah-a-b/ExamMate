package com.exammate

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.exammate.domain.parser.CourseParser
import com.exammate.ocr.TesseractEngine
import com.exammate.ocr.readExamPage
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class RegistrationFixtureTest {
    @Test
    fun readsActualRegistration() {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue("registration-local.jpg" in assets.list("").orEmpty())
        val bitmap = assets.open("registration-local.jpg").use { BitmapFactory.decodeStream(it) }
        val page = TesseractEngine(test.targetContext).recognizeRegistration(bitmap).getOrThrow()
        bitmap.recycle()

        val courses = CourseParser.parseFromOcrResult(page)
        val expected = mapOf("072142500" to "13:55", "072143900" to "15:05", "075035200" to "13:55")
        for ((code, end) in expected) {
            val c = courses.first { it.courseCodeRaw == code }
            assertEquals(code, end, c.lectureEndCalculated)
            assertEquals(
                code,
                if (code == "075035200") setOf("س", "ن") else setOf("ح", "ث"),
                com.exammate.util.NormalizationUtils.normalizeDays(c.days).toSet(),
            )
        }
        assumeTrue("exam-fixture.pdf" in assets.list("").orEmpty())
        val file =
            java.io.File.createTempFile("official-exams", ".pdf", test.targetContext.cacheDir)
        val slots = mutableListOf<com.exammate.domain.model.ExamSlot>()
        try {
            assets.open("exam-fixture.pdf").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val engine = TesseractEngine(test.targetContext)
            kotlinx.coroutines.runBlocking {
                com.exammate.ocr.PdfPageRenderer.renderPagesSequentially(
                        test.targetContext,
                        android.net.Uri.fromFile(file),
                    ) { pageIndex, _, photo ->
                        val result = engine.readExamPage(photo, pageIndex)
                        assertTrue(result.issues.toString(), result.issues.isEmpty())
                        slots.addAll(result.slots)
                    }
                    .getOrThrow()
            }
        } finally {
            file.delete()
        }
        val matches = com.exammate.domain.matcher.ExamMatcher.matchAll(courses, slots)
        assertEquals(5, matches.size)
        assertTrue(matches.all { it.status == com.exammate.domain.model.MatchStatus.MATCHED })
        val dates = matches.associate { it.exam.courseCode to it.exam.examDate }
        assertEquals("2026-12-06", dates["072142500"])
        assertEquals("2026-12-13", dates["072143900"])
        assertEquals("2026-12-05", dates["075035200"])
        assertTrue(courses.single { it.courseCodeRaw == "072144800" }.excluded)
    }
}
