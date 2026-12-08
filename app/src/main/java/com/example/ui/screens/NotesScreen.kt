package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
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
import com.example.data.local.BookNoteWithBook
import com.example.ui.components.AddOrEditNoteSheet
import com.example.ui.components.NoteCard
import com.example.ui.theme.PlayfairDisplayFamily

@Composable
fun NotesScreen(
    notesWithBook: List<BookNoteWithBook>,
    books: List<BookEntity>,
    onOpenReaderAtPage: (bookId: Long, pageZeroBased: Int) -> Unit,
    onUpdateNote: (noteId: Long, quotedText: String, personalNote: String, color: String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedBookFilterId by remember { mutableStateOf<Long?>(null) }
    var noteBeingEdited by remember { mutableStateOf<BookNoteEntity?>(null) }
    val clipboard = LocalClipboardManager.current

    val filteredNotes = remember(notesWithBook, searchQuery, selectedBookFilterId) {
        notesWithBook.filter { item ->
            val matchesBook = selectedBookFilterId == null || item.note.bookId == selectedBookFilterId
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                item.note.quotedText.lowercase().contains(q) ||
                item.note.personalNote.lowercase().contains(q) ||
                item.bookTitle.lowercase().contains(q)
            matchesBook && matchesQuery
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Caderno de Apanhados",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp
                    )
                    Text(
                        text = "Todos os trechos copiados e notas organizadas por livro",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (notesWithBook.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Pesquisar citações, notas ou livros...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpar pesquisa")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_search_input")
                    )
                }

                if (books.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedBookFilterId == null,
                                    onClick = { selectedBookFilterId = null },
                                    label = { Text("Todos os livros (${notesWithBook.size})") }
                                )
                            }
                            items(books, key = { it.id }) { book ->
                                val count = notesWithBook.count { it.note.bookId == book.id }
                                if (count > 0) {
                                    FilterChip(
                                        selected = selectedBookFilterId == book.id,
                                        onClick = {
                                            selectedBookFilterId =
                                                if (selectedBookFilterId == book.id) null else book.id
                                        },
                                        label = { Text("${book.title} ($count)") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (notesWithBook.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_notes_empty_1796761804127),
                                contentDescription = "Caderno de notas vazio",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(MaterialTheme.shapes.medium),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                text = "O seu caderno ainda está vazio",
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Abra qualquer livro na estante, copie uma passagem marcante e toque em \"Apanhado\" para construir o resumo das suas leituras.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else if (filteredNotes.isEmpty()) {
                item {
                    Text(
                        text = "Nenhum apanhado encontrado para esta pesquisa.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(filteredNotes, key = { it.note.id }) { item ->
                    NoteCard(
                        note = item.note,
                        bookTitle = item.bookTitle,
                        onCopy = {
                            val text = listOf(item.note.quotedText, item.note.personalNote)
                                .filter { it.isNotBlank() }
                                .joinToString("\n\n")
                            clipboard.setText(AnnotatedString(text))
                            onShowMessage("Apanhado copiado!")
                        },
                        onEdit = { noteBeingEdited = item.note },
                        onDelete = { onDeleteNote(item.note.id) },
                        onOpenPage = {
                            onOpenReaderAtPage(
                                item.note.bookId,
                                (item.note.pageNumber - 1).coerceAtLeast(0)
                            )
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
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
