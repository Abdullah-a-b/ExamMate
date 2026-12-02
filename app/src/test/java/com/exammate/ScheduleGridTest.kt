package com.exammate

import com.exammate.domain.matcher.ExamMatcher
import com.exammate.domain.model.*
import com.exammate.domain.parser.ExamScheduleParser
import com.exammate.domain.parser.ScheduleGrid
import org.junit.Assert.*
import org.junit.Test

class ScheduleGridTest {
    private val direct =
        """<table><tr><th colspan="3">جدول</th></tr>
        <tr><th>رقم المادة</th><th>وقت الامتحان</th><th>تاريخ الامتحان</th></tr>
        <tr><td>٧٢١٣٤٥٠٠</td><td>09:00 - 10:00</td><td rowspan="2">09/12/2026</td></tr>
        <tr><td>12345678</td><td>12:00 - 13:00</td></tr></table>"""
    private val indirect =
        """<table><tr><th>وقت الامتحان</th><th>يوم المحاضرة</th>
        <th>تاريخ الامتحان</th><th>وقت المحاضرة</th></tr>
        <tr><td>12:40 - 13:40</td><td>السبت، الاثنين</td><td>2026/12/05</td><td>12:40 - 13:55</td></tr></table>"""

    private fun course(code: String) =
        Course(
            courseCodeRaw = code,
            courseCodeNormalized = code,
            courseName = "",
            days = "س ن",
            lectureStart = "12:40",
            deliveryMode = DeliveryMode.IN_PERSON,
            lectureEndCalculated = "13:55",
        )

    @Test
    fun mapsReorderedColumnsAndSpansAcrossMultipleTables() {
        val slots = ExamScheduleParser.parseExamPage(direct + indirect, 3)
        assertEquals(3, slots.size)
        assertEquals("2026-12-09", slots[1].examDate)
        assertEquals("12:00", slots[1].examStart)
        assertEquals("13:55", slots.last().lectureEnd)
        assertEquals(3, slots.last().timetablePage)
        val matched =
            ExamMatcher.matchAll(listOf(course("072134500"), course("072144800").copy(courseName = "مشروع بحث 2")), slots).single()
        assertEquals(MatchMethod.DIRECT_BY_CODE, matched.exam.matchMethod)
        assertEquals("072134500", matched.exam.courseCode)
    }

