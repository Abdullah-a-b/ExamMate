package com.exammate.util

object NormalizationUtils {

    private val arabicIndicDigits = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9'
    )

    private val extendedArabicDigits = mapOf(
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9'
    )

    /**
     * Convert all Arabic/Hindi digit forms to Western 0-9.
     */
    fun normalizeDigits(input: String): String {
        return input.map { ch ->
            arabicIndicDigits[ch] ?: extendedArabicDigits[ch] ?: ch
        }.joinToString("")
    }

    /**
     * Normalize a course code for comparison:
     * - Convert Arabic/Hindi digits to Western 0-9
     * - Remove spaces, dashes, and non-digit characters
     * - Preserve leading zeros in identifiers
     */
    fun normalizeCourseCode(raw: String): String {
        val westernDigits = normalizeDigits(raw)
        val digitsOnly = westernDigits.filter { it.isDigit() }
        return digitsOnly
    }

    /**
     * Normalize Arabic/English course name for safe comparison:
     * - Normalize digits
     * - Remove diacritics (tashkeel) and tatweel
     * - Normalize Alef variants (أ/إ/آ -> ا)
     * - Collapse whitespace
     */
    fun normalizeCourseName(name: String): String {
        return normalizeDigits(name)
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Parse time string in various formats to minutes since midnight.
     * Supports: "11:15", "١١:١٥", "11:15 ص", "11:15 م", "11:15 AM", "01:30 PM"
     */
    fun parseTimeToMinutes(timeStr: String): Int? {
        val normalized = normalizeDigits(timeStr.trim())
        val isPm = normalized.contains("م") || normalized.contains("PM", ignoreCase = true)
        val isAm = normalized.contains("ص") || normalized.contains("AM", ignoreCase = true)

        val cleanTime = normalized
            .replace("ص", "")
            .replace("م", "")
            .replace("AM", "", ignoreCase = true)
            .replace("PM", "", ignoreCase = true)
            .trim()

        val match = Regex("(\\d{1,2})[:.،](\\d{2})").find(cleanTime) ?: return null
        val hours = match.groupValues[1].toIntOrNull() ?: return null
        val minutes = match.groupValues[2].toIntOrNull() ?: return null
        if (hours !in 0..23 || minutes !in 0..59) return null

        var adjustedHours = hours
        if (isPm && hours in 1..11) {
            adjustedHours += 12
        } else if (isAm && hours == 12) {
            adjustedHours = 0
        }

        return adjustedHours * 60 + minutes
    }

    /**
     * Convert minutes since midnight to HH:mm format.
     */
    fun minutesToTimeString(minutes: Int): String {
        val clamped = ((minutes % (24 * 60)) + (24 * 60)) % (24 * 60)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(java.util.Locale.US, "%02d:%02d", h, m)
    }

    /**
     * Calculate lecture end time based on start time and duration in minutes.
     */
    fun calculateLectureEnd(startTime: String, durationMinutes: Int): String? {
        if (durationMinutes <= 0) return null
        val startMinutes = parseTimeToMinutes(startTime) ?: return null
        return minutesToTimeString(startMinutes + durationMinutes)
    }

    /**
     * Normalize day names/abbreviations to standard single-letter codes:
     * س (Saturday), ح (Sunday), ن (Monday), ث (Tuesday), ر (Wednesday), خ (Thursday), ج (Friday)
     */
    fun normalizeDays(daysStr: String): List<String> {
        val dayMap = mapOf(
            "ح" to "ح", "حد" to "ح", "احد" to "ح", "الاحد" to "ح",
            "ن" to "ن", "اثنين" to "ن", "الاثنين" to "ن",
            "ث" to "ث", "ثلاثاء" to "ث", "الثلاثاء" to "ث",
            "ر" to "ر", "اربعاء" to "ر", "الاربعاء" to "ر",
            "خ" to "خ", "خميس" to "خ", "الخميس" to "خ",
            "س" to "س", "سبت" to "س", "السبت" to "س",
            "ج" to "ج", "جمعة" to "ج", "الجمعة" to "ج"
        )

        val cleaned = normalizeCourseName(daysStr)
            .replace("+", " ")
            .replace("-", " ")
            .replace("،", " ")
            .replace(",", " ")
            .replace("/", " ")

        return cleaned.split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { token ->
                dayMap[token] ?: if (token.startsWith("و") && token.length > 1) {
                    dayMap[token.substring(1)]
                } else null
            }
            .distinct()
    }

    /**
     * Parse day group strings from exam schedule, e.g. "السبت والاثنين" -> ["س", "ن"].
     */
    fun parseDayGroup(dayGroupStr: String): List<String> {
        val cleaned = normalizeCourseName(dayGroupStr)
            .replace(Regex("\\s+و\\s+"), " ")
            .replace(Regex("\\s+و(?=ال)"), " ")
        // Resolve common dotted-letter substitutions only inside complete weekday names.
        val weekdays = listOf("السبت","الاحد","الاثنين","الثلاثاء","الاربعاء","الخميس","الجمعه")
        fun outline(word: String) = word.replace('ذ','د').replace('ث','ت')
        val tokens = cleaned.replace(Regex("(?<=.)وال"), " وال").split(Regex("[^ء-ي]+")).map { token ->
            val bare = token.removePrefix("و")
            weekdays.singleOrNull { outline(it) == outline(bare) }
                ?: weekdays.singleOrNull { day ->
                    // A noisy printed weekday may contain one misread letter.
                    bare.length >= 5 && day.length == bare.length &&
                        outline(day).zip(outline(bare)).count { (a,b) -> a != b } == 1
                } ?: if (bare in setOf("سن", "نس", "حث", "ثح")) bare.toList().joinToString(" ") else bare
        }
        return normalizeDays(tokens.joinToString(" "))
    }

    /**
     * Check if two day lists match (same days regardless of order).
     */
    fun daysMatch(days1: List<String>, days2: List<String>): Boolean {
        if (days1.isEmpty() || days2.isEmpty()) return false
        return days1.sorted() == days2.sorted()
    }

    /**
     * Detect delivery mode from Arabic text.
     */
    fun detectDeliveryMode(text: String): String {
        val normalized = normalizeCourseName(text)
        return when {
            Regex("وجاه[يى]?").containsMatchIn(normalized) -> "IN_PERSON"
            Regex("مدم[جحخ]").containsMatchIn(normalized) -> "BLENDED"
            else -> "UNKNOWN"
        }
    }
}
