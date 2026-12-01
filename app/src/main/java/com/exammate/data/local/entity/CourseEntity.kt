package com.exammate.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseCodeRaw: String,
    val courseCodeNormalized: String,
    val courseName: String,
    val days: String,
    val lectureStart: String,
    val deliveryMode: String,
    val lectureEndCalculated: String,
    val sectionNumber: String = "",
    val creditHours: Int = 0,
    val instructor: String = "",
    val department: String = "",
    val excluded: Boolean = false,
    val sourceImageId: Long = 0,
    val scheduleId: Long = 0
)
