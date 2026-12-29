package com.example.dailylist.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.dailylist.alarm.AndroidTaskAlarmController
import com.example.dailylist.alarm.NoOpTaskAlarmController
import com.example.dailylist.alarm.TaskAlarmController
import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.model.TaskFilter
import com.example.dailylist.ui.model.TodoCategory
import com.example.dailylist.ui.model.TodoItem
import com.example.dailylist.ui.model.TodoPriority
import java.io.File

data class TodoUiState(
    val tasks: List<TodoItem> = emptyList(),
    val selectedFilter: TaskFilter = TaskFilter.ALL,
    val selectedCategory: TodoCategory? = null,
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val isCompletedExpanded: Boolean = true,
    val editingTask: TodoItem? = null,
    val isEditorSheetOpen: Boolean = false,
    val progressHistory: List<DailyProgress> = emptyList(),
    val currentDate: String = currentDateKey()
) {
    val todayTasks: List<TodoItem>
        get() = tasks.filter { it.dueBucket == DueBucket.TODAY }

    val todayCompletedCount: Int
        get() = todayTasks.count { it.isCompleted }

    val todayTotalCount: Int
        get() = todayTasks.size

    val todayProgress: Float
        get() = if (todayTotalCount == 0) 0f else todayCompletedCount.toFloat() / todayTotalCount.toFloat()

    val remainingTodayCount: Int
        get() = (todayTotalCount - todayCompletedCount).coerceAtLeast(0)

    val hasActiveFilters: Boolean
        get() = selectedFilter != TaskFilter.ALL || selectedCategory != null || searchQuery.isNotBlank()

    fun countFor(filter: TaskFilter): Int = when (filter) {
        TaskFilter.ALL -> tasks.count { !it.isCompleted }
        TaskFilter.TODAY -> tasks.count { !it.isCompleted && it.dueBucket == DueBucket.TODAY }
        TaskFilter.UPCOMING -> tasks.count {
            !it.isCompleted && (it.dueBucket == DueBucket.TOMORROW || it.dueBucket == DueBucket.UPCOMING)
        }
        TaskFilter.COMPLETED -> tasks.count { it.isCompleted }
    }

    val filteredTasks: List<TodoItem>
        get() {
            val query = searchQuery.trim()
            return tasks
                .asSequence()
                .filter { task ->
                    when (selectedFilter) {
                        TaskFilter.ALL -> true
                        TaskFilter.TODAY -> task.dueBucket == DueBucket.TODAY
                        TaskFilter.UPCOMING ->
                            task.dueBucket == DueBucket.TOMORROW || task.dueBucket == DueBucket.UPCOMING
                        TaskFilter.COMPLETED -> task.isCompleted
                    }
                }
                .filter { task ->
                    selectedCategory == null || task.category == selectedCategory
                }
                .filter { task ->
                    query.isEmpty() ||
                        task.title.contains(query, ignoreCase = true) ||
                        task.notes.contains(query, ignoreCase = true) ||
                        task.category.label.contains(query, ignoreCase = true)
                }
                .sortedWith(
                    compareBy<TodoItem>(
                        { it.isCompleted },
                        { !it.isPinned },
                        { it.priority.sortOrder },
                        { it.dueBucket.ordinal }
                    )
                )
                .toList()
        }

    val activeTasks: List<TodoItem>
        get() = filteredTasks.filter { !it.isCompleted }

    val completedTasks: List<TodoItem>
        get() = filteredTasks.filter { it.isCompleted }
}

data class DeletedTaskSnapshot(
    val task: TodoItem,
    val originalIndex: Int
)

