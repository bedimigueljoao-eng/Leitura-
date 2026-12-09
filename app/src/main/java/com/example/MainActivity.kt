package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.alarm.ReadingAlarmScheduler
import com.example.data.local.BookEntity
import com.example.data.local.CronoLivroDatabase
import com.example.data.local.LibraryRepository
import com.example.data.local.ReadingPreferences
import com.example.data.reader.BookFileImporter
import com.example.ui.components.BookGoalDialog
import com.example.ui.components.GoalAndAlarmDialog
import com.example.ui.screens.BookDetailScreen
import com.example.ui.screens.BookProgressScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.ShelfScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.CronoLivroTheme
import com.example.ui.viewmodel.ImportEvent
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.ReaderViewModel
import kotlinx.coroutines.launch
import java.util.Locale

private object Routes {
    const val SHELF = "shelf"
    const val CATEGORIES = "categories"
    const val PROGRESS = "progress"
    const val STATS = "stats"
    const val NOTES = "notes"
    const val BOOK_DETAIL = "book_detail/{bookId}"
    const val READER = "reader/{bookId}?page={page}"

    fun bookDetail(bookId: Long) = "book_detail/$bookId"
    fun reader(bookId: Long, overridePage: Int? = null): String {
        return if (overridePage != null) {
            "reader/$bookId?page=$overridePage"
        } else {
            "reader/$bookId"
        }
    }
}

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelTab(
        route = Routes.SHELF,
        label = "Estante",
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        testTag = "nav_tab_shelf"
    ),
    TopLevelTab(
        route = Routes.CATEGORIES,
        label = "Categorias",
        selectedIcon = Icons.Filled.Category,
        unselectedIcon = Icons.Outlined.Category,
        testTag = "nav_tab_categories"
    ),
    TopLevelTab(
        route = Routes.PROGRESS,
        label = "Progresso",
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_progress"
    ),
    TopLevelTab(
        route = Routes.STATS,
        label = "Tempo",
        selectedIcon = Icons.Filled.Schedule,
        unselectedIcon = Icons.Outlined.Schedule,
        testTag = "nav_tab_stats"
    ),
    TopLevelTab(
        route = Routes.NOTES,
        label = "Apanhados",
        selectedIcon = Icons.Filled.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_tab_notes"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReadingAlarmScheduler.createNotificationChannel(this)
        ReadingAlarmScheduler.rescheduleIfEnabled(this)
        enableEdgeToEdge()
        setContent {
            CronoLivroTheme {
                CronoLivroApp()
            }
        }
    }
}

