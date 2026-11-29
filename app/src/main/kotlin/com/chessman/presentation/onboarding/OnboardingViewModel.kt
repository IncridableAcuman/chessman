package com.chessman.presentation.onboarding

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.core.entry.EntryPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class OnboardingUiState(
    val isSubmitting: Boolean = false,
)

sealed interface OnboardingEffect {
    data object NavigateToLogin : OnboardingEffect
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val entryPreferencesRepository: EntryPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<OnboardingEffect>(replay = 0, extraBufferCapacity = 1)
    val effects: SharedFlow<OnboardingEffect> = _effects.asSharedFlow()

    fun completeOnboarding() {
        if (_uiState.value.isSubmitting) return
        _uiState.value = OnboardingUiState(isSubmitting = true)

        viewModelScope.launch {
            entryPreferencesRepository.setOnboardingCompleted(true)
            _effects.emit(OnboardingEffect.NavigateToLogin)
        }
    }
}
