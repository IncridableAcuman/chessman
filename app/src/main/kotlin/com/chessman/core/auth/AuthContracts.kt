package com.chessman.core.auth

import com.chessman.R
import com.chessman.core.common.UiText
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backend-ready authentication contract for Milestone 3 presentation flows.
 * Real network authentication is deferred to a later backend milestone.
 */
interface AuthGateway {
    suspend fun login(identifier: String, password: String): AuthSubmissionResult
    suspend fun register(username: String, email: String, password: String): AuthSubmissionResult
}

sealed interface AuthSubmissionResult {
    data object BackendUnavailable : AuthSubmissionResult
}

/**
 * Honest Milestone 3 implementation that never fabricates JWT tokens or hardcoded credentials.
 */
@Singleton
class PendingBackendAuthGateway @Inject constructor() : AuthGateway {
    override suspend fun login(identifier: String, password: String): AuthSubmissionResult =
        AuthSubmissionResult.BackendUnavailable

    override suspend fun register(
        username: String,
        email: String,
        password: String,
    ): AuthSubmissionResult = AuthSubmissionResult.BackendUnavailable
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
