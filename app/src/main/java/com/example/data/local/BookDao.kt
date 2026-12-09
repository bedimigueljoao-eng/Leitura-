package com.example.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class BookNoteWithBook(
    @Embedded val note: BookNoteEntity,
    val bookTitle: String,
    val bookAuthor: String,
    val bookAccentColor: Long
)

data class ReadingSessionWithBook(
    @Embedded val session: ReadingSessionEntity,
    val bookTitle: String,
    val bookAccentColor: Long
)

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY COALESCE(lastReadAtMillis, addedAtMillis) DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBookById(bookId: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Query("SELECT COALESCE(SUM(totalReadingSeconds), 0) FROM books")
    fun observeTotalReadingSeconds(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Query(
        "UPDATE books SET currentPage = :currentPage, totalReadingSeconds = totalReadingSeconds + :addedSeconds, lastReadAtMillis = :readAtMillis WHERE id = :bookId"
    )
    suspend fun updateReadingProgressAndTime(
        bookId: Long,
        currentPage: Int,
        addedSeconds: Long,
        readAtMillis: Long
    )

    @Query("UPDATE books SET currentPage = :currentPage, lastReadAtMillis = :readAtMillis WHERE id = :bookId")
    suspend fun updateCurrentPage(bookId: Long, currentPage: Int, readAtMillis: Long)

    @Query("UPDATE books SET lastReadAtMillis = :readAtMillis WHERE id = :bookId")
    suspend fun markBookOpened(bookId: Long, readAtMillis: Long)

    @Query("UPDATE books SET title = :title, author = :author, category = :category WHERE id = :bookId")
    suspend fun updateBookMetadata(bookId: Long, title: String, author: String, category: String)

    @Query("UPDATE books SET category = :category WHERE id = :bookId")
    suspend fun updateBookCategory(bookId: Long, category: String)

    @Query("UPDATE books SET dailyPageGoal = :dailyPageGoal, targetFinishDateMillis = :targetFinishDateMillis WHERE id = :bookId")
    suspend fun updateBookGoal(bookId: Long, dailyPageGoal: Int, targetFinishDateMillis: Long?)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    // Notes ("Apanhados")
    @Query(
        """
        SELECT n.*, b.title AS bookTitle, b.author AS bookAuthor, b.coverAccentColor AS bookAccentColor
        FROM book_notes n
        INNER JOIN books b ON n.bookId = b.id
        ORDER BY n.createdAtMillis DESC
        """
    )
    fun observeAllNotesWithBook(): Flow<List<BookNoteWithBook>>

    @Query("SELECT * FROM book_notes WHERE bookId = :bookId ORDER BY pageNumber ASC, createdAtMillis DESC")
    fun observeNotesForBook(bookId: Long): Flow<List<BookNoteEntity>>

    @Query("SELECT COUNT(*) FROM book_notes WHERE bookId = :bookId")
    fun observeNoteCountForBook(bookId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: BookNoteEntity): Long

    @Query(
        "UPDATE book_notes SET quotedText = :quotedText, personalNote = :personalNote, highlightColor = :highlightColor WHERE id = :noteId"
    )
    suspend fun updateNote(
        noteId: Long,
        quotedText: String,
        personalNote: String,
        highlightColor: String
    )

    @Query("DELETE FROM book_notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    // Reading Sessions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ReadingSessionEntity): Long

    @Query(
        """
        SELECT s.*, b.title AS bookTitle, b.coverAccentColor AS bookAccentColor
        FROM reading_sessions s
        INNER JOIN books b ON s.bookId = b.id
        ORDER BY s.startedAtMillis DESC
        LIMIT 50
        """
    )
    fun observeRecentSessionsWithBook(): Flow<List<ReadingSessionWithBook>>

    @Query("SELECT * FROM reading_sessions WHERE bookId = :bookId ORDER BY startedAtMillis DESC")
    fun observeSessionsForBook(bookId: Long): Flow<List<ReadingSessionEntity>>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM reading_sessions WHERE startedAtMillis >= :sinceMillis")
    fun observeReadingSecondsSince(sinceMillis: Long): Flow<Long>

    // Daily Reading Progress
    @Query("SELECT * FROM daily_progress WHERE dateKey = :dateKey LIMIT 1")
    fun observeDailyProgress(dateKey: String): Flow<DailyProgressEntity?>

    @Query("SELECT * FROM daily_progress WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getDailyProgress(dateKey: String): DailyProgressEntity?

    @Query("INSERT OR IGNORE INTO daily_progress (dateKey, pagesRead, readingSeconds) VALUES (:dateKey, 0, 0)")
    suspend fun ensureDailyProgressRow(dateKey: String)

    @Query(
        "UPDATE daily_progress SET pagesRead = pagesRead + :addedPages, readingSeconds = readingSeconds + :addedSeconds WHERE dateKey = :dateKey"
    )
    suspend fun addDailyProgressDelta(dateKey: String, addedPages: Int, addedSeconds: Long)
}
