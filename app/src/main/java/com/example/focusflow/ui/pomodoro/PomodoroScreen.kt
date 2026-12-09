package com.example.focusflow.ui.pomodoro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.focusflow.data.local.CategoryEntity
import com.example.focusflow.data.local.TaskWithDetails
import com.example.focusflow.data.local.TimerMode
import com.example.focusflow.data.local.TimerPhase
import com.example.focusflow.ui.components.FocusCard
import com.example.focusflow.ui.theme.FocusColors
import com.example.focusflow.ui.theme.LocalFocusPalette
import com.example.focusflow.ui.theme.parseHexColor

@Composable
fun PomodoroScreen(
    viewModel: PomodoroViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val timer = state.timer
    val palette = LocalFocusPalette.current
    var showLinkSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Segmented Mode Toggle: Pomodoro vs Stopwatch
        SegmentedModeToggle(
            selectedMode = timer.mode,
            enabled = !timer.isActiveSession,
            onSelectMode = viewModel::selectMode
        )

        // Selectable Linked Task / Category Chip
        LinkedTargetChip(
            taskTitle = state.linkedTaskTitle,
            category = state.linkedCategory,
            onClick = { showLinkSheet = true }
        )

        // Transient status feedback banner
        if (timer.statusBanner != null) {
            FocusCard(
                cornerRadius = 14.dp,
                containerColor = palette.cardSurfaceStrong,
                borderColor = palette.accent.copy(alpha = 0.7f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = timer.statusBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = viewModel::clearStatusBanner,
                        modifier = Modifier.size(24.dp)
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

        // Phase switcher when idle in Pomodoro mode
        if (timer.mode == TimerMode.POMODORO && !timer.isActiveSession) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PhasePill(
                    label = "Focus (${timer.focusMinutes}m)",
                    selected = timer.phase == TimerPhase.FOCUS,
                    onClick = { viewModel.selectPhase(TimerPhase.FOCUS) }
                )
                PhasePill(
                    label = "Rest (${timer.restMinutes}m)",
                    selected = timer.phase == TimerPhase.REST,
                    onClick = { viewModel.selectPhase(TimerPhase.REST) }
                )
            }
        }

        // Large Circular Progress Timer
        Box(
            modifier = Modifier
                .size(258.dp)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            val ringColor = when {
                timer.isInOvertime -> FocusColors.PriorityMedium
                timer.phase == TimerPhase.REST && timer.mode == TimerMode.POMODORO -> FocusColors.Success
                else -> palette.accent
            }
            val trackColor = palette.cardBorder.copy(alpha = 0.14f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 14.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(
                    (size.width - diameter) / 2f,
                    (size.height - diameter) / 2f
                )
                val arcSize = Size(diameter, diameter)

                // Soft filled interior
                drawCircle(
                    color = palette.cardSurface,
                    radius = diameter / 2f
                )

                // Track
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Progress arc
                val sweep = (timer.progress * 360f).coerceIn(0f, 360f)
                if (sweep > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.accentSoft
                ) {
                    Text(
                        text = timer.phaseLabel,
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.2.sp,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = timer.formattedTime,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = if (timer.mode == TimerMode.STOPWATCH) 38.sp else 46.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary
                )
                if (timer.mode == TimerMode.POMODORO && timer.isInOvertime) {
                    Text(
                        text = "Target ${timer.focusMinutes}m reached",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // Primary Controls
        TimerControlsRow(
            isRunning = timer.isRunning,
            isPaused = timer.isPaused,
            mode = timer.mode,
            isRestPhase = timer.phase == TimerPhase.REST,
            isInOvertime = timer.isInOvertime,
            elapsedSeconds = timer.elapsedSeconds,
            onStartOrResume = viewModel::startOrResume,
            onPause = viewModel::pause,
            onFinishAndSave = viewModel::finishAndSave,
            onAbandon = viewModel::abandonSession
        )

        // Strict logging note
        Text(
            text = "Only completed sessions are saved to your stats.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )

        // Pomodoro settings card (Quick-adjust durations + Overtime toggle)
        if (timer.mode == TimerMode.POMODORO) {
            FocusCard(
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    DurationStepperRow(
                        label = "Focus Duration",
                        minutes = timer.focusMinutes,
                        enabled = !timer.isActiveSession,
                        onAdjust = viewModel::adjustFocusMinutes
                    )
                    DurationStepperRow(
                        label = "Rest Duration",
                        minutes = timer.restMinutes,
                        enabled = !timer.isActiveSession,
                        onAdjust = viewModel::adjustRestMinutes
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow Overtime",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Count upward past 00:00 until Finish & Save",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = timer.allowOvertime,
                            onCheckedChange = viewModel::setAllowOvertime,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = palette.accent
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showLinkSheet) {
        LinkTaskOrCategorySheet(
            tasks = state.todayTasks,
            categories = state.categories,
            selectedTaskId = timer.linkedTaskId,
            selectedCategoryId = timer.linkedCategoryId,
            onDismiss = { showLinkSheet = false },
            onSelect = { taskId, categoryId ->
                viewModel.linkTask(taskId, categoryId)
                showLinkSheet = false
            }
        )
    }
}

@Composable
private fun SegmentedModeToggle(
    selectedMode: TimerMode,
    enabled: Boolean,
    onSelectMode: (TimerMode) -> Unit
) {
    val palette = LocalFocusPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                TimerMode.POMODORO to "Pomodoro",
                TimerMode.STOPWATCH to "Stopwatch"
            ).forEach { (mode, label) ->
                val selected = selectedMode == mode
                Surface(
                    onClick = { if (enabled) onSelectMode(mode) },
                    enabled = enabled || selected,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) palette.accent else Color.Transparent
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.onAccent else palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkedTargetChip(
    taskTitle: String?,
    category: CategoryEntity?,
    onClick: () -> Unit
) {
    val palette = LocalFocusPalette.current
    val catColor = category?.let { parseHexColor(it.colorHex, palette.accent) } ?: palette.accent
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = palette.cardSurfaceStrong,
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (category != null) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(catColor)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            val label = when {
                taskTitle != null -> taskTitle
                category != null -> "Category: ${category.name}"
                else -> "Link task or category"
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PhasePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalFocusPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) palette.accentSoft else palette.cardSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.accent else palette.cardBorder
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun TimerControlsRow(
    isRunning: Boolean,
    isPaused: Boolean,
    mode: TimerMode,
    isRestPhase: Boolean,
    isInOvertime: Boolean,
    elapsedSeconds: Long,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onFinishAndSave: () -> Unit,
    onAbandon: () -> Unit
) {
    val palette = LocalFocusPalette.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isRunning && !isPaused) {
            Button(
                onClick = onStartOrResume,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(52.dp)
            ) {
                Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (mode == TimerMode.POMODORO && isRestPhase) "Start Rest" else "Start Focus",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                Button(
                    onClick = if (isRunning) onPause else onStartOrResume,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRunning) "Pause" else "Resume",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                val showFinishAndSave = (mode == TimerMode.STOPWATCH && elapsedSeconds >= 1L) ||
                    (mode == TimerMode.POMODORO && isInOvertime)
                if (showFinishAndSave) {
                    Button(
                        onClick = onFinishAndSave,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FocusColors.Success,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Finish & Save",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            if (mode == TimerMode.POMODORO && isRestPhase) {
                OutlinedButton(
                    onClick = onAbandon,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.cardBorder)
                ) {
                    Text("Skip Rest", color = palette.textSecondary)
                }
            } else if (!isInOvertime) {
                OutlinedButton(
                    onClick = onAbandon,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, FocusColors.Danger.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        tint = FocusColors.Danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abandon", color = FocusColors.Danger)
                }
            }
        }
    }
}

@Composable
private fun DurationStepperRow(
    label: String,
    minutes: Int,
    enabled: Boolean,
    onAdjust: (Int) -> Unit
) {
    val palette = LocalFocusPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StepperChip(text = "-5", enabled = enabled) { onAdjust(-5) }
            StepperChip(icon = Icons.Rounded.Remove, enabled = enabled) { onAdjust(-1) }
            Text(
                text = "${minutes}m",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                modifier = Modifier.width(46.dp),
                textAlign = TextAlign.Center
            )
            StepperChip(icon = Icons.Rounded.Add, enabled = enabled) { onAdjust(1) }
            StepperChip(text = "+5", enabled = enabled) { onAdjust(5) }
        }
    }
}

@Composable
private fun StepperChip(
    text: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalFocusPalette.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) palette.background else palette.background.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (text != null) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) palette.textPrimary else palette.textSecondary
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) palette.textPrimary else palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkTaskOrCategorySheet(
    tasks: List<TaskWithDetails>,
    categories: List<CategoryEntity>,
    selectedTaskId: Long?,
    selectedCategoryId: Long?,
    onDismiss: () -> Unit,
    onSelect: (taskId: Long?, categoryId: Long?) -> Unit
) {
    val palette = LocalFocusPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Link Focus Session",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )

            Surface(
                onClick = { onSelect(null, null) },
                shape = RoundedCornerShape(14.dp),
                color = if (selectedTaskId == null && selectedCategoryId == null) palette.accentSoft else palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("General Focus (Unlinked)", style = MaterialTheme.typography.bodyLarge)
                    if (selectedTaskId == null && selectedCategoryId == null) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.textPrimary)
                    }
                }
            }

            if (tasks.isNotEmpty()) {
                Text(
                    text = "Today's Tasks",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                tasks.forEach { item ->
                    val isSelected = selectedTaskId == item.task.id
                    Surface(
                        onClick = { onSelect(item.task.id, item.task.categoryId) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) palette.accentSoft else palette.cardSurface,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.accent else palette.cardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.task.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.category != null) {
                                    Text(
                                        text = item.category.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.textPrimary)
                            }
                        }
                    }
                }
            }

            Text(
                text = "By Category Only",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            categories.forEach { category ->
                val isSelected = selectedTaskId == null && selectedCategoryId == category.id
                val dotColor = parseHexColor(category.colorHex, palette.accent)
                Surface(
                    onClick = { onSelect(null, category.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) palette.accentSoft else palette.cardSurface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.accent else palette.cardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(category.name, style = MaterialTheme.typography.bodyLarge)
                        }
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.textPrimary)
                        }
                    }
                }
            }
        }
    }
}
