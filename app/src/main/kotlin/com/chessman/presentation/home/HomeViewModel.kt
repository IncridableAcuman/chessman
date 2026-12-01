package com.chessman.presentation.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.core.auth.AuthGateway
import com.chessman.core.auth.PendingBackendAuthGateway
import com.chessman.core.entry.EntryPreferencesRepository
import com.chessman.core.entry.LocalSessionType
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.SavedGameSummary
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.domain.repository.SavedGameRepository
import com.chessman.presentation.game.TimeControlOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class HomeUiState(
    val darkThemeOverride: Boolean? = null,
    val selectedTimeControl: TimeControlOption = TimeControlOption.TEN_MINUTES,
    val savedGames: List<SavedGameSummary> = emptyList(),
    val appSettings: AppSettings = AppSettings(),
    val authenticatedUsername: String? = null,
)

sealed interface HomeEffect {
    data class NavigateToGame(
        val mode: GameMode,
        val savedGameId: String? = null,
        val timeControl: TimeControlOption = TimeControlOption.UNLIMITED,
    ) : HomeEffect

    data object NavigateToAiSetup : HomeEffect
    data object NavigateToLogin : HomeEffect
    data object NavigateToOnboarding : HomeEffect
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val entryPreferencesRepository: EntryPreferencesRepository,
    private val savedGameRepository: SavedGameRepository,
    private val appSettingsRepository: AppSettingsRepository,
    private val authGateway: AuthGateway = PendingBackendAuthGateway(),
) : ViewModel() {

    private val selectedTimeControl = MutableStateFlow(TimeControlOption.TEN_MINUTES)

    val uiState: StateFlow<HomeUiState> = combine(
        entryPreferencesRepository.entryState,
        savedGameRepository.observeSavedGames(),
        appSettingsRepository.settings,
        selectedTimeControl,
    ) { entryState, savedResult, settings, timeControl ->
        val savedGames = when (savedResult) {
            is DomainResult.Success -> savedResult.value
            is DomainResult.Failure -> emptyList()
        }
        val activeUsername = if (entryState.sessionType == LocalSessionType.AUTHENTICATED) {
            entryState.authenticatedUsername
        } else {
            null
        }
        HomeUiState(
            darkThemeOverride = entryState.darkThemeOverride,
            selectedTimeControl = timeControl,
            savedGames = savedGames,
            appSettings = settings,
            authenticatedUsername = activeUsername,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(),
    )

    private val _effects = MutableSharedFlow<HomeEffect>(replay = 0, extraBufferCapacity = 2)
    val effects: SharedFlow<HomeEffect> = _effects.asSharedFlow()

    fun selectTimeControl(option: TimeControlOption) {
        selectedTimeControl.value = option
    }

    fun openAiSetup() {
        viewModelScope.launch {
            _effects.emit(HomeEffect.NavigateToAiSetup)
        }
    }

    fun startLocalTwoPlayer() {
        viewModelScope.launch {
            _effects.emit(
                HomeEffect.NavigateToGame(
                    mode = GameMode.LOCAL_MULTIPLAYER,
                    savedGameId = null,
                    timeControl = selectedTimeControl.value,
                ),
            )
        }
    }

    fun startLocalPractice() {
        viewModelScope.launch {
            _effects.emit(
                HomeEffect.NavigateToGame(
                    mode = GameMode.LOCAL_PRACTICE,
                    savedGameId = null,
                    timeControl = TimeControlOption.UNLIMITED,
                ),
            )
        }
    }

    fun resumeSavedGame(summary: SavedGameSummary) {
        viewModelScope.launch {
            _effects.emit(
                HomeEffect.NavigateToGame(
                    mode = summary.mode,
                    savedGameId = summary.gameId,
                    timeControl = TimeControlOption.UNLIMITED,
                ),
            )
        }
    }

    fun deleteSavedGame(gameId: String) {
        viewModelScope.launch {
            savedGameRepository.deleteSavedGame(gameId)
        }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            entryPreferencesRepository.setDarkThemeOverride(!currentlyDark)
        }
    }

    fun signOutToLogin() {
        viewModelScope.launch {
            val token = entryPreferencesRepository.entryState.first().authToken
            if (!token.isNullOrBlank()) {
                authGateway.logout(token)
            }
            entryPreferencesRepository.clearSession()
            _effects.emit(HomeEffect.NavigateToLogin)
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            val token = entryPreferencesRepository.entryState.first().authToken
            if (!token.isNullOrBlank()) {
                authGateway.logout(token)
            }
            entryPreferencesRepository.clearSession()
            entryPreferencesRepository.setOnboardingCompleted(false)
            _effects.emit(HomeEffect.NavigateToOnboarding)
        }
    }
}
