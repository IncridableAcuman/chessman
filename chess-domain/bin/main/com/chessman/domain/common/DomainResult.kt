package com.chessman.domain.common

/**
 * Represents the outcome of a domain operation without leaking infrastructure exceptions
 * into presentation layers.
 */
sealed interface DomainResult<out T> {
    data class Success<T>(val value: T) : DomainResult<T>
    data class Failure(val error: DomainError) : DomainResult<Nothing>
}

/**
 * Categorized domain-level error types.
 */
sealed interface DomainError {
    val message: String

    data class Validation(override val message: String) : DomainError
    data class NotFound(override val message: String) : DomainError
    data class EngineFailure(override val message: String) : DomainError
    data class Unexpected(override val message: String, val cause: Throwable? = null) : DomainError
}

inline fun <T, R> DomainResult<T>.map(transform: (T) -> R): DomainResult<R> = when (this) {
    is DomainResult.Success -> DomainResult.Success(transform(value))
    is DomainResult.Failure -> this
}

inline fun <T> DomainResult<T>.getOrElse(fallback: (DomainError) -> T): T = when (this) {
    is DomainResult.Success -> value
    is DomainResult.Failure -> fallback(error)
}