@Composable
fun CronoLivroApp() {
    val context = LocalContext.current
    val repository = remember(context) {
        val db = CronoLivroDatabase.getInstance(context)
        LibraryRepository(db.bookDao(), BookFileImporter(context))
    }
    val preferences = remember(context) { ReadingPreferences(context) }
    val libraryViewModel: LibraryViewModel = viewModel(
        factory = LibraryViewModel.Factory(repository, preferences)
    )

    val books by libraryViewModel.books.collectAsStateWithLifecycle()
    val totalReadingSeconds by libraryViewModel.totalReadingSeconds.collectAsStateWithLifecycle()
    val todayPagesRead by libraryViewModel.todayPagesRead.collectAsStateWithLifecycle()
    val goalAndAlarmSettings by libraryViewModel.goalAndAlarmSettings.collectAsStateWithLifecycle()
    val allNotes by libraryViewModel.allNotes.collectAsStateWithLifecycle()
    val statsState by libraryViewModel.statsState.collectAsStateWithLifecycle()
    val isImporting by libraryViewModel.isImporting.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in setOf(
        Routes.SHELF,
        Routes.CATEGORIES,
        Routes.PROGRESS,
        Routes.STATS,
        Routes.NOTES
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showGoalAndAlarmDialog by remember { mutableStateOf(false) }
    var bookForGoalDialog by remember { mutableStateOf<BookEntity?>(null) }
    var pendingTestNotification by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingTestNotification) {
                pendingTestNotification = false
                ReadingAlarmScheduler.showReadingNotification(
                    context = context,
                    title = "Hora da leitura — CronoLivro",
                    body = "Os seus avisos de leitura estão ativos e funcionarão mesmo com a app fechada."
                )
            }
        } else {
            pendingTestNotification = false
            scope.launch {
                snackbarHostState.showSnackbar("Permita notificações nas definições para receber o alarme com a aplicação fechada.")
            }
        }
    }

    val bookPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            libraryViewModel.importBook(uri)
        }
    }

    LaunchedEffect(libraryViewModel) {
        libraryViewModel.importEvents.collect { event ->
            when (event) {
                is ImportEvent.Success -> {
                    snackbarHostState.showSnackbar("Livro guardado: ${event.book.title}")
                }
                is ImportEvent.Error -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    val openPicker = {
        bookPickerLauncher.launch(
            arrayOf(
                "application/pdf",
                "application/epub+zip",
                "text/plain",
                "application/octet-stream"
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = if (showTopLevelNav) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 11.sp
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_LEVEL_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.SHELF
                    ) {
                        composable(Routes.SHELF) {
                            ShelfScreen(
                                books = books,
                                totalReadingSeconds = totalReadingSeconds,
                                isImporting = isImporting,
                                onImportBookClick = openPicker,
                                onOpenStats = {
                                    navController.navigate(Routes.STATS) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onOpenReader = { bookId ->
                                    navController.navigate(Routes.reader(bookId))
                                },
                                onOpenBookDetail = { bookId ->
                                    navController.navigate(Routes.bookDetail(bookId))
                                },
                                onUpdateBookMetadata = { id, title, author, category ->
                                    libraryViewModel.updateBookMetadata(id, title, author, category)
                                },
                                onDeleteBook = { book ->
                                    libraryViewModel.deleteBook(book)
                                },
                                todayPagesRead = todayPagesRead,
                                goalAndAlarmSettings = goalAndAlarmSettings,
                                onOpenGoalAndAlarm = { showGoalAndAlarmDialog = true },
                                onOpenBookGoal = { book -> bookForGoalDialog = book }
                            )
                        }

                        composable(Routes.CATEGORIES) {
                            CategoriesScreen(
                                books = books,
                                onOpenReader = { bookId ->
                                    navController.navigate(Routes.reader(bookId))
                                },
                                onOpenBookDetail = { bookId ->
                                    navController.navigate(Routes.bookDetail(bookId))
                                },
                                onUpdateCategory = { bookId, category ->
                                    libraryViewModel.updateBookCategory(bookId, category)
                                },
                                onImportBookClick = openPicker
                            )
                        }

                        composable(Routes.PROGRESS) {
                            BookProgressScreen(
                                books = books,
                                onOpenReader = { bookId ->
                                    navController.navigate(Routes.reader(bookId))
                                },
                                onOpenBookDetail = { bookId ->
                                    navController.navigate(Routes.bookDetail(bookId))
                                },
                                onOpenBookGoal = { book -> bookForGoalDialog = book }
                            )
                        }

                        composable(Routes.NOTES) {
                            NotesScreen(
                                notesWithBook = allNotes,
                                books = books,
                                onOpenReaderAtPage = { bookId, pageZeroBased ->
                                    navController.navigate(Routes.reader(bookId, pageZeroBased))
                                },
                                onUpdateNote = { id, quoted, personal, color ->
                                    libraryViewModel.updateNote(id, quoted, personal, color)
                                },
                                onDeleteNote = { id ->
                                    libraryViewModel.deleteNote(id)
                                },
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(Routes.STATS) {
                            StatsScreen(
                                stats = statsState,
                                onOpenBookProgress = {
                                    navController.navigate(Routes.PROGRESS) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                goalAndAlarmSettings = goalAndAlarmSettings,
                                onOpenGoalAndAlarm = { showGoalAndAlarmDialog = true }
                            )
                        }

                        composable(
                            route = Routes.BOOK_DETAIL,
                            arguments = listOf(navArgument("bookId") { type = NavType.LongType })
                        ) { entry ->
                            val bookId = entry.arguments?.getLong("bookId") ?: 0L
                            val book by repository.observeBookById(bookId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            val notes by repository.observeNotesForBook(bookId)
                                .collectAsStateWithLifecycle(initialValue = emptyList())

                            BookDetailScreen(
                                book = book,
                                totalReadingSecondsAllBooks = totalReadingSeconds,
                                notes = notes,
                                onBack = { navController.popBackStack() },
                                onOpenReader = { id ->
                                    navController.navigate(Routes.reader(id))
                                },
                                onOpenReaderAtPage = { id, pageZeroBased ->
                                    navController.navigate(Routes.reader(id, pageZeroBased))
                                },
                                onUpdateCategory = { id, category ->
                                    libraryViewModel.updateBookCategory(id, category)
                                },
                                onAddNote = { pageNumber, quoted, personal, color ->
                                    scope.launch {
                                        repository.addNote(bookId, pageNumber, quoted, personal, color)
                                    }
                                },
                                onUpdateNote = { noteId, quoted, personal, color ->
                                    libraryViewModel.updateNote(noteId, quoted, personal, color)
                                },
                                onDeleteNote = { noteId ->
                                    libraryViewModel.deleteNote(noteId)
                                },
                                onUpdateBookGoal = { id, dailyPages, targetFinishMillis ->
                                    libraryViewModel.updateBookGoal(id, dailyPages, targetFinishMillis)
                                }
                            )
                        }

                        composable(
                            route = Routes.READER,
                            arguments = listOf(
                                navArgument("bookId") { type = NavType.LongType },
                                navArgument("page") {
                                    type = NavType.IntType
                                    defaultValue = -1
                                }
                            )
                        ) { entry ->
                            val bookId = entry.arguments?.getLong("bookId") ?: 0L
                            val pageArg = entry.arguments?.getInt("page") ?: -1
                            val overridePage = if (pageArg >= 0) pageArg else null

                            val readerViewModel: ReaderViewModel = viewModel(
                                key = "reader_$bookId",
                                factory = ReaderViewModel.Factory(bookId, repository, preferences)
                            )

                            ReaderScreen(
                                viewModel = readerViewModel,
                                initialOverridePage = overridePage,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGoalAndAlarmDialog) {
        GoalAndAlarmDialog(
            initialSettings = goalAndAlarmSettings,
            todayPagesRead = todayPagesRead,
            onDismiss = { showGoalAndAlarmDialog = false },
            onTestNotification = {
                if (ReadingAlarmScheduler.hasNotificationPermission(context)) {
                    ReadingAlarmScheduler.showReadingNotification(
                        context = context,
                        title = "Hora da leitura — CronoLivro",
                        body = "Lembrete de teste ativo! Receberá este aviso às ${goalAndAlarmSettings.formattedAlarmTime} mesmo com a app fechada."
                    )
                    scope.launch {
                        snackbarHostState.showSnackbar("Aviso de teste enviado!")
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pendingTestNotification = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onSave = { dailyPages, alarmEnabled, hour, minute ->
                libraryViewModel.updateDailyGoal(dailyPages)
                libraryViewModel.updateAlarm(alarmEnabled, hour, minute)
                if (alarmEnabled) {
                    ReadingAlarmScheduler.scheduleDailyAlarm(context, hour, minute)
                    if (!ReadingAlarmScheduler.hasNotificationPermission(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    val formatted = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
                    scope.launch {
                        snackbarHostState.showSnackbar("Alarme definido para $formatted — será avisado mesmo com a app fechada.")
                    }
                } else {
                    ReadingAlarmScheduler.cancelAlarm(context)
                    scope.launch {
                        snackbarHostState.showSnackbar("Meta atualizada ($dailyPages págs./dia). Alarme desativado.")
                    }
                }
                showGoalAndAlarmDialog = false
            }
        )
    }

    bookForGoalDialog?.let { targetBook ->
        BookGoalDialog(
            book = targetBook,
            onDismiss = { bookForGoalDialog = null },
            onSave = { dailyPages, targetFinishMillis ->
                libraryViewModel.updateBookGoal(targetBook.id, dailyPages, targetFinishMillis)
                bookForGoalDialog = null
                scope.launch {
                    val msg = if (dailyPages > 0) "Meta de leitura guardada para \"${targetBook.title}\"!" else "Meta do livro removida."
                    snackbarHostState.showSnackbar(msg)
                }
            }
        )
    }
}
