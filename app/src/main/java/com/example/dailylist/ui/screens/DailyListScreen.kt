package com.example.dailylist.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.dailylist.ui.components.DailySummaryCard
import com.example.dailylist.ui.components.EmptyTasksState
import com.example.dailylist.ui.components.FilterStrip
import com.example.dailylist.ui.components.ProgressHistoryCard
import com.example.dailylist.ui.components.TaskCard
import com.example.dailylist.ui.components.TaskEditorSheet
import com.example.dailylist.ui.icons.DailyListIcons
import com.example.dailylist.ui.model.TaskFilter
import com.example.dailylist.ui.state.TodoListStateHolder
import com.example.dailylist.ui.state.rememberTodoListStateHolder
import com.example.dailylist.ui.theme.DailyListTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DailyListScreen(
    stateHolder: TodoListStateHolder = rememberTodoListStateHolder(),
    userName: String = "",
    modifier: Modifier = Modifier
) {
    val state = stateHolder.uiState
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    // Refresh tasks (in case an alarm action marked one done), progress history, and date header on resume.
    DisposableEffect(lifecycleOwner, stateHolder) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                stateHolder.reloadTasksFromStore()
                stateHolder.refreshForNewDayIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Automatically roll over at local midnight while the screen remains open.
    LaunchedEffect(state.currentDate, stateHolder) {
        val waitMillis = millisUntilNextMidnight()
        delay(waitMillis)
        stateHolder.refreshForNewDayIfNeeded()
    }

    val formattedDate = remember(state.currentDate) {
        formatHeaderDate(state.currentDate)
    }

    fun handleDeleteWithUndo(taskId: String) {
        val snapshot = stateHolder.deleteTask(taskId) ?: return
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Deleted \"${snapshot.task.title}\"",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                stateHolder.restoreDeletedTask(snapshot)
            }
        }
    }

    fun handleClearCompleted() {
        val removed = stateHolder.clearCompleted()
        if (removed.isEmpty()) return
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Cleared ${removed.size} completed task${if (removed.size == 1) "" else "s"}",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                stateHolder.restoreTasks(removed)
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(top = 14.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = formattedDate.uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (userName.isBlank()) "DailyList" else "Hi, $userName",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (userName.isNotBlank()) {
                            Text(
                                text = "DailyList",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.isSearchVisible) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .clickable { stateHolder.toggleSearch() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isSearchVisible) {
                                DailyListIcons.Close
                            } else {
                                DailyListIcons.Search
                            },
                            contentDescription = if (state.isSearchVisible) "Close search" else "Search tasks",
                            tint = if (state.isSearchVisible) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.isSearchVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = stateHolder::updateSearchQuery,
                        placeholder = { Text("Search tasks, notes, or lists...") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = DailyListIcons.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { stateHolder.updateSearchQuery("") }) {
                                    Icon(
                                        imageVector = DailyListIcons.Close,
                                        contentDescription = "Clear search",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 12.dp)
                    )
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = stateHolder::openNewTaskEditor,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                icon = {
                    Icon(
                        imageVector = DailyListIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                text = {
                    Text(
                        text = "New Task",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }
    ) { innerPadding ->
        val activeTasks = state.activeTasks
        val completedTasks = state.completedTasks
        val showEmpty = activeTasks.isEmpty() && completedTasks.isEmpty()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary_card") {
                DailySummaryCard(
                    completedToday = state.todayCompletedCount,
                    totalToday = state.todayTotalCount,
                    progress = state.todayProgress,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            item(key = "progress_history") {
                ProgressHistoryCard(
                    history = state.progressHistory,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            item(key = "filter_strip") {
                FilterStrip(
                    selectedFilter = state.selectedFilter,
                    selectedCategory = state.selectedCategory,
                    countProvider = state::countFor,
                    onSelectFilter = stateHolder::selectFilter,
                    onSelectCategory = stateHolder::selectCategory,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            if (showEmpty) {
                item(key = "empty_state") {
                    EmptyTasksState(
                        hasActiveFilters = state.hasActiveFilters,
                        onClearFilters = stateHolder::clearFilters,
                        onAddTask = stateHolder::openNewTaskEditor,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            } else {
                if (activeTasks.isNotEmpty() && state.selectedFilter != TaskFilter.COMPLETED) {
                    item(key = "active_header") {
                        SectionHeader(
                            title = "To Do",
                            count = activeTasks.size,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                        )
                    }

                    items(
                        items = activeTasks,
                        key = { it.id }
                    ) { task ->
                        TaskCard(
                            task = task,
                            onToggleComplete = { stateHolder.toggleTaskCompletion(task.id) },
                            onTogglePin = { stateHolder.togglePin(task.id) },
                            onToggleSubTask = { subId -> stateHolder.toggleSubTask(task.id, subId) },
                            onClick = { stateHolder.openEditTaskEditor(task) },
                            onDelete = { handleDeleteWithUndo(task.id) },
                            modifier = Modifier
                                .padding(horizontal = 20.dp)
                                .animateItem()
                        )
                    }
                }

                if (completedTasks.isNotEmpty()) {
                    val showCompletedItems =
                        state.selectedFilter == TaskFilter.COMPLETED || state.isCompletedExpanded

                    item(key = "completed_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        enabled = state.selectedFilter != TaskFilter.COMPLETED,
                                        onClick = stateHolder::toggleCompletedSection
                                    )
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (state.selectedFilter != TaskFilter.COMPLETED) {
                                    Icon(
                                        imageVector = if (state.isCompletedExpanded) {
                                            DailyListIcons.ChevronDown
                                        } else {
                                            DailyListIcons.ChevronRight
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = "Completed",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${completedTasks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            TextButton(
                                onClick = ::handleClearCompleted,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (showCompletedItems) {
                        items(
                            items = completedTasks,
                            key = { it.id }
                        ) { task ->
                            TaskCard(
                                task = task,
                                onToggleComplete = { stateHolder.toggleTaskCompletion(task.id) },
                                onTogglePin = { stateHolder.togglePin(task.id) },
                                onToggleSubTask = { subId -> stateHolder.toggleSubTask(task.id, subId) },
                                onClick = { stateHolder.openEditTaskEditor(task) },
                                onDelete = { handleDeleteWithUndo(task.id) },
                                modifier = Modifier
                                    .padding(horizontal = 20.dp)
                                    .animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    val editingTask = state.editingTask
    if (state.isEditorSheetOpen && editingTask != null) {
        val isExisting = state.tasks.any { it.id == editingTask.id }
        TaskEditorSheet(
            initialTask = editingTask,
            isExistingTask = isExisting,
            onDismiss = stateHolder::dismissEditor,
            onSave = { savedDraft ->
                stateHolder.saveTask(savedDraft)
                if (savedDraft.dueTime != null && savedDraft.alarmEnabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDelete = if (isExisting) {
                { handleDeleteWithUndo(editingTask.id) }
            } else {
                null
            }
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun DailyListScreenLightPreview() {
    DailyListTheme(darkTheme = false) {
        DailyListScreen(userName = "Aditya")
    }
}

@Preview(showBackground = true, showSystemUi = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DailyListScreenDarkPreview() {
    DailyListTheme(darkTheme = true) {
        DailyListScreen(userName = "Aditya")
    }
}

private fun formatHeaderDate(dateKey: String): String {
    val parsed = runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { isLenient = false }.parse(dateKey)
    }.getOrNull() ?: Date()
    return SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(parsed)
}

private fun millisUntilNextMidnight(): Long {
    val now = Calendar.getInstance()
    val nextMidnight = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 1)
        set(Calendar.MILLISECOND, 0)
    }
    return (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
}
