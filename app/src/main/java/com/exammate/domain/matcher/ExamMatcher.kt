package com.exammate.domain.matcher

import com.exammate.domain.model.*
import com.exammate.domain.parser.CourseParser
import com.exammate.util.NormalizationUtils
import com.exammate.util.TimeUtils

/**
 * Core matching engine linking student courses to official exam slots.
 * - Enforces exclusion rules
 * - Checks both Direct (unified) and Indirect (day group + lecture period) tables
 * - Flags conflicts or ambiguities as NEEDS_REVIEW (never silently guesses)
 * - Deduplicates repeated registration rows for the same course
 * - Sorts final exams ascending by examDate then examStart
 */
object ExamMatcher {

    data class MatchResult(
        val exam: Exam,
        val status: MatchStatus,
        val candidates: List<ExamSlot> = emptyList(),
        val reason: String = ""
    )

    fun matchAll(
        courses: List<Course>,
        examSlots: List<ExamSlot>,
        customExclusions: List<String> = emptyList(),
        inPersonDuration: Int = 75,
        blendedDuration: Int = 50
    ): List<MatchResult> {
        val perCourseResults = mutableListOf<MatchResult>()
        val seenCodes = mutableMapOf<String, MatchResult>()

        for (course in courses) {
            val result = matchSingleCourse(
                course = course,
                examSlots = examSlots,
                customExclusions = customExclusions,
                inPersonDuration = inPersonDuration,
                blendedDuration = blendedDuration
            )

            val codeKey = NormalizationUtils.normalizeCourseCode(course.courseCodeRaw.ifBlank { course.courseCodeNormalized })
            if (codeKey.isBlank()) {
                perCourseResults.add(result)
                continue
            }

            val existing = seenCodes[codeKey]
            if (existing == null) {
                seenCodes[codeKey] = result
            } else {
                // Deduplicate repeated rows for the same course code:
                // Prefer MATCHED over NOT_FOUND, and if two distinct dates appear, flag NEEDS_REVIEW.
                val merged = mergeDuplicateCourseResults(existing, result)
                seenCodes[codeKey] = merged
            }
        }

        val allResults = perCourseResults + seenCodes.values

        return allResults.filter { it.status != MatchStatus.EXCLUDED }.sortedWith(
            compareBy(
                { if (it.exam.examDate.isBlank()) 1 else 0 },
                { it.exam.examDate },
                { NormalizationUtils.parseTimeToMinutes(it.exam.examStart) ?: Int.MAX_VALUE }
            )
        )
    }

    private fun matchSingleCourse(
        course: Course,
        examSlots: List<ExamSlot>,
        customExclusions: List<String>,
        inPersonDuration: Int,
        blendedDuration: Int
    ): MatchResult {
        if (course.excluded || CourseParser.isExcluded(course.courseName, customExclusions)) {
            return MatchResult(
                exam = Exam(
                    courseId = course.id,
                    courseName = course.courseName,
                    courseCode = course.courseCodeRaw,
                    matchStatus = MatchStatus.EXCLUDED,
                    matchMethod = MatchMethod.NONE,
                    notes = "مادة مستثناة من الاختبارات التقليدية"
                ),
                status = MatchStatus.EXCLUDED,
                reason = "مادة مستثناة من الاختبارات التقليدية"
            )
        }

        tryDirectMatch(course, examSlots)?.let { direct ->
            return if (CourseParser.isExcluded(direct.exam.courseName, customExclusions))
                direct.copy(status = MatchStatus.EXCLUDED, exam = direct.exam.copy(matchStatus = MatchStatus.EXCLUDED))
            else direct
        }
        tryIndirectMatch(course, examSlots, inPersonDuration, blendedDuration)?.let { return it }

        if (NormalizationUtils.normalizeDays(course.days).isEmpty() ||
            NormalizationUtils.parseTimeToMinutes(course.lectureStart) == null ||
            course.deliveryMode == DeliveryMode.UNKNOWN) {
            val missing = listOfNotNull(
                "أيام المحاضرة".takeIf { NormalizationUtils.normalizeDays(course.days).isEmpty() },
                "وقت البداية".takeIf { NormalizationUtils.parseTimeToMinutes(course.lectureStart) == null },
                "نوع التدريس".takeIf { course.deliveryMode == DeliveryMode.UNKNOWN })
            val reason = "تعذر استخراج " + missing.joinToString("، ")
            return MatchResult(Exam(courseId = course.id, courseName = course.courseName,
                courseCode = course.courseCodeRaw, matchStatus = MatchStatus.NEEDS_REVIEW, notes = reason),
                MatchStatus.NEEDS_REVIEW, reason = reason)
        }

        val hasDays = examSlots.any { it.tableType == TableType.INDIRECT &&
            NormalizationUtils.daysMatch(NormalizationUtils.normalizeDays(course.days),
                NormalizationUtils.parseDayGroup(it.dayGroupNormalized.ifBlank { it.dayGroup })) }
        val reason = if (hasDays) "لم تطابق الفترة الكاملة للمحاضرة أي صف في مجموعة الأيام"
            else "لم توجد مجموعة أيام المحاضرة في جدول الفترات"
        return MatchResult(
            exam = Exam(
                courseId = course.id,
                courseName = course.courseName,
                courseCode = course.courseCodeRaw,
                matchStatus = MatchStatus.NOT_FOUND,
                matchMethod = MatchMethod.NONE,
                notes = reason
            ),
            status = MatchStatus.NOT_FOUND,
            reason = reason
        )
    }

