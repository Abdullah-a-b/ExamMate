package com.exammate

import com.exammate.domain.matcher.ExamMatcher
import com.exammate.domain.model.*
import com.exammate.domain.parser.CourseParser
import org.junit.Assert.*
import org.junit.Test

class ExamMatcherTest {

    @Test
    fun `T06 direct matching by normalized course code`() {
        val courses = listOf(
            Course(
                id = 1,
                courseCodeRaw = "011610800",
                courseCodeNormalized = "11610800",
                courseName = "مهارات الاتصال والتواصل (اللغة الانجليزية 2)",
                days = "س ن",
                lectureStart = "09:45",
                deliveryMode = DeliveryMode.IN_PERSON,
                lectureEndCalculated = "11:00"
            )
        )
        val slots = listOf(
            ExamSlot(
                id = 10,
                timetablePage = 1,
                examDate = "2026-12-10",
                examStart = "09:00",
                examEnd = "10:30", // T11: 90 min, not hardcoded 60
                tableType = TableType.DIRECT,
                courseCode = "11610800",
                courseName = "اللغة الانجليزية 2"
            )
        )

        val results = ExamMatcher.matchAll(courses, slots)
        assertEquals(1, results.size)
        assertEquals(MatchStatus.MATCHED, results[0].status)
        assertEquals("2026-12-10", results[0].exam.examDate)
        assertEquals("09:00", results[0].exam.examStart)
        assertEquals("10:30", results[0].exam.examEnd)
    }

    @Test
    fun `T07 and T08 indirect matching distinguishes day groups with same start time`() {
        val courses = listOf(
            Course(
                id = 1,
                courseCodeRaw = "072142500",
                courseCodeNormalized = "72142500",
                courseName = "بناء البرمجيات و توثيقها",
                days = "ح ث",
                lectureStart = "12:40",
                deliveryMode = DeliveryMode.IN_PERSON,
                lectureEndCalculated = "13:55"
            ),
            Course(
                id = 2,
                courseCodeRaw = "075035200",
                courseCodeNormalized = "75035200",
                courseName = "علم البيانات و الذكاء الاصطناعي",
                days = "س ن",
                lectureStart = "12:40",
                deliveryMode = DeliveryMode.IN_PERSON,
                lectureEndCalculated = "13:55"
            )
        )
        val slots = listOf(
            ExamSlot(
                id = 1,
                timetablePage = 3,
                dayGroup = "الأحد والثلاثاء",
                dayGroupNormalized = "ح,ث",
                lectureStart = "12:40",
                lectureEnd = "13:55",
                examDate = "2026-12-14",
                examStart = "11:00",
                examEnd = "12:00",
                tableType = TableType.INDIRECT
            ),
            ExamSlot(
                id = 2,
                timetablePage = 3,
                dayGroup = "السبت والاثنين",
                dayGroupNormalized = "س,ن",
                lectureStart = "12:40",
                lectureEnd = "13:55",
                examDate = "2026-12-12",
                examStart = "13:00",
                examEnd = "14:00",
                tableType = TableType.INDIRECT
            )
        )

        val results = ExamMatcher.matchAll(courses, slots)
        assertEquals(2, results.size)
        // Sorted chronologically: 12-12 first (075035200), then 12-14 (072142500)
        assertEquals("075035200", results[0].exam.courseCode)
        assertEquals("2026-12-12", results[0].exam.examDate)
        assertEquals("072142500", results[1].exam.courseCode)
        assertEquals("2026-12-14", results[1].exam.examDate)
    }

    @Test
    fun `T09 excluded subjects are marked EXCLUDED without over-excluding`() {
        assertTrue(CourseParser.isExcluded("مشروع بحث ( 1 )"))
        assertTrue(CourseParser.isExcluded("مشروع 1"))
        assertTrue(CourseParser.isExcluded("مشروع 2"))
        assertTrue(CourseParser.isExcluded("تدريب عملي"))
        assertTrue(CourseParser.isExcluded("عمل تطوعي في خدمة المجتمع"))
        assertFalse(CourseParser.isExcluded("إدارة مشاريع البرمجيات"))
    }

    @Test
    fun `T10 unknown delivery mode or multiple candidates triggers NEEDS_REVIEW`() {
        val courses = listOf(
            Course(
                id = 1,
                courseCodeRaw = "072143900",
                courseCodeNormalized = "72143900",
                courseName = "موضوعات خاصة في هندسة البرمجيات",
                days = "ح ث",
                lectureStart = "14:15",
                deliveryMode = DeliveryMode.UNKNOWN,
                lectureEndCalculated = ""
            )
        )
        val slots = listOf(
            ExamSlot(
                id = 1,
                timetablePage = 4,
                dayGroup = "الأحد والثلاثاء",
                dayGroupNormalized = "ح,ث",
                lectureStart = "14:15",
                lectureEnd = "15:05",
                examDate = "2026-12-15",
                examStart = "10:00",
                examEnd = "11:00",
                tableType = TableType.INDIRECT
            )
        )

        val results = ExamMatcher.matchAll(courses, slots)
        assertEquals(1, results.size)
        assertEquals(MatchStatus.NEEDS_REVIEW, results[0].status)
    }

    @Test
    fun `T12 duplicate course rows in registration do not create duplicate exams`() {
        val courses = listOf(
            Course(
                id = 1,
                courseCodeRaw = "072134500",
                courseCodeNormalized = "72134500",
                courseName = "تكنولوجيا الحوسبة النقالة",
                days = "س ن",
                lectureStart = "11:15",
                deliveryMode = DeliveryMode.BLENDED,
                lectureEndCalculated = "12:05",
                creditHours = 3
            ),
            Course(
                id = 2,
                courseCodeRaw = "072134500",
                courseCodeNormalized = "72134500",
                courseName = "تكنولوجيا الحوسبة النقالة",
                days = "س",
                lectureStart = "22:10",
                deliveryMode = DeliveryMode.BLENDED,
                lectureEndCalculated = "23:00",
                creditHours = 0
            )
        )
        val slots = listOf(
            ExamSlot(
                id = 1,
                timetablePage = 2,
                dayGroup = "السبت والاثنين",
                dayGroupNormalized = "س,ن",
                lectureStart = "11:15",
                lectureEnd = "12:05",
                examDate = "2026-12-13",
                examStart = "12:00",
                examEnd = "13:00",
                tableType = TableType.INDIRECT
            )
        )

        val results = ExamMatcher.matchAll(courses, slots)
        assertEquals(1, results.size)
        assertEquals(MatchStatus.MATCHED, results[0].status)
        assertEquals("2026-12-13", results[0].exam.examDate)
    }
}
