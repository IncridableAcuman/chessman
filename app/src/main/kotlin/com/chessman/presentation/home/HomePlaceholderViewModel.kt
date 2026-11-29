package com.chessman.presentation.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.core.entry.EntryPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class HomePlaceholderUiState(
    val darkThemeOverride: Boolean? = null,
)

sealed interface HomePlaceholderEffect {
    data object NavigateToLogin : HomePlaceholderEffect
    data object NavigateToOnboarding : HomePlaceholderEffect
}

@HiltViewModel
class HomePlaceholderViewModel @Inject constructor(
    private val entryPreferencesRepository: EntryPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<HomePlaceholderUiState> = entryPreferencesRepository.entryState
        .map { HomePlaceholderUiState(darkThemeOverride = it.darkThemeOverride) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HomePlaceholderUiState(),
        )

    private val _effects = MutableSharedFlow<HomePlaceholderEffect>(replay = 0, extraBufferCapacity = 1)
    val effects: SharedFlow<HomePlaceholderEffect> = _effects.asSharedFlow()

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            entryPreferencesRepository.setDarkThemeOverride(!currentlyDark)
        }
    }

    fun signOutToLogin() {
        viewModelScope.launch {
            entryPreferencesRepository.clearSession()
            _effects.emit(HomePlaceholderEffect.NavigateToLogin)
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            entryPreferencesRepository.clearSession()
            entryPreferencesRepository.setOnboardingCompleted(false)
            _effects.emit(HomePlaceholderEffect.NavigateToOnboarding)
        }
    }
}
