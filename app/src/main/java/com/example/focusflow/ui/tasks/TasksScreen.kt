package com.example.focusflow.ui.tasks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.focusflow.data.local.CategoryEntity
import com.example.focusflow.data.local.SubtaskEntity
import com.example.focusflow.data.local.TaskEntity
import com.example.focusflow.data.local.TaskPriority
import com.example.focusflow.data.local.TaskWithDetails
import com.example.focusflow.data.local.WeekdayMask
import com.example.focusflow.ui.components.FocusCard
import com.example.focusflow.ui.theme.FocusColors
import com.example.focusflow.ui.theme.FocusFlowTheme
import com.example.focusflow.ui.theme.FocusThemeOption
import com.example.focusflow.ui.theme.LocalFocusPalette
import com.example.focusflow.ui.theme.parseHexColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TasksScreen(
    viewModel: TasksViewModel,
    onPlayTaskInPomodoro: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalFocusPalette.current

    LaunchedEffect(Unit) {
        viewModel.refreshToday()
    }

    var showSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskWithDetails?>(null) }
    val expandedState = remember { mutableStateMapOf<Long, Boolean>() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingTask = null
                    showSheet = true
                },
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                shape = RoundedCornerShape(18.dp),
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 4.dp
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add task",
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TasksHeader(
                    formattedDate = state.formattedDate,
                    completionPercent = state.completionPercent,
                    streakDays = state.streakDays
                )
            }

            if (state.showCarryOverBanner) {
                item {
                    CarryOverBanner(
                        count = state.uncarriedYesterdayCount,
                        onCarryOver = viewModel::carryOverYesterdayTasks,
                        onDismiss = viewModel::dismissCarryOverBanner
                    )
                }
            }

            if (state.tasks.isEmpty()) {
                item {
                    EmptyTasksCard(
                        onAddFirstTask = {
                            editingTask = null
                            showSheet = true
                        }
                    )
                }
            } else {
                items(
                    items = state.tasks,
                    key = { it.task.id }
                ) { taskWithDetails ->
                    val taskId = taskWithDetails.task.id
                    val isExpanded = expandedState[taskId] ?: false
                    TaskCard(
                        item = taskWithDetails,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                            expandedState[taskId] = !isExpanded
                        },
                        onToggleTask = { checked ->
                            viewModel.toggleTaskCompleted(taskId, checked)
                        },
                        onToggleSubtask = { subtaskId, checked ->
                            viewModel.toggleSubtaskCompleted(subtaskId, checked)
                        },
                        onCardClick = {
                            editingTask = taskWithDetails
                            showSheet = true
                        },
                        onQuickPlay = {
                            onPlayTaskInPomodoro(taskId)
                        }
                    )
                }
            }
        }
    }

    if (showSheet) {
        AddEditTaskSheet(
            existingTask = editingTask,
            categories = state.categories,
            onDismiss = {
                showSheet = false
                editingTask = null
            },
            onSave = { id, title, priority, categoryId, isRecurring, mask, estPoms, subtasks ->
                viewModel.saveTask(
                    editingTaskId = id,
                    title = title,
                    priority = priority,
                    categoryId = categoryId,
                    isRecurring = isRecurring,
                    repeatDaysMask = mask,
                    estimatedPomodoros = estPoms,
                    subtasks = subtasks
                )
            },
            onDelete = { id ->
                viewModel.deleteTask(id)
            }
        )
    }
}

