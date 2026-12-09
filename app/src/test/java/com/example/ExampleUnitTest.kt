package com.example

import com.example.alarm.ReadingAlarmScheduler
import com.example.data.local.BookEntity
import com.example.data.reader.TextBookParser
import com.example.util.TimeFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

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
    fun `book entity computes daily pace and estimated days from goal and target finish date`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dailyGoalBook = BookEntity(
            title = "Meta Diária",
            author = "Autor",
            filePath = "/tmp/a.pdf",
            format = "PDF",
            coverAccentColor = 0xFFB8532A,
            totalPages = 100,
            currentPage = 19, // 20 lidas, 80 restantes
            lastReadAtMillis = now,
            dailyPageGoal = 20
        )
        assertEquals(20, dailyGoalBook.effectiveDailyPagesGoal(now))
        assertEquals(4, dailyGoalBook.estimatedDaysToFinish(now))
        assertNotNull(dailyGoalBook.estimatedFinishMillis(now))

        val targetDate = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 4) // 5 dias contando hoje
        }.timeInMillis
        val dateGoalBook = dailyGoalBook.copy(
            dailyPageGoal = 0,
            targetFinishDateMillis = targetDate
        )
        assertEquals(5, dateGoalBook.estimatedDaysToFinish(now))
        assertEquals(16, dateGoalBook.effectiveDailyPagesGoal(now))
    }

    @Test
    fun `alarm scheduler computes same day when upcoming and rolls to tomorrow when passed`() {
        val baseMorning = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sameDayTrigger = ReadingAlarmScheduler.computeNextTriggerMillis(20, 30, baseMorning)
        val sameCal = Calendar.getInstance().apply { timeInMillis = sameDayTrigger }
        assertEquals(10, sameCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(20, sameCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, sameCal.get(Calendar.MINUTE))

        val nextDayTrigger = ReadingAlarmScheduler.computeNextTriggerMillis(8, 0, baseMorning)
        val nextCal = Calendar.getInstance().apply { timeInMillis = nextDayTrigger }
        assertEquals(11, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, nextCal.get(Calendar.MINUTE))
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
