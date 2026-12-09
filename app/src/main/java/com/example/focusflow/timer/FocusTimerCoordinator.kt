package com.example.focusflow.timer

import android.content.Context
import android.os.SystemClock
import com.example.focusflow.data.local.PersistedTimerSnapshot
import com.example.focusflow.data.local.PreferencesManager
import com.example.focusflow.data.local.SessionStatus
import com.example.focusflow.data.local.TimerMode
import com.example.focusflow.data.local.TimerPhase
import com.example.focusflow.data.repository.FocusFlowRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FocusTimerCoordinator(
    private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val repository: FocusFlowRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val stateMutex = Mutex()

    private var snapshot = PersistedTimerSnapshot()
    private var allowOvertime: Boolean = false
    private var defaultFocusMinutes: Int = 30
    private var defaultRestMinutes: Int = 5
    private var tickerJob: Job? = null

    private val _uiState = MutableStateFlow(TimerUiState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            val loaded = preferencesManager.loadTimerSnapshot()
            val prefs = preferencesManager.getUserPreferencesSnapshot()
            stateMutex.withLock {
                allowOvertime = prefs.allowOvertime
                defaultFocusMinutes = prefs.defaultFocusMinutes
                defaultRestMinutes = prefs.defaultRestMinutes
                snapshot = loaded
                reconcileRunningSnapshotLocked()
            }
            if (snapshot.isRunning) {
                startTicker()
                FocusTimerService.start(context)
            }

            preferencesManager.userPreferences.collectLatest { latestPrefs ->
                stateMutex.withLock {
                    allowOvertime = latestPrefs.allowOvertime
                    defaultFocusMinutes = latestPrefs.defaultFocusMinutes
                    defaultRestMinutes = latestPrefs.defaultRestMinutes
                    if (!snapshot.isRunning && !snapshot.isPaused) {
                        snapshot = snapshot.copy(
                            focusDurationSeconds = latestPrefs.defaultFocusMinutes * 60L,
                            restDurationSeconds = latestPrefs.defaultRestMinutes * 60L
                        )
                    }
                    emitUiStateLocked()
                }
            }
        }
    }

    private suspend fun reconcileRunningSnapshotLocked() {
        val elapsedMs = currentElapsedMsLocked()
        if (snapshot.isRunning && snapshot.mode == TimerMode.POMODORO) {
            val targetSec = if (snapshot.phase == TimerPhase.FOCUS) {
                snapshot.focusDurationSeconds
            } else {
                snapshot.restDurationSeconds
            }
            val targetMs = targetSec * 1000L
            if (elapsedMs >= targetMs) {
                if (snapshot.phase == TimerPhase.FOCUS && !allowOvertime) {
                    completePomodoroFocusLocked(targetSec)
                    return
                } else if (snapshot.phase == TimerPhase.REST) {
                    completeRestPhaseLocked()
                    return
                }
            }
        }
        emitUiStateLocked()
    }

    fun selectMode(mode: TimerMode) {
        scope.launch {
            stateMutex.withLock {
                if (snapshot.isRunning || snapshot.isPaused || snapshot.mode == mode) return@withLock
                snapshot = snapshot.copy(
                    mode = mode,
                    phase = TimerPhase.FOCUS,
                    accumulatedElapsedMs = 0L,
                    lastResumedElapsedRealtimeMs = 0L,
                    lastResumedWallClockMs = 0L,
                    sessionStartedAtMillis = 0L
                )
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked(statusBanner = null)
            }
        }
    }

    fun selectPhase(phase: TimerPhase) {
        scope.launch {
            stateMutex.withLock {
                if (snapshot.isRunning || snapshot.isPaused || snapshot.mode != TimerMode.POMODORO) return@withLock
                snapshot = snapshot.copy(
                    phase = phase,
                    accumulatedElapsedMs = 0L
                )
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked(statusBanner = null)
            }
        }
    }

    fun adjustFocusMinutes(deltaMinutes: Int) {
        scope.launch {
            var newMinutes: Int? = null
            stateMutex.withLock {
                if (snapshot.isRunning || snapshot.isPaused) return@withLock
                val current = (snapshot.focusDurationSeconds / 60L).toInt()
                val updated = (current + deltaMinutes).coerceIn(1, 180)
                newMinutes = updated
                snapshot = snapshot.copy(focusDurationSeconds = updated * 60L)
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked(statusBanner = null)
            }
            newMinutes?.let { preferencesManager.setDefaultFocusMinutes(it) }
        }
    }

    fun adjustRestMinutes(deltaMinutes: Int) {
        scope.launch {
            var newMinutes: Int? = null
            stateMutex.withLock {
                if (snapshot.isRunning || snapshot.isPaused) return@withLock
                val current = (snapshot.restDurationSeconds / 60L).toInt()
                val updated = (current + deltaMinutes).coerceIn(1, 60)
                newMinutes = updated
                snapshot = snapshot.copy(restDurationSeconds = updated * 60L)
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked(statusBanner = null)
            }
            newMinutes?.let { preferencesManager.setDefaultRestMinutes(it) }
        }
    }

    fun setAllowOvertime(allow: Boolean) {
        scope.launch {
            preferencesManager.setAllowOvertime(allow)
            stateMutex.withLock {
                allowOvertime = allow
                if (snapshot.isRunning &&
                    snapshot.mode == TimerMode.POMODORO &&
                    snapshot.phase == TimerPhase.FOCUS &&
                    !allow
                ) {
                    val targetSec = snapshot.focusDurationSeconds
                    if (currentElapsedMsLocked() >= targetSec * 1000L) {
                        completePomodoroFocusLocked(targetSec)
                        return@withLock
                    }
                }
                emitUiStateLocked()
            }
        }
    }

    fun linkTask(taskId: Long?, categoryId: Long?) {
        scope.launch {
            stateMutex.withLock {
                snapshot = snapshot.copy(
                    linkedTaskId = taskId,
                    linkedCategoryId = categoryId
                )
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked()
            }
        }
    }

    fun linkTaskAndOpenFocus(taskId: Long, categoryId: Long?) {
        scope.launch {
            stateMutex.withLock {
                if (snapshot.isRunning || snapshot.isPaused) {
                    snapshot = snapshot.copy(
                        linkedTaskId = taskId,
                        linkedCategoryId = categoryId
                    )
                } else {
                    snapshot = snapshot.copy(
                        mode = TimerMode.POMODORO,
                        phase = TimerPhase.FOCUS,
                        linkedTaskId = taskId,
                        linkedCategoryId = categoryId,
                        accumulatedElapsedMs = 0L
                    )
                }
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked(statusBanner = null)
            }
        }
    }

    fun startOrResume() {
        scope.launch {
            var shouldStartService = false
            stateMutex.withLock {
                if (snapshot.isRunning) return@withLock
                val nowRealtime = SystemClock.elapsedRealtime()
                val nowWall = System.currentTimeMillis()
                val sessionStart = if (snapshot.isPaused && snapshot.sessionStartedAtMillis > 0L) {
                    snapshot.sessionStartedAtMillis
                } else {
                    nowWall
                }
                snapshot = snapshot.copy(
                    isRunning = true,
                    isPaused = false,
                    lastResumedElapsedRealtimeMs = nowRealtime,
                    lastResumedWallClockMs = nowWall,
                    sessionStartedAtMillis = sessionStart
                )
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked(statusBanner = null)
                shouldStartService = true
            }
            if (shouldStartService) {
                startTicker()
                FocusTimerService.start(context)
            }
        }
    }

    fun pause() {
        scope.launch {
            stateMutex.withLock {
                if (!snapshot.isRunning) return@withLock
                val totalElapsed = currentElapsedMsLocked()
                snapshot = snapshot.copy(
                    isRunning = false,
                    isPaused = true,
                    accumulatedElapsedMs = totalElapsed,
                    lastResumedElapsedRealtimeMs = 0L,
                    lastResumedWallClockMs = 0L
                )
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked()
            }
            tickerJob?.cancel()
            tickerJob = null
            FocusTimerService.stop(context)
        }
    }

    fun finishAndSave() {
        scope.launch {
            stateMutex.withLock {
                if (!snapshot.isRunning && !snapshot.isPaused) return@withLock
                val elapsedSeconds = (currentElapsedMsLocked() / 1000L).coerceAtLeast(1L)
                val startedAt = snapshot.sessionStartedAtMillis.takeIf { it > 0L }
                    ?: (System.currentTimeMillis() - elapsedSeconds * 1000L)
                val endedAt = System.currentTimeMillis()
                val mode = snapshot.mode

                if (mode == TimerMode.POMODORO && snapshot.phase == TimerPhase.REST) {
                    completeRestPhaseLocked()
                    return@withLock
                }

                repository.logFocusSession(
                    taskId = snapshot.linkedTaskId,
                    categoryId = snapshot.linkedCategoryId,
                    mode = mode,
                    durationSeconds = elapsedSeconds,
                    status = SessionStatus.COMPLETED,
                    startedAtMillis = startedAt,
                    endedAtMillis = endedAt
                )

                val nextPhase = if (mode == TimerMode.POMODORO) TimerPhase.REST else TimerPhase.FOCUS
                snapshot = snapshot.copy(
                    phase = nextPhase,
                    isRunning = false,
                    isPaused = false,
                    accumulatedElapsedMs = 0L,
                    lastResumedElapsedRealtimeMs = 0L,
                    lastResumedWallClockMs = 0L,
                    sessionStartedAtMillis = 0L
                )
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked(
                    statusBanner = "Session saved: ${formatReadableDuration(elapsedSeconds)}"
                )
            }
            tickerJob?.cancel()
            tickerJob = null
            FocusTimerService.stop(context)
        }
    }

    fun abandonSession() {
        scope.launch {
            stateMutex.withLock {
                if (!snapshot.isRunning && !snapshot.isPaused) return@withLock
                if (snapshot.mode == TimerMode.POMODORO && snapshot.phase == TimerPhase.REST) {
                    completeRestPhaseLocked()
                    return@withLock
                }

                val elapsedSeconds = (currentElapsedMsLocked() / 1000L).coerceAtLeast(1L)
                val startedAt = snapshot.sessionStartedAtMillis.takeIf { it > 0L }
                    ?: (System.currentTimeMillis() - elapsedSeconds * 1000L)
                val endedAt = System.currentTimeMillis()

                repository.logFocusSession(
                    taskId = snapshot.linkedTaskId,
                    categoryId = snapshot.linkedCategoryId,
                    mode = snapshot.mode,
                    durationSeconds = elapsedSeconds,
                    status = SessionStatus.ABANDONED,
                    startedAtMillis = startedAt,
                    endedAtMillis = endedAt
                )

                snapshot = snapshot.copy(
                    phase = TimerPhase.FOCUS,
                    isRunning = false,
                    isPaused = false,
                    accumulatedElapsedMs = 0L,
                    lastResumedElapsedRealtimeMs = 0L,
                    lastResumedWallClockMs = 0L,
                    sessionStartedAtMillis = 0L
                )
                preferencesManager.saveTimerSnapshot(snapshot)
                emitUiStateLocked(
                    statusBanner = "Session abandoned — tracked in completion rate only"
                )
            }
            tickerJob?.cancel()
            tickerJob = null
            FocusTimerService.stop(context)
        }
    }

    fun clearStatusBanner() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                var shouldStop = false
                stateMutex.withLock {
                    if (!snapshot.isRunning) {
                        shouldStop = true
                    } else {
                        val elapsedMs = currentElapsedMsLocked()
                        if (snapshot.mode == TimerMode.POMODORO) {
                            val targetSec = if (snapshot.phase == TimerPhase.FOCUS) {
                                snapshot.focusDurationSeconds
                            } else {
                                snapshot.restDurationSeconds
                            }
                            val targetMs = targetSec * 1000L
                            if (elapsedMs >= targetMs) {
                                if (snapshot.phase == TimerPhase.FOCUS && !allowOvertime) {
                                    completePomodoroFocusLocked(targetSec)
                                    shouldStop = true
                                } else if (snapshot.phase == TimerPhase.REST) {
                                    completeRestPhaseLocked()
                                    shouldStop = true
                                } else {
                                    emitUiStateLocked()
                                }
                            } else {
                                emitUiStateLocked()
                            }
                        } else {
                            emitUiStateLocked()
                        }
                    }
                }
                if (shouldStop) {
                    FocusTimerService.stop(context)
                    break
                }
                delay(250L)
            }
        }
    }

    private suspend fun completePomodoroFocusLocked(targetSeconds: Long) {
        val startedAt = snapshot.sessionStartedAtMillis.takeIf { it > 0L }
            ?: (System.currentTimeMillis() - targetSeconds * 1000L)
        val endedAt = startedAt + targetSeconds * 1000L

        repository.logFocusSession(
            taskId = snapshot.linkedTaskId,
            categoryId = snapshot.linkedCategoryId,
            mode = TimerMode.POMODORO,
            durationSeconds = targetSeconds,
            status = SessionStatus.COMPLETED,
            startedAtMillis = startedAt,
            endedAtMillis = endedAt
        )

        snapshot = snapshot.copy(
            phase = TimerPhase.REST,
            isRunning = false,
            isPaused = false,
            accumulatedElapsedMs = 0L,
            lastResumedElapsedRealtimeMs = 0L,
            lastResumedWallClockMs = 0L,
            sessionStartedAtMillis = 0L
        )
        preferencesManager.saveTimerSnapshot(snapshot)
        emitUiStateLocked(
            statusBanner = "Focus complete (${formatReadableDuration(targetSeconds)})! Ready for rest."
        )
    }

    private suspend fun completeRestPhaseLocked() {
        snapshot = snapshot.copy(
            phase = TimerPhase.FOCUS,
            isRunning = false,
            isPaused = false,
            accumulatedElapsedMs = 0L,
            lastResumedElapsedRealtimeMs = 0L,
            lastResumedWallClockMs = 0L,
            sessionStartedAtMillis = 0L
        )
        preferencesManager.saveTimerSnapshot(snapshot)
        emitUiStateLocked(statusBanner = "Rest finished. Ready to focus.")
    }

    private fun currentElapsedMsLocked(): Long {
        if (!snapshot.isRunning) return snapshot.accumulatedElapsedMs
        val nowRealtime = SystemClock.elapsedRealtime()
        val delta = if (snapshot.lastResumedElapsedRealtimeMs in 1L..nowRealtime) {
            nowRealtime - snapshot.lastResumedElapsedRealtimeMs
        } else if (snapshot.lastResumedWallClockMs > 0L) {
            (System.currentTimeMillis() - snapshot.lastResumedWallClockMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return snapshot.accumulatedElapsedMs + delta
    }

    private fun emitUiStateLocked(statusBanner: String? = _uiState.value.statusBanner) {
        val elapsedMs = currentElapsedMsLocked()
        val elapsedSec = elapsedMs / 1000L
        val targetSec = if (snapshot.phase == TimerPhase.FOCUS) {
            snapshot.focusDurationSeconds
        } else {
            snapshot.restDurationSeconds
        }

        val isOvertime = snapshot.mode == TimerMode.POMODORO &&
            snapshot.phase == TimerPhase.FOCUS &&
            allowOvertime &&
            elapsedSec >= targetSec &&
            (snapshot.isRunning || snapshot.isPaused)

        val overtimeSec = if (isOvertime) (elapsedSec - targetSec).coerceAtLeast(0L) else 0L
        val remainingSec = if (snapshot.mode == TimerMode.POMODORO) {
            (targetSec - elapsedSec).coerceAtLeast(0L)
        } else {
            0L
        }

        val progress = when {
            snapshot.mode == TimerMode.STOPWATCH -> ((elapsedSec % 60L) / 60f)
            targetSec <= 0L -> 0f
            isOvertime -> 1f
            else -> (elapsedMs.toFloat() / (targetSec * 1000f)).coerceIn(0f, 1f)
        }

        _uiState.value = TimerUiState(
            mode = snapshot.mode,
            phase = snapshot.phase,
            isRunning = snapshot.isRunning,
            isPaused = snapshot.isPaused,
            focusMinutes = (snapshot.focusDurationSeconds / 60L).toInt().coerceAtLeast(1),
            restMinutes = (snapshot.restDurationSeconds / 60L).toInt().coerceAtLeast(1),
            allowOvertime = allowOvertime,
            elapsedSeconds = elapsedSec,
            remainingSeconds = remainingSec,
            overtimeSeconds = overtimeSec,
            isInOvertime = isOvertime,
            progress = progress,
            linkedTaskId = snapshot.linkedTaskId,
            linkedCategoryId = snapshot.linkedCategoryId,
            statusBanner = statusBanner
        )
    }

    private fun formatReadableDuration(seconds: Long): String {
        val h = seconds / 3600L
        val m = (seconds % 3600L) / 60L
        val s = seconds % 60L
        return when {
            h > 0 -> "${h}h ${m}m ${s}s"
            m > 0 -> "${m}m ${s}s"
            else -> "${s}s"
        }
    }
}
