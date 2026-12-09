package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BookNoteEntity
import com.example.ui.components.AddOrEditNoteSheet
import com.example.ui.components.NoteCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LoraReaderFamily
import com.example.ui.theme.ReaderNightBg
import com.example.ui.theme.ReaderNightInk
import com.example.ui.theme.ReaderPaperBg
import com.example.ui.theme.ReaderPaperInk
import com.example.ui.theme.ReaderSepiaBg
import com.example.ui.theme.ReaderSepiaInk
import com.example.ui.viewmodel.ReaderThemeMode
import com.example.ui.viewmodel.ReaderUiState
import com.example.ui.viewmodel.ReaderViewModel
import com.example.util.TimeFormatters
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    initialOverridePage: Int? = null,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val notes by viewModel.bookNotes.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Automatic stopwatch tied to lifecycle + screen exit
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed()
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppPausedOrExit()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onAppPausedOrExit()
        }
    }

    BackHandler {
        viewModel.onAppPausedOrExit()
        onNavigateBack()
    }

    val (readerBg, readerInk) = when (uiState.themeMode) {
        ReaderThemeMode.PAPER -> ReaderPaperBg to ReaderPaperInk
        ReaderThemeMode.SEPIA -> ReaderSepiaBg to ReaderSepiaInk
        ReaderThemeMode.NIGHT -> ReaderNightBg to ReaderNightInk
    }
    val animatedBg by animateColorAsState(readerBg, label = "readerBg")
    val animatedInk by animateColorAsState(readerInk, label = "readerInk")

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var showAddNoteSheet by remember { mutableStateOf(false) }
    var prefillQuoteForNote by remember { mutableStateOf("") }
    var noteBeingEdited by remember { mutableStateOf<BookNoteEntity?>(null) }
    var showBookNotesSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showPdfTextSheet by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var pdfZoomScale by remember { mutableFloatStateOf(1f) }
    var notifiedDailyGoalReached by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.todayPagesRead, uiState.dailyPagesGoal) {
        if (uiState.dailyPagesGoal > 0 &&
            uiState.todayPagesRead >= uiState.dailyPagesGoal &&
            !notifiedDailyGoalReached
        ) {
            notifiedDailyGoalReached = true
            snackbarHostState.showSnackbar("Parabéns! Atingiu a meta de hoje (${uiState.dailyPagesGoal} págs.)!")
        }
    }

    Scaffold(
        containerColor = animatedBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .statusBarsPadding()
                                .padding(8.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("reader_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = animatedInk
                            )
                        }
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("A abrir livro na última página...", color = animatedInk)
                        }
                    }
                }
                uiState.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = uiState.errorMessage ?: "Erro ao abrir livro.",
                                style = MaterialTheme.typography.titleMedium,
                                color = animatedInk,
                                textAlign = TextAlign.Center
                            )
                            Button(onClick = onNavigateBack) {
                                Text("Voltar à estante")
                            }
                        }
                    }
                }
                else -> {
                    val startPage = remember(uiState.book?.id) {
                        val base = initialOverridePage ?: uiState.currentPageIndex
                        base.coerceIn(0, (uiState.totalPages - 1).coerceAtLeast(0))
                    }
                    LaunchedEffect(startPage) {
                        if (initialOverridePage != null && initialOverridePage != uiState.currentPageIndex) {
                            viewModel.onPageChanged(startPage)
                        }
                    }

                    val pagerState = rememberPagerState(
                        initialPage = startPage,
                        pageCount = { uiState.totalPages }
                    )

                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.settledPage }.collect { page ->
                            viewModel.onPageChanged(page)
                            pdfZoomScale = 1f
                        }
                    }

                    val isPdf = uiState.book?.format == "PDF"

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isCompactHeightLandscape = maxHeight < 480.dp && maxWidth > maxHeight

                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(visible = !isFullscreen) {
                                ReaderTopBar(
                                    uiState = uiState,
                                    notesCount = notes.size,
                                    isCompact = isCompactHeightLandscape,
                                    inkColor = animatedInk,
                                    bgColor = animatedBg,
                                    onBack = {
                                        viewModel.onAppPausedOrExit()
                                        onNavigateBack()
                                    },
                                    onToggleTimer = { viewModel.toggleManualPause() },
                                    onOpenPdfText = {
                                        viewModel.loadSelectableTextForCurrentPdfPage(pagerState.currentPage)
                                        showPdfTextSheet = true
                                    },
                                    onOpenNotesList = { showBookNotesSheet = true },
                                    onOpenAppearance = { showAppearanceSheet = true },
                                    onToggleFullscreen = { isFullscreen = true }
                                )
                            }

                            // Book Page Content
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                userScrollEnabled = !isPdf || pdfZoomScale <= 1.02f,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) { pageIndex ->
                                val isActivePage = pageIndex == pagerState.currentPage
                                if (isPdf) {
                                    PdfPageView(
                                        pageIndex = pageIndex,
                                        externalScale = if (isActivePage) pdfZoomScale else 1f,
                                        onScaleChanged = { newScale ->
                                            if (isActivePage) {
                                                pdfZoomScale = newScale
                                            }
                                        },
                                        renderPage = { idx, width -> viewModel.renderPdfPage(idx, width) }
                                    )
                                } else {
                                    TextPageView(
                                        text = viewModel.getTextForPage(pageIndex),
                                        fontSizeSp = uiState.fontSizeSp,
                                        isLandscape = isCompactHeightLandscape,
                                        inkColor = animatedInk,
                                        onPinchFontDelta = { delta -> viewModel.adjustFontSize(delta) }
                                    )
                                }
                            }

                            // Bottom Control Bar
                            AnimatedVisibility(visible = !isFullscreen) {
                                ReaderBottomBar(
                                    currentPageZeroBased = pagerState.currentPage,
                                    totalPages = uiState.totalPages,
                                    isPdf = isPdf,
                                    pdfZoomScale = pdfZoomScale,
                                    fontSizeSp = uiState.fontSizeSp,
                                    isCompactLandscape = isCompactHeightLandscape,
                                    inkColor = animatedInk,
                                    bgColor = animatedBg,
                                    onPreviousPage = {
                                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                        scope.launch { pagerState.animateScrollToPage(prev) }
                                    },
                                    onNextPage = {
                                        val next = (pagerState.currentPage + 1).coerceAtMost(uiState.totalPages - 1)
                                        scope.launch { pagerState.animateScrollToPage(next) }
                                    },
                                    onJumpToPage = { target ->
                                        scope.launch { pagerState.scrollToPage(target) }
                                    },
                                    onZoomOut = {
                                        if (isPdf) {
                                            pdfZoomScale = (pdfZoomScale - 0.35f).coerceIn(1f, 4f)
                                        } else {
                                            viewModel.adjustFontSize(-2)
                                        }
                                    },
                                    onZoomReset = {
                                        if (isPdf) {
                                            pdfZoomScale = if (pdfZoomScale > 1.05f) 1f else 1.75f
                                        } else {
                                            viewModel.adjustFontSize(18 - uiState.fontSizeSp)
                                        }
                                    },
                                    onZoomIn = {
                                        if (isPdf) {
                                            pdfZoomScale = (pdfZoomScale + 0.35f).coerceIn(1f, 4f)
                                        } else {
                                            viewModel.adjustFontSize(+2)
                                        }
                                    },
                                    onAddNoteClick = {
                                        prefillQuoteForNote = ""
                                        showAddNoteSheet = true
                                    }
                                )
                            }
                        }

                        if (isFullscreen) {
                            Surface(
                                shape = CircleShape,
                                color = bgColorOrDefault(animatedBg).copy(alpha = 0.88f),
                                tonalElevation = 4.dp,
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.dp, animatedInk.copy(alpha = 0.2f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(12.dp)
                            ) {
                                IconButton(
                                    onClick = { isFullscreen = false },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("reader_exit_fullscreen_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FullscreenExit,
                                        contentDescription = "Mostrar controlos de leitura",
                                        tint = animatedInk
                                    )
                                }
                            }
                        }
                    }

                    if (showPdfTextSheet) {
                        PdfSelectableTextSheet(
                            pageNumber = pagerState.currentPage + 1,
                            isLoading = uiState.isExtractingPdfText,
                            extractedText = uiState.extractedPdfText.orEmpty(),
                            existingNotes = notes,
                            onDismiss = { showPdfTextSheet = false },
                            onUseInNewNote = { text ->
                                showPdfTextSheet = false
                                prefillQuoteForNote = text
                                showAddNoteSheet = true
                            },
                            onAppendToExistingNote = { existingNote, textToAppend ->
                                showPdfTextSheet = false
                                val mergedQuote = if (existingNote.quotedText.isBlank()) {
                                    textToAppend
                                } else {
                                    "${existingNote.quotedText}\n\n$textToAppend"
                                }
                                noteBeingEdited = existingNote.copy(quotedText = mergedQuote)
                            },
                            onCopiedNotice = {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Texto copiado! Pode colar numa nota nova ou existente.")
                                }
                            }
                        )
                    }

                    if (showBookNotesSheet) {
                        BookNotesDrawerSheet(
                            bookTitle = uiState.book?.title.orEmpty(),
                            notes = notes,
                            clipboardText = clipboard.getText()?.text?.trim().orEmpty(),
                            onDismiss = { showBookNotesSheet = false },
                            onAddNew = {
                                showBookNotesSheet = false
                                prefillQuoteForNote = ""
                                showAddNoteSheet = true
                            },
                            onCopy = { note ->
                                val text = listOf(note.quotedText, note.personalNote)
                                    .filter { it.isNotBlank() }
                                    .joinToString("\n\n")
                                clipboard.setText(AnnotatedString(text))
                                scope.launch { snackbarHostState.showSnackbar("Apanhado copiado!") }
                            },
                            onPasteClipboardToNote = { note, clip ->
                                showBookNotesSheet = false
                                val mergedQuote = if (note.quotedText.isBlank()) {
                                    clip
                                } else {
                                    "${note.quotedText}\n\n$clip"
                                }
                                noteBeingEdited = note.copy(quotedText = mergedQuote)
                            },
                            onEdit = { note ->
                                showBookNotesSheet = false
                                noteBeingEdited = note
                            },
                            onDelete = { note -> viewModel.deleteNote(note.id) },
                            onJumpToPage = { pageZeroBased ->
                                showBookNotesSheet = false
                                scope.launch { pagerState.animateScrollToPage(pageZeroBased) }
                            }
                        )
                    }

                    if (showAppearanceSheet) {
                        ReaderAppearanceSheet(
                            currentTheme = uiState.themeMode,
                            fontSizeSp = uiState.fontSizeSp,
                            pdfZoomScale = pdfZoomScale,
                            isPdf = uiState.book?.format == "PDF",
                            onSelectTheme = { viewModel.setThemeMode(it) },
                            onAdjustFont = { viewModel.adjustFontSize(it) },
                            onAdjustPdfZoom = { delta ->
                                pdfZoomScale = (pdfZoomScale + delta).coerceIn(1f, 4f)
                            },
                            onResetPdfZoom = { pdfZoomScale = 1f },
                            onDismiss = { showAppearanceSheet = false }
                        )
                    }
                }
            }
        }
    }

    if (showAddNoteSheet) {
        AddOrEditNoteSheet(
            pageNumber = uiState.currentPageIndex + 1,
            initialQuotedText = prefillQuoteForNote,
            onDismiss = { showAddNoteSheet = false },
            onSave = { quoted, personal, color ->
                viewModel.saveNote(quoted, personal, color)
                showAddNoteSheet = false
                scope.launch { snackbarHostState.showSnackbar("Apanhado guardado na pág. ${uiState.currentPageIndex + 1}!") }
            }
        )
    }

    noteBeingEdited?.let { note ->
        AddOrEditNoteSheet(
            pageNumber = note.pageNumber,
            initialQuotedText = note.quotedText,
            initialPersonalNote = note.personalNote,
            initialColor = note.highlightColor,
            isEditing = true,
            onDismiss = { noteBeingEdited = null },
            onSave = { quoted, personal, color ->
                viewModel.updateNote(note.id, quoted, personal, color)
                noteBeingEdited = null
            }
        )
    }
}

