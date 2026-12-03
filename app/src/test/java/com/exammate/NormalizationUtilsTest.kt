package com.exammate

import com.exammate.util.NormalizationUtils
import org.junit.Assert.*
import org.junit.Test

class NormalizationUtilsTest {

    @Test
    fun `T03 normalizeCourseCode keeps leading zeros and converts Arabic digits`() {
        assertEquals("11610800", NormalizationUtils.normalizeCourseCode("11610800"))
        assertEquals("011610800", NormalizationUtils.normalizeCourseCode("011610800"))
        assertEquals("011610800", NormalizationUtils.normalizeCourseCode("٠١١٦١٠٨٠٠"))
        assertEquals("072134500", NormalizationUtils.normalizeCourseCode("072-1345-00"))
    }

    @Test
    fun `T04 in-person lecture 12_40 ends at 13_55`() {
        assertEquals("13:55", NormalizationUtils.calculateLectureEnd("12:40", 75))
    }

    @Test
    fun `T05 blended lecture 11_15 ends at 12_05`() {
        assertEquals("12:05", NormalizationUtils.calculateLectureEnd("11:15", 50))
    }

    @Test
    fun `normalizeDays and parseDayGroup match regardless of order`() {
        val courseDays = NormalizationUtils.normalizeDays("س ن")
        val slotDays = NormalizationUtils.parseDayGroup("السبت والاثنين")
        assertTrue(NormalizationUtils.daysMatch(courseDays, slotDays))

        val courseDays2 = NormalizationUtils.normalizeDays("ح ث")
        assertFalse(NormalizationUtils.daysMatch(courseDays2, slotDays))
    }
}
