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
        if (NormalizationUtils.normalizeCourseCode(course.courseCodeRaw) in setOf("072144800", "72144800") || course.excluded || CourseParser.isExcluded(course.courseName, customExclusions)) {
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

        tryDirectMatch(course, examSlots)?.let { return it }
        tryIndirectMatch(course, examSlots, inPersonDuration, blendedDuration)?.let { return it }

        if (NormalizationUtils.normalizeDays(course.days).isEmpty() ||
            NormalizationUtils.parseTimeToMinutes(course.lectureStart) == null ||
            course.deliveryMode == DeliveryMode.UNKNOWN) {
            val reason = "بيانات المحاضرة غير مكتملة؛ راجع استخراج جدول التسجيل"
            return MatchResult(Exam(courseId = course.id, courseName = course.courseName,
                courseCode = course.courseCodeRaw, matchStatus = MatchStatus.NEEDS_REVIEW, notes = reason),
                MatchStatus.NEEDS_REVIEW, reason = reason)
        }

        return MatchResult(
            exam = Exam(
                courseId = course.id,
                courseName = course.courseName,
                courseCode = course.courseCodeRaw,
                matchStatus = MatchStatus.NOT_FOUND,
                matchMethod = MatchMethod.NONE,
                notes = "لم يتم العثور على موعد اختبار مطابق"
            ),
            status = MatchStatus.NOT_FOUND,
            reason = "لم يتم العثور على موعد اختبار مطابق"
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
            DeliveryMode.UNKNOWN -> {
                return MatchResult(
                    exam = Exam(
                        courseId = course.id,
                        courseName = course.courseName,
                        courseCode = course.courseCodeRaw,
                        matchStatus = MatchStatus.NEEDS_REVIEW,
                        matchMethod = MatchMethod.NONE,
                        notes = "نمط التدريس غير محدد (وجاهي/مدمج) — يرجى التحديد"
                    ),
                    status = MatchStatus.NEEDS_REVIEW,
                    reason = "نمط التدريس غير محدد"
                )
            }
        }

        val courseStartMin = NormalizationUtils.parseTimeToMinutes(course.lectureStart) ?: return null
        val courseEndMin = courseStartMin + duration

        // Strict match: same day group AND exact lecture start + end (no silent nearest-time guessing)
        val matchingSlots = indirectSlots.filter { slot ->
            val slotDays = slot.dayGroupNormalized
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { NormalizationUtils.parseDayGroup(slot.dayGroup) }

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
            courseName = course.courseName,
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
