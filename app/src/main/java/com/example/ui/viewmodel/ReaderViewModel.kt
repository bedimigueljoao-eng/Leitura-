package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookEntity
import com.example.data.local.BookNoteEntity
import com.example.data.local.LibraryRepository
import com.example.data.local.ReadingPreferences
import com.example.data.reader.BookContentSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

enum class ReaderThemeMode(val label: String) {
    PAPER("Papel"),
    SEPIA("Sépia"),
    NIGHT("Noite")
}

data class ReaderUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val book: BookEntity? = null,
    val currentPageIndex: Int = 0,
    val totalPages: Int = 1,
    val isTimerRunning: Boolean = false,
    val manuallyPaused: Boolean = false,
    val currentSessionSeconds: Long = 0L,
    val bookTotalSecondsAtStart: Long = 0L,
    val globalTotalSecondsAtStart: Long = 0L,
    val fontSizeSp: Int = 18,
    val themeMode: ReaderThemeMode = ReaderThemeMode.PAPER,
    val extractedPdfText: String? = null,
    val isExtractingPdfText: Boolean = false,
    val todayPagesRead: Int = 0,
    val dailyPagesGoal: Int = 20
) {
    val liveBookTotalSeconds: Long
        get() = bookTotalSecondsAtStart + currentSessionSeconds

    val liveGlobalTotalSeconds: Long
        get() = globalTotalSecondsAtStart + currentSessionSeconds
}

