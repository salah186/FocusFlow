package com.example.focusflow.ui.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.focusflow.data.local.CategoryEntity
import com.example.focusflow.data.local.TaskPriority
import com.example.focusflow.data.local.TaskWithDetails
import com.example.focusflow.data.local.WeekdayMask
import com.example.focusflow.data.repository.SubtaskDraft
import com.example.focusflow.ui.theme.FocusColors
import com.example.focusflow.ui.theme.LocalFocusPalette
import com.example.focusflow.ui.theme.parseHexColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTaskSheet(
    existingTask: TaskWithDetails?,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (
        editingTaskId: Long?,
        title: String,
        priority: TaskPriority,
        categoryId: Long,
        isRecurring: Boolean,
        repeatDaysMask: Int,
        estimatedPomodoros: Int,
        subtasks: List<SubtaskDraft>
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val palette = LocalFocusPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(existingTask) { mutableStateOf(existingTask?.task?.title ?: "") }
    var priority by remember(existingTask) {
        mutableStateOf(existingTask?.task?.priority ?: TaskPriority.MEDIUM)
    }
    var selectedCategoryId by remember(existingTask, categories) {
        mutableStateOf(
            existingTask?.task?.categoryId
                ?: categories.firstOrNull()?.id
                ?: 1L
        )
    }
    var isRecurring by remember(existingTask) {
        mutableStateOf(existingTask?.task?.isRecurring ?: false)
    }
    var repeatDaysMask by remember(existingTask) {
        mutableIntStateOf(
            existingTask?.task?.repeatDaysMask?.takeIf { it != 0 } ?: WeekdayMask.EVERY_DAY
        )
    }
    var estimatedPomodoros by remember(existingTask) {
        mutableIntStateOf(existingTask?.task?.estimatedPomodoros ?: 1)
    }
    val subtasks = remember(existingTask) {
        mutableStateListOf<SubtaskDraft>().apply {
            existingTask?.subtasks?.forEach {
                add(SubtaskDraft(id = it.id, title = it.title, isCompleted = it.isCompleted))
            }
        }
    }
    var newSubtaskTitle by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingTask == null) "New Task" else "Edit Task",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                if (existingTask != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(existingTask.task.id)
                            onDismiss()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete task",
                            tint = FocusColors.Danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete", color = FocusColors.Danger)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task title") },
                placeholder = { Text("What do you want to focus on?") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.cardSurfaceStrong,
                    unfocusedContainerColor = palette.cardSurface,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.cardBorder,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                )
            )

            // Priority
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Priority",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskPriority.entries.forEach { option ->
                        val selected = priority == option
                        val priorityDot = when (option) {
                            TaskPriority.HIGH -> FocusColors.PriorityHigh
                            TaskPriority.MEDIUM -> FocusColors.PriorityMedium
                            TaskPriority.LOW -> FocusColors.PriorityLow
                        }
                        Surface(
                            onClick = { priority = option },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) palette.accentSoft else palette.cardSurface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.accent else palette.cardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(priorityDot)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Category
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val selected = selectedCategoryId == cat.id
                        val dotColor = parseHexColor(cat.colorHex, palette.accent)
                        Surface(
                            onClick = { selectedCategoryId = cat.id },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) palette.accentSoft else palette.cardSurface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.accent else palette.cardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Estimated Pomodoros
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Estimated Pomodoros",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (estimatedPomodoros == 0) "No focus goal set" else "$estimatedPomodoros session(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { if (estimatedPomodoros > 0) estimatedPomodoros-- },
                            shape = CircleShape,
                            color = palette.background,
                            border = BorderStroke(1.dp, palette.cardBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease",
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp),
                                tint = palette.textPrimary
                            )
                        }
                        Text(
                            text = estimatedPomodoros.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 6.dp),
                            color = palette.textPrimary
                        )
                        Surface(
                            onClick = { if (estimatedPomodoros < 20) estimatedPomodoros++ },
                            shape = CircleShape,
                            color = palette.accentSoft,
                            border = BorderStroke(1.dp, palette.accent)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase",
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp),
                                tint = palette.textPrimary
                            )
                        }
                    }
                }
            }

            // Recurring Schedule
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Recurring Task",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (isRecurring) WeekdayMask.formatShort(repeatDaysMask) else "One-time task for today",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = isRecurring,
                            onCheckedChange = { isRecurring = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = palette.accent
                            )
                        )
                    }

                    if (isRecurring) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val isEveryDay = repeatDaysMask == WeekdayMask.EVERY_DAY
                            Surface(
                                onClick = { repeatDaysMask = WeekdayMask.EVERY_DAY },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isEveryDay) palette.accent else palette.background,
                                border = BorderStroke(1.dp, if (isEveryDay) palette.accent else palette.cardBorder)
                            ) {
                                Text(
                                    text = "Daily",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
                            weekdays.forEachIndexed { index, label ->
                                val bit = 1 shl index
                                val active = (repeatDaysMask and bit) != 0
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) palette.accentSoft else palette.background)
                                        .clickable {
                                            val updated = repeatDaysMask xor bit
                                            if (updated != 0) repeatDaysMask = updated
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Subtasks Editor
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Subtasks",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                subtasks.forEachIndexed { index, item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.cardSurface,
                        border = BorderStroke(1.dp, palette.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { subtasks.removeAt(index) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove subtask",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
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
                        placeholder = { Text("Add a subtask...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.cardSurfaceStrong,
                            unfocusedContainerColor = palette.cardSurface,
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.cardBorder
                        )
                    )
                    Surface(
                        onClick = {
                            val trimmed = newSubtaskTitle.trim()
                            if (trimmed.isNotEmpty()) {
                                subtasks.add(SubtaskDraft(title = trimmed))
                                newSubtaskTitle = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.accentSoft,
                        border = BorderStroke(1.dp, palette.accent)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add subtask",
                            tint = palette.textPrimary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isNotEmpty()) {
                        val pendingSub = newSubtaskTitle.trim()
                        val finalSubtasks = if (pendingSub.isNotEmpty()) {
                            subtasks.toList() + SubtaskDraft(title = pendingSub)
                        } else {
                            subtasks.toList()
                        }
                        onSave(
                            existingTask?.task?.id,
                            trimmed,
                            priority,
                            selectedCategoryId,
                            isRecurring,
                            if (isRecurring) repeatDaysMask else 0,
                            estimatedPomodoros,
                            finalSubtasks
                        )
                        onDismiss()
                    }
                },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                )
            ) {
                Text(
                    text = if (existingTask == null) "Create Task" else "Save Changes",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
