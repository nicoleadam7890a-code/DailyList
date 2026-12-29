package com.example.dailylist

import com.example.dailylist.alarm.TaskAlarmController
import com.example.dailylist.alarm.TaskAlarmScheduler
import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.model.TodoItem
import com.example.dailylist.ui.state.TodoListStateHolder
import com.example.dailylist.ui.state.TodoUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TaskAlarmSchedulerTest {

    @Test
    fun `formatTimeOfDay and parseTimeOfDay round trip edge hours accurately`() {
        val cases = listOf(
            (0 to 5) to "12:05 AM",
            (9 to 0) to "9:00 AM",
            (12 to 30) to "12:30 PM",
            (18 to 45) to "6:45 PM",
            (23 to 59) to "11:59 PM"
        )
        for ((pair, expected) in cases) {
            val formatted = TaskAlarmScheduler.formatTimeOfDay(pair.first, pair.second)
            assertEquals(expected, formatted)
            assertEquals(pair, TaskAlarmScheduler.parseTimeOfDay(formatted))
        }
        assertNull(TaskAlarmScheduler.parseTimeOfDay("invalid"))
        assertNull(TaskAlarmScheduler.parseTimeOfDay(null))
    }

    @Test
    fun `computeNextTriggerMillis schedules future today and tomorrow alarms and skips past or disabled`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 29, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = nowCal.timeInMillis

        // Future time today -> schedules today at 3:15 PM
        val futureToday = TaskAlarmScheduler.computeNextTriggerMillis(
            dueBucket = DueBucket.TODAY,
            dueTime = "3:15 PM",
            isCompleted = false,
            alarmEnabled = true,
            nowMillis = now
        )
        assertNotNull(futureToday)
        val futureCal = Calendar.getInstance().apply { timeInMillis = futureToday!! }
        assertEquals(29, futureCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(15, futureCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, futureCal.get(Calendar.MINUTE))

        // Past time today -> returns null
        assertNull(
            TaskAlarmScheduler.computeNextTriggerMillis(
                dueBucket = DueBucket.TODAY,
                dueTime = "1:00 PM",
                isCompleted = false,
                alarmEnabled = true,
                nowMillis = now
            )
        )

        // Tomorrow -> schedules next day at 9:30 AM
        val tomorrow = TaskAlarmScheduler.computeNextTriggerMillis(
            dueBucket = DueBucket.TOMORROW,
            dueTime = "9:30 AM",
            isCompleted = false,
            alarmEnabled = true,
            nowMillis = now
        )
        assertNotNull(tomorrow)
        val tomorrowCal = Calendar.getInstance().apply { timeInMillis = tomorrow!! }
        assertEquals(30, tomorrowCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, tomorrowCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, tomorrowCal.get(Calendar.MINUTE))

        // Disabled or completed -> null
        assertNull(
            TaskAlarmScheduler.computeNextTriggerMillis(
                dueBucket = DueBucket.TODAY,
                dueTime = "5:00 PM",
                isCompleted = true,
                alarmEnabled = true,
                nowMillis = now
            )
        )
        assertNull(
            TaskAlarmScheduler.computeNextTriggerMillis(
                dueBucket = DueBucket.TODAY,
                dueTime = "5:00 PM",
                isCompleted = false,
                alarmEnabled = false,
                nowMillis = now
            )
        )
    }

    @Test
    fun `state holder schedules alarm on save and cancels on delete`() {
        val scheduled = mutableListOf<String>()
        val cancelled = mutableListOf<String>()
        val fakeController = object : TaskAlarmController {
            override fun schedule(task: TodoItem) {
                scheduled.add(task.id)
            }

            override fun cancel(taskId: String) {
                cancelled.add(taskId)
            }

            override fun syncAll(tasks: List<TodoItem>) = Unit
        }

        val holder = TodoListStateHolder(
            initialState = TodoUiState(),
            alarmController = fakeController
        )

        holder.openNewTaskEditor()
        holder.saveTask(
            holder.uiState.editingTask!!.copy(
                id = "alarm-1",
                title = "Take medicine",
                dueTime = "9:15 PM",
                alarmEnabled = true
            )
        )
        assertTrue(scheduled.contains("alarm-1"))

        holder.deleteTask("alarm-1")
        assertTrue(cancelled.contains("alarm-1"))
    }
}
