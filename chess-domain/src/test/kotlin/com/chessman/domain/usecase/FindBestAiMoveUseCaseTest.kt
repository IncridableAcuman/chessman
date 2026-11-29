package com.chessman.domain.usecase

import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.gateway.ChessEngineGateway
import com.chessman.domain.gateway.EngineSearchResult
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.Square
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FindBestAiMoveUseCaseTest {

    @Test
    fun `delegates to ChessEngineGateway with active AI player difficulty`() = runTest {
        val fakeGateway = RecordingGateway(
            nextResult = DomainResult.Success(EngineSearchResult(bestMoveUci = "e7e5", evaluationCentipawns = 12, depth = 9)),
        )
        val useCase = FindBestAiMoveUseCase(fakeGateway)
        val initialGame = ChessGame.create(
            id = "ai-test",
            mode = GameMode.VS_AI,
            whitePlayer = ChessPlayer.human("h1", "Human", PieceColor.WHITE),
            blackPlayer = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.HARD),
        )
        val afterWhite = (MakeMoveUseCase()(initialGame, Square.fromAlgebraic("e2"), Square.fromAlgebraic("e4")) as DomainResult.Success).value

        val result = useCase(afterWhite)
        assertTrue(result is DomainResult.Success)
        assertEquals("e7e5", (result as DomainResult.Success).value.bestMoveUci)
        assertEquals(ChessDifficulty.HARD, fakeGateway.lastDifficulty)
    }

    @Test
    fun `rejects non-AI game, human turn, and terminal game`() = runTest {
        val fakeGateway = RecordingGateway(
            nextResult = DomainResult.Success(EngineSearchResult(bestMoveUci = "e2e4")),
        )
        val useCase = FindBestAiMoveUseCase(fakeGateway)

        val localGame = ChessGame.create(
            id = "local-1",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("w", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("b", "Black", PieceColor.BLACK),
        )
        assertTrue(useCase(localGame) is DomainResult.Failure)

        val aiGameHumanTurn = ChessGame.create(
            id = "ai-2",
            mode = GameMode.VS_AI,
            whitePlayer = ChessPlayer.human("h1", "Human", PieceColor.WHITE),
            blackPlayer = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.MEDIUM),
        )
        assertTrue(useCase(aiGameHumanTurn) is DomainResult.Failure)

        val resigned = (ResignGameUseCase()(aiGameHumanTurn, PieceColor.WHITE) as DomainResult.Success).value
        assertTrue(useCase(resigned) is DomainResult.Failure)
    }

    @Test
    fun `propagates engine gateway failures`() = runTest {
        val fakeGateway = RecordingGateway(
            nextResult = DomainResult.Failure(DomainError.EngineFailure("boom")),
        )
        val useCase = FindBestAiMoveUseCase(fakeGateway)
        val aiWhiteGame = ChessGame.create(
            id = "ai-3",
            mode = GameMode.VS_AI,
            whitePlayer = ChessPlayer.ai(PieceColor.WHITE, ChessDifficulty.BEGINNER),
            blackPlayer = ChessPlayer.human("h1", "Human", PieceColor.BLACK),
        )

        val result = useCase(aiWhiteGame)
        assertTrue(result is DomainResult.Failure)
        assertTrue((result as DomainResult.Failure).error is DomainError.EngineFailure)
    }

    private class RecordingGateway(
        private val nextResult: DomainResult<EngineSearchResult>,
    ) : ChessEngineGateway {
        var lastDifficulty: ChessDifficulty? = null

        override suspend fun initialize(): DomainResult<Unit> = DomainResult.Success(Unit)

        override suspend fun findBestMove(
            position: ChessPosition,
            difficulty: ChessDifficulty,
        ): DomainResult<EngineSearchResult> {
            lastDifficulty = difficulty
            return nextResult
        }

        override suspend fun stopSearch() {}

        override suspend fun shutdown() {}
    }
}
