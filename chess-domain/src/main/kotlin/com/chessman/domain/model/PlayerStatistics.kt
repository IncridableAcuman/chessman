package com.chessman.domain.model

/**
 * Immutable player performance and progression metrics.
 */
data class PlayerStatistics(
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val currentRating: Int = 1200,
    val peakRating: Int = 1200,
    val puzzlesSolved: Int = 0,
    val currentPuzzleStreak: Int = 0,
    val bestPuzzleStreak: Int = 0,
    val updatedAtEpochMillis: Long = 0L,
) {
    init {
        require(gamesPlayed >= 0 && wins >= 0 && losses >= 0 && draws >= 0) {
            "Game counts must be non-negative"
        }
        require(wins + losses + draws <= gamesPlayed) {
            "Sum of wins, losses, and draws cannot exceed gamesPlayed"
        }
        require(currentRating >= 0 && peakRating >= currentRating) {
            "Invalid rating invariants: current=$currentRating peak=$peakRating"
        }
        require(puzzlesSolved >= 0 && currentPuzzleStreak >= 0 && bestPuzzleStreak >= currentPuzzleStreak) {
            "Invalid puzzle streak invariants"
        }
        require(updatedAtEpochMillis >= 0L) {
            "updatedAtEpochMillis must be non-negative"
        }
    }

    val winPercentage: Double
        get() = if (gamesPlayed == 0) 0.0 else (wins.toDouble() / gamesPlayed.toDouble()) * 100.0
}
