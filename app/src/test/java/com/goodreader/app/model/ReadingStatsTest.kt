package com.goodreader.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingStatsTest {
    @Test
    fun dailyGoalProgressIsCalculatedAndCapped() {
        assertEquals(0f, readingGoalProgress(0L, 30), 0.0001f)
        assertEquals(0.5f, readingGoalProgress(900L, 30), 0.0001f)
        assertEquals(1f, readingGoalProgress(7200L, 30), 0.0001f)
    }

    @Test
    fun negativeSecondsAndInvalidGoalAreHandledSafely() {
        assertEquals(0f, readingGoalProgress(-60L, 30), 0.0001f)
        assertEquals(1f, readingGoalProgress(60L, 0), 0.0001f)
    }
}
