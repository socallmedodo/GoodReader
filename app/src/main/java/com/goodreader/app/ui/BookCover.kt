package com.goodreader.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Html
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Loads the actual EPUB cover or the first PDF page. Other text formats receive
 * a small first-page preview rendered from their real opening text.
 */
object BookCoverLoader {
    fun load(context: Context, uri: Uri, format: String, title: String): Bitmap? = runCatching {
        val key = sha256(uri.toString())
        val cacheDirectory = File(context.cacheDir, "book-covers").apply { mkdirs() }
        val cacheFile = File(cacheDirectory, "$key.png")
        val sourceFile = File(cacheDirectory, "$key.source")
        if (cacheFile.exists() && cacheFile.length() > 0) {
            sourceFile.delete()
            BitmapFactory.decodeFile(cacheFile.absolutePath)?.let { return it }
        }

        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            context.contentResolver.openInputStream(uri)?.use { input ->
                sourceFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 110L * 1024L * 1024L) { "Book is too large to create a cover preview." }
                        output.write(buffer, 0, count)
                    }
                }
            } ?: return null
        }

        val bitmap = when (format.lowercase()) {
            "pdf" -> renderPdfFirstPage(sourceFile)
            "epub" -> renderEpubCoverOrFirstPage(sourceFile, title)
            "docx" -> renderTextPreview(extractDocxText(sourceFile), title)
            "odt" -> renderTextPreview(extractZipText(sourceFile, "content.xml"), title)
            "html", "htm", "xhtml" -> renderTextPreview(readText(sourceFile), title)
            "rtf" -> renderTextPreview(readText(sourceFile).replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), " ").replace(Regex("[{}]"), ""), title)
            else -> renderTextPreview(readText(sourceFile), title)
        } ?: return null

        cacheFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sourceFile.delete()
        bitmap
    }.getOrNull()

    private fun renderPdfFirstPage(file: File): Bitmap? {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        descriptor.use { fd ->
            PdfRenderer(fd).use { renderer ->
                if (renderer.pageCount == 0) return null
                renderer.openPage(0).use { page ->
                    val width = 420
                    val height = (width.toFloat() * page.height / page.width).toInt().coerceIn(420, 680)
                    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    }

    private fun renderEpubCoverOrFirstPage(file: File, title: String): Bitmap? {
        ZipFile(file).use { zip ->
            val container = zip.getEntry("META-INF/container.xml")?.let { zip.getInputStream(it).bufferedReader().use { r -> r.readText() } }.orEmpty()
            val opfPath = Regex("full-path\\s*=\\s*[\\\"']([^\\\"']+)[\\\"']", RegexOption.IGNORE_CASE)
                .find(container)?.groupValues?.getOrNull(1)
            val opfEntry = opfPath?.let { zip.getEntry(it) }
                ?: zip.entries().asSequence().firstOrNull { it.name.endsWith(".opf", true) }
            val opf = opfEntry?.let { zip.getInputStream(it).bufferedReader().use { r -> r.readText() } }.orEmpty()
            val opfDirectory = opfPath?.substringBeforeLast('/', "").orEmpty()

            data class Item(val id: String, val href: String, val mediaType: String, val properties: String)
            val items = Regex("<item\\b([^>]*)/?>", RegexOption.IGNORE_CASE).findAll(opf).mapNotNull { match ->
                val attributes = match.groupValues[1]
                val id = attribute(attributes, "id") ?: return@mapNotNull null
                val href = attribute(attributes, "href") ?: return@mapNotNull null
                Item(id, href, attribute(attributes, "media-type").orEmpty(), attribute(attributes, "properties").orEmpty())
            }.toList()

            val legacyCoverId = Regex("<meta\\b[^>]*name=[\\\"']cover[\\\"'][^>]*content=[\\\"']([^\\\"']+)[\\\"']", RegexOption.IGNORE_CASE)
                .find(opf)?.groupValues?.getOrNull(1)
            val coverItem = items.firstOrNull { it.properties.split(Regex("\\s+")).contains("cover-image") }
                ?: items.firstOrNull { it.id == legacyCoverId }
            val coverPath = coverItem?.let { resolvePath(opfDirectory, it.href) }
            val coverBytes = coverPath?.let { path ->
                zip.getEntry(path)?.let { entry ->
                    if (entry.size in 1..12_000_000) zip.getInputStream(entry).use { it.readBytes() } else null
                }
            }
            if (coverBytes != null) {
                decodeThumbnail(coverBytes)?.let { return it }
            }

            val spineId = Regex("<itemref\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
                .find(opf)?.let { attribute(it.groupValues[1], "idref") }
            val firstChapter = items.firstOrNull { it.id == spineId }
            val chapterPath = firstChapter?.let { resolvePath(opfDirectory, it.href) }
            val openingText = chapterPath?.let { path ->
                zip.getEntry(path)?.let { zip.getInputStream(it).bufferedReader().use { reader -> reader.readText() } }
            }.orEmpty()
            return renderTextPreview(openingText, title)
        }
    }

    private fun decodeThumbnail(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 840 || bounds.outHeight / sample > 1200) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val targetWidth = 420
        if (decoded.width <= targetWidth) return decoded
        val targetHeight = (decoded.height.toFloat() * targetWidth / decoded.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    private fun extractDocxText(file: File): String = runCatching {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("word/document.xml") ?: return@use ""
            val xml = zip.getInputStream(entry).bufferedReader().use { it.readText() }
            Regex("<w:p\\b.*?</w:p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .findAll(xml).take(18).joinToString("\\n\\n") { paragraph ->
                    Regex("<w:t\\b[^>]*>(.*?)</w:t>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                        .findAll(paragraph.value).joinToString("") { Html.fromHtml(it.groupValues[1], Html.FROM_HTML_MODE_LEGACY).toString() }
                }
        }
    }.getOrDefault("")

    private fun extractZipText(file: File, entryName: String): String = runCatching {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry(entryName) ?: return@use ""
            zip.getInputStream(entry).bufferedReader().use { it.readText() }
        }
    }.getOrDefault("")

    private fun readText(file: File): String = runCatching {
        file.inputStream().bufferedReader(Charsets.UTF_8).use { it.readText().take(18_000) }
    }.getOrDefault("")

    private fun renderTextPreview(raw: String, title: String): Bitmap {
        val width = 420
        val height = 560
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(250, 248, 242))
        val margin = 38f
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(37, 43, 38) }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(158, 143, 119); strokeWidth = 2f }
        canvas.drawLine(margin, 40f, margin + 78f, 40f, muted)
        ink.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        ink.textSize = 12f
        canvas.drawText("GOODREADER  /  FIRST PAGE", margin, 67f, ink)
        ink.typeface = Typeface.create("serif", Typeface.BOLD)
        ink.textSize = 23f
        val heading = title.take(70)
        val titleLayout = StaticLayout.Builder.obtain(heading, 0, heading.length,
            TextPaint(ink), (width - margin * 2).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setMaxLines(3).build()
        canvas.save()
        canvas.translate(margin, 105f)
        titleLayout.draw(canvas)
        canvas.restore()

        val plain = Html.fromHtml(raw.take(16_000), Html.FROM_HTML_MODE_LEGACY).toString()
            .replace(Regex("[\\t ]+"), " ").trim()
        val body = plain.take(4200)
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(70, 70, 65)
            textSize = 16f
            typeface = Typeface.create("serif", Typeface.NORMAL)
        }
        val bodyTop = 118f + titleLayout.height + 16f
        val bodyLayout = StaticLayout.Builder.obtain(body, 0, body.length, bodyPaint, (width - margin * 2).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(3f, 1.0f).setIncludePad(false).setMaxLines(17).build()
        canvas.save()
        canvas.translate(margin, bodyTop)
        bodyLayout.draw(canvas)
        canvas.restore()
        canvas.drawLine(margin, height - 31f, width - margin, height - 31f, muted)
        return bitmap
    }

    private fun attribute(tag: String, name: String): String? =
        Regex("(?:^|\\s)${Regex.escape(name)}\\s*=\\s*[\\\"']([^\\\"']*)[\\\"']", RegexOption.IGNORE_CASE)
            .find(tag)?.groupValues?.getOrNull(1)

    private fun resolvePath(base: String, href: String): String {
        val path = href.substringBefore('#').substringBefore('?').replace("%20", " ")
        val parts = ArrayDeque<String>()
        (if (path.startsWith("/")) path.removePrefix("/") else listOf(base, path).filter { it.isNotBlank() }.joinToString("/"))
            .replace('\\', '/').split('/').forEach {
                when (it) {
                    "", "." -> Unit
                    ".." -> if (parts.isNotEmpty()) parts.removeLast()
                    else -> parts.addLast(it)
                }
            }
        return parts.joinToString("/")
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
