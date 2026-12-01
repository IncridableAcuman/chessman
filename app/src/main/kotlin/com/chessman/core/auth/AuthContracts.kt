package com.chessman.core.auth

import com.chessman.R
import com.chessman.core.common.UiText
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backend authentication contract for Chessman entry and session flows.
 */
interface AuthGateway {
    suspend fun login(identifier: String, password: String): AuthSubmissionResult
    suspend fun register(username: String, email: String, password: String): AuthSubmissionResult
    suspend fun getCurrentUser(token: String): AuthSubmissionResult =
        AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)

    suspend fun logout(token: String) = Unit
}

data class AuthenticatedUser(
    val id: String,
    val username: String,
    val email: String,
    val rating: Int,
    val createdAt: String,
)

data class AuthenticatedSession(
    val token: String,
    val user: AuthenticatedUser,
)

sealed interface AuthSubmissionError {
    data object InvalidCredentials : AuthSubmissionError
    data object Unauthorized : AuthSubmissionError
    data object RateLimited : AuthSubmissionError
    data object UsernameTaken : AuthSubmissionError
    data object EmailTaken : AuthSubmissionError
    data object InvalidUsername : AuthSubmissionError
    data object InvalidEmail : AuthSubmissionError
    data object InvalidPassword : AuthSubmissionError
    data object InvalidIdentifier : AuthSubmissionError
    data object BackendUnavailable : AuthSubmissionError
    data object ServerError : AuthSubmissionError
}

sealed interface AuthSubmissionResult {
    data class Success(val session: AuthenticatedSession) : AuthSubmissionResult
    data class Failure(val error: AuthSubmissionError) : AuthSubmissionResult
}

/**
 * Fallback stub gateway used in isolated tests/previews when no backend is wired.
 */
@Singleton
class PendingBackendAuthGateway @Inject constructor() : AuthGateway {
    override suspend fun login(identifier: String, password: String): AuthSubmissionResult =
        AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)

    override suspend fun register(
        username: String,
        email: String,
        password: String,
    ): AuthSubmissionResult = AuthSubmissionResult.Failure(AuthSubmissionError.BackendUnavailable)
}

/**
 * Pure JVM-testable input validator returning resource-backed [UiText] errors.
 */
object AuthValidator {
    const val MIN_PASSWORD_LENGTH = 8
    private val USERNAME_REGEX = Regex("^[A-Za-z0-9_]{3,24}$")
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateLoginIdentifier(raw: String): UiText? {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty()) {
            UiText.StringResource(R.string.validation_identifier_required)
        } else {
            null
        }
    }

    fun validateLoginPassword(raw: String): UiText? = when {
        raw.isEmpty() -> UiText.StringResource(R.string.validation_password_required)
        raw.length < MIN_PASSWORD_LENGTH -> UiText.PluralResource(
            resId = R.plurals.validation_password_min_length,
            quantity = MIN_PASSWORD_LENGTH,
        )
        else -> null
    }

    fun validateUsername(raw: String): UiText? {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> UiText.StringResource(R.string.validation_username_required)
            !USERNAME_REGEX.matches(trimmed) -> UiText.StringResource(R.string.validation_username_invalid)
            else -> null
        }
    }

    fun validateEmail(raw: String): UiText? {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> UiText.StringResource(R.string.validation_email_required)
            !EMAIL_REGEX.matches(trimmed) -> UiText.StringResource(R.string.validation_email_invalid)
            else -> null
        }
    }

    fun validateRegistrationPassword(raw: String): UiText? {
        val hasLetter = raw.any { it.isLetter() }
        val hasDigit = raw.any { it.isDigit() }
        return when {
            raw.isEmpty() -> UiText.StringResource(R.string.validation_password_required)
            raw.length < MIN_PASSWORD_LENGTH -> UiText.PluralResource(
                resId = R.plurals.validation_password_min_length,
                quantity = MIN_PASSWORD_LENGTH,
            )
            !hasLetter || !hasDigit -> UiText.StringResource(R.string.validation_password_complexity)
            else -> null
        }
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): UiText? =
        if (confirmPassword != password) {
            UiText.StringResource(R.string.validation_confirm_password_mismatch)
        } else {
            null
        }

    fun validateTermsAccepted(accepted: Boolean): UiText? =
        if (!accepted) UiText.StringResource(R.string.validation_terms_required) else null
}
