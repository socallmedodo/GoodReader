package com.goodreader.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodreader.app.data.DocumentImporter
import com.goodreader.app.data.PdfOffsetCodec
import com.goodreader.app.data.PdfTextSession
import com.goodreader.app.model.HighlightRange
import com.goodreader.app.model.LibraryBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class BookHighlightEntry(
    val range: HighlightRange,
    val excerpt: String,
    val pageNumber: Int? = null,
)

@Composable
internal fun BookHighlightsDialog(
    book: LibraryBook,
    onDismiss: () -> Unit,
    onOpen: (HighlightRange) -> Unit,
    onDelete: (HighlightRange) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var entries by remember(book.id, book.highlights) { mutableStateOf<List<BookHighlightEntry>?>(null) }
    var loadError by remember(book.id, book.highlights) { mutableStateOf<String?>(null) }

    LaunchedEffect(book.id, book.uri, book.format, book.highlights) {
        entries = null
        loadError = null
        if (book.highlights.isEmpty()) {
            entries = emptyList()
        } else {
            runCatching { loadBookHighlightEntries(context, book) }
                .onSuccess { entries = it }
                .onFailure { error ->
                    loadError = error.message ?: "Some highlight text could not be loaded."
                    entries = book.highlights.sortedBy { it.start }.map { range ->
                        BookHighlightEntry(
                            range = range,
                            excerpt = "The saved location is available, but its text preview could not be loaded.",
                            pageNumber = if (book.format.equals("pdf", true)) PdfOffsetCodec.pageIndex(range.start) + 1 else null,
                        )
                    }
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Text highlights", fontSize = 19.sp)
                Text(
                    "${book.title} · ${book.highlights.size} saved",
                    fontSize = 11.sp,
                    color = Color(0xFF827B72),
                    maxLines = 2,
                )
            }
        },
        text = {
            when {
                entries == null -> {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(10.dp))
                        Text("Loading saved passages…", fontSize = 12.sp)
                    }
                }
                entries!!.isEmpty() -> {
                    Text(
                        "There are no saved highlights in this book yet. Select a passage while reading and choose a highlight colour.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFF77766F),
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (loadError != null) {
                            Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                        }
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = entries!!,
                                key = { "${it.range.start}:${it.range.end}:${it.range.color}" },
                            ) { entry ->
                                Card(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F4EE)),
                                ) {
                                    Column(
                                        Modifier.fillMaxWidth().padding(11.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                Modifier.size(10.dp).background(Color(entry.range.color.toInt()), CircleShape),
                                            )
                                            Spacer(Modifier.size(7.dp))
                                            Text(
                                                entry.pageNumber?.let { "PDF · Page $it" } ?: "Saved passage",
                                                fontSize = 10.sp,
                                                color = Color(0xFF827B72),
                                            )
                                        }
                                        Text(
                                            "“${entry.excerpt}”",
                                            fontSize = 13.sp,
                                            lineHeight = 19.sp,
                                            color = Color(0xFF242A26),
                                        )
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            TextButton(onClick = { onDelete(entry.range) }) {
                                                Text("Remove", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                                            }
                                            TextButton(onClick = { onOpen(entry.range) }) {
                                                Text("Open in book", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        },
    )
}

private suspend fun loadBookHighlightEntries(
    context: Context,
    book: LibraryBook,
): List<BookHighlightEntry> = withContext(Dispatchers.IO) {
    val ranges = book.highlights.filter { it.start >= 0 && it.end > it.start }.sortedBy { it.start }
    if (ranges.isEmpty()) return@withContext emptyList()

    if (book.format.equals("pdf", ignoreCase = true)) {
        val session = PdfTextSession(context, Uri.parse(book.uri))
        try {
            val result = ArrayList<BookHighlightEntry>(ranges.size)
            for (range in ranges) {
                val firstPageIndex = PdfOffsetCodec.pageIndex(range.start)
                val lastPageIndex = PdfOffsetCodec.pageIndex((range.end - 1).coerceAtLeast(range.start))
                val excerptBuilder = StringBuilder()
                for (pageIndex in firstPageIndex..lastPageIndex) {
                    val page = session.loadPage(pageIndex)
                    val start = if (pageIndex == firstPageIndex) {
                        PdfOffsetCodec.characterOffset(range.start).coerceIn(0, page.text.length)
                    } else 0
                    val end = if (pageIndex == lastPageIndex) {
                        PdfOffsetCodec.characterOffset(range.end).coerceIn(0, page.text.length)
                    } else page.text.length
                    if (end > start) {
                        if (excerptBuilder.isNotEmpty()) excerptBuilder.append('\n')
                        excerptBuilder.append(page.text.substring(start, end))
                    }
                }
                val excerpt = excerptBuilder.toString().trim()
                result += BookHighlightEntry(
                    range = range,
                    excerpt = excerpt.ifBlank { "No selectable text was extracted for this saved location." },
                    pageNumber = firstPageIndex + 1,
                )
            }
            result
        } finally {
            session.close()
        }
    } else {
        val document = DocumentImporter.load(
            context,
            Uri.parse(book.uri),
            "${book.title}.${book.format}",
        )
        ranges.map { range ->
            val start = range.start.coerceIn(0, document.text.length)
            val end = range.end.coerceIn(0, document.text.length)
            val excerpt = if (end > start) document.text.substring(start, end).trim() else ""
            BookHighlightEntry(
                range = range,
                excerpt = excerpt.ifBlank { "The saved text is no longer available at this location." },
            )
        }
    }
}
