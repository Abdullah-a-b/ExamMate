package com.exammate.domain.parser

import com.exammate.domain.model.ExamSlot
import com.exammate.domain.model.TableType
import com.exammate.ocr.OcrPageResult
import com.exammate.ocr.OcrWord
import com.exammate.util.NormalizationUtils
import com.exammate.util.TimeUtils

/**
 * Parses exam schedule PDF pages into structured ExamSlot records.
 * Handles merged date/day-group cells separated by horizontal gray bars using bounding boxes.
 */
object ExamScheduleParser {

    private val codePattern = Regex("\\b[0-9٠-٩]{6,10}\\b")
    private val datePattern = Regex("\\d{1,4}[/\\-]\\d{1,2}[/\\-]\\d{2,4}")
    private val timePattern = Regex("\\d{1,2}:\\d{2}")

    fun parseExamPage(ocr: OcrPageResult, pageNumber: Int): List<ExamSlot> {
        if (ocr.tableRows.isNotEmpty()) return ocr.tableRows.mapIndexed { index, row ->
            requireNotNull(ScheduleGrid.slot(row, pageNumber)) {
                "تعذر استخراج التاريخ أو الفترة أو بيانات المادة في الصفحة $pageNumber، الصف ${index + 1}"
            }
        }
        if (ocr.words.isEmpty()) {
            return parseExamPage(ocr.fullText, pageNumber)
        }

        val bodyWords = ocr.words

        // Build vertical block bounds from detected gray separators (or fallback to full body)
        val sepYs = ocr.separatorYs.filter { it > 0 }.sorted()
        val bounds = mutableListOf<IntRange>()
        var prevY = 0
        for (sep in sepYs) {
            if (sep - prevY > 40) {
                bounds.add(prevY..sep)
            }
            prevY = sep
        }
        if (ocr.imageHeight - prevY > 40) {
            bounds.add(prevY..ocr.imageHeight)
        }
        if (bounds.isEmpty()) {
            bounds.add(0..ocr.imageHeight)
        }

        val allSlots = mutableListOf<ExamSlot>()
        for (blockRange in bounds) {
            val blockWords = bodyWords.filter { it.centerY in blockRange }
            if (blockWords.isEmpty()) continue
            allSlots.addAll(parseBlock(blockWords, ocr.imageWidth, pageNumber))
        }

        return allSlots
    }

    private fun parseBlock(
        blockWords: List<OcrWord>,
        imageWidth: Int,
        pageNumber: Int
    ): List<ExamSlot> {
        val slots = mutableListOf<ExamSlot>()

        // 1. Extract the block's exam date(s)
        val dateHits = blockWords.mapNotNull { word ->
            val norm = NormalizationUtils.normalizeDigits(word.text)
            val match = datePattern.find(norm) ?: return@mapNotNull null
            val parsed = TimeUtils.parseArabicDate(match.value) ?: return@mapNotNull null
            word.centerY to parsed
        }
        if (dateHits.isEmpty()) return emptyList()
        val primaryDate = dateHits.first().second

        // 2. Check if this block is DIRECT (has 6-10 digit course codes) or INDIRECT
        val codeWords = blockWords.filter { codePattern.matches(NormalizationUtils.normalizeDigits(it.text).trim()) }
        val isDirect = codeWords.isNotEmpty()

        // 3. Detect day group for INDIRECT blocks
        val blockTextNorm = NormalizationUtils.normalizeCourseName(blockWords.joinToString(" ") { it.text })
        val dayGroupPair = detectDayGroup(blockTextNorm)

        // 4. Cluster blockWords into horizontal rows by centerY
        val rows = clusterIntoRows(blockWords)

        if (isDirect) {
            for (row in rows) {
                val codeWord = row.firstOrNull {
                    codePattern.matches(NormalizationUtils.normalizeDigits(it.text).trim())
                } ?: continue

                val rowTimes = extractTimesFromRow(row.sortedBy { it.centerX })
                val examStart = rowTimes.getOrNull(0)?.second ?: ""
                val examEnd = rowTimes.getOrNull(1)?.second ?: ""

                val rowDate = row.firstNotNullOfOrNull { w ->
                    val norm = NormalizationUtils.normalizeDigits(w.text)
                    datePattern.find(norm)?.value?.let { TimeUtils.parseArabicDate(it) }
                } ?: closestDate(codeWord.centerY, dateHits) ?: primaryDate

                val nameWords = row
                    .filter {
                        it.centerX < codeWord.left &&
                            !timePattern.containsMatchIn(NormalizationUtils.normalizeDigits(it.text)) &&
                            !datePattern.containsMatchIn(NormalizationUtils.normalizeDigits(it.text))
                    }
                    .sortedByDescending { it.centerX }

                slots.add(
                    ExamSlot(
                        timetablePage = pageNumber,
                        examDate = rowDate,
                        examStart = examStart,
                        examEnd = examEnd,
                        tableType = TableType.DIRECT,
                        courseCode = NormalizationUtils.normalizeDigits(codeWord.text).trim(),
                        courseName = nameWords.joinToString(" ") { it.text }.trim()
                    )
                )
            }
        } else if (dayGroupPair != null) {
            val midX = imageWidth / 2
            for (row in rows) {
                val rowTimes = extractTimesFromRow(row)
                if (rowTimes.size < 2) continue

                val rightTimes = rowTimes.filter { it.first >= midX }.sortedBy { it.first }
                val leftTimes = rowTimes.filter { it.first < midX }.sortedBy { it.first }

                if (rightTimes.size >= 2 && leftTimes.size >= 2) {
                    val rowDate = closestDate(row.first().centerY, dateHits) ?: primaryDate
                    slots.add(
                        ExamSlot(
                            timetablePage = pageNumber,
                            dayGroup = dayGroupPair.first,
                            dayGroupNormalized = dayGroupPair.second,
                            lectureStart = rightTimes[0].second,
                            lectureEnd = rightTimes[1].second,
                            examDate = rowDate,
                            examStart = leftTimes[0].second,
                            examEnd = leftTimes[1].second,
                            tableType = TableType.INDIRECT
                        )
                    )
                }
            }
        }

        return slots
    }

