package com.chessman.domain.usecase

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.DrawClaimType
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.WinReason

/**
 * Ends an active game by player resignation.
 */
class ResignGameUseCase {

    operator fun invoke(
        game: ChessGame,
        resigningColor: PieceColor,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
    ): DomainResult<ChessGame> {
        if (game.status.isTerminal) {
            return DomainResult.Failure(DomainError.Validation("Game is already finished (${game.status})"))
        }
        return DomainResult.Success(
            game.copy(
                clock = game.clock?.pause(),
                status = GameStatus.RESIGNED,
                result = ChessGameResult.Win(
                    winner = resigningColor.opposite(),
                    reason = WinReason.RESIGNATION,
                ),
                updatedAtEpochMillis = timestampEpochMillis,
            ),
        )
    }
}

/**
 * Claims an eligible FIDE draw (threefold repetition or fifty-move rule).
 */
class ClaimDrawUseCase {

    operator fun invoke(
        game: ChessGame,
        claimType: DrawClaimType,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
    ): DomainResult<ChessGame> {
        if (game.status.isTerminal) {
            return DomainResult.Failure(DomainError.Validation("Game is already finished (${game.status})"))
        }

        val (eligible, nextStatus, reason) = when (claimType) {
            DrawClaimType.THREEFOLD_REPETITION -> Triple(
                game.drawAvailability.canClaimThreefoldRepetition,
                GameStatus.DRAW_THREEFOLD_REPETITION,
                DrawReason.THREEFOLD_REPETITION,
            )
            DrawClaimType.FIFTY_MOVE_RULE -> Triple(
                game.drawAvailability.canClaimFiftyMoveRule,
                GameStatus.DRAW_FIFTY_MOVE_RULE,
                DrawReason.FIFTY_MOVE_RULE,
            )
        }

        if (!eligible) {
            return DomainResult.Failure(
                DomainError.Validation("Draw claim $claimType is not currently eligible"),
            )
        }

        return DomainResult.Success(
            game.copy(
                clock = game.clock?.pause(),
                status = nextStatus,
                result = ChessGameResult.Draw(reason = reason, isAutomatic = false),
                updatedAtEpochMillis = timestampEpochMillis,
            ),
        )
    }
}

/**
 * Ends an active game by mutual draw agreement.
 */
class AgreeDrawUseCase {

    operator fun invoke(
        game: ChessGame,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
    ): DomainResult<ChessGame> {
        if (game.status.isTerminal) {
            return DomainResult.Failure(DomainError.Validation("Game is already finished (${game.status})"))
        }
        return DomainResult.Success(
            game.copy(
                clock = game.clock?.pause(),
                status = GameStatus.DRAW_AGREEMENT,
                result = ChessGameResult.Draw(reason = DrawReason.AGREEMENT, isAutomatic = false),
                updatedAtEpochMillis = timestampEpochMillis,
            ),
        )
    }
}

/**
 * Resolves a flag/timeout event under FIDE Article 6.9:
 * - Win for the opponent if they retain any potential mating material (anything beyond a lone king).
 * - Draw by insufficient material if the opponent has only a bare king.
 */
class TimeoutGameUseCase {

    operator fun invoke(
        game: ChessGame,
        flaggedColor: PieceColor,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
    ): DomainResult<ChessGame> {
        if (game.status.isTerminal) {
            return DomainResult.Failure(DomainError.Validation("Game is already finished (${game.status})"))
        }

        val opponent = flaggedColor.opposite()
        val opponentPieces = game.currentPosition.board.pieces(opponent)
        val opponentHasOnlyKing = opponentPieces.size == 1 &&
            opponentPieces[0].second.type == PieceType.KING

        val (nextStatus, nextResult) = if (opponentHasOnlyKing) {
            GameStatus.DRAW_INSUFFICIENT_MATERIAL to ChessGameResult.Draw(
                reason = DrawReason.INSUFFICIENT_MATERIAL,
                isAutomatic = true,
            )
        } else {
            GameStatus.TIMEOUT to ChessGameResult.Win(
                winner = opponent,
                reason = WinReason.TIMEOUT,
            )
        }

        return DomainResult.Success(
            game.copy(
                clock = game.clock?.pause(),
                status = nextStatus,
                result = nextResult,
                updatedAtEpochMillis = timestampEpochMillis,
            ),
        )
    }
}
