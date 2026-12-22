package com.example.dailylist.ui.state

import android.content.SharedPreferences

interface UserProfileStore {
    fun loadUsername(): String?
    fun saveUsername(username: String): String?
    fun clearUsername()
}

class SharedPreferencesUserProfileStore(
    private val preferences: SharedPreferences
) : UserProfileStore {
    override fun loadUsername(): String? =
        preferences.getString(USERNAME_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

    override fun saveUsername(username: String): String? {
        val trimmed = username.trim()
        if (trimmed.isEmpty()) return null
        preferences.edit().putString(USERNAME_KEY, trimmed).apply()
        return trimmed
    }

    override fun clearUsername() {
        preferences.edit().remove(USERNAME_KEY).apply()
    }

    companion object {
        const val PREFS_NAME = "daily_list_user_profile"
        private const val USERNAME_KEY = "username"
    }
}

class InMemoryUserProfileStore(
    initialUsername: String? = null
) : UserProfileStore {
    private var storedUsername: String? = initialUsername?.trim()?.takeIf { it.isNotEmpty() }

    override fun loadUsername(): String? = storedUsername

    override fun saveUsername(username: String): String? {
        val trimmed = username.trim()
        if (trimmed.isEmpty()) return null
        storedUsername = trimmed
        return trimmed
    }

    override fun clearUsername() {
        storedUsername = null
    }
}
