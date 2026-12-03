package com.exammate

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.exammate.domain.model.ExamSlot
import com.exammate.domain.model.TableType
import com.exammate.ocr.PdfPageRenderer
import com.exammate.ocr.TesseractEngine
import com.exammate.ocr.readExamImage
import com.exammate.ocr.readExamPage
import com.exammate.util.NormalizationUtils
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class ExamPdfFixtureTest {
    @Test fun readEveryPageOfLocalExamFixture() = checkFixture(false)

    @Test fun readOrderedPhotoImports() = checkFixture(true)

    private fun checkFixture(images: Boolean) = runBlocking {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue(
            "Supply the original PDF in androidTest/assets/exam-fixture.pdf",
            "exam-fixture.pdf" in assets.list("").orEmpty(),
        )
        val file = File(test.targetContext.cacheDir, "exam-fixture.pdf")
        try {
            assets.open("exam-fixture.pdf").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            val engine = TesseractEngine(test.targetContext)
            val errors = mutableListOf<String>()
            val found = mutableListOf<ExamSlot>()
            val tables = mutableListOf<Int>()
            PdfPageRenderer.renderPagesSequentially(test.targetContext, Uri.fromFile(file)) {
                    page,
                    _,
                    bitmap ->
                    val start = System.currentTimeMillis()
                    val result =
                        if (images) {
                            val image = File(test.targetContext.cacheDir, "exam-page-$page.png")
                            try {
                                image.outputStream().use {
                                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                                }
                                engine.readExamImage(test.targetContext, Uri.fromFile(image), page)
                            } finally {
                                image.delete()
                            }
                        } else engine.readExamPage(bitmap, page)
                    errors += result.issues
                    found += result.slots
                    tables += result.tables
                    Log.i(
                        "ExamFixture",
                        "images=$images page=$page tables=${result.tables} rows=${result.slots.size} errors=${result.issues.size} ms=${System.currentTimeMillis()-start}",
                    )
                }
                .getOrThrow()
            fun records(asset: String) =
                assets
                    .open(asset)
                    .bufferedReader()
                    .use { it.readLines().drop(1) }
                    .map { it.split(",") }
            val direct =
                records("official-direct.csv").flatMap { (page, day, start, end, codes) ->
                    codes.split(" ").map { "$page $it 2026-12-$day $start-$end" }
                }
            val indirect =
                records("official-indirect.csv").flatMap { (day, group, exam, lectures) ->
                    lectures.split(" ").map {
                        "${group.split("+").sorted().joinToString("+")} $it 2026-12-$day $exam"
                    }
                }
            val sections =
                listOf("09" to "التربية الوطنية", "16" to "مهارات القيادة و الابتكار و الريادة")
                    .flatMap { (day, name) ->
                        listOf(
                                "08:30-09:20",
                                "08:30-09:20",
                                "09:30-10:20",
                                "09:30-10:20",
                                "10:30-11:20",
                                "10:30-11:20",
                            )
                            .mapIndexed { i, time -> "${nameKey(name)} ${i+1} 2026-12-$day $time" }
                    }
            fun exam(s: ExamSlot) = "${s.examDate} ${s.examStart}-${s.examEnd}"
            val a =
                found
                    .filter { it.courseCode.isNotBlank() }
                    .map { "${it.timetablePage} ${it.courseCode} ${exam(it)}" }
            val b =
                found
                    .filter { it.tableType == TableType.INDIRECT }
                    .map {
                        "${it.dayGroupNormalized.split(",").sorted().joinToString("+")} ${it.lectureStart}-${it.lectureEnd} ${exam(it)}"
                    }
            val c =
                found
                    .filter { it.sectionNumber.isNotBlank() }
                    .map { "${nameKey(it.courseName)} ${it.sectionNumber} ${exam(it)}" }
            for ((expected, actual) in listOf(direct to a, indirect to b, sections to c)) {
                Log.i(
                    "ExamFixture",
                    "exact=${expected.intersect(actual.toSet()).size}/${expected.size} extracted=${actual.size}",
                )
                Log.i(
                    "ExamFixture",
                    "missing=${expected-actual.toSet()} unexpected=${actual-expected.toSet()}",
                )
            }
            assertEquals(listOf(2, 2, 2, 1), tables)
            assertEquals(direct.sorted(), a.sorted())
            assertEquals(indirect.sorted(), b.sorted())
            assertEquals(sections.sorted(), c.sorted())
            assertTrue(errors.joinToString(), errors.isEmpty())
            val registered =
                listOf("011610800", "072134500", "072142500", "072143900", "075035200", "072144800")
                    .map {
                        com.exammate.domain.model.Course(
                            courseCodeRaw = it,
                            courseCodeNormalized = it,
                            courseName = "",
                            days = "",
                            lectureStart = "",
                            deliveryMode = com.exammate.domain.model.DeliveryMode.UNKNOWN,
                            lectureEndCalculated = "",
                        )
                    }
            val results = com.exammate.domain.matcher.ExamMatcher.matchAll(registered, found)
            assertEquals(5, results.size)
            assertEquals(
                setOf("011610800", "072134500"),
                results
                    .filter { it.status == com.exammate.domain.model.MatchStatus.MATCHED }
                    .map { it.exam.courseCode }
                    .toSet(),
            )
            assertEquals(
                3,
                results.count { it.status == com.exammate.domain.model.MatchStatus.NEEDS_REVIEW },
            )
        } finally {
            file.delete()
        }
    }

    private fun nameKey(name: String) =
        NormalizationUtils.normalizeCourseName(name).filter { it.isLetterOrDigit() }
}
