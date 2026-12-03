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
    private val expectedNames =
        mapOf(
            "072142500" to "بناء البرمجيات وتوثيقها",
            "072143900" to "موضوعات خاصة في هندسة البرمجيات",
            "075035200" to "علم البيانات والذكاء الاصطناعي",
            "072134500" to "تكنولوجيا الحوسبة النقالة",
            "011610800" to "مهارات الاتصال والتواصل (اللغة الإنجليزية 2)",
        )

    @Test
    fun portalTableAboveFooter() {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue("footer-local.jpg" in assets.list("").orEmpty())
        val bitmap = assets.open("footer-local.jpg").use { BitmapFactory.decodeStream(it) }
        val page = try { TesseractEngine(test.targetContext).recognizeRegistration(bitmap).getOrThrow() } finally { bitmap.recycle() }
        val courses = CourseParser.parseFromOcrResult(page)
        assertEquals(page.tableRows.toString(), mapOf("021620300" to "09:45", "075027200" to "12:40",
            "075032400" to "12:15", "075035200" to "14:15"), courses.associate { it.courseCodeRaw to it.lectureStart })
        assertTrue(page.tableRows.toString(), courses.all { it.lectureEndCalculated.isNotBlank() && com.exammate.util.NormalizationUtils.normalizeDays(it.days).size == 2 })
    }

    @Test
    fun editableRegistrationTable() {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue("editable-local.jpg" in assets.list("").orEmpty())
        val bitmap = assets.open("editable-local.jpg").use { BitmapFactory.decodeStream(it) }
        val page = try { TesseractEngine(test.targetContext).recognizeRegistration(bitmap).getOrThrow() } finally { bitmap.recycle() }
        val courses = CourseParser.parseFromOcrResult(page)
        val expected = mapOf("072133100" to "11:15", "072142500" to "12:40", "072143300" to "10:15",
            "075026000" to "08:15", "075033500" to "11:15", "075035200" to "12:40")
        assertEquals(page.tableRows.toString(), expected, courses.associate { it.courseCodeRaw to it.lectureStart })
        assertTrue(page.tableRows.toString(), courses.all { it.lectureEndCalculated.isNotBlank() && com.exammate.util.NormalizationUtils.normalizeDays(it.days).size == 2 })
    }

    @Test
    fun fullPortalScreenshot() {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue(
            listOf("portal-local.jpg", "exam-fixture.pdf").all { it in assets.list("").orEmpty() }
        )
        val bitmap = assets.open("portal-local.jpg").use { BitmapFactory.decodeStream(it) }
        val page =
            try {
                TesseractEngine(test.targetContext).recognizeRegistration(bitmap).getOrThrow()
            } finally {
                bitmap.recycle()
            }

        val courses = CourseParser.parseFromOcrResult(page)
        assertEquals(
            setOf("072133100", "072142300", "072142500", "072143900", "075011300", "075026000"),
            courses.map { it.courseCodeRaw }.toSet(),
        )
        val starts =
            mapOf(
                "072133100" to "11:15",
                "072142300" to "14:15",
                "072142500" to "12:40",
                "072143900" to "14:15",
                "075011300" to "08:15",
                "075026000" to "08:15",
            )
        for ((code, start) in starts) {
            val c = courses.first { it.courseCodeRaw == code }
            assertEquals(code, start, c.lectureStart)
            assertEquals(code, 2, com.exammate.util.NormalizationUtils.normalizeDays(c.days).size)
            assertTrue(code, c.lectureEndCalculated.isNotBlank())
        }

        val small = assets.open("portal-local.jpg").use { BitmapFactory.decodeStream(it) }
        val phone = android.graphics.Bitmap.createScaledBitmap(small, 1080, 2412, true)
        small.recycle()
        val resizedCourses =
            try {
                CourseParser.parseFromOcrResult(
                    TesseractEngine(test.targetContext).recognizeRegistration(phone).getOrThrow()
                )
            } finally {
                phone.recycle()
            }
        fun fields(course: com.exammate.domain.model.Course) =
            listOf(
                course.courseCodeRaw,
                course.lectureStart,
                course.lectureEndCalculated,
                course.days,
                course.deliveryMode.name,
            )
        assertEquals(courses.map(::fields), resizedCourses.map(::fields))
        val src = java.io.File.createTempFile("portal-exams", ".pdf", test.targetContext.cacheDir)
        try {
            assets.open("exam-fixture.pdf").use { input ->
                src.outputStream().use { input.copyTo(it) }
            }
            val slots = mutableListOf<com.exammate.domain.model.ExamSlot>()
            kotlinx.coroutines.runBlocking {
                val engine = TesseractEngine(test.targetContext)
                com.exammate.ocr.PdfPageRenderer.renderPagesSequentially(
                        test.targetContext,
                        android.net.Uri.fromFile(src),
                    ) { n, _, photo ->
                        slots += engine.readExamPage(photo, n).slots
                    }
                    .getOrThrow()
            }
            val exams = com.exammate.domain.matcher.ExamMatcher.matchAll(courses, slots)
            assertEquals(6, exams.size)
            assertTrue(
                exams.toString(),
                exams.all { it.status == com.exammate.domain.model.MatchStatus.MATCHED },
            )
            val dates = exams.associate { it.exam.courseCode to it.exam.examDate }
            assertEquals(
                mapOf(
                    "072133100" to "2026-12-12",
                    "072142300" to "2026-12-12",
                    "072142500" to "2026-12-06",
                    "072143900" to "2026-12-13",
                    "075011300" to "2026-12-06",
                    "075026000" to "2026-12-23",
                ),
                dates,
            )
        } finally {
            src.delete()
        }
    }

    @Test
    fun retriesOnlyTitleWhenPhoneReturnsLastWord() {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue("registration-local.jpg" in assets.list("").orEmpty())
        val original = assets.open("registration-local.jpg").use { BitmapFactory.decodeStream(it) }
        val phone = android.graphics.Bitmap.createScaledBitmap(original, 1198, 855, true)
        original.recycle()
        val engine = TesseractEngine(test.targetContext)
        try {
            val partial =
                mapOf(
                    "courseCode" to "072143900",
                    "courseName" to "البرمجيات",
                    "days" to "ح ث",
                    "lectureStart" to "14:15",
                    "deliveryMode" to "مدمج",
                )
            val rows =
                engine.recoverRegistrationNames(phone, listOf(partial)) { image ->
                    engine.recognizeRegistration(image).getOrThrow().tableRows
                }
            assertEquals(
                listOf(partial + ("courseName" to expectedNames.getValue("072143900"))),
                rows,
            )
        } finally {
            phone.recycle()
        }
    }

    @Test
    fun readsWrappedTitleAfterJpegCompression() {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue("registration-local.jpg" in assets.list("").orEmpty())
        val source = assets.open("registration-local.jpg").use { BitmapFactory.decodeStream(it) }
        val resized = android.graphics.Bitmap.createScaledBitmap(source, 1198, 855, true)
        source.recycle()
        val bytes =
            java.io.ByteArrayOutputStream().use {
                resized.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it)
                it.toByteArray()
            }
        resized.recycle()
        val jpeg = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val page =
            try {
                TesseractEngine(test.targetContext).recognizeRegistration(jpeg).getOrThrow()
            } finally {
                jpeg.recycle()
            }
        val courses = CourseParser.parseFromOcrResult(page)
        for (code in listOf("072143900", "075035200")) assertEquals(
            code,
            expectedNames[code],
            courses.first { it.courseCodeRaw == code }.courseName,
        )
    }

    @Test
    fun readsFullNamesAtBothImageSizes() {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue("registration-local.jpg" in assets.list("").orEmpty())
        val source = assets.open("registration-local.jpg").use { BitmapFactory.decodeStream(it) }
        val engine = TesseractEngine(test.targetContext)
        try {
            for (w in listOf(source.width, 1198)) {
                val bitmap =
                    if (w == source.width) source
                    else android.graphics.Bitmap.createScaledBitmap(source, w, 855, true)
                val page =
                    try {
                        engine.recognizeRegistration(bitmap).getOrThrow()
                    } finally {
                        if (bitmap !== source) bitmap.recycle()
                    }
                val actual = CourseParser.parseFromOcrResult(page).filterNot { it.excluded }
                for ((code, name) in expectedNames) assertEquals(
                    "$w $code",
                    name,
                    actual.first { it.courseCodeRaw == code }.courseName,
                )
            }
        } finally {
            source.recycle()
        }
    }

    @Test
    fun savesAllMatchesThroughImportScreenWorkflow() = checkImport(false)

    @Test
    fun importsOfficialPdfFromDevice() = checkImport(true)

    @Test
    fun importsEditableTableWithOfficialPdf() = checkImport(true, editable = true)

    @Test
    fun matchesPortalTableAboveFooter() = checkImport(true, footer = true)

    private fun checkImport(official: Boolean, editable: Boolean = false, footer: Boolean = false) =
        kotlinx.coroutines.runBlocking {
            val test = InstrumentationRegistry.getInstrumentation()
            val assets = test.context.assets
            val pdf = if (official) "official-local.pdf" else "exam-fixture.pdf"
            val photo = if (footer) "footer-local.jpg" else if (editable) "editable-local.jpg" else if (official) "portal-local.jpg" else "registration-local.jpg"
            assumeTrue(
                listOf(photo, pdf).all {
                    it in assets.list("").orEmpty()
                }
            )
            val app = test.targetContext.applicationContext as ExamMateApp
            val repo = app.repository
            val id = repo.createSchedule("اختبار", "", "", 4)
            val prefs = app.getSharedPreferences("exam_mate_temp", 0)
            val files = mutableListOf<java.io.File>()
            try {
                for ((key, asset) in
                    mapOf(
                        "exam_pdf_uri_$id" to pdf,
                        "image_uris_ordered_$id" to photo,
                    )) {
                    val f = java.io.File.createTempFile("fixture", asset.takeLast(4), app.cacheDir)
                    files += f
                    assets.open(asset).use { input -> f.outputStream().use { input.copyTo(it) } }
                    prefs.edit().putString(key, androidx.core.content.FileProvider.getUriForFile(app, app.packageName + ".fileprovider", f).toString()).commit()
                }
                val vm =
                    com.exammate.ui.processing.ProcessingViewModel(
                        repo,
                        app.settingsRepository,
                        app,
                        id,
                    )
                test.runOnMainSync { vm.startProcessing() }
                kotlinx.coroutines.withTimeout(180000L) {
                    while (!vm.isComplete.value && vm.error.value == null) kotlinx.coroutines.delay(
                        200
                    )
                }
                assertNull(vm.error.value)
                assertEquals(if (official) 8 else 4, vm.totalPages.value)
                assertEquals(7, vm.tables.value)
                val exams = repo.getExamsSync(id)
                assertEquals(if (footer) 4 else if (official) 6 else 5, exams.size)
                if (footer) assertEquals(mapOf(
                    "021620300" to "2026-12-19 13:50 14:50", "075027200" to "2026-12-06 12:40 13:40",
                    "075032400" to "2026-12-05 12:15 13:15", "075035200" to "2026-12-13 14:15 15:15",
                ), exams.associate { it.courseCode to "${it.examDate} ${it.examStart} ${it.examEnd}" })
                if (editable) assertEquals(mapOf(
                    "072133100" to "2026-12-12 11:15 12:15", "072142500" to "2026-12-06 12:40 13:40",
                    "072143300" to "2026-12-13 10:15 11:15", "075026000" to "2026-12-23 09:00 10:00",
                    "075033500" to "2026-12-08 11:15 12:15", "075035200" to "2026-12-05 12:40 13:40",
                ), exams.associate { it.courseCode to "${it.examDate} ${it.examStart} ${it.examEnd}" })
                if (!official) assertEquals(expectedNames, exams.associate { it.courseCode to it.courseName })
                assertTrue(
                    exams.all { it.matchStatus == com.exammate.domain.model.MatchStatus.MATCHED }
                )
                assertEquals(if (official) 149 else 150, repo.getExamSlots(id).size)
            } finally {
                files.forEach { it.delete() }
                prefs
                    .edit()
                    .remove("import_report_$id")
                    .remove("exam_pdf_uri_$id")
                    .remove("image_uris_ordered_$id")
                    .commit()
                repo.getSchedule(id)?.let { repo.deleteSchedule(it) }
            }
            Unit
        }

    @Test
    fun standaloneSundayTable() {
        val test = InstrumentationRegistry.getInstrumentation()
        val assets = test.context.assets
        assumeTrue("interval-local.jpg" in assets.list("").orEmpty())
        val bitmap = assets.open("interval-local.jpg").use { BitmapFactory.decodeStream(it) }
        val result =
            try {
                TesseractEngine(test.targetContext).readExamPage(bitmap, 1)
            } finally {
                bitmap.recycle()
            }
        val actual =
            result.slots.map {
                "${it.examDate} ${it.examStart}-${it.examEnd} ${it.lectureStart}-${it.lectureEnd}"
            }
        val expected =
            assets.open("official-indirect.csv").bufferedReader().useLines { rows ->
                rows
                    .drop(1)
                    .map { it.split(",") }
                    .filter { it[1] == "ح+ث" }
                    .flatMap { (day, _, exam, lectures) ->
                        lectures.split(" ").map { "2026-12-$day $exam $it" }
                    }
                    .toList()
            }
        assertEquals("issues=${result.issues}", expected.sorted(), actual.sorted())
        assertTrue(result.slots.all { it.dayGroupNormalized.split(",").toSet() == setOf("ح", "ث") })
        assertTrue(result.issues.toString(), result.issues.isEmpty())
    }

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
