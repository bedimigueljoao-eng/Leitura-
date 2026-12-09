package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BookEntity
import com.example.data.local.BookNoteEntity
import com.example.data.local.CronoLivroDatabase
import com.example.data.local.ReadingPreferences
import com.example.data.local.ReadingSessionEntity
import com.example.data.reader.PdfTextExtractor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("CronoLivro", appName)
    }

    @Test
    fun `navigate through time banner tabs book detail and reader after loading book`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = CronoLivroDatabase.getInstance(context)
        val tempBookFile = File(context.filesDir, "test_book.txt").apply {
            writeText("Capítulo 1\n\nEra uma vez um livro muito interessante para ler com calma.")
        }

        val bookId = runBlocking {
            val id = db.bookDao().insertBook(
                BookEntity(
                    title = "Livro de Teste",
                    author = "Autor Teste",
                    filePath = tempBookFile.absolutePath,
                    format = "TXT",
                    coverAccentColor = 0xFFB8532A,
                    totalPages = 10,
                    currentPage = 2,
                    totalReadingSeconds = 125L,
                    lastReadAtMillis = System.currentTimeMillis()
                )
            )
            db.bookDao().insertSession(
                ReadingSessionEntity(
                    bookId = id,
                    startedAtMillis = System.currentTimeMillis() - 125_000L,
                    durationSeconds = 125L,
                    startPage = 1,
                    endPage = 3
                )
            )
            db.bookDao().insertNote(
                BookNoteEntity(
                    bookId = id,
                    pageNumber = 3,
                    quotedText = "Era uma vez",
                    personalNote = "Ótimo início"
                )
            )
            id
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("global_time_banner").fetchSemanticsNodes().isNotEmpty()
        }

        // Click Global Time Banner -> opens Tempo screen
        composeRule.onNodeWithTag("global_time_banner").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tempo de Leitura").assertIsDisplayed()

        // Click Tempo tab and Apanhados tab
        composeRule.onNodeWithTag("nav_tab_notes").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_tab_shelf").performClick()
        composeRule.waitForIdle()

        // Open book detail
        composeRule.onNodeWithTag("shelf_lazy_column")
            .performScrollToNode(hasTestTag("featured_book_notes_button"))
        composeRule.onNodeWithTag("featured_book_notes_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("book_detail_back_button").performClick()
        composeRule.waitForIdle()

        // Open reader and verify live timer pill appears
        composeRule.onNodeWithTag("shelf_lazy_column")
            .performScrollToNode(hasTestTag("continue_reading_button"))
        composeRule.onNodeWithTag("continue_reading_button").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("reader_timer_pill").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reader_back_button").performClick()
        composeRule.waitForIdle()

        assertTrue(bookId > 0)
    }

    @Test
    fun `clicking time banner and stats tab with freshly loaded zero-time book does not crash`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = CronoLivroDatabase.getInstance(context)
        val tempBookFile = File(context.filesDir, "fresh_book.txt").apply {
            writeText("Página única de teste para livro recém carregado.")
        }

        runBlocking {
            db.bookDao().insertBook(
                BookEntity(
                    title = "Livro Recém Carregado",
                    author = "Texto",
                    filePath = tempBookFile.absolutePath,
                    format = "TXT",
                    coverAccentColor = 0xFFB8532A,
                    totalPages = 12,
                    currentPage = 0,
                    totalReadingSeconds = 0L,
                    lastReadAtMillis = null
                )
            )
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("global_time_banner").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify unopened book does NOT appear in "A ler"
        composeRule.onNodeWithTag("shelf_lazy_column")
            .performScrollToNode(hasTestTag("shelf_filter_reading"))
        composeRule.onNodeWithTag("shelf_filter_reading").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shelf_lazy_column")
            .performScrollToNode(hasText("Nenhum livro em leitura ainda. Abra um livro para ele aparecer aqui."))
        composeRule.onNodeWithText("Nenhum livro em leitura ainda. Abra um livro para ele aparecer aqui.")
            .assertIsDisplayed()

        // Click Global Time Banner -> opens Tempo (streamlined, no recent sessions)
        composeRule.onNodeWithTag("shelf_lazy_column")
            .performScrollToNode(hasTestTag("global_time_banner"))
        composeRule.onNodeWithTag("global_time_banner").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tempo de Leitura").assertIsDisplayed()

        // Navigate to Progresso por livro tab and verify book appears
        composeRule.onNodeWithTag("nav_tab_progress").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Progresso por Livro").assertIsDisplayed()
        composeRule.onNodeWithTag("book_progress_lazy_column")
            .performScrollToNode(hasText("Livro Recém Carregado"))
        composeRule.onNodeWithText("Livro Recém Carregado").assertIsDisplayed()

        // Navigate to Categorias tab
        composeRule.onNodeWithTag("nav_tab_categories").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Veja os seus livros organizados por tema ou área de leitura").assertIsDisplayed()
        composeRule.onNodeWithTag("categories_lazy_column")
            .performScrollToNode(hasText("Livro Recém Carregado"))
        composeRule.onNodeWithText("Livro Recém Carregado").assertIsDisplayed()
    }

    @Test
    fun `pdf text extractor skips huge binary streams safely and fast`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val hugeBinary = "X".repeat(300_000)
        val fakePdf = File(context.cacheDir, "fake_heavy.pdf").apply {
            writeText(
                "%PDF-1.4\n" +
                    "1 0 obj\n<< /Length 300000 >>\nstream\n$hugeBinary\nendstream\nendobj\n" +
                    "2 0 obj\n<< /Length 30 >>\nstream\nBT (Ola mundo) Tj ET\nendstream\nendobj\n"
            )
        }
        val startMs = System.currentTimeMillis()
        val text = PdfTextExtractor.extractPageTextFallback(fakePdf, 0)
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue(text.contains("Ola mundo"))
        assertTrue("Took too long: ${elapsedMs}ms", elapsedMs < 1500)
    }

    @Test
    fun `copied page text can be appended and saved into an existing note`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = CronoLivroDatabase.getInstance(context)
        val tempBookFile = File(context.filesDir, "notes_append_book.txt").apply {
            writeText("A disciplina diária transforma pequenas leituras em grande sabedoria.")
        }

        val (bookId, noteId) = runBlocking {
            val bId = db.bookDao().insertBook(
                BookEntity(
                    title = "Livro de Notas",
                    author = "Autor",
                    filePath = tempBookFile.absolutePath,
                    format = "TXT",
                    coverAccentColor = 0xFF3E6B58,
                    totalPages = 5,
                    currentPage = 0,
                    totalReadingSeconds = 60L,
                    lastReadAtMillis = System.currentTimeMillis()
                )
            )
            val nId = db.bookDao().insertNote(
                BookNoteEntity(
                    bookId = bId,
                    pageNumber = 1,
                    quotedText = "Primeira citação",
                    personalNote = "Nota já existente"
                )
            )
            bId to nId
        }

        // Put copied page text onto clipboard
        val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboardManager.setPrimaryClip(
            android.content.ClipData.newPlainText("page_text", "Segunda citação copiada")
        )

        composeRule.waitUntil(5000) {
            runCatching {
                composeRule.onNodeWithTag("shelf_lazy_column")
                    .performScrollToNode(hasTestTag("continue_reading_button"))
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("continue_reading_button").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("reader_notes_list_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Open existing notes drawer inside reader and paste copied text into the existing note
        composeRule.onNodeWithTag("reader_notes_list_button").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("paste_to_existing_note_$noteId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("paste_to_existing_note_$noteId").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("save_note_submit_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("save_note_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5000) {
            runBlocking {
                db.bookDao().observeNotesForBook(bookId).first()
                    .any { it.id == noteId && it.quotedText.contains("Segunda citação copiada") }
            }
        }
        val updated = runBlocking {
            db.bookDao().observeNotesForBook(bookId).first().first { it.id == noteId }
        }
        assertTrue(updated.quotedText.contains("Primeira citação"))
        assertTrue(updated.quotedText.contains("Segunda citação copiada"))
        assertEquals("Nota já existente", updated.personalNote)
    }

    @Test
    fun `configure daily reading goal and alarm and per-book target and reader zoom controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = CronoLivroDatabase.getInstance(context)
        val tempBookFile = File(context.filesDir, "goal_zoom_book.txt").apply {
            writeText("Página 1 de teste.\n\nA leitura constante constrói grandes hábitos.")
        }

        val bookId = runBlocking {
            db.bookDao().insertBook(
                BookEntity(
                    title = "Livro com Meta",
                    author = "Autor",
                    filePath = tempBookFile.absolutePath,
                    format = "TXT",
                    coverAccentColor = 0xFFB8532A,
                    totalPages = 120,
                    currentPage = 9,
                    totalReadingSeconds = 300L,
                    lastReadAtMillis = System.currentTimeMillis()
                )
            )
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("goal_alarm_card").fetchSemanticsNodes().isNotEmpty()
        }

        // Open daily goal & alarm dialog from Shelf
        composeRule.onNodeWithTag("goal_alarm_card").performScrollTo().performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("daily_goal_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("daily_goal_input").performTextReplacement("35")
        composeRule.onNodeWithTag("alarm_enabled_switch").performClick()
        composeRule.onNodeWithTag("save_goal_alarm_button").performClick()
        composeRule.waitForIdle()

        val prefs = ReadingPreferences(context).getCurrent()
        assertEquals(35, prefs.dailyPagesGoal)
        assertTrue(prefs.alarmEnabled)

        // Open Progresso tab and set per-book goal
        composeRule.onNodeWithTag("nav_tab_progress").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("progress_goal_button_$bookId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("progress_goal_button_$bookId").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("book_goal_pages_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("book_goal_pages_input").performTextReplacement("25")
        composeRule.onNodeWithTag("save_book_goal_button").performClick()
        composeRule.waitUntil(5000) {
            runBlocking { db.bookDao().getBookById(bookId)?.dailyPageGoal == 25 }
        }

        // Open reader and verify interactive zoom controls work cleanly
        composeRule.onNodeWithTag("progress_book_item_$bookId").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("reader_zoom_in_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reader_zoom_in_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("20pt").assertIsDisplayed()
        composeRule.onNodeWithTag("reader_zoom_out_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("18pt").assertIsDisplayed()
    }
}
