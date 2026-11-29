package com.chessman.data.local.mapper

import com.chessman.data.local.entity.GameEntity
import com.chessman.data.local.entity.LocalPlayerEntity
import com.chessman.data.local.entity.PlayerSnapshotEmbedded
import com.chessman.data.local.entity.SavedGameWithGameEntity
import com.chessman.data.local.entity.StoredGameResultType
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessClock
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
import com.chessman.domain.model.WinReason
import com.chessman.domain.rules.FenCodec
import com.chessman.domain.usecase.CreateGameUseCase
import com.chessman.domain.usecase.MakeMoveUseCase
import com.chessman.domain.usecase.UndoMoveUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MappersAndSavedGameRoundtripTest {

    private val createGame = CreateGameUseCase()
    private val makeMove = MakeMoveUseCase()
    private val undoMove = UndoMoveUseCase()

    @Test
    fun `local player mapper performs lossless roundtrip`() {
        val profile = LocalPlayerProfile(
            id = "local_player",
            displayName = "Grandmaster",
            avatarId = "crown_gold",
            createdAtEpochMillis = 100L,
            updatedAtEpochMillis = 200L,
        )

        val entity: LocalPlayerEntity = LocalPlayerMapper.toEntity(profile)
        val restored = LocalPlayerMapper.toDomain(entity)
        assertEquals(profile, restored)
    }

    @Test
    fun `game history mapper maps win, draw, ongoing, and flags corrupt win row`() {
        val winRecord = GameHistoryRecord(
            gameId = "g-win",
            localPlayerId = "local_player",
            whitePlayer = ChessPlayer.human("local_player", "Alice", PieceColor.WHITE, rating = 1420),
            blackPlayer = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.HARD),
            mode = GameMode.VS_AI,
            status = GameStatus.CHECKMATE,
            result = ChessGameResult.Win(PieceColor.WHITE, WinReason.CHECKMATE),
            startedAtEpochMillis = 1_000L,
            endedAtEpochMillis = 61_000L,
            initialFen = ChessPosition.INITIAL_FEN,
            finalFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            moveCount = 42,
            pgn = "1. e4 e5",
            durationMillis = 60_000L,
        )
        assertEquals(winRecord, (GameHistoryMapper.toDomain(GameHistoryMapper.toEntity(winRecord)) as DomainResult.Success).value)

        val drawRecord = winRecord.copy(
            gameId = "g-draw",
            status = GameStatus.DRAW_THREEFOLD_REPETITION,
            result = ChessGameResult.Draw(DrawReason.THREEFOLD_REPETITION, isAutomatic = false),
        )
        assertEquals(drawRecord, (GameHistoryMapper.toDomain(GameHistoryMapper.toEntity(drawRecord)) as DomainResult.Success).value)

        val corruptEntity = GameEntity(
            id = "g-corrupt",
            localPlayerId = null,
            mode = GameMode.LOCAL_MULTIPLAYER,
            status = GameStatus.CHECKMATE,
            resultType = StoredGameResultType.WIN,
            winnerColor = null,
            winReason = WinReason.CHECKMATE,
            drawReason = null,
            isAutomaticDraw = null,
            whitePlayer = PlayerSnapshotEmbedded("w", "White", true, null, null),
            blackPlayer = PlayerSnapshotEmbedded("b", "Black", true, null, null),
            initialFen = ChessPosition.INITIAL_FEN,
            finalFen = ChessPosition.INITIAL_FEN,
            moveCount = 4,
            pgn = null,
            durationMillis = null,
            startedAtEpochMillis = 1_000L,
            endedAtEpochMillis = 2_000L,
        )
        val failure = GameHistoryMapper.toDomain(corruptEntity)
        assertTrue(failure is DomainResult.Failure)
        assertTrue((failure as DomainResult.Failure).error is DomainError.Validation)
    }

    @Test
    fun `saved game mapper losslessly reconstructs moves, SAN, clocks, undo-redo stack, and draw state`() {
        var game = (createGame(
            id = "saved-1",
            mode = GameMode.VS_AI,
            whitePlayer = ChessPlayer.human("local_player", "Nodir", PieceColor.WHITE, rating = 1500),
            blackPlayer = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.MEDIUM),
            clock = ChessClock.minutes(5, incrementSeconds = 3),
            createdAtEpochMillis = 10_000L,
        ) as DomainResult.Success).value

        // Play 4 moves then undo 1 so redoEntries is populated too
        game = (makeMove.bySan(game, "e4", timestampEpochMillis = 11_000L) as DomainResult.Success).value
        game = (makeMove.bySan(game, "e5", timestampEpochMillis = 12_000L) as DomainResult.Success).value
        game = (makeMove.bySan(game, "Nf3", timestampEpochMillis = 13_000L) as DomainResult.Success).value
        game = (makeMove.bySan(game, "Nc6", timestampEpochMillis = 14_000L) as DomainResult.Success).value
        game = (undoMove(game, plies = 1, timestampEpochMillis = 15_000L) as DomainResult.Success).value

        val gameEntity = GameHistoryMapper.fromChessGame(game, localPlayerId = "local_player")
        val savedEntity = SavedGameMapper.toSavedEntity(game, savedAtEpochMillis = 15_000L)
        val combined = SavedGameWithGameEntity(savedGame = savedEntity, game = gameEntity)

        val summaryRes = SavedGameMapper.toSummary(combined)
        assertTrue(summaryRes is DomainResult.Success)
        val summary = (summaryRes as DomainResult.Success).value
        assertEquals(3, summary.moveCount)
        assertEquals(PieceColor.BLACK, summary.activeColor)
        assertEquals(FenCodec.toFen(game.currentPosition), summary.currentFen)

        val restoredRes = SavedGameMapper.toDomainGame(combined)
        assertTrue(restoredRes is DomainResult.Success)
        val restored = (restoredRes as DomainResult.Success).value

        assertEquals(game.id, restored.id)
        assertEquals(game.mode, restored.mode)
        assertEquals(game.whitePlayer, restored.whitePlayer)
        assertEquals(game.blackPlayer, restored.blackPlayer)
        assertEquals(game.initialPosition, restored.initialPosition)
        assertEquals(game.currentPosition, restored.currentPosition)
        assertEquals(game.moveHistory, restored.moveHistory)
        assertEquals(game.positionHistory, restored.positionHistory)
        assertEquals(game.clockHistory, restored.clockHistory)
        assertEquals(game.redoEntries, restored.redoEntries)
        assertEquals(game.clock, restored.clock)
        assertEquals(game.status, restored.status)
        assertEquals(game.result, restored.result)
        assertEquals(game.drawAvailability, restored.drawAvailability)
        assertNotNull(restored.moveHistory.last().notation?.san)
    }

    @Test
    fun `saved game mapper rejects corrupt JSON or FEN mismatch cleanly`() {
        val game = (createGame(
            id = "saved-corrupt",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("w", "W", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("b", "B", PieceColor.BLACK),
            createdAtEpochMillis = 100L,
        ) as DomainResult.Success).value

        val gameEntity = GameHistoryMapper.fromChessGame(game)
        val badJsonSaved = SavedGameMapper.toSavedEntity(game, 200L).copy(
            moveUciHistoryJson = "{not-valid-json",
        )
        val badJsonResult = SavedGameMapper.toDomainGame(SavedGameWithGameEntity(badJsonSaved, gameEntity))
        assertTrue(badJsonResult is DomainResult.Failure)

        val mismatchFenSaved = SavedGameMapper.toSavedEntity(game, 200L).copy(
            currentFen = "4k3/8/8/8/8/8/8/4K3 w - - 0 1",
        )
        val mismatchResult = SavedGameMapper.toDomainGame(SavedGameWithGameEntity(mismatchFenSaved, gameEntity))
        assertTrue(mismatchResult is DomainResult.Failure)
    }
}
