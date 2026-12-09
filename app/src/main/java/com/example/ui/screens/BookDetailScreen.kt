package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BookEntity
import com.example.data.local.BookNoteEntity
import com.example.data.local.ReadingSessionEntity
import com.example.ui.components.AddOrEditNoteSheet
import com.example.ui.components.BookCoverThumbnail
import com.example.ui.components.BookGoalDialog
import com.example.ui.components.NoteCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.util.TimeFormatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    book: BookEntity?,
    totalReadingSecondsAllBooks: Long,
    notes: List<BookNoteEntity>,
    onBack: () -> Unit,
    onOpenReader: (Long) -> Unit,
    onOpenReaderAtPage: (Long, Int) -> Unit,
    onUpdateCategory: (Long, String) -> Unit,
    onAddNote: (pageNumber: Int, quotedText: String, personalNote: String, color: String) -> Unit,
    onUpdateNote: (noteId: Long, quotedText: String, personalNote: String, color: String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onUpdateBookGoal: (Long, Int, Long?) -> Unit = { _, _, _ -> }
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddNoteSheet by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showBookGoalDialog by remember { mutableStateOf(false) }
    var noteBeingEdited by remember { mutableStateOf<BookNoteEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Resumo do livro") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("book_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (book == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Livro não encontrado.")
            }
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header + Metrics
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BookCoverThumbnail(
                                    title = book.title,
                                    format = book.format,
                                    accentColorHex = book.coverAccentColor,
                                    width = 76.dp,
                                    height = 110.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = book.title,
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp
                                    )
                                    Text(
                                        text = "${book.author} • Categoria: ${book.safeCategory}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Última página: ${book.displayCurrentPage} de ${book.safeTotalPages}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    androidx.compose.material3.TextButton(
                                        onClick = { showCategoryDialog = true },
                                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                                    ) {
                                        Text("Alterar categoria")
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { book.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricTile(
                                    label = "Neste livro",
                                    value = TimeFormatters.formatHumanDuration(book.totalReadingSeconds),
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = "No geral",
                                    value = TimeFormatters.formatHumanDuration(totalReadingSecondsAllBooks),
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = "Lidas",
                                    value = "${book.pagesReadCount}",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = "Faltam",
                                    value = "${book.pagesRemainingCount} (${book.progressPercent}%)",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Book Reading Goal Strip
                            val effDaily = book.effectiveDailyPagesGoal()
                            val estFinish = book.estimatedFinishMillis()
                            val estDays = book.estimatedDaysToFinish()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Flag,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = if (effDaily > 0) {
                                                    "Meta: $effDaily págs./dia (~${TimeFormatters.formatHumanDuration(effDaily * book.averageSecondsPerPage)}/dia)"
                                                } else {
                                                    "Sem meta definida para este livro"
                                                },
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            if (estFinish != null && estDays != null) {
                                                Text(
                                                    text = "Previsão de término: ${TimeFormatters.formatDate(estFinish)} ($estDays dias)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    androidx.compose.material3.TextButton(
                                        onClick = { showBookGoalDialog = true },
                                        modifier = Modifier.testTag("detail_book_goal_button")
                                    ) {
                                        Text(if (effDaily > 0) "Alterar" else "Definir")
                                    }
                                }
                            }

                            Button(
                                onClick = { onOpenReader(book.id) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("detail_continue_reading_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Continuar na página ${book.displayCurrentPage}")
                            }
                        }
                    }
                }

                // Apanhados Summary Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Resumo dos apanhados (${notes.size})",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Citações e notas guardadas deste livro",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (notes.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        val summaryText = buildBookNotesSummary(book, notes)
                                        clipboard.setText(AnnotatedString(summaryText))
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Resumo dos apanhados copiado!")
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copiar resumo completo"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val summaryText = buildBookNotesSummary(book, notes)
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Apanhados: ${book.title}")
                                            putExtra(Intent.EXTRA_TEXT, summaryText)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Partilhar apanhados"))
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Partilhar resumo dos apanhados"
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { showAddNoteSheet = true },
                                modifier = Modifier.testTag("detail_add_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Nota")
                            }
                        }
                    }
                }

                if (notes.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_notes_empty_1796761804127),
                                    contentDescription = "Caderno de apanhados vazio",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(MaterialTheme.shapes.small),
                                    contentScale = ContentScale.Crop
                                )
                                Text(
                                    text = "Ainda não tem apanhados neste livro.",
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Enquanto lê, copie qualquer trecho interessante do livro e guarde aqui para rever o seu resumo mais tarde.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(notes, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            onCopy = {
                                val content = listOf(note.quotedText, note.personalNote)
                                    .filter { it.isNotBlank() }
                                    .joinToString("\n\n")
                                clipboard.setText(AnnotatedString(content))
                                scope.launch {
                                    snackbarHostState.showSnackbar("Apanhado copiado!")
                                }
                            },
                            onEdit = { noteBeingEdited = note },
                            onDelete = { onDeleteNote(note.id) },
                            onOpenPage = { onOpenReaderAtPage(book.id, (note.pageNumber - 1).coerceAtLeast(0)) }
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showCategoryDialog && book != null) {
        ChooseCategoryDialog(
            bookTitle = book.title,
            currentCategory = book.safeCategory,
            existingCategories = emptyList(),
            onDismiss = { showCategoryDialog = false },
            onConfirm = { newCat ->
                onUpdateCategory(book.id, newCat)
                showCategoryDialog = false
            }
        )
    }

    if (showBookGoalDialog && book != null) {
        BookGoalDialog(
            book = book,
            onDismiss = { showBookGoalDialog = false },
            onSave = { dailyPages, targetFinishMillis ->
                onUpdateBookGoal(book.id, dailyPages, targetFinishMillis)
                showBookGoalDialog = false
                scope.launch {
                    val msg = if (dailyPages > 0) "Meta do livro guardada!" else "Meta do livro removida."
                    snackbarHostState.showSnackbar(msg)
                }
            }
        )
    }

    if (showAddNoteSheet && book != null) {
        AddOrEditNoteSheet(
            pageNumber = book.displayCurrentPage,
            onDismiss = { showAddNoteSheet = false },
            onSave = { quoted, personal, color ->
                onAddNote(book.displayCurrentPage, quoted, personal, color)
                showAddNoteSheet = false
            }
        )
    }

    noteBeingEdited?.let { editing ->
        AddOrEditNoteSheet(
            pageNumber = editing.pageNumber,
            initialQuotedText = editing.quotedText,
            initialPersonalNote = editing.personalNote,
            initialColor = editing.highlightColor,
            isEditing = true,
            onDismiss = { noteBeingEdited = null },
            onSave = { quoted, personal, color ->
                onUpdateNote(editing.id, quoted, personal, color)
                noteBeingEdited = null
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

private fun buildBookNotesSummary(book: BookEntity, notes: List<BookNoteEntity>): String {
    val sb = StringBuilder()
    sb.appendLine("📚 ${book.title} (${book.author})")
    sb.appendLine("⏱️ Tempo de leitura: ${TimeFormatters.formatHumanDuration(book.totalReadingSeconds)}")
    sb.appendLine("📖 Progresso: Pág. ${book.displayCurrentPage}/${book.safeTotalPages} (${book.progressPercent}%)")
    sb.appendLine()
    sb.appendLine("📝 Resumo dos Apanhados (${notes.size}):")
    sb.appendLine()
    notes.forEachIndexed { idx, note ->
        sb.appendLine("${idx + 1}. [Página ${note.pageNumber}]")
        if (note.quotedText.isNotBlank()) {
            sb.appendLine("   \"${note.quotedText}\"")
        }
        if (note.personalNote.isNotBlank()) {
            sb.appendLine("   Nota: ${note.personalNote}")
        }
        sb.appendLine()
    }
    return sb.toString().trim()
}
