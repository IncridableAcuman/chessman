package com.chessman.domain.usecase

import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessClock
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.ChessPuzzle
import com.chessman.domain.model.DrawClaimType
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PlayerStatistics
import com.chessman.domain.model.PuzzleTheme
import com.chessman.domain.model.Square
import com.chessman.domain.model.WinReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessGameAndUseCasesTest {

    private val createGame = CreateGameUseCase()
    private val getLegalMoves = GetLegalMovesUseCase()
    private val makeMove = MakeMoveUseCase()
    private val undoMove = UndoMoveUseCase()
    private val redoMove = RedoMoveUseCase()
    private val resignGame = ResignGameUseCase()
    private val claimDraw = ClaimDrawUseCase()
    private val agreeDraw = AgreeDrawUseCase()
    private val timeoutGame = TimeoutGameUseCase()
    private val evaluatePosition = EvaluatePositionUseCase()

    private fun newLocalGame(
        initialFen: String? = null,
        clock: ChessClock? = ChessClock.minutes(5, incrementSeconds = 3),
    ): ChessGame {
        val res = createGame(
            id = "game-1",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("w1", "Alice", PieceColor.WHITE, rating = 1400),
            blackPlayer = ChessPlayer.human("b1", "Bob", PieceColor.BLACK, rating = 1450),
            initialFen = initialFen,
            clock = clock,
            createdAtEpochMillis = 1_000L,
        )
        assertTrue(res is DomainResult.Success)
        return (res as DomainResult.Success).value
    }

    @Test
    fun `makeMove, undo, and redo preserve position, SAN, clock, and branch clearing`() {
        var game = newLocalGame()
        assertEquals(20, getLegalMoves(game).size)
        assertFalse(game.canUndo)
        assertFalse(game.canRedo)

        game = (makeMove.bySan(game, "e4", timestampEpochMillis = 2_000L) as DomainResult.Success).value
        game = (makeMove.byUci(game, "e7e5", timestampEpochMillis = 3_000L) as DomainResult.Success).value
        assertEquals(2, game.plyCount)
        assertEquals("e4", game.moveHistory[0].notation?.san)
        assertEquals("e5", game.moveHistory[1].notation?.san)
        assertEquals(303_000L, game.clock?.whiteRemainingMillis)
        assertEquals(303_000L, game.clock?.blackRemainingMillis)
        assertTrue(game.canUndo)

        // Undo 1 ply
        game = (undoMove(game, plies = 1) as DomainResult.Success).value
        assertEquals(1, game.plyCount)
        assertEquals(PieceColor.BLACK, game.currentPosition.activeColor)
        assertEquals(300_000L, game.clock?.blackRemainingMillis)
        assertTrue(game.canRedo)

        // Redo 1 ply
        game = (redoMove(game, plies = 1) as DomainResult.Success).value
        assertEquals(2, game.plyCount)
        assertEquals(PieceColor.WHITE, game.currentPosition.activeColor)
        assertEquals(303_000L, game.clock?.blackRemainingMillis)
        assertFalse(game.canRedo)

        // Undo 2 plies then branch with d4 -> clears redoEntries
        game = (undoMove(game, plies = 2) as DomainResult.Success).value
        assertEquals(0, game.plyCount)
        assertTrue(game.canRedo)

        game = (makeMove.bySan(game, "d4") as DomainResult.Success).value
        assertFalse(game.canRedo)
        assertEquals("d4", game.moveHistory.single().notation?.san)
    }

    @Test
    fun `threefold repetition claimable at 3 and automatic fivefold at 5`() {
        var game = newLocalGame(clock = null)

        // Repeat knight moves back and forth: Nf3 Nf6 Ng1 Ng8
        val cycle = listOf("g1f3", "g8f6", "f3g1", "f6g8")
        // After 1st cycle -> initial position appears twice
        for (uci in cycle) {
            game = (makeMove.byUci(game, uci) as DomainResult.Success).value
        }
        assertFalse(game.drawAvailability.canClaimThreefoldRepetition)
        assertTrue(claimDraw(game, DrawClaimType.THREEFOLD_REPETITION) is DomainResult.Failure)

        // After 2nd cycle -> initial position appears 3 times -> threefold claimable
        for (uci in cycle) {
            game = (makeMove.byUci(game, uci) as DomainResult.Success).value
        }
        assertTrue(game.drawAvailability.canClaimThreefoldRepetition)
        assertEquals(GameStatus.ACTIVE, game.status)

        val claimed = claimDraw(game, DrawClaimType.THREEFOLD_REPETITION) as DomainResult.Success
        assertEquals(GameStatus.DRAW_THREEFOLD_REPETITION, claimed.value.status)
        assertEquals(
            ChessGameResult.Draw(DrawReason.THREEFOLD_REPETITION, isAutomatic = false),
            claimed.value.result,
        )

        // Continue original game through cycles 3 and 4 -> 5th appearance triggers automatic fivefold draw
        for (repeat in 1..2) {
            for (uci in cycle) {
                game = (makeMove.byUci(game, uci) as DomainResult.Success).value
            }
        }
        assertEquals(GameStatus.DRAW_FIVEFOLD_REPETITION, game.status)
        assertEquals(
            ChessGameResult.Draw(DrawReason.FIVEFOLD_REPETITION, isAutomatic = true),
            game.result,
        )
    }

    @Test
    fun `fifty move claimable and seventy-five move automatic`() {
        val fen99 = "4k3/8/8/8/8/8/3R4/4K3 w - - 99 60"
        var game = newLocalGame(initialFen = fen99, clock = null)
        assertFalse(game.drawAvailability.canClaimFiftyMoveRule)

        game = (makeMove(game, Square.fromAlgebraic("d2"), Square.fromAlgebraic("c2")) as DomainResult.Success).value
        assertTrue(game.drawAvailability.canClaimFiftyMoveRule)

        val claimed = claimDraw(game, DrawClaimType.FIFTY_MOVE_RULE) as DomainResult.Success
        assertEquals(GameStatus.DRAW_FIFTY_MOVE_RULE, claimed.value.status)

        val fen149 = "4k3/8/8/8/8/8/3R4/4K3 w - - 149 85"
        var game150 = newLocalGame(initialFen = fen149, clock = null)
        game150 = (makeMove(game150, Square.fromAlgebraic("d2"), Square.fromAlgebraic("c2")) as DomainResult.Success).value
        assertEquals(GameStatus.DRAW_SEVENTY_FIVE_MOVE_RULE, game150.status)
    }

    @Test
    fun `resignation, draw agreement, timeout, and undo from checkmate behave properly`() {
        val game = newLocalGame()
        val resigned = (resignGame(game, PieceColor.WHITE) as DomainResult.Success).value
        assertEquals(GameStatus.RESIGNED, resigned.status)
        assertEquals(ChessGameResult.Win(PieceColor.BLACK, WinReason.RESIGNATION), resigned.result)
        assertFalse(resigned.canUndo)
        assertTrue(getLegalMoves(resigned).isEmpty())

        val agreed = (agreeDraw(game) as DomainResult.Success).value
        assertEquals(GameStatus.DRAW_AGREEMENT, agreed.status)

        // Timeout with mating material -> win
        val timedOutWin = (timeoutGame(game, PieceColor.BLACK) as DomainResult.Success).value
        assertEquals(GameStatus.TIMEOUT, timedOutWin.status)
        assertEquals(ChessGameResult.Win(PieceColor.WHITE, WinReason.TIMEOUT), timedOutWin.result)

        // Timeout against bare king -> draw by insufficient material
        val bareKingGame = newLocalGame(initialFen = "4k3/8/8/8/8/8/4Q3/4K3 b - - 0 1")
        val timedOutDraw = (timeoutGame(bareKingGame, PieceColor.WHITE) as DomainResult.Success).value
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, timedOutDraw.status)

        // Fool's mate followed by undo restores active play
        var mateGame = newLocalGame(clock = null)
        for (san in listOf("f3", "e5", "g4", "Qh4")) {
            mateGame = (makeMove.bySan(mateGame, san) as DomainResult.Success).value
        }
        assertEquals(GameStatus.CHECKMATE, mateGame.status)
        assertTrue(mateGame.canUndo)

        val undoneFromMate = (undoMove(mateGame) as DomainResult.Success).value
        assertEquals(GameStatus.ACTIVE, undoneFromMate.status)
        assertEquals(ChessGameResult.Ongoing, undoneFromMate.result)
    }

    @Test
    fun `evaluatePosition validates FEN and existing model invariants hold`() {
        assertTrue(evaluatePosition.fromFen("invalid-fen") is DomainResult.Failure)
        val initialEval = evaluatePosition(ChessPosition.initial())
        assertEquals(20, initialEval.legalMoves.size)
        assertEquals(GameStatus.ACTIVE, initialEval.status)

        val aiPlayer = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.EXPERT)
        assertFalse(aiPlayer.isHuman)
        assertEquals(2400, aiPlayer.rating)

        val stats = PlayerStatistics(gamesPlayed = 10, wins = 6, losses = 2, draws = 2)
        assertEquals(60.0, stats.winPercentage, 0.001)

        val puzzle = ChessPuzzle(
            id = "p1",
            title = "Back Rank Mate",
            initialFen = "6k1/5ppp/8/8/8/8/8/4R1K1 w - - 0 1",
            solutionUciMoves = listOf("e1e8"),
            rating = 1100,
            difficulty = ChessDifficulty.EASY,
            theme = PuzzleTheme.MATE_IN_ONE,
        )
        assertEquals(1, puzzle.solutionUciMoves.size)
    }
}
