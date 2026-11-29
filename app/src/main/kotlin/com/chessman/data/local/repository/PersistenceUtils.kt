package com.chessman.data.local.repository

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

internal suspend inline fun <T> runPersistenceOperation(
    operationName: String,
    block: () -> DomainResult<T>,
): DomainResult<T> = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: IllegalArgumentException) {
    DomainResult.Failure(DomainError.Validation(e.message ?: "Validation failed during $operationName"))
} catch (e: Exception) {
    DomainResult.Failure(
        DomainError.Unexpected(
            message = "Persistence failure during $operationName: ${e.message ?: e::class.simpleName}",
            cause = e,
        ),
    )
}

internal fun <T, R> Flow<T>.mapAsDomainResult(
    operationName: String,
    transform: (T) -> DomainResult<R>,
): Flow<DomainResult<R>> = map(transform).catch { throwable ->
    if (throwable is CancellationException) throw throwable
    emit(
        DomainResult.Failure(
            DomainError.Unexpected(
                message = "Persistence stream failure during $operationName: ${throwable.message ?: throwable::class.simpleName}",
                cause = throwable,
            ),
        ),
    )
}

internal inline fun <T, R> mapListResults(
    items: List<T>,
    mapper: (T) -> DomainResult<R>,
): DomainResult<List<R>> {
    val mapped = ArrayList<R>(items.size)
    for (item in items) {
        when (val res = mapper(item)) {
            is DomainResult.Success -> mapped.add(res.value)
            is DomainResult.Failure -> return res
        }
    }
    return DomainResult.Success(mapped)
}
