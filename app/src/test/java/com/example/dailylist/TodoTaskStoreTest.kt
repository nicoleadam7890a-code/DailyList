package com.example.dailylist

import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.model.SubTask
import com.example.dailylist.ui.model.TodoCategory
import com.example.dailylist.ui.model.TodoItem
import com.example.dailylist.ui.model.TodoPriority
import com.example.dailylist.ui.state.FileTodoTaskStore
import com.example.dailylist.ui.state.TodoListStateHolder
import com.example.dailylist.ui.state.TodoUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TodoTaskStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `file task store round trips all task fields including special characters`() {
        val file = tempFolder.newFile("tasks.json")
        val store = FileTodoTaskStore(file)
        val tasks = listOf(
            TodoItem(
                id = "t1",
                title = "Read \"Designing\" book",
                notes = "Line 1\nLine 2 \\ path\tnoted",
                isCompleted = true,
                priority = TodoPriority.HIGH,
                category = TodoCategory.LEARNING,
                dueBucket = DueBucket.TODAY,
                dueTime = "6:00 PM",
                alarmEnabled = false,
                isPinned = true,
                completedAtMillis = 1_798_465_843_000L,
                subtasks = listOf(
                    SubTask(id = "s1", title = "Chapter 1", isDone = true),
                    SubTask(id = "s2", title = "Chapter 2", isDone = false)
                )
            ),
            TodoItem(
                id = "t2",
                title = "Evening walk",
                notes = "",
                isCompleted = false,
                priority = TodoPriority.LOW,
                category = TodoCategory.HEALTH,
                dueBucket = DueBucket.TOMORROW,
                dueTime = null,
                isPinned = false,
                subtasks = emptyList()
            )
        )

        store.saveTasks(tasks)
        assertEquals(tasks, store.loadTasks())
    }

    @Test
    fun `tasks survive simulated app restart when mutated through state holder`() {
        val file = tempFolder.newFile("tasks.json")
        val store = FileTodoTaskStore(file)

        val holder1 = TodoListStateHolder(
            initialState = TodoUiState(tasks = store.loadTasks()),
            taskStore = store
        )
        holder1.openNewTaskEditor()
        holder1.saveTask(
            holder1.uiState.editingTask!!.copy(
                id = "task-1",
                title = "Buy milk",
                subtasks = listOf(SubTask(id = "sub-1", title = "Oat milk"))
            )
        )
        holder1.openNewTaskEditor()
        holder1.saveTask(
            holder1.uiState.editingTask!!.copy(
                id = "task-2",
                title = "Go to gym"
            )
        )
        holder1.toggleTaskCompletion("task-1")
        holder1.togglePin("task-2")
        holder1.toggleSubTask("task-1", "sub-1")

        // Simulate killing app and reopening from disk
        val reloadedStore = FileTodoTaskStore(file)
        val holder2 = TodoListStateHolder(
            initialState = TodoUiState(tasks = reloadedStore.loadTasks()),
            taskStore = reloadedStore
        )

        assertEquals(2, holder2.uiState.tasks.size)
        val task1 = holder2.uiState.tasks.first { it.id == "task-1" }
        val task2 = holder2.uiState.tasks.first { it.id == "task-2" }
        assertTrue(task1.isCompleted)
        assertTrue(task1.subtasks.first().isDone)
        assertTrue(task2.isPinned)
    }

    @Test
    fun `file task store returns empty list for missing or corrupt file`() {
        val missing = tempFolder.root.resolve("does_not_exist.json")
        assertTrue(FileTodoTaskStore(missing).loadTasks().isEmpty())

        val corrupt = tempFolder.newFile("corrupt.json")
        corrupt.writeText("{not valid json")
        assertTrue(FileTodoTaskStore(corrupt).loadTasks().isEmpty())
    }
}
