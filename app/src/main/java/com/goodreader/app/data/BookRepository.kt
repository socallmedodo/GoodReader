package com.goodreader.app.data

import android.content.Context
import android.net.Uri
import com.goodreader.app.model.LibraryBook
import com.goodreader.app.model.ModelJson

class BookRepository(context: Context) {
    private val preferences = context.getSharedPreferences("goodreader_library", Context.MODE_PRIVATE)

    fun load(): List<LibraryBook> = ModelJson.decodeBooks(preferences.getString(KEY_BOOKS, null))
        .sortedByDescending { it.lastOpened }

    fun addOrTouch(book: LibraryBook): List<LibraryBook> {
        val current = load().toMutableList()
        val existingIndex = current.indexOfFirst { it.uri == book.uri }
        if (existingIndex >= 0) {
            val old = current.removeAt(existingIndex)
            current.add(book.copy(id = old.id, progress = old.progress,
                bookmarked = old.bookmarked, bookmarkLocation = old.bookmarkLocation, highlights = old.highlights))
        } else {
            current.add(book)
        }
        save(current)
        return current.sortedByDescending { it.lastOpened }
    }

    fun update(bookId: String, transform: (LibraryBook) -> LibraryBook): List<LibraryBook> {
        val changed = load().map { if (it.id == bookId) transform(it) else it }
        save(changed)
        return changed.sortedByDescending { it.lastOpened }
    }

    fun remove(bookId: String): List<LibraryBook> {
        val changed = load().filterNot { it.id == bookId }
        save(changed)
        return changed
    }

    private fun save(books: List<LibraryBook>) {
        preferences.edit().putString(KEY_BOOKS, ModelJson.encodeBooks(books)).apply()
    }

    companion object {
        private const val KEY_BOOKS = "books_json"
    }
}

fun Uri.displayName(context: Context): String? {
    return runCatching {
        context.contentResolver.query(this, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}
