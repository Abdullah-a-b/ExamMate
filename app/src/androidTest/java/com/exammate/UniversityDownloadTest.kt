package com.exammate

import androidx.test.platform.app.InstrumentationRegistry
import com.exammate.ui.importfiles.UniversityTimetable
import com.exammate.ocr.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class UniversityDownloadTest {
    @Test fun discoversBothKindsAfterLinkChanges() {
        fun page(path: String) = """<a href="mid.pdf">جدول الامتحانات النصفية</a><a href="$path">جدول الاختبارات النهائية</a>"""
        for (path in listOf("old.pdf", "new.pdf?revision=3")) {
            val choices = UniversityTimetable.notices(page(path))
            assertEquals(2, choices.size)
            assertTrue(choices.single { it.kind == UniversityTimetable.Kind.FINAL }.href.endsWith(path))
        }
    }

    @Test fun liveDownload() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val (uri,title) = UniversityTimetable.download(ctx, UniversityTimetable.announcements().first { it.kind == UniversityTimetable.Kind.MID })
        try {
            val slots = mutableListOf<com.exammate.domain.model.ExamSlot>()
            val engine=TesseractEngine(ctx)
            PdfPageRenderer.renderPagesSequentially(ctx,uri) { n,_,b ->
                val r=engine.readExamPage(b,n,true)
                android.util.Log.i("UniversityCheck","$n tables=${r.tables} rows=${r.slots.size} issues=${r.issues.take(2)}")
                slots+=r.slots
            }.getOrThrow()
            assertTrue(title.contains("نصف الفصل"))
            assertTrue(slots.any { it.courseCode=="11610800" && it.examStart=="13:50" })
        } finally { java.io.File(uri.path!!).delete() }
        Unit
    }
}
