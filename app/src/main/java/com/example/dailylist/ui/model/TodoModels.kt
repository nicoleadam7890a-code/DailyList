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
    val alarmEnabled: Boolean = true,
    val isPinned: Boolean = false,
    val completedAtMillis: Long? = null,
    val subtasks: List<SubTask> = emptyList()
)
