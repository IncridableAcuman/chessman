package com.chessman.presentation.game

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.chessman.R
import com.chessman.core.common.UiText
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.DrawAvailability
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.MaterialSummary
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.model.PieceType
import com.chessman.domain.model.Square
import com.chessman.presentation.game.components.MoveHistoryRowItem

enum class TimeControlOption(
    val minutes: Int?,
    val incrementSeconds: Int = 0,
    @param:StringRes val labelResId: Int,
) {
    UNLIMITED(minutes = null, incrementSeconds = 0, labelResId = R.string.time_control_unlimited),
    FIVE_MINUTES(minutes = 5, incrementSeconds = 0, labelResId = R.string.time_control_5_min),
    TEN_MINUTES(minutes = 10, incrementSeconds = 0, labelResId = R.string.time_control_10_min),
    FIFTEEN_MINUTES(minutes = 15, incrementSeconds = 0, labelResId = R.string.time_control_15_min);

    companion object {
        fun fromMinutes(minutes: Int?): TimeControlOption = when (minutes) {
            null -> UNLIMITED
            5 -> FIVE_MINUTES
            10 -> TEN_MINUTES
            15 -> FIFTEEN_MINUTES
            else -> UNLIMITED
        }
    }
}

@Immutable
data class GameLaunchRequest(
    val mode: GameMode = GameMode.LOCAL_MULTIPLAYER,
    val savedGameId: String? = null,
    val timeMinutes: Int? = null,
    val incrementSeconds: Int = 0,
    val aiDifficulty: ChessDifficulty? = null,
    val humanColor: PieceColor? = null,
)

@Immutable
data class PendingPromotion(
    val from: Square,
    val to: Square,
    val color: PieceColor,
    val options: List<PieceType> = PieceType.PROMOTION_TARGETS,
)

enum class GameDialogType {
    RESIGN,
    AGREE_DRAW,
    RESTART,
    EXIT,
}

@Immutable
data class GameUiState(
    val isLoading: Boolean = true,
    val loadError: UiText? = null,
    val actionError: UiText? = null,
    val gameId: String? = null,
    val mode: GameMode = GameMode.LOCAL_MULTIPLAYER,
    val board: ChessBoard = ChessBoard.initial(),
    val activeColor: PieceColor = PieceColor.WHITE,
    val whitePlayerCustomName: String? = null,
    val blackPlayerCustomName: String? = null,
    val status: GameStatus = GameStatus.ACTIVE,
    val result: ChessGameResult = ChessGameResult.Ongoing,
    val drawAvailability: DrawAvailability = DrawAvailability(),
    val selectedSquare: Square? = null,
    val legalDestinations: Set<Square> = emptySet(),
    val captureDestinations: Set<Square> = emptySet(),
    val lastMoveFrom: Square? = null,
    val lastMoveTo: Square? = null,
    val checkSquare: Square? = null,
    val isBoardFlipped: Boolean = false,
    val showCoordinates: Boolean = true,
    val showLegalHints: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.CLASSIC,
    val pieceTheme: PieceTheme = PieceTheme.STAUNTON,
    val isTimed: Boolean = false,
    val whiteRemainingMillis: Long? = null,
    val blackRemainingMillis: Long? = null,
    val isManuallyPaused: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val canResign: Boolean = false,
    val canAgreeDraw: Boolean = false,
    val hasMovesPlayed: Boolean = false,
    val plyCount: Int = 0,
    val durationMillis: Long = 0L,
    val moveHistoryRows: List<MoveHistoryRowItem> = emptyList(),
    val materialSummary: MaterialSummary = MaterialSummary(),
    val pendingPromotion: PendingPromotion? = null,
    val activeDialog: GameDialogType? = null,
    val isMoveHistorySheetVisible: Boolean = false,
    val showResultDialog: Boolean = false,
    val selectedTimeControl: TimeControlOption = TimeControlOption.UNLIMITED,
    val isSaving: Boolean = false,
    val aiDifficulty: ChessDifficulty? = null,
    val humanColor: PieceColor? = null,
    val isAiThinking: Boolean = false,
    val aiSearchFailed: Boolean = false,
) {
    val isTerminal: Boolean get() = status.isTerminal

    val isHumanTurn: Boolean
        get() = mode != GameMode.VS_AI || activeColor == (humanColor ?: PieceColor.WHITE)

    val isBoardInputEnabled: Boolean
        get() = !isLoading &&
            loadError == null &&
            !isTerminal &&
            pendingPromotion == null &&
            !isManuallyPaused &&
            activeDialog == null &&
            !isAiThinking &&
            isHumanTurn
}

sealed interface GameUiEvent {
    data class SquareTapped(val square: Square) : GameUiEvent
    data class PromotionSelected(val pieceType: PieceType) : GameUiEvent
    data object PromotionDismissed : GameUiEvent
    data object UndoClicked : GameUiEvent
    data object RedoClicked : GameUiEvent
    data object FlipBoardClicked : GameUiEvent
    data object TogglePauseClicked : GameUiEvent
    data object ClaimThreefoldDrawClicked : GameUiEvent
    data object ClaimFiftyMoveDrawClicked : GameUiEvent
    data object RequestResignDialog : GameUiEvent
    data object ConfirmResign : GameUiEvent
    data object RequestAgreeDrawDialog : GameUiEvent
    data object ConfirmAgreeDraw : GameUiEvent
    data object RequestRestartDialog : GameUiEvent
    data class ConfirmRestart(val timeControl: TimeControlOption) : GameUiEvent
    data object RequestExit : GameUiEvent
    data object ConfirmSaveAndExit : GameUiEvent
    data object ConfirmDiscardAndExit : GameUiEvent
    data object DismissDialog : GameUiEvent
    data object OpenMoveHistorySheet : GameUiEvent
    data object CloseMoveHistorySheet : GameUiEvent
    data object DismissResultDialog : GameUiEvent
    data object StartNewGameFromResult : GameUiEvent
    data object ReturnHomeFromResult : GameUiEvent
    data object DismissActionError : GameUiEvent
    data object RetryAiMove : GameUiEvent
    data object RetryLoad : GameUiEvent
    data object ScreenPaused : GameUiEvent
    data object ScreenResumed : GameUiEvent
}

sealed interface GameUiEffect {
    data object NavigateBack : GameUiEffect
}
