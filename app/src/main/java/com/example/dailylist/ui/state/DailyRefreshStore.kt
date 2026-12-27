package com.example.dailylist.ui.state

import android.content.SharedPreferences

interface DailyRefreshStore {
    fun loadLastActiveDate(): String?
    fun saveLastActiveDate(date: String)
}

class SharedPreferencesDailyRefreshStore(
    private val preferences: SharedPreferences
) : DailyRefreshStore {
    override fun loadLastActiveDate(): String? =
        preferences.getString(LAST_ACTIVE_DATE_KEY, null)?.takeIf { it.isNotBlank() }

    override fun saveLastActiveDate(date: String) {
        preferences.edit().putString(LAST_ACTIVE_DATE_KEY, date).apply()
    }

    private companion object {
        const val LAST_ACTIVE_DATE_KEY = "last_active_date"
    }
}

class InMemoryDailyRefreshStore(
    initialDate: String? = null
) : DailyRefreshStore {
    private var lastActiveDate: String? = initialDate

    override fun loadLastActiveDate(): String? = lastActiveDate

    override fun saveLastActiveDate(date: String) {
        lastActiveDate = date
    }
}
