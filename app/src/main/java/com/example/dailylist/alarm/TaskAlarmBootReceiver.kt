package com.example.dailylist.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.dailylist.ui.state.FileTodoTaskStore
import java.io.File

class TaskAlarmBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val store = FileTodoTaskStore(File(context.filesDir, FileTodoTaskStore.FILE_NAME))
            TaskAlarmScheduler.syncAll(context, store.loadTasks())
        }
    }
}
