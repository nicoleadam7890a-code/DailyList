package com.example.dailylist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.dailylist.ui.screens.DailyListScreen
import com.example.dailylist.ui.theme.DailyListTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DailyListTheme {
                DailyListScreen()
            }
        }
    }
}
