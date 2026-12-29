package com.example.dailylist.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.dailylist.alarm.TaskAlarmScheduler
import com.example.dailylist.ui.icons.DailyListIcons
import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.model.SubTask
import com.example.dailylist.ui.model.TodoCategory
import com.example.dailylist.ui.model.TodoItem
import com.example.dailylist.ui.model.TodoPriority
import java.util.Calendar

private val TimePresets = listOf(null, "9:00 AM", "12:30 PM", "3:00 PM", "6:00 PM", "8:30 PM")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    initialTask: TodoItem,
    isExistingTask: Boolean,
    onDismiss: () -> Unit,
    onSave: (TodoItem) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(initialTask.id) { mutableStateOf(initialTask.title) }
    var notes by remember(initialTask.id) { mutableStateOf(initialTask.notes) }
    var priority by remember(initialTask.id) { mutableStateOf(initialTask.priority) }
    var category by remember(initialTask.id) { mutableStateOf(initialTask.category) }
    var dueBucket by remember(initialTask.id) { mutableStateOf(initialTask.dueBucket) }
    var dueTime by remember(initialTask.id) { mutableStateOf(initialTask.dueTime) }
    var alarmEnabled by remember(initialTask.id) { mutableStateOf(initialTask.alarmEnabled) }
    var showCustomTimePicker by remember(initialTask.id) { mutableStateOf(false) }
    var isPinned by remember(initialTask.id) { mutableStateOf(initialTask.isPinned) }
    var subtasks by remember(initialTask.id) { mutableStateOf(initialTask.subtasks) }
    var newSubtaskTitle by remember(initialTask.id) { mutableStateOf("") }

    fun submitSubtask() {
        val clean = newSubtaskTitle.trim()
        if (clean.isNotEmpty()) {
            subtasks = subtasks + SubTask(title = clean)
            newSubtaskTitle = ""
        }
    }

    fun submitTask() {
        if (title.isBlank()) return
        val pendingSubtask = newSubtaskTitle.trim()
        val finalSubtasks = if (pendingSubtask.isNotEmpty()) {
            subtasks + SubTask(title = pendingSubtask)
        } else {
            subtasks
        }
        onSave(
            initialTask.copy(
                title = title,
                notes = notes,
                priority = priority,
                category = category,
                dueBucket = dueBucket,
                dueTime = dueTime,
                alarmEnabled = if (dueTime != null) alarmEnabled else false,
                isPinned = isPinned,
                subtasks = finalSubtasks
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isExistingTask) "Edit Task" else "New Task",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = if (isPinned) DailyListIcons.StarFilled else DailyListIcons.StarOutline,
                            contentDescription = if (isPinned) "Unpin" else "Pin to focus",
                            tint = if (isPinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    if (isExistingTask && onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = DailyListIcons.Trash,
                                contentDescription = "Delete task",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Title input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("What needs to get done?") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Notes input
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                placeholder = { Text("Add notes or context (optional)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Schedule bucket
            EditorSection(title = "Schedule") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DueBucket.entries.forEach { bucket ->
                        ChoiceChip(
                            label = bucket.label,
                            selected = dueBucket == bucket,
                            onClick = { dueBucket = bucket }
                        )
                    }
                }
            }

            // Quick time presets + custom time picker
            EditorSection(title = "Time") {
                val isCustomTime = dueTime != null && dueTime !in TimePresets
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimePresets.forEach { preset ->
                            ChoiceChip(
                                label = preset ?: "Anytime",
                                selected = dueTime == preset,
                                onClick = {
                                    dueTime = preset
                                    if (preset == null) {
                                        alarmEnabled = false
                                    } else if (!alarmEnabled && initialTask.dueTime == null) {
                                        alarmEnabled = true
                                    }
                                }
                            )
                        }

                        ChoiceChip(
                            label = if (isCustomTime) "${dueTime} · Edit" else "Custom...",
                            selected = isCustomTime,
                            onClick = { showCustomTimePicker = true }
                        )
                    }

                    if (dueTime != null) {
                        val isPastToday = TaskAlarmScheduler.computeNextTriggerMillis(
                            dueBucket = dueBucket,
                            dueTime = dueTime,
                            isCompleted = false,
                            alarmEnabled = true
                        ) == null && dueBucket == DueBucket.TODAY

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .clickable { alarmEnabled = !alarmEnabled }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = DailyListIcons.Clock,
                                    contentDescription = null,
                                    tint = if (alarmEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Ring alarm at $dueTime",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isPastToday && alarmEnabled) {
                                            "Time passed today — pick a later time or Tomorrow"
                                        } else if (alarmEnabled) {
                                            "Plays alarm sound & vibrates when due"
                                        } else {
                                            "Alarm is muted for this task"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Switch(
                                checked = alarmEnabled,
                                onCheckedChange = { alarmEnabled = it }
                            )
                        }
                    }
                }
            }

            // Priority selector
            EditorSection(title = "Priority") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TodoPriority.entries.forEach { itemPriority ->
                        ChoiceChip(
                            label = itemPriority.label,
                            selected = priority == itemPriority,
                            dotColor = itemPriority.accentColor(),
                            onClick = { priority = itemPriority }
                        )
                    }
                }
            }

            // Category selector
            EditorSection(title = "List") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TodoCategory.entries.forEach { itemCategory ->
                        ChoiceChip(
                            label = itemCategory.label,
                            selected = category == itemCategory,
                            dotColor = itemCategory.tint,
                            onClick = { category = itemCategory }
                        )
                    }
                }
            }

            // Subtasks section
            EditorSection(title = "Steps (${subtasks.size})") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    subtasks.forEach { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (sub.isDone) MaterialTheme.colorScheme.primary else Color.Transparent
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        color = if (sub.isDone) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        subtasks = subtasks.map {
                                            if (it.id == sub.id) it.copy(isDone = !it.isDone) else it
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (sub.isDone) {
                                    Icon(
                                        imageVector = DailyListIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (sub.isDone) {
                                        TextDecoration.LineThrough
                                    } else {
                                        TextDecoration.None
                                    }
                                ),
                                color = if (sub.isDone) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f)
                            )

                            IconButton(
                                onClick = {
                                    subtasks = subtasks.filterNot { it.id == sub.id }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = DailyListIcons.Close,
                                    contentDescription = "Remove step",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newSubtaskTitle,
                            onValueChange = { newSubtaskTitle = it },
                            placeholder = { Text("Add a step...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitSubtask() }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        FilledTonalIconButton(
                            onClick = { submitSubtask() },
                            enabled = newSubtaskTitle.isNotBlank(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(
                                imageVector = DailyListIcons.Add,
                                contentDescription = "Add step",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Footer buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { submitTask() },
                    enabled = title.isNotBlank(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (isExistingTask) "Save Changes" else "Add Task",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }

    if (showCustomTimePicker) {
        val now = remember { Calendar.getInstance() }
        val initialParsed = remember(dueTime) { TaskAlarmScheduler.parseTimeOfDay(dueTime) }
        val timePickerState = rememberTimePickerState(
            initialHour = initialParsed?.first ?: now.get(Calendar.HOUR_OF_DAY),
            initialMinute = initialParsed?.second ?: now.get(Calendar.MINUTE),
            is24Hour = false
        )

        AlertDialog(
            onDismissRequest = { showCustomTimePicker = false },
            title = {
                Text(
                    text = "Set custom time",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        dueTime = TaskAlarmScheduler.formatTimeOfDay(
                            hour24 = timePickerState.hour,
                            minute = timePickerState.minute
                        )
                        alarmEnabled = true
                        showCustomTimePicker = false
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EditorSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    dotColor: Color? = null,
    onClick: () -> Unit
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    val border = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val fg = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg
        )
    }
}
