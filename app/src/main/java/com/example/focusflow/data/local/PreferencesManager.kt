package com.example.focusflow.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focusflow_prefs")

data class UserPreferences(
    val selectedThemeKey: String = DEFAULT_THEME_KEY,
    val defaultFocusMinutes: Int = DEFAULT_FOCUS_MINUTES,
    val defaultRestMinutes: Int = DEFAULT_REST_MINUTES,
    val allowOvertime: Boolean = DEFAULT_ALLOW_OVERTIME,
    val dismissedCarryOverEpochDay: Long = -1L
) {
    companion object {
        const val DEFAULT_THEME_KEY = "warm_cream"
        const val DEFAULT_FOCUS_MINUTES = 30
        const val DEFAULT_REST_MINUTES = 5
        const val DEFAULT_ALLOW_OVERTIME = false
    }
}

enum class TimerPhase {
    FOCUS,
    REST
}

data class PersistedTimerSnapshot(
    val mode: TimerMode = TimerMode.POMODORO,
    val phase: TimerPhase = TimerPhase.FOCUS,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val focusDurationSeconds: Long = 30 * 60L,
    val restDurationSeconds: Long = 5 * 60L,
    val accumulatedElapsedMs: Long = 0L,
    val lastResumedElapsedRealtimeMs: Long = 0L,
    val lastResumedWallClockMs: Long = 0L,
    val sessionStartedAtMillis: Long = 0L,
    val linkedTaskId: Long? = null,
    val linkedCategoryId: Long? = null
)

