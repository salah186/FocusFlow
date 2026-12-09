package com.example.focusflow.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.data.local.CategoryEntity
import com.example.focusflow.data.local.DailyTaskStatEntity
import com.example.focusflow.data.local.PomodoroSessionEntity
import com.example.focusflow.data.local.SessionStatus
import com.example.focusflow.data.repository.FocusFlowRepository
import com.example.focusflow.ui.tasks.TasksViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

enum class StatsTab(val label: String) {
    TASKS("Tasks %"),
    FOCUS_TIME("Focus Time")
}

enum class StatsTimeframe(val label: String, val days: Int) {
    ONE_WEEK("1W", 7),
    ONE_MONTH("1M", 30),
    THREE_MONTHS("3M", 90),
    ONE_YEAR("1Y", 365)
}

data class DailyChartPoint(
    val epochDay: Long,
    val label: String,
    val value: Float,
    val formattedValue: String
)

data class CategoryBreakdownItem(
    val categoryName: String,
    val colorHex: String,
    val durationSeconds: Long,
    val ratio: Float
)

data class HeatmapDayCell(
    val epochDay: Long,
    val dateLabel: String,
    val durationSeconds: Long,
    val isInRange: Boolean
)

data class StatsUiState(
    val selectedTab: StatsTab = StatsTab.TASKS,
    val timeframe: StatsTimeframe = StatsTimeframe.ONE_MONTH,

    // View A: Tasks %
    val taskChartPoints: List<DailyChartPoint> = emptyList(),
    val averageCompletionPercent: Int = 0,
    val currentStreakDays: Int = 0,
    val bestTaskDayText: String = "—",

    // View B: Focus Time (Strictly COMPLETED sessions only for durations)
    val totalFocusSeconds: Long = 0L,
    val focusChartPoints: List<DailyChartPoint> = emptyList(),
    val dailyAverageFocusSeconds: Long = 0L,
    val longestFocusDayText: String = "—",
    val peakTimeOfDayText: String = "—",
    val completedSessionsCount: Int = 0,
    val abandonedSessionsCount: Int = 0,
    val completionRatePercent: Int = 0,
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val heatmapCells: List<HeatmapDayCell> = emptyList(),

    val backupStatusMessage: String? = null
)

