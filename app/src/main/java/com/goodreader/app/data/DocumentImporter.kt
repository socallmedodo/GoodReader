package com.goodreader.app.data

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.goodreader.app.model.BookChapter
import com.goodreader.app.model.BookLink
import com.goodreader.app.model.LoadedBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Offline import pipeline for common reading formats.
 * PDF is deliberately handled by Android's PdfRenderer in the reader, not converted to text here.
 */
object DocumentImporter {
    val supportedFormats: Set<String> = setOf(
        "pdf", "epub", "docx", "odt", "fb2", "txt", "md", "markdown",
        "html", "htm", "xhtml", "rtf", "csv", "xml", "json", "yaml",
        "yml", "ini", "log",
    )

    suspend fun load(context: Context, uri: Uri, displayName: String): LoadedBook = withContext(Dispatchers.IO) {
        val extension = displayName.substringAfterLast('.', "txt").lowercase(Locale.ROOT)
        if (extension == "pdf") return@withContext LoadedBook(displayName.substringBeforeLast('.'), extension)

        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("فایل قابل خواندن نیست.")
        if (bytes.size > MAX_COMPRESSED_DOCUMENT_BYTES) {
            throw IllegalArgumentException("حجم این سند از سقف ۱۰۰ مگابایت نسخهٔ فعلی بیشتر است.")
        }
        val title = displayName.substringBeforeLast('.', displayName)

        when (extension) {
            "epub" -> parseEpub(bytes, title)
            "docx" -> LoadedBook(title, extension, parseDocx(bytes))
            "odt" -> {
                val xml = unzip(bytes)["content.xml"]?.let(::decodeText)
                    ?: throw IllegalArgumentException("فایل ODT ساختار معتبری ندارد.")
                LoadedBook(title, extension, xmlToText(xml))
            }
            "fb2" -> LoadedBook(title, extension, fb2ToText(decodeText(bytes)))
            "html", "htm", "xhtml" -> LoadedBook(title, extension, htmlToText(decodeText(bytes)))
            "rtf" -> LoadedBook(title, extension, rtfToText(decodeText(bytes)))
            "txt", "md", "markdown", "log", "csv", "xml", "json", "yaml", "yml", "ini" ->
                LoadedBook(title, extension, decodeText(bytes))
            else -> throw UnsupportedOperationException("فرمت .$extension در این نسخه پشتیبانی نمی‌شود.")
        }
    }

    private data class RawBookLink(val start: Int, val end: Int, val href: String, val footnote: Boolean)
    private data class ParsedChapter(val title: String, val path: String, val text: String,
        val anchors: Map<String, Int>, val links: List<RawBookLink>)

