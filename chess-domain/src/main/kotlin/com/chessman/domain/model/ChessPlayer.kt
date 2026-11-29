package com.chessman.domain.model

/**
 * Represents a human or AI participant in a chess match.
 */
data class ChessPlayer(
    val id: String,
    val name: String,
    val color: PieceColor,
    val isHuman: Boolean = true,
    val rating: Int? = null,
    val difficulty: ChessDifficulty? = null,
) {
    init {
        require(id.isNotBlank()) { "Player id must not be blank" }
        require(name.isNotBlank()) { "Player name must not be blank" }
        if (rating != null) {
            require(rating >= 0) { "Player rating must be non-negative, got $rating" }
        }
        if (!isHuman) {
            require(difficulty != null) { "AI player must specify ChessDifficulty" }
        }
    }

    companion object {
        fun human(
            id: String,
            name: String,
            color: PieceColor,
            rating: Int? = null,
        ): ChessPlayer = ChessPlayer(
            id = id,
            name = name,
            color = color,
            isHuman = true,
            rating = rating,
            difficulty = null,
        )

        fun ai(
            color: PieceColor,
            difficulty: ChessDifficulty,
            name: String = "Stockfish (${difficulty.name.lowercase().replaceFirstChar(Char::uppercase)})",
        ): ChessPlayer = ChessPlayer(
            id = "ai_${difficulty.name.lowercase()}_${color.name.lowercase()}",
            name = name,
            color = color,
            isHuman = false,
            rating = difficulty.targetElo,
            difficulty = difficulty,
        )
    }
}
