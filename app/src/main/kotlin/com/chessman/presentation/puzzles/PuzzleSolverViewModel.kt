package com.chessman.presentation.puzzles

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.core.common.TimeProvider
import com.chessman.data.puzzle.PuzzleCatalog
import com.chessman.data.puzzle.PuzzleSessionProgress
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.ChessMove
import com.chessman.domain.model.ChessPosition
import com.chessman.domain.model.ChessPuzzle
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.model.Square
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.domain.repository.PlayerStatisticsRepository
import com.chessman.domain.rules.ChessRulesEngine
import com.chessman.domain.rules.FenCodec
import com.chessman.domain.usecase.EnsureLocalPlayerUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class PuzzleHint(
    val fromAlgebraic: String,
    val toAlgebraic: String,
)

@Immutable
data class PuzzleSolverUiState(
    val puzzle: ChessPuzzle? = null,
    val board: ChessBoard = ChessBoard.initial(),
    val activeColor: PieceColor = PieceColor.WHITE,
    val selectedSquare: Square? = null,
    val legalDestinations: Set<Square> = emptySet(),
    val captureDestinations: Set<Square> = emptySet(),
    val lastMoveFrom: Square? = null,
    val lastMoveTo: Square? = null,
    val checkSquare: Square? = null,
    val showCoordinates: Boolean = true,
    val showLegalHints: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.CLASSIC,
    val pieceTheme: PieceTheme = PieceTheme.STAUNTON,
    val hint: PuzzleHint? = null,
    val isSolved: Boolean = false,
    val wrongMove: Boolean = false,
    val isOpponentThinking: Boolean = false,
    val notFound: Boolean = false,
)

