package com.exammate.domain.model

data class Exam(
    val id: Long = 0,
    val courseId: Long = 0,
    val courseName: String = "",
    val courseCode: String = "",
    val examDate: String = "",
    val examDay: String = "",
    val examStart: String = "",
    val examEnd: String = "",
    val matchMethod: MatchMethod = MatchMethod.NONE,
    val matchStatus: MatchStatus = MatchStatus.NOT_FOUND,
    val confidence: Float = 0f,
    val sourcePage: Int = 0,
    val sourceSlotId: Long = 0,
    val notes: String = ""
)
