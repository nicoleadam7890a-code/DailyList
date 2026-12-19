package com.example.dailylist

import com.example.dailylist.ui.model.TaskFilter
import com.example.dailylist.ui.model.TodoItem
import com.example.dailylist.ui.state.TodoListStateHolder
import com.example.dailylist.ui.state.TodoUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoListStressTest {

    @Test
    fun `task list remains correct as workload scales to one hundred thousand tasks`() {
        val workloads = listOf(1_000, 10_000, 50_000, 100_000)

        workloads.forEach { taskCount ->
            val tasks = List(taskCount) { index ->
                TodoItem(
                    id = "stress-$index",
                    title = "Task $index",
                    isCompleted = index % 2 == 0
                )
            }
            val holder = TodoListStateHolder(TodoUiState(tasks = tasks))

            val startedAt = System.nanoTime()
            val filteredTasks = holder.uiState.filteredTasks
            holder.toggleTaskCompletion("stress-${taskCount - 1}")
            val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000

            assertEquals(taskCount, filteredTasks.size)
            assertEquals(taskCount / 2 - 1, holder.uiState.countFor(TaskFilter.ALL))
            assertTrue(holder.uiState.tasks.last().isCompleted)
            println("Stress workload: $taskCount tasks, filter + toggle: ${elapsedMillis}ms")
        }
    }
}