    private fun extractTimesFromRow(row: List<OcrWord>): List<Pair<Int, String>> {
        val results = mutableListOf<Pair<Int, String>>()
        for (word in row.sortedBy { it.centerX }) {
            val norm = NormalizationUtils.normalizeDigits(word.text)
            for (m in timePattern.findAll(norm)) {
                results.add(word.centerX to m.value)
            }
        }
        return results
    }

    private fun clusterIntoRows(words: List<OcrWord>): List<List<OcrWord>> {
        if (words.isEmpty()) return emptyList()
        val sorted = words.sortedBy { it.centerY }
        val medianH = sorted.map { it.height }.sorted()[sorted.size / 2].coerceAtLeast(14)
        val threshold = (medianH * 0.9f).toInt().coerceAtLeast(16)

        val rows = mutableListOf<MutableList<OcrWord>>()
        var currentRow = mutableListOf(sorted[0])
        var currentY = sorted[0].centerY

        for (i in 1 until sorted.size) {
            val w = sorted[i]
            if (kotlin.math.abs(w.centerY - currentY) <= threshold) {
                currentRow.add(w)
                currentY = currentRow.map { it.centerY }.average().toInt()
            } else {
                rows.add(currentRow)
                currentRow = mutableListOf(w)
                currentY = w.centerY
            }
        }
        rows.add(currentRow)
        return rows
    }

    private fun closestDate(y: Int, dateHits: List<Pair<Int, String>>): String? {
        return dateHits.minByOrNull { kotlin.math.abs(it.first - y) }?.second
    }

    private fun detectDayGroup(normalizedBlockText: String): Pair<String, String>? {
        val hasSat = normalizedBlockText.contains("السبت") || normalizedBlockText.contains("سبت")
        val hasSun = normalizedBlockText.contains("الاحد") || normalizedBlockText.contains("احد")
        val hasMon = normalizedBlockText.contains("الاثنين") || normalizedBlockText.contains("اثنين")
        val hasTue = normalizedBlockText.contains("الثلاثاء") || normalizedBlockText.contains("ثلاثاء")
        val hasWed = normalizedBlockText.contains("الاربعاء") || normalizedBlockText.contains("اربعاء")
        val hasThu = normalizedBlockText.contains("الخميس") || normalizedBlockText.contains("خميس")

        return when {
            hasSat && hasMon -> "السبت ، الاثنين" to "س,ن"
            hasSun && hasTue -> "الأحد ، الثلاثاء" to "ح,ث"
            hasSat && hasWed -> "السبت ، الأربعاء" to "س,ر"
            hasMon && hasWed -> "الاثنين ، الأربعاء" to "ن,ر"
            hasSun && hasThu -> "الأحد ، الخميس" to "ح,خ"
            else -> null
        }
    }

    /**
     * Text-only fallback parser when bounding boxes are unavailable.
     */
    fun parseExamPage(ocrText: String, pageNumber: Int): List<ExamSlot> {
        if ("<table" in ocrText.lowercase()) return ScheduleGrid.parseHtml(ocrText, pageNumber)
        val lines = ocrText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val slots = mutableListOf<ExamSlot>()
        var currentDate = ""
        var currentDayGroup: Pair<String, String>? = null

        for (line in lines) {
            val normalized = NormalizationUtils.normalizeDigits(line)
            datePattern.find(normalized)?.value?.let { d ->
                TimeUtils.parseArabicDate(d)?.let { currentDate = it }
            }
            detectDayGroup(NormalizationUtils.normalizeCourseName(line))?.let {
                currentDayGroup = it
            }

            val codeMatch = codePattern.find(normalized)
            val times = timePattern.findAll(normalized).map { it.value }.toList()

            if (codeMatch != null && currentDate.isNotBlank()) {
                val name = Regex("[\\u0600-\\u06FF\\s()0-9]{4,}")
                    .findAll(line)
                    .map { it.value.trim() }
                    .filter { !codePattern.matches(NormalizationUtils.normalizeDigits(it)) }
                    .maxByOrNull { it.length } ?: ""
                slots.add(
                    ExamSlot(
                        timetablePage = pageNumber,
                        examDate = currentDate,
                        examStart = times.getOrNull(0) ?: "",
                        examEnd = times.getOrNull(1) ?: "",
                        tableType = TableType.DIRECT,
                        courseCode = codeMatch.value,
                        courseName = name
                    )
                )
            } else if (times.size >= 4 && currentDate.isNotBlank() && currentDayGroup != null) {
                slots.add(
                    ExamSlot(
                        timetablePage = pageNumber,
                        dayGroup = currentDayGroup!!.first,
                        dayGroupNormalized = currentDayGroup!!.second,
                        lectureStart = times[0],
                        lectureEnd = times[1],
                        examDate = currentDate,
                        examStart = times[2],
                        examEnd = times[3],
                        tableType = TableType.INDIRECT
                    )
                )
            }
        }
        return slots
    }
}
