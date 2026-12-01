package com.chessman.domain.usecase

import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameHistoryRecord
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.model.WinReason
import org.junit.Assert.assertEquals
import org.junit.Test

class PersistenceDomainModelsAndStatsTest {

    private val calculateStats = CalculatePlayerStatisticsUseCase()

    @Test
    fun `calculate player statistics derives wins, losses, draws from completed matches only`() {
        val localId = LocalPlayerProfile.DEFAULT_ID
        val localWhite = ChessPlayer.human(localId, "Guest", PieceColor.WHITE)
        val localBlack = ChessPlayer.human(localId, "Guest", PieceColor.BLACK)
        val aiBlack = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.MEDIUM)
        val aiWhite = ChessPlayer.ai(PieceColor.WHITE, ChessDifficulty.EASY)
        val friendBlack = ChessPlayer.human("friend_1", "Friend", PieceColor.BLACK)

        val games = listOf(
            // Win as White vs AI
            sampleRecord(
                gameId = "g1",
                mode = GameMode.VS_AI,
                white = localWhite,
                black = aiBlack,
                status = GameStatus.CHECKMATE,
                result = ChessGameResult.Win(PieceColor.WHITE, WinReason.CHECKMATE),
            ),
            // Loss as Black vs AI
            sampleRecord(
                gameId = "g2",
                mode = GameMode.VS_AI,
                white = aiWhite,
                black = localBlack,
                status = GameStatus.RESIGNED,
                result = ChessGameResult.Win(PieceColor.WHITE, WinReason.RESIGNATION),
            ),
            // Draw vs friend
            sampleRecord(
                gameId = "g3",
                mode = GameMode.LOCAL_MULTIPLAYER,
                white = localWhite,
                black = friendBlack,
                status = GameStatus.STALEMATE,
                result = ChessGameResult.Draw(DrawReason.STALEMATE, isAutomatic = true),
            ),
            // Ongoing game should be ignored
            sampleRecord(
                gameId = "g4",
                mode = GameMode.VS_AI,
                white = localWhite,
                black = aiBlack,
                status = GameStatus.ACTIVE,
                result = ChessGameResult.Ongoing,
            ),
            // Same-ID pass-and-play should be ignored rather than double-counting W+L
            sampleRecord(
                gameId = "g5",
                mode = GameMode.LOCAL_MULTIPLAYER,
                white = localWhite,
                black = localBlack,
                status = GameStatus.CHECKMATE,
                result = ChessGameResult.Win(PieceColor.WHITE, WinReason.CHECKMATE),
            ),
        )

        val stats = calculateStats(
            games = games,
            playerId = localId,
            currentRating = 1320,
            peakRating = 1350,
            puzzlesSolved = 14,
            currentPuzzleStreak = 3,
            bestPuzzleStreak = 7,
            updatedAtEpochMillis = 99_000L,
        )

        assertEquals(3, stats.gamesPlayed)
        assertEquals(1, stats.wins)
        assertEquals(1, stats.losses)
        assertEquals(1, stats.draws)
        assertEquals(1320, stats.currentRating)
        assertEquals(1350, stats.peakRating)
        assertEquals(14, stats.puzzlesSolved)
        assertEquals(3, stats.currentPuzzleStreak)
        assertEquals(7, stats.bestPuzzleStreak)
        assertEquals(99_000L, stats.updatedAtEpochMillis)
    }

    @Test
    fun `settings enum parsers fall back safely on invalid or null stored values`() {
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromStored("dark"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromStored("LIGHT"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStored("unknown_theme"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromStored(null))

        assertEquals(AppLanguage.UZ, AppLanguage.fromStored("uz"))
        assertEquals(AppLanguage.RU, AppLanguage.fromStored("RU"))
        assertEquals(AppLanguage.EN, AppLanguage.fromStored("fr"))
        assertEquals(AppLanguage.EN, AppLanguage.fromStored(null))

        assertEquals(BoardTheme.WALNUT, BoardTheme.fromStored("walnut"))
        assertEquals(BoardTheme.CLASSIC, BoardTheme.fromStored("neon_pink"))

        assertEquals(PieceTheme.NEO, PieceTheme.fromStored("NEO"))
        assertEquals(PieceTheme.STAUNTON, PieceTheme.fromStored("invalid_piece"))

        val defaults = AppSettings()
        assertEquals(AppThemeMode.SYSTEM, defaults.themeMode)
        assertEquals(AppLanguage.EN, defaults.language)
        assertEquals(GameMode.LOCAL_MULTIPLAYER, defaults.lastSelectedGameMode)
    }

    private fun sampleRecord(
        gameId: String,
        mode: GameMode,
        white: ChessPlayer,
        black: ChessPlayer,
        status: GameStatus,
        result: ChessGameResult,
    ): GameHistoryRecord = GameHistoryRecord(
        gameId = gameId,
        localPlayerId = LocalPlayerProfile.DEFAULT_ID,
        whitePlayer = white,
        blackPlayer = black,
        mode = mode,
        status = status,
        result = result,
        startedAtEpochMillis = 1_000L,
        endedAtEpochMillis = if (status.isTerminal) 2_000L else null,
        initialFen = ChessPosition.INITIAL_FEN,
        finalFen = ChessPosition.INITIAL_FEN,
        moveCount = 10,
    )
}
