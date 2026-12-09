package com.example.data.reader

import android.graphics.pdf.PdfRenderer
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.Inflater

/**
 * Extracts selectable text from a PDF page safely without loading entire multi-MB PDFs
 * into memory, allocating large Strings, or running regex backtracking.
 */
object PdfTextExtractor {

    private const val MAX_SCAN_BYTES = 2 * 1024 * 1024 // Scan at most 2 MB of raw PDF bytes
    private const val MAX_SINGLE_STREAM_BYTES = 256 * 1024 // Page text streams are small; skip huge images/fonts
    private const val MAX_INFLATE_OUTPUT_BYTES = 256 * 1024
    private const val MAX_INFLATE_ITERATIONS = 128
    private const val MAX_EXTRACTED_CHARS = 8000
    private const val FALLBACK_DEADLINE_NANOS = 1_500_000_000L // 1.5s hard wall-clock budget

    private val STREAM_BYTES = "stream".toByteArray(Charsets.US_ASCII)
    private val ENDSTREAM_BYTES = "endstream".toByteArray(Charsets.US_ASCII)

    fun extractFromRendererPage(page: PdfRenderer.Page): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            try {
                val contents = page.textContents
                val joined = contents.joinToString("\n") { it.text.trim() }.trim()
                if (joined.isNotBlank()) return joined.take(MAX_EXTRACTED_CHARS)
            } catch (_: Throwable) {
                // Fall back to bounded stream parser
            }
        }
        return null
    }

    fun extractPageTextFallback(file: File, pageIndex: Int): String {
        if (!file.exists() || file.length() == 0L) return ""
        return try {
            val deadlineNanos = System.nanoTime() + FALLBACK_DEADLINE_NANOS
            val fileLength = file.length()
            val bytesToRead = fileLength.coerceAtMost(MAX_SCAN_BYTES.toLong()).toInt()
            val buffer = ByteArray(bytesToRead)

            RandomAccessFile(file, "r").use { raf ->
                raf.readFully(buffer)
            }

            val pageTexts = mutableListOf<String>()
            var searchPos = 0
            val len = buffer.size
            val maxStreamsToInspect = 120
            var inspectedStreams = 0

            while (searchPos < len && inspectedStreams < maxStreamsToInspect) {
                if (System.nanoTime() > deadlineNanos) break

                val streamKeywordIdx = indexOfBytes(buffer, STREAM_BYTES, searchPos, len)
                if (streamKeywordIdx == -1) break

                val prevByte = if (streamKeywordIdx > 0) buffer[streamKeywordIdx - 1].toInt() and 0xFF else '\n'.code
                val isBoundary = prevByte == ' '.code || prevByte == '\n'.code ||
                    prevByte == '\r'.code || prevByte == '\t'.code || prevByte == '>'.code
                if (!isBoundary) {
                    searchPos = streamKeywordIdx + STREAM_BYTES.size
                    continue
                }

                var dataStart = streamKeywordIdx + STREAM_BYTES.size
                if (dataStart < len && buffer[dataStart] == '\r'.code.toByte()) dataStart++
                if (dataStart < len && buffer[dataStart] == '\n'.code.toByte()) {
                    dataStart++
                } else {
                    searchPos = streamKeywordIdx + STREAM_BYTES.size
                    continue
                }

                val endStreamIdx = indexOfBytes(buffer, ENDSTREAM_BYTES, dataStart, len)
                if (endStreamIdx == -1) break

                inspectedStreams++
                val streamLength = endStreamIdx - dataStart
                if (streamLength in 8..MAX_SINGLE_STREAM_BYTES) {
                    val decoded = tryInflateBounded(buffer, dataStart, streamLength)
                        ?: String(buffer, dataStart, streamLength, Charsets.ISO_8859_1)

                    if (decoded.contains("BT") && (decoded.contains("Tj") || decoded.contains("TJ"))) {
                        val extracted = parsePdfTextOperators(decoded)
                        if (isReadableText(extracted)) {
                            pageTexts.add(extracted)
                            if (pageTexts.size > pageIndex + 2) {
                                break
                            }
                        }
                    }
                }

                searchPos = endStreamIdx + ENDSTREAM_BYTES.size
            }

            if (pageTexts.isEmpty()) {
                ""
            } else {
                pageTexts.getOrElse(pageIndex) { pageTexts.last() }.trim()
            }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray, fromIndex: Int, limit: Int): Int {
        if (needle.isEmpty()) return fromIndex
        val maxStart = limit - needle.size
        val first = needle[0]
        var i = fromIndex
        while (i <= maxStart) {
            if (haystack[i] == first) {
                var matched = true
                for (j in 1 until needle.size) {
                    if (haystack[i + j] != needle[j]) {
                        matched = false
                        break
                    }
                }
                if (matched) return i
            }
            i++
        }
        return -1
    }

    private fun tryInflateBounded(data: ByteArray, offset: Int, length: Int): String? {
        // Quick zlib header check (0x78 ...) to avoid wasting CPU on uncompressed/DCT/image streams
        if (length < 2 || data[offset] != 0x78.toByte()) return null
        val inflater = Inflater()
        return try {
            inflater.setInput(data, offset, length)
            val output = ByteArrayOutputStream(4096)
            val outBuf = ByteArray(4096)
            var iterations = 0
            while (!inflater.finished() && iterations < MAX_INFLATE_ITERATIONS) {
                iterations++
                val count = inflater.inflate(outBuf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    if (output.size() + count > MAX_INFLATE_OUTPUT_BYTES) {
                        return null
                    }
                    output.write(outBuf, 0, count)
                }
            }
            val result = output.toString("ISO-8859-1")
            if (result.isNotEmpty()) result else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { inflater.end() }
        }
    }

    private fun parsePdfTextOperators(content: String): String {
        val sb = StringBuilder()
        val lines = content.replace('\r', '\n').split('\n')
        var insideTextBlock = false

        for (rawLine in lines) {
            if (sb.length >= MAX_EXTRACTED_CHARS) break
            val line = rawLine.trim()
            if (line.contains("BT")) insideTextBlock = true
            if (!insideTextBlock) continue

            var i = 0
            var foundText = false
            val lineLimit = line.length.coerceAtMost(32_768)
            while (i < lineLimit && sb.length < MAX_EXTRACTED_CHARS) {
                if (line[i] == '(') {
                    val parsed = readPdfLiteralString(line, i)
                    sb.append(parsed.first)
                    i = parsed.second
                    foundText = true
                } else {
                    i++
                }
            }

            if (foundText) {
                if (line.endsWith("Td") || line.endsWith("TD") || line.endsWith("T*") || line.endsWith("'")) {
                    sb.append('\n')
                } else {
                    sb.append(' ')
                }
            }
            if (line.contains("ET")) {
                insideTextBlock = false
                sb.append('\n')
            }
        }

        val cleaned = buildString(sb.length.coerceAtMost(MAX_EXTRACTED_CHARS)) {
            for (ch in sb) {
                if (length >= MAX_EXTRACTED_CHARS) break
                if (ch == '\n' || ch == '\t' || ch.code >= 32) {
                    append(ch)
                }
            }
        }

        return cleaned
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun readPdfLiteralString(line: String, openParenIdx: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = openParenIdx + 1
        var depth = 1
        while (i < line.length && depth > 0) {
            val ch = line[i]
            when {
                ch == '\\' && i + 1 < line.length -> {
                    val next = line[i + 1]
                    when (next) {
                        'n' -> sb.append('\n')
                        'r' -> Unit
                        't' -> sb.append(' ')
                        '(' -> sb.append('(')
                        ')' -> sb.append(')')
                        '\\' -> sb.append('\\')
                        else -> sb.append(next)
                    }
                    i += 2
                }
                ch == '(' -> {
                    depth++
                    sb.append('(')
                    i++
                }
                ch == ')' -> {
                    depth--
                    if (depth > 0) sb.append(')')
                    i++
                }
                else -> {
                    sb.append(ch)
                    i++
                }
            }
        }
        return sb.toString() to i
    }

    private fun isReadableText(text: String): Boolean {
        if (text.length < 3) return false
        val readableCount = text.count { it.isLetterOrDigit() || it.isWhitespace() || it in ".,;:!?-\"'()/" }
        return readableCount.toFloat() / text.length.toFloat() >= 0.72f
    }
}
