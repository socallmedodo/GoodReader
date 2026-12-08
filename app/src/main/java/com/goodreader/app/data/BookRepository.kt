package com.goodreader.app.data

import android.content.Context
import android.net.Uri
import com.goodreader.app.model.LibraryBook
import com.goodreader.app.model.LibraryFolder
import com.goodreader.app.model.ModelJson

class BookRepository(context: Context) {
    private val preferences = context.getSharedPreferences("goodreader_library", Context.MODE_PRIVATE)

    fun load(): List<LibraryBook> = ModelJson.decodeBooks(preferences.getString(KEY_BOOKS, null))
        .map { book ->
            val progressKey = progressKey(book.id)
            val lastOpenedKey = lastOpenedKey(book.id)
            val readingSecondsKey = readingSecondsKey(book.id)
            book.copy(
                progress = if (preferences.contains(progressKey)) {
                    preferences.getFloat(progressKey, book.progress).coerceIn(0f, 1f)
                } else book.progress,
                lastOpened = if (preferences.contains(lastOpenedKey)) {
                    preferences.getLong(lastOpenedKey, book.lastOpened).coerceAtLeast(0L)
                } else book.lastOpened,
                totalReadingSeconds = if (preferences.contains(readingSecondsKey)) {
                    preferences.getLong(readingSecondsKey, book.totalReadingSeconds).coerceAtLeast(0L)
                } else book.totalReadingSeconds,
            )
        }
        .sortedByDescending { it.lastOpened }

    /**
     * Stores frequently changing reading position separately from the full library JSON.
     * This keeps scroll/page progress updates cheap and avoids rewriting notes and highlights.
     */
    fun updateProgress(bookId: String, progress: Float) {
        preferences.edit()
            .putFloat(progressKey(bookId), progress.coerceIn(0f, 1f))
            .putLong(lastOpenedKey(bookId), System.currentTimeMillis())
            .apply()
    }

    fun addOrTouch(book: LibraryBook): List<LibraryBook> {
        val current = load().toMutableList()
        val existingIndex = current.indexOfFirst { it.uri == book.uri }
        if (existingIndex >= 0) {
            val old = current.removeAt(existingIndex)
            current.add(book.copy(
                id = old.id,
                title = old.title,
                author = old.author.ifBlank { book.author },
                progress = old.progress,
                bookmarked = old.bookmarked,
                bookmarkLocation = old.bookmarkLocation,
                highlights = old.highlights,
                folderId = book.folderId ?: old.folderId,
                totalReadingSeconds = old.totalReadingSeconds,
                notes = old.notes,
            ))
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
        clearProgressMetadata(setOf(bookId))
        return changed
    }

    fun loadFolders(): List<LibraryFolder> = ModelJson.decodeFolders(preferences.getString(KEY_FOLDERS, null))

    fun createFolder(name: String): LibraryFolder {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Enter a folder name." }
        require(loadFolders().none { it.name.equals(cleanName, ignoreCase = true) }) {
            "A folder with this name already exists."
        }
        val folder = LibraryFolder(name = cleanName)
        saveFolders(loadFolders() + folder)
        return folder
    }

    /**
     * Records time without decoding and rewriting the entire library JSON on every timer tick.
     * The sidecar value is merged into the book model by [load] and included in SharedPreferences backups.
     */
    fun recordReadingTime(bookId: String, seconds: Long) {
        if (seconds <= 0L) return
        val key = readingSecondsKey(bookId)
        val current = if (preferences.contains(key)) {
            preferences.getLong(key, 0L)
        } else {
            ModelJson.decodeBooks(preferences.getString(KEY_BOOKS, null))
                .firstOrNull { it.id == bookId }?.totalReadingSeconds ?: 0L
        }
        preferences.edit().putLong(key, (current + seconds).coerceAtLeast(0L)).apply()
    }

    fun addReadingTime(bookId: String, seconds: Long): List<LibraryBook> {
        recordReadingTime(bookId, seconds)
        return load()
    }

    fun renameFolder(folderId: String, name: String): List<LibraryFolder> {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Enter a folder name." }
        require(loadFolders().none { it.id != folderId && it.name.equals(cleanName, ignoreCase = true) }) {
            "A folder with this name already exists."
        }
        val changed = loadFolders().map { if (it.id == folderId) it.copy(name = cleanName) else it }
        require(changed.any { it.id == folderId }) { "This folder no longer exists." }
        saveFolders(changed)
        return changed
    }

    fun deleteFolder(folderId: String): List<LibraryFolder> {
        val remaining = loadFolders().filterNot { it.id == folderId }
        val changedBooks = load().map { book -> if (book.folderId == folderId) book.copy(folderId = null) else book }
        save(changedBooks)
        saveFolders(remaining)
        return remaining
    }

    fun moveBooks(bookIds: Set<String>, folderId: String?): List<LibraryBook> {
        val changed = load().map { book -> if (book.id in bookIds) book.copy(folderId = folderId) else book }
        save(changed)
        return changed.sortedByDescending { it.lastOpened }
    }

    fun removeBooks(bookIds: Set<String>): List<LibraryBook> {
        val changed = load().filterNot { it.id in bookIds }
        save(changed)
        clearProgressMetadata(bookIds)
        return changed.sortedByDescending { it.lastOpened }
    }

    private fun clearProgressMetadata(bookIds: Set<String>) {
        if (bookIds.isEmpty()) return
        val editor = preferences.edit()
        bookIds.forEach { bookId ->
            editor.remove(progressKey(bookId))
            editor.remove(lastOpenedKey(bookId))
            editor.remove(readingSecondsKey(bookId))
        }
        editor.apply()
    }

    private fun progressKey(bookId: String) = "reading_progress:$bookId"
    private fun lastOpenedKey(bookId: String) = "reading_last_opened:$bookId"
    private fun readingSecondsKey(bookId: String) = "reading_seconds:$bookId"

    private fun saveFolders(folders: List<LibraryFolder>) {
        preferences.edit().putString(KEY_FOLDERS, ModelJson.encodeFolders(folders)).apply()
    }

    private fun save(books: List<LibraryBook>) {
        preferences.edit().putString(KEY_BOOKS, ModelJson.encodeBooks(books)).apply()
    }

    companion object {
        private const val KEY_BOOKS = "books_json"
        private const val KEY_FOLDERS = "folders_json"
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
