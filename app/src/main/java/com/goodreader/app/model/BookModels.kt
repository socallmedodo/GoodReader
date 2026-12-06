package com.goodreader.app.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A document that has been added to the user's local library. */
data class LibraryBook(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val title: String,
    val format: String,
    val lastOpened: Long = System.currentTimeMillis(),
    val progress: Float = 0f,
    val bookmarked: Boolean = false,
    val bookmarkLocation: Float = 0f,
)

data class BookChapter(
    val title: String,
    val startOffset: Int,
)

data class LoadedBook(
    val title: String,
    val format: String,
    val text: String = "",
    val chapters: List<BookChapter> = emptyList(),
)

enum class ReaderMode { PAGE, SCROLL }
enum class ReaderPalette { PAPER, WHITE, SEPIA, NIGHT }

data class ReaderSettings(
    val fontSize: Float = 21f,
    val fontFamily: String = "serif",
    val lineSpacing: Float = 1.75f,
    val pageMargin: Float = 22f,
    val palette: ReaderPalette = ReaderPalette.PAPER,
    val warmth: Float = 0.22f,
    val brightness: Float = 0.9f,
    val mode: ReaderMode = ReaderMode.PAGE,
    val keepScreenOn: Boolean = true,
)

object ModelJson {
    fun encodeBooks(books: List<LibraryBook>): String = JSONArray().apply {
        books.forEach { book ->
            put(JSONObject().apply {
                put("id", book.id)
                put("uri", book.uri)
                put("title", book.title)
                put("format", book.format)
                put("lastOpened", book.lastOpened)
                put("progress", book.progress.toDouble())
                put("bookmarked", book.bookmarked)
                put("bookmarkLocation", book.bookmarkLocation.toDouble())
            })
        }
    }.toString()

    fun decodeBooks(raw: String?): List<LibraryBook> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    add(
                        LibraryBook(
                            id = item.optString("id", UUID.randomUUID().toString()),
                            uri = item.getString("uri"),
                            title = item.optString("title", "بدون عنوان"),
                            format = item.optString("format", "txt"),
                            lastOpened = item.optLong("lastOpened", 0L),
                            progress = item.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
                            bookmarked = item.optBoolean("bookmarked", false),
                            bookmarkLocation = item.optDouble("bookmarkLocation", 0.0).toFloat().coerceIn(0f, 1f),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
