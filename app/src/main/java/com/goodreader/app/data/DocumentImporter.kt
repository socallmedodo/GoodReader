package com.goodreader.app.data

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.goodreader.app.model.BookChapter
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

    private fun parseEpub(bytes: ByteArray, fallbackTitle: String): LoadedBook {
        val entries = unzip(bytes)
        val container = entries["META-INF/container.xml"]?.let(::decodeText).orEmpty()
        val opfPath = Regex("full-path\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
            .find(container)?.groupValues?.getOrNull(1)
        val opf = opfPath?.let { entries[it] }?.let(::decodeText)
            ?: entries.entries.firstOrNull { it.key.endsWith(".opf", true) }?.value?.let(::decodeText)
            ?: throw IllegalArgumentException("ساختار EPUB معتبر نیست؛ فایل package پیدا نشد.")

        val title = Regex("<dc:title[^>]*>(.*?)</dc:title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(opf)?.groupValues?.getOrNull(1)?.let(::stripTagsAndDecode)?.takeIf { it.isNotBlank() }
            ?: fallbackTitle
        val opfDirectory = opfPath?.substringBeforeLast('/', "").orEmpty()

        data class ManifestItem(val href: String, val mediaType: String)
        val manifest = Regex("<item\\b([^>]*?)?/?>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(opf).mapNotNull { match ->
                val tag = match.groupValues[1]
                val id = attr(tag, "id") ?: return@mapNotNull null
                val href = attr(tag, "href") ?: return@mapNotNull null
                val type = attr(tag, "media-type").orEmpty()
                id to ManifestItem(href, type)
            }.toMap()
        val spineIds = Regex("<itemref\\b([^>]*?)/?>", RegexOption.IGNORE_CASE)
            .findAll(opf).mapNotNull { attr(it.groupValues[1], "idref") }.toList()

        val chapters = mutableListOf<BookChapter>()
        val body = StringBuilder()
        val ordered = spineIds.mapNotNull { id -> manifest[id] }
        val fallbackFiles = if (ordered.isEmpty()) entries.keys.filter { it.endsWith(".xhtml", true) || it.endsWith(".html", true) }
            .sorted().map { ManifestItem(it, "application/xhtml+xml") } else ordered

        fallbackFiles.forEachIndexed { index, item ->
            val relativePath = if (item.href.startsWith("/")) item.href.removePrefix("/")
                else listOf(opfDirectory, item.href).filter { it.isNotBlank() }.joinToString("/")
            val normalizedPath = normalizeZipPath(relativePath)
            val chapterBytes = entries[normalizedPath] ?: entries[item.href] ?: return@forEachIndexed
            val chapterHtml = decodeText(chapterBytes)
            val chapterText = htmlToText(chapterHtml).trim()
            if (chapterText.isNotBlank()) {
                val heading = Regex("<(?:h1|h2|title)[^>]*>(.*?)</(?:h1|h2|title)>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(chapterHtml)?.groupValues?.getOrNull(1)?.let(::stripTagsAndDecode)?.takeIf { it.isNotBlank() }
                    ?: "فصل ${index + 1}"
                if (body.isNotEmpty()) body.append("\n\n")
                chapters += BookChapter(heading, body.length)
                body.append(chapterText)
            }
        }

        if (body.isEmpty()) throw IllegalArgumentException("متن قابل‌خواندن در این EPUB پیدا نشد.")
        return LoadedBook(title, "epub", body.toString(), chapters)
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
                    name.endsWith(".opf", true) || name.endsWith(".xhtml", true) || name.endsWith(".html", true)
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