@Composable
fun TasksHeader(
    formattedDate: String,
    completionPercent: Int,
    streakDays: Int,
    compact: Boolean = false
) {
    val palette = LocalFocusPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) 2.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        Text(
            text = "Today",
            style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelLarge,
            color = palette.textSecondary
        )
        Text(
            text = formattedDate,
            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
            color = palette.textPrimary
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.accentSoft,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 10.dp else 12.dp,
                        vertical = if (compact) 4.dp else 6.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(if (compact) 13.dp else 15.dp)
                    )
                    Text(
                        text = "$completionPercent% Done",
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = palette.cardSurfaceStrong,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 10.dp else 12.dp,
                        vertical = if (compact) 4.dp else 6.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = FocusColors.PriorityMedium,
                        modifier = Modifier.size(if (compact) 13.dp else 15.dp)
                    )
                    Text(
                        text = "${streakDays}d streak",
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun CarryOverBanner(
    count: Int,
    onCarryOver: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalFocusPalette.current
    FocusCard(
        cornerRadius = 16.dp,
        containerColor = palette.cardSurfaceStrong,
        borderColor = palette.accent.copy(alpha = 0.7f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (count == 1) "1 unfinished task from yesterday" else "$count unfinished tasks from yesterday",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onCarryOver,
                shape = RoundedCornerShape(12.dp),
                color = palette.accent
            ) {
                Text(
                    text = "Carry Over",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyTasksCard(onAddFirstTask: () -> Unit) {
    val palette = LocalFocusPalette.current
    FocusCard(
        cornerRadius = 20.dp,
        onClick = onAddFirstTask,
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = palette.textPrimary
                )
            }
            Text(
                text = "A calm, clear slate for today",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Tap + to add your priorities or set recurring daily habits.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
fun TaskCard(
    item: TaskWithDetails,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleTask: (Boolean) -> Unit,
    onToggleSubtask: (Long, Boolean) -> Unit,
    onCardClick: () -> Unit,
    onQuickPlay: () -> Unit,
    compact: Boolean = false
) {
    val palette = LocalFocusPalette.current
    val task = item.task
    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> FocusColors.PriorityHigh
        TaskPriority.MEDIUM -> FocusColors.PriorityMedium
        TaskPriority.LOW -> FocusColors.PriorityLow
    }
    val categoryColor = item.category?.let { parseHexColor(it.colorHex, palette.accent) } ?: palette.accent

    FocusCard(
        cornerRadius = if (compact) 14.dp else 18.dp,
        onClick = if (compact) null else onCardClick,
        contentPadding = PaddingValues(
            horizontal = if (compact) 11.dp else 14.dp,
            vertical = if (compact) 9.dp else 13.dp
        )
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Checkbox
                Box(
                    modifier = Modifier
                        .size(if (compact) 20.dp else 24.dp)
                        .clip(CircleShape)
                        .background(if (task.isCompleted) palette.accent else Color.Transparent)
                        .border(
                            width = 1.8.dp,
                            color = if (task.isCompleted) palette.accent else palette.textSecondary.copy(alpha = 0.55f),
                            shape = CircleShape
                        )
                        .then(
                            if (compact) Modifier else Modifier.clickable { onToggleTask(!task.isCompleted) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = palette.onAccent,
                            modifier = Modifier.size(if (compact) 13.dp else 15.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(if (compact) 10.dp else 12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = task.title,
                        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (task.isCompleted) palette.textSecondary else palette.textPrimary,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Metadata Pills Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Priority badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(priorityColor.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(priorityColor)
                            )
                            Text(
                                text = task.priority.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = if (compact) 9.sp else 11.sp,
                                color = palette.textPrimary
                            )
                        }

                        // Category pill
                        if (item.category != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(categoryColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(categoryColor)
                                )
                                Text(
                                    text = item.category.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = if (compact) 9.sp else 11.sp,
                                    color = palette.textPrimary
                                )
                            }
                        }

                        // Recurring badge
                        if (task.isRecurring) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = "Recurring",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(11.dp)
                                )
                                if (!compact) {
                                    Text(
                                        text = "Repeat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }

                        // Pomodoro progress counter
                        if (task.estimatedPomodoros > 0 || task.completedPomodoros > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                val text = if (task.estimatedPomodoros > 0) {
                                    "${task.completedPomodoros}/${task.estimatedPomodoros}"
                                } else {
                                    "${task.completedPomodoros}"
                                }
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = if (compact) 9.sp else 11.sp,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }

                // Expand subtasks button if subtasks exist
                if (item.subtasks.isNotEmpty() && !compact) {
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle subtasks",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Quick-play button
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    onClick = onQuickPlay,
                    enabled = !compact,
                    shape = CircleShape,
                    color = palette.accentSoft,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Start focus timer",
                        tint = palette.textPrimary,
                        modifier = Modifier
                            .padding(if (compact) 5.dp else 7.dp)
                            .size(if (compact) 15.dp else 18.dp)
                    )
                }
            }

            if (item.subtasks.isNotEmpty() && !compact) {
                val doneSubs = item.subtasks.count { it.isCompleted }
                if (!isExpanded) {
                    Text(
                        text = "$doneSubs/${item.subtasks.size} subtasks",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier
                            .padding(start = 36.dp)
                            .clickable { onToggleExpand() }
                    )
                }
                AnimatedVisibility(visible = isExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 34.dp, top = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item.subtasks.forEach { subtask ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleSubtask(subtask.id, !subtask.isCompleted) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (subtask.isCompleted) palette.accent else Color.Transparent)
                                        .border(
                                            1.4.dp,
                                            if (subtask.isCompleted) palette.accent else palette.textSecondary.copy(alpha = 0.5f),
                                            RoundedCornerShape(5.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (subtask.isCompleted) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = palette.onAccent,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = subtask.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (subtask.isCompleted) palette.textSecondary else palette.textPrimary,
                                    textDecoration = if (subtask.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Realistic, scaled-down, non-interactive preview of the Tasks screen rendered
 * inside the Appearance Settings preview modal.
 */
@Composable
fun TasksPreviewContent(
    themeOption: FocusThemeOption,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val formattedDate = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
    val epochDay = today.toEpochDay()
    val sampleTasks = remember(epochDay) {
        listOf(
            TaskWithDetails(
                task = TaskEntity(
                    id = 1L,
                    title = "Deep work: Architecture notes",
                    dateEpochDay = epochDay,
                    isCompleted = true,
                    priority = TaskPriority.HIGH,
                    categoryId = 2L,
                    isRecurring = false,
                    estimatedPomodoros = 2,
                    completedPomodoros = 2
                ),
                category = CategoryEntity(2L, "Coding", "#9B8EC4"),
                subtasks = emptyList()
            ),
            TaskWithDetails(
                task = TaskEntity(
                    id = 2L,
                    title = "Read 25 pages of Design Systems",
                    dateEpochDay = epochDay,
                    isCompleted = true,
                    priority = TaskPriority.MEDIUM,
                    categoryId = 3L,
                    isRecurring = true,
                    repeatDaysMask = WeekdayMask.EVERY_DAY,
                    estimatedPomodoros = 1,
                    completedPomodoros = 1
                ),
                category = CategoryEntity(3L, "Reading", "#E8997B"),
                subtasks = emptyList()
            ),
            TaskWithDetails(
                task = TaskEntity(
                    id = 3L,
                    title = "Prepare study summary cards",
                    dateEpochDay = epochDay,
                    isCompleted = false,
                    priority = TaskPriority.LOW,
                    categoryId = 1L,
                    isRecurring = false,
                    estimatedPomodoros = 3,
                    completedPomodoros = 1
                ),
                category = CategoryEntity(1L, "Study", "#7EA8C9"),
                subtasks = listOf(
                    SubtaskEntity(1L, 3L, "Outline chapters", true),
                    SubtaskEntity(2L, 3L, "Review key terms", false)
                )
            )
        )
    }

    FocusFlowTheme(themeOption = themeOption) {
        val palette = LocalFocusPalette.current
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.background)
                .border(1.dp, palette.cardBorder, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TasksHeader(
                    formattedDate = formattedDate,
                    completionPercent = 67,
                    streakDays = 5,
                    compact = true
                )

                sampleTasks.forEach { sample ->
                    TaskCard(
                        item = sample,
                        isExpanded = false,
                        onToggleExpand = {},
                        onToggleTask = {},
                        onToggleSubtask = { _, _ -> },
                        onCardClick = {},
                        onQuickPlay = {},
                        compact = true
                    )
                }

                // Mini bottom bar preview
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardSurfaceStrong,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("Tasks", "Pomodoro", "Stats", "Settings").forEachIndexed { idx, label ->
                            val active = idx == 0
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) palette.accentSoft else Color.Transparent
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) palette.textPrimary else palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Mini FAB preview
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 52.dp)
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(palette.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = palette.onAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