    private fun mergeDuplicateCourseResults(first: MatchResult, second: MatchResult): MatchResult {
        if (first.status == MatchStatus.EXCLUDED) return first
        if (second.status == MatchStatus.EXCLUDED) return second

        if (first.status == MatchStatus.MATCHED && second.status != MatchStatus.MATCHED) return first
        if (second.status == MatchStatus.MATCHED && first.status != MatchStatus.MATCHED) return second

        if (first.status == MatchStatus.MATCHED && second.status == MatchStatus.MATCHED) {
            val sameSlot = first.exam.examDate == second.exam.examDate &&
                first.exam.examStart == second.exam.examStart
            if (sameSlot) return first

            return MatchResult(
                exam = first.exam.copy(
                    matchStatus = MatchStatus.NEEDS_REVIEW,
                    notes = "تكررت المادة بموعدين مختلفين — يرجى المراجعة"
                ),
                status = MatchStatus.NEEDS_REVIEW,
                candidates = (first.candidates + second.candidates).distinct(),
                reason = "تكررت المادة بموعدين مختلفين"
            )
        }

        return first
    }

    private fun tryDirectMatch(course: Course, examSlots: List<ExamSlot>): MatchResult? {
        val directSlots = examSlots.filter { it.tableType == TableType.DIRECT }
        if (directSlots.isEmpty()) return null

        // 1. Primary key: normalized course code
        val registered = NormalizationUtils.normalizeCourseCode(course.courseCodeRaw.ifBlank { course.courseCodeNormalized })
        if (registered.isNotBlank()) {
            val exact = directSlots.filter { NormalizationUtils.normalizeCourseCode(it.courseCode) == registered }
            val codeMatches = exact.ifEmpty { directSlots.filter { slot ->
                val slotCode = NormalizationUtils.normalizeCourseCode(slot.courseCode)
                registered.length == 9 && registered.startsWith("0") && registered.drop(1) == slotCode
            } }

            if (codeMatches.size == 1) {
                return MatchResult(
                    exam = createExamFromSlot(course, codeMatches[0], MatchMethod.DIRECT_BY_CODE, MatchStatus.MATCHED),
                    status = MatchStatus.MATCHED,
                    candidates = codeMatches,
                    reason = "مطابقة مباشرة برقم المادة (صفحة ${codeMatches[0].timetablePage})"
                )
            }

            if (codeMatches.size > 1) {
                return MatchResult(
                    exam = createExamFromSlot(
                        course,
                        codeMatches[0],
                        MatchMethod.DIRECT_BY_CODE,
                        MatchStatus.NEEDS_REVIEW,
                        notes = "وُجد ${codeMatches.size} صفوف مطابقة لرقم المادة"
                    ),
                    status = MatchStatus.NEEDS_REVIEW,
                    candidates = codeMatches,
                    reason = "أكثر من تطابق لرقم المادة"
                )
            }
        }

        val name = NormalizationUtils.normalizeCourseName(course.courseName).filter { it.isLetterOrDigit() }
        val section = NormalizationUtils.normalizeDigits(course.sectionNumber).trim()
        val sections = directSlots.filter {
            it.sectionNumber.isNotBlank() && NormalizationUtils.normalizeCourseName(it.courseName).filter { c -> c.isLetterOrDigit() } == name
        }
        if (sections.isNotEmpty()) {
            val candidates = sections.filter { it.sectionNumber == section }
            val slot = candidates.singleOrNull()
            if (slot != null) return MatchResult(
                createExamFromSlot(course, slot, MatchMethod.DIRECT_BY_NAME, MatchStatus.MATCHED),
                MatchStatus.MATCHED, candidates
            )
            return MatchResult(Exam(courseId = course.id, courseName = course.courseName,
                courseCode = course.courseCodeRaw, matchStatus = MatchStatus.NEEDS_REVIEW),
                MatchStatus.NEEDS_REVIEW, sections, "تحقق من رقم الشعبة")
        }

        return null
    }

