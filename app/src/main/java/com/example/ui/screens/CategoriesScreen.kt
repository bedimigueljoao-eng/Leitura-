package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookEntity
import com.example.ui.components.BookCoverThumbnail
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.util.TimeFormatters

val SUGGESTED_BOOK_CATEGORIES = listOf(
    "Geral",
    "Ficção",
    "Estudo",
    "Negócios",
    "Desenvolvimento Pessoal",
    "História",
    "Ciência",
    "Tecnologia",
    "Religião"
)

@Composable
fun CategoriesScreen(
    books: List<BookEntity>,
    onOpenReader: (Long) -> Unit,
    onOpenBookDetail: (Long) -> Unit,
    onUpdateCategory: (bookId: Long, category: String) -> Unit,
    onImportBookClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var bookForCategoryEdit by remember { mutableStateOf<BookEntity?>(null) }

    val groupedByCategory = remember(books) {
        books.groupBy { it.safeCategory }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }

    val availableCategories = remember(groupedByCategory) {
        groupedByCategory.keys.toList()
    }

    val displayedGroups = remember(groupedByCategory, selectedCategory) {
        if (selectedCategory == null) {
            groupedByCategory.entries.toList()
        } else {
            groupedByCategory.entries.filter { it.key.equals(selectedCategory, ignoreCase = true) }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("categories_lazy_column"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Categorias",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp
                    )
                    Text(
                        text = "Veja os seus livros organizados por tema ou área de leitura",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (books.isEmpty()) {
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
                            Icon(
                                imageVector = Icons.Default.Category,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Ainda não existem livros na estante",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Adicione um livro e organize-o por categorias como Estudo, Ficção, Negócios ou uma categoria sua.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(onClick = onImportBookClick) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Adicionar livro")
                            }
                        }
                    }
                }
            } else {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("Todas (${books.size})") },
                                modifier = Modifier.testTag("category_chip_all")
                            )
                        }
                        items(availableCategories, key = { it }) { category ->
                            val count = groupedByCategory[category]?.size ?: 0
                            FilterChip(
                                selected = selectedCategory?.equals(category, ignoreCase = true) == true,
                                onClick = {
                                    selectedCategory = if (selectedCategory?.equals(category, ignoreCase = true) == true) {
                                        null
                                    } else {
                                        category
                                    }
                                },
                                label = { Text("$category ($count)") },
                                modifier = Modifier.testTag("category_chip_$category")
                            )
                        }
                    }
                }

                displayedGroups.forEach { (categoryName, categoryBooks) ->
                    item(key = "header_$categoryName") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = categoryName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${categoryBooks.size} ${if (categoryBooks.size == 1) "livro" else "livros"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    items(categoryBooks, key = { "cat_${categoryName}_${it.id}" }) { book ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenReader(book.id) }
                                .testTag("category_book_item_${book.id}"),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BookCoverThumbnail(
                                    title = book.title,
                                    format = book.format,
                                    accentColorHex = book.coverAccentColor,
                                    width = 52.dp,
                                    height = 74.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = book.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${book.author} • ${TimeFormatters.formatHumanDuration(book.totalReadingSeconds)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (book.hasStartedReading) {
                                            "Pág. ${book.displayCurrentPage}/${book.safeTotalPages} (${book.progressPercent}%)"
                                        } else {
                                            "${book.safeTotalPages} páginas • Ainda não aberto"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    IconButton(
                                        onClick = { bookForCategoryEdit = book },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("change_category_button_${book.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Alterar categoria de ${book.title}"
                                        )
                                    }
                                    TextButton(onClick = { onOpenBookDetail(book.id) }) {
                                        Text("Resumo")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    bookForCategoryEdit?.let { target ->
        ChooseCategoryDialog(
            bookTitle = target.title,
            currentCategory = target.safeCategory,
            existingCategories = availableCategories,
            onDismiss = { bookForCategoryEdit = null },
            onConfirm = { newCategory ->
                onUpdateCategory(target.id, newCategory)
                bookForCategoryEdit = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChooseCategoryDialog(
    bookTitle: String,
    currentCategory: String,
    existingCategories: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var categoryText by remember(currentCategory) { mutableStateOf(currentCategory) }
    val allSuggestions = remember(existingCategories) {
        (SUGGESTED_BOOK_CATEGORIES + existingCategories)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Categoria do livro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = bookTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = categoryText,
                    onValueChange = { categoryText = it },
                    label = { Text("Nome da categoria") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_input_field")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allSuggestions.forEach { option ->
                        FilterChip(
                            selected = categoryText.trim().equals(option, ignoreCase = true),
                            onClick = { categoryText = option },
                            label = { Text(option) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(categoryText.trim().ifBlank { "Geral" }) },
                modifier = Modifier.testTag("save_category_confirm_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