@HiltViewModel
class PuzzleSolverViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    puzzleCatalog: PuzzleCatalog,
    private val puzzleSessionProgress: PuzzleSessionProgress,
    private val playerStatisticsRepository: PlayerStatisticsRepository,
    private val ensureLocalPlayer: EnsureLocalPlayerUseCase,
    appSettingsRepository: AppSettingsRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val puzzleId: String? = savedStateHandle[PUZZLE_ID_ARG]
    private val puzzle: ChessPuzzle? = puzzleId?.let(puzzleCatalog::findById)

    private var initialPosition: ChessPosition? = null
    private var currentPosition: ChessPosition? = null
    private var solutionIndex: Int = 0
    private var humanColor: PieceColor = PieceColor.WHITE
    private var wrongMoveJob: Job? = null
    private var replyJob: Job? = null

    private val _uiState = MutableStateFlow(PuzzleSolverUiState())
    val uiState: StateFlow<PuzzleSolverUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            appSettingsRepository.settings.collect { settings ->
                applySettings(settings)
            }
        }
        viewModelScope.launch {
            ensureLocalPlayer(timestampEpochMillis = timeProvider.currentTimeMillis())
        }
        loadPuzzle()
    }

    private fun loadPuzzle() {
        val resolved = puzzle
        val parsed = resolved?.let { FenCodec.parse(it.initialFen) }
        if (resolved == null || parsed !is DomainResult.Success) {
            _uiState.update { it.copy(notFound = true) }
            return
        }
        initialPosition = parsed.value
        humanColor = parsed.value.activeColor
        currentPosition = parsed.value
        solutionIndex = 0
        _uiState.update {
            it.copy(puzzle = resolved, isSolved = false, notFound = false)
        }
        publishPosition(parsed.value, lastMove = null)
    }

    fun onSquareTapped(square: Square) {
        val position = currentPosition ?: return
        val state = _uiState.value
        if (state.isSolved || state.isOpponentThinking || state.notFound) return
        if (position.activeColor != humanColor) return

        val selected = state.selectedSquare
        if (selected == null) {
            selectSquare(square)
            return
        }
        if (selected == square) {
            clearSelection()
            return
        }
        val move = legalMovesFrom(position, selected).firstOrNull { it.to == square }
        if (move == null) {
            if (position.board[square]?.color == humanColor) {
                selectSquare(square)
            } else {
                clearSelection()
            }
            return
        }
        tryMove(move)
    }

    fun requestHint() {
        val position = currentPosition ?: return
        val expected = puzzle?.solutionUciMoves?.getOrNull(solutionIndex) ?: return
        val move = ChessRulesEngine.findLegalMoveByUci(position, expected) ?: return
        _uiState.update {
            it.copy(
                hint = PuzzleHint(
                    fromAlgebraic = move.from.algebraic,
                    toAlgebraic = move.to.algebraic,
                ),
            )
        }
    }

    fun restart() {
        val initial = initialPosition ?: return
        wrongMoveJob?.cancel()
        replyJob?.cancel()
        solutionIndex = 0
        currentPosition = initial
        _uiState.update {
            it.copy(
                isSolved = false,
                wrongMove = false,
                isOpponentThinking = false,
                hint = null,
            )
        }
        publishPosition(initial, lastMove = null)
    }

    private fun applySettings(settings: AppSettings) {
        _uiState.update {
            it.copy(
                showCoordinates = settings.coordinatesEnabled,
                showLegalHints = settings.legalMoveHintsEnabled,
                boardTheme = settings.boardTheme,
                pieceTheme = settings.pieceTheme,
            )
        }
    }

    private fun selectSquare(square: Square) {
        val position = currentPosition ?: return
        if (position.board[square]?.color != humanColor) {
            clearSelection()
            return
        }
        val moves = legalMovesFrom(position, square)
        if (moves.isEmpty()) {
            clearSelection()
            return
        }
        _uiState.update {
            it.copy(
                selectedSquare = square,
                legalDestinations = moves.filterNot { move -> move.isCapture }
                    .map { move -> move.to }
                    .toSet(),
                captureDestinations = moves.filter { move -> move.isCapture }
                    .map { move -> move.to }
                    .toSet(),
                hint = null,
            )
        }
    }

    private fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedSquare = null,
                legalDestinations = emptySet(),
                captureDestinations = emptySet(),
            )
        }
    }

    private fun tryMove(move: ChessMove) {
        val expected = puzzle?.solutionUciMoves?.getOrNull(solutionIndex)
        if (expected == null || move.uci != expected) {
            onWrongMove()
            return
        }
        applyMove(move, isAutomatic = false)
    }

    private fun onWrongMove() {
        wrongMoveJob?.cancel()
        _uiState.update {
            it.copy(
                wrongMove = true,
                selectedSquare = null,
                legalDestinations = emptySet(),
                captureDestinations = emptySet(),
            )
        }
        wrongMoveJob = viewModelScope.launch {
            playerStatisticsRepository.updateProgression(
                puzzlesSolvedDelta = 0,
                puzzleSolvedCorrectly = false,
                updatedAtEpochMillis = timeProvider.currentTimeMillis(),
            )
            delay(WRONG_MOVE_MESSAGE_MILLIS)
            _uiState.update { it.copy(wrongMove = false) }
        }
    }

    private fun applyMove(move: ChessMove, isAutomatic: Boolean) {
        val position = currentPosition ?: return
        val applied = ChessRulesEngine.applyLegalMove(position, move)
        if (applied !is DomainResult.Success) {
            if (!isAutomatic) onWrongMove()
            return
        }
        currentPosition = applied.value
        solutionIndex += 1
        publishPosition(applied.value, lastMove = move)

        if (solutionIndex >= (puzzle?.solutionUciMoves?.size ?: 0)) {
            onPuzzleSolved()
            return
        }
        if (applied.value.activeColor != humanColor) {
            scheduleOpponentReply()
        }
    }

    private fun scheduleOpponentReply() {
        val nextUci = puzzle?.solutionUciMoves?.getOrNull(solutionIndex) ?: return
        _uiState.update { it.copy(isOpponentThinking = true) }
        replyJob?.cancel()
        replyJob = viewModelScope.launch {
            delay(OPPONENT_REPLY_DELAY_MILLIS)
            val position = currentPosition
            val opponentMove = position?.let { ChessRulesEngine.findLegalMoveByUci(it, nextUci) }
            if (opponentMove == null) {
                _uiState.update { it.copy(isOpponentThinking = false) }
                return@launch
            }
            _uiState.update { it.copy(isOpponentThinking = false) }
            applyMove(opponentMove, isAutomatic = true)
        }
    }

    private fun onPuzzleSolved() {
        if (_uiState.value.isSolved) return
        val activePuzzle = puzzle
        val alreadySolvedInSession = activePuzzle != null && activePuzzle.id in puzzleSessionProgress.solved.value
        activePuzzle?.let { puzzleSessionProgress.markSolved(it.id) }
        _uiState.update { it.copy(isSolved = true, hint = null, wrongMove = false) }
        if (!alreadySolvedInSession) {
            viewModelScope.launch {
                playerStatisticsRepository.updateProgression(
                    puzzlesSolvedDelta = 1,
                    puzzleSolvedCorrectly = true,
                    updatedAtEpochMillis = timeProvider.currentTimeMillis(),
                )
            }
        }
    }

    private fun publishPosition(position: ChessPosition, lastMove: ChessMove?) {
        val checkSquare = if (ChessRulesEngine.isInCheck(position)) {
            position.board.findKing(position.activeColor)
        } else {
            null
        }
        _uiState.update {
            it.copy(
                board = position.board,
                activeColor = position.activeColor,
                selectedSquare = null,
                legalDestinations = emptySet(),
                captureDestinations = emptySet(),
                checkSquare = checkSquare,
                lastMoveFrom = lastMove?.from,
                lastMoveTo = lastMove?.to,
            )
        }
    }

    private fun legalMovesFrom(position: ChessPosition, from: Square): List<ChessMove> =
        ChessRulesEngine.generateLegalMovesFrom(position, from)

    companion object {
        const val PUZZLE_ID_ARG: String = "puzzleId"
        private const val OPPONENT_REPLY_DELAY_MILLIS: Long = 450L
        private const val WRONG_MOVE_MESSAGE_MILLIS: Long = 1_600L
    }
}
