package com.example.data.reader

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.example.data.local.BookEntity
import com.example.ui.theme.BookCoverPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs

class BookFileImporter(private val context: Context) {

    private val booksDir: File
        get() = File(context.filesDir, "books").apply {
            if (!exists()) mkdirs()
        }

    suspend fun importFromUri(uri: Uri): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "Livro_${System.currentTimeMillis()}"
            val mimeType = resolver.getType(uri).orEmpty()
            val format = detectFormat(displayName, mimeType)

            val sanitizedFileName = "${UUID.randomUUID().toString().take(8)}_${
                displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            }"
            val targetFile = File(booksDir, sanitizedFileName)

            resolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: error("Não foi possível abrir o ficheiro selecionado.")

            if (!targetFile.exists() || targetFile.length() == 0L) {
                targetFile.delete()
                error("O ficheiro selecionado está vazio.")
            }

            val baseTitle = displayName.substringBeforeLast('.').ifBlank { "Livro sem título" }
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()

            var resolvedTitle = baseTitle
            var resolvedAuthor = "Autor local"
            var totalPages = 1

            try {
                when (format) {
                    "PDF" -> {
                        val pfd = ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
                        pfd.use {
                            PdfRenderer(it).use { renderer ->
                                totalPages = renderer.pageCount.coerceAtLeast(1)
                            }
                        }
                        resolvedAuthor = "Documento PDF"
                    }
                    "EPUB" -> {
                        val parsed = EpubParser.parse(targetFile)
                        resolvedTitle = parsed.title ?: baseTitle
                        resolvedAuthor = parsed.author ?: "Livro EPUB"
                        totalPages = parsed.pages.size.coerceAtLeast(1)
                    }
                    else -> {
                        val pages = TextBookParser.loadPages(targetFile)
                        totalPages = pages.size.coerceAtLeast(1)
                        resolvedAuthor = "Texto"
                    }
                }
            } catch (_: SecurityException) {
                targetFile.delete()
                error("Este ficheiro PDF está protegido por palavra-passe e não pode ser aberto.")
            } catch (t: Throwable) {
                targetFile.delete()
                throw IllegalStateException("Não foi possível ler este ficheiro ($format). Verifique se não está corrompido.", t)
            }

            val accentIndex = abs(resolvedTitle.hashCode()) % BookCoverPalette.size
            BookEntity(
                title = resolvedTitle,
                author = resolvedAuthor,
                filePath = targetFile.absolutePath,
                format = format,
                coverAccentColor = BookCoverPalette[accentIndex],
                totalPages = totalPages,
                currentPage = 0,
                totalReadingSeconds = 0L,
                addedAtMillis = System.currentTimeMillis(),
                lastReadAtMillis = null
            )
        }
    }

    fun deleteBookFile(filePath: String) {
        runCatching {
            val file = File(filePath)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx != -1 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun detectFormat(fileName: String, mimeType: String): String {
        val lowerName = fileName.lowercase()
        val lowerMime = mimeType.lowercase()
        return when {
            lowerName.endsWith(".pdf") || lowerMime.contains("pdf") -> "PDF"
            lowerName.endsWith(".epub") || lowerMime.contains("epub") -> "EPUB"
            else -> "TXT"
        }
    }
}
