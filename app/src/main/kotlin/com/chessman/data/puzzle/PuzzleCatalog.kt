package com.chessman.data.puzzle

import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPuzzle
import com.chessman.domain.model.PuzzleTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline tactical puzzle library shipped with the app.
 *
 * Every position is a legal FEN with White to move; solution moves are UCI strings
 * applied in order. `PuzzleCatalogTest` re-validates legality and the mate outcome of
 * each entry against the same rules engine the UI uses, so the catalog cannot drift.
 */
@Singleton
class PuzzleCatalog @Inject constructor() {

    val puzzles: List<ChessPuzzle> = listOf(
        ChessPuzzle(
            id = "back_rank_rook",
            title = "Back-rank rook mate",
            initialFen = "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1",
            solutionUciMoves = listOf("a1a8"),
            rating = 900,
            difficulty = ChessDifficulty.BEGINNER,
            theme = PuzzleTheme.MATE_IN_ONE,
            isDaily = true,
        ),
        ChessPuzzle(
            id = "queen_support_mate",
            title = "Queen supported by the king",
            initialFen = "7k/8/5KQ1/8/8/8/8/8 w - - 0 1",
            solutionUciMoves = listOf("g6g7"),
            rating = 1000,
            difficulty = ChessDifficulty.EASY,
            theme = PuzzleTheme.MATE_IN_ONE,
        ),
        ChessPuzzle(
            id = "rook_seventh_rank",
            title = "Rook seals the back rank",
            initialFen = "7k/5K2/8/8/8/8/8/R7 w - - 0 1",
            solutionUciMoves = listOf("a1h1"),
            rating = 950,
            difficulty = ChessDifficulty.BEGINNER,
            theme = PuzzleTheme.MATE_IN_ONE,
        ),
        ChessPuzzle(
            id = "knight_fork",
            title = "Knight fork on c7",
            initialFen = "k3q3/8/8/3N4/8/8/8/7K w - - 0 1",
            solutionUciMoves = listOf("d5c7"),
            rating = 1200,
            difficulty = ChessDifficulty.MEDIUM,
            theme = PuzzleTheme.FORK,
        ),
        ChessPuzzle(
            id = "corner_king_mate",
            title = "Confine the king in the corner",
            initialFen = "k7/8/1K6/8/8/8/8/7R w - - 0 1",
            solutionUciMoves = listOf("h1h8"),
            rating = 1050,
            difficulty = ChessDifficulty.EASY,
            theme = PuzzleTheme.MATE_IN_ONE,
        ),
        ChessPuzzle(
            id = "queen_h4_mate",
            title = "Queen mates along the h-file",
            initialFen = "3Q4/6pp/8/8/8/8/5K2/7k w - - 0 1",
            solutionUciMoves = listOf("d8h4"),
            rating = 1100,
            difficulty = ChessDifficulty.EASY,
            theme = PuzzleTheme.MATE_IN_ONE,
        ),
    )

    fun findById(puzzleId: String): ChessPuzzle? = puzzles.firstOrNull { it.id == puzzleId }

    val dailyPuzzle: ChessPuzzle
        get() = puzzles.firstOrNull { it.isDaily } ?: puzzles.first()
}

/**
 * Tracks puzzles solved during the current app session so the list can show a check mark
 * without introducing a new database table.
 */
@Singleton
class PuzzleSessionProgress @Inject constructor() {

    private val solvedIds = MutableStateFlow<Set<String>>(emptySet())
    val solved: StateFlow<Set<String>> = solvedIds.asStateFlow()

    fun markSolved(puzzleId: String) {
        solvedIds.update { it + puzzleId }
    }
}
