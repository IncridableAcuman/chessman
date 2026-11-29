package com.chessman.presentation.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.R
import com.chessman.core.audio.ChessSoundEffect
import com.chessman.core.audio.GameSoundPlayer
import com.chessman.core.common.TimeProvider
import com.chessman.core.common.UiText
import com.chessman.domain.common.DomainResult
import com.chessman.domain.gateway.ChessEngineGateway
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.ChessClock
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessGame
import com.chessman.domain.model.ChessMove
import com.chessman.domain.model.ChessPlayer
import com.chessman.domain.model.DrawClaimType
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.MaterialSummary
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.domain.repository.SavedGameRepository
import com.chessman.domain.rules.PgnFormatter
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
import com.chessman.presentation.game.components.MoveHistoryRowItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class GameViewModel @Inject constructor(
    private val createGameUseCase: CreateGameUseCase,
    private val getLegalMovesUseCase: GetLegalMovesUseCase,
    private val makeMoveUseCase: MakeMoveUseCase,
    private val undoMoveUseCase: UndoMoveUseCase,
    private val redoMoveUseCase: RedoMoveUseCase,
    private val resignGameUseCase: ResignGameUseCase,
    private val claimDrawUseCase: ClaimDrawUseCase,
    private val agreeDrawUseCase: AgreeDrawUseCase,
    private val timeoutGameUseCase: TimeoutGameUseCase,
    private val savedGameRepository: SavedGameRepository,
    private val appSettingsRepository: AppSettingsRepository,
    private val timeProvider: TimeProvider,
    private val clockTicker: GameClockTicker,
    private val findBestAiMoveUseCase: FindBestAiMoveUseCase,
    private val chessEngineGateway: ChessEngineGateway,
    private val ensureLocalPlayerUseCase: EnsureLocalPlayerUseCase,
    private val soundPlayer: GameSoundPlayer,
) : ViewModel() {

    private val actionMutex = Mutex()
    private val persistedCompletedGameIds = mutableSetOf<String>()

    private var initializedRequest: GameLaunchRequest? = null
    private var currentGame: ChessGame? = null
    private var selectedLegalMoves: List<ChessMove> = emptyList()
    private var loadedFromSavedGameId: String? = null

    private var activeAnchorMonotonicMs: Long? = null
    private var accumulatedPlayDurationMs: Long = 0L
    private var isScreenPaused: Boolean = false
    private var tickerJob: Job? = null
    private var aiSearchJob: Job? = null
    private var aiSearchGeneration: Long = 0L
    private var activeAiDifficulty: ChessDifficulty? = null
    private var activeHumanColor: PieceColor? = null
    private var latestSettings: AppSettings = AppSettings()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<GameUiEffect>(replay = 0, extraBufferCapacity = 2)
    val effects: SharedFlow<GameUiEffect> = _effects.asSharedFlow()

    init {
        viewModelScope.launch {
            appSettingsRepository.settings.collect { settings ->
                latestSettings = settings
                _uiState.update { state ->
                    state.copy(
                        showCoordinates = settings.coordinatesEnabled,
                        showLegalHints = settings.legalMoveHintsEnabled,
                        boardTheme = settings.boardTheme,
                        pieceTheme = settings.pieceTheme,
                    )
                }
            }
        }
    }

    fun startOrRestore(request: GameLaunchRequest) {
        viewModelScope.launch {
            actionMutex.withLock {
                if (initializedRequest == request && currentGame != null && _uiState.value.loadError == null) {
                    return@withLock
                }
                initializedRequest = request
                initializeGameLocked(request)
            }
        }
    }

    fun onEvent(event: GameUiEvent) {
        viewModelScope.launch {
            actionMutex.withLock {
                handleEventLocked(event)
            }
        }
    }

    private suspend fun handleEventLocked(event: GameUiEvent) {
        when (event) {
            is GameUiEvent.SquareTapped -> onSquareTappedLocked(event.square)
            is GameUiEvent.PromotionSelected -> onPromotionSelectedLocked(event.pieceType)
            GameUiEvent.PromotionDismissed -> onPromotionDismissedLocked()
            GameUiEvent.UndoClicked -> onUndoLocked()
            GameUiEvent.RedoClicked -> onRedoLocked()
            GameUiEvent.FlipBoardClicked -> onFlipBoardLocked()
            GameUiEvent.TogglePauseClicked -> onTogglePauseLocked()
            GameUiEvent.ClaimThreefoldDrawClicked -> onClaimDrawLocked(DrawClaimType.THREEFOLD_REPETITION)
            GameUiEvent.ClaimFiftyMoveDrawClicked -> onClaimDrawLocked(DrawClaimType.FIFTY_MOVE_RULE)
            GameUiEvent.RequestResignDialog -> openModalDialogLocked(GameDialogType.RESIGN)
            GameUiEvent.ConfirmResign -> onConfirmResignLocked()
            GameUiEvent.RequestAgreeDrawDialog -> openModalDialogLocked(GameDialogType.AGREE_DRAW)
            GameUiEvent.ConfirmAgreeDraw -> onConfirmAgreeDrawLocked()
            GameUiEvent.RequestRestartDialog -> onRequestRestartLocked()
            is GameUiEvent.ConfirmRestart -> onConfirmRestartLocked(event.timeControl)
            GameUiEvent.RequestExit -> onRequestExitLocked()
            GameUiEvent.ConfirmSaveAndExit -> onConfirmSaveAndExitLocked()
            GameUiEvent.ConfirmDiscardAndExit -> onConfirmDiscardAndExitLocked()
            GameUiEvent.DismissDialog -> onDismissDialogLocked()
            GameUiEvent.OpenMoveHistorySheet -> onOpenMoveHistorySheetLocked()
            GameUiEvent.CloseMoveHistorySheet -> onCloseMoveHistorySheetLocked()
            GameUiEvent.DismissResultDialog -> _uiState.update { it.copy(showResultDialog = false) }
            GameUiEvent.StartNewGameFromResult -> onConfirmRestartLocked(_uiState.value.selectedTimeControl)
            GameUiEvent.ReturnHomeFromResult -> _effects.emit(GameUiEffect.NavigateBack)
            GameUiEvent.DismissActionError -> _uiState.update { it.copy(actionError = null) }
            GameUiEvent.RetryAiMove -> onRetryAiMoveLocked()
            GameUiEvent.RetryLoad -> initializedRequest?.let { initializeGameLocked(it) }
            GameUiEvent.ScreenPaused -> onScreenPausedLocked()
            GameUiEvent.ScreenResumed -> onScreenResumedLocked()
        }
    }

    private suspend fun initializeGameLocked(request: GameLaunchRequest) {
        cancelAiSearchLocked()
        stopTickerLocked()
        activeAnchorMonotonicMs = null
        accumulatedPlayDurationMs = 0L
        selectedLegalMoves = emptyList()
        activeAiDifficulty = null
        activeHumanColor = null
        _uiState.update {
            it.copy(
                isLoading = true,
                loadError = null,
                actionError = null,
                selectedSquare = null,
                legalDestinations = emptySet(),
                captureDestinations = emptySet(),
                pendingPromotion = null,
                activeDialog = null,
                isMoveHistorySheetVisible = false,
                showResultDialog = false,
                isManuallyPaused = false,
                isAiThinking = false,
                aiSearchFailed = false,
            )
        }

        if (request.savedGameId != null) {
            when (val loaded = savedGameRepository.loadGame(request.savedGameId)) {
                is DomainResult.Success -> {
                    loadedFromSavedGameId = request.savedGameId
                    val restored = loaded.value.let { game ->
                        if (game.clock != null && !game.status.isTerminal) {
                            game.resumeClock(timeProvider.currentTimeMillis())
                        } else {
                            game
                        }
                    }
                    currentGame = restored
                    if (restored.mode == GameMode.VS_AI) {
                        val inferredHumanColor = if (restored.whitePlayer.isHuman) {
                            PieceColor.WHITE
                        } else {
                            PieceColor.BLACK
                        }
                        activeHumanColor = inferredHumanColor
                        activeAiDifficulty = restored.playerFor(inferredHumanColor.opposite()).difficulty
                            ?: latestSettings.lastAiDifficulty
                    }
                    accumulatedPlayDurationMs = estimateInitialDuration(restored)
                    val preset = TimeControlOption.fromMinutes(
                        restored.clock?.baseTimeMillis?.let { (it / 60_000L).toInt() },
                    )
                    if (restored.status.isTerminal) {
                        persistedCompletedGameIds.add(restored.id)
                    } else {
                        resetClockAnchorLocked(restored)
                    }
                    publishGameStateLocked(
                        game = restored,
                        selectedTimeControl = preset,
                        isBoardFlipped = restored.mode == GameMode.VS_AI && activeHumanColor == PieceColor.BLACK,
                        showResultDialog = restored.status.isTerminal,
                    )
                    syncTickerLocked()
                    maybeScheduleAiTurnLocked()
                }
                is DomainResult.Failure -> {
                    currentGame = null
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadError = UiText.StringResource(R.string.game_error_load_failed),
                        )
                    }
                }
            }
            return
        }

        loadedFromSavedGameId = null
        val effectiveDifficulty = if (request.mode == GameMode.VS_AI) {
            request.aiDifficulty ?: latestSettings.lastAiDifficulty
        } else {
            null
        }
        val effectiveHumanColor = if (request.mode == GameMode.VS_AI) {
            request.humanColor ?: latestSettings.lastAiHumanColor
        } else {
            null
        }
        val effectiveTimeControl = when {
            request.timeMinutes != null -> TimeControlOption.fromMinutes(request.timeMinutes)
            request.mode == GameMode.LOCAL_PRACTICE -> TimeControlOption.UNLIMITED
            request.mode == GameMode.VS_AI -> {
                if (request.aiDifficulty != null || request.humanColor != null) {
                    TimeControlOption.UNLIMITED
                } else {
                    TimeControlOption.fromMinutes(latestSettings.lastAiTimeControlMinutes)
                }
            }
            else -> TimeControlOption.TEN_MINUTES
        }
        createAndStartFreshGameLocked(
            mode = request.mode,
            timeControl = effectiveTimeControl,
            incrementSeconds = request.incrementSeconds,
            aiDifficulty = effectiveDifficulty,
            humanColor = effectiveHumanColor,
        )
    }

    private suspend fun createAndStartFreshGameLocked(
        mode: GameMode,
        timeControl: TimeControlOption,
        incrementSeconds: Int = timeControl.incrementSeconds,
        aiDifficulty: ChessDifficulty? = activeAiDifficulty,
        humanColor: PieceColor? = activeHumanColor,
    ) {
        cancelAiSearchLocked()
        val resolvedHumanColor = if (mode == GameMode.VS_AI) {
            humanColor ?: PieceColor.WHITE
        } else {
            null
        }
        val resolvedDifficulty = if (mode == GameMode.VS_AI) {
            aiDifficulty ?: ChessDifficulty.MEDIUM
        } else {
            null
        }
        activeHumanColor = resolvedHumanColor
        activeAiDifficulty = resolvedDifficulty

        val whitePlayer = if (mode == GameMode.VS_AI && resolvedHumanColor == PieceColor.BLACK) {
            ChessPlayer.ai(color = PieceColor.WHITE, difficulty = resolvedDifficulty!!)
        } else {
            ChessPlayer.human(
                id = DEFAULT_WHITE_PLAYER_ID,
                name = DEFAULT_WHITE_PLAYER_NAME,
                color = PieceColor.WHITE,
            )
        }
        val blackPlayer = if (mode == GameMode.VS_AI && resolvedHumanColor == PieceColor.WHITE) {
            ChessPlayer.ai(color = PieceColor.BLACK, difficulty = resolvedDifficulty!!)
        } else {
            ChessPlayer.human(
                id = DEFAULT_BLACK_PLAYER_ID,
                name = DEFAULT_BLACK_PLAYER_NAME,
                color = PieceColor.BLACK,
            )
        }

        val clock = timeControl.minutes?.let { minutes ->
            ChessClock.minutes(minutes = minutes, incrementSeconds = incrementSeconds)
        }
        val createdAt = timeProvider.currentTimeMillis()
        val result = createGameUseCase(
            id = UUID.randomUUID().toString(),
            mode = mode,
            whitePlayer = whitePlayer,
            blackPlayer = blackPlayer,
            clock = clock,
            createdAtEpochMillis = createdAt,
        )

        when (result) {
            is DomainResult.Success -> {
                val game = result.value
                currentGame = game
                accumulatedPlayDurationMs = 0L
                selectedLegalMoves = emptyList()
                resetClockAnchorLocked(game)
                publishGameStateLocked(
                    game = game,
                    selectedTimeControl = timeControl,
                    isBoardFlipped = mode == GameMode.VS_AI && resolvedHumanColor == PieceColor.BLACK,
                    isManuallyPaused = false,
                    showResultDialog = false,
                )
                syncTickerLocked()
                try {
                    appSettingsRepository.setLastSelectedGameMode(mode)
                } catch (c: CancellationException) {
                    throw c
                } catch (_: Exception) {
                    // Preference persistence failure should not block starting a local game.
                }
                maybeScheduleAiTurnLocked()
            }
            is DomainResult.Failure -> {
                currentGame = null
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = UiText.StringResource(R.string.game_error_action_failed),
                    )
                }
            }
        }
    }

    private suspend fun onSquareTappedLocked(square: Square) {
        if (!_uiState.value.isBoardInputEnabled) return
        val game = currentGame ?: return
        if (!game.activePlayer.isHuman) return
        val selected = _uiState.value.selectedSquare

        if (selected == null) {
            selectOwnPieceIfPresentLocked(game, square)
            return
        }

        if (selected == square) {
            clearSelectionLocked()
            return
        }

        val matchingMoves = selectedLegalMoves.filter { it.to == square }
        if (matchingMoves.isEmpty()) {
            val tappedPiece = game.currentPosition.board[square]
            if (tappedPiece != null && tappedPiece.color == game.currentPosition.activeColor) {
                selectOwnPieceIfPresentLocked(game, square)
            } else {
                clearSelectionLocked()
            }
            return
        }

        if (matchingMoves.any { it.promotion != null }) {
            pauseActiveClockForModalLocked()
            _uiState.update {
                it.copy(
                    pendingPromotion = PendingPromotion(
                        from = selected,
                        to = square,
                        color = game.currentPosition.activeColor,
                    ),
                )
            }
            syncTickerLocked()
            return
        }

        executeMoveLocked(from = selected, to = square, promotion = null)
    }

    private fun selectOwnPieceIfPresentLocked(game: ChessGame, square: Square) {
        val piece = game.currentPosition.board[square]
        if (piece == null || piece.color != game.currentPosition.activeColor) {
            return
        }
        val moves = getLegalMovesUseCase(game, square)
        selectedLegalMoves = moves
        val captures = moves.asSequence().filter { it.isCapture }.map { it.to }.toSet()
        val nonCaptures = moves.asSequence().filterNot { it.isCapture }.map { it.to }.toSet()
        _uiState.update {
            it.copy(
                selectedSquare = square,
                legalDestinations = nonCaptures,
                captureDestinations = captures,
                actionError = null,
            )
        }
    }

    private fun clearSelectionLocked() {
        selectedLegalMoves = emptyList()
        _uiState.update {
            it.copy(
                selectedSquare = null,
                legalDestinations = emptySet(),
                captureDestinations = emptySet(),
            )
        }
    }

    private suspend fun onPromotionSelectedLocked(pieceType: PieceType) {
        val pending = _uiState.value.pendingPromotion ?: return
        _uiState.update { it.copy(pendingPromotion = null) }
        executeMoveLocked(from = pending.from, to = pending.to, promotion = pieceType)
    }

    private fun onPromotionDismissedLocked() {
        if (_uiState.value.pendingPromotion == null) return
        _uiState.update { it.copy(pendingPromotion = null) }
        clearSelectionLocked()
        resumeActiveClockIfEligibleLocked()
        syncTickerLocked()
    }

    private suspend fun executeMoveLocked(
        from: Square,
        to: Square,
        promotion: PieceType?,
    ) {
        val timedOutGame = flushClockAndCheckTimeoutLocked()
        if (timedOutGame != null) {
            finalizeTerminalGameLocked(timedOutGame)
            return
        }

        val game = currentGame ?: return
        val nowEpoch = timeProvider.currentTimeMillis()
        when (val result = makeMoveUseCase(game, from, to, promotion, timestampEpochMillis = nowEpoch, elapsedMillis = 0L)) {
            is DomainResult.Success -> {
                val updated = result.value
                currentGame = updated
                selectedLegalMoves = emptyList()
                resetClockAnchorLocked(updated)
                playSoundForMove(updated)
                if (updated.status.isTerminal) {
                    finalizeTerminalGameLocked(updated)
                } else {
                    publishGameStateLocked(updated, selectedSquare = null)
                    syncTickerLocked()
                    maybeScheduleAiTurnLocked()
                }
            }
            is DomainResult.Failure -> {
                clearSelectionLocked()
                _uiState.update {
                    it.copy(actionError = UiText.StringResource(R.string.game_error_action_failed))
                }
                resumeActiveClockIfEligibleLocked()
                syncTickerLocked()
            }
        }
    }

    private suspend fun onUndoLocked() {
        val game = currentGame ?: return
        if (!canUndoForMode(game)) return

        val wasAiTurn = game.mode == GameMode.VS_AI && (!game.activePlayer.isHuman || aiSearchJob?.isActive == true)
        if (game.mode == GameMode.VS_AI) {
            cancelAiSearchLocked()
        }

        val pliesToUndo = when {
            game.mode != GameMode.VS_AI -> 1
            wasAiTurn -> 1
            game.moveHistory.size >= 2 -> 2
            else -> return
        }

        flushClockElapsedWithoutTimeoutLocked()

        when (val result = undoMoveUseCase(game, plies = pliesToUndo, timestampEpochMillis = timeProvider.currentTimeMillis())) {
            is DomainResult.Success -> {
                val updated = result.value
                currentGame = updated
                selectedLegalMoves = emptyList()
                resetClockAnchorLocked(updated)
                publishGameStateLocked(
                    game = updated,
                    selectedSquare = null,
                    showResultDialog = false,
                )
                syncTickerLocked()
            }
            is DomainResult.Failure -> {
                _uiState.update {
                    it.copy(actionError = UiText.StringResource(R.string.game_error_action_failed))
                }
            }
        }
    }

    private suspend fun onRedoLocked() {
        val game = currentGame ?: return
        if (!canRedoForMode(game)) return
        if (game.mode == GameMode.VS_AI) {
            cancelAiSearchLocked()
        }
        val humanColor = activeHumanColor ?: PieceColor.WHITE
        val pliesToRedo = if (
            game.mode == GameMode.VS_AI &&
            game.redoEntries.size >= 2 &&
            game.redoEntries.last().move.piece.color == humanColor &&
            game.redoEntries[game.redoEntries.size - 2].move.piece.color == humanColor.opposite()
        ) {
            2
        } else {
            1
        }
        flushClockElapsedWithoutTimeoutLocked()

        when (val result = redoMoveUseCase(game, plies = pliesToRedo, timestampEpochMillis = timeProvider.currentTimeMillis())) {
            is DomainResult.Success -> {
                val updated = result.value
                currentGame = updated
                selectedLegalMoves = emptyList()
                resetClockAnchorLocked(updated)
                playSoundForMove(updated)
                if (updated.status.isTerminal) {
                    finalizeTerminalGameLocked(updated)
                } else {
                    publishGameStateLocked(updated, selectedSquare = null)
                    syncTickerLocked()
                    maybeScheduleAiTurnLocked()
                }
            }
            is DomainResult.Failure -> {
                _uiState.update {
                    it.copy(actionError = UiText.StringResource(R.string.game_error_action_failed))
                }
            }
        }
    }

    private fun onFlipBoardLocked() {
        _uiState.update { it.copy(isBoardFlipped = !it.isBoardFlipped) }
    }

    private fun onTogglePauseLocked() {
        val game = currentGame ?: return
        if (game.status.isTerminal || game.clock == null) return

        val nextPaused = !_uiState.value.isManuallyPaused
        if (nextPaused) {
            cancelAiSearchLocked()
            flushClockElapsedWithoutTimeoutLocked()
            currentGame = currentGame?.pauseClock(elapsedMillis = 0L, timestampEpochMillis = timeProvider.currentTimeMillis())
            activeAnchorMonotonicMs = null
            _uiState.update { it.copy(isManuallyPaused = true) }
            clearSelectionLocked()
            currentGame?.let { publishGameStateLocked(it) }
            syncTickerLocked()
        } else {
            _uiState.update { it.copy(isManuallyPaused = false) }
            currentGame = currentGame?.resumeClock(timestampEpochMillis = timeProvider.currentTimeMillis())
            resetClockAnchorLocked(currentGame)
            clearSelectionLocked()
            currentGame?.let { publishGameStateLocked(it) }
            syncTickerLocked()
            maybeScheduleAiTurnLocked()
        }
    }

    private suspend fun onClaimDrawLocked(claimType: DrawClaimType) {
        val game = currentGame ?: return
        if (game.status.isTerminal) return
        flushClockElapsedWithoutTimeoutLocked()

        val activeGame = currentGame ?: return
        when (val result = claimDrawUseCase(activeGame, claimType, timeProvider.currentTimeMillis())) {
            is DomainResult.Success -> finalizeTerminalGameLocked(result.value)
            is DomainResult.Failure -> _uiState.update {
                it.copy(actionError = UiText.StringResource(R.string.game_error_action_failed))
            }
        }
    }

    private fun openModalDialogLocked(dialogType: GameDialogType) {
        if (_uiState.value.isLoading || _uiState.value.loadError != null) return
        cancelAiSearchLocked()
        pauseActiveClockForModalLocked()
        _uiState.update { it.copy(activeDialog = dialogType) }
        syncTickerLocked()
    }

    private suspend fun onConfirmResignLocked() {
        val game = currentGame ?: return
        _uiState.update { it.copy(activeDialog = null) }
        if (game.status.isTerminal) return
        cancelAiSearchLocked()

        flushClockElapsedWithoutTimeoutLocked()
        val activeGame = currentGame ?: return
        val resigningColor = if (activeGame.mode == GameMode.VS_AI) {
            activeHumanColor ?: PieceColor.WHITE
        } else {
            activeGame.currentPosition.activeColor
        }
        when (
            val result = resignGameUseCase(
                game = activeGame,
                resigningColor = resigningColor,
                timestampEpochMillis = timeProvider.currentTimeMillis(),
            )
        ) {
            is DomainResult.Success -> finalizeTerminalGameLocked(result.value)
            is DomainResult.Failure -> {
                resumeActiveClockIfEligibleLocked()
                syncTickerLocked()
            }
        }
    }

    private suspend fun onConfirmAgreeDrawLocked() {
        val game = currentGame ?: return
        _uiState.update { it.copy(activeDialog = null) }
        if (game.status.isTerminal) return

        flushClockElapsedWithoutTimeoutLocked()
        val activeGame = currentGame ?: return
        when (val result = agreeDrawUseCase(activeGame, timeProvider.currentTimeMillis())) {
            is DomainResult.Success -> finalizeTerminalGameLocked(result.value)
            is DomainResult.Failure -> {
                resumeActiveClockIfEligibleLocked()
                syncTickerLocked()
            }
        }
    }

    private suspend fun onRequestRestartLocked() {
        currentGame ?: return
        openModalDialogLocked(GameDialogType.RESTART)
    }

    private suspend fun onConfirmRestartLocked(timeControl: TimeControlOption) {
        cancelAiSearchLocked()
        val previousSavedId = loadedFromSavedGameId
        loadedFromSavedGameId = null
        _uiState.update { it.copy(activeDialog = null, showResultDialog = false) }
        if (previousSavedId != null && currentGame?.status?.isTerminal == false) {
            savedGameRepository.deleteSavedGame(previousSavedId)
        }
        val mode = currentGame?.mode ?: initializedRequest?.mode ?: GameMode.LOCAL_MULTIPLAYER
        createAndStartFreshGameLocked(
            mode = mode,
            timeControl = timeControl,
            incrementSeconds = timeControl.incrementSeconds,
            aiDifficulty = activeAiDifficulty,
            humanColor = activeHumanColor,
        )
    }

    private suspend fun onRequestExitLocked() {
        val game = currentGame
        if (game == null || game.status.isTerminal || game.plyCount == 0) {
            cancelAiSearchLocked()
            stopTickerLocked()
            _effects.emit(GameUiEffect.NavigateBack)
            return
        }
        openModalDialogLocked(GameDialogType.EXIT)
    }

    private suspend fun onConfirmSaveAndExitLocked() {
        val game = currentGame ?: return
        cancelAiSearchLocked()
        if (game.status.isTerminal) {
            _uiState.update { it.copy(activeDialog = null) }
            _effects.emit(GameUiEffect.NavigateBack)
            return
        }

        flushClockElapsedWithoutTimeoutLocked()
        val snapshotToSave = (currentGame ?: game).let { current ->
            if (current.clock != null) {
                current.pauseClock(elapsedMillis = 0L, timestampEpochMillis = timeProvider.currentTimeMillis())
            } else {
                current.copy(updatedAtEpochMillis = timeProvider.currentTimeMillis())
            }
        }
        currentGame = snapshotToSave
        _uiState.update { it.copy(isSaving = true) }

        val nowEpoch = timeProvider.currentTimeMillis()
        val localPlayerId = resolveLocalPlayerId(nowEpoch)

        when (
            savedGameRepository.saveGame(
                game = snapshotToSave,
                localPlayerId = localPlayerId,
                savedAtEpochMillis = nowEpoch,
            )
        ) {
            is DomainResult.Success -> {
                stopTickerLocked()
                _uiState.update { it.copy(isSaving = false, activeDialog = null) }
                _effects.emit(GameUiEffect.NavigateBack)
            }
            is DomainResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        activeDialog = null,
                        actionError = UiText.StringResource(R.string.game_error_save_failed),
                    )
                }
                resumeActiveClockIfEligibleLocked()
                syncTickerLocked()
            }
        }
    }

    private suspend fun onConfirmDiscardAndExitLocked() {
        cancelAiSearchLocked()
        stopTickerLocked()
        _uiState.update { it.copy(activeDialog = null) }
        _effects.emit(GameUiEffect.NavigateBack)
    }

    private fun onDismissDialogLocked() {
        if (_uiState.value.activeDialog == null) return
        _uiState.update { it.copy(activeDialog = null) }
        resumeActiveClockIfEligibleLocked()
        syncTickerLocked()
    }

    private fun onOpenMoveHistorySheetLocked() {
        cancelAiSearchLocked()
        pauseActiveClockForModalLocked()
        _uiState.update { it.copy(isMoveHistorySheetVisible = true) }
        syncTickerLocked()
    }

    private fun onCloseMoveHistorySheetLocked() {
        if (!_uiState.value.isMoveHistorySheetVisible) return
        _uiState.update { it.copy(isMoveHistorySheetVisible = false) }
        resumeActiveClockIfEligibleLocked()
        syncTickerLocked()
    }

    private fun onScreenPausedLocked() {
        isScreenPaused = true
        cancelAiSearchLocked()
        pauseActiveClockForModalLocked()
        syncTickerLocked()
    }

    private fun onScreenResumedLocked() {
        isScreenPaused = false
        resumeActiveClockIfEligibleLocked()
        syncTickerLocked()
    }

    private fun playSoundForMove(game: ChessGame) {
        if (!latestSettings.soundEnabled) return
        val effect = when {
            game.status.isTerminal -> ChessSoundEffect.GAME_END
            game.status == GameStatus.CHECK -> ChessSoundEffect.CHECK
            game.moveHistory.lastOrNull()?.isCapture == true -> ChessSoundEffect.CAPTURE
            else -> ChessSoundEffect.MOVE
        }
        soundPlayer.play(effect)
    }

    private suspend fun finalizeTerminalGameLocked(terminalGame: ChessGame) {
        cancelAiSearchLocked()
        stopTickerLocked()
        activeAnchorMonotonicMs = null
        currentGame = terminalGame
        selectedLegalMoves = emptyList()
        publishGameStateLocked(
            game = terminalGame,
            selectedSquare = null,
            showResultDialog = true,
        )

        if (!persistedCompletedGameIds.add(terminalGame.id)) {
            return
        }

        val pgn = PgnFormatter.format(terminalGame)
        val durationMillis = accumulatedPlayDurationMs.coerceAtLeast(0L)
        val localPlayerId = resolveLocalPlayerId(terminalGame.updatedAtEpochMillis)
        when (
            savedGameRepository.completeGame(
                game = terminalGame,
                localPlayerId = localPlayerId,
                pgn = pgn,
                durationMillis = durationMillis,
            )
        ) {
            is DomainResult.Success -> Unit
            is DomainResult.Failure -> {
                persistedCompletedGameIds.remove(terminalGame.id)
                _uiState.update {
                    it.copy(actionError = UiText.StringResource(R.string.game_error_save_failed))
                }
            }
        }
    }

    private suspend fun resolveLocalPlayerId(nowEpochMillis: Long): String? =
        when (val result = ensureLocalPlayerUseCase(timestampEpochMillis = nowEpochMillis)) {
            is DomainResult.Success -> result.value.id
            is DomainResult.Failure -> null
        }

    private fun pauseActiveClockForModalLocked() {
        val game = currentGame ?: return
        if (game.status.isTerminal) return
        flushClockElapsedWithoutTimeoutLocked()
        currentGame = currentGame?.pauseClock(
            elapsedMillis = 0L,
            timestampEpochMillis = timeProvider.currentTimeMillis(),
        )
        activeAnchorMonotonicMs = null
        currentGame?.let { publishGameStateLocked(it) }
    }

    private fun resumeActiveClockIfEligibleLocked() {
        val game = currentGame ?: return
        val state = _uiState.value
        if (game.status.isTerminal || state.isManuallyPaused || state.pendingPromotion != null ||
            state.activeDialog != null || state.isMoveHistorySheetVisible || isScreenPaused
        ) {
            return
        }
        val resumed = if (game.clock != null) {
            game.resumeClock(timeProvider.currentTimeMillis())
        } else {
            game
        }
        currentGame = resumed
        resetClockAnchorLocked(resumed)
        publishGameStateLocked(resumed)
        maybeScheduleAiTurnLocked()
    }

    private fun onRetryAiMoveLocked() {
        val game = currentGame ?: return
        if (game.mode != GameMode.VS_AI || game.status.isTerminal || game.activePlayer.isHuman) return
        _uiState.update { it.copy(aiSearchFailed = false, actionError = null) }
        maybeScheduleAiTurnLocked()
    }

    private fun maybeScheduleAiTurnLocked() {
        val game = currentGame ?: return
        val state = _uiState.value
        if (game.mode != GameMode.VS_AI ||
            game.status.isTerminal ||
            game.activePlayer.isHuman ||
            state.isManuallyPaused ||
            state.pendingPromotion != null ||
            state.activeDialog != null ||
            state.isMoveHistorySheetVisible ||
            isScreenPaused ||
            aiSearchJob?.isActive == true
        ) {
            return
        }

        val expectedGameId = game.id
        val expectedPly = game.plyCount
        val expectedColor = game.currentPosition.activeColor
        val generation = ++aiSearchGeneration

        _uiState.update { it.copy(isAiThinking = true, aiSearchFailed = false) }
        aiSearchJob = viewModelScope.launch {
            val result = findBestAiMoveUseCase(game)
            actionMutex.withLock {
                if (aiSearchGeneration != generation) {
                    return@withLock
                }
                aiSearchJob = null
                val activeGame = currentGame
                if (activeGame == null ||
                    activeGame.id != expectedGameId ||
                    activeGame.plyCount != expectedPly ||
                    activeGame.currentPosition.activeColor != expectedColor ||
                    activeGame.status.isTerminal ||
                    _uiState.value.isManuallyPaused ||
                    isScreenPaused
                ) {
                    _uiState.update { it.copy(isAiThinking = false) }
                    return@withLock
                }

                when (result) {
                    is DomainResult.Success -> applyAiMoveLocked(result.value.bestMoveUci)
                    is DomainResult.Failure -> _uiState.update {
                        it.copy(
                            isAiThinking = false,
                            aiSearchFailed = true,
                            actionError = UiText.StringResource(R.string.game_error_ai_failed),
                        )
                    }
                }
            }
        }
    }

    private suspend fun applyAiMoveLocked(bestMoveUci: String) {
        val timedOutGame = flushClockAndCheckTimeoutLocked()
        if (timedOutGame != null) {
            finalizeTerminalGameLocked(timedOutGame)
            return
        }
        val game = currentGame ?: return
        val nowEpoch = timeProvider.currentTimeMillis()
        when (
            val moveResult = makeMoveUseCase.byUci(
                game = game,
                uci = bestMoveUci,
                timestampEpochMillis = nowEpoch,
                elapsedMillis = 0L,
            )
        ) {
            is DomainResult.Success -> {
                val updated = moveResult.value
                currentGame = updated
                selectedLegalMoves = emptyList()
                resetClockAnchorLocked(updated)
                playSoundForMove(updated)
                if (updated.status.isTerminal) {
                    finalizeTerminalGameLocked(updated)
                } else {
                    publishGameStateLocked(
                        game = updated,
                        selectedSquare = null,
                        isAiThinking = false,
                        aiSearchFailed = false,
                    )
                    syncTickerLocked()
                }
            }
            is DomainResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isAiThinking = false,
                        aiSearchFailed = true,
                        actionError = UiText.StringResource(R.string.game_error_ai_failed),
                    )
                }
            }
        }
    }

    private fun cancelAiSearchLocked(notifyEngine: Boolean = true) {
        aiSearchGeneration++
        val activeJob = aiSearchJob
        aiSearchJob = null
        if (activeJob != null) {
            activeJob.cancel()
            if (notifyEngine) {
                viewModelScope.launch {
                    chessEngineGateway.stopSearch()
                }
            }
        }
        _uiState.update { it.copy(isAiThinking = false, aiSearchFailed = false) }
    }

    private fun resetClockAnchorLocked(game: ChessGame?) {
        activeAnchorMonotonicMs = if (game != null && !game.status.isTerminal && !_uiState.value.isManuallyPaused && !isScreenPaused) {
            timeProvider.elapsedRealtimeMillis()
        } else {
            null
        }
    }

    private fun flushClockElapsedWithoutTimeoutLocked() {
        val game = currentGame ?: return
        val anchor = activeAnchorMonotonicMs ?: return
        val now = timeProvider.elapsedRealtimeMillis()
        val elapsed = (now - anchor).coerceAtLeast(0L)
        accumulatedPlayDurationMs += elapsed
        activeAnchorMonotonicMs = now

        val clock = game.clock ?: return
        if (!clock.isRunning || game.status.isTerminal) return
        currentGame = game.copy(
            clock = clock.tick(elapsed),
            updatedAtEpochMillis = timeProvider.currentTimeMillis(),
        )
    }

    private fun flushClockAndCheckTimeoutLocked(): ChessGame? {
        val game = currentGame ?: return null
        val anchor = activeAnchorMonotonicMs ?: return null
        val now = timeProvider.elapsedRealtimeMillis()
        val elapsed = (now - anchor).coerceAtLeast(0L)
        accumulatedPlayDurationMs += elapsed
        activeAnchorMonotonicMs = now

        val clock = game.clock ?: return null
        if (!clock.isRunning || game.status.isTerminal) return null

        val ticked = clock.tick(elapsed)
        val activeColor = game.currentPosition.activeColor
        val updated = game.copy(
            clock = ticked,
            updatedAtEpochMillis = timeProvider.currentTimeMillis(),
        )
        currentGame = updated

        return if (ticked.isFlagged(activeColor)) {
            when (val timeout = timeoutGameUseCase(updated, activeColor, timeProvider.currentTimeMillis())) {
                is DomainResult.Success -> timeout.value
                is DomainResult.Failure -> null
            }
        } else {
            null
        }
    }

    private fun syncTickerLocked() {
        val game = currentGame
        val state = _uiState.value
        val shouldTick = game != null &&
            !game.status.isTerminal &&
            !state.isManuallyPaused &&
            state.pendingPromotion == null &&
            state.activeDialog == null &&
            !state.isMoveHistorySheetVisible &&
            !isScreenPaused &&
            activeAnchorMonotonicMs != null

        if (!shouldTick) {
            stopTickerLocked()
            return
        }

        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            clockTicker.ticks().collect {
                actionMutex.withLock {
                    onClockTickLocked()
                }
            }
        }
    }

    private suspend fun onClockTickLocked() {
        val game = currentGame ?: return
        val anchor = activeAnchorMonotonicMs ?: return
        if (game.status.isTerminal) {
            stopTickerLocked()
            return
        }
        val elapsed = (timeProvider.elapsedRealtimeMillis() - anchor).coerceAtLeast(0L)
        val liveDuration = accumulatedPlayDurationMs + elapsed
        val clock = game.clock
        if (clock == null || !clock.isRunning) {
            _uiState.update { it.copy(durationMillis = liveDuration) }
            return
        }

        val activeColor = game.currentPosition.activeColor
        val liveWhite = if (activeColor == PieceColor.WHITE) {
            (clock.whiteRemainingMillis - elapsed).coerceAtLeast(0L)
        } else {
            clock.whiteRemainingMillis
        }
        val liveBlack = if (activeColor == PieceColor.BLACK) {
            (clock.blackRemainingMillis - elapsed).coerceAtLeast(0L)
        } else {
            clock.blackRemainingMillis
        }

        val activeRemaining = if (activeColor == PieceColor.WHITE) liveWhite else liveBlack
        if (activeRemaining == 0L) {
            accumulatedPlayDurationMs = liveDuration
            activeAnchorMonotonicMs = timeProvider.elapsedRealtimeMillis()
            val flaggedGame = game.copy(
                clock = clock.tick(elapsed),
                updatedAtEpochMillis = timeProvider.currentTimeMillis(),
            )
            when (val timeout = timeoutGameUseCase(flaggedGame, activeColor, timeProvider.currentTimeMillis())) {
                is DomainResult.Success -> finalizeTerminalGameLocked(timeout.value)
                is DomainResult.Failure -> stopTickerLocked()
            }
            return
        }

        _uiState.update {
            it.copy(
                whiteRemainingMillis = liveWhite,
                blackRemainingMillis = liveBlack,
                durationMillis = liveDuration,
            )
        }
    }

    private fun stopTickerLocked() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun publishGameStateLocked(
        game: ChessGame,
        selectedSquare: Square? = _uiState.value.selectedSquare,
        selectedTimeControl: TimeControlOption = _uiState.value.selectedTimeControl,
        isBoardFlipped: Boolean = _uiState.value.isBoardFlipped,
        isManuallyPaused: Boolean = _uiState.value.isManuallyPaused,
        showResultDialog: Boolean = _uiState.value.showResultDialog,
        isAiThinking: Boolean = _uiState.value.isAiThinking,
        aiSearchFailed: Boolean = _uiState.value.aiSearchFailed,
    ) {
        val lastMove = game.moveHistory.lastOrNull()
        val checkSquare = if (game.status == GameStatus.CHECK || game.status == GameStatus.CHECKMATE) {
            game.currentPosition.board.findKing(game.currentPosition.activeColor)
        } else {
            null
        }
        val captures = if (selectedSquare != null) {
            selectedLegalMoves.asSequence().filter { it.isCapture }.map { it.to }.toSet()
        } else {
            emptySet()
        }
        val nonCaptures = if (selectedSquare != null) {
            selectedLegalMoves.asSequence().filterNot { it.isCapture }.map { it.to }.toSet()
        } else {
            emptySet()
        }

        _uiState.update { state ->
            state.copy(
                isLoading = false,
                loadError = null,
                gameId = game.id,
                mode = game.mode,
                board = game.currentPosition.board,
                activeColor = game.currentPosition.activeColor,
                whitePlayerCustomName = game.whitePlayer.name.takeUnless { it == DEFAULT_WHITE_PLAYER_NAME },
                blackPlayerCustomName = game.blackPlayer.name.takeUnless { it == DEFAULT_BLACK_PLAYER_NAME },
                status = game.status,
                result = game.result,
                drawAvailability = game.drawAvailability,
                selectedSquare = selectedSquare,
                legalDestinations = nonCaptures,
                captureDestinations = captures,
                lastMoveFrom = lastMove?.from,
                lastMoveTo = lastMove?.to,
                checkSquare = checkSquare,
                isBoardFlipped = isBoardFlipped,
                showCoordinates = latestSettings.coordinatesEnabled,
                showLegalHints = latestSettings.legalMoveHintsEnabled,
                boardTheme = latestSettings.boardTheme,
                pieceTheme = latestSettings.pieceTheme,
                isTimed = game.clock != null,
                whiteRemainingMillis = game.clock?.whiteRemainingMillis,
                blackRemainingMillis = game.clock?.blackRemainingMillis,
                isManuallyPaused = isManuallyPaused,
                canUndo = canUndoForMode(game),
                canRedo = canRedoForMode(game),
                canResign = !game.status.isTerminal,
                canAgreeDraw = !game.status.isTerminal && game.mode != GameMode.VS_AI,
                hasMovesPlayed = game.moveHistory.isNotEmpty(),
                plyCount = game.plyCount,
                durationMillis = accumulatedPlayDurationMs,
                moveHistoryRows = buildMoveHistoryRows(game),
                materialSummary = MaterialSummary.fromGame(game),
                showResultDialog = showResultDialog,
                selectedTimeControl = selectedTimeControl,
                aiDifficulty = activeAiDifficulty,
                humanColor = activeHumanColor,
                isAiThinking = isAiThinking,
                aiSearchFailed = aiSearchFailed,
            )
        }
    }

    private fun canUndoForMode(game: ChessGame): Boolean = when (game.mode) {
        GameMode.LOCAL_PRACTICE -> game.canUndo
        GameMode.LOCAL_MULTIPLAYER -> game.canUndo && !game.status.isTerminal
        GameMode.VS_AI -> {
            val humanColor = activeHumanColor ?: PieceColor.WHITE
            game.canUndo &&
                !game.status.isTerminal &&
                game.moveHistory.any { it.piece.color == humanColor }
        }
    }

    private fun canRedoForMode(game: ChessGame): Boolean = when (game.mode) {
        GameMode.VS_AI -> game.canRedo && !game.status.isTerminal && game.activePlayer.isHuman
        GameMode.LOCAL_MULTIPLAYER, GameMode.LOCAL_PRACTICE -> game.canRedo && !game.status.isTerminal
    }

    private fun estimateInitialDuration(game: ChessGame): Long {
        val clock = game.clock
        if (clock != null) {
            val spentWhite = (clock.baseTimeMillis - clock.whiteRemainingMillis).coerceAtLeast(0L)
            val spentBlack = (clock.baseTimeMillis - clock.blackRemainingMillis).coerceAtLeast(0L)
            return spentWhite + spentBlack
        }
        return (game.updatedAtEpochMillis - game.createdAtEpochMillis).coerceAtLeast(0L)
    }

    private fun buildMoveHistoryRows(game: ChessGame): List<MoveHistoryRowItem> {
        if (game.moveHistory.isEmpty()) return emptyList()
        val rows = mutableListOf<MoveHistoryRowItem>()
        var moveNumber = game.initialPosition.fullmoveNumber
        var color = game.initialPosition.activeColor
        var pendingWhiteSan: String? = null
        var pendingWhiteLatest = false

        game.moveHistory.forEachIndexed { index, move ->
            val san = move.notation?.san ?: move.uci
            val isLatest = index == game.moveHistory.lastIndex
            if (color == PieceColor.WHITE) {
                pendingWhiteSan = san
                pendingWhiteLatest = isLatest
                if (isLatest) {
                    rows.add(
                        MoveHistoryRowItem(
                            moveNumber = moveNumber,
                            whiteSan = pendingWhiteSan,
                            blackSan = null,
                            isWhiteLatest = pendingWhiteLatest,
                            isBlackLatest = false,
                        ),
                    )
                }
            } else {
                rows.add(
                    MoveHistoryRowItem(
                        moveNumber = moveNumber,
                        whiteSan = pendingWhiteSan,
                        blackSan = san,
                        isWhiteLatest = pendingWhiteLatest,
                        isBlackLatest = isLatest,
                    ),
                )
                pendingWhiteSan = null
                pendingWhiteLatest = false
                moveNumber++
            }
            color = color.opposite()
        }
        return rows
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
        aiSearchGeneration++
        val wasSearching = aiSearchJob?.isActive == true
        aiSearchJob?.cancel()
        aiSearchJob = null
        if (wasSearching) {
            CoroutineScope(NonCancellable + Dispatchers.IO).launch {
                chessEngineGateway.stopSearch()
            }
        }
    }

    companion object {
        const val DEFAULT_WHITE_PLAYER_ID = "local_white"
        const val DEFAULT_BLACK_PLAYER_ID = "local_black"
        const val DEFAULT_WHITE_PLAYER_NAME = "White"
        const val DEFAULT_BLACK_PLAYER_NAME = "Black"
    }
}
