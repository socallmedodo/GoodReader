package com.goodreader.app.model

data class DailyReadingStats(
    val goalMinutes: Int = 30,
    val secondsToday: Long = 0L,
    val dateKey: String = "",
) {
    val progress: Float get() = readingGoalProgress(secondsToday, goalMinutes)
}

fun readingGoalProgress(todaySeconds: Long, targetMinutes: Int): Float {
    val safeTarget = targetMinutes.coerceAtLeast(1).toLong() * 60L
    return (todaySeconds.coerceAtLeast(0L).toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
}
