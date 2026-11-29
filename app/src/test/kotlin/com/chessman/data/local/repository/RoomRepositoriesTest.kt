package com.chessman.data.local.repository

import com.chessman.data.local.dao.GameDao
import com.chessman.data.local.dao.PlayerDao
import com.chessman.data.local.dao.PlayerStatisticsDao
import com.chessman.data.local.dao.SavedGameDao
import com.chessman.data.local.entity.GameEntity
import com.chessman.data.local.entity.LocalPlayerEntity
import com.chessman.data.local.entity.PlayerStatisticsEntity
import com.chessman.data.local.entity.SavedGameWithGameEntity
import com.chessman.data.local.entity.StoredGameResultType
import com.chessman.data.local.mapper.GameHistoryMapper
import com.chessman.data.local.mapper.SavedGameMapper
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.GameHistoryRecord
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameResultFilter
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.WinReason
import com.chessman.domain.usecase.CalculatePlayerStatisticsUseCase
import com.chessman.domain.usecase.CreateGameUseCase
import com.chessman.domain.usecase.MakeMoveUseCase
import com.chessman.domain.usecase.ResignGameUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomRepositoriesTest {

    private val createGame = CreateGameUseCase()
    private val makeMove = MakeMoveUseCase()
    private val resignGame = ResignGameUseCase()

    @Test
    fun `local player repository saves, observes, and propagates errors`() = runTest {
        val playerDao = mockk<PlayerDao>(relaxed = true)
        val repo = RoomLocalPlayerRepository(playerDao)

        val profile = LocalPlayerProfile(
            id = LocalPlayerProfile.DEFAULT_ID,
            displayName = "Izzatbek",
            avatarId = "knight",
            createdAtEpochMillis = 1000L,
            updatedAtEpochMillis = 1000L,
        )
        val entity = LocalPlayerEntity("local_player", "Izzatbek", "knight", 1000L, 1000L)

        coEvery { playerDao.findById("local_player") } returns entity
        every { playerDao.observeById("local_player") } returns flowOf(entity)

        assertTrue(repo.saveLocalPlayer(profile) is DomainResult.Success)
        coVerify { playerDao.upsert(entity) }

        val loaded = repo.getLocalPlayer()
        assertEquals(profile, (loaded as DomainResult.Success).value)

        val observed = repo.observeLocalPlayer().first()
        assertEquals(profile, (observed as DomainResult.Success).value)

        // Validation error for blank ID
        val blankRes = repo.getLocalPlayer("  ")
        assertTrue((blankRes as DomainResult.Failure).error is DomainError.Validation)

        // Unexpected SQL failure is wrapped, never swallowed
        coEvery { playerDao.findById("local_player") } throws IllegalStateException("disk I/O error")
        val ioFailure = repo.getLocalPlayer()
        assertTrue((ioFailure as DomainResult.Failure).error is DomainError.Unexpected)
    }

    @Test
    fun `game history repository handles CRUD, filters, and not-found errors`() = runTest {
        val gameDao = mockk<GameDao>(relaxed = true)
        val repo = RoomGameHistoryRepository(gameDao)

        val record = GameHistoryRecord(
            gameId = "g1",
            localPlayerId = "local_player",
            whitePlayer = ChessPlayer.human("local_player", "Player", PieceColor.WHITE),
            blackPlayer = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.EASY),
            mode = GameMode.VS_AI,
            status = GameStatus.CHECKMATE,
            result = ChessGameResult.Win(PieceColor.WHITE, WinReason.CHECKMATE),
            startedAtEpochMillis = 100L,
            endedAtEpochMillis = 200L,
            initialFen = ChessPosition.INITIAL_FEN,
            finalFen = ChessPosition.INITIAL_FEN,
            moveCount = 12,
        )
        val entity = GameHistoryMapper.toEntity(record)

        coEvery { gameDao.findById("g1") } returns entity
        coEvery { gameDao.findById("missing") } returns null
        coEvery { gameDao.update(entity) } returns 0
        every { gameDao.observeByResultType(StoredGameResultType.WIN) } returns flowOf(listOf(entity))
        every { gameDao.observeAllOrderedByDate() } returns flow { throw IllegalStateException("db broken") }

        assertTrue(repo.saveGame(record) is DomainResult.Success)
        assertEquals(record, (repo.getGameById("g1") as DomainResult.Success).value)
        assertTrue((repo.getGameById("missing") as DomainResult.Failure).error is DomainError.NotFound)
        assertTrue((repo.updateGame(record) as DomainResult.Failure).error is DomainError.NotFound)

        val filtered = repo.observeGamesByResult(GameResultFilter.WIN).first()
        assertEquals(listOf(record), (filtered as DomainResult.Success).value)

        val limitInvalid = repo.observeRecentGames(0).first()
        assertTrue((limitInvalid as DomainResult.Failure).error is DomainError.Validation)

        val streamError = repo.observeAllGames().first()
        assertTrue((streamError as DomainResult.Failure).error is DomainError.Unexpected)
    }

    @Test
    fun `saved game repository saves, loads, rejects terminal save, and completes atomically`() = runTest {
        val savedGameDao = mockk<SavedGameDao>(relaxed = true)
        val repo = RoomSavedGameRepository(savedGameDao)

        var game = (createGame(
            id = "sg-1",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("w", "W", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("b", "B", PieceColor.BLACK),
            createdAtEpochMillis = 500L,
        ) as DomainResult.Success).value
        game = (makeMove.bySan(game, "e4", timestampEpochMillis = 600L) as DomainResult.Success).value

        val gameEntity = GameHistoryMapper.fromChessGame(game, localPlayerId = "w")
        val savedEntity = SavedGameMapper.toSavedEntity(game, 600L)

        coEvery { savedGameDao.findWithGameById("sg-1") } returns SavedGameWithGameEntity(savedEntity, gameEntity)
        coEvery { savedGameDao.findWithGameById("none") } returns null

        assertTrue(repo.saveGame(game, localPlayerId = "w", savedAtEpochMillis = 600L) is DomainResult.Success)
        coVerify { savedGameDao.saveUnfinishedGame(gameEntity, savedEntity) }

        val loaded = repo.loadGame("sg-1")
        assertEquals(game.currentPosition, (loaded as DomainResult.Success).value.currentPosition)
        assertTrue((repo.loadGame("none") as DomainResult.Failure).error is DomainError.NotFound)

        // Terminal game cannot be saved as unfinished
        val finished = (resignGame(game, PieceColor.WHITE, timestampEpochMillis = 700L) as DomainResult.Success).value
        assertTrue((repo.saveGame(finished) as DomainResult.Failure).error is DomainError.Validation)

        // Complete game calls atomic finalizeCompletedGame
        assertTrue(repo.completeGame(finished, localPlayerId = "w") is DomainResult.Success)
        coVerify { savedGameDao.finalizeCompletedGame(any()) }
    }

    @Test
    fun `player statistics repository derives game counts and updates rating and puzzle streaks`() = runTest {
        val playerDao = mockk<PlayerDao>()
        val gameDao = mockk<GameDao>()
        val statsDao = mockk<PlayerStatisticsDao>(relaxed = true)
        val repo = RoomPlayerStatisticsRepository(
            playerDao = playerDao,
            gameDao = gameDao,
            playerStatisticsDao = statsDao,
            calculatePlayerStatistics = CalculatePlayerStatisticsUseCase(),
        )

        val playerId = "local_player"
        val winEntity = GameHistoryMapper.toEntity(
            GameHistoryRecord(
                gameId = "g1",
                localPlayerId = playerId,
                whitePlayer = ChessPlayer.human(playerId, "Local", PieceColor.WHITE),
                blackPlayer = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.BEGINNER),
                mode = GameMode.VS_AI,
                status = GameStatus.CHECKMATE,
                result = ChessGameResult.Win(PieceColor.WHITE, WinReason.CHECKMATE),
                startedAtEpochMillis = 100L,
                endedAtEpochMillis = 200L,
                initialFen = ChessPosition.INITIAL_FEN,
                finalFen = ChessPosition.INITIAL_FEN,
                moveCount = 20,
            ),
        )

        coEvery { playerDao.findById(playerId) } returns LocalPlayerEntity(playerId, "Local", null, 10L, 10L)
        coEvery { playerDao.findById("missing") } returns null
        coEvery { gameDao.getCompletedGamesForPlayer(playerId) } returns listOf(winEntity)
        coEvery { statsDao.findByPlayerId(playerId) } returns PlayerStatisticsEntity(
            playerId = playerId,
            currentRating = 1250,
            bestRating = 1250,
            puzzlesSolved = 5,
            currentPuzzleStreak = 2,
            bestPuzzleStreak = 4,
            updatedAtEpochMillis = 150L,
        )
        every { gameDao.observeCompletedGamesForPlayer(playerId) } returns flowOf(listOf(winEntity))
        every { statsDao.observeByPlayerId(playerId) } returns flowOf(null)

        val updated = repo.updateProgression(
            playerId = playerId,
            currentRating = 1230, // lower than best 1250 -> peakRating remains 1250
            puzzlesSolvedDelta = 1,
            puzzleSolvedCorrectly = true,
            updatedAtEpochMillis = 300L,
        )
        assertTrue(updated is DomainResult.Success)
        val stats = (updated as DomainResult.Success).value
        assertEquals(1, stats.gamesPlayed)
        assertEquals(1, stats.wins)
        assertEquals(1230, stats.currentRating)
        assertEquals(1250, stats.peakRating)
        assertEquals(6, stats.puzzlesSolved)
        assertEquals(3, stats.currentPuzzleStreak)
        assertEquals(4, stats.bestPuzzleStreak)
        assertEquals(300L, stats.updatedAtEpochMillis)

        // Missing player returns NotFound
        val missingRes = repo.updateProgression(playerId = "missing", updatedAtEpochMillis = 300L)
        assertTrue((missingRes as DomainResult.Failure).error is DomainError.NotFound)

        // Observe falls back to default 1200 rating when stats row is absent while still deriving games
        val observed = repo.observeStatistics(playerId).first()
        val observedStats = (observed as DomainResult.Success).value
        assertEquals(1, observedStats.gamesPlayed)
        assertEquals(1200, observedStats.currentRating)
    }

    @Test(expected = CancellationException::class)
    fun `persistence operation rethrows CancellationException`() = runTest {
        val playerDao = mockk<PlayerDao>()
        val repo = RoomLocalPlayerRepository(playerDao)
        coEvery { playerDao.findById("local_player") } throws CancellationException("cancelled")
        repo.getLocalPlayer("local_player")
    }
}
