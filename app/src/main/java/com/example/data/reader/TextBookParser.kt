package com.example.data.reader

import java.io.File
import java.nio.charset.Charset

object TextBookParser {

    fun loadPages(file: File, maxCharsPerPage: Int = 1450): List<String> {
        if (!file.exists()) return listOf("Ficheiro não encontrado.")
        val raw = try {
            file.readText(Charsets.UTF_8)
        } catch (_: Exception) {
            file.readText(Charset.forName("ISO-8859-1"))
        }
        return paginateText(raw, maxCharsPerPage)
    }

    fun paginateText(fullText: String, maxCharsPerPage: Int = 1450): List<String> {
        val normalized = fullText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        if (normalized.isEmpty()) {
            return listOf("Este livro não contém texto legível.")
        }

        val pages = mutableListOf<String>()
        var cursor = 0
        val len = normalized.length

        while (cursor < len) {
            val hardEnd = (cursor + maxCharsPerPage).coerceAtMost(len)
            if (hardEnd == len) {
                pages.add(normalized.substring(cursor).trim())
                break
            }

            // Prefer breaking at paragraph boundary, then newline, then space
            val minBreak = cursor + (maxCharsPerPage * 0.55).toInt()
            var splitIndex = normalized.lastIndexOf("\n\n", hardEnd)
            if (splitIndex < minBreak) {
                splitIndex = normalized.lastIndexOf('\n', hardEnd)
            }
            if (splitIndex < minBreak) {
                splitIndex = normalized.lastIndexOf(' ', hardEnd)
            }
            if (splitIndex <= cursor) {
                splitIndex = hardEnd
            }

            val pageText = normalized.substring(cursor, splitIndex).trim()
            if (pageText.isNotEmpty()) {
                pages.add(pageText)
            }
            cursor = splitIndex
            while (cursor < len && normalized[cursor].isWhitespace()) {
                cursor++
            }
        }

        return if (pages.isEmpty()) listOf(normalized) else pages
    }
}
