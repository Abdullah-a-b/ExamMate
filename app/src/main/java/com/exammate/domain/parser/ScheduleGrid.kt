package com.exammate.domain.parser

import com.exammate.domain.model.ExamSlot
import com.exammate.domain.model.TableType
import com.exammate.util.NormalizationUtils
import com.exammate.util.TimeUtils
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

/** Reads the same logical grid from ruled photographs and OCR-generated HTML. */
object ScheduleGrid {
    private val date = Regex("""(?:\d{4}/\d{1,2}/\d{1,2}|\d{1,2}/\d{1,2}/\d{4})""")
    private val time = Regex("""\b(?:[01]?\d|2[0-3]):[0-5]\d\b""")

    fun role(header: String): String? {
        val s =
            NormalizationUtils.normalizeCourseName(header)
                .replace("ئحان", "تحان")
                .replace("تخان", "تحان")
                .replace("ملدة", "مادة")
                .replace("اصم", "اسم")
        return when {
            "تاري" in s -> "date"
            "شعب" in s && "قم" in s -> "section"
            "رقم" in s && "ماد" in s -> "code"
            "اسم" in s && "ماد" in s -> "name"
            "محاضر" in s && "وقت" in s -> "lecture"
            "محاضر" in s && "يوم" in s -> "days"
            "وقت" in s && ("امتحان" in s || "اختبار" in s) -> "exam"
            else -> null
        }
    }

    private fun interval(value: String): List<String>? {
        val values =
            time
                .findAll(
                    NormalizationUtils.normalizeDigits(value)
                        .replace(Regex("""(\d{1,2}:\d{2})(?=\d{1,2}:)"""), "$1 ")
                )
                .map { it.value }
                .toList()
        if (values.size != 2) return null
        val minutes = values.map { NormalizationUtils.parseTimeToMinutes(it) ?: return null }
        return values.takeIf { minutes.first() < minutes.last() }
    }

    fun duration(text: String): Int? {
        val pair = interval(text) ?: return null
        return NormalizationUtils.parseTimeToMinutes(pair[1])!! -
            NormalizationUtils.parseTimeToMinutes(pair[0])!!
    }

    fun slot(row: Map<String, String>, page: Int): ExamSlot? {
        val rawDate = NormalizationUtils.normalizeDigits(row["date"].orEmpty()).replace('-', '/')
        val examDate = date.find(rawDate)?.value?.let(TimeUtils::parseArabicDate) ?: return null
        val exam = interval(row["exam"].orEmpty()) ?: return null
        val base =
            ExamSlot(
                timetablePage = page,
                examDate = examDate,
                examStart = exam[0],
                examEnd = exam[1],
            )
        if ("lecture" in row) {
            val lecture = interval(row["lecture"].orEmpty()) ?: return null
            val days = row["days"].orEmpty()
            val group = NormalizationUtils.parseDayGroup(days)
            if (group.size != 2) return null
            return base.copy(
                dayGroup = days,
                dayGroupNormalized = group.joinToString(","),
                lectureStart = lecture[0],
                lectureEnd = lecture[1],
            )
        }
        val code = NormalizationUtils.normalizeDigits(row["code"].orEmpty()).trim()
        val section = NormalizationUtils.normalizeDigits(row["section"].orEmpty()).trim()
        val name = row["name"].orEmpty()
        if (
            !code.matches(Regex("[0-9]{6,10}")) &&
                !(section.matches(Regex("[0-9]{1,3}")) && name.isNotBlank())
        )
            return null
        return base.copy(
            tableType = TableType.DIRECT,
            courseCode = code,
            courseName = name,
            sectionNumber = section,
        )
    }

    fun parseHtml(text: String, page: Int): List<ExamSlot> {
        val tables = Regex("""(?is)<table\b[^>]*>.*?</table>""").findAll(text)
        return tables
            .flatMap { match ->
                // Input is an isolated table fragment. Reject declarations before XML parsing.
                require("<!" !in match.value && "<?" !in match.value)
                val doc =
                    DocumentBuilderFactory.newInstance()
                        .newDocumentBuilder()
                        .parse(InputSource(StringReader(match.value.replace("&nbsp;", " "))))
                val rows = doc.getElementsByTagName("tr")
                val active = mutableMapOf<Int, Pair<Int, String>>()
                val roles = mutableMapOf<Int, String>()
                val slots = mutableListOf<ExamSlot>()
                for (r in 0 until rows.length) {
                    val cells = rows.item(r).childNodes
                    val grid =
                        active
                            .filterValues { it.first > r }
                            .mapValues { it.value.second }
                            .toMutableMap()
                    var col = 0
                    for (i in 0 until cells.length) {
                        val cell = cells.item(i) as? Element ?: continue
                        if (cell.tagName !in setOf("td", "th")) continue
                        while (col in grid) col++
                        val width = cell.getAttribute("colspan").ifBlank { "1" }.toInt()
                        val height = cell.getAttribute("rowspan").ifBlank { "1" }.toInt()
                        require(width in 1..64 && height in 1..4096)
                        repeat(width) {
                            require(col !in grid)
                            grid[col] = cell.textContent.trim()
                            active[col++] = r + height to cell.textContent.trim()
                        }
                    }
                    val headings = grid.mapNotNull { (c, v) -> role(v)?.let { c to it } }.toMap()
                    if (headings.isNotEmpty()) roles.putAll(headings)
                    else if (
                        roles.isNotEmpty() &&
                            grid.isNotEmpty() &&
                            grid.values.any { it.isNotBlank() }
                    ) {
                        val fields = roles.map { (c, role) -> role to grid[c].orEmpty() }.toMap()
                        slots +=
                            requireNotNull(slot(fields, page)) {
                                "تعذر استخراج الجدول في الصفحة $page، الصف ${r + 1}"
                            }
                    }
                }
                slots.asSequence()
            }
            .toList()
    }
}
