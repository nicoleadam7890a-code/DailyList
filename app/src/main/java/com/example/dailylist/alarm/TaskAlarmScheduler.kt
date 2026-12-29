package com.example.dailylist.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.dailylist.MainActivity
import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.model.TodoItem
import java.util.Calendar
import java.util.Locale

interface TaskAlarmController {
    fun schedule(task: TodoItem)
    fun cancel(taskId: String)
    fun syncAll(tasks: List<TodoItem>)
}

object NoOpTaskAlarmController : TaskAlarmController {
    override fun schedule(task: TodoItem) = Unit
    override fun cancel(taskId: String) = Unit
    override fun syncAll(tasks: List<TodoItem>) = Unit
}

class AndroidTaskAlarmController(
    private val context: Context
) : TaskAlarmController {
    override fun schedule(task: TodoItem) = TaskAlarmScheduler.scheduleForTask(context, task)
    override fun cancel(taskId: String) = TaskAlarmScheduler.cancelForTask(context, taskId)
    override fun syncAll(tasks: List<TodoItem>) = TaskAlarmScheduler.syncAll(context, tasks)
}

object TaskAlarmScheduler {

    const val ACTION_TASK_ALARM = "com.example.dailylist.action.TASK_ALARM"
    const val ACTION_STOP_ALARM = "com.example.dailylist.action.STOP_ALARM"
    const val ACTION_COMPLETE_TASK = "com.example.dailylist.action.COMPLETE_TASK"

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"
    const val EXTRA_TASK_TIME = "extra_task_time"

    private val TIME_REGEX = Regex("""^\s*(\d{1,2}):(\d{2})\s*([AaPp][Mm])\s*$""")

    fun formatTimeOfDay(hour24: Int, minute: Int): String {
        val safeHour = hour24.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val suffix = if (safeHour < 12) "AM" else "PM"
        val hour12 = when {
            safeHour == 0 -> 12
            safeHour > 12 -> safeHour - 12
            else -> safeHour
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, safeMinute, suffix)
    }

    fun parseTimeOfDay(dueTime: String?): Pair<Int, Int>? {
        if (dueTime.isNullOrBlank()) return null
        val match = TIME_REGEX.matchEntire(dueTime) ?: return null
        val hour12 = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val period = match.groupValues[3].uppercase(Locale.US)
        if (hour12 !in 1..12 || minute !in 0..59) return null

        val hour24 = when {
            period == "AM" && hour12 == 12 -> 0
            period == "PM" && hour12 != 12 -> hour12 + 12
            else -> hour12
        }
        return hour24 to minute
    }

    fun computeNextTriggerMillis(
        dueBucket: DueBucket,
        dueTime: String?,
        isCompleted: Boolean,
        alarmEnabled: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (isCompleted || !alarmEnabled) return null
        val (hour24, minute) = parseTimeOfDay(dueTime) ?: return null

        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        return when (dueBucket) {
            DueBucket.TODAY -> {
                if (target.timeInMillis > nowMillis) target.timeInMillis else null
            }
            DueBucket.TOMORROW -> {
                target.add(Calendar.DAY_OF_YEAR, 1)
                target.timeInMillis
            }
            DueBucket.UPCOMING, DueBucket.SOMEDAY -> {
                if (target.timeInMillis <= nowMillis) {
                    target.add(Calendar.DAY_OF_YEAR, 1)
                }
                target.timeInMillis
            }
        }
    }

    fun scheduleForTask(context: Context, task: TodoItem) {
        val triggerAt = computeNextTriggerMillis(
            dueBucket = task.dueBucket,
            dueTime = task.dueTime,
            isCompleted = task.isCompleted,
            alarmEnabled = task.alarmEnabled
        )
        if (triggerAt == null) {
            cancelForTask(context, task.id)
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(context, task)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canExact) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    task.id.hashCode(),
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAt, showIntent),
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
        }
    }

    fun cancelForTask(context: Context, taskId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
            action = ACTION_TASK_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun syncAll(context: Context, tasks: List<TodoItem>) {
        tasks.forEach { task -> scheduleForTask(context, task) }
    }

    private fun buildAlarmPendingIntent(context: Context, task: TodoItem): PendingIntent {
        val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
            action = ACTION_TASK_ALARM
            putExtra(EXTRA_TASK_ID, task.id)
            putExtra(EXTRA_TASK_TITLE, task.title)
            putExtra(EXTRA_TASK_TIME, task.dueTime.orEmpty())
        }
        return PendingIntent.getBroadcast(
            context,
            task.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
