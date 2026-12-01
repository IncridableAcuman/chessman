package com.chessman.presentation.auth.login

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.R
import com.chessman.core.auth.AuthGateway
import com.chessman.core.auth.AuthSubmissionError
import com.chessman.core.auth.AuthSubmissionResult
import com.chessman.core.auth.AuthValidator
import com.chessman.core.common.UiText
import com.chessman.core.entry.EntryPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val rememberMe: Boolean = false,
    val identifierError: UiText? = null,
    val passwordError: UiText? = null,
    val isLoading: Boolean = false,
    val backendUnavailable: Boolean = false,
    val authError: UiText? = null,
)

sealed interface LoginEffect {
    data object NavigateToHome : LoginEffect
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authGateway: AuthGateway,
    private val entryPreferencesRepository: EntryPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<LoginEffect>(replay = 0, extraBufferCapacity = 1)
    val effects: SharedFlow<LoginEffect> = _effects.asSharedFlow()

    init {
        viewModelScope.launch {
            val savedIdentifier = entryPreferencesRepository.entryState.first().rememberedIdentifier
            if (!savedIdentifier.isNullOrBlank()) {
                _uiState.update { state ->
                    if (state.identifier.isEmpty()) {
                        state.copy(identifier = savedIdentifier, rememberMe = true)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun onIdentifierChanged(value: String) {
        _uiState.update {
            it.copy(
                identifier = value,
                identifierError = null,
                backendUnavailable = false,
                authError = null,
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                backendUnavailable = false,
                authError = null,
            )
        }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onRememberMeChanged(checked: Boolean) {
        _uiState.update { it.copy(rememberMe = checked) }
    }

    fun onDismissBackendNotice() {
        _uiState.update { it.copy(backendUnavailable = false) }
    }

    fun onSubmitLogin() {
        val current = _uiState.value
        if (current.isLoading) return

        val identifierError = AuthValidator.validateLoginIdentifier(current.identifier)
        val passwordError = AuthValidator.validateLoginPassword(current.password)

        if (identifierError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    identifierError = identifierError,
                    passwordError = passwordError,
                    backendUnavailable = false,
                    authError = null,
                )
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, backendUnavailable = false, authError = null) }
        viewModelScope.launch {
            entryPreferencesRepository.updateRememberedIdentifier(
                if (current.rememberMe) current.identifier else null,
            )
            when (val result = authGateway.login(current.identifier.trim(), current.password)) {
                is AuthSubmissionResult.Success -> {
                    entryPreferencesRepository.saveAuthenticatedSession(
                        token = result.session.token,
                        userId = result.session.user.id,
                        username = result.session.user.username,
                        email = result.session.user.email,
                        rememberedIdentifier = if (current.rememberMe) current.identifier.trim() else null,
                        rating = result.session.user.rating,
                    )
                    _uiState.update { it.copy(isLoading = false) }
                    _effects.emit(LoginEffect.NavigateToHome)
                }
                is AuthSubmissionResult.Failure -> when (result.error) {
                    AuthSubmissionError.BackendUnavailable -> _uiState.update {
                        it.copy(isLoading = false, backendUnavailable = true, authError = null)
                    }
                    AuthSubmissionError.InvalidCredentials -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            backendUnavailable = false,
                            authError = UiText.StringResource(R.string.auth_error_invalid_credentials),
                        )
                    }
                    AuthSubmissionError.RateLimited -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            backendUnavailable = false,
                            authError = UiText.StringResource(R.string.auth_error_rate_limited),
                        )
                    }
                    AuthSubmissionError.InvalidIdentifier -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            identifierError = UiText.StringResource(R.string.validation_identifier_required),
                        )
                    }
                    AuthSubmissionError.InvalidPassword -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            passwordError = UiText.PluralResource(
                                resId = R.plurals.validation_password_min_length,
                                quantity = AuthValidator.MIN_PASSWORD_LENGTH,
                            ),
                        )
                    }
                    AuthSubmissionError.Unauthorized,
                    AuthSubmissionError.UsernameTaken,
                    AuthSubmissionError.EmailTaken,
                    AuthSubmissionError.InvalidUsername,
                    AuthSubmissionError.InvalidEmail,
                    AuthSubmissionError.ServerError,
                    -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            backendUnavailable = false,
                            authError = UiText.StringResource(R.string.auth_error_generic),
                        )
                    }
                }
            }
        }
    }

    fun onContinueAsGuest() {
        val current = _uiState.value
        if (current.isLoading) return

        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val remembered = if (current.rememberMe && current.identifier.isNotBlank()) {
                current.identifier.trim()
            } else {
                null
            }
            entryPreferencesRepository.saveGuestSession(rememberedIdentifier = remembered)
            _uiState.update { it.copy(isLoading = false) }
            _effects.emit(LoginEffect.NavigateToHome)
        }
    }
}
