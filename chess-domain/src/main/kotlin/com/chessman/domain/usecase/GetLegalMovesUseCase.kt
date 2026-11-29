package com.chessman.domain.usecase

import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessMove
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.Square
import com.chessman.domain.rules.ChessRulesEngine

/**
 * Queries legal moves for a [ChessPosition] or [ChessGame], optionally filtered by origin square.
 */
class GetLegalMovesUseCase {

    operator fun invoke(position: ChessPosition, fromSquare: Square? = null): List<ChessMove> =
        if (fromSquare == null) {
            ChessRulesEngine.generateLegalMoves(position)
        } else {
            ChessRulesEngine.generateLegalMovesFrom(position, fromSquare)
        }

    operator fun invoke(game: ChessGame, fromSquare: Square? = null): List<ChessMove> {
        if (game.status.isTerminal) return emptyList()
        return invoke(game.currentPosition, fromSquare)
    }
}
