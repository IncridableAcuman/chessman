package com.chessman.presentation.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.R
import com.chessman.core.common.TimeProvider
import com.chessman.core.entry.EntryPreferencesRepository
import com.chessman.core.entry.LocalSessionType
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.model.PlayerStatistics
import com.chessman.domain.repository.LocalPlayerRepository
import com.chessman.domain.repository.PlayerStatisticsRepository
import com.chessman.domain.usecase.EnsureLocalPlayerUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class AuthenticatedAccountInfo(
    val username: String,
    val email: String,
    val rating: Int? = null,
)

@Immutable
data class ProfileUiState(
    val displayName: String = "",
    val statistics: PlayerStatistics = PlayerStatistics(),
    val authenticatedAccount: AuthenticatedAccountInfo? = null,
    val isLoading: Boolean = true,
    val nameErrorRes: Int? = null,
    val isNameSaved: Boolean = false,
    val loadErrorRes: Int? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val localPlayerRepository: LocalPlayerRepository,
    private val playerStatisticsRepository: PlayerStatisticsRepository,
    private val ensureLocalPlayer: EnsureLocalPlayerUseCase,
    private val timeProvider: TimeProvider,
    private val entryPreferencesRepository: EntryPreferencesRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var latestProfile: LocalPlayerProfile? = null
    private var nameDraft: String? = null

    init {
        viewModelScope.launch {
            when (ensureLocalPlayer(timestampEpochMillis = timeProvider.currentTimeMillis())) {
                is DomainResult.Failure -> _uiState.update { it.copy(loadErrorRes = R.string.profile_error_load) }
                is DomainResult.Success -> Unit
            }
        }
        viewModelScope.launch {
            localPlayerRepository.observeLocalPlayer().collect { result ->
                when (result) {
                    is DomainResult.Success -> {
                        latestProfile = result.value
                        _uiState.update { state ->
                            state.copy(
                                displayName = nameDraft ?: result.value?.displayName.orEmpty(),
                                isLoading = false,
                                loadErrorRes = null,
                            )
                        }
                    }
                    is DomainResult.Failure -> _uiState.update {
                        it.copy(isLoading = false, loadErrorRes = R.string.profile_error_load)
                    }
                }
            }
        }
        viewModelScope.launch {
            playerStatisticsRepository.observeStatistics().collect { result ->
                if (result is DomainResult.Success) {
                    _uiState.update { it.copy(statistics = result.value) }
                }
            }
        }
        if (entryPreferencesRepository != null) {
            viewModelScope.launch {
                entryPreferencesRepository.entryState.collect { entry ->
                    val account = if (
                        entry.sessionType == LocalSessionType.AUTHENTICATED &&
                        !entry.authenticatedUsername.isNullOrBlank()
                    ) {
                        AuthenticatedAccountInfo(
                            username = entry.authenticatedUsername,
                            email = entry.authenticatedEmail.orEmpty(),
                            rating = entry.authenticatedRating,
                        )
                    } else {
                        null
                    }
                    _uiState.update { it.copy(authenticatedAccount = account) }
                }
            }
        }
    }

    fun onNameChanged(value: String) {
        nameDraft = value.take(MAX_NAME_LENGTH)
        _uiState.update { it.copy(displayName = nameDraft.orEmpty(), nameErrorRes = null) }
    }

    fun saveName() {
        val current = latestProfile ?: return
        val candidate = (_uiState.value.displayName).trim()
        if (candidate.isBlank() || candidate.length > MAX_NAME_LENGTH) {
            _uiState.update { it.copy(nameErrorRes = R.string.profile_name_invalid) }
            return
        }
        viewModelScope.launch {
            val now = timeProvider.currentTimeMillis()
            val updated = current.copy(
                displayName = candidate,
                updatedAtEpochMillis = maxOf(current.updatedAtEpochMillis, now),
            )
            when (localPlayerRepository.saveLocalPlayer(updated)) {
                is DomainResult.Success -> {
                    nameDraft = null
                    _uiState.update { it.copy(nameErrorRes = null, isNameSaved = true) }
                    delay(SAVED_MESSAGE_MILLIS)
                    _uiState.update { it.copy(isNameSaved = false) }
                }
                is DomainResult.Failure -> _uiState.update {
                    it.copy(nameErrorRes = R.string.profile_error_save)
                }
            }
        }
    }

    companion object {
        const val MAX_NAME_LENGTH: Int = 24
        private const val SAVED_MESSAGE_MILLIS: Long = 2_000L
    }
}