class ReaderViewModel(
    private val bookId: Long,
    private val repository: LibraryRepository,
    private val preferences: ReadingPreferences? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    val bookNotes: StateFlow<List<BookNoteEntity>> = repository.observeNotesForBook(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveBook: StateFlow<BookEntity?> = repository.observeBookById(bookId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var contentSession: BookContentSession? = null
    private var timerJob: Job? = null
    private var pdfTextJob: Job? = null
    private var sessionStartedAtMillis: Long = System.currentTimeMillis()
    private var sessionStartPage: Int = 0
    private var maxPageReachedInSession: Int = 0
    private var uncommittedSeconds: Long = 0L

    init {
        observeGoalsAndProgress()
        loadBook()
    }

    private fun observeGoalsAndProgress() {
        viewModelScope.launch {
            repository.observeTodayPagesRead().collect { pagesToday ->
                _uiState.update { it.copy(todayPagesRead = pagesToday) }
            }
        }
        preferences?.let { prefs ->
            viewModelScope.launch {
                prefs.settings.collect { settings ->
                    _uiState.update { it.copy(dailyPagesGoal = settings.dailyPagesGoal) }
                }
            }
        }
    }

    private fun loadBook() {
        viewModelScope.launch {
            val book = repository.getBookById(bookId)
            if (book == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Livro não encontrado na estante.")
                }
                return@launch
            }

            val wasNeverOpened = book.lastReadAtMillis == null
            val globalTotal = repository.totalReadingSeconds.first()
            val session = BookContentSession(File(book.filePath), book.format)
            val opened = session.open()
            if (!opened) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        book = book,
                        errorMessage = "Não foi possível abrir este livro (pode estar protegido por palavra-passe ou corrompido)."
                    )
                }
                return@launch
            }

            contentSession = session
            repository.markBookOpened(bookId)
            if (wasNeverOpened) {
                repository.recordTodayPagesRead(1)
            }
            val total = session.pageCount.coerceAtLeast(1)
            val restoredPage = book.currentPage.coerceIn(0, total - 1)
            sessionStartPage = restoredPage
            maxPageReachedInSession = restoredPage
            sessionStartedAtMillis = System.currentTimeMillis()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    book = book,
                    currentPageIndex = restoredPage,
                    totalPages = total,
                    bookTotalSecondsAtStart = book.totalReadingSeconds,
                    globalTotalSecondsAtStart = globalTotal.coerceAtLeast(book.totalReadingSeconds),
                    errorMessage = null
                )
            }

            // Start the reading timer automatically upon entering the book!
            startTimerInternal()
        }
    }

    fun onAppResumed() {
        val state = _uiState.value
        if (!state.isLoading && state.errorMessage == null && !state.manuallyPaused) {
            if (uncommittedSeconds == 0L) {
                sessionStartedAtMillis = System.currentTimeMillis()
                sessionStartPage = state.currentPageIndex
            }
            startTimerInternal()
        }
    }

    fun onAppPausedOrExit() {
        timerJob?.cancel()
        timerJob = null
        _uiState.update { it.copy(isTimerRunning = false) }
        flushSessionProgress()
    }

    fun toggleManualPause() {
        val currentlyRunning = _uiState.value.isTimerRunning
        if (currentlyRunning) {
            timerJob?.cancel()
            timerJob = null
            _uiState.update { it.copy(isTimerRunning = false, manuallyPaused = true) }
            flushSessionProgress()
        } else {
            _uiState.update { it.copy(manuallyPaused = false) }
            sessionStartedAtMillis = System.currentTimeMillis()
            sessionStartPage = _uiState.value.currentPageIndex
            startTimerInternal()
        }
    }

    private fun startTimerInternal() {
        if (timerJob?.isActive == true) return
        _uiState.update { it.copy(isTimerRunning = true) }
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                uncommittedSeconds += 1L
                _uiState.update {
                    it.copy(currentSessionSeconds = it.currentSessionSeconds + 1L)
                }
                // Checkpoint every 15 seconds so progress is saved even if killed
                if (uncommittedSeconds >= 15L) {
                    flushSessionProgress()
                }
            }
        }
    }

    private fun flushSessionProgress() {
        val state = _uiState.value
        val book = state.book ?: return
        val secondsToSave = uncommittedSeconds
        if (secondsToSave <= 0L) return
        uncommittedSeconds = 0L

        val pageToSave = state.currentPageIndex
        val startPageToSave = sessionStartPage
        val startedAt = sessionStartedAtMillis

        sessionStartedAtMillis = System.currentTimeMillis()
        sessionStartPage = pageToSave

        persistenceScope.launch {
            runCatching {
                repository.saveReadingSession(
                    bookId = book.id,
                    currentPage = pageToSave,
                    sessionStartPage = startPageToSave,
                    sessionStartedAtMillis = startedAt,
                    elapsedSeconds = secondsToSave
                )
            }
        }
    }

    fun onPageChanged(newPageIndex: Int) {
        val total = _uiState.value.totalPages
        val clamped = newPageIndex.coerceIn(0, (total - 1).coerceAtLeast(0))
        if (clamped == _uiState.value.currentPageIndex) return

        val deltaPages = if (clamped > maxPageReachedInSession) {
            val diff = clamped - maxPageReachedInSession
            maxPageReachedInSession = clamped
            diff
        } else {
            0
        }

        _uiState.update {
            it.copy(
                currentPageIndex = clamped,
                extractedPdfText = null
            )
        }
        viewModelScope.launch {
            repository.updateCurrentPage(bookId, clamped)
            if (deltaPages > 0) {
                repository.recordTodayPagesRead(deltaPages)
            }
        }
    }

    fun getTextForPage(pageIndex: Int): String {
        return contentSession?.getTextPage(pageIndex) ?: ""
    }

    suspend fun renderPdfPage(pageIndex: Int, widthPx: Int): Bitmap? {
        return contentSession?.renderPdfPage(pageIndex, widthPx)
    }

    fun loadSelectableTextForCurrentPdfPage(pageIndex: Int = _uiState.value.currentPageIndex) {
        pdfTextJob?.cancel()
        pdfTextJob = viewModelScope.launch {
            _uiState.update { it.copy(isExtractingPdfText = true) }
            val text = contentSession?.extractPdfPageText(pageIndex).orEmpty()
            _uiState.update {
                it.copy(
                    isExtractingPdfText = false,
                    extractedPdfText = text
                )
            }
        }
    }

    fun setThemeMode(mode: ReaderThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun adjustFontSize(delta: Int) {
        _uiState.update {
            it.copy(fontSizeSp = (it.fontSizeSp + delta).coerceIn(12, 36))
        }
    }

    fun saveNote(quotedText: String, personalNote: String, highlightColor: String) {
        val currentPageOneBased = _uiState.value.currentPageIndex + 1
        viewModelScope.launch {
            repository.addNote(
                bookId = bookId,
                pageNumber = currentPageOneBased,
                quotedText = quotedText,
                personalNote = personalNote,
                highlightColor = highlightColor
            )
        }
    }

    fun updateNote(noteId: Long, quotedText: String, personalNote: String, highlightColor: String) {
        viewModelScope.launch {
            repository.updateNote(noteId, quotedText, personalNote, highlightColor)
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        contentSession?.close()
        super.onCleared()
    }

    class Factory(
        private val bookId: Long,
        private val repository: LibraryRepository,
        private val preferences: ReadingPreferences? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(bookId, repository, preferences) as T
        }
    }
}
