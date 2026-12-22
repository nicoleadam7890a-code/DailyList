package com.example.dailylist

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.dailylist.ui.screens.DailyListScreen
import com.example.dailylist.ui.screens.NameEntryScreen
import com.example.dailylist.ui.state.SharedPreferencesUserProfileStore
import com.example.dailylist.ui.theme.DailyListTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val userProfileStore = SharedPreferencesUserProfileStore(
            getSharedPreferences(SharedPreferencesUserProfileStore.PREFS_NAME, Context.MODE_PRIVATE)
        )
        setContent {
            DailyListTheme {
                var username by remember { mutableStateOf(userProfileStore.loadUsername()) }

                if (username == null) {
                    NameEntryScreen(
                        onContinue = { enteredUsername ->
                            val saved = userProfileStore.saveUsername(enteredUsername)
                            if (saved != null) {
                                username = saved
                            }
                        }
                    )
                } else {
                    DailyListScreen(userName = username.orEmpty())
                }
            }
        }
    }
}
