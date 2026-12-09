package com.example.focusflow.ui.stats

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.focusflow.ui.components.FocusCard
import com.example.focusflow.ui.theme.LocalFocusPalette
import com.example.focusflow.ui.theme.parseHexColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalFocusPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showBackupDialog by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = viewModel.exportJsonBackup()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open output stream")
                    }
                }
                viewModel.setBackupMessage(
                    if (result.isSuccess) "JSON backup exported successfully."
                    else "Export failed: ${result.exceptionOrNull()?.message ?: "Unknown error"}"
                )
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Unable to read selected file")
                    }
                    viewModel.importJsonBackup(json)
                }
                viewModel.setBackupMessage(
                    if (result.isSuccess) "JSON backup restored successfully."
                    else "Import failed: ${result.exceptionOrNull()?.message ?: "Invalid backup file"}"
                )
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val csv = viewModel.exportCsvReport()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open output stream")
                    }
                }
                viewModel.setBackupMessage(
                    if (result.isSuccess) "CSV report exported successfully."
                    else "CSV export failed: ${result.exceptionOrNull()?.message ?: "Unknown error"}"
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header with backup/export action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Analytics",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                Text(
                    text = "Your Progress",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
            }
            Surface(
                onClick = { showBackupDialog = true },
                shape = RoundedCornerShape(14.dp),
                color = palette.cardSurfaceStrong,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Backup,
                    contentDescription = "Backup and Export",
                    tint = palette.textPrimary,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Backup status message banner
        if (state.backupStatusMessage != null) {
            FocusCard(
                cornerRadius = 14.dp,
                containerColor = palette.cardSurfaceStrong,
                borderColor = palette.accent,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.backupStatusMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.setBackupMessage(null) },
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

        // Top Segmented Control: Tasks % vs Focus Time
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
                StatsTab.entries.forEach { tab ->
                    val selected = state.selectedTab == tab
                    Surface(
                        onClick = { viewModel.selectTab(tab) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) palette.accent else Color.Transparent
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.onAccent else palette.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Shared Timeframe Filter Pills: 1W, 1M, 3M, 1Y
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatsTimeframe.entries.forEach { tf ->
                val selected = state.timeframe == tf
                Surface(
                    onClick = { viewModel.selectTimeframe(tf) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) palette.accentSoft else palette.cardSurface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) palette.accent else palette.cardBorder
                    )
                ) {
                    Text(
                        text = tf.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }

        if (state.selectedTab == StatsTab.TASKS) {
            TasksAnalyticsContent(state = state)
        } else {
            FocusTimeAnalyticsContent(state = state)
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showBackupDialog) {
        BackupExportDialog(
            onDismiss = { showBackupDialog = false },
            onExportJson = {
                showBackupDialog = false
                exportJsonLauncher.launch("focusflow_backup_${LocalDate.now()}.json")
            },
            onImportJson = {
                showBackupDialog = false
                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onExportCsv = {
                showBackupDialog = false
                exportCsvLauncher.launch("focusflow_report_${LocalDate.now()}.csv")
            }
        )
    }
}

@Composable
private fun TasksAnalyticsContent(state: StatsUiState) {
    val palette = LocalFocusPalette.current

    FocusCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Daily Task Completion",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            SmoothLineChart(
                points = state.taskChartPoints,
                fixedMaxValue = 100f,
                yAxisLabels = { listOf("100%", "50%", "0%") }
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatSummaryCard(
            title = "Avg Completion",
            value = "${state.averageCompletionPercent}%",
            modifier = Modifier.weight(1f)
        )
        StatSummaryCard(
            title = "Current Streak",
            value = "${state.currentStreakDays}d",
            modifier = Modifier.weight(1f)
        )
    }

    StatSummaryCard(
        title = "Best Day",
        value = state.bestTaskDayText,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun FocusTimeAnalyticsContent(state: StatsUiState) {
    val palette = LocalFocusPalette.current

    // Hero Metric: Exact Xh Ym Zs
    FocusCard(
        cornerRadius = 20.dp,
        containerColor = palette.cardSurfaceStrong,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Completed Focus Time (${state.timeframe.label})",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            Text(
                text = StatsViewModel.formatXhYmZs(state.totalFocusSeconds),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
        }
    }

    // Focus Time Line Chart
    FocusCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Focus Duration Trend",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            SmoothLineChart(
                points = state.focusChartPoints,
                fixedMaxValue = null,
                yAxisLabels = { maxSec ->
                    val maxL = maxSec.toLong()
                    listOf(
                        StatsViewModel.formatCompactDuration(maxL),
                        StatsViewModel.formatCompactDuration(maxL / 2L),
                        "0s"
                    )
                }
            )
        }
    }

    // Smart Summary Cards: Daily Avg, Longest Day, Peak Time of Day
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatSummaryCard(
            title = "Daily Avg",
            value = StatsViewModel.formatCompactDuration(state.dailyAverageFocusSeconds),
            modifier = Modifier.weight(1f)
        )
        StatSummaryCard(
            title = "Peak Time",
            value = state.peakTimeOfDayText,
            modifier = Modifier.weight(1f)
        )
    }

    StatSummaryCard(
        title = "Longest Day",
        value = state.longestFocusDayText,
        modifier = Modifier.fillMaxWidth()
    )

    // Discipline / Completion Rate Card
    FocusCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Session Discipline",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            val totalAttempts = state.completedSessionsCount + state.abandonedSessionsCount
            val rateHeadline = if (totalAttempts == 0) {
                "No sessions recorded yet"
            } else {
                "${state.completionRatePercent}% Completion Rate — ${state.completedSessionsCount} completed, ${state.abandonedSessionsCount} abandoned"
            }
            Text(
                text = rateHeadline,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Abandoned sessions are excluded from total focus time and charts.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
    }

    // Category Breakdown
    FocusCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Category Breakdown",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            if (state.categoryBreakdown.isEmpty()) {
                Text(
                    text = "Complete a focus session to see how your time distributes across categories.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            } else {
                state.categoryBreakdown.forEach { item ->
                    val barColor = parseHexColor(item.colorHex, palette.accent)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                                Text(
                                    text = item.categoryName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary
                                )
                            }
                            Text(
                                text = "${StatsViewModel.formatCompactDuration(item.durationSeconds)} (${(item.ratio * 100f).roundToInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(palette.cardBorder.copy(alpha = 0.08f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(item.ratio.coerceIn(0.03f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }

    // Activity Heatmap
    FocusCard(
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        ActivityHeatmapGrid(cells = state.heatmapCells)
    }
}

@Composable
private fun StatSummaryCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    FocusCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BackupExportDialog(
    onDismiss: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportCsv: () -> Unit
) {
    val palette = LocalFocusPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "Backup & Export",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Save or restore all tasks, focus history, and settings locally using your device storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                BackupActionCard(
                    icon = Icons.Rounded.Upload,
                    title = "Export JSON Backup",
                    subtitle = "Full backup of all tables & preferences",
                    onClick = onExportJson
                )
                BackupActionCard(
                    icon = Icons.Rounded.Download,
                    title = "Import JSON Backup",
                    subtitle = "Restore data from a saved JSON file",
                    onClick = onImportJson
                )
                BackupActionCard(
                    icon = Icons.Rounded.TableChart,
                    title = "Export CSV",
                    subtitle = "Spreadsheet of tasks & completed sessions",
                    onClick = onExportCsv
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.textPrimary)
            }
        }
    )
}

@Composable
private fun BackupActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalFocusPalette.current
    FocusCard(
        cornerRadius = 14.dp,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }
    }
}