    private fun tryIndirectMatch(
        course: Course,
        examSlots: List<ExamSlot>,
        inPersonDuration: Int,
        blendedDuration: Int
    ): MatchResult? {
        val indirectSlots = examSlots.filter { it.tableType == TableType.INDIRECT }
        if (indirectSlots.isEmpty()) return null

        val courseDays = NormalizationUtils.normalizeDays(course.days)
        if (courseDays.isEmpty()) return null

        val duration = when (course.deliveryMode) {
            DeliveryMode.IN_PERSON -> inPersonDuration
            DeliveryMode.BLENDED -> blendedDuration
            DeliveryMode.UNKNOWN -> return null
        }

        val courseStartMin = NormalizationUtils.parseTimeToMinutes(course.lectureStart) ?: return null
        val courseEndMin = courseStartMin + duration

        // Strict match: same day group AND exact lecture start + end (no silent nearest-time guessing)
        val matchingSlots = indirectSlots.filter { slot ->
            val slotDays = NormalizationUtils.parseDayGroup(slot.dayGroupNormalized.ifBlank { slot.dayGroup })

            if (!NormalizationUtils.daysMatch(courseDays, slotDays)) return@filter false

            val slotStartMin = NormalizationUtils.parseTimeToMinutes(slot.lectureStart) ?: return@filter false
            val slotEndMin = NormalizationUtils.parseTimeToMinutes(slot.lectureEnd) ?: return@filter false

            courseStartMin == slotStartMin && courseEndMin == slotEndMin
        }

        if (matchingSlots.size == 1) {
            val slot = matchingSlots[0]
            return MatchResult(
                exam = createExamFromSlot(course, slot, MatchMethod.INDIRECT_BY_SCHEDULE, MatchStatus.MATCHED),
                status = MatchStatus.MATCHED,
                candidates = matchingSlots,
                reason = "مطابقة غير مباشرة (${slot.dayGroup} ${slot.lectureStart}-${slot.lectureEnd}، صفحة ${slot.timetablePage})"
            )
        }

        if (matchingSlots.size > 1) {
            return MatchResult(
                exam = createExamFromSlot(
                    course,
                    matchingSlots[0],
                    MatchMethod.INDIRECT_BY_SCHEDULE,
                    MatchStatus.NEEDS_REVIEW,
                    notes = "وُجد ${matchingSlots.size} فترات مطابقة — يرجى الاختيار"
                ),
                status = MatchStatus.NEEDS_REVIEW,
                candidates = matchingSlots,
                reason = "أكثر من فترة مطابقة"
            )
        }

        return null
    }

    private fun displayName(course: Course, slot: ExamSlot, method: MatchMethod, status: MatchStatus): String {
        val registered = course.courseName.trim()
        val official = CourseParser.cleanPrintedName(slot.courseName)
        if (method != MatchMethod.DIRECT_BY_CODE || status != MatchStatus.MATCHED ||
            official.count(Char::isLetter) < 3) return registered
        fun normalized(name: String) = NormalizationUtils.normalizeCourseName(name)
            .filter(Char::isLetterOrDigit)
        val damaged = registered.startsWith("مادة (") || registered.count(Char::isLetter) < 3 ||
            registered.any { it == '�' || it == '?' || it == '؟' } ||
            (registered.any { it in 'a'..'z' } && official.none { it in 'A'..'z' }) ||
            normalized(registered).let { it.length < normalized(official).length && it in normalized(official) }
        return if (damaged) official else registered
    }

    private fun createExamFromSlot(
        course: Course,
        slot: ExamSlot,
        method: MatchMethod,
        status: MatchStatus,
        notes: String = ""
    ): Exam {
        val examDay = if (slot.examDate.isNotBlank()) {
            TimeUtils.getDayNameFromDate(slot.examDate)
        } else ""

        return Exam(
            courseId = course.id,
            courseName = displayName(course, slot, method, status),
            courseCode = course.courseCodeRaw,
            examDate = slot.examDate,
            examDay = examDay,
            examStart = slot.examStart,
            examEnd = slot.examEnd,
            matchMethod = method,
            matchStatus = status,
            confidence = when (method) {
                MatchMethod.DIRECT_BY_CODE -> 1.0f
                MatchMethod.INDIRECT_BY_SCHEDULE -> 0.9f
                MatchMethod.DIRECT_BY_NAME -> 0.8f
                else -> 0.5f
            },
            sourcePage = slot.timetablePage,
            sourceSlotId = slot.id,
            notes = notes
        )
    }
}
