package com.exammate.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long = 0,
    val courseName: String = "",
    val courseCode: String = "",
    val examDate: String = "",
    val examDay: String = "",
    val examStart: String = "",
    val examEnd: String = "",
    val matchMethod: String = "NONE",
    val matchStatus: String = "NOT_FOUND",
    val confidence: Float = 0f,
    val sourcePage: Int = 0,
    val sourceSlotId: Long = 0,
    val notes: String = "",
    val scheduleId: Long = 0
)
