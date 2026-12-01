package com.chessman.domain.usecase

import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.GameHistoryRecord
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PlayerStatistics

/**
 * Derives win/loss/draw totals deterministically from persisted game history records
 * and combines them with stored rating and puzzle progression values.
 */
class CalculatePlayerStatisticsUseCase {

    operator fun invoke(
        games: List<GameHistoryRecord>,
        playerId: String,
        currentRating: Int = DEFAULT_RATING,
        peakRating: Int = DEFAULT_RATING,
        puzzlesSolved: Int = 0,
        currentPuzzleStreak: Int = 0,
        bestPuzzleStreak: Int = 0,
        updatedAtEpochMillis: Long = 0L,
    ): PlayerStatistics {
        var wins = 0
        var losses = 0
        var draws = 0

        for (record in games) {
            if (!record.status.isTerminal) continue
            val playerColor = resolvePlayerColor(record, playerId) ?: continue

            when (val result = record.result) {
                is ChessGameResult.Ongoing -> Unit
                is ChessGameResult.Draw -> draws++
                is ChessGameResult.Win -> {
                    if (result.winner == playerColor) {
                        wins++
                    } else {
                        losses++
                    }
                }
            }
        }

        val resolvedCurrentRating = currentRating.coerceAtLeast(0)
        val resolvedPeakRating = maxOf(resolvedCurrentRating, peakRating.coerceAtLeast(0))
        val resolvedPuzzlesSolved = puzzlesSolved.coerceAtLeast(0)
        val resolvedCurrentStreak = currentPuzzleStreak.coerceAtLeast(0)
        val resolvedBestStreak = maxOf(resolvedCurrentStreak, bestPuzzleStreak.coerceAtLeast(0))

        return PlayerStatistics(
            gamesPlayed = wins + losses + draws,
            wins = wins,
            losses = losses,
            draws = draws,
            currentRating = resolvedCurrentRating,
            peakRating = resolvedPeakRating,
            puzzlesSolved = resolvedPuzzlesSolved,
            currentPuzzleStreak = resolvedCurrentStreak,
            bestPuzzleStreak = resolvedBestStreak,
            updatedAtEpochMillis = updatedAtEpochMillis.coerceAtLeast(0L),
        )
    }

    private fun resolvePlayerColor(record: GameHistoryRecord, playerId: String): PieceColor? {
        val isWhite = record.whitePlayer.id == playerId
        val isBlack = record.blackPlayer.id == playerId
        return when {
            isWhite && !isBlack -> PieceColor.WHITE
            isBlack && !isWhite -> PieceColor.BLACK
            // Pass-and-play against self with identical IDs is excluded to avoid ambiguous W/L attribution,
            // unless VS_AI uniquely identifies the human side.
            record.mode == GameMode.VS_AI && record.whitePlayer.isHuman != record.blackPlayer.isHuman -> {
                if (record.whitePlayer.isHuman) PieceColor.WHITE else PieceColor.BLACK
            }
            else -> null
        }
    }

    companion object {
        const val DEFAULT_RATING: Int = 1200
    }
}
