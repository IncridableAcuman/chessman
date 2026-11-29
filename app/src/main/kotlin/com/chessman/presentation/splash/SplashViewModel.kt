package com.chessman.presentation.splash

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.core.entry.EntryPreferencesRepository
import com.chessman.core.entry.ResolveStartupDestinationUseCase
import com.chessman.core.navigation.ChessmanRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SplashUiState(
    val isResolving: Boolean = true,
)

sealed interface SplashEffect {
    data class NavigateTo(val destination: ChessmanRoute) : SplashEffect
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val entryPreferencesRepository: EntryPreferencesRepository,
    private val resolveStartupDestination: ResolveStartupDestinationUseCase,
) : ViewModel() {

    internal var minRevealMillis: Long = DEFAULT_MIN_REVEAL_MILLIS

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SplashEffect>(replay = 0, extraBufferCapacity = 1)
    val effects: SharedFlow<SplashEffect> = _effects.asSharedFlow()

    private var hasStarted = false

    fun startResolution() {
        if (hasStarted) return
        hasStarted = true

        viewModelScope.launch {
            val stateDeferred = async { entryPreferencesRepository.entryState.first() }
            if (minRevealMillis > 0L) {
                delay(minRevealMillis)
            }
            val entryState = stateDeferred.await()
            val destination = resolveStartupDestination(entryState)
            _uiState.value = SplashUiState(isResolving = false)
            _effects.emit(SplashEffect.NavigateTo(destination))
        }
    }

    private companion object {
        const val DEFAULT_MIN_REVEAL_MILLIS = 550L
    }
}
