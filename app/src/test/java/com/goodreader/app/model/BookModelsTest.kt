package com.goodreader.app.model

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookModelsTest {
    @Test
    fun bookRoundTripPreservesReadingStateAndHighlights() {
        val original = LibraryBook(
            id = "book-1",
            uri = "content://provider/book-1",
            title = "The Book",
            format = "epub",
            lastOpened = 123456L,
            progress = 0.42f,
            bookmarked = true,
            bookmarkLocation = 0.31f,
            highlights = listOf(HighlightRange(12, 24, 0xFFAABBCCL)),
            folderId = "folder-1",
            totalReadingSeconds = 9876L,
            notes = listOf(BookNote(id = "note-1", start = 10, end = 20, quote = "quoted text", text = "My note", createdAt = 765432L)),
            author = "Ursula K. Le Guin",
        )

        val decoded = ModelJson.decodeBooks(ModelJson.encodeBooks(listOf(original))).single()

        assertEquals(original.id, decoded.id)
        assertEquals(original.uri, decoded.uri)
        assertEquals(original.title, decoded.title)
        assertEquals(original.author, decoded.author)
        assertEquals(original.format, decoded.format)
        assertEquals(original.lastOpened, decoded.lastOpened)
        assertEquals(original.progress, decoded.progress, 0.0001f)
        assertTrue(decoded.bookmarked)
        assertEquals(original.bookmarkLocation, decoded.bookmarkLocation, 0.0001f)
        assertEquals(original.highlights, decoded.highlights)
        assertEquals(original.folderId, decoded.folderId)
        assertEquals(original.totalReadingSeconds, decoded.totalReadingSeconds)
        assertEquals(original.notes, decoded.notes)
    }

    @Test
    fun removingOneHighlightKeepsAllOtherHighlights() {
        val keep = HighlightRange(30, 42, 0xFFB9E6C7L)
        val remove = HighlightRange(12, 24, 0xFFFFE08AL)
        val book = LibraryBook(
            id = "book-highlights",
            uri = "content://provider/book",
            title = "Highlights",
            format = "epub",
            highlights = listOf(remove, keep),
        )

        val changed = book.withoutHighlight(remove)

        assertEquals(listOf(keep), changed.highlights)
        assertEquals(listOf(remove, keep), book.highlights)
    }

    @Test
    fun olderBookDataDefaultsReadingTimeToZero() {
        val legacy = JSONArray().put(
            JSONObject()
                .put("id", "legacy")
                .put("uri", "content://provider/legacy")
                .put("title", "Legacy book")
                .put("format", "txt")
                .put("progress", 0.5),
        )

        val decoded = ModelJson.decodeBooks(legacy.toString()).single()

        assertEquals(0L, decoded.totalReadingSeconds)
        assertTrue(decoded.notes.isEmpty())
        assertEquals("Legacy book", decoded.title)
        assertEquals("", decoded.author)
    }

    @Test
    fun invalidProgressAndReadingTimeAreClamped() {
        val raw = JSONArray().put(
            JSONObject()
                .put("id", "clamped")
                .put("uri", "content://provider/clamped")
                .put("title", "Clamped")
                .put("format", "txt")
                .put("progress", 4.0)
                .put("totalReadingSeconds", -120L),
        )

        val decoded = ModelJson.decodeBooks(raw.toString()).single()

        assertEquals(1f, decoded.progress, 0f)
        assertEquals(0L, decoded.totalReadingSeconds)
    }

    @Test
    fun folderRoundTripPreservesNamesAndIds() {
        val folders = listOf(
            LibraryFolder(id = "f1", name = "Classics"),
            LibraryFolder(id = "f2", name = "Research"),
        )

        val decoded = ModelJson.decodeFolders(ModelJson.encodeFolders(folders))

        assertEquals(folders, decoded)
        assertFalse(decoded.isEmpty())
    }

    @Test
    fun malformedStoredJsonDoesNotCrashTheLibrary() {
        assertTrue(ModelJson.decodeBooks("{not-json").isEmpty())
        assertTrue(ModelJson.decodeFolders("[not-json").isEmpty())
    }
}