private fun bgColorOrDefault(color: Color): Color = color

@Composable
private fun ReaderTopBar(
    uiState: ReaderUiState,
    notesCount: Int,
    isCompact: Boolean,
    inkColor: Color,
    bgColor: Color,
    onBack: () -> Unit,
    onToggleTimer: () -> Unit,
    onOpenPdfText: () -> Unit,
    onOpenNotesList: () -> Unit,
    onOpenAppearance: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    val goalSuffix = if (uiState.dailyPagesGoal > 0) {
        " • Meta: ${uiState.todayPagesRead}/${uiState.dailyPagesGoal}"
    } else {
        ""
    }
    Surface(
        color = bgColor.copy(alpha = 0.96f),
        tonalElevation = 1.dp,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = if (isCompact) 2.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reader_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Sair do livro",
                    tint = inkColor
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.book?.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = inkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Livro: ${TimeFormatters.formatStopwatch(uiState.liveBookTotalSeconds)} • Geral: ${TimeFormatters.formatStopwatch(uiState.liveGlobalTotalSeconds)}$goalSuffix",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = inkColor.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Live Automatic Stopwatch Pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (uiState.isTimerRunning) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onToggleTimer)
                    .testTag("reader_timer_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (uiState.isTimerRunning) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                }
                            )
                    )
                    Text(
                        text = TimeFormatters.formatStopwatch(uiState.currentSessionSeconds),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = if (uiState.isTimerRunning) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    )
                    Icon(
                        imageVector = if (uiState.isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (uiState.isTimerRunning) "Pausar cronómetro" else "Retomar cronómetro",
                        tint = if (uiState.isTimerRunning) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (uiState.book?.format == "PDF") {
                IconButton(
                    onClick = onOpenPdfText,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reader_pdf_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.TextFields,
                        contentDescription = "Extrair texto da página para copiar",
                        tint = inkColor
                    )
                }
            }

            IconButton(
                onClick = onOpenNotesList,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reader_notes_list_button")
            ) {
                BadgedBox(
                    badge = {
                        if (notesCount > 0) {
                            Badge { Text(notesCount.toString()) }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmarks,
                        contentDescription = "Ver apanhados do livro",
                        tint = inkColor
                    )
                }
            }

            IconButton(
                onClick = onOpenAppearance,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Aparência e zoom da leitura",
                    tint = inkColor
                )
            }

            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reader_fullscreen_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Fullscreen,
                    contentDescription = "Modo ecrã inteiro",
                    tint = inkColor
                )
            }
        }
    }
}

