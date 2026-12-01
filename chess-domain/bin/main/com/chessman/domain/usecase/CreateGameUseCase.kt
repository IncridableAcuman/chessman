package com.chessman.domain.usecase

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessClock
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.GameMode
import com.chessman.domain.rules.FenCodec

/**
 * Creates a new [ChessGame] from either the standard initial position or a validated FEN string.
 */
class CreateGameUseCase {

    operator fun invoke(
        id: String,
        mode: GameMode,
        whitePlayer: ChessPlayer,
        blackPlayer: ChessPlayer,
        initialFen: String? = null,
        clock: ChessClock? = null,
        createdAtEpochMillis: Long = 0L,
    ): DomainResult<ChessGame> {
        if (id.isBlank()) {
            return DomainResult.Failure(DomainError.Validation("Game id must not be blank"))
        }

        val initialPosition = if (initialFen == null) {
            ChessPosition.initial()
        } else {
            when (val parsed = FenCodec.parse(initialFen)) {
                is DomainResult.Success -> parsed.value
                is DomainResult.Failure -> return parsed
            }
        }

        return DomainResult.Success(
            ChessGame.create(
                id = id,
                mode = mode,
                whitePlayer = whitePlayer,
                blackPlayer = blackPlayer,
                initialPosition = initialPosition,
                clock = clock,
                createdAtEpochMillis = createdAtEpochMillis,
            ),
        )
    }
}
