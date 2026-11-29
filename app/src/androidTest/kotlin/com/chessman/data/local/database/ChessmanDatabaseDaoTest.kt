package com.chessman.data.local.database

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chessman.data.local.dao.GameDao
import com.chessman.data.local.dao.PlayerDao
import com.chessman.data.local.dao.PlayerStatisticsDao
import com.chessman.data.local.dao.SavedGameDao
import com.chessman.data.local.entity.GameEntity
import com.chessman.data.local.entity.LocalPlayerEntity
import com.chessman.data.local.entity.PlayerSnapshotEmbedded
import com.chessman.data.local.entity.PlayerStatisticsEntity
import com.chessman.data.local.entity.SavedGameEntity
import com.chessman.data.local.entity.StoredGameResultType
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.WinReason
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChessmanDatabaseDaoTest {

    @get:Rule
    val migrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ChessmanDatabase::class.java,
    )

    private lateinit var database: ChessmanDatabase
    private lateinit var playerDao: PlayerDao
    private lateinit var gameDao: GameDao
    private lateinit var savedGameDao: SavedGameDao
    private lateinit var statsDao: PlayerStatisticsDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ChessmanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        playerDao = database.playerDao()
        gameDao = database.gameDao()
        savedGameDao = database.savedGameDao()
        statsDao = database.playerStatisticsDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun playerInsertReadUpdateAndCascadeBehavior() = runTest {
        val player = LocalPlayerEntity(
            id = "local_player",
            displayName = "Guest",
            avatarId = null,
            createdAtEpochMillis = 1_000L,
            updatedAtEpochMillis = 1_000L,
        )
        playerDao.upsert(player)
        assertEquals(player, playerDao.findById("local_player"))

        val stats = PlayerStatisticsEntity(
            playerId = "local_player",
            currentRating = 1280,
            bestRating = 1300,
            puzzlesSolved = 4,
            currentPuzzleStreak = 2,
            bestPuzzleStreak = 3,
            updatedAtEpochMillis = 1_500L,
        )
        statsDao.upsert(stats)

        // Updating player via @Upsert preserves child statistics row (unlike REPLACE)
        val updatedPlayer = player.copy(displayName = "Grandmaster", avatarId = "crown", updatedAtEpochMillis = 2_000L)
        playerDao.upsert(updatedPlayer)
        assertEquals(updatedPlayer, playerDao.observePrimaryPlayer().first())
        assertEquals(stats, statsDao.findByPlayerId("local_player"))

        val withStats = playerDao.observePlayerWithStats("local_player").first()
        assertNotNull(withStats)
        assertEquals(updatedPlayer, withStats?.player)
        assertEquals(stats, withStats?.statistics)

        // Deleting player cascades to player_statistics
        playerDao.deleteById("local_player")
        assertNull(statsDao.findByPlayerId("local_player"))
    }

    @Test
    fun gameInsertReadUpdateDeleteOrderingAndFiltering() = runTest {
        val player = LocalPlayerEntity("local_player", "Guest", null, 100L, 100L)
        playerDao.upsert(player)

        val g1 = sampleGame(id = "g1", startedAt = 1_000L, resultType = StoredGameResultType.WIN, mode = GameMode.VS_AI)
        val g2 = sampleGame(id = "g2", startedAt = 3_000L, resultType = StoredGameResultType.DRAW, mode = GameMode.LOCAL_MULTIPLAYER)
        val g3 = sampleGame(id = "g3", startedAt = 2_000L, resultType = StoredGameResultType.ONGOING, mode = GameMode.VS_AI)

        gameDao.upsert(g1)
        gameDao.upsert(g2)
        gameDao.upsert(g3)

        // Ordering descending by start timestamp: g2 (3000), g3 (2000), g1 (1000)
        val allOrdered = gameDao.observeAllOrderedByDate().first()
        assertEquals(listOf("g2", "g3", "g1"), allOrdered.map { it.id })

        // Recent limit
        val recentTwo = gameDao.observeRecentGames(2).first()
        assertEquals(listOf("g2", "g3"), recentTwo.map { it.id })

        // Filter by result
        assertEquals(listOf("g1"), gameDao.observeByResultType(StoredGameResultType.WIN).first().map { it.id })
        assertEquals(listOf("g2"), gameDao.observeByResultType(StoredGameResultType.DRAW).first().map { it.id })
        assertEquals(listOf("g3"), gameDao.observeByResultType(StoredGameResultType.ONGOING).first().map { it.id })

        // Filter by mode
        assertEquals(listOf("g3", "g1"), gameDao.observeByMode(GameMode.VS_AI).first().map { it.id })

        // Update
        val updatedG3 = g3.copy(status = GameStatus.CHECKMATE, resultType = StoredGameResultType.WIN, winnerColor = PieceColor.WHITE, winReason = WinReason.CHECKMATE)
        assertEquals(1, gameDao.update(updatedG3))
        assertEquals(GameStatus.CHECKMATE, gameDao.findById("g3")?.status)

        // Delete player sets GameEntity.localPlayerId to NULL (SET_NULL FK)
        playerDao.deleteById("local_player")
        assertNull(gameDao.findById("g1")?.localPlayerId)

        // Delete single and delete all
        gameDao.deleteById("g1")
        assertNull(gameDao.findById("g1"))
        gameDao.deleteAll()
        assertTrue(gameDao.observeAllOrderedByDate().first().isEmpty())
    }

    @Test
    fun savedGameForeignKeysAndTransactionsBehaveAtomically() = runTest {
        playerDao.upsert(LocalPlayerEntity("local_player", "Guest", null, 100L, 100L))

        val orphanSaved = SavedGameEntity(
            gameId = "missing_parent",
            currentFen = ChessPosition.INITIAL_FEN,
            activeColor = PieceColor.WHITE,
            halfmoveClock = 0,
            fullmoveNumber = 1,
            moveUciHistoryJson = "[]",
            clockHistoryJson = "[null]",
            redoEntriesJson = "[]",
            currentClockJson = null,
            savedAtEpochMillis = 500L,
        )

        // Foreign key rejects orphan SavedGameEntity
        try {
            savedGameDao.upsert(orphanSaved)
            fail("Expected SQLiteConstraintException for missing parent GameEntity")
        } catch (expected: Exception) {
            // Expected FK violation
        }

        // Mismatched ID inside @Transaction rolls back GameEntity insert too
        val rollbackGame = sampleGame("rollback-1", 1_000L, StoredGameResultType.ONGOING, GameMode.LOCAL_MULTIPLAYER)
        try {
            savedGameDao.saveUnfinishedGame(rollbackGame, orphanSaved)
            fail("Expected transaction rollback on FK failure")
        } catch (expected: Exception) {
            // Expected rollback
        }
        assertNull(gameDao.findById("rollback-1"))

        // Valid atomic save and finalize
        val game = sampleGame("active-1", 2_000L, StoredGameResultType.ONGOING, GameMode.VS_AI)
        val saved = orphanSaved.copy(gameId = "active-1", savedAtEpochMillis = 2_500L)
        savedGameDao.saveUnfinishedGame(game, saved)

        val joined = savedGameDao.findWithGameById("active-1")
        assertNotNull(joined)
        assertEquals("active-1", joined?.game?.id)
        assertEquals(2_500L, joined?.savedGame?.savedAtEpochMillis)

        // Finalize removes saved_games row and updates games row atomically
        val completed = game.copy(
            status = GameStatus.CHECKMATE,
            resultType = StoredGameResultType.WIN,
            winnerColor = PieceColor.WHITE,
            winReason = WinReason.CHECKMATE,
            endedAtEpochMillis = 3_000L,
        )
        savedGameDao.finalizeCompletedGame(completed)
        assertNull(savedGameDao.findById("active-1"))
        assertEquals(GameStatus.CHECKMATE, gameDao.findById("active-1")?.status)

        // Deleting parent game cascades to saved_games
        val game2 = sampleGame("active-2", 4_000L, StoredGameResultType.ONGOING, GameMode.LOCAL_MULTIPLAYER)
        savedGameDao.saveUnfinishedGame(game2, orphanSaved.copy(gameId = "active-2"))
        assertNotNull(savedGameDao.findById("active-2"))
        gameDao.deleteById("active-2")
        assertNull(savedGameDao.findById("active-2"))
    }

    @Test
    fun initialDatabaseSchemaV1OpensCleanlyViaMigrationTestHelper() {
        migrationTestHelper.createDatabase("migration-test.db", ChessmanDatabase.VERSION).use { db ->
            assertTrue(db.isOpen)
        }
    }

    private fun sampleGame(
        id: String,
        startedAt: Long,
        resultType: StoredGameResultType,
        mode: GameMode,
    ): GameEntity = GameEntity(
        id = id,
        localPlayerId = "local_player",
        mode = mode,
        status = when (resultType) {
            StoredGameResultType.ONGOING -> GameStatus.ACTIVE
            StoredGameResultType.WIN -> GameStatus.CHECKMATE
            StoredGameResultType.DRAW -> GameStatus.STALEMATE
        },
        resultType = resultType,
        winnerColor = if (resultType == StoredGameResultType.WIN) PieceColor.WHITE else null,
        winReason = if (resultType == StoredGameResultType.WIN) WinReason.CHECKMATE else null,
        drawReason = if (resultType == StoredGameResultType.DRAW) com.chessman.domain.model.DrawReason.STALEMATE else null,
        isAutomaticDraw = if (resultType == StoredGameResultType.DRAW) true else null,
        whitePlayer = PlayerSnapshotEmbedded("local_player", "Guest", true, 1200, null),
        blackPlayer = PlayerSnapshotEmbedded("ai_easy", "Stockfish (Easy)", false, 1150, ChessDifficulty.EASY),
        initialFen = ChessPosition.INITIAL_FEN,
        finalFen = ChessPosition.INITIAL_FEN,
        moveCount = 8,
        pgn = null,
        durationMillis = 15_000L,
        startedAtEpochMillis = startedAt,
        endedAtEpochMillis = if (resultType == StoredGameResultType.ONGOING) null else startedAt + 15_000L,
    )
}
