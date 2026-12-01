package com.chessman.domain.usecase

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessClock
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.MaterialSummary
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.rules.PgnFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameplayDomainExtensionsTest {

    private val createGame = CreateGameUseCase()
    private val makeMove = MakeMoveUseCase()
    private val undoMove = UndoMoveUseCase()

    @Test
    fun `local practice game supports untimed play, undo, and redo`() {
        var game = (createGame(
            id = "practice-1",
            mode = GameMode.LOCAL_PRACTICE,
            whitePlayer = ChessPlayer.human("local_white", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("local_black", "Black", PieceColor.BLACK),
            clock = null,
            createdAtEpochMillis = 1_000L,
        ) as DomainResult.Success).value

        assertEquals(GameMode.LOCAL_PRACTICE, game.mode)
        assertNull(game.clock)

        game = (makeMove.bySan(game, "e4") as DomainResult.Success).value
        game = (makeMove.bySan(game, "e5") as DomainResult.Success).value
        assertEquals(2, game.plyCount)
        assertTrue(game.canUndo)

        game = (undoMove(game) as DomainResult.Success).value
        assertEquals(1, game.plyCount)
        assertTrue(game.canRedo)
    }

    @Test
    fun `makeMove deducts elapsedMillis before applying increment and pauseClock resumes cleanly`() {
        var game = (createGame(
            id = "timed-1",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("w", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("b", "Black", PieceColor.BLACK),
            clock = ChessClock.minutes(5, incrementSeconds = 2),
            createdAtEpochMillis = 1_000L,
        ) as DomainResult.Success).value

        game = (makeMove.bySan(game, "e4", timestampEpochMillis = 6_000L, elapsedMillis = 5_000L) as DomainResult.Success).value
        assertEquals(297_000L, game.clock?.whiteRemainingMillis)
        assertEquals(300_000L, game.clock?.blackRemainingMillis)
        assertEquals(PieceColor.BLACK, game.clock?.activeColor)
        assertTrue(game.clock?.isRunning == true)

        val paused = game.pauseClock(elapsedMillis = 3_000L, timestampEpochMillis = 9_000L)
        assertEquals(297_000L, paused.clock?.blackRemainingMillis)
        assertFalse(paused.clock?.isRunning == true)

        val resumed = paused.resumeClock(timestampEpochMillis = 10_000L)
        assertTrue(resumed.clock?.isRunning == true)
        assertEquals(PieceColor.BLACK, resumed.clock?.activeColor)

        val negativeElapsed = makeMove.bySan(resumed, "e5", elapsedMillis = -10L)
        assertTrue(negativeElapsed is DomainResult.Failure)
    }

    @Test
    fun `pgnFormatter and materialSummary accurately reflect captures, promotions, and result`() {
        var game = (createGame(
            id = "pgn-1",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("w", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("b", "Black", PieceColor.BLACK),
            clock = null,
        ) as DomainResult.Success).value

        for (san in listOf("e4", "d5", "exd5", "Qxd5")) {
            game = (makeMove.bySan(game, san) as DomainResult.Success).value
        }

        val summary = MaterialSummary.fromGame(game)
        assertEquals(listOf(PieceType.PAWN), summary.capturedByWhite.map { it.type })
        assertEquals(listOf(PieceType.PAWN), summary.capturedByBlack.map { it.type })
        assertEquals(0, summary.whiteAdvantage)
        assertEquals(0, summary.blackAdvantage)
        assertEquals("1. e4 d5 2. exd5 Qxd5 *", PgnFormatter.format(game))

        // Fool's mate result token
        var mateGame = (createGame(
            id = "mate-1",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("w", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("b", "Black", PieceColor.BLACK),
        ) as DomainResult.Success).value
        for (san in listOf("f3", "e5", "g4", "Qh4")) {
            mateGame = (makeMove.bySan(mateGame, san) as DomainResult.Success).value
        }
        assertEquals(GameStatus.CHECKMATE, mateGame.status)
        assertEquals("1. f3 e5 2. g4 Qh4# 0-1", PgnFormatter.format(mateGame))
    }
}
