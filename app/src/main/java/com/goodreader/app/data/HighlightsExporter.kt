package com.goodreader.app.data

import android.content.Context
import android.net.Uri
import com.goodreader.app.model.LibraryBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object HighlightsExporter {
    suspend fun buildMarkdown(context: Context, books: List<LibraryBook>): String = withContext(Dispatchers.IO) {
        val output = StringBuilder("# GoodReader — Reading highlights\n\n")
        var exported = 0

        books.filter { it.highlights.isNotEmpty() }.forEach { book ->
            val validHighlights = if (book.format == "pdf") {
                runCatching { extractPdfHighlights(context, book) }.getOrDefault(emptyList())
            } else {
                runCatching {
                    DocumentImporter.load(context, Uri.parse(book.uri), book.title + "." + book.format)
                }.getOrNull()?.let { document ->
                    book.highlights
                        .sortedBy { it.start }
                        .mapNotNull { range ->
                            val start = range.start.coerceIn(0, document.text.length)
                            val end = range.end.coerceIn(0, document.text.length)
                            if (end <= start) null else document.text.substring(start, end).trim().takeIf { it.isNotBlank() }
                        }
                }.orEmpty()
            }

            if (validHighlights.isNotEmpty()) {
                output.append("## ").append(book.title).append("\n\n")
                output.append("_").append(book.format.uppercase()).append("_\n\n")
                validHighlights.forEach { quote ->
                    output.append("> ").append(quote.replace("\n", "\n> ")).append("\n\n")
                    exported++
                }
            }
        }

        if (exported == 0) "" else output.toString()
    }

    private suspend fun extractPdfHighlights(context: Context, book: LibraryBook): List<String> {
        val session = PdfTextSession(context, Uri.parse(book.uri))
        return try {
            val result = mutableListOf<String>()
            val grouped = book.highlights
                .filter { it.end > it.start }
                .groupBy { PdfOffsetCodec.pageIndex(it.start) }
                .toSortedMap()

            grouped.forEach { (pageIndex, ranges) ->
                val page = session.loadPage(pageIndex)
                ranges.sortedBy { it.start }.forEach { range ->
                    val start = PdfOffsetCodec.characterOffset(range.start).coerceIn(0, page.text.length)
                    val endPage = PdfOffsetCodec.pageIndex(range.end - 1)
                    val end = if (endPage == pageIndex) {
                        PdfOffsetCodec.characterOffset(range.end).coerceIn(0, page.text.length)
                    } else {
                        page.text.length
                    }
                    if (end > start) {
                        page.text.substring(start, end).trim().takeIf { it.isNotBlank() }?.let(result::add)
                    }
                }
            }
            result
        } finally {
            session.close()
        }
    }
}
