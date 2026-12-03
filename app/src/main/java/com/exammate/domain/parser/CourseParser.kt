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
        "مشروع بحث (1)", "مشروع البحث", "مشروع البحث 1", "مشروع البحث 2",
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
        if (ocr.tableRows.isNotEmpty()) return parseCourseRows(ocr.tableRows, inPersonDuration, blendedDuration, customExclusions, sourceImageId)
        if (ocr.words.isEmpty()) {
            val fallbackRows = parseFromOcrLines(ocr.fullText.lines())
            return parseCourseRows(fallbackRows, inPersonDuration, blendedDuration, customExclusions, sourceImageId)
        }

        val codes = ocr.words.filter { codeToken.matches(clean(it.text)) }.sortedBy { it.centerY }
        if (codes.isEmpty()) return parseCourseRows(parseFromOcrLines(ocr.fullText.lines()),
            inPersonDuration, blendedDuration, customExclusions, sourceImageId)

        val first = codes.first()
        val pitch = codes.zipWithNext { a, b -> b.centerY - a.centerY }.filter { it > first.height }
            .sorted().let { it.getOrNull(it.size / 2) } ?: first.height * 4
        val headings = ocr.words.filter { it.bottom <= first.top && it.centerY >= first.centerY - pitch * 2 }
        val columns = headings.mapNotNull { word ->
            val field = when {
                Regex("اسم|اصم|إسم").containsMatchIn(clean(word.text)) -> "courseName"
                Regex("ايام|يوم|اليوم").containsMatchIn(clean(word.text)) -> "days"
                Regex("وقت|توقيت|بداي|من$").containsMatchIn(clean(word.text)) -> "lectureStart"
                Regex("نمط|نوع|تدريس").containsMatchIn(clean(word.text)) -> "deliveryMode"
                Regex("شعب").containsMatchIn(clean(word.text)) -> "section"
                Regex("مدرس|محاضر$|قاع|ساعات|قسم|مبنى|كلية|نهاي|الى$").containsMatchIn(clean(word.text)) -> "other${word.centerX}"
                else -> null
            }
            field?.let { it to word.centerX }
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.average().toInt() } +
            ("courseCode" to first.centerX)
        val rows = codes.mapIndexed { i, code ->
            val top = codes.getOrNull(i-1)?.let { (it.centerY + code.centerY)/2 } ?: code.centerY - pitch/2
            val bottom = codes.getOrNull(i+1)?.let { (it.centerY + code.centerY)/2 } ?: code.centerY + pitch/2
            val words = ocr.words.filter { it.centerY in top until bottom && it !in headings && it != code }
            fun readingOrder(tokens: List<OcrWord>): String {
                val lines = mutableListOf<MutableList<OcrWord>>()
                for (w in tokens.sortedBy { it.centerY }) {
                    val line = lines.lastOrNull()
                    if (line == null || w.centerY - line.first().centerY > maxOf(1, w.height/2))
                        lines.add(mutableListOf(w)) else line.add(w)
                }
                return lines.joinToString(" ") { line -> line.sortedByDescending { it.centerX }.joinToString(" ") { it.text } }
            }
            fun cell(key: String) = words.filter { w ->
                columns.minByOrNull { kotlin.math.abs(it.value - w.centerX) }?.key == key
            }
            val all = readingOrder(words)
            val nameWords = if ("courseName" in columns) cell("courseName") else words.filter {
                it.centerX < code.left && it.centerX > ocr.imageWidth * 0.52 &&
                    NormalizationUtils.detectDeliveryMode(it.text) == "UNKNOWN" &&
                    NormalizationUtils.normalizeDays(it.text).isEmpty() && !clock.containsMatchIn(clean(it.text))
            }
            val dayText = if ("days" in columns) readingOrder(cell("days")) else all
            val timeText = if ("lectureStart" in columns) readingOrder(cell("lectureStart")) else all
            mapOf("courseCode" to clean(code.text), "courseName" to readingOrder(nameWords),
                "days" to NormalizationUtils.parseDayGroup(dayText).joinToString(" "),
                "lectureStart" to startTime(timeText),
                "deliveryMode" to (if ("deliveryMode" in columns) readingOrder(cell("deliveryMode")) else all),
                "section" to cell("section").singleOrNull()?.text.orEmpty())
        }
        return parseCourseRows(rows, inPersonDuration, blendedDuration, customExclusions, sourceImageId)
    }

    // Known OCR glyph confusions in academic vocabulary. Match whole words only.
    private val printedWords = mapOf(
        "الإرمجيات" to "البرمجيات", "الارمجيات" to "البرمجيات",
        "الإرمهجيات" to "البرمجيات", "الإرمحيات" to "البرمجيات",
        "الاصططناعي" to "الاصطناعي", "اصططناعي" to "اصطناعي",
        "والاصططناعي" to "والاصطناعي",
        "ادالاة" to "إدارة", "الإبرهجيات" to "البرمجيات", "الدمجيات" to "البرمجيات",
        "الورمجيات" to "البرمجيات", "تونيفها" to "توثيقها", "واحقات" to "واجهات", "اساحسات" to "أساسيات", "اساسبات" to "أساسيات",
        "هواعد" to "قواعد", "الإرمجة" to "البرمجة", "توتيقها" to "توثيقها", "توتيق" to "توثيق",
        "ادارة" to "إدارة", "اساسيات" to "أساسيات", "الساسيات" to "أساسيات",
        "الانجليزية" to "الإنجليزية", "الانجليزيه" to "الإنجليزية",
        "النقائنة" to "النقالة", "النقائة" to "النقالة"
    )
    internal fun cleanPrintedName(text: String): String =
        text.trim().replace(Regex("""(?<![ء-ي])ال[«»]+مجيات(?![ء-ي])"""), "البرمجيات")
            .let { title -> Regex("[ء-ي]+").replace(title) { printedWords[it.value] ?: it.value } }
            .replace(Regex("""(?<![ء-ي])و +(?=[ء-ي])"""), "و")

    internal fun completeRepeatedNames(rows: List<Course>): List<Course> {
        val byCode = rows.groupBy { it.courseCodeNormalized }
        return rows.map { row ->
            val short = row.courseName
            val longer = byCode[row.courseCodeNormalized].orEmpty().map { it.courseName }.distinct()
                .filter { it.endsWith(" $short") }
            if (row.courseCodeNormalized.isNotBlank() && longer.size == 1)
                row.copy(courseName = longer.single()) else row
        }
    }

    fun parseCourseRows(
        rows: List<Map<String, String>>,
        inPersonDuration: Int = 75,
        blendedDuration: Int = 50,
        customExclusions: List<String> = emptyList(),
        sourceImageId: Long = 0
    ): List<Course> {
        val creditedCodes = rows.filter { (it["creditHours"]?.toIntOrNull() ?: 0) > 0 }
            .mapNotNull { it["courseCode"] }.toSet()
        return completeRepeatedNames(rows.mapNotNull { row ->
            if (row["courseCode"] in creditedCodes && row["creditHours"]?.toIntOrNull()==0) return@mapNotNull null
            try {
                val codeRaw = row["courseCode"]?.trim() ?: ""
                val name = cleanPrintedName(row["courseName"].orEmpty())
                val days = row["days"]?.trim() ?: ""
                val startTime = row["lectureStart"]?.trim() ?: ""
                val modeStr = row["deliveryMode"]?.trim() ?: ""
                val section = NormalizationUtils.normalizeDigits(row["section"].orEmpty()).trim()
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
        })
    }

    private fun clean(text: String) = NormalizationUtils.normalizeCourseName(text)
        .replace(Regex("[\\p{Cf}|]"), "").trim()

    private val codeToken = Regex("""[0-9]{6,10}""")
    private val clock = Regex("""(?<!\d)(?:[01]?\d|2[0-3])\s*[:.،]\s*[0-5]\d(?:\s*(?:[صم](?![ء-ي])|[AP]M))?(?!\d)""", RegexOption.IGNORE_CASE)

    private fun startTime(text: String): String {
        val minutes = clock.findAll(clean(text)).mapNotNull {
            NormalizationUtils.parseTimeToMinutes(it.value.replace(" ", ""))
        }.distinct().toList()
        return if (minutes.size in 1..2) NormalizationUtils.minutesToTimeString(minutes.min()) else ""
    }

    fun parseFromOcrLines(lines: List<String>): List<Map<String, String>> = lines.mapNotNull { line ->
        val text = clean(line)
        val code = Regex("""(?<!\d)\d{6,10}(?!\d)""").findAll(text).singleOrNull() ?: return@mapNotNull null
        val rest = clock.replace(text.removeRange(code.range), " ")
        val name = rest.split(Regex("""\s+""")).filter { token ->
            NormalizationUtils.parseDayGroup(token).isEmpty() &&
                NormalizationUtils.detectDeliveryMode(token) == "UNKNOWN" &&
                token.any(Char::isLetterOrDigit)
        }.joinToString(" ")
        mapOf("courseCode" to code.value, "courseName" to name, "lectureStart" to startTime(text),
            "days" to NormalizationUtils.parseDayGroup(rest).joinToString(" "), "deliveryMode" to rest)
    }
}
