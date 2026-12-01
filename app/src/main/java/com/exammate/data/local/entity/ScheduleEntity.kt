package com.exammate.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "جدول اختبارات",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pdfFileName: String = "",
    val imageFileName: String = "",
    val pdfPageCount: Int = 0,
    val isComplete: Boolean = false
)
