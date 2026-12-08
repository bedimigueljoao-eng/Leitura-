package com.example.data.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

class BookContentSession(
    private val file: File,
    private val format: String
) : Closeable {

    private val pdfMutex = Mutex()
    private var pfd: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var textPages: List<String> = emptyList()

    var pageCount: Int = 1
        private set

    suspend fun open(): Boolean = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext false
        when (format) {
            "PDF" -> {
                pdfMutex.withLock {
                    val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(descriptor)
                    pfd = descriptor
                    pdfRenderer = renderer
                    pageCount = renderer.pageCount.coerceAtLeast(1)
                }
                true
            }
            "EPUB" -> {
                textPages = EpubParser.parse(file).pages
                pageCount = textPages.size.coerceAtLeast(1)
                true
            }
            else -> {
                textPages = TextBookParser.loadPages(file)
                pageCount = textPages.size.coerceAtLeast(1)
                true
            }
        }
    }

    fun getTextPage(pageIndex: Int): String {
        if (textPages.isEmpty()) return ""
        return textPages[pageIndex.coerceIn(0, textPages.lastIndex)]
    }

    suspend fun renderPdfPage(pageIndex: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        pdfMutex.withLock {
            val renderer = pdfRenderer ?: return@withLock null
            if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withLock null
            renderer.openPage(pageIndex).use { page ->
                val width = (targetWidthPx * 1.75f).toInt().coerceIn(1200, 2800)
                val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                val height = (width * aspect).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }

    suspend fun extractPdfPageText(pageIndex: Int): String = withContext(Dispatchers.IO) {
        val nativeText = pdfMutex.withLock {
            val renderer = pdfRenderer ?: return@withLock null
            if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withLock null
            renderer.openPage(pageIndex).use { page ->
                PdfTextExtractor.extractFromRendererPage(page)
            }
        }
        if (!nativeText.isNullOrBlank()) {
            nativeText
        } else {
            PdfTextExtractor.extractPageTextFallback(file, pageIndex)
        }
    }

    override fun close() {
        runCatching { pdfRenderer?.close() }
        runCatching { pfd?.close() }
        pdfRenderer = null
        pfd = null
    }
}
