package com.example.data.reader

import android.graphics.pdf.PdfRenderer
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Inflater

/**
 * Extracts selectable text from a PDF page so the user can copy quotes into "Apanhados".
 * Uses native Android 15+ PdfRenderer.Page.getTextContents() when available, and falls back
 * to lightweight stream text extraction on older Android versions.
 */
object PdfTextExtractor {

    fun extractFromRendererPage(page: PdfRenderer.Page): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            try {
                val contents = page.textContents
                val joined = contents.joinToString("\n") { it.text.trim() }.trim()
                if (joined.isNotBlank()) return joined
            } catch (_: Exception) {
                // Fall back to stream parser
            }
        }
        return null
    }

    fun extractPageTextFallback(file: File, pageIndex: Int): String {
        return try {
            val bytes = file.readBytes()
            val raw = String(bytes, Charsets.ISO_8859_1)
            val streamRegex = Regex("stream\\r?\\n([\\s\\S]*?)\\r?\\nendstream")
            val matches = streamRegex.findAll(raw).toList()

            val pageTexts = mutableListOf<String>()
            for (match in matches) {
                val streamBytes = match.groupValues[1].toByteArray(Charsets.ISO_8859_1)
                val decoded = tryInflate(streamBytes) ?: String(streamBytes, Charsets.ISO_8859_1)
                if (decoded.contains("BT") && (decoded.contains("Tj") || decoded.contains("TJ"))) {
                    val extracted = parsePdfTextOperators(decoded)
                    if (extracted.isNotBlank()) {
                        pageTexts.add(extracted)
                    }
                }
            }

            if (pageTexts.isEmpty()) {
                ""
            } else {
                pageTexts.getOrElse(pageIndex) { pageTexts.joinToString("\n\n") }.trim()
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun tryInflate(data: ByteArray): String? {
        return try {
            val inflater = Inflater()
            inflater.setInput(data)
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                output.write(buffer, 0, count)
            }
            inflater.end()
            val result = output.toString("ISO-8859-1")
            if (result.isNotEmpty()) result else null
        } catch (_: Exception) {
            null
        }
    }

    private fun parsePdfTextOperators(content: String): String {
        val sb = StringBuilder()
        val tjRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj")
        val tjArrayRegex = Regex("\\[(.*?)\\]\\s*TJ", RegexOption.DOT_MATCHES_ALL)
        val insideParenRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")

        // Process line by line to preserve rough paragraph flow
        val lines = content.split("\n")
        for (line in lines) {
            var foundOnLine = false
            tjRegex.findAll(line).forEach { m ->
                sb.append(unescapePdfString(m.groupValues[1]))
                foundOnLine = true
            }
            tjArrayRegex.findAll(line).forEach { arrMatch ->
                insideParenRegex.findAll(arrMatch.groupValues[1]).forEach { strMatch ->
                    sb.append(unescapePdfString(strMatch.groupValues[1]))
                    foundOnLine = true
                }
            }
            if (foundOnLine) {
                if (line.contains("Td") || line.contains("TD") || line.contains("T*")) {
                    sb.append('\n')
                } else {
                    sb.append(' ')
                }
            }
        }

        return sb.toString()
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun unescapePdfString(input: String): String {
        return input
            .replace("\\n", "\n")
            .replace("\\r", "")
            .replace("\\t", " ")
            .replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")
    }
}