class PreferencesManager(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val SELECTED_THEME_KEY = stringPreferencesKey("selected_theme_key")
        val DEFAULT_FOCUS_MINUTES = intPreferencesKey("default_focus_minutes")
        val DEFAULT_REST_MINUTES = intPreferencesKey("default_rest_minutes")
        val ALLOW_OVERTIME = booleanPreferencesKey("allow_overtime")
        val DISMISSED_CARRY_OVER_DAY = longPreferencesKey("dismissed_carry_over_epoch_day")

        // Active timer persistence
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_PHASE = stringPreferencesKey("timer_phase")
        val TIMER_IS_RUNNING = booleanPreferencesKey("timer_is_running")
        val TIMER_IS_PAUSED = booleanPreferencesKey("timer_is_paused")
        val TIMER_FOCUS_SECONDS = longPreferencesKey("timer_focus_seconds")
        val TIMER_REST_SECONDS = longPreferencesKey("timer_rest_seconds")
        val TIMER_ACCUMULATED_MS = longPreferencesKey("timer_accumulated_ms")
        val TIMER_LAST_REALTIME_MS = longPreferencesKey("timer_last_realtime_ms")
        val TIMER_LAST_WALL_MS = longPreferencesKey("timer_last_wall_ms")
        val TIMER_SESSION_STARTED_MS = longPreferencesKey("timer_session_started_ms")
        val TIMER_LINKED_TASK_ID = longPreferencesKey("timer_linked_task_id")
        val TIMER_LINKED_CATEGORY_ID = longPreferencesKey("timer_linked_category_id")
    }

    val userPreferences: Flow<UserPreferences> = store.data.map { prefs ->
        UserPreferences(
            selectedThemeKey = prefs[Keys.SELECTED_THEME_KEY] ?: UserPreferences.DEFAULT_THEME_KEY,
            defaultFocusMinutes = (prefs[Keys.DEFAULT_FOCUS_MINUTES] ?: UserPreferences.DEFAULT_FOCUS_MINUTES).coerceIn(1, 180),
            defaultRestMinutes = (prefs[Keys.DEFAULT_REST_MINUTES] ?: UserPreferences.DEFAULT_REST_MINUTES).coerceIn(1, 60),
            allowOvertime = prefs[Keys.ALLOW_OVERTIME] ?: UserPreferences.DEFAULT_ALLOW_OVERTIME,
            dismissedCarryOverEpochDay = prefs[Keys.DISMISSED_CARRY_OVER_DAY] ?: -1L
        )
    }

    suspend fun getUserPreferencesSnapshot(): UserPreferences = userPreferences.first()

    suspend fun setSelectedThemeKey(themeKey: String) {
        store.edit { it[Keys.SELECTED_THEME_KEY] = themeKey }
    }

    suspend fun setDefaultFocusMinutes(minutes: Int) {
        store.edit { it[Keys.DEFAULT_FOCUS_MINUTES] = minutes.coerceIn(1, 180) }
    }

    suspend fun setDefaultRestMinutes(minutes: Int) {
        store.edit { it[Keys.DEFAULT_REST_MINUTES] = minutes.coerceIn(1, 60) }
    }

    suspend fun setAllowOvertime(allow: Boolean) {
        store.edit { it[Keys.ALLOW_OVERTIME] = allow }
    }

    suspend fun setDismissedCarryOverEpochDay(epochDay: Long) {
        store.edit { it[Keys.DISMISSED_CARRY_OVER_DAY] = epochDay }
    }

    suspend fun restoreAllPreferences(
        selectedThemeKey: String,
        defaultFocusMinutes: Int,
        defaultRestMinutes: Int,
        allowOvertime: Boolean
    ) {
        store.edit {
            it[Keys.SELECTED_THEME_KEY] = selectedThemeKey
            it[Keys.DEFAULT_FOCUS_MINUTES] = defaultFocusMinutes.coerceIn(1, 180)
            it[Keys.DEFAULT_REST_MINUTES] = defaultRestMinutes.coerceIn(1, 60)
            it[Keys.ALLOW_OVERTIME] = allowOvertime
        }
    }

    suspend fun saveTimerSnapshot(snapshot: PersistedTimerSnapshot) {
        store.edit { prefs ->
            prefs[Keys.TIMER_MODE] = snapshot.mode.name
            prefs[Keys.TIMER_PHASE] = snapshot.phase.name
            prefs[Keys.TIMER_IS_RUNNING] = snapshot.isRunning
            prefs[Keys.TIMER_IS_PAUSED] = snapshot.isPaused
            prefs[Keys.TIMER_FOCUS_SECONDS] = snapshot.focusDurationSeconds
            prefs[Keys.TIMER_REST_SECONDS] = snapshot.restDurationSeconds
            prefs[Keys.TIMER_ACCUMULATED_MS] = snapshot.accumulatedElapsedMs
            prefs[Keys.TIMER_LAST_REALTIME_MS] = snapshot.lastResumedElapsedRealtimeMs
            prefs[Keys.TIMER_LAST_WALL_MS] = snapshot.lastResumedWallClockMs
            prefs[Keys.TIMER_SESSION_STARTED_MS] = snapshot.sessionStartedAtMillis
            if (snapshot.linkedTaskId != null) {
                prefs[Keys.TIMER_LINKED_TASK_ID] = snapshot.linkedTaskId
            } else {
                prefs.remove(Keys.TIMER_LINKED_TASK_ID)
            }
            if (snapshot.linkedCategoryId != null) {
                prefs[Keys.TIMER_LINKED_CATEGORY_ID] = snapshot.linkedCategoryId
            } else {
                prefs.remove(Keys.TIMER_LINKED_CATEGORY_ID)
            }
        }
    }

    suspend fun loadTimerSnapshot(): PersistedTimerSnapshot {
        val prefs = store.data.first()
        val defaultFocusSec = (prefs[Keys.DEFAULT_FOCUS_MINUTES] ?: UserPreferences.DEFAULT_FOCUS_MINUTES) * 60L
        val defaultRestSec = (prefs[Keys.DEFAULT_REST_MINUTES] ?: UserPreferences.DEFAULT_REST_MINUTES) * 60L
        return PersistedTimerSnapshot(
            mode = prefs[Keys.TIMER_MODE]?.let { runCatching { TimerMode.valueOf(it) }.getOrNull() } ?: TimerMode.POMODORO,
            phase = prefs[Keys.TIMER_PHASE]?.let { runCatching { TimerPhase.valueOf(it) }.getOrNull() } ?: TimerPhase.FOCUS,
            isRunning = prefs[Keys.TIMER_IS_RUNNING] ?: false,
            isPaused = prefs[Keys.TIMER_IS_PAUSED] ?: false,
            focusDurationSeconds = prefs[Keys.TIMER_FOCUS_SECONDS] ?: defaultFocusSec,
            restDurationSeconds = prefs[Keys.TIMER_REST_SECONDS] ?: defaultRestSec,
            accumulatedElapsedMs = prefs[Keys.TIMER_ACCUMULATED_MS] ?: 0L,
            lastResumedElapsedRealtimeMs = prefs[Keys.TIMER_LAST_REALTIME_MS] ?: 0L,
            lastResumedWallClockMs = prefs[Keys.TIMER_LAST_WALL_MS] ?: 0L,
            sessionStartedAtMillis = prefs[Keys.TIMER_SESSION_STARTED_MS] ?: 0L,
            linkedTaskId = prefs[Keys.TIMER_LINKED_TASK_ID],
            linkedCategoryId = prefs[Keys.TIMER_LINKED_CATEGORY_ID]
        )
    }
}
