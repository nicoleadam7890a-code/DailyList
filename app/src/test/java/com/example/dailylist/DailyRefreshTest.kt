package com.example.dailylist

import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.model.SubTask
import com.example.dailylist.ui.model.TodoItem
import com.example.dailylist.ui.state.InMemoryDailyRefreshStore
import com.example.dailylist.ui.state.InMemoryProgressHistoryStore
import com.example.dailylist.ui.state.InMemoryTodoTaskStore
import com.example.dailylist.ui.state.TodoListStateHolder
import com.example.dailylist.ui.state.TodoUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyRefreshTest {

    @Test
    fun `daily refresh preserves previous day progress, resets today tasks, and promotes tomorrow tasks`() {
        var currentDay = "2026-12-26"
        val taskStore = InMemoryTodoTaskStore()
        val historyStore = InMemoryProgressHistoryStore("2026-12-26")
        val refreshStore = InMemoryDailyRefreshStore("2026-12-26")

        val initialTasks = listOf(
            TodoItem(
                id = "daily-1",
                title = "Morning workout",
                dueBucket = DueBucket.TODAY,
                isCompleted = true,
                completedAtMillis = 1_798_465_843_000L,
                subtasks = listOf(SubTask(id = "s1", title = "Warm up", isDone = true))
            ),
            TodoItem(
                id = "daily-2",
                title = "Read 20 pages",
                dueBucket = DueBucket.TODAY,
                isCompleted = false
            ),
            TodoItem(
                id = "tmr-1",
                title = "Plan week ahead",
                dueBucket = DueBucket.TOMORROW,
                isCompleted = false
            ),
            TodoItem(
                id = "wk-1",
                title = "Dentist appointment",
                dueBucket = DueBucket.UPCOMING,
                isCompleted = false
            )
        )
        taskStore.saveTasks(initialTasks)

        val holder = TodoListStateHolder(
            initialState = TodoUiState(tasks = taskStore.loadTasks()),
            progressHistoryStore = historyStore,
            taskStore = taskStore,
            refreshStore = refreshStore,
            todayProvider = { currentDay }
        )

        // Same day: nothing resets
        assertFalse(holder.refreshForNewDayIfNeeded())
        assertTrue(holder.uiState.tasks.first { it.id == "daily-1" }.isCompleted)

        // Advance to next day
        currentDay = "2026-12-27"
        assertTrue(holder.refreshForNewDayIfNeeded())

        // Previous day's snapshot (1 of 2 completed) is preserved
        val yesterday = holder.uiState.progressHistory.first { it.date == "2026-12-26" }
        assertEquals(1, yesterday.completedCount)
        assertEquals(2, yesterday.totalCount)

        // TODAY tasks are unchecked (including subtasks) and completion time is cleared
        val daily1 = holder.uiState.tasks.first { it.id == "daily-1" }
        assertFalse(daily1.isCompleted)
        assertEquals(null, daily1.completedAtMillis)
        assertFalse(daily1.subtasks.first().isDone)

        // TOMORROW task promoted to TODAY
        val promoted = holder.uiState.tasks.first { it.id == "tmr-1" }
        assertEquals(DueBucket.TODAY, promoted.dueBucket)

        // UPCOMING task untouched
        val upcoming = holder.uiState.tasks.first { it.id == "wk-1" }
        assertEquals(DueBucket.UPCOMING, upcoming.dueBucket)

        // Today's fresh snapshot reflects 0 of 3 tasks
        val today = holder.uiState.progressHistory.first { it.date == "2026-12-27" }
        assertEquals(0, today.completedCount)
        assertEquals(3, today.totalCount)
        assertEquals("2026-12-27", holder.uiState.currentDate)
        assertEquals("2026-12-27", refreshStore.loadLastActiveDate())

        // Repeating check on the same day does not clear today's progress
        holder.toggleTaskCompletion("daily-1")
        assertFalse(holder.refreshForNewDayIfNeeded())
        assertTrue(holder.uiState.tasks.first { it.id == "daily-1" }.isCompleted)
        assertEquals(1, holder.uiState.todayCompletedCount)
    }

    @Test
    fun `first launch records active date without altering tasks`() {
        val refreshStore = InMemoryDailyRefreshStore(initialDate = null)
        val holder = TodoListStateHolder(
            initialState = TodoUiState(
                tasks = listOf(
                    TodoItem(id = "1", title = "Existing", dueBucket = DueBucket.TODAY, isCompleted = true)
                )
            ),
            refreshStore = refreshStore,
            todayProvider = { "2026-12-27" }
        )

        assertEquals("2026-12-27", refreshStore.loadLastActiveDate())
        assertTrue(holder.uiState.tasks.first().isCompleted)
    }
}
