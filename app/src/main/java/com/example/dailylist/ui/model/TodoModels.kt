package com.example.dailylist.ui.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.dailylist.ui.theme.CategoryErrandsColor
import com.example.dailylist.ui.theme.CategoryHealthColor
import com.example.dailylist.ui.theme.CategoryLearningColor
import com.example.dailylist.ui.theme.CategoryPersonalColor
import com.example.dailylist.ui.theme.CategoryWorkColor
import com.example.dailylist.ui.theme.PriorityHighColor
import com.example.dailylist.ui.theme.PriorityLowColor
import com.example.dailylist.ui.theme.PriorityMediumColor
import java.util.UUID

enum class TodoPriority(val label: String, val sortOrder: Int) {
    HIGH("High", 0),
    MEDIUM("Medium", 1),
    LOW("Low", 2),
    NONE("None", 3);

    fun accentColor(): Color? = when (this) {
        HIGH -> PriorityHighColor
        MEDIUM -> PriorityMediumColor
        LOW -> PriorityLowColor
        NONE -> null
    }
}

enum class TodoCategory(val label: String, val tint: Color) {
    WORK("Work", CategoryWorkColor),
    PERSONAL("Personal", CategoryPersonalColor),
    HEALTH("Health", CategoryHealthColor),
    ERRANDS("Errands", CategoryErrandsColor),
    LEARNING("Learning", CategoryLearningColor)
}

enum class DueBucket(val label: String) {
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    UPCOMING("This Week"),
    SOMEDAY("Someday")
}

enum class TaskFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    UPCOMING("Upcoming"),
    COMPLETED("Done")
}

@Immutable
data class SubTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val isDone: Boolean = false
)

@Immutable
data class TodoItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val priority: TodoPriority = TodoPriority.NONE,
    val category: TodoCategory = TodoCategory.PERSONAL,
    val dueBucket: DueBucket = DueBucket.TODAY,
    val dueTime: String? = null,
    val isPinned: Boolean = false,
    val subtasks: List<SubTask> = emptyList()
)

object SampleTasks {
    fun initial(): List<TodoItem> = listOf(
        TodoItem(
            id = "task-1",
            title = "Finalize Q4 product roadmap deck",
            notes = "Align engineering milestones with design review feedback",
            isCompleted = false,
            priority = TodoPriority.HIGH,
            category = TodoCategory.WORK,
            dueBucket = DueBucket.TODAY,
            dueTime = "10:30 AM",
            isPinned = true,
            subtasks = listOf(
                SubTask(id = "sub-1", title = "Update timeline slide", isDone = true),
                SubTask(id = "sub-2", title = "Add mobile metrics", isDone = true),
                SubTask(id = "sub-3", title = "Export PDF for team", isDone = false)
            )
        ),
        TodoItem(
            id = "task-2",
            title = "5 km evening run along the river trail",
            notes = "Keep pace steady around 5:30/km and stretch after",
            isCompleted = false,
            priority = TodoPriority.MEDIUM,
            category = TodoCategory.HEALTH,
            dueBucket = DueBucket.TODAY,
            dueTime = "6:00 PM",
            isPinned = false
        ),
        TodoItem(
            id = "task-3",
            title = "Pick up oat milk, coffee beans, and fresh greens",
            notes = "",
            isCompleted = false,
            priority = TodoPriority.LOW,
            category = TodoCategory.ERRANDS,
            dueBucket = DueBucket.TODAY,
            dueTime = "7:30 PM",
            isPinned = false
        ),
        TodoItem(
            id = "task-4",
            title = "Read chapter 4 of Designing Data-Intensive Apps",
            notes = "Take brief notes on schema evolution & Avro",
            isCompleted = false,
            priority = TodoPriority.MEDIUM,
            category = TodoCategory.LEARNING,
            dueBucket = DueBucket.TOMORROW,
            dueTime = "9:00 AM",
            isPinned = false,
            subtasks = listOf(
                SubTask(id = "sub-4", title = "Read encoding formats", isDone = false),
                SubTask(id = "sub-5", title = "Summarize key takeaways", isDone = false)
            )
        ),
        TodoItem(
            id = "task-5",
            title = "Book dentist checkup for next month",
            notes = "Prefer morning slot before 10 AM",
            isCompleted = false,
            priority = TodoPriority.NONE,
            category = TodoCategory.PERSONAL,
            dueBucket = DueBucket.UPCOMING,
            dueTime = null,
            isPinned = false
        ),
        TodoItem(
            id = "task-6",
            title = "Morning hydration & 15-min mobility routine",
            notes = "",
            isCompleted = true,
            priority = TodoPriority.LOW,
            category = TodoCategory.HEALTH,
            dueBucket = DueBucket.TODAY,
            dueTime = "7:30 AM",
            isPinned = false
        ),
        TodoItem(
            id = "task-7",
            title = "Review pull requests for navigation refactor",
            notes = "Check back-stack handling on deep links",
            isCompleted = true,
            priority = TodoPriority.HIGH,
            category = TodoCategory.WORK,
            dueBucket = DueBucket.TODAY,
            dueTime = "9:15 AM",
            isPinned = false
        )
    )
}
