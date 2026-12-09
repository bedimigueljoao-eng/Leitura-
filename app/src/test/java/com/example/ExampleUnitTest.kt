package com.example

import com.example.data.local.BookEntity
import com.example.data.reader.TextBookParser
import com.example.util.TimeFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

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
        assertFalse(book.isCompleted)
        assertTrue(book.isReadingNow)
    }

    @Test
    fun `unstarted book reports zero pages read and is not in reading now`() {
        val book = BookEntity(
            title = "Os Maias",
            author = "Eça de Queirós",
            filePath = "/tmp/maias.epub",
            format = "EPUB",
            coverAccentColor = 0xFF3E6B58,
            totalPages = 400,
            currentPage = 0,
            totalReadingSeconds = 0L,
            lastReadAtMillis = null,
            category = "  Ficção  "
        )
        assertEquals(1, book.displayCurrentPage)
        assertEquals(0, book.pagesReadCount)
        assertEquals(400, book.pagesRemainingCount)
        assertEquals(0, book.progressPercent)
        assertFalse(book.hasStartedReading)
        assertFalse(book.isReadingNow)
        assertEquals("Ficção", book.safeCategory)
    }

    @Test
    fun `text parser paginates cleanly on word boundaries`() {
        val sample = (1..200).joinToString(" ") { "palavra$it" }
        val pages = TextBookParser.paginateText(sample, maxCharsPerPage = 300)
        assertTrue(pages.size > 1)
        assertTrue(pages.all { it.isNotBlank() })
    }

    @Test
    fun `time formatters format stopwatch and human durations`() {
        assertEquals("05:09", TimeFormatters.formatStopwatch(309))
        assertEquals("01:02:03", TimeFormatters.formatStopwatch(3723))
        assertEquals("1h 15m", TimeFormatters.formatHumanDuration(4500))
        assertEquals("45s", TimeFormatters.formatHumanDuration(45))
    }
}
