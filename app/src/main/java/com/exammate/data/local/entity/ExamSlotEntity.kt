package com.exammate.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exam_slots")
data class ExamSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timetablePage: Int = 0,
    val dayGroup: String = "",
    val dayGroupNormalized: String = "",
    val lectureStart: String = "",
    val lectureEnd: String = "",
    val examDate: String = "",
    val examStart: String = "",
    val examEnd: String = "",
    val tableType: String = "INDIRECT",
    val courseCode: String = "",
    val courseName: String = "",
    @androidx.room.ColumnInfo(defaultValue = "''") val sectionNumber: String = "",
    val scheduleId: Long = 0
)
