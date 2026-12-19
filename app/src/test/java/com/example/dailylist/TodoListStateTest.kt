package com.example.dailylist

import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.model.SubTask
import com.example.dailylist.ui.model.TaskFilter
import com.example.dailylist.ui.model.TodoCategory
import com.example.dailylist.ui.model.TodoItem
import com.example.dailylist.ui.model.TodoPriority
import com.example.dailylist.ui.screens.isValidEmailAddress
import com.example.dailylist.ui.screens.isValidPhoneNumber
import com.example.dailylist.ui.state.InMemoryProgressHistoryStore
import com.example.dailylist.ui.state.TodoListStateHolder
import com.example.dailylist.ui.state.TodoUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoListStateTest {

    @Test
    fun `email validation enforces standard address format and length limits`() {
        assertTrue(isValidEmailAddress("daily.list+home@example.co.uk"))
        assertFalse(isValidEmailAddress("daily..list@example.com"))
        assertFalse(isValidEmailAddress("daily@example"))
        assertFalse(isValidEmailAddress(" daily@example.com"))
        assertFalse(isValidEmailAddress("${"a".repeat(65)}@example.com"))
    }

    @Test
    fun `phone validation requires exactly ten ASCII digits`() {
        assertTrue(isValidPhoneNumber("0123456789"))
        assertFalse(isValidPhoneNumber("123456789"))
        assertFalse(isValidPhoneNumber("01234567890"))
        assertFalse(isValidPhoneNumber("01234abc89"))
    }

    @Test
    fun `new task list starts empty`() {
        assertTrue(TodoUiState().tasks.isEmpty())
    }

    @Test
    fun `todayProgress calculates completed ratio for today tasks`() {
        val state = TodoUiState(
            tasks = listOf(
                TodoItem(id = "1", title = "A", dueBucket = DueBucket.TODAY, isCompleted = true),
                TodoItem(id = "2", title = "B", dueBucket = DueBucket.TODAY, isCompleted = false),
                TodoItem(id = "3", title = "C", dueBucket = DueBucket.TOMORROW, isCompleted = true)
            )
        )

        assertEquals(2, state.todayTotalCount)
        assertEquals(1, state.todayCompletedCount)
        assertEquals(0.5f, state.todayProgress, 0.001f)
    }

    @Test
    fun `progress history records daily snapshots and includes days without tasks`() {
        val today = "2026-12-19"
        val store = InMemoryProgressHistoryStore("2026-12-17")
        val holder = TodoListStateHolder(
            initialState = TodoUiState(
                tasks = listOf(
                    TodoItem(id = "1", title = "A"),
                    TodoItem(id = "2", title = "B")
                )
            ),
            progressHistoryStore = store,
            todayProvider = { today }
        )

        holder.toggleTaskCompletion("1")

        assertEquals(3, holder.uiState.progressHistory.size)
        assertEquals("2026-12-17", holder.uiState.progressHistory[0].date)
        assertEquals(0, holder.uiState.progressHistory[0].totalCount)
        assertEquals(0.5f, holder.uiState.progressHistory[2].progress, 0.001f)
    }

    @Test
    fun `saveTask adds new task and trims whitespace`() {
        val holder = TodoListStateHolder(TodoUiState(tasks = emptyList()))

        holder.openNewTaskEditor()
        val draft = holder.uiState.editingTask!!
        holder.saveTask(
            draft.copy(
                title = "  Buy groceries  ",
                notes = "  Milk and eggs  ",
                priority = TodoPriority.HIGH,
                subtasks = listOf(
                    SubTask(id = "s1", title = "  Oat milk "),
                    SubTask(id = "s2", title = "   ")
                )
            )
        )

        assertFalse(holder.uiState.isEditorSheetOpen)
        assertEquals(1, holder.uiState.tasks.size)
        val saved = holder.uiState.tasks.first()
        assertEquals("Buy groceries", saved.title)
        assertEquals("Milk and eggs", saved.notes)
        assertEquals(TodoPriority.HIGH, saved.priority)
        assertEquals(1, saved.subtasks.size)
        assertEquals("Oat milk", saved.subtasks.first().title)
    }

    @Test
    fun `saveTask ignores a blank task title`() {
        val holder = TodoListStateHolder(TodoUiState(tasks = emptyList()))
        holder.openNewTaskEditor()
        val draft = holder.uiState.editingTask!!

        holder.saveTask(draft.copy(title = "   "))

        assertTrue(holder.uiState.tasks.isEmpty())
        assertTrue(holder.uiState.isEditorSheetOpen)
    }

    @Test
    fun `toggleTaskCompletion and deleteTask with undo work as expected`() {
        val holder = TodoListStateHolder(
            TodoUiState(
                tasks = listOf(
                    TodoItem(id = "t1", title = "Task One"),
                    TodoItem(id = "t2", title = "Task Two")
                )
            )
        )

        holder.toggleTaskCompletion("t1")
        assertTrue(holder.uiState.tasks.first { it.id == "t1" }.isCompleted)

        val deleted = holder.deleteTask("t1")
        assertNotNull(deleted)
        assertEquals(1, holder.uiState.tasks.size)
        assertNull(holder.uiState.tasks.find { it.id == "t1" })

        holder.restoreDeletedTask(deleted!!)
        assertEquals(2, holder.uiState.tasks.size)
        assertEquals("t1", holder.uiState.tasks[0].id)
    }

    @Test
    fun `filtering by filter tab, category, and search query narrows tasks`() {
        val holder = TodoListStateHolder(
            TodoUiState(
                tasks = listOf(
                    TodoItem(
                        id = "1",
                        title = "Prepare slides",
                        category = TodoCategory.WORK,
                        dueBucket = DueBucket.TODAY
                    ),
                    TodoItem(
                        id = "2",
                        title = "Morning run",
                        category = TodoCategory.HEALTH,
                        dueBucket = DueBucket.TODAY
                    ),
                    TodoItem(
                        id = "3",
                        title = "Read book",
                        category = TodoCategory.LEARNING,
                        dueBucket = DueBucket.TOMORROW
                    )
                )
            )
        )

        holder.selectFilter(TaskFilter.TODAY)
        assertEquals(2, holder.uiState.filteredTasks.size)

        holder.selectCategory(TodoCategory.WORK)
        assertEquals(listOf("1"), holder.uiState.filteredTasks.map { it.id })

        holder.updateSearchQuery("slides")
        assertEquals(1, holder.uiState.filteredTasks.size)

        holder.clearFilters()
        assertEquals(3, holder.uiState.filteredTasks.size)
    }

    @Test
    fun `clearCompleted removes completed tasks and restoreTasks brings them back`() {
        val holder = TodoListStateHolder(
            TodoUiState(
                tasks = listOf(
                    TodoItem(id = "1", title = "Done 1", isCompleted = true),
                    TodoItem(id = "2", title = "Open 1", isCompleted = false)
                )
            )
        )

        val removed = holder.clearCompleted()
        assertEquals(1, removed.size)
        assertEquals(listOf("2"), holder.uiState.tasks.map { it.id })

        holder.restoreTasks(removed)
        assertEquals(2, holder.uiState.tasks.size)
    }
}
