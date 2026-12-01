package com.chessman.domain.usecase

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessClock
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessMove
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.GameRedoEntry
import com.chessman.domain.rules.ChessRulesEngine

/**
 * Reverts the last played move (or the last [plies] moves, e.g., 2 plies in AI matches),
 * pushing undone entries onto [ChessGame.redoEntries] and restoring prior evaluation/clock state.
 */
class UndoMoveUseCase {

    operator fun invoke(
        game: ChessGame,
        plies: Int = 1,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
    ): DomainResult<ChessGame> {
        if (plies < 1) {
            return DomainResult.Failure(DomainError.Validation("Undo ply count must be >= 1, got $plies"))
        }
        if (!game.canUndo || game.moveHistory.size < plies) {
            return DomainResult.Failure(DomainError.Validation("No moves available to undo"))
        }

        val cutIndex = game.moveHistory.size - plies
        val nextMoves = game.moveHistory.take(cutIndex)
        val nextPositions = game.positionHistory.take(cutIndex + 1)
        val nextClocks = game.clockHistory.take(cutIndex + 1)

        val undoneEntries = (cutIndex until game.moveHistory.size).map { idx ->
            GameRedoEntry(
                move = game.moveHistory[idx],
                positionAfter = game.positionHistory[idx + 1],
                clockAfter = game.clockHistory[idx + 1],
            )
        }
        // Store redo entries as a stack where last() is the next move to redo.
        val nextRedoEntries = game.redoEntries + undoneEntries.asReversed()

        return DomainResult.Success(
            rebuildGameState(
                base = game,
                moves = nextMoves,
                positions = nextPositions,
                clocks = nextClocks,
                redoEntries = nextRedoEntries,
                timestampEpochMillis = timestampEpochMillis,
            ),
        )
    }
}

/**
 * Re-applies the most recently undone move(s) from [ChessGame.redoEntries].
 */
class RedoMoveUseCase {

    operator fun invoke(
        game: ChessGame,
        plies: Int = 1,
        timestampEpochMillis: Long = game.updatedAtEpochMillis,
    ): DomainResult<ChessGame> {
        if (plies < 1) {
            return DomainResult.Failure(DomainError.Validation("Redo ply count must be >= 1, got $plies"))
        }
        if (!game.canRedo || game.redoEntries.size < plies) {
            return DomainResult.Failure(DomainError.Validation("No moves available to redo"))
        }

        val entriesToReplay = game.redoEntries.takeLast(plies).asReversed()
        val remainingRedo = game.redoEntries.dropLast(plies)

        val nextMoves = game.moveHistory + entriesToReplay.map { it.move }
        val nextPositions = game.positionHistory + entriesToReplay.map { it.positionAfter }
        val nextClocks = game.clockHistory + entriesToReplay.map { it.clockAfter }

        return DomainResult.Success(
            rebuildGameState(
                base = game,
                moves = nextMoves,
                positions = nextPositions,
                clocks = nextClocks,
                redoEntries = remainingRedo,
                timestampEpochMillis = timestampEpochMillis,
            ),
        )
    }
}

private fun rebuildGameState(
    base: ChessGame,
    moves: List<ChessMove>,
    positions: List<ChessPosition>,
    clocks: List<ChessClock?>,
    redoEntries: List<GameRedoEntry>,
    timestampEpochMillis: Long,
): ChessGame {
    val activePos = positions.last()
    val targetKey = ChessRulesEngine.positionKey(activePos)
    val repetitionCount = positions.count { ChessRulesEngine.positionKey(it) == targetKey }
    val evaluation = ChessRulesEngine.evaluatePosition(activePos, repetitionCount)
    val restoredClock = clocks.last()?.let { c ->
        if (evaluation.status.isTerminal) c.pause() else c.start(activePos.activeColor)
    }

    return base.copy(
        currentPosition = activePos,
        moveHistory = moves,
        positionHistory = positions,
        clockHistory = clocks,
        redoEntries = redoEntries,
        clock = restoredClock,
        status = evaluation.status,
        result = evaluation.result,
        drawAvailability = evaluation.drawAvailability,
        updatedAtEpochMillis = timestampEpochMillis,
    )
}
