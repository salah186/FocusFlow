package com.example.focusflow.timer

import com.example.focusflow.data.local.TimerMode
import com.example.focusflow.data.local.TimerPhase

data class TimerUiState(
    val mode: TimerMode = TimerMode.POMODORO,
    val phase: TimerPhase = TimerPhase.FOCUS,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val focusMinutes: Int = 30,
    val restMinutes: Int = 5,
    val allowOvertime: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val remainingSeconds: Long = 30 * 60L,
    val overtimeSeconds: Long = 0L,
    val isInOvertime: Boolean = false,
    val progress: Float = 0f,
    val linkedTaskId: Long? = null,
    val linkedCategoryId: Long? = null,
    val statusBanner: String? = null
) {
    val isActiveSession: Boolean
        get() = isRunning || isPaused

    val formattedTime: String
        get() = when {
            mode == TimerMode.STOPWATCH -> formatHms(elapsedSeconds)
            isInOvertime -> "+${formatMs(overtimeSeconds)}"
            else -> formatMs(remainingSeconds)
        }

    val phaseLabel: String
        get() = when {
            mode == TimerMode.STOPWATCH -> "STOPWATCH"
            isInOvertime -> "OVERTIME"
            phase == TimerPhase.REST -> "REST"
            else -> "FOCUS"
        }

    companion object {
        fun formatMs(totalSeconds: Long): String {
            val safe = totalSeconds.coerceAtLeast(0L)
            val minutes = safe / 60L
            val seconds = safe % 60L
            return "%02d:%02d".format(minutes, seconds)
        }

        fun formatHms(totalSeconds: Long): String {
            val safe = totalSeconds.coerceAtLeast(0L)
            val hours = safe / 3600L
            val minutes = (safe % 3600L) / 60L
            val seconds = safe % 60L
            return "%02d:%02d:%02d".format(hours, minutes, seconds)
        }
    }
}