@Composable
private fun TextPageView(
    text: String,
    fontSizeSp: Int,
    isLandscape: Boolean,
    inkColor: Color,
    onPinchFontDelta: (Int) -> Unit
) {
    val scrollState = rememberScrollState()
    var accumulatedZoom by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            if (zoomChange != 1f) {
                                accumulatedZoom *= zoomChange
                                if (accumulatedZoom >= 1.12f) {
                                    onPinchFontDelta(2)
                                    accumulatedZoom = 1f
                                } else if (accumulatedZoom <= 0.88f) {
                                    onPinchFontDelta(-2)
                                    accumulatedZoom = 1f
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    accumulatedZoom = 1f
                }
            },
        contentAlignment = Alignment.TopCenter
    ) {
        SelectionContainer(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .widthIn(max = if (isLandscape) 860.dp else 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(
                        horizontal = if (isLandscape) 32.dp else 22.dp,
                        vertical = if (isLandscape) 14.dp else 20.dp
                    )
            ) {
                Text(
                    text = text,
                    fontFamily = LoraReaderFamily,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.56f).sp,
                    color = inkColor
                )
            }
        }
    }
}

@Composable
private fun PdfPageView(
    pageIndex: Int,
    externalScale: Float,
    onScaleChanged: (Float) -> Unit,
    renderPage: suspend (Int, Int) -> Bitmap?
) {
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
    var scale by remember(pageIndex) { mutableFloatStateOf(1f) }
    var offsetX by remember(pageIndex) { mutableFloatStateOf(0f) }
    var offsetY by remember(pageIndex) { mutableFloatStateOf(0f) }

    LaunchedEffect(externalScale) {
        if (kotlin.math.abs(externalScale - scale) > 0.01f) {
            scale = externalScale.coerceIn(1f, 4f)
            if (scale <= 1.02f) {
                offsetX = 0f
                offsetY = 0f
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(pageIndex) {
                detectTapGestures(
                    onDoubleTap = {
                        val next = if (scale > 1.15f) 1f else 2.2f
                        scale = next
                        offsetX = 0f
                        offsetY = 0f
                        onScaleChanged(next)
                    }
                )
            }
            .pointerInput(pageIndex) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val maxOffsetX = ((size.width * (scale - 1f)) / 2f).coerceAtLeast(0f)
                        val maxOffsetY = ((size.height * (scale - 1f)) / 2f).coerceAtLeast(0f)

                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                            scale = newScale
                            onScaleChanged(newScale)
                            if (newScale <= 1.02f) {
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                val nextMaxX = ((size.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                val nextMaxY = ((size.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                offsetX = (offsetX + panChange.x).coerceIn(-nextMaxX, nextMaxX)
                                offsetY = (offsetY + panChange.y).coerceIn(-nextMaxY, nextMaxY)
                            }
                            event.changes.forEach { it.consume() }
                        } else if (scale > 1.02f && pressedCount == 1) {
                            val panChange = event.calculatePan()
                            if (panChange != androidx.compose.ui.geometry.Offset.Zero) {
                                offsetX = (offsetX + panChange.x).coerceIn(-maxOffsetX, maxOffsetX)
                                offsetY = (offsetY + panChange.y).coerceIn(-maxOffsetY, maxOffsetY)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(800)
        val heightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(600)

        LaunchedEffect(pageIndex, widthPx, heightPx) {
            bitmap = renderPage(pageIndex, maxOf(widthPx, heightPx))
        }

        val currentBmp = bitmap
        if (currentBmp == null) {
            CircularProgressIndicator()
        } else {
            Image(
                bitmap = currentBmp.asImageBitmap(),
                contentDescription = "Página ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offsetX
                        translationY = offsetY
                    }
            )
        }
    }
}

@Composable
private fun ReaderBottomBar(
    currentPageZeroBased: Int,
    totalPages: Int,
    isPdf: Boolean,
    pdfZoomScale: Float,
    fontSizeSp: Int,
    isCompactLandscape: Boolean,
    inkColor: Color,
    bgColor: Color,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onZoomOut: () -> Unit,
    onZoomReset: () -> Unit,
    onZoomIn: () -> Unit,
    onAddNoteClick: () -> Unit
) {
    val safeTotal = totalPages.coerceAtLeast(1)
    val pageOneBased = (currentPageZeroBased + 1).coerceIn(1, safeTotal)
    val remaining = (safeTotal - pageOneBased).coerceAtLeast(0)
    val percent = ((pageOneBased.toFloat() / safeTotal.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    val zoomLabel = if (isPdf) "${(pdfZoomScale * 100f).roundToInt()}%" else "${fontSizeSp}pt"

    Surface(
        color = bgColor.copy(alpha = 0.96f),
        tonalElevation = 2.dp,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    horizontal = 12.dp,
                    vertical = if (isCompactLandscape) 4.dp else 8.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 2.dp else 4.dp)
        ) {
            if (!isCompactLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (safeTotal > 1) {
                        Slider(
                            value = currentPageZeroBased.toFloat(),
                            onValueChange = { onJumpToPage(it.roundToInt()) },
                            valueRange = 0f..(safeTotal - 1).toFloat(),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    ReaderZoomPill(
                        zoomLabel = zoomLabel,
                        inkColor = inkColor,
                        onZoomOut = onZoomOut,
                        onZoomReset = onZoomReset,
                        onZoomIn = onZoomIn
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    IconButton(
                        onClick = onPreviousPage,
                        enabled = currentPageZeroBased > 0,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Página anterior",
                            tint = inkColor
                        )
                    }
                    Column {
                        Text(
                            text = "Pág. $pageOneBased / $safeTotal ($percent%)",
                            style = MaterialTheme.typography.labelLarge,
                            color = inkColor,
                            maxLines = 1
                        )
                        if (!isCompactLandscape) {
                            Text(
                                text = if (remaining == 0) "Concluído ($pageOneBased)" else "Faltam $remaining págs.",
                                style = MaterialTheme.typography.labelSmall,
                                color = inkColor.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(
                        onClick = onNextPage,
                        enabled = currentPageZeroBased < safeTotal - 1,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Próxima página",
                            tint = inkColor
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isCompactLandscape) {
                        ReaderZoomPill(
                            zoomLabel = zoomLabel,
                            inkColor = inkColor,
                            onZoomOut = onZoomOut,
                            onZoomReset = onZoomReset,
                            onZoomIn = onZoomIn
                        )
                    }

                    FilledTonalButton(
                        onClick = onAddNoteClick,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = if (isCompactLandscape) 12.dp else 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reader_save_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = "Guardar apanhado",
                            modifier = Modifier.size(18.dp)
                        )
                        if (!isCompactLandscape) {
                            Spacer(Modifier.width(6.dp))
                            Text("Apanhado")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderZoomPill(
    zoomLabel: String,
    inkColor: Color,
    onZoomOut: () -> Unit,
    onZoomReset: () -> Unit,
    onZoomIn: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = inkColor.copy(alpha = 0.08f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            IconButton(
                onClick = onZoomOut,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("reader_zoom_out_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Diminuir página",
                    tint = inkColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = zoomLabel,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = inkColor,
                modifier = Modifier
                    .clickable(onClick = onZoomReset)
                    .padding(horizontal = 4.dp, vertical = 10.dp)
                    .testTag("reader_zoom_label")
            )
            IconButton(
                onClick = onZoomIn,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("reader_zoom_in_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Aumentar página",
                    tint = inkColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfSelectableTextSheet(
    pageNumber: Int,
    isLoading: Boolean,
    extractedText: String,
    existingNotes: List<BookNoteEntity>,
    onDismiss: () -> Unit,
    onUseInNewNote: (String) -> Unit,
    onAppendToExistingNote: (BookNoteEntity, String) -> Unit,
    onCopiedNotice: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val initialClipboardText = remember { clipboard.getText()?.text?.trim().orEmpty() }
    var pickingExistingNote by remember { mutableStateOf(false) }

    fun resolvePreferredText(): String {
        val currentClip = clipboard.getText()?.text?.trim().orEmpty()
        return if (currentClip.isNotBlank() && currentClip != initialClipboardText) {
            currentClip
        } else {
            extractedText
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pickingExistingNote) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Escolher nota existente",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(onClick = { pickingExistingNote = false }) {
                        Text("Voltar")
                    }
                }
                Text(
                    text = "Toque na nota onde deseja acrescentar o texto copiado desta página:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(existingNotes, key = { it.id }) { note ->
                        val preview = note.quotedText.ifBlank { note.personalNote }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAppendToExistingNote(note, resolvePreferredText())
                                }
                                .testTag("pick_existing_note_${note.id}"),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Página ${note.pageNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = preview.ifBlank { "(Nota sem texto)" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Texto da página $pageNumber",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Fechar")
                    }
                }
                Text(
                    text = "Selecione uma frase para copiar ou grave o texto diretamente numa nota nova ou existente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (extractedText.isBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Esta página PDF não contém texto selecionável extraível (pode ser uma imagem digitalizada). Pode escrever a citação manualmente na sua nota.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    ) {
                        SelectionContainer(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = extractedText,
                                    fontFamily = LoraReaderFamily,
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(extractedText))
                                onCopiedNotice()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pdf_copy_all_button")
                        ) {
                            Text("Copiar tudo")
                        }
                        Button(
                            onClick = { onUseInNewNote(resolvePreferredText()) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pdf_new_note_button")
                        ) {
                            Text("Nova nota")
                        }
                    }
                    if (existingNotes.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { pickingExistingNote = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_save_to_existing_note_button")
                        ) {
                            Text("Gravar numa nota existente (${existingNotes.size})")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookNotesDrawerSheet(
    bookTitle: String,
    notes: List<BookNoteEntity>,
    clipboardText: String,
    onDismiss: () -> Unit,
    onAddNew: () -> Unit,
    onCopy: (BookNoteEntity) -> Unit,
    onPasteClipboardToNote: (BookNoteEntity, String) -> Unit,
    onEdit: (BookNoteEntity) -> Unit,
    onDelete: (BookNoteEntity) -> Unit,
    onJumpToPage: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Apanhados do livro",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = bookTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onDismiss) {
                        Text("Fechar")
                    }
                    Button(onClick = onAddNew) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Novo")
                    }
                }
            }

            if (notes.isNotEmpty() && clipboardText.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "Tem texto copiado na área de transferência. Toque em \"Colar nesta nota\" ou no lápis para guardar numa nota existente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (notes.isEmpty()) {
                Text(
                    text = "Ainda não guardou nenhum apanhado neste livro.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            NoteCard(
                                note = note,
                                onCopy = { onCopy(note) },
                                onEdit = { onEdit(note) },
                                onDelete = { onDelete(note) },
                                onOpenPage = { onJumpToPage((note.pageNumber - 1).coerceAtLeast(0)) }
                            )
                            if (clipboardText.isNotBlank()) {
                                TextButton(
                                    onClick = { onPasteClipboardToNote(note, clipboardText) },
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .testTag("paste_to_existing_note_${note.id}")
                                ) {
                                    Text("Colar texto copiado nesta nota")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderAppearanceSheet(
    currentTheme: ReaderThemeMode,
    fontSizeSp: Int,
    pdfZoomScale: Float,
    isPdf: Boolean,
    onSelectTheme: (ReaderThemeMode) -> Unit,
    onAdjustFont: (Int) -> Unit,
    onAdjustPdfZoom: (Float) -> Unit,
    onResetPdfZoom: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Aparência e zoom da leitura", style = MaterialTheme.typography.titleLarge)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Fundo do leitor", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReaderThemeMode.entries.forEach { mode ->
                        val selected = currentTheme == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { onSelectTheme(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = when (mode) {
                                ReaderThemeMode.PAPER -> ReaderPaperBg
                                ReaderThemeMode.SEPIA -> ReaderSepiaBg
                                ReaderThemeMode.NIGHT -> ReaderNightBg
                            },
                            border = BorderStroke(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    color = when (mode) {
                                        ReaderThemeMode.PAPER -> ReaderPaperInk
                                        ReaderThemeMode.SEPIA -> ReaderSepiaInk
                                        ReaderThemeMode.NIGHT -> ReaderNightInk
                                    },
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            if (!isPdf) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tamanho da letra ($fontSizeSp pt)", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onAdjustFont(-2) }) {
                            Text("A-")
                        }
                        FilledTonalButton(onClick = { onAdjustFont(+2) }) {
                            Text("A+")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Zoom da página (${(pdfZoomScale * 100f).roundToInt()}%)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onAdjustPdfZoom(-0.35f) }) {
                            Text("-")
                        }
                        OutlinedButton(onClick = onResetPdfZoom) {
                            Text("100%")
                        }
                        FilledTonalButton(onClick = { onAdjustPdfZoom(+0.35f) }) {
                            Text("+")
                        }
                    }
                }
                Text(
                    text = "Pode ampliar com dois dedos (pinça), fazer duplo toque ou usar os botões - / + na barra inferior.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
