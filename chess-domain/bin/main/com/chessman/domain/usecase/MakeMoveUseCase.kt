package com.chessman.domain.usecase

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square
import com.chessman.domain.rules.ChessRulesEngine
import com.chessman.domain.rules.SanCodec

/**
 * Validates and executes a legal move on a [ChessGame], updating notation,
 * clocks, repetition history, and FIDE terminal/draw status.
 */
class MakeMoveUseCase {

    operator fun invoke(
        game: ChessGame,
        from: Square,
        to: Square,
        promotion: PieceType? = null,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
        elapsedMillis: Long = 0L,
    ): DomainResult<ChessGame> {
        if (elapsedMillis < 0L) {
            return DomainResult.Failure(
                DomainError.Validation("elapsedMillis must be non-negative, got $elapsedMillis"),
            )
        }
        if (game.status.isTerminal) {
            return DomainResult.Failure(
                DomainError.Validation("Cannot make a move in finished game (${game.status})"),
            )
        }

        val moverColor = game.currentPosition.activeColor
        val (nextPosition, annotatedMove) = when (
            val moveResult = ChessRulesEngine.makeMove(game.currentPosition, from, to, promotion)
        ) {
            is DomainResult.Success -> moveResult.value
            is DomainResult.Failure -> return moveResult
        }

        val nextPositionHistory = game.positionHistory + nextPosition
        val targetKey = ChessRulesEngine.positionKey(nextPosition)
        val repetitionCount = nextPositionHistory.count { ChessRulesEngine.positionKey(it) == targetKey }
        val evaluation = ChessRulesEngine.evaluatePosition(nextPosition, repetitionCount)

        val tickedClock = game.clock?.let { current ->
            if (elapsedMillis > 0L) current.tick(elapsedMillis) else current
        }
        val nextClock = tickedClock?.completeMoveFor(moverColor)?.let { updated ->
            if (evaluation.status.isTerminal) updated.pause() else updated
        }

        return DomainResult.Success(
            game.copy(
                currentPosition = nextPosition,
                moveHistory = game.moveHistory + annotatedMove,
                positionHistory = nextPositionHistory,
                clockHistory = game.clockHistory + nextClock,
                redoEntries = emptyList(),
                clock = nextClock,
                status = evaluation.status,
                result = evaluation.result,
                drawAvailability = evaluation.drawAvailability,
                updatedAtEpochMillis = timestampEpochMillis,
            ),
        )
    }

    fun byUci(
        game: ChessGame,
        uci: String,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
        elapsedMillis: Long = 0L,
    ): DomainResult<ChessGame> {
        val legal = ChessRulesEngine.findLegalMoveByUci(game.currentPosition, uci)
            ?: return DomainResult.Failure(
                DomainError.Validation("Illegal or malformed UCI move '$uci'"),
            )
        return invoke(game, legal.from, legal.to, legal.promotion, timestampEpochMillis, elapsedMillis)
    }

    fun bySan(
        game: ChessGame,
        san: String,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
        elapsedMillis: Long = 0L,
    ): DomainResult<ChessGame> {
        val legal = when (val parsed = SanCodec.parseSan(game.currentPosition, san)) {
            is DomainResult.Success -> parsed.value
            is DomainResult.Failure -> return parsed
        }
        return invoke(game, legal.from, legal.to, legal.promotion, timestampEpochMillis, elapsedMillis)
    }
}
