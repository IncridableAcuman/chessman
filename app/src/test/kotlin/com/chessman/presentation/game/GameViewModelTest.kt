package com.chessman.presentation.game

import com.chessman.core.common.TimeProvider
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessClock
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.SavedGameSummary
import com.chessman.domain.model.Square
import com.chessman.domain.model.WinReason
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.domain.repository.SavedGameRepository
import com.chessman.domain.rules.FenCodec
import com.chessman.domain.usecase.AgreeDrawUseCase
import com.chessman.domain.usecase.ClaimDrawUseCase
import com.chessman.domain.usecase.CreateGameUseCase
import com.chessman.domain.usecase.GetLegalMovesUseCase
import com.chessman.domain.usecase.MakeMoveUseCase
import com.chessman.domain.usecase.RedoMoveUseCase
import com.chessman.domain.usecase.ResignGameUseCase
import com.chessman.domain.usecase.TimeoutGameUseCase
import com.chessman.domain.usecase.UndoMoveUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var timeProvider: FakeTimeProvider
    private lateinit var ticker: FakeGameClockTicker
    private lateinit var savedGameRepo: FakeSavedGameRepository
    private lateinit var settingsRepo: FakeAppSettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        timeProvider = FakeTimeProvider()
        ticker = FakeGameClockTicker()
        savedGameRepo = FakeSavedGameRepository()
        settingsRepo = FakeAppSettingsRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): GameViewModel = GameViewModel(
        createGameUseCase = CreateGameUseCase(),
        getLegalMovesUseCase = GetLegalMovesUseCase(),
        makeMoveUseCase = MakeMoveUseCase(),
        undoMoveUseCase = UndoMoveUseCase(),
        redoMoveUseCase = RedoMoveUseCase(),
        resignGameUseCase = ResignGameUseCase(),
        claimDrawUseCase = ClaimDrawUseCase(),
        agreeDrawUseCase = AgreeDrawUseCase(),
        timeoutGameUseCase = TimeoutGameUseCase(),
        savedGameRepository = savedGameRepo,
        appSettingsRepository = settingsRepo,
        timeProvider = timeProvider,
        clockTicker = ticker,
    )

    private fun square(algebraic: String): Square = Square.fromAlgebraic(algebraic)

    @Test
    fun `initial game state reflects local two-player and local practice defaults`() = runTest(testDispatcher) {
        val twoPlayerVm = createViewModel()
        twoPlayerVm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_MULTIPLAYER, timeMinutes = 10))
        advanceUntilIdle()

        val state = twoPlayerVm.uiState.value
        assertFalse(state.isLoading)
        assertEquals(GameMode.LOCAL_MULTIPLAYER, state.mode)
        assertEquals(PieceColor.WHITE, state.activeColor)
        assertEquals(GameStatus.ACTIVE, state.status)
        assertTrue(state.isTimed)
        assertEquals(600_000L, state.whiteRemainingMillis)
        assertEquals(600_000L, state.blackRemainingMillis)
        assertFalse(state.canUndo)
        assertFalse(state.canRedo)
        assertTrue(state.isBoardInputEnabled)

        val practiceVm = createViewModel()
        practiceVm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_PRACTICE))
        advanceUntilIdle()

        val practiceState = practiceVm.uiState.value
        assertEquals(GameMode.LOCAL_PRACTICE, practiceState.mode)
        assertFalse(practiceState.isTimed)
        assertNull(practiceState.whiteRemainingMillis)
        assertNull(practiceState.blackRemainingMillis)
    }

    @Test
    fun `piece selection, legal destinations, valid move, and invalid move rejection work cleanly`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_MULTIPLAYER, timeMinutes = 5))
        advanceUntilIdle()

        // Tapping empty square or opponent piece does not select
        vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e7")))
        advanceUntilIdle()
        assertNull(vm.uiState.value.selectedSquare)

        // Select e2 pawn -> e3 and e4 are legal
        vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
        advanceUntilIdle()
        assertEquals(square("e2"), vm.uiState.value.selectedSquare)
        assertEquals(setOf(square("e3"), square("e4")), vm.uiState.value.legalDestinations)
        assertTrue(vm.uiState.value.captureDestinations.isEmpty())

        // Tapping same square deselects
        vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
        advanceUntilIdle()
        assertNull(vm.uiState.value.selectedSquare)

        // Select e2 then switch selection to g1 knight
        vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
        vm.onEvent(GameUiEvent.SquareTapped(square("g1")))
        advanceUntilIdle()
        assertEquals(square("g1"), vm.uiState.value.selectedSquare)
        assertEquals(setOf(square("f3"), square("h3")), vm.uiState.value.legalDestinations)

        // Tap invalid destination e5 -> clears selection, does NOT change turn or switch clock
        vm.onEvent(GameUiEvent.SquareTapped(square("e5")))
        advanceUntilIdle()
        assertNull(vm.uiState.value.selectedSquare)
        assertEquals(PieceColor.WHITE, vm.uiState.value.activeColor)
        assertEquals(0, vm.uiState.value.plyCount)

        // Execute valid move Nf3
        timeProvider.advanceBy(2_500L)
        vm.onEvent(GameUiEvent.SquareTapped(square("g1")))
        vm.onEvent(GameUiEvent.SquareTapped(square("f3")))
        advanceUntilIdle()

        val afterMove = vm.uiState.value
        assertEquals(PieceColor.BLACK, afterMove.activeColor)
        assertEquals(1, afterMove.plyCount)
        assertEquals(square("g1"), afterMove.lastMoveFrom)
        assertEquals(square("f3"), afterMove.lastMoveTo)
        assertEquals("Nf3", afterMove.moveHistoryRows.single().whiteSan)
        assertEquals(297_500L, afterMove.whiteRemainingMillis)
        assertEquals(300_000L, afterMove.blackRemainingMillis)
    }

    @Test
    fun `promotion enters pending state, disables board input, and commits exactly once on choice`() = runTest(testDispatcher) {
        val prePromotionGame = CreateGameUseCase()(
            id = "promo-game",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("local_white", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("local_black", "Black", PieceColor.BLACK),
            initialFen = "8/p3P1k1/8/8/8/8/8/4K3 w - - 0 1",
            clock = ChessClock.minutes(5),
            createdAtEpochMillis = 1_000L,
        ) as DomainResult.Success
        val seeded = prePromotionGame.value
        savedGameRepo.saveGame(seeded, savedAtEpochMillis = 1_000L)

        val vm = createViewModel()
        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_MULTIPLAYER, savedGameId = "promo-game"))
        advanceUntilIdle()

        // Tap e7 -> e8 triggers pending promotion without committing move yet
        vm.onEvent(GameUiEvent.SquareTapped(square("e7")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e8")))
        advanceUntilIdle()

        val pendingState = vm.uiState.value
        assertNotNull(pendingState.pendingPromotion)
        assertEquals(PieceColor.WHITE, pendingState.pendingPromotion?.color)
        assertFalse(pendingState.isBoardInputEnabled)
        assertEquals(0, pendingState.plyCount)

        // Rapid double promotion selection commits only once (to Knight giving check on g7)
        vm.onEvent(GameUiEvent.PromotionSelected(PieceType.KNIGHT))
        vm.onEvent(GameUiEvent.PromotionSelected(PieceType.QUEEN))
        advanceUntilIdle()

        val committedState = vm.uiState.value
        assertNull(committedState.pendingPromotion)
        assertEquals(1, committedState.plyCount)
        assertEquals("e8=N+", committedState.moveHistoryRows.single().whiteSan)
        assertEquals(PieceType.KNIGHT, committedState.board[square("e8")]?.type)
        assertEquals(GameStatus.CHECK, committedState.status)
        assertEquals(square("e8"), committedState.lastMoveTo)
        assertEquals(square("g7"), committedState.checkSquare)
    }

    @Test
    fun `undo, redo, and board orientation toggle behave deterministically`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_PRACTICE))
        advanceUntilIdle()

        vm.onEvent(GameUiEvent.FlipBoardClicked)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isBoardFlipped)

        // Play e2-e4, e7-e5
        vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e7")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e5")))
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.plyCount)
        assertTrue(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)

        // Undo 1 move
        vm.onEvent(GameUiEvent.UndoClicked)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.plyCount)
        assertEquals(PieceColor.BLACK, vm.uiState.value.activeColor)
        assertTrue(vm.uiState.value.canRedo)

        // Redo 1 move
        vm.onEvent(GameUiEvent.RedoClicked)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.plyCount)
        assertEquals(PieceColor.WHITE, vm.uiState.value.activeColor)
        assertFalse(vm.uiState.value.canRedo)
    }

    @Test
    fun `game completion persists history exactly once and disables board input`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_MULTIPLAYER, timeMinutes = 10))
        advanceUntilIdle()

        // Fool's Mate: 1. f3 e5 2. g4 Qh4#
        val moves = listOf(
            "f2" to "f3",
            "e7" to "e5",
            "g2" to "g4",
            "d8" to "h4",
        )
        for ((from, to) in moves) {
            vm.onEvent(GameUiEvent.SquareTapped(square(from)))
            vm.onEvent(GameUiEvent.SquareTapped(square(to)))
        }
        advanceUntilIdle()

        val terminal = vm.uiState.value
        assertEquals(GameStatus.CHECKMATE, terminal.status)
        assertEquals(ChessGameResult.Win(PieceColor.BLACK, WinReason.CHECKMATE), terminal.result)
        assertTrue(terminal.showResultDialog)
        assertFalse(terminal.isBoardInputEnabled)
        assertEquals(1, savedGameRepo.completeCalls.size)

        // Dismissing result dialog and trying extra taps does not persist again or mutate board
        vm.onEvent(GameUiEvent.DismissResultDialog)
        vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
        vm.onEvent(GameUiEvent.ConfirmResign)
        advanceUntilIdle()

        assertEquals(1, savedGameRepo.completeCalls.size)
        assertEquals(4, vm.uiState.value.plyCount)
    }

    @Test
    fun `saved game restoration restores position, move history, and clock state`() = runTest(testDispatcher) {
        val createRes = CreateGameUseCase()(
            id = "saved-match-99",
            mode = GameMode.LOCAL_MULTIPLAYER,
            whitePlayer = ChessPlayer.human("local_white", "White", PieceColor.WHITE),
            blackPlayer = ChessPlayer.human("local_black", "Black", PieceColor.BLACK),
            clock = ChessClock.minutes(5),
            createdAtEpochMillis = 10_000L,
        ) as DomainResult.Success
        val makeMove = MakeMoveUseCase()
        var seeded = createRes.value
        seeded = (makeMove.bySan(seeded, "e4", timestampEpochMillis = 12_000L, elapsedMillis = 2_000L) as DomainResult.Success).value
        seeded = (makeMove.bySan(seeded, "c5", timestampEpochMillis = 15_000L, elapsedMillis = 3_000L) as DomainResult.Success).value
        savedGameRepo.saveGame(seeded, savedAtEpochMillis = 15_000L)

        val vm = createViewModel()
        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_MULTIPLAYER, savedGameId = "saved-match-99"))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("saved-match-99", state.gameId)
        assertEquals(2, state.plyCount)
        assertEquals(PieceColor.WHITE, state.activeColor)
        assertEquals(298_000L, state.whiteRemainingMillis)
        assertEquals(297_000L, state.blackRemainingMillis)
        assertEquals("e4", state.moveHistoryRows.single().whiteSan)
        assertEquals("c5", state.moveHistoryRows.single().blackSan)
    }

    @Test
    fun `clock expiration triggers timeout result, prevents negative time, and pauses during modals`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_MULTIPLAYER, timeMinutes = 5))
        advanceUntilIdle()

        // Pause manually -> advancing time should NOT drain clock
        vm.onEvent(GameUiEvent.TogglePauseClicked)
        advanceUntilIdle()
        timeProvider.advanceBy(60_000L)
        ticker.emitTick()
        advanceUntilIdle()
        assertEquals(300_000L, vm.uiState.value.whiteRemainingMillis)

        // Resume and advance 299 seconds -> 1_000ms left
        vm.onEvent(GameUiEvent.TogglePauseClicked)
        advanceUntilIdle()
        timeProvider.advanceBy(299_000L)
        ticker.emitTick()
        advanceUntilIdle()
        assertEquals(1_000L, vm.uiState.value.whiteRemainingMillis)
        assertEquals(GameStatus.ACTIVE, vm.uiState.value.status)

        // Advance past remaining 1 second -> clamped to 0 and White times out (Black wins)
        timeProvider.advanceBy(2_500L)
        ticker.emitTick()
        advanceUntilIdle()

        val expired = vm.uiState.value
        assertEquals(0L, expired.whiteRemainingMillis)
        assertEquals(GameStatus.TIMEOUT, expired.status)
        assertEquals(ChessGameResult.Win(PieceColor.BLACK, WinReason.TIMEOUT), expired.result)
        assertTrue(expired.showResultDialog)
        assertEquals(1, savedGameRepo.completeCalls.size)
    }

    @Test
    fun `rapid repeated taps on destination square only apply a single move`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_PRACTICE))
        advanceUntilIdle()

        vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
        // Fire rapid duplicate taps on destination e4 before dispatcher drains
        vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.plyCount)
        assertEquals(PieceColor.BLACK, vm.uiState.value.activeColor)
        assertEquals("e4", vm.uiState.value.moveHistoryRows.single().whiteSan)
    }

    @Test
    fun `threefold repetition draw claim and save-and-exit emit expected effects`() = runTest(testDispatcher) {
        val vm = createViewModel()
        val effects = mutableListOf<GameUiEffect>()
        val job = launch { vm.effects.collect { effects.add(it) } }

        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_MULTIPLAYER, timeMinutes = 10))
        advanceUntilIdle()

        val repetitionSequence = listOf(
            "g1" to "f3", "g8" to "f6", "f3" to "g1", "f6" to "g8",
            "g1" to "f3", "g8" to "f6", "f3" to "g1", "f6" to "g8",
        )
        for ((from, to) in repetitionSequence) {
            vm.onEvent(GameUiEvent.SquareTapped(square(from)))
            vm.onEvent(GameUiEvent.SquareTapped(square(to)))
        }
        advanceUntilIdle()

        assertTrue(vm.uiState.value.drawAvailability.canClaimThreefoldRepetition)
        vm.onEvent(GameUiEvent.ClaimThreefoldDrawClicked)
        advanceUntilIdle()

        assertEquals(GameStatus.DRAW_THREEFOLD_REPETITION, vm.uiState.value.status)
        assertEquals(
            ChessGameResult.Draw(DrawReason.THREEFOLD_REPETITION, isAutomatic = false),
            vm.uiState.value.result,
        )
        assertEquals(1, savedGameRepo.completeCalls.size)

        vm.onEvent(GameUiEvent.ReturnHomeFromResult)
        advanceUntilIdle()
        assertEquals(listOf(GameUiEffect.NavigateBack), effects)
        job.cancel()
    }

    private class FakeTimeProvider : TimeProvider {
        private var wallClock = 1_000_000L
        private var monotonic = 10_000L

        fun advanceBy(millis: Long) {
            wallClock += millis
            monotonic += millis
        }

        override fun currentTimeMillis(): Long = wallClock
        override fun elapsedRealtimeMillis(): Long = monotonic
    }

    private class FakeGameClockTicker : GameClockTicker {
        private val flow = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
        suspend fun emitTick() {
            flow.emit(Unit)
        }
        override fun ticks(): Flow<Unit> = flow
    }

    private class FakeSavedGameRepository : SavedGameRepository {
        private val stored = linkedMapOf<String, ChessGame>()
        private val summariesFlow = MutableStateFlow<DomainResult<List<SavedGameSummary>>>(DomainResult.Success(emptyList()))
        val completeCalls = mutableListOf<ChessGame>()

        override fun observeSavedGames(): Flow<DomainResult<List<SavedGameSummary>>> = summariesFlow.asStateFlow()

        override suspend fun saveGame(
            game: ChessGame,
            localPlayerId: String?,
            savedAtEpochMillis: Long,
        ): DomainResult<Unit> {
            stored[game.id] = game
            emitSummaries()
            return DomainResult.Success(Unit)
        }

        override suspend fun loadGame(gameId: String): DomainResult<ChessGame> {
            val found = stored[gameId]
                ?: return DomainResult.Failure(DomainError.NotFound("Not found: $gameId"))
            return DomainResult.Success(found)
        }

        override suspend fun deleteSavedGame(gameId: String): DomainResult<Unit> {
            stored.remove(gameId)
            emitSummaries()
            return DomainResult.Success(Unit)
        }

        override suspend fun completeGame(
            game: ChessGame,
            localPlayerId: String?,
            pgn: String?,
            durationMillis: Long?,
        ): DomainResult<Unit> {
            completeCalls.add(game)
            stored.remove(game.id)
            emitSummaries()
            return DomainResult.Success(Unit)
        }

        private fun emitSummaries() {
            summariesFlow.value = DomainResult.Success(
                stored.values.map { g ->
                    SavedGameSummary(
                        gameId = g.id,
                        mode = g.mode,
                        whitePlayer = g.whitePlayer,
                        blackPlayer = g.blackPlayer,
                        currentFen = FenCodec.toFen(g.currentPosition),
                        activeColor = g.currentPosition.activeColor,
                        halfmoveClock = g.currentPosition.halfmoveClock,
                        fullmoveNumber = g.currentPosition.fullmoveNumber,
                        moveCount = g.plyCount,
                        savedAtEpochMillis = g.updatedAtEpochMillis,
                    )
                },
            )
        }
    }

    private class FakeAppSettingsRepository : AppSettingsRepository {
        private val state = MutableStateFlow(AppSettings())
        override val settings: Flow<AppSettings> = state.asStateFlow()

        override suspend fun setThemeMode(themeMode: AppThemeMode) {
            state.value = state.value.copy(themeMode = themeMode)
        }
        override suspend fun setLanguage(language: AppLanguage) {
            state.value = state.value.copy(language = language)
        }
        override suspend fun setSoundEnabled(enabled: Boolean) {
            state.value = state.value.copy(soundEnabled = enabled)
        }
        override suspend fun setBoardTheme(boardTheme: BoardTheme) {
            state.value = state.value.copy(boardTheme = boardTheme)
        }
        override suspend fun setPieceTheme(pieceTheme: PieceTheme) {
            state.value = state.value.copy(pieceTheme = pieceTheme)
        }
        override suspend fun setCoordinatesEnabled(enabled: Boolean) {
            state.value = state.value.copy(coordinatesEnabled = enabled)
        }
        override suspend fun setLegalMoveHintsEnabled(enabled: Boolean) {
            state.value = state.value.copy(legalMoveHintsEnabled = enabled)
        }
        override suspend fun setLastSelectedGameMode(gameMode: GameMode) {
            state.value = state.value.copy(lastSelectedGameMode = gameMode)
        }
        override suspend fun resetSettings() {
            state.value = AppSettings()
        }
    }
}
