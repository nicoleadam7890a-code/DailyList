package com.example.dailylist

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.dailylist.ui.screens.DailyListScreen
import com.example.dailylist.ui.theme.DailyListTheme
import com.example.dailylist.usage.UsageMonitorService
import com.example.dailylist.usage.UsagePermissionHelper
import com.example.dailylist.usage.UsageWatchdogJobService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DailyListTheme {
                DailyListScreen()
                UsageAccessGate()
            }
        }
    }
}

@Composable
private fun UsageAccessGate() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasUsageAccess by remember {
        mutableStateOf(UsagePermissionHelper.hasUsageAccess(context))
    }
    var dismissedForSession by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        if (UsagePermissionHelper.hasUsageAccess(context)) {
            UsageWatchdogJobService.schedule(context)
            UsageMonitorService.start(context)
        }
    }

    fun startBackgroundMonitorIfReady() {
        if (!UsagePermissionHelper.hasUsageAccess(context)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        UsageWatchdogJobService.schedule(context)
        UsageMonitorService.start(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val allowed = UsagePermissionHelper.hasUsageAccess(context)
                hasUsageAccess = allowed
                if (allowed) {
                    startBackgroundMonitorIfReady()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (!hasUsageAccess && !dismissedForSession) {
        AlertDialog(
            onDismissRequest = { dismissedForSession = true },
            title = {
                Text(
                    text = "Allow App Usage Access",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "DailyList can monitor how many hours each app runs in the background to help track your daily progress. This runs silently in the background and needs Usage Access permission in Android Settings.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        context.startActivity(
                            UsagePermissionHelper.createUsageAccessSettingsIntent(context)
                        )
                    }
                ) {
                    Text("Grant Access")
                }
            },
            dismissButton = {
                TextButton(onClick = { dismissedForSession = true }) {
                    Text("Not Now")
                }
            }
        )
    }
}
