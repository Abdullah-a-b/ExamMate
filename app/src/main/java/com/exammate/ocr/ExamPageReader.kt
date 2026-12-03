package com.exammate.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.exammate.domain.model.ExamSlot
import com.exammate.domain.parser.ExamScheduleParser

/** A digital page may contain separate photographs with a white gutter between them. */
data class PageExtraction(val slots: List<ExamSlot>, val issues: List<String>, val tables: Int)

fun TesseractEngine.readExamImage(context: Context, uri: Uri, number: Int): PageExtraction {
    val bitmap =
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: error("تعذر فتح صورة جدول الاختبارات رقم $number")
    return try {
        readExamPage(bitmap, number)
    } finally {
        bitmap.recycle()
    }
}

internal fun TesseractEngine.isUniversityCover(page: Bitmap): Boolean {
    val heading = com.exammate.util.NormalizationUtils.normalizeCourseName(recognizeText(page).getOrNull().orEmpty())
    return ("عمداء" in heading || "الزملاء" in heading || "تحية" in heading || "باحترام" in heading ||
            "احترام" in heading) && !Regex("""\d{1,2}:\d{2}""").containsMatchIn(heading)
}

fun TesseractEngine.readExamPage(page: Bitmap, number: Int, universityScan: Boolean = false): PageExtraction {
    if (universityScan && number == 1 && isUniversityCover(page)) return PageExtraction(emptyList(), emptyList(), 0)
    val bands = mutableListOf<IntRange>()
    var first = -1
    var last = -1
    val gap = maxOf(10, page.width / 50)
    val stride = maxOf(1, page.width / 100)
    for (y in 0 until page.height step 2) {
        var ink = 0
        for (x in 0 until page.width step stride) {
            val p = page.getPixel(x, y)
            if (minOf(p shr 16 and 255, p shr 8 and 255, p and 255) < 224) ink++
        }
        if (ink > 4) {
            if (first < 0) first = y
            last = y
        } else if (first >= 0 && y - last >= gap) {
            if (last - first > gap * 2) bands += first..last
            first = -1
        }
    }
    if (first >= 0 && last - first > gap * 2) bands += first..last
    val regions = if (universityScan) listOf(0 until page.height) else bands.ifEmpty { listOf(0 until page.height) }
    val issues = mutableListOf<String>()
    val slots =
        regions.flatMapIndexed { index, range ->
            val top = (range.first - 4).coerceAtLeast(0)
            val bottom = (range.last + 5).coerceAtMost(page.height)
            val photo = Bitmap.createBitmap(page, 0, top, page.width, bottom - top)
            try {
                val result = recognizeWithBoxes(photo, detectSeparators = true).getOrThrow()
                val location = "الصفحة $number، الجدول ${index+1}"
                if (result.tableRows.isEmpty()) {
                    issues += "$location: تعذرت قراءة بنية الجدول"
                    // Keep usable legacy OCR candidates for manual review.
                    ExamScheduleParser.parseExamPage(result, number).filter {
                        it.examDate.isNotBlank() &&
                            it.examStart.isNotBlank() &&
                            it.examEnd.isNotBlank()
                    }
                } else {
                    result.tableRows.mapIndexedNotNull { rowIndex, row ->
                        com.exammate.domain.parser.ScheduleGrid.slot(row, number).also {
                            if (it == null) issues += "$location، الصف ${rowIndex+1}"
                        }
                    }
                }
            } catch (e: Exception) {
                issues += "الصفحة $number، الجدول ${index+1}: ${e.localizedMessage}"
                emptyList()
            } finally {
                if (photo !== page) photo.recycle()
            }
        }
    return PageExtraction(slots, issues, regions.size)
}
