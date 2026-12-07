package com.goodreader.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryToolsTest {
    private fun book(
        title: String,
        lastOpened: Long,
        progress: Float,
    ) = LibraryBook(
        uri = "content://test/$title",
        title = title,
        format = "epub",
        lastOpened = lastOpened,
        progress = progress,
    )

    @Test
    fun readingTimeIsFormattedWithoutLosingWholeHours() {
        assertEquals("0m", formatReadingTime(0L))
        assertEquals("<1m", formatReadingTime(59L))
        assertEquals("2m", formatReadingTime(120L))
        assertEquals("1h", formatReadingTime(3600L))
        assertEquals("1h 5m", formatReadingTime(3900L))
    }

    @Test
    fun negativeReadingTimeIsClampedToZero() {
        assertEquals("0m", formatReadingTime(-50L))
    }

    @Test
    fun recentSortPlacesMostRecentlyOpenedFirst() {
        val books = listOf(book("A", 10L, 0.1f), book("B", 30L, 0.2f), book("C", 20L, 0.3f))
        assertEquals(listOf("B", "C", "A"), sortLibraryBooks(books, LibrarySortOrder.RECENT).map { it.title })
    }

    @Test
    fun titleSortIsCaseInsensitive() {
        val books = listOf(book("zebra", 30L, 0.2f), book("Apple", 20L, 0.3f), book("banana", 10L, 0.1f))
        assertEquals(listOf("Apple", "banana", "zebra"), sortLibraryBooks(books, LibrarySortOrder.TITLE).map { it.title })
    }

    @Test
    fun progressSortPlacesMostCompleteFirst() {
        val books = listOf(book("A", 10L, 0.1f), book("B", 30L, 0.9f), book("C", 20L, 0.5f))
        assertEquals(listOf("B", "C", "A"), sortLibraryBooks(books, LibrarySortOrder.PROGRESS).map { it.title })
    }
}