class StatsViewModel(
    private val repository: FocusFlowRepository
) : ViewModel() {

    private val selectedTab = MutableStateFlow(StatsTab.TASKS)
    private val selectedTimeframe = MutableStateFlow(StatsTimeframe.ONE_MONTH)
    private val backupMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<StatsUiState> = combine(
        selectedTab,
        selectedTimeframe,
        repository.observeAllDailyStats(),
        repository.observeAllSessions(),
        repository.observeCategories(),
        backupMessage
    ) { values ->
        val tab = values[0] as StatsTab
        val timeframe = values[1] as StatsTimeframe
        @Suppress("UNCHECKED_CAST")
        val allStats = values[2] as List<DailyTaskStatEntity>
        @Suppress("UNCHECKED_CAST")
        val allSessions = values[3] as List<PomodoroSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = values[4] as List<CategoryEntity>
        val msg = values[5] as String?

        buildStatsState(
            tab = tab,
            timeframe = timeframe,
            allStats = allStats,
            allSessions = allSessions,
            categories = categories,
            backupMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState()
    )

    fun selectTab(tab: StatsTab) {
        selectedTab.value = tab
    }

    fun selectTimeframe(timeframe: StatsTimeframe) {
        selectedTimeframe.value = timeframe
    }

    fun setBackupMessage(message: String?) {
        backupMessage.value = message
    }

    suspend fun exportJsonBackup(): String = repository.exportJsonBackup()

    suspend fun importJsonBackup(jsonString: String) = repository.importJsonBackup(jsonString)

    suspend fun exportCsvReport(): String = repository.exportCsvReport()

    private fun buildStatsState(
        tab: StatsTab,
        timeframe: StatsTimeframe,
        allStats: List<DailyTaskStatEntity>,
        allSessions: List<PomodoroSessionEntity>,
        categories: List<CategoryEntity>,
        backupMessage: String?
    ): StatsUiState {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayEpoch = today.toEpochDay()
        val startDate = today.minusDays((timeframe.days - 1).toLong())
        val startEpoch = startDate.toEpochDay()
        val dateFmt = DateTimeFormatter.ofPattern("MMM d")

        // Tasks % calculations
        val statsByDay = allStats.associateBy { it.dateEpochDay }
        val taskPoints = (0 until timeframe.days).map { offset ->
            val day = startDate.plusDays(offset.toLong())
            val epoch = day.toEpochDay()
            val stat = statsByDay[epoch]
            val pct = if (stat != null && stat.totalTasks > 0) stat.completionPercent.coerceIn(0f, 100f) else 0f
            DailyChartPoint(
                epochDay = epoch,
                label = day.format(dateFmt),
                value = pct,
                formattedValue = "${pct.roundToInt()}%"
            )
        }

        val activeTaskDays = allStats.filter { it.dateEpochDay in startEpoch..todayEpoch && it.totalTasks > 0 }
        val avgCompletion = if (activeTaskDays.isEmpty()) {
            0
        } else {
            activeTaskDays.map { it.completionPercent }.average().roundToInt()
        }
        val currentStreak = TasksViewModel.computeCurrentStreak(allStats, todayEpoch)
        val bestTaskStat = activeTaskDays.maxWithOrNull(
            compareBy<DailyTaskStatEntity> { it.completionPercent }.thenBy { it.completedTasks }
        )
        val bestTaskDayText = if (bestTaskStat != null) {
            val d = LocalDate.ofEpochDay(bestTaskStat.dateEpochDay).format(dateFmt)
            "$d (${bestTaskStat.completionPercent.roundToInt()}%)"
        } else {
            "—"
        }

        // Focus Time calculations (STRICTLY exclude ABANDONED seconds)
        val sessionsInRange = allSessions.filter { session ->
            val sessionDate = Instant.ofEpochMilli(session.startedAtMillis).atZone(zone).toLocalDate()
            val epoch = sessionDate.toEpochDay()
            epoch in startEpoch..todayEpoch
        }
        val completedSessions = sessionsInRange.filter { it.status == SessionStatus.COMPLETED }
        val abandonedCount = sessionsInRange.count { it.status == SessionStatus.ABANDONED }
        val totalAttempts = completedSessions.size + abandonedCount
        val completionRate = if (totalAttempts == 0) {
            0
        } else {
            ((completedSessions.size * 100f) / totalAttempts.toFloat()).roundToInt()
        }

        val totalFocusSeconds = completedSessions.sumOf { it.durationSeconds }
        val secondsByDay = completedSessions.groupBy { session ->
            Instant.ofEpochMilli(session.startedAtMillis).atZone(zone).toLocalDate().toEpochDay()
        }.mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

        val focusPoints = (0 until timeframe.days).map { offset ->
            val day = startDate.plusDays(offset.toLong())
            val epoch = day.toEpochDay()
            val secs = secondsByDay[epoch] ?: 0L
            DailyChartPoint(
                epochDay = epoch,
                label = day.format(dateFmt),
                value = secs.toFloat(),
                formattedValue = formatXhYmZs(secs)
            )
        }

        val dailyAvgSeconds = if (timeframe.days > 0) totalFocusSeconds / timeframe.days else 0L
        val longestEntry = secondsByDay.maxByOrNull { it.value }
        val longestDayText = if (longestEntry != null && longestEntry.value > 0L) {
            val d = LocalDate.ofEpochDay(longestEntry.key).format(dateFmt)
            "$d (${formatCompactDuration(longestEntry.value)})"
        } else {
            "—"
        }

        val secondsByHour = completedSessions.groupBy { session ->
            Instant.ofEpochMilli(session.startedAtMillis).atZone(zone).hour
        }.mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
        val peakHour = secondsByHour.maxByOrNull { it.value }?.key
        val peakTimeText = if (peakHour != null) formatHourBucket(peakHour) else "—"

        // Category breakdown
        val categoryMap = categories.associateBy { it.id }
        val breakdown = if (totalFocusSeconds > 0L) {
            completedSessions
                .groupBy { it.categoryId }
                .map { (catId, list) ->
                    val secs = list.sumOf { it.durationSeconds }
                    val cat = catId?.let { categoryMap[it] }
                    CategoryBreakdownItem(
                        categoryName = cat?.name ?: "Uncategorized",
                        colorHex = cat?.colorHex ?: "#9E9E9E",
                        durationSeconds = secs,
                        ratio = (secs.toFloat() / totalFocusSeconds.toFloat()).coerceIn(0f, 1f)
                    )
                }
                .sortedByDescending { it.durationSeconds }
        } else {
            emptyList()
        }

        // GitHub-style heatmap grid aligned to Monday..Sunday columns
        val allCompletedByDay = allSessions
            .filter { it.status == SessionStatus.COMPLETED }
            .groupBy { Instant.ofEpochMilli(it.startedAtMillis).atZone(zone).toLocalDate().toEpochDay() }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

        val heatmapRangeStart = if (timeframe == StatsTimeframe.ONE_WEEK) {
            today.minusWeeks(11)
        } else {
            startDate
        }
        val mondayOffset = (heatmapRangeStart.dayOfWeek.value - 1).toLong()
        val gridStart = heatmapRangeStart.minusDays(mondayOffset)
        val sundayOffset = (7 - today.dayOfWeek.value).toLong()
        val gridEnd = today.plusDays(sundayOffset)
        val totalGridDays = (gridEnd.toEpochDay() - gridStart.toEpochDay() + 1).toInt()
        val heatmapCells = (0 until totalGridDays).map { i ->
            val d = gridStart.plusDays(i.toLong())
            val epoch = d.toEpochDay()
            val inRange = !d.isBefore(heatmapRangeStart) && !d.isAfter(today)
            HeatmapDayCell(
                epochDay = epoch,
                dateLabel = d.format(dateFmt),
                durationSeconds = if (inRange) (allCompletedByDay[epoch] ?: 0L) else 0L,
                isInRange = inRange
            )
        }

        return StatsUiState(
            selectedTab = tab,
            timeframe = timeframe,
            taskChartPoints = taskPoints,
            averageCompletionPercent = avgCompletion,
            currentStreakDays = currentStreak,
            bestTaskDayText = bestTaskDayText,
            totalFocusSeconds = totalFocusSeconds,
            focusChartPoints = focusPoints,
            dailyAverageFocusSeconds = dailyAvgSeconds,
            longestFocusDayText = longestDayText,
            peakTimeOfDayText = peakTimeText,
            completedSessionsCount = completedSessions.size,
            abandonedSessionsCount = abandonedCount,
            completionRatePercent = completionRate,
            categoryBreakdown = breakdown,
            heatmapCells = heatmapCells,
            backupStatusMessage = backupMessage
        )
    }

    companion object {
        fun formatXhYmZs(totalSeconds: Long): String {
            val safe = totalSeconds.coerceAtLeast(0L)
            val h = safe / 3600L
            val m = (safe % 3600L) / 60L
            val s = safe % 60L
            return "${h}h ${m}m ${s}s"
        }

        fun formatCompactDuration(totalSeconds: Long): String {
            val safe = totalSeconds.coerceAtLeast(0L)
            val h = safe / 3600L
            val m = (safe % 3600L) / 60L
            val s = safe % 60L
            return when {
                h > 0 -> "${h}h ${m}m"
                m > 0 -> "${m}m ${s}s"
                else -> "${s}s"
            }
        }

        private fun formatHourBucket(hour24: Int): String {
            val start = format12h(hour24)
            val end = format12h((hour24 + 1) % 24)
            return "$start – $end"
        }

        private fun format12h(hour24: Int): String {
            val h = hour24 % 12
            val display = if (h == 0) 12 else h
            val suffix = if (hour24 < 12) "AM" else "PM"
            return "$display$suffix"
        }

        fun factory(repository: FocusFlowRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StatsViewModel(repository) as T
                }
            }
    }
}
