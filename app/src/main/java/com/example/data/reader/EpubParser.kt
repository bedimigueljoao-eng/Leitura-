package com.example.data.reader

import androidx.core.text.HtmlCompat
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.util.zip.ZipFile

data class ParsedEpub(
    val title: String?,
    val author: String?,
    val pages: List<String>
)

object EpubParser {

    fun parse(file: File, maxCharsPerPage: Int = 1450): ParsedEpub {
        if (!file.exists()) {
            return ParsedEpub(null, null, listOf("Ficheiro EPUB não encontrado."))
        }

        return try {
            ZipFile(file).use { zip ->
                val containerEntry = zip.getEntry("META-INF/container.xml")
                val opfPath = containerEntry?.let { entry ->
                    zip.getInputStream(entry).bufferedReader().use { parseContainerOpfPath(it.readText()) }
                }

                val resolvedOpfPath = opfPath ?: zip.entries().asSequence()
                    .firstOrNull { it.name.endsWith(".opf", ignoreCase = true) }?.name

                if (resolvedOpfPath == null) {
                    val htmlTexts = extractFallbackHtmlChapters(zip)
                    val pages = TextBookParser.paginateText(htmlTexts, maxCharsPerPage)
                    return ParsedEpub(null, null, pages)
                }

                val opfEntry = zip.getEntry(resolvedOpfPath)
                val opfXml = opfEntry?.let { zip.getInputStream(it).bufferedReader().use { r -> r.readText() } }
                    ?: ""

                val opfData = parseOpf(opfXml)
                val opfDir = resolvedOpfPath.substringBeforeLast('/', "")

                val fullTextBuilder = StringBuilder()
                val chapterPaths = opfData.spineHrefs.ifEmpty {
                    zip.entries().asSequence()
                        .map { it.name }
                        .filter { it.endsWith(".xhtml", true) || it.endsWith(".html", true) || it.endsWith(".htm", true) }
                        .sorted()
                        .toList()
                }

                for (href in chapterPaths) {
                    val fullEntryPath = resolveZipPath(opfDir, href)
                    val chapterEntry = zip.getEntry(fullEntryPath) ?: zip.getEntry(href) ?: continue
                    val rawHtml = zip.getInputStream(chapterEntry).bufferedReader().use { it.readText() }
                    val cleanText = htmlToReadableText(rawHtml)
                    if (cleanText.isNotBlank()) {
                        if (fullTextBuilder.isNotEmpty()) {
                            fullTextBuilder.append("\n\n")
                        }
                        fullTextBuilder.append(cleanText)
                    }
                }

                val pages = TextBookParser.paginateText(fullTextBuilder.toString(), maxCharsPerPage)
                ParsedEpub(
                    title = opfData.title?.takeIf { it.isNotBlank() },
                    author = opfData.author?.takeIf { it.isNotBlank() },
                    pages = pages
                )
            }
        } catch (_: Exception) {
            ParsedEpub(null, null, listOf("Não foi possível ler este ficheiro EPUB."))
        }
    }

    private fun extractFallbackHtmlChapters(zip: ZipFile): String {
        val sb = StringBuilder()
        zip.entries().asSequence()
            .filter { !it.isDirectory && (it.name.endsWith(".xhtml", true) || it.name.endsWith(".html", true)) }
            .sortedBy { it.name }
            .forEach { entry ->
                val raw = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                val text = htmlToReadableText(raw)
                if (text.isNotBlank()) {
                    if (sb.isNotEmpty()) sb.append("\n\n")
                    sb.append(text)
                }
            }
        return sb.toString()
    }

    private fun htmlToReadableText(html: String): String {
        val stripped = html
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<head[^>]*>[\\s\\S]*?</head>", RegexOption.IGNORE_CASE), "")
        return HtmlCompat.fromHtml(stripped, HtmlCompat.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace('\u00A0', ' ')
            .replace(Regex("[ \\t]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun resolveZipPath(baseDir: String, href: String): String {
        val cleanHref = href.substringBefore('#')
        return if (baseDir.isBlank()) cleanHref else "$baseDir/$cleanHref"
    }

    private fun parseContainerOpfPath(xml: String): String? {
        return try {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.equals("rootfile", ignoreCase = true)) {
                    val path = parser.getAttributeValue(null, "full-path")
                    if (!path.isNullOrBlank()) return path
                }
                event = parser.next()
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private data class OpfMetadata(
        val title: String?,
        val author: String?,
        val spineHrefs: List<String>
    )

    private fun parseOpf(xml: String): OpfMetadata {
        var title: String? = null
        var author: String? = null
        val manifest = mutableMapOf<String, String>()
        val spineIds = mutableListOf<String>()

        try {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            var currentTag = ""

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name?.lowercase() ?: ""
                        when (currentTag) {
                            "item" -> {
                                val id = parser.getAttributeValue(null, "id")
                                val href = parser.getAttributeValue(null, "href")
                                val mediaType = parser.getAttributeValue(null, "media-type") ?: ""
                                if (!id.isNullOrBlank() && !href.isNullOrBlank() &&
                                    (mediaType.contains("html", ignoreCase = true) ||
                                        href.endsWith(".html", true) ||
                                        href.endsWith(".xhtml", true) ||
                                        href.endsWith(".htm", true))
                                ) {
                                    manifest[id] = href
                                }
                            }
                            "itemref" -> {
                                val idref = parser.getAttributeValue(null, "idref")
                                if (!idref.isNullOrBlank()) {
                                    spineIds.add(idref)
                                }
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            if (currentTag == "title" && title == null) {
                                title = text
                            } else if (currentTag == "creator" && author == null) {
                                author = text
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        currentTag = ""
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            // Best-effort OPF parse
        }

        val spineHrefs = spineIds.mapNotNull { manifest[it] }
        return OpfMetadata(title = title, author = author, spineHrefs = spineHrefs)
    }
}
