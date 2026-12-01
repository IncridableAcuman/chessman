package com.chessman.presentation.auth.register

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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class RegisterUiState(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val termsAccepted: Boolean = false,
    val passwordVisible: Boolean = false,
    val confirmPasswordVisible: Boolean = false,
    val usernameError: UiText? = null,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val confirmPasswordError: UiText? = null,
    val termsError: UiText? = null,
    val isLoading: Boolean = false,
    val backendUnavailable: Boolean = false,
    val authError: UiText? = null,
)

sealed interface RegisterEffect {
    data object NavigateToHome : RegisterEffect
}

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val authGateway: AuthGateway,
    private val entryPreferencesRepository: EntryPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<RegisterEffect>(replay = 0, extraBufferCapacity = 1)
    val effects: SharedFlow<RegisterEffect> = _effects.asSharedFlow()

    fun onUsernameChanged(value: String) {
        _uiState.update {
            it.copy(username = value, usernameError = null, backendUnavailable = false, authError = null)
        }
    }

    fun onEmailChanged(value: String) {
        _uiState.update {
            it.copy(email = value, emailError = null, backendUnavailable = false, authError = null)
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                confirmPasswordError = null,
                backendUnavailable = false,
                authError = null,
            )
        }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                confirmPassword = value,
                confirmPasswordError = null,
                backendUnavailable = false,
                authError = null,
            )
        }
    }

    fun onTermsAcceptedChanged(accepted: Boolean) {
        _uiState.update {
            it.copy(
                termsAccepted = accepted,
                termsError = null,
                backendUnavailable = false,
                authError = null,
            )
        }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onToggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(confirmPasswordVisible = !it.confirmPasswordVisible) }
    }

    fun onSubmitRegister() {
        val current = _uiState.value
        if (current.isLoading) return

        val usernameErr = AuthValidator.validateUsername(current.username)
        val emailErr = AuthValidator.validateEmail(current.email)
        val passwordErr = AuthValidator.validateRegistrationPassword(current.password)
        val confirmErr = AuthValidator.validateConfirmPassword(current.password, current.confirmPassword)
        val termsErr = AuthValidator.validateTermsAccepted(current.termsAccepted)

        if (listOf(usernameErr, emailErr, passwordErr, confirmErr, termsErr).any { it != null }) {
            _uiState.update {
                it.copy(
                    usernameError = usernameErr,
                    emailError = emailErr,
                    passwordError = passwordErr,
                    confirmPasswordError = confirmErr,
                    termsError = termsErr,
                    backendUnavailable = false,
                    authError = null,
                )
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, backendUnavailable = false, authError = null) }
        viewModelScope.launch {
            when (
                val result = authGateway.register(
                    username = current.username.trim(),
                    email = current.email.trim(),
                    password = current.password,
                )
            ) {
                is AuthSubmissionResult.Success -> {
                    entryPreferencesRepository.saveAuthenticatedSession(
                        token = result.session.token,
                        userId = result.session.user.id,
                        username = result.session.user.username,
                        email = result.session.user.email,
                        rememberedIdentifier = result.session.user.email,
                        rating = result.session.user.rating,
                    )
                    _uiState.update { it.copy(isLoading = false) }
                    _effects.emit(RegisterEffect.NavigateToHome)
                }
                is AuthSubmissionResult.Failure -> when (result.error) {
                    AuthSubmissionError.BackendUnavailable -> _uiState.update {
                        it.copy(isLoading = false, backendUnavailable = true, authError = null)
                    }
                    AuthSubmissionError.RateLimited -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            authError = UiText.StringResource(R.string.auth_error_rate_limited),
                        )
                    }
                    AuthSubmissionError.UsernameTaken -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            usernameError = UiText.StringResource(R.string.auth_error_username_taken),
                        )
                    }
                    AuthSubmissionError.EmailTaken -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailError = UiText.StringResource(R.string.auth_error_email_taken),
                        )
                    }
                    AuthSubmissionError.InvalidUsername -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            usernameError = UiText.StringResource(R.string.validation_username_invalid),
                        )
                    }
                    AuthSubmissionError.InvalidEmail -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailError = UiText.StringResource(R.string.validation_email_invalid),
                        )
                    }
                    AuthSubmissionError.InvalidPassword -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            passwordError = UiText.StringResource(R.string.validation_password_complexity),
                        )
                    }
                    AuthSubmissionError.Unauthorized,
                    AuthSubmissionError.InvalidIdentifier,
                    AuthSubmissionError.InvalidCredentials,
                    AuthSubmissionError.ServerError,
                    -> _uiState.update {
                        it.copy(
                            isLoading = false,
                            authError = UiText.StringResource(R.string.auth_error_generic),
                        )
                    }
                }
            }
        }
    }

    fun onContinueAsGuest() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            entryPreferencesRepository.saveGuestSession()
            _uiState.update { it.copy(isLoading = false) }
            _effects.emit(RegisterEffect.NavigateToHome)
        }
    }
}