    @Test
    fun incompleteTimesAreExtractionErrors() {
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleGrid.parseHtml(direct.replace("09:00 - 10:00", "09:00 - 09:00"), 2)
        }
    }

    @Test
    fun exactLectureAndDayPairAreBothRequired() {
        val slots = ScheduleGrid.parseHtml(indirect, 1)
        val c = course("12345678")
        assertEquals(MatchStatus.MATCHED, ExamMatcher.matchAll(listOf(c), slots).single().status)
        for (other in listOf(c.copy(days = "ح ث"), c.copy(deliveryMode = DeliveryMode.BLENDED))) {
            assertEquals(
                MatchStatus.NOT_FOUND,
                ExamMatcher.matchAll(listOf(other), slots).single().status,
            )
        }
        assertEquals(
            MatchStatus.NEEDS_REVIEW,
            ExamMatcher.matchAll(listOf(c.copy(days = "")), slots).single().status,
        )
    }

    @Test
    fun sectionOnlyTableRequiresBothNameAndSection() {
        val slot =
            ScheduleGrid.slot(
                mapOf(
                    "date" to "09/12/2026",
                    "exam" to "08:30 - 09:20",
                    "name" to "التربية الوطنية",
                    "section" to "٢",
                ),
                2,
            )!!
        val c = course("12345678").copy(courseName = "التربية الوطنية")
        assertEquals(
            MatchStatus.NEEDS_REVIEW,
            ExamMatcher.matchAll(listOf(c), listOf(slot)).single().status,
        )
        assertEquals(
            MatchStatus.MATCHED,
            ExamMatcher.matchAll(listOf(c.copy(sectionNumber = "2")), listOf(slot)).single().status,
        )
    }

    @Test
    fun excludedActivitiesNeverAppearInTheExamList() {
        val activities =
            listOf("مشروع بحث (٢)", "مشروع التخرج ١", "التدريب الميداني", "خدمة المجتمع")
        val courses = activities.mapIndexed { i, name -> course("90000$i").copy(courseName = name) }
        assertTrue(ExamMatcher.matchAll(courses, emptyList()).isEmpty())
        assertFalse(com.exammate.domain.parser.CourseParser.isExcluded("مشروع 12"))
    }

    @Test
    fun readsRegistrationSectionByHeaderOnSyntheticRow() {
        fun word(text: String, x: Int, y: Int) =
            com.exammate.ocr.OcrWord(text, x, y, x + 20, y + 10)
        val words =
            listOf(
                word("الشعبة", 200, 10),
                word("وقت", 300, 10),
                word("أيام", 400, 10),
                word("اسم", 500, 10),
                word("نمط", 100, 10),
                word("090000001", 600, 80),
                word("تجريبية", 500, 80),
                word("س", 395, 80),
                word("ن", 415, 80),
                word("12:40", 300, 80),
                word("٢", 200, 80),
                word("وجاهي", 100, 80),
            )
        val page = com.exammate.ocr.OcrPageResult("", words, 700, 100)
        val c =
            com.exammate.domain.parser.CourseParser.parseFromOcrResult(page, 75, 50, emptyList(), 1)
                .single()
        assertEquals("2", c.sectionNumber)
        assertEquals("090000001", c.courseCodeNormalized)
        assertEquals("تجريبية", c.courseName)
        assertEquals("13:55", c.lectureEndCalculated)
    }

    @Test fun readsWrappedNamesAndReorderedDayColumnsWithoutMixingCodes() {
        fun w(t: String, x: Int, y: Int) = com.exammate.ocr.OcrWord(t,x,y,x+12,y+8)
        val words = listOf(w("اسم",300,10), w("يوم",100,10), w("وقت",200,10), w("نمط",400,10),
            w("090000001",500,50), w("مبادئ",320,50), w("التحليل",290,50), w("العددي",300,60),
            w("السبت/الاثنين",100,50), w("١٠:٠٠",200,50), w("وجاهى",400,50),
            w("090000002",500,90), w("نظم",320,90), w("المعلومات",290,90),
            w("ح،ث",100,90), w("١٣:٠٠",200,90), w("مدمح",400,90))
        val rows = com.exammate.domain.parser.CourseParser.parseFromOcrResult(
            com.exammate.ocr.OcrPageResult("", words, 600, 110))
        assertEquals(listOf("مبادئ التحليل العددي","نظم المعلومات"), rows.map { it.courseName })
        assertEquals(listOf("س ن","ح ث"), rows.map { it.days })
        assertEquals(listOf("11:15","13:50"), rows.map { it.lectureEndCalculated })
        assertEquals(listOf("090000001","090000002"), rows.map { it.courseCodeRaw })
    }

    @Test fun inheritsOnlyTheDateAndDaysCoveredByEachSpan() {
        val html = indirect.replace("<td>السبت، الاثنين</td>", "<td rowspan='2'>السبت، الاثنين</td>")
            .replace("<td>2026/12/05</td>", "<td rowspan='2'>2026/12/05</td>")
            .replace("</table>", "<tr><td>09:00 - 10:00</td><td>10:00 - 10:50</td></tr>" +
                "<tr><td>11:00 - 12:00</td><td>الأحد والثلاثاء</td><td>2026/12/06</td><td>11:00 - 11:50</td></tr></table>")
        val slots = ScheduleGrid.parseHtml(html,1)
        assertEquals(listOf("س,ن","س,ن","ح,ث"), slots.map { it.dayGroupNormalized })
        assertEquals(listOf("2026-12-05","2026-12-05","2026-12-06"), slots.map { it.examDate })
    }

    @Test fun officialNameRepairsDamagedRegistrationNameOnVerifiedCode() {
        val slots = ScheduleGrid.parseHtml(direct,1).map { it.copy(courseName="اسم رسمي") }
        val exam = ExamMatcher.matchAll(listOf(course("072134500").copy(courseName="؟؟")), slots).single().exam
        assertEquals("اسم رسمي", exam.courseName)
    }

    @Test fun reportsAllMissingRegistrationFieldsForObservedReviewCodes() {
        for (code in listOf("072142500","072143900","075035200")) {
            val result = ExamMatcher.matchAll(listOf(course(code).copy(days="",lectureStart="",
                deliveryMode=DeliveryMode.UNKNOWN)), ScheduleGrid.parseHtml(indirect,1)).single()
            assertEquals(MatchStatus.NEEDS_REVIEW, result.status)
            for (field in listOf("أيام","البداية","التدريس")) assertTrue(field in result.reason)
        }
    }
    @Test fun correctsDuplicatedLetterInPrintedWord() {
        assertEquals("الذكاء الاصطناعي", com.exammate.domain.parser.CourseParser.cleanPrintedName("الذكاء الاصططناعي"))
    }
    @Test fun correctsSpuriousQuoteInsideSoftwareTerm() {
        assertEquals("بناء البرمجيات وتوثيقها", com.exammate.domain.parser.CourseParser.cleanPrintedName("بناء ال«مجيات وتوثيقها"))
    }
    @Test fun correctsFirstWordOfDatabaseTitle() {
        assertEquals("أساسيات قواعد البيانات", com.exammate.domain.parser.CourseParser.cleanPrintedName("الساسيات قواعد البيانات"))
    }
}
