package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookEntity
import com.example.data.local.BookNoteWithBook
import com.example.data.local.LibraryRepository
import com.example.data.local.ReadingGoalAndAlarmSettings
import com.example.data.local.ReadingPreferences
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ImportEvent {
    data class Success(val book: BookEntity) : ImportEvent
    data class Error(val message: String) : ImportEvent
}

data class StatsUiState(
    val totalSecondsAllTime: Long = 0L,
    val todaySeconds: Long = 0L,
    val weekSeconds: Long = 0L,
    val todayPagesRead: Int = 0,
    val totalPagesRead: Int = 0,
    val completedBooksCount: Int = 0,
    val activeBooksCount: Int = 0,
    val books: List<BookEntity> = emptyList()
)

class LibraryViewModel(
    private val repository: LibraryRepository,
    private val preferences: ReadingPreferences? = null
) : ViewModel() {

    val books: StateFlow<List<BookEntity>> = repository.allBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalReadingSeconds: StateFlow<Long> = repository.totalReadingSeconds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val todayPagesRead: StateFlow<Int> = repository.observeTodayPagesRead()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val goalAndAlarmSettings: StateFlow<ReadingGoalAndAlarmSettings> =
        preferences?.settings ?: MutableStateFlow(ReadingGoalAndAlarmSettings()).asStateFlow()

    val allNotes: StateFlow<List<BookNoteWithBook>> = repository.allNotesWithBook
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statsState: StateFlow<StatsUiState> = combine(
        repository.allBooks,
        repository.totalReadingSeconds,
        repository.observeTodayReadingSeconds(),
        repository.observeWeekReadingSeconds(),
        repository.observeTodayPagesRead()
    ) { bookList, totalSecs, todaySecs, weekSecs, pagesToday ->
        StatsUiState(
            totalSecondsAllTime = totalSecs,
            todaySeconds = todaySecs,
            weekSeconds = weekSecs,
            todayPagesRead = pagesToday,
            totalPagesRead = bookList.sumOf { it.pagesReadCount },
            completedBooksCount = bookList.count { it.isCompleted },
            activeBooksCount = bookList.count { it.isReadingNow },
            books = bookList
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsUiState())

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _importEvents = MutableSharedFlow<ImportEvent>()
    val importEvents = _importEvents.asSharedFlow()

    fun importBook(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val result = repository.importBook(uri)
            _isImporting.value = false
            result.onSuccess { book ->
                _importEvents.emit(ImportEvent.Success(book))
            }.onFailure { err ->
                _importEvents.emit(
                    ImportEvent.Error(err.message ?: "Não foi possível importar este livro.")
                )
            }
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            repository.deleteBook(book)
        }
    }

    fun updateBookMetadata(bookId: Long, title: String, author: String, category: String) {
        viewModelScope.launch {
            if (title.isNotBlank()) {
                repository.updateBookMetadata(
                    bookId = bookId,
                    title = title,
                    author = author.ifBlank { "Autor local" },
                    category = category
                )
            }
        }
    }

    fun updateBookCategory(bookId: Long, category: String) {
        viewModelScope.launch {
            repository.updateBookCategory(bookId, category)
        }
    }

    fun updateDailyGoal(pages: Int) {
        preferences?.setDailyPagesGoal(pages)
    }

    fun updateAlarm(enabled: Boolean, hour: Int, minute: Int) {
        preferences?.setAlarm(enabled, hour, minute)
    }

    fun updateBookGoal(bookId: Long, dailyPages: Int, targetFinishDateMillis: Long?) {
        viewModelScope.launch {
            repository.updateBookGoal(bookId, dailyPages, targetFinishDateMillis)
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    fun updateNote(noteId: Long, quotedText: String, personalNote: String, highlightColor: String) {
        viewModelScope.launch {
            repository.updateNote(noteId, quotedText, personalNote, highlightColor)
        }
    }

    class Factory(
        private val repository: LibraryRepository,
        private val preferences: ReadingPreferences? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository, preferences) as T
        }
    }
}
