package com.exammate.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object TimeUtils {
    fun displayInterval(start: String, end: String): String =
        "\u2066" + listOf(start, end).filter { it.isNotBlank() }.joinToString(" - ") + "\u2069"


    private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    private fun displayFormat() = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false }

    private val arabicDayNames = mapOf(
        Calendar.SUNDAY to "الأحد",
        Calendar.MONDAY to "الاثنين",
        Calendar.TUESDAY to "الثلاثاء",
        Calendar.WEDNESDAY to "الأربعاء",
        Calendar.THURSDAY to "الخميس",
        Calendar.FRIDAY to "الجمعة",
        Calendar.SATURDAY to "السبت"
    )

    fun getDayNameFromDate(dateStr: String): String {
        if (dateStr.isBlank()) return ""
        return try {
            val date = isoFormat().parse(dateStr) ?: return ""
            val cal = Calendar.getInstance()
            cal.time = date
            arabicDayNames[cal.get(Calendar.DAY_OF_WEEK)] ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    fun formatDateForDisplay(dateStr: String): String {
        if (dateStr.isBlank()) return ""
        return try {
            val date = isoFormat().parse(dateStr) ?: return dateStr
            displayFormat().format(date)
        } catch (_: Exception) {
            dateStr
        }
    }

    fun isValidDate(dateStr: String): Boolean {
        return try {
            isoFormat().parse(dateStr)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun parseArabicDate(dateStr: String): String? {
        val normalized = NormalizationUtils.normalizeDigits(dateStr.trim())
        val patterns = listOf(
            "dd/MM/yyyy",
            "d/M/yyyy",
            "yyyy/MM/dd",
            "dd-MM-yyyy",
            "d-M-yyyy",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = fmt.parse(normalized)
                if (date != null) return isoFormat().format(date)
            } catch (_: Exception) {
            }
        }
        return null
    }
}
