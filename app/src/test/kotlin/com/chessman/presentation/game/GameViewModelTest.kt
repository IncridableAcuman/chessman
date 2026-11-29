package com.chessman.presentation.game

import com.chessman.core.audio.ChessSoundEffect
import com.chessman.core.audio.GameSoundPlayer
import com.chessman.core.common.TimeProvider
import com.chessman.domain.common.DomainError
import com.chessman.domain.common.DomainResult
import com.chessman.domain.gateway.ChessEngineGateway
import com.chessman.domain.gateway.EngineSearchResult
import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessClock
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.LocalPlayerProfile
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.SavedGameSummary
import com.chessman.domain.model.Square
import com.chessman.domain.model.WinReason
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.domain.repository.LocalPlayerRepository
import com.chessman.domain.repository.SavedGameRepository
import com.chessman.domain.rules.FenCodec
import com.chessman.domain.usecase.AgreeDrawUseCase
import com.chessman.domain.usecase.ClaimDrawUseCase
import com.chessman.domain.usecase.CreateGameUseCase
import com.chessman.domain.usecase.EnsureLocalPlayerUseCase
import com.chessman.domain.usecase.FindBestAiMoveUseCase
import com.chessman.domain.usecase.GetLegalMovesUseCase
import com.chessman.domain.usecase.MakeMoveUseCase
import com.chessman.domain.usecase.RedoMoveUseCase
import com.chessman.domain.usecase.ResignGameUseCase
import com.chessman.domain.usecase.TimeoutGameUseCase
import com.chessman.domain.usecase.UndoMoveUseCase
import kotlinx.coroutines.CompletableDeferred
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
    private lateinit var engineGateway: FakeChessEngineGateway
    private lateinit var localPlayerRepo: FakeLocalPlayerRepository
    private lateinit var soundPlayer: RecordingGameSoundPlayer

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        timeProvider = FakeTimeProvider()
        ticker = FakeGameClockTicker()
        savedGameRepo = FakeSavedGameRepository()
        settingsRepo = FakeAppSettingsRepository()
        engineGateway = FakeChessEngineGateway()
        localPlayerRepo = FakeLocalPlayerRepository()
        soundPlayer = RecordingGameSoundPlayer()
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
        findBestAiMoveUseCase = FindBestAiMoveUseCase(engineGateway),
        chessEngineGateway = engineGateway,
        ensureLocalPlayerUseCase = EnsureLocalPlayerUseCase(localPlayerRepo),
        soundPlayer = soundPlayer,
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

    @Test
    fun `vs ai human white locks input while thinking, applies ai reply, and supports 2-ply undo and redo`() =
        runTest(testDispatcher) {
            val aiResponse = CompletableDeferred<DomainResult<EngineSearchResult>>()
            engineGateway.deferredResponses.addLast(aiResponse)

            val vm = createViewModel()
            vm.startOrRestore(
                GameLaunchRequest(
                    mode = GameMode.VS_AI,
                    timeMinutes = 10,
                    aiDifficulty = ChessDifficulty.MEDIUM,
                    humanColor = PieceColor.WHITE,
                ),
            )
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isBoardFlipped)
            assertEquals(PieceColor.WHITE, vm.uiState.value.activeColor)
            assertTrue(vm.uiState.value.isBoardInputEnabled)

            // Human plays e2-e4 -> triggers AI search and locks human input
            vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
            vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
            testScheduler.runCurrent()

            assertTrue(vm.uiState.value.isAiThinking)
            assertFalse(vm.uiState.value.isBoardInputEnabled)
            assertEquals(1, engineGateway.findBestMoveCalls)

            // AI replies e7-e5
            aiResponse.complete(DomainResult.Success(EngineSearchResult(bestMoveUci = "e7e5")))
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isAiThinking)
            assertEquals(PieceColor.WHITE, vm.uiState.value.activeColor)
            assertEquals(2, vm.uiState.value.plyCount)
            assertTrue(vm.uiState.value.canUndo)
            assertTrue(vm.uiState.value.isBoardInputEnabled)

            // Undo on human turn reverts 2 plies (AI reply + human move)
            vm.onEvent(GameUiEvent.UndoClicked)
            advanceUntilIdle()

            assertEquals(0, vm.uiState.value.plyCount)
            assertEquals(PieceColor.WHITE, vm.uiState.value.activeColor)
            assertTrue(vm.uiState.value.canRedo)

            // Redo restores both plies without triggering a duplicate AI search
            vm.onEvent(GameUiEvent.RedoClicked)
            advanceUntilIdle()

            assertEquals(2, vm.uiState.value.plyCount)
            assertEquals(PieceColor.WHITE, vm.uiState.value.activeColor)
            assertEquals(1, engineGateway.findBestMoveCalls)
            assertFalse(vm.uiState.value.isAiThinking)
        }

    @Test
    fun `vs ai undo while thinking cancels search, reverts 1 ply, and ignores stale bestmove`() =
        runTest(testDispatcher) {
            val suspendedAi = CompletableDeferred<DomainResult<EngineSearchResult>>()
            engineGateway.deferredResponses.addLast(suspendedAi)

            val vm = createViewModel()
            vm.startOrRestore(
                GameLaunchRequest(
                    mode = GameMode.VS_AI,
                    aiDifficulty = ChessDifficulty.HARD,
                    humanColor = PieceColor.WHITE,
                ),
            )
            advanceUntilIdle()

            vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
            vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
            testScheduler.runCurrent()

            assertTrue(vm.uiState.value.isAiThinking)
            assertTrue(vm.uiState.value.canUndo)

            // Undo mid-search cancels search and reverts 1 ply
            vm.onEvent(GameUiEvent.UndoClicked)
            advanceUntilIdle()

            assertEquals(0, vm.uiState.value.plyCount)
            assertFalse(vm.uiState.value.isAiThinking)
            assertEquals(1, engineGateway.stopSearchCalls)

            // Late/stale bestmove must be ignored
            suspendedAi.complete(DomainResult.Success(EngineSearchResult(bestMoveUci = "e7e5")))
            advanceUntilIdle()

            assertEquals(0, vm.uiState.value.plyCount)
            assertEquals(PieceColor.WHITE, vm.uiState.value.activeColor)
        }

    @Test
    fun `vs ai human black auto-flips board, plays ai first move, and disables undo until human moves`() =
        runTest(testDispatcher) {
            engineGateway.queuedResults.addLast(DomainResult.Success(EngineSearchResult(bestMoveUci = "e2e4")))
            engineGateway.queuedResults.addLast(DomainResult.Success(EngineSearchResult(bestMoveUci = "g1f3")))

            val vm = createViewModel()
            vm.startOrRestore(
                GameLaunchRequest(
                    mode = GameMode.VS_AI,
                    aiDifficulty = ChessDifficulty.EASY,
                    humanColor = PieceColor.BLACK,
                ),
            )
            advanceUntilIdle()

            assertTrue(vm.uiState.value.isBoardFlipped)
            assertEquals(1, vm.uiState.value.plyCount)
            assertEquals(PieceColor.BLACK, vm.uiState.value.activeColor)
            assertFalse(vm.uiState.value.canUndo)

            // Human plays e7-e5 -> AI plays g1-f3
            vm.onEvent(GameUiEvent.SquareTapped(square("e7")))
            vm.onEvent(GameUiEvent.SquareTapped(square("e5")))
            advanceUntilIdle()

            assertEquals(3, vm.uiState.value.plyCount)
            assertEquals(PieceColor.BLACK, vm.uiState.value.activeColor)
            assertTrue(vm.uiState.value.canUndo)

            // Undo reverts 2 plies back to ply 1 (Black's turn after AI opening move)
            vm.onEvent(GameUiEvent.UndoClicked)
            advanceUntilIdle()

            assertEquals(1, vm.uiState.value.plyCount)
            assertEquals(PieceColor.BLACK, vm.uiState.value.activeColor)
            assertFalse(vm.uiState.value.canUndo)
        }

    @Test
    fun `vs ai handles engine failure with retry, resigns human side, and restores saved ai match`() =
        runTest(testDispatcher) {
            engineGateway.queuedResults.addLast(DomainResult.Failure(DomainError.EngineFailure("timeout")))
            engineGateway.queuedResults.addLast(DomainResult.Success(EngineSearchResult(bestMoveUci = "e7e5")))

            val vm = createViewModel()
            vm.startOrRestore(
                GameLaunchRequest(
                    mode = GameMode.VS_AI,
                    timeMinutes = 5,
                    aiDifficulty = ChessDifficulty.EXPERT,
                    humanColor = PieceColor.WHITE,
                ),
            )
            advanceUntilIdle()

            vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
            vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
            advanceUntilIdle()

            assertTrue(vm.uiState.value.aiSearchFailed)
            assertNotNull(vm.uiState.value.actionError)

            vm.onEvent(GameUiEvent.RetryAiMove)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.aiSearchFailed)
            assertEquals(2, vm.uiState.value.plyCount)

            // Save & exit then restore preserves AI mode and players
            val savedId = vm.uiState.value.gameId!!
            vm.onEvent(GameUiEvent.ConfirmSaveAndExit)
            advanceUntilIdle()

            val restoredVm = createViewModel()
            restoredVm.startOrRestore(GameLaunchRequest(mode = GameMode.VS_AI, savedGameId = savedId))
            advanceUntilIdle()

            assertEquals(GameMode.VS_AI, restoredVm.uiState.value.mode)
            assertEquals(ChessDifficulty.EXPERT, restoredVm.uiState.value.aiDifficulty)
            assertEquals(PieceColor.WHITE, restoredVm.uiState.value.humanColor)
            assertEquals(2, restoredVm.uiState.value.plyCount)

            // Resign always resigns for the human player
            restoredVm.onEvent(GameUiEvent.RequestResignDialog)
            restoredVm.onEvent(GameUiEvent.ConfirmResign)
            advanceUntilIdle()

            assertEquals(GameStatus.RESIGNED, restoredVm.uiState.value.status)
            assertEquals(
                ChessGameResult.Win(PieceColor.BLACK, WinReason.RESIGNATION),
                restoredVm.uiState.value.result,
            )
        }

    @Test
    fun `vs ai restart and exit cancel active search and ignore late bestmove`() =
        runTest(testDispatcher) {
            val firstSuspended = CompletableDeferred<DomainResult<EngineSearchResult>>()
            engineGateway.deferredResponses.addLast(firstSuspended)

            val vm = createViewModel()
            vm.startOrRestore(
                GameLaunchRequest(
                    mode = GameMode.VS_AI,
                    timeMinutes = 10,
                    aiDifficulty = ChessDifficulty.MEDIUM,
                    humanColor = PieceColor.WHITE,
                ),
            )
            advanceUntilIdle()

            // Start AI search, then cancel via Restart dialog
            vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
            vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
            testScheduler.runCurrent()
            assertTrue(vm.uiState.value.isAiThinking)

            vm.onEvent(GameUiEvent.RequestRestartDialog)
            vm.onEvent(GameUiEvent.ConfirmRestart(TimeControlOption.FIVE_MINUTES))
            advanceUntilIdle()

            assertTrue(engineGateway.stopSearchCalls >= 1)
            assertEquals(0, vm.uiState.value.plyCount)
            assertFalse(vm.uiState.value.isAiThinking)
            firstSuspended.complete(DomainResult.Success(EngineSearchResult(bestMoveUci = "e7e5")))
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.plyCount)

            // Start another AI search, then cancel by leaving the screen (Save & Exit)
            val secondSuspended = CompletableDeferred<DomainResult<EngineSearchResult>>()
            engineGateway.deferredResponses.addLast(secondSuspended)
            vm.onEvent(GameUiEvent.SquareTapped(square("d2")))
            vm.onEvent(GameUiEvent.SquareTapped(square("d4")))
            testScheduler.runCurrent()
            assertTrue(vm.uiState.value.isAiThinking)

            vm.onEvent(GameUiEvent.ConfirmSaveAndExit)
            advanceUntilIdle()
            assertTrue(engineGateway.stopSearchCalls >= 2)
            assertFalse(vm.uiState.value.isAiThinking)
            secondSuspended.complete(DomainResult.Success(EngineSearchResult(bestMoveUci = "d7d5")))
            advanceUntilIdle()
            assertEquals(1, vm.uiState.value.plyCount)
        }

    @Test
    fun `vs ai rejects illegal engine move, handles ai timeout, and undoes special moves`() =
        runTest(testDispatcher) {
            // 1. Illegal AI move is rejected by domain rules without corrupting game state
            engineGateway.queuedResults.addLast(DomainResult.Success(EngineSearchResult(bestMoveUci = "e8e1")))
            val vm = createViewModel()
            vm.startOrRestore(
                GameLaunchRequest(
                    mode = GameMode.VS_AI,
                    timeMinutes = 5,
                    aiDifficulty = ChessDifficulty.MEDIUM,
                    humanColor = PieceColor.WHITE,
                ),
            )
            advanceUntilIdle()

            vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
            vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
            advanceUntilIdle()

            assertEquals(1, vm.uiState.value.plyCount)
            assertEquals(PieceColor.BLACK, vm.uiState.value.activeColor)
            assertTrue(vm.uiState.value.aiSearchFailed)

            // 2. AI timeout while thinking finishes game in White's favor
            val suspendedAi = CompletableDeferred<DomainResult<EngineSearchResult>>()
            engineGateway.deferredResponses.addLast(suspendedAi)
            vm.onEvent(GameUiEvent.RetryAiMove)
            testScheduler.runCurrent()
            assertTrue(vm.uiState.value.isAiThinking)

            timeProvider.advanceBy(300_001L)
            ticker.emitTick()
            advanceUntilIdle()

            assertEquals(GameStatus.TIMEOUT, vm.uiState.value.status)
            assertEquals(ChessGameResult.Win(PieceColor.WHITE, WinReason.TIMEOUT), vm.uiState.value.result)
            assertFalse(vm.uiState.value.isAiThinking)
            suspendedAi.complete(DomainResult.Success(EngineSearchResult(bestMoveUci = "e7e5")))
            advanceUntilIdle()
            assertEquals(GameStatus.TIMEOUT, vm.uiState.value.status)

            // 3. VS_AI undo/redo preserves castling, en passant, and promotion via saved game setup
            val specialGame = ChessGame.create(
                id = "ai-special-moves",
                mode = GameMode.VS_AI,
                whitePlayer = ChessPlayer.human("w", "White", PieceColor.WHITE),
                blackPlayer = ChessPlayer.ai(PieceColor.BLACK, ChessDifficulty.MEDIUM),
                initialPosition = (FenCodec.parse("4k3/P7/8/3pP3/8/8/8/R3K2R w KQ d6 0 1") as DomainResult.Success).value,
            )
            savedGameRepo.saveGame(specialGame, savedAtEpochMillis = 1_000L)

            val specialGatewayCallsBefore = engineGateway.findBestMoveCalls
            engineGateway.queuedResults.addLast(DomainResult.Success(EngineSearchResult(bestMoveUci = "e8d8")))
            engineGateway.queuedResults.addLast(DomainResult.Success(EngineSearchResult(bestMoveUci = "d8d7")))
            engineGateway.queuedResults.addLast(DomainResult.Success(EngineSearchResult(bestMoveUci = "d7e6")))

            val specialVm = createViewModel()
            specialVm.startOrRestore(GameLaunchRequest(mode = GameMode.VS_AI, savedGameId = "ai-special-moves"))
            advanceUntilIdle()

            // En passant (e5-d6) while d6 target is active + AI reply (e8-d8)
            specialVm.onEvent(GameUiEvent.SquareTapped(square("e5")))
            specialVm.onEvent(GameUiEvent.SquareTapped(square("d6")))
            advanceUntilIdle()
            assertEquals(2, specialVm.uiState.value.plyCount)

            // Castling (e1-g1) + AI reply (d8-d7)
            specialVm.onEvent(GameUiEvent.SquareTapped(square("e1")))
            specialVm.onEvent(GameUiEvent.SquareTapped(square("g1")))
            advanceUntilIdle()
            assertEquals(4, specialVm.uiState.value.plyCount)

            // Promotion (a7-a8 = Queen) + AI reply (d7-e6)
            specialVm.onEvent(GameUiEvent.SquareTapped(square("a7")))
            specialVm.onEvent(GameUiEvent.SquareTapped(square("a8")))
            advanceUntilIdle()
            specialVm.onEvent(GameUiEvent.PromotionSelected(PieceType.QUEEN))
            advanceUntilIdle()
            assertEquals(6, specialVm.uiState.value.plyCount)
            assertEquals(PieceType.QUEEN, specialVm.uiState.value.board[square("a8")]?.type)

            // Undo 2 plies removes promotion + AI reply, then Redo restores both without extra AI call
            val callsAfterPromotion = engineGateway.findBestMoveCalls
            assertEquals(specialGatewayCallsBefore + 3, callsAfterPromotion)

            specialVm.onEvent(GameUiEvent.UndoClicked)
            advanceUntilIdle()
            assertEquals(4, specialVm.uiState.value.plyCount)
            assertEquals(PieceType.PAWN, specialVm.uiState.value.board[square("a7")]?.type)

            specialVm.onEvent(GameUiEvent.RedoClicked)
            advanceUntilIdle()
            assertEquals(6, specialVm.uiState.value.plyCount)
            assertEquals(PieceType.QUEEN, specialVm.uiState.value.board[square("a8")]?.type)
            assertEquals(callsAfterPromotion, engineGateway.findBestMoveCalls)
        }

    @Test
    fun `saving and completing games ensures local player and attaches localPlayerId`() = runTest(testDispatcher) {
        engineGateway.queuedResults.addLast(DomainResult.Success(EngineSearchResult(bestMoveUci = "e7e5")))

        val vm = createViewModel()
        vm.startOrRestore(
            GameLaunchRequest(
                mode = GameMode.VS_AI,
                aiDifficulty = ChessDifficulty.MEDIUM,
                humanColor = PieceColor.WHITE,
            ),
        )
        advanceUntilIdle()

        vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
        advanceUntilIdle()

        vm.onEvent(GameUiEvent.ConfirmSaveAndExit)
        advanceUntilIdle()
        assertEquals(LocalPlayerProfile.DEFAULT_ID, savedGameRepo.savedLocalPlayerIds.single())

        vm.onEvent(GameUiEvent.RequestResignDialog)
        vm.onEvent(GameUiEvent.ConfirmResign)
        advanceUntilIdle()
        assertEquals(LocalPlayerProfile.DEFAULT_ID, savedGameRepo.completedLocalPlayerIds.single())
        assertNotNull((localPlayerRepo.getLocalPlayer() as DomainResult.Success).value)
    }

    @Test
    fun `sound effects respect settings soundEnabled preference`() = runTest(testDispatcher) {
        val vm = createViewModel()
        vm.startOrRestore(GameLaunchRequest(mode = GameMode.LOCAL_PRACTICE))
        advanceUntilIdle()

        vm.onEvent(GameUiEvent.SquareTapped(square("e2")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e4")))
        advanceUntilIdle()
        assertEquals(listOf(ChessSoundEffect.MOVE), soundPlayer.playedEffects)

        settingsRepo.setSoundEnabled(false)
        advanceUntilIdle()

        vm.onEvent(GameUiEvent.SquareTapped(square("e7")))
        vm.onEvent(GameUiEvent.SquareTapped(square("e5")))
        advanceUntilIdle()
        assertEquals(listOf(ChessSoundEffect.MOVE), soundPlayer.playedEffects)
    }

    private class RecordingGameSoundPlayer : GameSoundPlayer {
        val playedEffects = mutableListOf<ChessSoundEffect>()
        override fun play(effect: ChessSoundEffect) {
            playedEffects.add(effect)
        }
    }

    private class FakeChessEngineGateway : ChessEngineGateway {
        val deferredResponses = ArrayDeque<CompletableDeferred<DomainResult<EngineSearchResult>>>()
        val queuedResults = ArrayDeque<DomainResult<EngineSearchResult>>()
        var findBestMoveCalls: Int = 0
        var stopSearchCalls: Int = 0

        override suspend fun initialize(): DomainResult<Unit> = DomainResult.Success(Unit)

        override suspend fun findBestMove(
            position: ChessPosition,
            difficulty: ChessDifficulty,
        ): DomainResult<EngineSearchResult> {
            findBestMoveCalls++
            if (deferredResponses.isNotEmpty()) {
                return deferredResponses.removeFirst().await()
            }
            if (queuedResults.isNotEmpty()) {
                return queuedResults.removeFirst()
            }
            return DomainResult.Failure(DomainError.EngineFailure("No queued test response"))
        }

        override suspend fun stopSearch() {
            stopSearchCalls++
        }

        override suspend fun shutdown() {}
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
        val savedLocalPlayerIds = mutableListOf<String?>()
        val completedLocalPlayerIds = mutableListOf<String?>()

        override fun observeSavedGames(): Flow<DomainResult<List<SavedGameSummary>>> = summariesFlow.asStateFlow()

        override suspend fun saveGame(
            game: ChessGame,
            localPlayerId: String?,
            savedAtEpochMillis: Long,
        ): DomainResult<Unit> {
            savedLocalPlayerIds.add(localPlayerId)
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
            completedLocalPlayerIds.add(localPlayerId)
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
        override suspend fun setAiSetupPreferences(
            difficulty: com.chessman.domain.model.ChessDifficulty,
            humanColor: PieceColor,
            timeControlMinutes: Int?,
        ) {
            state.value = state.value.copy(
                lastAiDifficulty = difficulty,
                lastAiHumanColor = humanColor,
                lastAiTimeControlMinutes = timeControlMinutes,
            )
        }
        override suspend fun resetSettings() {
            state.value = AppSettings()
        }
    }

    private class FakeLocalPlayerRepository : LocalPlayerRepository {
        private val playerFlow = MutableStateFlow<DomainResult<LocalPlayerProfile?>>(DomainResult.Success(null))

        override fun observeLocalPlayer(playerId: String): Flow<DomainResult<LocalPlayerProfile?>> = playerFlow.asStateFlow()

        override suspend fun getLocalPlayer(playerId: String): DomainResult<LocalPlayerProfile?> =
            playerFlow.value

        override suspend fun saveLocalPlayer(profile: LocalPlayerProfile): DomainResult<Unit> {
            playerFlow.value = DomainResult.Success(profile)
            return DomainResult.Success(Unit)
        }

        override suspend fun deleteLocalPlayer(playerId: String): DomainResult<Unit> {
            playerFlow.value = DomainResult.Success(null)
            return DomainResult.Success(Unit)
        }
    }
}