@Stable
class TodoListStateHolder(
    initialState: TodoUiState = TodoUiState(),
    private val progressHistoryStore: ProgressHistoryStore =
        InMemoryProgressHistoryStore(currentDateKey()),
    private val taskStore: TodoTaskStore = InMemoryTodoTaskStore(),
    private val refreshStore: DailyRefreshStore = InMemoryDailyRefreshStore(),
    private val alarmController: TaskAlarmController = NoOpTaskAlarmController,
    private val todayProvider: () -> String = ::currentDateKey,
    private val nowProvider: () -> Long = System::currentTimeMillis
) {
    var uiState by mutableStateOf(
        initialState.copy(
            currentDate = todayProvider(),
            progressHistory = progressHistoryStore.loadHistory(todayProvider())
        )
    )
        private set

    init {
        refreshForNewDayIfNeeded()
        alarmController.syncAll(uiState.tasks)
    }

    fun reloadTasksFromStore() {
        val stored = taskStore.loadTasks()
        if (stored != uiState.tasks) {
            uiState = uiState.copy(
                tasks = stored,
                progressHistory = progressHistoryStore.loadHistory(todayProvider())
            )
        }
    }

    fun refreshForNewDayIfNeeded(): Boolean {
        val today = todayProvider()
        val lastActive = refreshStore.loadLastActiveDate()

        if (lastActive == null) {
            refreshStore.saveLastActiveDate(today)
            uiState = uiState.copy(
                currentDate = today,
                progressHistory = progressHistoryStore.loadHistory(today)
            )
            return false
        }

        if (lastActive == today) {
            if (uiState.currentDate != today) {
                uiState = uiState.copy(
                    currentDate = today,
                    progressHistory = progressHistoryStore.loadHistory(today)
                )
            }
            return false
        }

        // Preserve the previous active day's final completion counts before refreshing.
        val previousTodayTasks = uiState.tasks.filter { it.dueBucket == DueBucket.TODAY }
        progressHistoryStore.recordSnapshot(
            date = lastActive,
            totalCount = previousTodayTasks.size,
            completedCount = previousTodayTasks.count { it.isCompleted }
        )

        // Reset TODAY tasks (and subtasks) for the new day and promote TOMORROW tasks into TODAY.
        val refreshedTasks = uiState.tasks.map { task ->
            when (task.dueBucket) {
                DueBucket.TODAY -> task.copy(
                    isCompleted = false,
                    completedAtMillis = null,
                    subtasks = task.subtasks.map { it.copy(isDone = false) }
                )
                DueBucket.TOMORROW -> task.copy(
                    dueBucket = DueBucket.TODAY,
                    isCompleted = false,
                    completedAtMillis = null,
                    subtasks = task.subtasks.map { it.copy(isDone = false) }
                )
                else -> task
            }
        }

        val newTodayTasks = refreshedTasks.filter { it.dueBucket == DueBucket.TODAY }
        refreshStore.saveLastActiveDate(today)
        taskStore.saveTasks(refreshedTasks)
        val updatedHistory = progressHistoryStore.recordSnapshot(
            date = today,
            totalCount = newTodayTasks.size,
            completedCount = 0
        )

        uiState = uiState.copy(
            tasks = refreshedTasks,
            currentDate = today,
            progressHistory = updatedHistory
        )
        alarmController.syncAll(refreshedTasks)
        return true
    }

    fun selectFilter(filter: TaskFilter) {
        uiState = uiState.copy(selectedFilter = filter)
    }

    fun selectCategory(category: TodoCategory?) {
        val next = if (uiState.selectedCategory == category) null else category
        uiState = uiState.copy(selectedCategory = next)
    }

    fun toggleSearch(visible: Boolean? = null) {
        val nextVisible = visible ?: !uiState.isSearchVisible
        uiState = uiState.copy(
            isSearchVisible = nextVisible,
            searchQuery = if (nextVisible) uiState.searchQuery else ""
        )
    }

    fun updateSearchQuery(query: String) {
        uiState = uiState.copy(searchQuery = query)
    }

    fun toggleCompletedSection() {
        uiState = uiState.copy(isCompletedExpanded = !uiState.isCompletedExpanded)
    }

    fun toggleTaskCompletion(taskId: String) {
        val now = nowProvider()
        uiState = uiState.copy(
            tasks = uiState.tasks.map { task ->
                if (task.id == taskId) {
                    val nextCompleted = !task.isCompleted
                    task.copy(
                        isCompleted = nextCompleted,
                        completedAtMillis = if (nextCompleted) now else null
                    )
                } else {
                    task
                }
            }
        )
        persistTasks()
        uiState.tasks.firstOrNull { it.id == taskId }?.let(alarmController::schedule)
        recordTodayProgress()
    }

    fun togglePin(taskId: String) {
        uiState = uiState.copy(
            tasks = uiState.tasks.map { task ->
                if (task.id == taskId) task.copy(isPinned = !task.isPinned) else task
            }
        )
        persistTasks()
    }

    fun toggleSubTask(taskId: String, subTaskId: String) {
        uiState = uiState.copy(
            tasks = uiState.tasks.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        subtasks = task.subtasks.map { sub ->
                            if (sub.id == subTaskId) sub.copy(isDone = !sub.isDone) else sub
                        }
                    )
                } else {
                    task
                }
            }
        )
        persistTasks()
    }

    fun openNewTaskEditor() {
        val defaultCategory = uiState.selectedCategory ?: TodoCategory.PERSONAL
        val defaultBucket = when (uiState.selectedFilter) {
            TaskFilter.UPCOMING -> DueBucket.TOMORROW
            else -> DueBucket.TODAY
        }
        uiState = uiState.copy(
            editingTask = TodoItem(
                title = "",
                priority = TodoPriority.NONE,
                category = defaultCategory,
                dueBucket = defaultBucket
            ),
            isEditorSheetOpen = true
        )
    }

    fun openEditTaskEditor(task: TodoItem) {
        uiState = uiState.copy(
            editingTask = task,
            isEditorSheetOpen = true
        )
    }

    fun dismissEditor() {
        uiState = uiState.copy(
            editingTask = null,
            isEditorSheetOpen = false
        )
    }

    fun saveTask(draft: TodoItem) {
        val trimmedTitle = draft.title.trim()
        if (trimmedTitle.isEmpty()) return

        val cleanedTask = draft.copy(
            title = trimmedTitle,
            notes = draft.notes.trim(),
            completedAtMillis = if (draft.isCompleted) {
                draft.completedAtMillis ?: nowProvider()
            } else {
                null
            },
            subtasks = draft.subtasks.filter { it.title.isNotBlank() }.map {
                it.copy(title = it.title.trim())
            }
        )

        val exists = uiState.tasks.any { it.id == cleanedTask.id }
        val updatedTasks = if (exists) {
            uiState.tasks.map { if (it.id == cleanedTask.id) cleanedTask else it }
        } else {
            listOf(cleanedTask) + uiState.tasks
        }

        uiState = uiState.copy(
            tasks = updatedTasks,
            editingTask = null,
            isEditorSheetOpen = false
        )
        persistTasks()
        alarmController.schedule(cleanedTask)
        recordTodayProgress()
    }

    fun deleteTask(taskId: String): DeletedTaskSnapshot? {
        val index = uiState.tasks.indexOfFirst { it.id == taskId }
        if (index < 0) return null
        val target = uiState.tasks[index]
        uiState = uiState.copy(
            tasks = uiState.tasks.filterNot { it.id == taskId },
            editingTask = if (uiState.editingTask?.id == taskId) null else uiState.editingTask,
            isEditorSheetOpen = if (uiState.editingTask?.id == taskId) false else uiState.isEditorSheetOpen
        )
        persistTasks()
        alarmController.cancel(taskId)
        recordTodayProgress()
        return DeletedTaskSnapshot(task = target, originalIndex = index)
    }

    fun restoreDeletedTask(snapshot: DeletedTaskSnapshot) {
        if (uiState.tasks.any { it.id == snapshot.task.id }) return
        val mutable = uiState.tasks.toMutableList()
        val insertIndex = snapshot.originalIndex.coerceIn(0, mutable.size)
        mutable.add(insertIndex, snapshot.task)
        uiState = uiState.copy(tasks = mutable)
        persistTasks()
        alarmController.schedule(snapshot.task)
        recordTodayProgress()
    }

    fun clearCompleted(): List<TodoItem> {
        val removed = uiState.tasks.filter { it.isCompleted }
        if (removed.isEmpty()) return emptyList()
        uiState = uiState.copy(tasks = uiState.tasks.filterNot { it.isCompleted })
        persistTasks()
        removed.forEach { alarmController.cancel(it.id) }
        recordTodayProgress()
        return removed
    }

    fun restoreTasks(tasksToRestore: List<TodoItem>) {
        if (tasksToRestore.isEmpty()) return
        val existingIds = uiState.tasks.mapTo(HashSet()) { it.id }
        val toAdd = tasksToRestore.filterNot { it.id in existingIds }
        uiState = uiState.copy(tasks = uiState.tasks + toAdd)
        persistTasks()
        toAdd.forEach(alarmController::schedule)
        recordTodayProgress()
    }

    fun clearFilters() {
        uiState = uiState.copy(
            selectedFilter = TaskFilter.ALL,
            selectedCategory = null,
            searchQuery = "",
            isSearchVisible = false
        )
    }

    private fun persistTasks() {
        taskStore.saveTasks(uiState.tasks)
    }

    private fun recordTodayProgress() {
        val todayTasks = uiState.todayTasks
        uiState = uiState.copy(
            progressHistory = progressHistoryStore.recordSnapshot(
                date = todayProvider(),
                totalCount = todayTasks.size,
                completedCount = todayTasks.count { it.isCompleted }
            )
        )
    }
}

@Composable
fun rememberTodoListStateHolder(
    initialState: TodoUiState = TodoUiState()
): TodoListStateHolder {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val preferences = context.getSharedPreferences("daily_progress_history", 0)
        val taskStore = FileTodoTaskStore(File(context.filesDir, FileTodoTaskStore.FILE_NAME))
        val hydratedState = if (initialState.tasks.isEmpty()) {
            initialState.copy(tasks = taskStore.loadTasks())
        } else {
            initialState
        }
        TodoListStateHolder(
            initialState = hydratedState,
            progressHistoryStore = SharedPreferencesProgressHistoryStore(preferences),
            taskStore = taskStore,
            refreshStore = SharedPreferencesDailyRefreshStore(preferences),
            alarmController = AndroidTaskAlarmController(context)
        )
    }
}
