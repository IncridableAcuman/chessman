package com.chessman.domain.model

/**
 * Persistence-friendly summary record of a completed or active chess match.
 * [moveCount] represents the total number of half-moves (plies) played.
 */
data class GameHistoryRecord(
    val gameId: String,
    val localPlayerId: String? = null,
    val whitePlayer: ChessPlayer,
    val blackPlayer: ChessPlayer,
    val mode: GameMode,
    val status: GameStatus,
    val result: ChessGameResult,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long? = null,
    val initialFen: String,
    val finalFen: String,
    val moveCount: Int,
    val pgn: String? = null,
    val durationMillis: Long? = null,
) {
    init {
        require(gameId.isNotBlank()) { "gameId must not be blank" }
        require(whitePlayer.color == PieceColor.WHITE) { "whitePlayer must play WHITE" }
        require(blackPlayer.color == PieceColor.BLACK) { "blackPlayer must play BLACK" }
        require(startedAtEpochMillis >= 0L) { "startedAtEpochMillis must be non-negative" }
        if (endedAtEpochMillis != null) {
            require(endedAtEpochMillis >= startedAtEpochMillis) {
                "endedAtEpochMillis ($endedAtEpochMillis) must be >= startedAtEpochMillis ($startedAtEpochMillis)"
            }
        }
        require(initialFen.isNotBlank()) { "initialFen must not be blank" }
        require(finalFen.isNotBlank()) { "finalFen must not be blank" }
        require(moveCount >= 0) { "moveCount must be non-negative" }
        if (durationMillis != null) {
            require(durationMillis >= 0L) { "durationMillis must be non-negative" }
        }
    }
}

/**
 * High-level result category for filtering game history.
 */
enum class GameResultFilter {
    ONGOING,
    WIN,
    DRAW,
}

/**
 * Lightweight summary of a saved unfinished match for resume lists.
 */
data class SavedGameSummary(
    val gameId: String,
    val mode: GameMode,
    val whitePlayer: ChessPlayer,
    val blackPlayer: ChessPlayer,
    val currentFen: String,
    val activeColor: PieceColor,
    val halfmoveClock: Int,
    val fullmoveNumber: Int,
    val moveCount: Int,
    val savedAtEpochMillis: Long,
) {
    init {
        require(gameId.isNotBlank()) { "gameId must not be blank" }
        require(whitePlayer.color == PieceColor.WHITE) { "whitePlayer must play WHITE" }
        require(blackPlayer.color == PieceColor.BLACK) { "blackPlayer must play BLACK" }
        require(currentFen.isNotBlank()) { "currentFen must not be blank" }
        require(halfmoveClock >= 0) { "halfmoveClock must be non-negative" }
        require(fullmoveNumber >= 1) { "fullmoveNumber must be >= 1" }
        require(moveCount >= 0) { "moveCount must be non-negative" }
        require(savedAtEpochMillis >= 0L) { "savedAtEpochMillis must be non-negative" }
    }
}
