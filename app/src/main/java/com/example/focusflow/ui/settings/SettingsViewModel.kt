package com.example.focusflow.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.focusflow.data.repository.FocusFlowRepository
import com.example.focusflow.ui.theme.FocusThemeOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SettingsSectionType {
    BACKGROUND_COLOR
    // Structured cleanly so future sections (e.g. LANGUAGE) can be added here later.
}

data class SettingsUiState(
    val activeTheme: FocusThemeOption = FocusThemeOption.WARM_CREAM,
    val previewCandidateTheme: FocusThemeOption? = null,
    val enabledSections: List<SettingsSectionType> = listOf(SettingsSectionType.BACKGROUND_COLOR)
)

class SettingsViewModel(
    private val repository: FocusFlowRepository
) : ViewModel() {

    private val previewCandidate = MutableStateFlow<FocusThemeOption?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.userPreferences,
        previewCandidate
    ) { prefs, candidate ->
        SettingsUiState(
            activeTheme = FocusThemeOption.fromKey(prefs.selectedThemeKey),
            previewCandidateTheme = candidate
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun openThemePreview(themeOption: FocusThemeOption) {
        previewCandidate.value = themeOption
    }

    fun dismissThemePreview() {
        previewCandidate.value = null
    }

    fun confirmThemePreview() {
        val candidate = previewCandidate.value ?: return
        previewCandidate.value = null
        viewModelScope.launch {
            repository.setSelectedThemeKey(candidate.key)
        }
    }

    companion object {
        fun factory(repository: FocusFlowRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(repository) as T
                }
            }
    }
}
