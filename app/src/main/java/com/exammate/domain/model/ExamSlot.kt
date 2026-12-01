package com.exammate.domain.model

data class ExamSlot(
    val id: Long = 0,
    val timetablePage: Int = 0,
    val dayGroup: String = "",
    val dayGroupNormalized: String = "",
    val lectureStart: String = "",
    val lectureEnd: String = "",
    val examDate: String = "",
    val examStart: String = "",
    val examEnd: String = "",
    val tableType: TableType = TableType.INDIRECT,
    val courseCode: String = "",
    val courseName: String = "",
    val sectionNumber: String = ""
)

enum class TableType(val arabicLabel: String) {
    DIRECT("جدول المواد الموحدة"),
    INDIRECT("جدول ربط أيام المحاضرات")
}

data class ExamScheduleSource(
    val id: Long = 0,
    val documentName: String,
    val importedAt: Long = System.currentTimeMillis(),
    val pageCount: Int = 0,
    val sourceType: SourceType,
    val localUriReference: String
)

enum class SourceType {
    PDF_TIMETABLE,
    COURSE_IMAGE
}

data class OcrRecord(
    val id: Long = 0,
    val sourceId: Long,
    val pageNumber: Int,
    val rawText: String,
    val boundingBoxes: String = "",
    val languageHints: String = "ara+eng",
    val processingStatus: String = "DONE"
)

data class ReviewIssue(
    val id: Long = 0,
    val entityType: String,
    val entityId: Long,
    val issueType: String,
    val candidateValues: String,
    val resolvedValue: String = "",
    val isResolved: Boolean = false
)
