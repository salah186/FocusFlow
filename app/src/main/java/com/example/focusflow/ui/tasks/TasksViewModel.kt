package com.example.focusflow.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.data.local.CategoryEntity
import com.example.focusflow.data.local.DailyTaskStatEntity
import com.example.focusflow.data.local.TaskPriority
import com.example.focusflow.data.local.TaskWithDetails
import com.example.focusflow.data.repository.FocusFlowRepository
import com.example.focusflow.data.repository.SubtaskDraft
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

data class TasksUiState(
    val todayEpochDay: Long = LocalDate.now().toEpochDay(),
    val formattedDate: String = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
    val tasks: List<TaskWithDetails> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val completionPercent: Int = 0,
    val streakDays: Int = 0,
    val uncarriedYesterdayCount: Int = 0,
    val showCarryOverBanner: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModel(
    private val repository: FocusFlowRepository
) : ViewModel() {

    private val todayEpochDayFlow = MutableStateFlow(LocalDate.now().toEpochDay())

    init {
        refreshToday()
    }

    fun refreshToday() {
        val currentEpoch = LocalDate.now().toEpochDay()
        todayEpochDayFlow.value = currentEpoch
        viewModelScope.launch {
            repository.syncDayState(currentEpoch)
        }
    }

    val uiState: StateFlow<TasksUiState> = todayEpochDayFlow
        .flatMapLatest { epochDay ->
            combine(
                repository.observeTasksForDate(epochDay),
                repository.observeCategories(),
                repository.observeUncarriedIncompleteTasks(epochDay),
                repository.observeAllDailyStats(),
                repository.userPreferences
            ) { tasks, categories, uncarriedYesterday, allStats, prefs ->
                val sortedTasks = tasks.sortedWith(
                    compareBy<TaskWithDetails> { it.task.isCompleted }
                        .thenBy { it.task.priority.sortOrder }
                        .thenByDescending { it.task.id }
                )
                val total = tasks.size
                val completed = tasks.count { it.task.isCompleted }
                val percent = if (total == 0) 0 else ((completed * 100f) / total).roundToInt()

                val streak = computeCurrentStreak(allStats, epochDay)
                val uncarriedCount = uncarriedYesterday.size
                val showBanner = uncarriedCount > 0 && prefs.dismissedCarryOverEpochDay != epochDay

                TasksUiState(
                    todayEpochDay = epochDay,
                    formattedDate = LocalDate.ofEpochDay(epochDay)
                        .format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                    tasks = sortedTasks,
                    categories = categories,
                    completionPercent = percent,
                    streakDays = streak,
                    uncarriedYesterdayCount = uncarriedCount,
                    showCarryOverBanner = showBanner
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TasksUiState()
        )

    fun toggleTaskCompleted(taskId: Long, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(taskId, isCompleted)
        }
    }

    fun toggleSubtaskCompleted(subtaskId: Long, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.toggleSubtaskCompleted(subtaskId, isCompleted)
        }
    }

    fun carryOverYesterdayTasks() {
        val epochDay = todayEpochDayFlow.value
        viewModelScope.launch {
            repository.carryOverYesterdayTasks(epochDay)
        }
    }

    fun dismissCarryOverBanner() {
        val epochDay = todayEpochDayFlow.value
        viewModelScope.launch {
            repository.dismissCarryOverForDay(epochDay)
        }
    }

    fun saveTask(
        editingTaskId: Long?,
        title: String,
        priority: TaskPriority,
        categoryId: Long,
        isRecurring: Boolean,
        repeatDaysMask: Int,
        estimatedPomodoros: Int,
        subtasks: List<SubtaskDraft>
    ) {
        val epochDay = todayEpochDayFlow.value
        viewModelScope.launch {
            repository.saveTask(
                editingTaskId = editingTaskId,
                title = title,
                dateEpochDay = epochDay,
                priority = priority,
                categoryId = categoryId,
                isRecurring = isRecurring,
                repeatDaysMask = repeatDaysMask,
                estimatedPomodoros = estimatedPomodoros,
                subtasks = subtasks
            )
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
        }
    }

    companion object {
        fun computeCurrentStreak(stats: List<DailyTaskStatEntity>, todayEpochDay: Long): Int {
            val activeDays = stats
                .filter { it.completedTasks > 0 }
                .map { it.dateEpochDay }
                .toHashSet()
            if (activeDays.isEmpty()) return 0

            var cursor = if (todayEpochDay in activeDays) {
                todayEpochDay
            } else if ((todayEpochDay - 1L) in activeDays) {
                todayEpochDay - 1L
            } else {
                return 0
            }

            var streak = 0
            while (cursor in activeDays) {
                streak++
                cursor--
            }
            return streak
        }

        fun factory(repository: FocusFlowRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TasksViewModel(repository) as T
                }
            }
    }
}
