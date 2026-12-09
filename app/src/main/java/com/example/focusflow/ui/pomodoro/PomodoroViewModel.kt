package com.example.focusflow.ui.pomodoro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.data.local.CategoryEntity
import com.example.focusflow.data.local.TaskWithDetails
import com.example.focusflow.data.local.TimerMode
import com.example.focusflow.data.local.TimerPhase
import com.example.focusflow.data.repository.FocusFlowRepository
import com.example.focusflow.timer.FocusTimerCoordinator
import com.example.focusflow.timer.TimerUiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class PomodoroScreenState(
    val timer: TimerUiState = TimerUiState(),
    val todayTasks: List<TaskWithDetails> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val linkedTaskTitle: String? = null,
    val linkedCategory: CategoryEntity? = null
)

class PomodoroViewModel(
    private val repository: FocusFlowRepository,
    private val timerCoordinator: FocusTimerCoordinator
) : ViewModel() {

    private val todayEpochDay = LocalDate.now().toEpochDay()

    val uiState: StateFlow<PomodoroScreenState> = combine(
        timerCoordinator.uiState,
        repository.observeTasksForDate(todayEpochDay),
        repository.observeCategories()
    ) { timerState, tasks, categories ->
        val linkedTask = timerState.linkedTaskId?.let { id ->
            tasks.firstOrNull { it.task.id == id }
        }
        val resolvedCategoryId = linkedTask?.task?.categoryId ?: timerState.linkedCategoryId
        val linkedCategory = resolvedCategoryId?.let { catId ->
            categories.firstOrNull { it.id == catId }
        }
        PomodoroScreenState(
            timer = timerState,
            todayTasks = tasks.sortedBy { it.task.isCompleted },
            categories = categories,
            linkedTaskTitle = linkedTask?.task?.title,
            linkedCategory = linkedCategory
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PomodoroScreenState()
    )

    fun selectMode(mode: TimerMode) = timerCoordinator.selectMode(mode)
    fun selectPhase(phase: TimerPhase) = timerCoordinator.selectPhase(phase)
    fun adjustFocusMinutes(delta: Int) = timerCoordinator.adjustFocusMinutes(delta)
    fun adjustRestMinutes(delta: Int) = timerCoordinator.adjustRestMinutes(delta)
    fun setAllowOvertime(allow: Boolean) = timerCoordinator.setAllowOvertime(allow)
    fun linkTask(taskId: Long?, categoryId: Long?) = timerCoordinator.linkTask(taskId, categoryId)
    fun startOrResume() = timerCoordinator.startOrResume()
    fun pause() = timerCoordinator.pause()
    fun finishAndSave() = timerCoordinator.finishAndSave()
    fun abandonSession() = timerCoordinator.abandonSession()
    fun clearStatusBanner() = timerCoordinator.clearStatusBanner()

    companion object {
        fun factory(
            repository: FocusFlowRepository,
            timerCoordinator: FocusTimerCoordinator
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PomodoroViewModel(repository, timerCoordinator) as T
            }
        }
    }
}
