package com.exammate.domain.parser

import com.exammate.domain.model.Course
import com.exammate.domain.model.DeliveryMode
import com.exammate.ocr.OcrPageResult
import com.exammate.ocr.OcrWord
import com.exammate.util.NormalizationUtils

/**
 * Parses OCR text and bounding boxes from student's course registration image(s).
 */
object CourseParser {

    val defaultExcludedSubjects = listOf(
        "مشروع 1",
        "مشروع 2",
        "مشروع بحث (1)",
        "مشروع بحث 1", "مشروع بحث 2", "مشروع تخرج 1", "مشروع تخرج 2",
        "مشروع التخرج 1", "مشروع التخرج 2", "تدريب", "التدريب", "خدمة المجتمع",
        "تدريب عملي",
        "عمل تطوعي في خدمة المجتمع"
    )

    private fun normalizeForExclusion(text: String): String {
        return NormalizationUtils.normalizeCourseName(text)
            .replace("(", " ")
            .replace(")", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Checks if a course name matches any excluded activity.
     * Avoids broad partial matches on "مشروع" alone.
     */
    fun isExcluded(courseName: String, customExclusions: List<String> = emptyList()): Boolean {
        val normalizedCourse = normalizeForExclusion(courseName)
        if (normalizedCourse.isBlank()) return false
        val words = " $normalizedCourse "
        return defaultExcludedSubjects.any { words.contains(" ${normalizeForExclusion(it)} ") } ||
            customExclusions.map(::normalizeForExclusion).any { it.isNotBlank() && normalizedCourse.contains(it) }

    }

    fun parseFromOcrResult(
        ocr: OcrPageResult,
        inPersonDuration: Int = 75,
        blendedDuration: Int = 50,
        customExclusions: List<String> = emptyList(),
        sourceImageId: Long = 0
    ): List<Course> {
        if (ocr.words.isEmpty()) {
            val fallbackRows = parseFromOcrLines(ocr.fullText.lines())
            return parseCourseRows(fallbackRows, inPersonDuration, blendedDuration, customExclusions, sourceImageId)
        }

        val codePattern = Regex("^[0-9٠-٩]{6,10}$")
        val timePattern = Regex("\\d{1,2}:\\d{2}")
        val dayTokens = setOf("س", "ن", "ح", "ث", "ر", "خ")

        // 1. Find all course code anchors sorted top-to-bottom
        val codeWords = ocr.words
            .filter { codePattern.matches(NormalizationUtils.normalizeDigits(it.text).trim()) }
            .sortedBy { it.centerY }

        if (codeWords.isEmpty()) {
            val fallbackRows = parseFromOcrLines(ocr.fullText.lines())
            return parseCourseRows(fallbackRows, inPersonDuration, blendedDuration, customExclusions, sourceImageId)
        }

        val rows = mutableListOf<Map<String, String>>()
        val w = ocr.imageWidth.coerceAtLeast(1)

        val firstCode = codeWords.first()
        val headerWords = ocr.words.filter { it.bottom <= firstCode.top }
        val fields = mapOf(
            "section" to Regex("شعب"), "courseName" to Regex("اسم"),
            "days" to Regex("ايام|يوم"), "lectureStart" to Regex("وقت|توقيت|بداي"),
            "deliveryMode" to Regex("نمط|نوع التدريس")
        )
        val headers = fields.mapNotNull { (key, label) ->
            headerWords.lastOrNull { label.containsMatchIn(NormalizationUtils.normalizeCourseName(it.text)) }
                ?.let { key to it.centerX }
        }.toMap()
        for (i in codeWords.indices) {
            val codeWord = codeWords[i]
            val prevY = if (i > 0) codeWords[i - 1].centerY else Int.MIN_VALUE
            val nextY = if (i < codeWords.lastIndex) codeWords[i + 1].centerY else Int.MAX_VALUE

            val topBound = if (prevY == Int.MIN_VALUE) codeWord.centerY - 120 else (prevY + codeWord.centerY) / 2
            val bottomBound = if (nextY == Int.MAX_VALUE) codeWord.centerY + 120 else (codeWord.centerY + nextY) / 2

            val rowWords = ocr.words
                .filter { it.centerY in topBound..bottomBound && (i > 0 || headers.isEmpty() || it !in headerWords) }
                .sortedBy { it.centerX }

            val rowMap = mutableMapOf<String, String>()
            rowMap["courseCode"] = NormalizationUtils.normalizeDigits(codeWord.text).trim()

            // Time token
            val timeWord = rowWords.firstNotNullOfOrNull { word ->
                val norm = NormalizationUtils.normalizeDigits(word.text)
                timePattern.find(norm)?.value
            }
            if (timeWord != null) {
                rowMap["lectureStart"] = timeWord
            }

            // Delivery mode (tolerate minor Arabic OCR glyph noise)
            val rowJoined = rowWords.joinToString(" ") { it.text }
            when {
                rowJoined.contains("وجاه") -> rowMap["deliveryMode"] = "وجاهي"
                rowJoined.contains("مدمج") || rowJoined.contains("مدمح") -> rowMap["deliveryMode"] = "مدمج"
            }

            // Days: standalone day letters in the middle-left portion (avoiding course name on the right)
            val daysFound = rowWords
                .filter { it.centerX < w * 0.55f }
                .map { NormalizationUtils.normalizeCourseName(it.text) }
                .filter { it in dayTokens }
            if (daysFound.isNotEmpty()) {
                // Reverse X-order because Arabic reads right-to-left
                rowMap["days"] = daysFound.reversed().joinToString(" ")
            }

            // Course name: Arabic words in the course name region (right half, left of the code column)
            val nameWords = rowWords
                .filter { word ->
                    word.centerX in (w * 0.52f).toInt()..(codeWord.left + 10) &&
                        !codePattern.matches(NormalizationUtils.normalizeDigits(word.text)) &&
                        !word.text.contains("وجاه") &&
                        !word.text.contains("مدمج") &&
                        !word.text.contains("مدمح")
                }
                .sortedByDescending { it.centerX } // Right-to-left order

            if (nameWords.isNotEmpty()) {
                rowMap["courseName"] = nameWords.joinToString(" ") { it.text }.trim()
            }

            // Assign only unambiguous values under printed registration headings.
            for ((field, x) in headers) {
                val distance = (headers.values + codeWord.centerX).filter { it != x }
                    .minOfOrNull { kotlin.math.abs(it-x) } ?: continue
                val words = rowWords.filter { kotlin.math.abs(it.centerX-x) <= distance/2 }
                val value = words.sortedByDescending { it.centerX }.joinToString(" ") { it.text }
                when (field) {
                    "section" -> words.map { NormalizationUtils.normalizeDigits(it.text) }
                        .singleOrNull { it.matches(Regex("[0-9]{1,3}")) }?.let { rowMap[field] = it }
                    "days" -> NormalizationUtils.normalizeDays(value).takeIf { it.isNotEmpty() }
                        ?.let { rowMap[field] = it.joinToString(" ") }
                    "lectureStart" -> timePattern.find(NormalizationUtils.normalizeDigits(value))
                        ?.let { rowMap[field] = it.value }
                    "deliveryMode" -> if (NormalizationUtils.detectDeliveryMode(value) != "UNKNOWN") rowMap[field] = value
                    "courseName" -> if (value.any { it in 'ا'..'ي' } && headers.size >= 3) rowMap[field] = value
                }
            }
            rows.add(rowMap)
        }

        return parseCourseRows(rows, inPersonDuration, blendedDuration, customExclusions, sourceImageId)
    }

    fun parseCourseRows(
        rows: List<Map<String, String>>,
        inPersonDuration: Int = 75,
        blendedDuration: Int = 50,
        customExclusions: List<String> = emptyList(),
        sourceImageId: Long = 0
    ): List<Course> {
        return rows.mapNotNull { row ->
            try {
                val codeRaw = row["courseCode"]?.trim() ?: ""
                val name = row["courseName"]?.trim() ?: ""
                val days = row["days"]?.trim() ?: ""
                val startTime = row["lectureStart"]?.trim() ?: ""
                val modeStr = row["deliveryMode"]?.trim() ?: ""
                val section = row["section"]?.trim() ?: ""
                val creditHours = row["creditHours"]?.trim()?.toIntOrNull() ?: 0
                val instructor = row["instructor"]?.trim() ?: ""
                val department = row["department"]?.trim() ?: ""

                if (name.isBlank() && codeRaw.isBlank()) return@mapNotNull null

                val mode = when (NormalizationUtils.detectDeliveryMode(modeStr)) {
                    "IN_PERSON" -> DeliveryMode.IN_PERSON
                    "BLENDED" -> DeliveryMode.BLENDED
                    else -> DeliveryMode.UNKNOWN
                }

                val duration = when (mode) {
                    DeliveryMode.IN_PERSON -> inPersonDuration
                    DeliveryMode.BLENDED -> blendedDuration
                    DeliveryMode.UNKNOWN -> 0
                }

                val normalizedStart = NormalizationUtils.normalizeDigits(startTime)
                val lectureEnd = if (duration > 0 && normalizedStart.isNotBlank()) {
                    NormalizationUtils.calculateLectureEnd(normalizedStart, duration) ?: ""
                } else ""

                Course(
                    courseCodeRaw = codeRaw,
                    courseCodeNormalized = NormalizationUtils.normalizeCourseCode(codeRaw),
                    courseName = name.ifBlank { "مادة ($codeRaw)" },
                    days = days,
                    lectureStart = normalizedStart,
                    deliveryMode = mode,
                    lectureEndCalculated = lectureEnd,
                    sectionNumber = section,
                    creditHours = creditHours,
                    instructor = instructor,
                    department = department,
                    excluded = isExcluded(name, customExclusions),
                    sourceImageId = sourceImageId
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun parseFromOcrLines(lines: List<String>): List<Map<String, String>> {
        val rows = mutableListOf<Map<String, String>>()
        val codePattern = Regex("[0-9٠-٩]{6,10}")
        val timePattern = Regex("\\d{1,2}:\\d{2}")
        val dayPatterns = listOf("س ن", "ح ث", "س ر", "ن ر", "ح خ", "س", "ن", "ح", "ث", "ر", "خ")

        for (line in lines) {
            val normalized = NormalizationUtils.normalizeDigits(line)
            val codeMatch = codePattern.find(normalized) ?: continue

            val row = mutableMapOf<String, String>()
            row["courseCode"] = codeMatch.value

            timePattern.find(normalized)?.let {
                row["lectureStart"] = it.value
            }

            when {
                line.contains("وجاه") -> row["deliveryMode"] = "وجاهي"
                line.contains("مدمج") || line.contains("مدمح") -> row["deliveryMode"] = "مدمج"
            }

            for (dp in dayPatterns) {
                if (Regex("(^|\\s)$dp(\\s|$)").containsMatchIn(line)) {
                    row["days"] = dp
                    break
                }
            }

            val nameMatches = Regex("[\\u0600-\\u06FF0-9()\\s]{3,}").findAll(line).toList()
            val bestName = nameMatches
                .map { it.value.trim() }
                .filter {
                    it.length > 3 &&
                        !it.contains("وجاه") &&
                        !it.contains("مدمج") &&
                        !codePattern.matches(NormalizationUtils.normalizeDigits(it))
                }
                .maxByOrNull { it.length }

            if (bestName != null) {
                row["courseName"] = bestName
            }

            rows.add(row)
        }
        return rows
    }
}
