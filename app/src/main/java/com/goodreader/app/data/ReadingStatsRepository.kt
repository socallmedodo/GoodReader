package com.goodreader.app.data

import android.content.Context
import com.goodreader.app.model.DailyReadingStats
import java.time.LocalDate

class ReadingStatsRepository(context: Context) {
    private val preferences = context.getSharedPreferences("goodreader_reading_stats", Context.MODE_PRIVATE)

    fun load(): DailyReadingStats {
        val today = LocalDate.now().toString()
        val savedDate = preferences.getString(KEY_DATE, "").orEmpty()
        val seconds = if (savedDate == today) preferences.getLong(KEY_SECONDS, 0L).coerceAtLeast(0L) else 0L
        val goal = preferences.getInt(KEY_GOAL_MINUTES, DEFAULT_GOAL_MINUTES).coerceIn(MIN_GOAL_MINUTES, MAX_GOAL_MINUTES)
        if (savedDate != today) {
            preferences.edit().putString(KEY_DATE, today).putLong(KEY_SECONDS, 0L).apply()
        }
        return DailyReadingStats(goalMinutes = goal, secondsToday = seconds, dateKey = today)
    }

    fun addSeconds(seconds: Long): DailyReadingStats {
        val current = load()
        val safeSeconds = seconds.coerceAtLeast(0L)
        val next = current.copy(secondsToday = (current.secondsToday + safeSeconds).coerceAtLeast(0L))
        preferences.edit().putString(KEY_DATE, next.dateKey).putLong(KEY_SECONDS, next.secondsToday).apply()
        return next
    }

    fun setGoalMinutes(minutes: Int): DailyReadingStats {
        val current = load().copy(goalMinutes = minutes.coerceIn(MIN_GOAL_MINUTES, MAX_GOAL_MINUTES))
        preferences.edit().putInt(KEY_GOAL_MINUTES, current.goalMinutes).apply()
        return current
    }

    companion object {
        const val DEFAULT_GOAL_MINUTES = 30
        const val MIN_GOAL_MINUTES = 10
        const val MAX_GOAL_MINUTES = 240
        private const val KEY_DATE = "date"
        private const val KEY_SECONDS = "seconds_today"
        private const val KEY_GOAL_MINUTES = "goal_minutes"
    }
}
