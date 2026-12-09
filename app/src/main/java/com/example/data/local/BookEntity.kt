package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.roundToInt

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val filePath: String,
    val format: String, // "PDF", "EPUB", "TXT"
    val coverAccentColor: Long,
    val totalPages: Int,
    val currentPage: Int = 0, // 0-indexed page where user left off
    val totalReadingSeconds: Long = 0L,
    val addedAtMillis: Long = System.currentTimeMillis(),
    val lastReadAtMillis: Long? = null,
    val category: String = "Geral"
) {
    val safeTotalPages: Int
        get() = totalPages.coerceAtLeast(1)

    val hasStartedReading: Boolean
        get() = lastReadAtMillis != null || totalReadingSeconds > 0L || currentPage > 0

    val displayCurrentPage: Int
        get() = (currentPage + 1).coerceIn(1, safeTotalPages)

    val pagesReadCount: Int
        get() = if (!hasStartedReading) {
            0
        } else {
            (currentPage + 1).coerceIn(1, safeTotalPages)
        }

    val pagesRemainingCount: Int
        get() = (safeTotalPages - pagesReadCount).coerceAtLeast(0)

    val progressFraction: Float
        get() = (pagesReadCount.toFloat() / safeTotalPages.toFloat()).coerceIn(0f, 1f)

    val progressPercent: Int
        get() = (progressFraction * 100f).roundToInt().coerceIn(0, 100)

    val isCompleted: Boolean
        get() = pagesReadCount >= safeTotalPages && hasStartedReading

    val isReadingNow: Boolean
        get() = hasStartedReading && !isCompleted

    val safeCategory: String
        get() = category.trim().ifBlank { "Geral" }
}
