package com.goodreader.app.model

import java.util.Locale

enum class LibrarySortOrder { RECENT, TITLE, AUTHOR, PROGRESS }

fun sortLibraryBooks(books: List<LibraryBook>, order: LibrarySortOrder): List<LibraryBook> {
    return when (order) {
        LibrarySortOrder.RECENT -> books.sortedWith(
            compareByDescending<LibraryBook> { it.lastOpened }
                .thenBy { it.title.lowercase(Locale.ROOT) },
        )
        LibrarySortOrder.TITLE -> books.sortedWith(
            compareBy<LibraryBook> { it.title.trim().lowercase(Locale.ROOT) }
                .thenByDescending { it.lastOpened },
        )
        LibrarySortOrder.AUTHOR -> books.sortedWith(
            compareBy<LibraryBook> { it.author.isBlank() }
                .thenBy { it.author.trim().lowercase(Locale.ROOT) }
                .thenBy { it.title.trim().lowercase(Locale.ROOT) },
        )
        LibrarySortOrder.PROGRESS -> books.sortedWith(
            compareByDescending<LibraryBook> {
                if (it.progress.isFinite()) it.progress.coerceIn(0f, 1f) else 0f
            }.thenBy { it.title.lowercase(Locale.ROOT) },
        )
    }
}

fun formatReadingTime(totalSeconds: Long): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0L)
    if (safeSeconds == 0L) return "0m"
    if (safeSeconds < 60L) return "<1m"

    val totalMinutes = safeSeconds / 60L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> hours.toString() + "h " + minutes + "m"
        hours > 0L -> hours.toString() + "h"
        else -> totalMinutes.toString() + "m"
    }
}
