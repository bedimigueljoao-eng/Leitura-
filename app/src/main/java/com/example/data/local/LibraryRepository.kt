package com.example.data.local

import android.net.Uri
import com.example.data.reader.BookFileImporter
import com.example.util.TimeFormatters
import kotlinx.coroutines.flow.Flow

class LibraryRepository(
    private val bookDao: BookDao,
    private val importer: BookFileImporter
) {
    val allBooks: Flow<List<BookEntity>> = bookDao.observeAllBooks()
    val totalReadingSeconds: Flow<Long> = bookDao.observeTotalReadingSeconds()
    val allNotesWithBook: Flow<List<BookNoteWithBook>> = bookDao.observeAllNotesWithBook()
    val recentSessions: Flow<List<ReadingSessionWithBook>> = bookDao.observeRecentSessionsWithBook()

    fun observeTodayReadingSeconds(): Flow<Long> =
        bookDao.observeReadingSecondsSince(TimeFormatters.startOfTodayMillis())

    fun observeWeekReadingSeconds(): Flow<Long> =
        bookDao.observeReadingSecondsSince(TimeFormatters.startOfWeekMillis())

    fun observeBookById(bookId: Long): Flow<BookEntity?> = bookDao.observeBookById(bookId)

    suspend fun getBookById(bookId: Long): BookEntity? = bookDao.getBookById(bookId)

    fun observeNotesForBook(bookId: Long): Flow<List<BookNoteEntity>> =
        bookDao.observeNotesForBook(bookId)

    fun observeSessionsForBook(bookId: Long): Flow<List<ReadingSessionEntity>> =
        bookDao.observeSessionsForBook(bookId)

    suspend fun importBook(uri: Uri): Result<BookEntity> {
        return importer.importFromUri(uri).mapCatching { entity ->
            val newId = bookDao.insertBook(entity)
            entity.copy(id = newId)
        }
    }

    suspend fun saveReadingSession(
        bookId: Long,
        currentPage: Int,
        sessionStartPage: Int,
        sessionStartedAtMillis: Long,
        elapsedSeconds: Long
    ) {
        val now = System.currentTimeMillis()
        bookDao.updateReadingProgressAndTime(
            bookId = bookId,
            currentPage = currentPage,
            addedSeconds = elapsedSeconds.coerceAtLeast(0L),
            readAtMillis = now
        )
        if (elapsedSeconds >= 1L) {
            bookDao.insertSession(
                ReadingSessionEntity(
                    bookId = bookId,
                    startedAtMillis = sessionStartedAtMillis,
                    durationSeconds = elapsedSeconds,
                    startPage = sessionStartPage + 1,
                    endPage = currentPage + 1
                )
            )
        }
    }

    suspend fun updateCurrentPage(bookId: Long, currentPage: Int) {
        bookDao.updateCurrentPage(
            bookId = bookId,
            currentPage = currentPage,
            readAtMillis = System.currentTimeMillis()
        )
    }

    suspend fun markBookOpened(bookId: Long) {
        bookDao.markBookOpened(bookId, System.currentTimeMillis())
    }

    suspend fun updateBookMetadata(bookId: Long, title: String, author: String, category: String) {
        bookDao.updateBookMetadata(
            bookId = bookId,
            title = title.trim(),
            author = author.trim(),
            category = category.trim().ifBlank { "Geral" }
        )
    }

    suspend fun updateBookCategory(bookId: Long, category: String) {
        bookDao.updateBookCategory(bookId, category.trim().ifBlank { "Geral" })
    }

    suspend fun deleteBook(book: BookEntity) {
        bookDao.deleteBookById(book.id)
        importer.deleteBookFile(book.filePath)
    }

    suspend fun addNote(
        bookId: Long,
        pageNumber: Int,
        quotedText: String,
        personalNote: String,
        highlightColor: String = "AMBER"
    ): Long {
        return bookDao.insertNote(
            BookNoteEntity(
                bookId = bookId,
                pageNumber = pageNumber,
                quotedText = quotedText.trim(),
                personalNote = personalNote.trim(),
                highlightColor = highlightColor
            )
        )
    }

    suspend fun updateNote(
        noteId: Long,
        quotedText: String,
        personalNote: String,
        highlightColor: String
    ) {
        bookDao.updateNote(noteId, quotedText.trim(), personalNote.trim(), highlightColor)
    }

    suspend fun deleteNote(noteId: Long) {
        bookDao.deleteNoteById(noteId)
    }
}
