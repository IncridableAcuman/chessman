package com.chessman.domain.model

import com.chessman.domain.rules.ChessRulesEngine

/**
 * Snapshot of an undone move enabling deterministic redo without losing notation or clock state.
 */
data class GameRedoEntry(
    val move: ChessMove,
    val positionAfter: ChessPosition,
    val clockAfter: ChessClock?,
)

/**
 * Aggregate root representing a complete chess match, its move/position history,
 * undo/redo state, clock, and FIDE outcome evaluation.
 */
data class ChessGame(
    val id: String,
    val mode: GameMode,
    val whitePlayer: ChessPlayer,
    val blackPlayer: ChessPlayer,
    val initialPosition: ChessPosition,
    val currentPosition: ChessPosition,
    val moveHistory: List<ChessMove> = emptyList(),
    val positionHistory: List<ChessPosition> = listOf(initialPosition),
    val clockHistory: List<ChessClock?> = listOf(null),
    val redoEntries: List<GameRedoEntry> = emptyList(),
    val clock: ChessClock? = null,
    val status: GameStatus = GameStatus.ACTIVE,
    val result: ChessGameResult = ChessGameResult.Ongoing,
    val drawAvailability: DrawAvailability = DrawAvailability(),
    val createdAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
) {
    init {
        require(id.isNotBlank()) { "Game id must not be blank" }
        require(whitePlayer.color == PieceColor.WHITE) { "whitePlayer must play WHITE" }
        require(blackPlayer.color == PieceColor.BLACK) { "blackPlayer must play BLACK" }
        require(positionHistory.size == moveHistory.size + 1) {
            "positionHistory size (${positionHistory.size}) must equal moveHistory.size + 1 (${moveHistory.size + 1})"
        }
        require(clockHistory.size == moveHistory.size + 1) {
            "clockHistory size (${clockHistory.size}) must equal moveHistory.size + 1 (${moveHistory.size + 1})"
        }
    }

    val activePlayer: ChessPlayer
        get() = when (currentPosition.activeColor) {
            PieceColor.WHITE -> whitePlayer
            PieceColor.BLACK -> blackPlayer
        }

    val plyCount: Int
        get() = moveHistory.size

    val canUndo: Boolean
        get() = moveHistory.isNotEmpty() &&
            status != GameStatus.RESIGNED &&
            status != GameStatus.TIMEOUT &&
            status != GameStatus.DRAW_AGREEMENT

    val canRedo: Boolean
        get() = redoEntries.isNotEmpty() && !status.isTerminal

    fun playerFor(color: PieceColor): ChessPlayer = when (color) {
        PieceColor.WHITE -> whitePlayer
        PieceColor.BLACK -> blackPlayer
    }

    /**
     * Returns a copy with [elapsedMillis] deducted from the active player's clock and the clock paused.
     */
    fun pauseClock(
        elapsedMillis: Long = 0L,
        timestampEpochMillis: Long = updatedAtEpochMillis,
    ): ChessGame {
        val currentClock = clock ?: return this
        if (status.isTerminal) return this
        val ticked = if (elapsedMillis > 0L) currentClock.tick(elapsedMillis) else currentClock
        return copy(
            clock = ticked.pause(),
            updatedAtEpochMillis = timestampEpochMillis,
        )
    }

    /**
     * Returns a copy with the clock running for the current active player if the game is not terminal.
     */
    fun resumeClock(
        timestampEpochMillis: Long = updatedAtEpochMillis,
    ): ChessGame {
        val currentClock = clock ?: return this
        if (status.isTerminal) return this
        return copy(
            clock = currentClock.start(currentPosition.activeColor),
            updatedAtEpochMillis = timestampEpochMillis,
        )
    }

    fun repetitionCountFor(position: ChessPosition = currentPosition): Int {
        val targetKey = ChessRulesEngine.positionKey(position)
        var count = 0
        for (historical in positionHistory) {
            if (ChessRulesEngine.positionKey(historical) == targetKey) {
                count++
            }
        }
        return count
    }

    companion object {
        fun create(
            id: String,
            mode: GameMode,
            whitePlayer: ChessPlayer,
            blackPlayer: ChessPlayer,
            initialPosition: ChessPosition = ChessPosition.initial(),
            clock: ChessClock? = null,
            createdAtEpochMillis: Long = 0L,
        ): ChessGame {
            val initialClock = clock?.start(initialPosition.activeColor)
            val evaluation = ChessRulesEngine.evaluatePosition(initialPosition, repetitionCount = 1)
            val finalClock = if (evaluation.status.isTerminal) initialClock?.pause() else initialClock

            return ChessGame(
                id = id,
                mode = mode,
                whitePlayer = whitePlayer,
                blackPlayer = blackPlayer,
                initialPosition = initialPosition,
                currentPosition = initialPosition,
                moveHistory = emptyList(),
                positionHistory = listOf(initialPosition),
                clockHistory = listOf(finalClock),
                redoEntries = emptyList(),
                clock = finalClock,
                status = evaluation.status,
                result = evaluation.result,
                drawAvailability = evaluation.drawAvailability,
                createdAtEpochMillis = createdAtEpochMillis,
                updatedAtEpochMillis = createdAtEpochMillis,
            )
        }
    }
}
