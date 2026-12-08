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

        books.filter {
            it.highlights.isNotEmpty() && !it.format.equals("pdf", ignoreCase = true)
        }.forEach { book ->
            val document = runCatching {
                DocumentImporter.load(context, Uri.parse(book.uri), "${book.title}.${book.format}")
            }.getOrNull() ?: return@forEach

            val validHighlights = book.highlights
                .sortedBy { it.start }
                .mapNotNull { range ->
                    val start = range.start.coerceIn(0, document.text.length)
                    val end = range.end.coerceIn(0, document.text.length)
                    if (end <= start) null
                    else document.text.substring(start, end).trim().takeIf { it.isNotBlank() }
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
}
