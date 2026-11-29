package com.chessman.domain.usecase

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.gateway.ChessEngineGateway
import com.chessman.domain.gateway.EngineSearchResult
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.GameMode

/**
 * Queries [ChessEngineGateway] for the AI's best move in an active [GameMode.VS_AI] match.
 */
class FindBestAiMoveUseCase(
    private val engineGateway: ChessEngineGateway,
) {

    suspend operator fun invoke(game: ChessGame): DomainResult<EngineSearchResult> {
        if (game.status.isTerminal) {
            return DomainResult.Failure(
                DomainError.Validation("Cannot request AI move for finished game (${game.status})"),
            )
        }
        if (game.mode != GameMode.VS_AI) {
            return DomainResult.Failure(
                DomainError.Validation("AI move requested for non-AI game mode (${game.mode})"),
            )
        }
        val activePlayer = game.activePlayer
        if (activePlayer.isHuman) {
            return DomainResult.Failure(
                DomainError.Validation("Cannot request AI move during human player's turn"),
            )
        }
        val difficulty = activePlayer.difficulty
            ?: return DomainResult.Failure(
                DomainError.Validation("AI player '${activePlayer.id}' is missing ChessDifficulty"),
            )
        return engineGateway.findBestMove(game.currentPosition, difficulty)
    }
}