    private fun parseEpub(bytes: ByteArray, fallbackTitle: String): LoadedBook {
        val entries = unzip(bytes)
        val container = entries["META-INF/container.xml"]?.let(::decodeText).orEmpty()
        val opfPath = Regex("full-path\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
            .find(container)?.groupValues?.getOrNull(1)
        val opf = opfPath?.let { entries[it] }?.let(::decodeText)
            ?: entries.entries.firstOrNull { it.key.endsWith(".opf", true) }?.value?.let(::decodeText)
            ?: throw IllegalArgumentException("Invalid EPUB: package document not found.")

        val title = Regex("<dc:title[^>]*>(.*?)</dc:title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(opf)?.groupValues?.getOrNull(1)?.let(::stripTagsAndDecode)?.takeIf { it.isNotBlank() }
            ?: fallbackTitle
        val opfDirectory = opfPath?.substringBeforeLast('/', "").orEmpty()

        data class ManifestItem(val href: String, val mediaType: String, val properties: String)
        val manifest = Regex("<item\\b([^>]*?)?/?>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(opf).mapNotNull { match ->
                val tag = match.groupValues[1]
                val id = attr(tag, "id") ?: return@mapNotNull null
                val href = attr(tag, "href") ?: return@mapNotNull null
                id to ManifestItem(href, attr(tag, "media-type").orEmpty(), attr(tag, "properties").orEmpty())
            }.toMap()
        val spineIds = Regex("<itemref\\b([^>]*?)/?>", RegexOption.IGNORE_CASE)
            .findAll(opf).mapNotNull { attr(it.groupValues[1], "idref") }.toList()
        val ordered = spineIds.mapNotNull { manifest[it] }
        val navItem = manifest.values.firstOrNull { it.properties.split(Regex("\\s+")).any { token -> token.equals("nav", true) } }
        val navPath = navItem?.let { resolveEpubHref(opfDirectory, it.href) }
        val navTitles = navPath?.let { path ->
            entries[path]?.let(::decodeText)?.let { parseNavTitles(it, path.substringBeforeLast('/', "")) }
        }.orEmpty()
        val ncxItem = manifest.values.firstOrNull {
            it.mediaType.contains("ncx", true) || it.href.endsWith(".ncx", true)
        }
        val ncxPath = ncxItem?.let { resolveEpubHref(opfDirectory, it.href) }
        val ncxTitles = ncxPath?.let { path ->
            entries[path]?.let(::decodeText)?.let { parseNcxTitles(it, path.substringBeforeLast('/', "")) }
        }.orEmpty()
        val tocTitles = navTitles + ncxTitles
        val fallbackFiles = if (ordered.isEmpty()) entries.keys.filter { it.endsWith(".xhtml", true) || it.endsWith(".html", true) }
            .sorted().map { ManifestItem(it.removePrefix("$opfDirectory/"), "application/xhtml+xml", "") } else ordered

        val parsed = mutableListOf<ParsedChapter>()
        fallbackFiles.forEachIndexed { index, item ->
            val relativePath = if (item.href.startsWith("/")) item.href.removePrefix("/")
                else listOf(opfDirectory, item.href).filter { it.isNotBlank() }.joinToString("/")
            val path = normalizeZipPath(relativePath.substringBefore('#'))
            val chapterBytes = entries[path] ?: entries[item.href] ?: return@forEachIndexed
            val html = decodeText(chapterBytes)
            val chapter = parseXhtml(html)
            if (chapter.text.isNotBlank()) {
                val heading = cleanChapterTitle(
                    tocTitles[path]
                        ?: Regex("<(?:h1|h2|h3)[^>]*>(.*?)</(?:h1|h2|h3)>",
                            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                            .find(html)?.groupValues?.getOrNull(1).orEmpty(),
                    index + 1,
                )
                parsed += chapter.copy(title = heading, path = path)
            }
        }
        if (parsed.isEmpty()) throw IllegalArgumentException("No readable text was found in this EPUB.")

        val fullText = StringBuilder()
        val chapters = mutableListOf<BookChapter>()
        val anchorOffsets = mutableMapOf<String, Int>()
        val chapterStartOffsets = mutableMapOf<String, Int>()
        val pendingLinks = mutableListOf<Pair<String, RawBookLink>>()
        parsed.forEach { chapter ->
            if (fullText.isNotEmpty()) fullText.append("\n\n")
            val base = fullText.length
            chapters += BookChapter(chapter.title, base)
            chapterStartOffsets[chapter.path] = base
            chapter.anchors.forEach { (id, offset) -> anchorOffsets["${chapter.path}#${id}"] = base + offset }
            chapter.links.forEach { pendingLinks += chapter.path to it.copy(start = base + it.start, end = base + it.end) }
            fullText.append(chapter.text)
        }
        val links = pendingLinks.mapNotNull { (sourcePath, link) ->
            val raw = link.href.substringBefore('?')
            if (raw.startsWith("http:", true) || raw.startsWith("https:", true) || raw.startsWith("mailto:", true)) return@mapNotNull null
            val fragment = raw.substringAfter('#', "").takeIf { '#' in raw }
            val targetPath = if (raw.startsWith("#")) sourcePath
                else resolveEpubHref(sourcePath.substringBeforeLast('/', ""), raw.substringBefore('#'))
            val target = if (fragment != null) {
                anchorOffsets["$targetPath#$fragment"] ?: anchorOffsets["$sourcePath#$fragment"]
            } else chapterStartOffsets[targetPath]
            target?.let { BookLink(link.start, link.end, it, link.footnote) }
        }.filter { it.end > it.start }
        return LoadedBook(title, "epub", fullText.toString(), chapters, links)
    }


    private fun resolveEpubHref(baseDirectory: String, href: String): String {
        val path = href.substringBefore('#').substringBefore('?').replace("%20", " ")
        val combined = if (path.startsWith("/")) path.removePrefix("/")
            else listOf(baseDirectory, path).filter { it.isNotBlank() }.joinToString("/")
        return normalizeZipPath(combined)
    }

    private fun parseNavTitles(html: String, baseDirectory: String): Map<String, String> =
        Regex("<a\\b([^>]*)>(.*?)</a>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(html).mapNotNull { match ->
                val href = attr(match.groupValues[1], "href") ?: return@mapNotNull null
                val label = stripTagsAndDecode(match.groupValues[2]).trim()
                if (label.isBlank()) return@mapNotNull null
                resolveEpubHref(baseDirectory, href) to label
            }.toMap()

    private fun parseNcxTitles(ncx: String, baseDirectory: String): Map<String, String> =
        Regex("<navPoint\\b[^>]*>.*?<navLabel[^>]*>.*?<text[^>]*>(.*?)</text>.*?<content[^>]*src=[\\\"']([^\\\"']+)[\\\"'][^>]*/?>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(ncx).mapNotNull { match ->
                val label = stripTagsAndDecode(match.groupValues[1]).trim()
                val href = match.groupValues[2]
                if (label.isBlank()) return@mapNotNull null
                resolveEpubHref(baseDirectory, href) to label
            }.toMap()

    private fun cleanChapterTitle(raw: String, index: Int): String {
        val cleaned = stripTagsAndDecode(raw)
            .replace(Regex("(?i)^\\s*(?:ch|chapter)[-_ ]?\\d+\\.xhtml\\s*"), "")
            .trim(' ', '\t', '\r', '\n', '-', '—', ':', '.')
        return cleaned.ifBlank { "Chapter $index" }
    }

    private fun parseXhtml(html: String): ParsedChapter {
        val text = StringBuilder()
        val anchors = linkedMapOf<String, Int>()
        val links = mutableListOf<RawBookLink>()
        data class ActiveLink(val start: Int, val href: String, val footnote: Boolean)
        var active: ActiveLink? = null
        var skipDepth = 0
        Regex("<[^>]+>|[^<]+").findAll(html).forEach { match ->
            val token = match.value
            if (token.startsWith("<")) {
                val closing = token.startsWith("</")
                val name = Regex("^</?([a-zA-Z0-9:_-]+)").find(token)?.groupValues?.getOrNull(1)?.lowercase().orEmpty()
                if (name in setOf("script", "style", "head", "noscript")) {
                    if (closing) skipDepth = (skipDepth - 1).coerceAtLeast(0) else if (!token.endsWith("/>")) skipDepth++
                    return@forEach
                }
                if (skipDepth > 0) return@forEach
                if (!closing) {
                    val id = attr(token, "id") ?: if (name == "a") attr(token, "name") else null
                    if (!id.isNullOrBlank()) anchors[id] = text.length
                    if (name == "a") {
                        val href = attr(token, "href")
                        if (!href.isNullOrBlank()) {
                            val epubType = attr(token, "epub:type").orEmpty()
                            val role = attr(token, "role").orEmpty()
                            active = ActiveLink(text.length, href, epubType.contains("noteref", true) || role.contains("doc-noteref", true))
                        }
                    }
                    if (name in setOf("br", "hr")) appendParagraphBreak(text, single = true)
                } else {
                    if (name == "a") {
                        active?.let { links += RawBookLink(it.start, text.length, it.href, it.footnote) }
                        active = null
                    }
                    if (name in setOf("p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "li", "blockquote", "section", "article", "tr")) {
                        appendParagraphBreak(text)
                    }
                }
            } else {
                val visible = decodeEntities(token).replace(160.toChar(), ' ')
                val normalized = visible.replace(Regex("[\\t\\r\\n ]+"), " ")
                if (normalized.isNotBlank()) {
                    if (text.isNotEmpty() && text.last() != ' ' && text.last() != 10.toChar() && normalized.first() != ' ') text.append(' ')
                    text.append(normalized)
                }
            }
        }
        active?.let { links += RawBookLink(it.start, text.length, it.href, it.footnote) }
        val trimmed = text.toString().trim()
        val trimStart = text.indexOf(trimmed).coerceAtLeast(0)
        val filenamePrefix = Regex("(?i)^(?:ch|chapter)[-_ ]?\\d+\\.xhtml\\s*").find(trimmed)
        val prefixLength = filenamePrefix?.range?.last?.plus(1) ?: 0
        val raw = trimmed.drop(prefixLength).trimStart()
        val removed = prefixLength + (trimmed.drop(prefixLength).length - raw.length)
        val fixedAnchors = anchors.mapValues { (_, offset) -> (offset - trimStart - removed).coerceIn(0, raw.length) }
        val fixedLinks = links.map { it.copy(start = (it.start - trimStart - removed).coerceIn(0, raw.length),
            end = (it.end - trimStart - removed).coerceIn(0, raw.length)) }.filter { it.end > it.start }
        return ParsedChapter("", "", raw, fixedAnchors, fixedLinks)
    }

    private fun appendParagraphBreak(target: StringBuilder, single: Boolean = false) {
        val wanted = if (single) 1 else 2
        while (target.isNotEmpty() && target.last() == ' ') target.setLength(target.length - 1)
        var existing = 0
        for (i in target.length - 1 downTo 0) {
            if (target[i] == 10.toChar()) existing++ else break
        }
        repeat((wanted - existing).coerceAtLeast(0)) { target.append(10.toChar()) }
    }

    private fun parseDocx(bytes: ByteArray): String {
        val entries = unzip(bytes)
        val xml = entries["word/document.xml"]?.let(::decodeText)
            ?: throw IllegalArgumentException("فایل DOCX ساختار معتبری ندارد.")
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val output = StringBuilder()
        val paragraph = StringBuilder()
        var insideParagraph = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                    "p" -> {
                        insideParagraph = true
                        paragraph.clear()
                    }
                    "t" -> if (insideParagraph) paragraph.append(parser.nextText())
                    "tab" -> if (insideParagraph) paragraph.append('\t')
                    "br", "cr" -> if (insideParagraph) paragraph.append('\n')
                }
                XmlPullParser.END_TAG -> if (parser.name.substringAfter(':') == "p" && insideParagraph) {
                    if (output.isNotEmpty()) output.append("\n\n")
                    output.append(paragraph)
                    insideParagraph = false
                }
            }
            event = parser.next()
        }
        return output.toString().trim().ifBlank { throw IllegalArgumentException("متنی در فایل DOCX پیدا نشد.") }
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val files = LinkedHashMap<String, ByteArray>()
        var totalUncompressed = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = normalizeZipPath(entry.name)
                val relevant = name.equals("META-INF/container.xml", true) ||
                    name.equals("word/document.xml", true) || name.equals("content.xml", true) ||
                    name.endsWith(".opf", true) || name.endsWith(".ncx", true) || name.endsWith(".xhtml", true) || name.endsWith(".html", true)
                if (!entry.isDirectory && relevant) {
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        totalUncompressed += count
                        if (totalUncompressed > MAX_UNCOMPRESSED_DOCUMENT_BYTES) {
                            throw IllegalArgumentException("حجم محتوای فشرده‌گشایی‌شده بیش از حد مجاز است.")
                        }
                        out.write(buffer, 0, count)
                    }
                    files[name] = out.toByteArray()
                    if (files.size > MAX_ARCHIVE_TEXT_ENTRIES) {
                        throw IllegalArgumentException("تعداد بخش‌های داخل فایل بیش از حد مجاز است.")
                    }
                }
                zip.closeEntry()
            }
        }
        return files
    }

    private fun normalizeZipPath(path: String): String {
        val parts = ArrayDeque<String>()
        path.replace('\\', '/').split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeLast()
                else -> parts.addLast(part)
            }
        }
        return parts.joinToString("/")
    }

    private fun attr(tag: String, name: String): String? =
        Regex("(?:^|\\s)${Regex.escape(name)}\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE)
            .find(tag)?.groupValues?.getOrNull(1)

    private fun decodeText(bytes: ByteArray): String {
        return when {
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            else -> {
                val utf8 = String(bytes, Charsets.UTF_8)
                if (utf8.contains('\uFFFD')) {
                    runCatching { String(bytes, java.nio.charset.Charset.forName("windows-1256")) }.getOrDefault(utf8)
                } else utf8
            }
        }
    }

    private fun fb2ToText(xml: String): String {
        val withoutBinary = xml.replace(Regex("<(?:\\w+:)?binary[^>]*>.*?</(?:\\w+:)?binary>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
        return xmlToText(withoutBinary)
    }

    private fun xmlToText(xml: String): String {
        val normalized = xml
            .replace(Regex("</(?:[\\w.-]+:)?(?:p|h|title|subtitle|author|date|annotation|section)>\\s*", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<(?:[\\w.-]+:)?br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        return htmlToText(normalized)
    }

    private fun htmlToText(html: String): String {
        val withoutHidden = html.replace(Regex("<(script|style|head|noscript)[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
        val withBreaks = withoutHidden
            .replace(Regex("<(br|hr)\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|div|h[1-6]|li|tr|blockquote|section|article|pre|table)>\\s*", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "• ")
        return stripTagsAndDecode(withBreaks)
            .replace('\u00A0', ' ')
            .replace(Regex("[\\t ]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun stripTagsAndDecode(value: String): String = decodeEntities(value.replace(Regex("<[^>]+>"), " "))
        .replace('\u00A0', ' ')
        .replace(Regex("[\\t ]+"), " ").trim()

    private fun decodeEntities(value: String): String {
        var result = value
        val named = mapOf(
            "&amp;" to "&", "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"",
            "&apos;" to "'", "&nbsp;" to " ", "&mdash;" to "—", "&ndash;" to "–",
            "&lsquo;" to "‘", "&rsquo;" to "’", "&ldquo;" to "“", "&rdquo;" to "”",
        )
        named.forEach { (entity, character) -> result = result.replace(entity, character, ignoreCase = true) }
        result = Regex("&#(\\d+);").replace(result) { match ->
            match.groupValues[1].toIntOrNull()?.let { Character.toString(it) } ?: match.value
        }
        result = Regex("&#x([0-9a-fA-F]+);").replace(result) { match ->
            match.groupValues[1].toIntOrNull(16)?.let { Character.toString(it) } ?: match.value
        }
        return result
    }

    private fun rtfToText(rtf: String): String {
        val output = StringBuilder()
        var depth = 0
        var skipDestination = false
        var i = 0
        while (i < rtf.length) {
            val c = rtf[i]
            when {
                c == '{' -> {
                    depth++
                    if (i + 1 < rtf.length && rtf[i + 1] == '\\' && i + 2 < rtf.length && rtf[i + 2] == '*') skipDestination = true
                    i++
                }
                c == '}' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    if (depth == 0) skipDestination = false
                    i++
                }
                c == '\\' && i + 1 < rtf.length -> {
                    val next = rtf[i + 1]
                    when {
                        next == '\\' || next == '{' || next == '}' -> { if (!skipDestination) output.append(next); i += 2 }
                        next == '\'' && i + 3 < rtf.length -> {
                            val hex = rtf.substring(i + 2, i + 4).toIntOrNull(16)
                            if (!skipDestination && hex != null) output.append(hex.toChar())
                            i += 4
                        }
                        next == '~' -> { if (!skipDestination) output.append(' '); i += 2 }
                        next == '-' -> { if (!skipDestination) output.append('­'); i += 2 }
                        next.isLetter() -> {
                            var end = i + 1
                            while (end < rtf.length && rtf[end].isLetter()) end++
                            val word = rtf.substring(i + 1, end)
                            var numberEnd = end
                            if (numberEnd < rtf.length && (rtf[numberEnd] == '-' || rtf[numberEnd].isDigit())) {
                                numberEnd++
                                while (numberEnd < rtf.length && rtf[numberEnd].isDigit()) numberEnd++
                            }
                            val parameter = rtf.substring(end, numberEnd).toIntOrNull()
                            if (!skipDestination) when (word) {
                                "par", "line" -> output.append("\n\n")
                                "tab" -> output.append('\t')
                                "u" -> parameter?.let { output.append(it.toChar()) }
                            }
                            i = if (numberEnd < rtf.length && rtf[numberEnd] == ' ') numberEnd + 1 else numberEnd
                        }
                        else -> i += 2
                    }
                }
                else -> {
                    if (!skipDestination && c != '\r' && c != '\n') output.append(c)
                    i++
                }
            }
        }
        return output.toString().replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    private const val MAX_COMPRESSED_DOCUMENT_BYTES = 100 * 1024 * 1024
    private const val MAX_UNCOMPRESSED_DOCUMENT_BYTES = 128L * 1024L * 1024L
    private const val MAX_ARCHIVE_TEXT_ENTRIES = 2500

}
