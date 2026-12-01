package com.chessman.presentation.splash

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.core.auth.AuthGateway
import com.chessman.core.auth.AuthSubmissionError
import com.chessman.core.auth.AuthSubmissionResult
import com.chessman.core.auth.PendingBackendAuthGateway
import com.chessman.core.entry.EntryPreferencesRepository
import com.chessman.core.entry.EntrySessionState
import com.chessman.core.entry.LocalSessionType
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
    private val authGateway: AuthGateway = PendingBackendAuthGateway(),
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
            val stateDeferred = async { resolveAuthenticatedEntryState(entryPreferencesRepository.entryState.first()) }
            if (minRevealMillis > 0L) {
                delay(minRevealMillis)
            }
            val entryState = stateDeferred.await()
            val destination = resolveStartupDestination(entryState)
            _uiState.value = SplashUiState(isResolving = false)
            _effects.emit(SplashEffect.NavigateTo(destination))
        }
    }

    private suspend fun resolveAuthenticatedEntryState(state: EntrySessionState): EntrySessionState {
        if (state.sessionType != LocalSessionType.AUTHENTICATED) {
            return state
        }
        val token = state.authToken
        if (token.isNullOrBlank()) {
            entryPreferencesRepository.clearSession()
            return state.copy(sessionType = LocalSessionType.NONE, authToken = null)
        }
        return when (val result = authGateway.getCurrentUser(token)) {
            is AuthSubmissionResult.Success -> {
                entryPreferencesRepository.saveAuthenticatedSession(
                    token = result.session.token,
                    userId = result.session.user.id,
                    username = result.session.user.username,
                    email = result.session.user.email,
                    rating = result.session.user.rating,
                )
                state.copy(
                    authenticatedUserId = result.session.user.id,
                    authenticatedUsername = result.session.user.username,
                    authenticatedEmail = result.session.user.email,
                    authenticatedRating = result.session.user.rating,
                )
            }
            is AuthSubmissionResult.Failure -> when (result.error) {
                AuthSubmissionError.Unauthorized -> {
                    entryPreferencesRepository.clearSession()
                    state.copy(sessionType = LocalSessionType.NONE, authToken = null)
                }
                else -> state
            }
        }
    }

    private companion object {
        const val DEFAULT_MIN_REVEAL_MILLIS = 550L
    }
}
