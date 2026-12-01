package com.chessman.domain.model

/**
 * Tactical puzzle domain entity.
 */
data class ChessPuzzle(
    val id: String,
    val title: String,
    val initialFen: String,
    val solutionUciMoves: List<String>,
    val rating: Int,
    val difficulty: ChessDifficulty,
    val theme: PuzzleTheme,
    val isDaily: Boolean = false,
) {
    init {
        require(id.isNotBlank()) { "Puzzle id must not be blank" }
        require(title.isNotBlank()) { "Puzzle title must not be blank" }
        require(initialFen.isNotBlank()) { "Puzzle FEN must not be blank" }
        require(solutionUciMoves.isNotEmpty()) { "Puzzle must contain at least one solution move" }
        require(rating >= 0) { "Puzzle rating must be non-negative" }
    }
}

enum class PuzzleTheme {
    MATE_IN_ONE,
    MATE_IN_TWO,
    FORK,
    PIN,
    SKEWER,
    DISCOVERED_ATTACK,
    SACRIFICE,
    ENDGAME,
}
