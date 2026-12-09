package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_progress")
data class DailyProgressEntity(
    @PrimaryKey val dateKey: String, // YYYY-MM-DD
    val pagesRead: Int = 0,
    val readingSeconds: Long = 0L
)
