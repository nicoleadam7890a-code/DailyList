package com.example.dailylist.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.state.FileTodoTaskStore
import com.example.dailylist.ui.state.SharedPreferencesProgressHistoryStore
import com.example.dailylist.ui.state.currentDateKey
import java.io.File

class TaskAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            TaskAlarmScheduler.ACTION_TASK_ALARM -> {
                val taskId = intent.getStringExtra(TaskAlarmScheduler.EXTRA_TASK_ID).orEmpty()
                val store = FileTodoTaskStore(File(context.filesDir, FileTodoTaskStore.FILE_NAME))
                val matchingTask = store.loadTasks().firstOrNull { it.id == taskId }
                if (taskId.isNotBlank() && (matchingTask == null || matchingTask.isCompleted || !matchingTask.alarmEnabled)) {
                    return
                }

                val serviceIntent = Intent(context, TaskAlarmRingService::class.java).apply {
                    putExtra(TaskAlarmScheduler.EXTRA_TASK_ID, taskId)
                    putExtra(
                        TaskAlarmScheduler.EXTRA_TASK_TITLE,
                        matchingTask?.title ?: intent.getStringExtra(TaskAlarmScheduler.EXTRA_TASK_TITLE).orEmpty()
                    )
                    putExtra(
                        TaskAlarmScheduler.EXTRA_TASK_TIME,
                        matchingTask?.dueTime ?: intent.getStringExtra(TaskAlarmScheduler.EXTRA_TASK_TIME).orEmpty()
                    )
                }
                ContextCompat.startForegroundService(context, serviceIntent)
            }

            TaskAlarmScheduler.ACTION_STOP_ALARM -> {
                context.stopService(Intent(context, TaskAlarmRingService::class.java))
            }

            TaskAlarmScheduler.ACTION_COMPLETE_TASK -> {
                val taskId = intent.getStringExtra(TaskAlarmScheduler.EXTRA_TASK_ID).orEmpty()
                if (taskId.isNotBlank()) {
                    val store = FileTodoTaskStore(File(context.filesDir, FileTodoTaskStore.FILE_NAME))
                    val now = System.currentTimeMillis()
                    val updated = store.loadTasks().map { task ->
                        if (task.id == taskId) {
                            task.copy(isCompleted = true, completedAtMillis = now)
                        } else {
                            task
                        }
                    }
                    store.saveTasks(updated)
                    TaskAlarmScheduler.cancelForTask(context, taskId)

                    val todayTasks = updated.filter { it.dueBucket == DueBucket.TODAY }
                    val prefs = context.getSharedPreferences("daily_progress_history", Context.MODE_PRIVATE)
                    SharedPreferencesProgressHistoryStore(prefs).recordSnapshot(
                        date = currentDateKey(),
                        totalCount = todayTasks.size,
                        completedCount = todayTasks.count { it.isCompleted }
                    )
                }
                context.stopService(Intent(context, TaskAlarmRingService::class.java))
            }
        }
    }
}
