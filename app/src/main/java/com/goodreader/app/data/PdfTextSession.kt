package com.goodreader.app.data

import android.content.Context
import android.net.Uri
import android.util.LruCache
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min

/**
 * Character locations are normalized to the displayed page bounds (0f..1f).
 * One glyph may represent multiple UTF-16 characters, so its range can have length > 1.
 */
data class PdfTextGlyph(
    val start: Int,
    val end: Int,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

data class PdfTextPage(
    val pageIndex: Int,
    val text: String,
    val glyphs: List<PdfTextGlyph>,
) {
    /** Finds the nearest selectable character for a normalized point on the page. */
    fun nearestCharacter(normalizedX: Float, normalizedY: Float): Int? {
        if (glyphs.isEmpty() || !normalizedX.isFinite() || !normalizedY.isFinite()) return null
        var nearest = -1
        var nearestDistance = Float.MAX_VALUE
        glyphs.forEach { glyph ->
            val left = glyph.left
            val top = glyph.top
            val right = left + glyph.width
            val bottom = top + glyph.height
            val dx = when {
                normalizedX < left -> left - normalizedX
                normalizedX > right -> normalizedX - right
                else -> 0f
            }
            val dy = when {
                normalizedY < top -> top - normalizedY
                normalizedY > bottom -> normalizedY - bottom
                else -> 0f
            }
            val distance = dx * dx + dy * dy
            if (distance < nearestDistance) {
                nearestDistance = distance
                nearest = glyph.start
            }
        }
        // Do not select text when the long-press is far away from any glyph.
        return nearest.takeIf { nearest >= 0 && nearestDistance <= 0.035f * 0.035f }
    }

    /** Returns a word-like range containing the supplied UTF-16 character offset. */
    fun wordRangeAt(offset: Int): Pair<Int, Int>? {
        if (text.isEmpty()) return null
        val safe = offset.coerceIn(0, text.lastIndex)
        if (text[safe].isWhitespace()) return null
        var start = safe
        var end = safe + 1
        while (start > 0 && isWordCharacter(text[start - 1])) start--
        while (end < text.length && isWordCharacter(text[end])) end++
        return start to end
    }

    private fun isWordCharacter(character: Char): Boolean {
        if (character.isLetterOrDigit()) return true
        return when (Character.getType(character)) {
            Character.NON_SPACING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt() -> true
            else -> character == '\u200c' || character == '\u200d'
        }
    }
}

data class PdfSearchMatch(
    val pageIndex: Int,
    val start: Int,
    val end: Int,
)

data class PdfSearchOutcome(
    val match: PdfSearchMatch?,
    val hasExtractableText: Boolean,
)

/**
 * Keeps PDF page text extraction completely separate from PDF rendering.
 *
 * The PDDocument is opened lazily after the first Select/Search action. PDFBox is
 * configured with a small memory budget and a private cache directory; rendered
 * pages continue to use Android PdfRenderer.
 */
class PdfTextSession(
    context: Context,
    private val uri: Uri,
) : Closeable {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private val closeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var closed = false
    private var document: PDDocument? = null

    private val pageCache = object : LruCache<Int, PdfTextPage>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: Int, value: PdfTextPage): Int {
            val estimated = value.text.length * 2L + value.glyphs.size * 32L
            return estimated.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
        }
    }

    suspend fun loadPage(pageIndex: Int): PdfTextPage = withContext(Dispatchers.IO) {
        mutex.withLock { loadPageLocked(pageIndex) }
    }

    /**
     * Searches lazily, one page at a time, beginning at the current page and wrapping once.
     * Only the last few extracted pages remain in the bounded in-memory cache.
     */
    suspend fun findNext(
        query: String,
        startPage: Int,
        startOffset: Int? = null,
    ): PdfSearchOutcome = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext PdfSearchOutcome(null, false)
        mutex.withLock {
            val pdf = ensureDocumentLocked()
            val count = pdf.numberOfPages
            if (count <= 0) return@withLock PdfSearchOutcome(null, false)

            var foundAnyText = false
            val firstPage = startPage.coerceIn(0, count - 1)
            var firstPageText: PdfTextPage? = null
            val firstOffset = startOffset?.coerceAtLeast(0)
            for (step in 0 until count) {
                val index = (firstPage + step) % count
                val page = loadPageLocked(index)
                if (step == 0) firstPageText = page
                if (page.text.isNotBlank()) foundAnyText = true

                val from = if (step == 0) (firstOffset ?: 0).coerceIn(0, page.text.length) else 0
                val matchAt = page.text.indexOf(cleanQuery, from, ignoreCase = true)
                if (matchAt >= 0) {
                    return@withLock PdfSearchOutcome(
                        PdfSearchMatch(index, matchAt, (matchAt + cleanQuery.length).coerceAtMost(page.text.length)),
                        foundAnyText,
                    )
                }
            }
            // Wrap to the beginning of the starting page only after checking every other page.
            val start = firstOffset ?: 0
            val originalPage = firstPageText
            if (start > 0 && originalPage != null) {
                val wrapped = originalPage.text.indexOf(cleanQuery, 0, ignoreCase = true)
                if (wrapped >= 0 && wrapped < start) {
                    return@withLock PdfSearchOutcome(
                        PdfSearchMatch(firstPage, wrapped, (wrapped + cleanQuery.length).coerceAtMost(originalPage.text.length)),
                        foundAnyText,
                    )
                }
            }
            PdfSearchOutcome(null, foundAnyText)
        }
    }

    private fun loadPageLocked(pageIndex: Int): PdfTextPage {
        check(!closed) { "PDF text session is closed." }
        pageCache.get(pageIndex)?.let { return it }
        val pdf = ensureDocumentLocked()
        require(pageIndex in 0 until pdf.numberOfPages) { "PDF page is out of range." }

        val stripper = PositionedPdfTextStripper().apply {
            startPage = pageIndex + 1
            endPage = pageIndex + 1
            // Keep the PDF's content-stream order. This avoids forcing left-to-right
            // reordering on Persian/Arabic text; glyph boxes retain their actual positions.
            sortByPosition = false
        }
        val output = StringWriter()
        stripper.writeText(pdf, output)
        val fullText = output.toString()
        val limitedText = if (fullText.length > PdfOffsetCodec.MAX_PAGE_CHARS) {
            fullText.substring(0, PdfOffsetCodec.MAX_PAGE_CHARS)
        } else fullText
        val glyphs = stripper.glyphs
            .asSequence()
            .filter { it.start < limitedText.length }
            .map { glyph ->
                glyph.copy(end = glyph.end.coerceAtMost(limitedText.length))
            }
            .filter { it.end > it.start }
            .toList()
        return PdfTextPage(pageIndex, limitedText, glyphs).also { pageCache.put(pageIndex, it) }
    }

    private fun ensureDocumentLocked(): PDDocument {
        check(!closed) { "PDF text session is closed." }
        document?.let { return it }
        initializePdfBox(appContext)
        val tempDirectory = File(appContext.cacheDir, "pdfbox-text-cache")
        if (!tempDirectory.exists() && !tempDirectory.mkdirs()) {
            throw IOException("Could not prepare temporary storage for PDF text tools.")
        }
        val memory = MemoryUsageSetting.setupMixed(MAX_MAIN_MEMORY_BYTES)
            .setTempDir(tempDirectory)
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw IOException("Could not open this PDF for text extraction.")
        val loaded = input.use { PDDocument.load(it, memory) }
        document = loaded
        return loaded
    }

    override fun close() {
        if (closed) return
        closed = true
        // Closing PDFBox can wait for an in-progress extraction. Do it off the UI thread.
        closeScope.launch {
            mutex.withLock {
                runCatching { document?.close() }
                document = null
                pageCache.evictAll()
            }
        }
    }

    private class PositionedPdfTextStripper : PDFTextStripper() {
        val glyphs = mutableListOf<PdfTextGlyph>()

        override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
            val outputOffset = (output as? StringWriter)?.buffer?.length ?: 0
            var cursor = 0
            textPositions.forEach { position ->
                val unicode = position.unicode.orEmpty()
                if (unicode.isNotEmpty()) {
                    var localStart = text.indexOf(unicode, cursor)
                    if (localStart < 0) localStart = text.indexOf(unicode)
                    if (localStart >= 0) {
                        val pageWidth = if (position.rotation == 90 || position.rotation == 270) {
                            position.pageHeight
                        } else position.pageWidth
                        val pageHeight = if (position.rotation == 90 || position.rotation == 270) {
                            position.pageWidth
                        } else position.pageHeight
                        if (pageWidth > 0f && pageHeight > 0f) {
                            val left = (position.x / pageWidth).coerceIn(0f, 1f)
                            val top = (position.y / pageHeight).coerceIn(0f, 1f)
                            val width = (position.width / pageWidth).coerceIn(0.001f, 1f)
                            val height = (position.height / pageHeight).coerceIn(0.001f, 1f)
                            val start = outputOffset + localStart
                            glyphs += PdfTextGlyph(
                                start = start,
                                end = start + unicode.length,
                                left = left,
                                top = top,
                                width = width,
                                height = height,
                            )
                        }
                        cursor = localStart + unicode.length
                    }
                }
            }
            super.writeString(text, textPositions)
        }
    }

    companion object {
        private const val MAX_MAIN_MEMORY_BYTES = 6L * 1024L * 1024L
        private const val MAX_CACHE_BYTES = 2 * 1024 * 1024
        private val pdfBoxInitialized = AtomicBoolean(false)
        private val initializationLock = Any()

        private fun initializePdfBox(context: Context) {
            if (pdfBoxInitialized.get()) return
            synchronized(initializationLock) {
                if (!pdfBoxInitialized.get()) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized.set(true)
                }
            }
        }
    }
}

/**
 * Existing note/highlight models store Int offsets. PDF text uses a stable virtual
 * offset space: pageIndex * PAGE_STRIDE + characterOffset.
 */
object PdfOffsetCodec {
    const val PAGE_STRIDE = 100_000
    const val MAX_PAGE_CHARS = PAGE_STRIDE - 1

    fun encode(pageIndex: Int, characterOffset: Int): Int {
        require(pageIndex >= 0) { "PDF page index must not be negative." }
        val safeOffset = characterOffset.coerceIn(0, MAX_PAGE_CHARS)
        require(pageIndex.toLong() * PAGE_STRIDE + safeOffset <= Int.MAX_VALUE) {
            "This PDF has too many pages for text annotations in this version."
        }
        return pageIndex * PAGE_STRIDE + safeOffset
    }

    fun pageIndex(encodedOffset: Int): Int = encodedOffset.coerceAtLeast(0) / PAGE_STRIDE

    fun characterOffset(encodedOffset: Int): Int = encodedOffset.coerceAtLeast(0) % PAGE_STRIDE
}
