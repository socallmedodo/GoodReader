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
    val highlights: List<HighlightRange> = emptyList(),
    val folderId: String? = null,
    val totalReadingSeconds: Long = 0L,
    val notes: List<BookNote> = emptyList(),
    val author: String = "",
)

/** A user-created folder in the local library. */
data class LibraryFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
)

data class BookNote(
    val id: String = UUID.randomUUID().toString(),
    val start: Int,
    val end: Int,
    val quote: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class HighlightRange(
    val start: Int,
    val end: Int,
    val color: Long = 0xFFFFE08AL,
)

/** Returns a copy of the book with only the selected saved highlight removed. */
fun LibraryBook.withoutHighlight(range: HighlightRange): LibraryBook =
    copy(highlights = highlights.filterNot { it == range })

data class BookChapter(
    val title: String,
    val startOffset: Int,
)

data class BookLink(
    val start: Int,
    val end: Int,
    val targetOffset: Int,
    val isFootnote: Boolean = false,
)

data class LoadedBook(
    val title: String,
    val format: String,
    val text: String = "",
    val chapters: List<BookChapter> = emptyList(),
    val links: List<BookLink> = emptyList(),
)

enum class ReaderMode { PAGE, SCROLL }
enum class ReaderPalette { PAPER, WHITE, SEPIA, NIGHT }

data class ReaderSettings(
    val fontSize: Float = 21f,
    val fontFamily: String = "serif",
    val persianFontFamily: String = "naskh",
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
                put("author", book.author)
                put("format", book.format)
                put("lastOpened", book.lastOpened)
                put("progress", book.progress.toDouble())
                put("bookmarked", book.bookmarked)
                put("bookmarkLocation", book.bookmarkLocation.toDouble())
                put("folderId", book.folderId)
                put("totalReadingSeconds", book.totalReadingSeconds.coerceAtLeast(0L))
                put("notes", JSONArray().apply {
                    book.notes.forEach { note ->
                        put(JSONObject().apply {
                            put("id", note.id)
                            put("start", note.start)
                            put("end", note.end)
                            put("quote", note.quote)
                            put("text", note.text)
                            put("createdAt", note.createdAt)
                        })
                    }
                })
                put("highlights", JSONArray().apply {
                    book.highlights.forEach { range ->
                        put(JSONObject().apply { put("start", range.start); put("end", range.end); put("color", range.color) })
                    }
                })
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
                            author = item.optString("author", "").trim(),
                            format = item.optString("format", "txt"),
                            lastOpened = item.optLong("lastOpened", 0L),
                            progress = item.optDouble("progress", 0.0).toFloat().coerceIn(0f, 1f),
                            bookmarked = item.optBoolean("bookmarked", false),
                            bookmarkLocation = item.optDouble("bookmarkLocation", 0.0).toFloat().coerceIn(0f, 1f),
                            folderId = item.optString("folderId").takeIf { it.isNotBlank() && it != "null" },
                            totalReadingSeconds = item.optLong("totalReadingSeconds", 0L).coerceAtLeast(0L),
                            notes = item.optJSONArray("notes")?.let { savedNotes ->
                                buildList {
                                    for (j in 0 until savedNotes.length()) {
                                        val savedNote = savedNotes.optJSONObject(j) ?: continue
                                        val start = savedNote.optInt("start", -1)
                                        val end = savedNote.optInt("end", -1)
                                        val noteText = savedNote.optString("text").trim()
                                        if (start >= 0 && end > start && noteText.isNotBlank()) {
                                            add(
                                                BookNote(
                                                    id = savedNote.optString("id").ifBlank { UUID.randomUUID().toString() },
                                                    start = start,
                                                    end = end,
                                                    quote = savedNote.optString("quote"),
                                                    text = noteText,
                                                    createdAt = savedNote.optLong("createdAt", 0L),
                                                )
                                            )
                                        }
                                    }
                                }
                            }.orEmpty(),
                            highlights = item.optJSONArray("highlights")?.let { ranges ->
                                buildList {
                                    for (j in 0 until ranges.length()) {
                                        val range = ranges.optJSONObject(j) ?: continue
                                        val start = range.optInt("start", -1)
                                        val end = range.optInt("end", -1)
                                        if (start >= 0 && end > start) add(HighlightRange(start, end, range.optLong("color", 0xFFFFE08AL)))
                                    }
                                }
                            }.orEmpty(),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeFolders(folders: List<LibraryFolder>): String = JSONArray().apply {
        folders.forEach { folder ->
            put(JSONObject().apply {
                put("id", folder.id)
                put("name", folder.name)
            })
        }
    }.toString()

    fun decodeFolders(raw: String?): List<LibraryFolder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val name = item.optString("name").trim()
                    if (name.isNotBlank()) add(LibraryFolder(
                        id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                        name = name,
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }
}
