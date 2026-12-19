package com.example.dailylist.ui.state

import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyProgress(
    val date: String,
    val completedCount: Int,
    val totalCount: Int
) {
    val progress: Float
        get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount
}

interface ProgressHistoryStore {
    fun loadHistory(today: String): List<DailyProgress>
    fun recordSnapshot(date: String, totalCount: Int, completedCount: Int): List<DailyProgress>
}

class SharedPreferencesProgressHistoryStore(
    private val preferences: SharedPreferences
) : ProgressHistoryStore {
    override fun loadHistory(today: String): List<DailyProgress> {
        val startDate = preferences.getString(START_DATE_KEY, null)
            ?.also(::parseDate)
            ?: today.also { date ->
                preferences.edit().putString(START_DATE_KEY, date.toString()).apply()
            }

        if (preferences.getString(dayKey(today), null) == null) {
            preferences.edit().putString(dayKey(today), "0,0").apply()
        }

        return historyFrom(startDate, today)
    }

    override fun recordSnapshot(
        date: String,
        totalCount: Int,
        completedCount: Int
    ): List<DailyProgress> {
        val startDate = preferences.getString(START_DATE_KEY, null)
            ?.also(::parseDate)
            ?: date.also { preferences.edit().putString(START_DATE_KEY, it.toString()).apply() }

        val safeTotal = totalCount.coerceAtLeast(0)
        val safeCompleted = completedCount.coerceIn(0, safeTotal)
        preferences.edit()
            .putString(dayKey(date), "$safeCompleted,$safeTotal")
            .apply()

        return historyFrom(startDate, date)
    }

    private fun historyFrom(startDate: String, endDate: String): List<DailyProgress> {
        val dates = dateRange(startDate, endDate)
        return dates.map { date ->
            val storedCounts = preferences.getString(dayKey(date), null)
                ?.split(',')
                ?.takeIf { it.size == 2 }
            val completed = storedCounts?.get(0)?.toIntOrNull() ?: 0
            val total = storedCounts?.get(1)?.toIntOrNull() ?: 0
            DailyProgress(
                date = date,
                completedCount = completed.coerceIn(0, total.coerceAtLeast(0)),
                totalCount = total.coerceAtLeast(0)
            )
        }
    }

    private fun dayKey(date: String) = "$DAY_KEY_PREFIX$date"

    private companion object {
        const val START_DATE_KEY = "start_date"
        const val DAY_KEY_PREFIX = "day_"
    }
}

class InMemoryProgressHistoryStore(
    private val startDate: String
) : ProgressHistoryStore {
    private val snapshots = mutableMapOf<String, DailyProgress>()

    override fun loadHistory(today: String): List<DailyProgress> {
        snapshots.putIfAbsent(today, DailyProgress(today, 0, 0))
        return historyUntil(today)
    }

    override fun recordSnapshot(
        date: String,
        totalCount: Int,
        completedCount: Int
    ): List<DailyProgress> {
        val safeTotal = totalCount.coerceAtLeast(0)
        snapshots[date] = DailyProgress(
            date = date,
            completedCount = completedCount.coerceIn(0, safeTotal),
            totalCount = safeTotal
        )
        return historyUntil(date)
    }

    private fun historyUntil(endDate: String): List<DailyProgress> {
        return dateRange(startDate, endDate).map { date ->
            snapshots[date] ?: DailyProgress(date, 0, 0)
        }
    }
}

fun currentDateKey(): String =
    SimpleDateFormat(DATE_PATTERN, Locale.ROOT).format(Date())

fun formatProgressDate(date: String): String =
    SimpleDateFormat("MMM d", Locale.getDefault()).format(parseDate(date))

private const val DATE_PATTERN = "yyyy-MM-dd"

private fun parseDate(date: String): Date =
    SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply { isLenient = false }.parse(date)
        ?: throw IllegalArgumentException("Invalid progress date: $date")

private fun dateRange(startDate: String, endDate: String): List<String> {
    val start = parseDate(startDate)
    val end = parseDate(endDate)
    if (start.after(end)) return emptyList()

    val calendar = Calendar.getInstance().apply { time = start }
    val dates = mutableListOf<String>()
    while (!calendar.time.after(end)) {
        dates += SimpleDateFormat(DATE_PATTERN, Locale.ROOT).format(calendar.time)
        calendar.add(Calendar.DAY_OF_YEAR, 1)
    }
    return dates
}
