package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BookEntity
import com.example.data.local.BookNoteEntity
import com.example.data.local.CronoLivroDatabase
import com.example.data.reader.TextBookParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("CronoLivro", appName)
    }

    @Test
    fun `book entity calculates pages read remaining and percent`() {
        val book = BookEntity(
            id = 1L,
            title = "Dom Casmurro",
            author = "Machado de Assis",
            filePath = "/tmp/dom.txt",
            format = "TXT",
            coverAccentColor = 0xFFB8532A,
            totalPages = 100,
            currentPage = 24, // 0-indexed -> page 25
            totalReadingSeconds = 1800L,
            lastReadAtMillis = 1000L
        )
        assertEquals(25, book.displayCurrentPage)
        assertEquals(25, book.pagesReadCount)
        assertEquals(75, book.pagesRemainingCount)
        assertEquals(25, book.progressPercent)
        assertEquals(false, book.isCompleted)
    }

    @Test
    fun `text parser paginates cleanly on word boundaries`() {
        val sample = (1..200).joinToString(" ") { "palavra$it" }
        val pages = TextBookParser.paginateText(sample, maxCharsPerPage = 300)
        assertTrue(pages.size > 1)
        assertTrue(pages.all { it.isNotBlank() })
    }

    @Test
    fun `room stores book reading time page and apanhados`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CronoLivroDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.bookDao()

        val bookId = dao.insertBook(
            BookEntity(
                title = "Ensaio sobre a Cegueira",
                author = "José Saramago",
                filePath = "/tmp/ensaio.epub",
                format = "EPUB",
                coverAccentColor = 0xFF3E6B58,
                totalPages = 200
            )
        )

        dao.updateReadingProgressAndTime(
            bookId = bookId,
            currentPage = 41,
            addedSeconds = 600L,
            readAtMillis = 5000L
        )

        dao.insertNote(
            BookNoteEntity(
                bookId = bookId,
                pageNumber = 42,
                quotedText = "Se podes olhar, vê. Se podes ver, repara.",
                personalNote = "Frase central do livro."
            )
        )

        val updatedBook = dao.getBookById(bookId)!!
        assertEquals(41, updatedBook.currentPage)
        assertEquals(600L, updatedBook.totalReadingSeconds)
        assertEquals(600L, dao.observeTotalReadingSeconds().first())

        val notes = dao.observeNotesForBook(bookId).first()
        assertEquals(1, notes.size)
        assertEquals(42, notes[0].pageNumber)
        assertTrue(notes[0].quotedText.contains("repara"))

        db.close()
    }
}
