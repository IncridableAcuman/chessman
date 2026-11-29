package com.chessman.presentation.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanErrorState
import com.chessman.core.designsystem.component.ChessmanLoadingIndicator
import com.chessman.core.designsystem.component.ChessmanOutlinedButton
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.GameStatus
import com.chessman.domain.model.PieceColor
import com.chessman.presentation.ai.titleRes
import com.chessman.presentation.game.board.InteractiveBoardState
import com.chessman.presentation.game.board.InteractiveChessBoard
import com.chessman.presentation.game.components.AgreeDrawConfirmationDialog
import com.chessman.presentation.game.components.ExitGameConfirmationDialog
import com.chessman.presentation.game.components.GameResultDialog
import com.chessman.presentation.game.components.MoveHistoryPanel
import com.chessman.presentation.game.components.MoveHistorySheet
import com.chessman.presentation.game.components.MoveHistoryStrip
import com.chessman.presentation.game.components.PlayerInfoBar
import com.chessman.presentation.game.components.PromotionDialog
import com.chessman.presentation.game.components.ResignConfirmationDialog
import com.chessman.presentation.game.components.RestartGameDialog

@Composable
fun GameRoute(
    launchRequest: GameLaunchRequest,
    onNavigateBack: () -> Unit,
    viewModel: GameViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(launchRequest) {
        viewModel.startOrRestore(launchRequest)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                GameUiEffect.NavigateBack -> onNavigateBack()
            }
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onEvent(GameUiEvent.ScreenPaused)
                Lifecycle.Event.ON_RESUME -> viewModel.onEvent(GameUiEvent.ScreenResumed)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = true) {
        viewModel.onEvent(GameUiEvent.RequestExit)
    }

    GameScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
    )
}

@Composable
fun GameScreen(
    uiState: GameUiState,
    onEvent: (GameUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            GameTopBar(
                uiState = uiState,
                onEvent = onEvent,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            when {
                uiState.isLoading -> {
                    ChessmanLoadingIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        message = stringResource(R.string.splash_loading),
                    )
                }
                uiState.loadError != null -> {
                    ChessmanErrorState(
                        title = stringResource(R.string.game_error_load_failed),
                        message = uiState.loadError.asString(),
                        onRetry = { onEvent(GameUiEvent.RetryLoad) },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                else -> {
                    GameContentLayout(
                        uiState = uiState,
                        onEvent = onEvent,
                    )
                }
            }
        }
    }

    GameDialogs(uiState = uiState, onEvent = onEvent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GameTopBar(
    uiState: GameUiState,
    onEvent: (GameUiEvent) -> Unit,
) {
    val colors = ChessmanTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    val modeLabel = when (uiState.mode) {
        GameMode.LOCAL_MULTIPLAYER -> stringResource(R.string.game_mode_local_two_player)
        GameMode.LOCAL_PRACTICE -> stringResource(R.string.game_mode_local_practice)
        GameMode.VS_AI -> stringResource(R.string.game_mode_vs_ai)
    }
    val statusLabel = statusLabelFor(uiState)
    val statusColor = when {
        uiState.status == GameStatus.CHECK || uiState.status == GameStatus.CHECKMATE -> colors.error
        uiState.isManuallyPaused -> colors.secondary
        uiState.isTerminal -> colors.primary
        else -> colors.textSecondary
    }

    TopAppBar(
        title = {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("game_status_label"),
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = { onEvent(GameUiEvent.RequestExit) }) {
                Icon(
                    imageVector = ChessmanIcons.Back,
                    contentDescription = stringResource(R.string.cd_navigate_back),
                    tint = colors.textPrimary,
                )
            }
        },
        actions = {
            if (uiState.isTimed && !uiState.isTerminal) {
                IconButton(
                    onClick = { onEvent(GameUiEvent.TogglePauseClicked) },
                    modifier = Modifier.testTag("game_pause_button"),
                ) {
                    Icon(
                        imageVector = if (uiState.isManuallyPaused) ChessmanIcons.Play else ChessmanIcons.Pause,
                        contentDescription = stringResource(
                            if (uiState.isManuallyPaused) R.string.game_action_resume else R.string.game_action_pause,
                        ),
                        tint = colors.primary,
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("game_more_button"),
                ) {
                    Icon(
                        imageVector = ChessmanIcons.More,
                        contentDescription = stringResource(R.string.game_action_more),
                        tint = colors.textPrimary,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.game_action_move_history)) },
                        leadingIcon = { Icon(ChessmanIcons.History, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEvent(GameUiEvent.OpenMoveHistorySheet)
                        },
                    )
                    if (uiState.canResign) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.game_action_resign)) },
                            leadingIcon = { Icon(ChessmanIcons.Resign, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEvent(GameUiEvent.RequestResignDialog)
                            },
                        )
                    }
                    if (uiState.canAgreeDraw) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.game_action_agree_draw)) },
                            leadingIcon = { Icon(ChessmanIcons.DrawAgreement, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEvent(GameUiEvent.RequestAgreeDrawDialog)
                            },
                        )
                    }
                    if (!uiState.isTerminal) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.game_action_save_exit)) },
                            leadingIcon = { Icon(ChessmanIcons.Save, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEvent(GameUiEvent.ConfirmSaveAndExit)
                            },
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colors.background,
            titleContentColor = colors.textPrimary,
        ),
    )
}

@Composable
private fun GameContentLayout(
    uiState: GameUiState,
    onEvent: (GameUiEvent) -> Unit,
) {
    val spacing = ChessmanTheme.spacing
    val boardState = remember(uiState) {
        InteractiveBoardState(
            board = uiState.board,
            selectedSquare = uiState.selectedSquare,
            legalDestinations = uiState.legalDestinations,
            captureDestinations = uiState.captureDestinations,
            lastMoveFrom = uiState.lastMoveFrom,
            lastMoveTo = uiState.lastMoveTo,
            checkSquare = uiState.checkSquare,
            isFlipped = uiState.isBoardFlipped,
            showCoordinates = uiState.showCoordinates,
            showLegalHints = uiState.showLegalHints,
            boardTheme = uiState.boardTheme,
            pieceTheme = uiState.pieceTheme,
            isInteractive = uiState.isBoardInputEnabled,
        )
    }

    val whiteLabel = when {
        uiState.mode == GameMode.VS_AI && uiState.humanColor == PieceColor.BLACK && uiState.aiDifficulty != null ->
            stringResource(R.string.game_ai_player_name, stringResource(uiState.aiDifficulty.titleRes()))
        else -> uiState.whitePlayerCustomName ?: stringResource(R.string.player_white)
    }
    val blackLabel = when {
        uiState.mode == GameMode.VS_AI && uiState.humanColor != PieceColor.BLACK && uiState.aiDifficulty != null ->
            stringResource(R.string.game_ai_player_name, stringResource(uiState.aiDifficulty.titleRes()))
        else -> uiState.blackPlayerCustomName ?: stringResource(R.string.player_black)
    }

    val topColor = if (uiState.isBoardFlipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = if (uiState.isBoardFlipped) PieceColor.BLACK else PieceColor.WHITE

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = spacing.md, vertical = spacing.xs),
    ) {
        val isWideLandscape = maxWidth >= 700.dp && maxWidth > maxHeight

        if (isWideLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    InteractiveChessBoard(
                        state = boardState,
                        onSquareClick = { onEvent(GameUiEvent.SquareTapped(it)) },
                        modifier = Modifier.widthIn(max = 520.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    PlayerBarForColor(
                        color = topColor,
                        whiteLabel = whiteLabel,
                        blackLabel = blackLabel,
                        uiState = uiState,
                    )
                    ContextualGameBanners(uiState = uiState, onEvent = onEvent)
                    MoveHistoryPanel(
                        rows = uiState.moveHistoryRows,
                        modifier = Modifier.weight(1f),
                    )
                    PlayerBarForColor(
                        color = bottomColor,
                        whiteLabel = whiteLabel,
                        blackLabel = blackLabel,
                        uiState = uiState,
                    )
                    GameControlsBar(uiState = uiState, onEvent = onEvent)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                PlayerBarForColor(
                    color = topColor,
                    whiteLabel = whiteLabel,
                    blackLabel = blackLabel,
                    uiState = uiState,
                    modifier = Modifier.widthIn(max = 520.dp),
                )

                InteractiveChessBoard(
                    state = boardState,
                    onSquareClick = { onEvent(GameUiEvent.SquareTapped(it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                )

                PlayerBarForColor(
                    color = bottomColor,
                    whiteLabel = whiteLabel,
                    blackLabel = blackLabel,
                    uiState = uiState,
                    modifier = Modifier.widthIn(max = 520.dp),
                )

                ContextualGameBanners(
                    uiState = uiState,
                    onEvent = onEvent,
                    modifier = Modifier.widthIn(max = 520.dp),
                )

                MoveHistoryStrip(
                    rows = uiState.moveHistoryRows,
                    onExpandHistory = { onEvent(GameUiEvent.OpenMoveHistorySheet) },
                    modifier = Modifier.widthIn(max = 520.dp),
                )

                Spacer(modifier = Modifier.weight(1f, fill = false))

                GameControlsBar(
                    uiState = uiState,
                    onEvent = onEvent,
                    modifier = Modifier.widthIn(max = 520.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayerBarForColor(
    color: PieceColor,
    whiteLabel: String,
    blackLabel: String,
    uiState: GameUiState,
    modifier: Modifier = Modifier,
) {
    val isWhite = color == PieceColor.WHITE
    val isAiSide = uiState.mode == GameMode.VS_AI && color != (uiState.humanColor ?: PieceColor.WHITE)
    PlayerInfoBar(
        playerName = if (isWhite) whiteLabel else blackLabel,
        color = color,
        isActiveTurn = !uiState.isTerminal && uiState.activeColor == color,
        isPaused = uiState.isManuallyPaused || uiState.pendingPromotion != null || uiState.activeDialog != null,
        isThinking = isAiSide && uiState.isAiThinking && !uiState.isTerminal && !uiState.isManuallyPaused,
        remainingMillis = if (isWhite) uiState.whiteRemainingMillis else uiState.blackRemainingMillis,
        capturedPieces = if (isWhite) {
            uiState.materialSummary.capturedByWhite
        } else {
            uiState.materialSummary.capturedByBlack
        },
        materialAdvantage = if (isWhite) {
            uiState.materialSummary.whiteAdvantage
        } else {
            uiState.materialSummary.blackAdvantage
        },
        modifier = modifier,
    )
}

@Composable
private fun ContextualGameBanners(
    uiState: GameUiState,
    onEvent: (GameUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (uiState.actionError != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.error.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, colors.error.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = uiState.actionError.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onEvent(GameUiEvent.DismissActionError) }) {
                        Text(
                            text = stringResource(R.string.game_error_dismiss),
                            color = colors.error,
                        )
                    }
                }
            }
        }

        if (uiState.aiSearchFailed && !uiState.isTerminal && uiState.mode == GameMode.VS_AI) {
            ChessmanOutlinedButton(
                text = stringResource(R.string.game_ai_retry_move),
                onClick = { onEvent(GameUiEvent.RetryAiMove) },
                leadingIcon = ChessmanIcons.Refresh,
                modifier = Modifier.testTag("retry_ai_move_button"),
            )
        }

        if (uiState.isManuallyPaused && !uiState.isTerminal) {
            ChessmanOutlinedButton(
                text = stringResource(R.string.game_action_resume),
                onClick = { onEvent(GameUiEvent.TogglePauseClicked) },
                leadingIcon = ChessmanIcons.Play,
            )
        }

        if (!uiState.isTerminal && uiState.drawAvailability.canClaimThreefoldRepetition) {
            ChessmanOutlinedButton(
                text = stringResource(R.string.game_claim_draw_threefold),
                onClick = { onEvent(GameUiEvent.ClaimThreefoldDrawClicked) },
                leadingIcon = ChessmanIcons.DrawAgreement,
                modifier = Modifier.testTag("claim_threefold_button"),
            )
        }

        if (!uiState.isTerminal && uiState.drawAvailability.canClaimFiftyMoveRule) {
            ChessmanOutlinedButton(
                text = stringResource(R.string.game_claim_draw_fifty_move),
                onClick = { onEvent(GameUiEvent.ClaimFiftyMoveDrawClicked) },
                leadingIcon = ChessmanIcons.DrawAgreement,
                modifier = Modifier.testTag("claim_fifty_move_button"),
            )
        }
    }
}

@Composable
private fun GameControlsBar(
    uiState: GameUiState,
    onEvent: (GameUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        shape = ChessmanTheme.shapes.card,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ControlActionButton(
                icon = ChessmanIcons.Undo,
                label = stringResource(R.string.game_action_undo),
                enabled = uiState.canUndo,
                onClick = { onEvent(GameUiEvent.UndoClicked) },
                tag = "control_undo",
                modifier = Modifier.weight(1f),
            )
            ControlActionButton(
                icon = ChessmanIcons.Redo,
                label = stringResource(R.string.game_action_redo),
                enabled = uiState.canRedo,
                onClick = { onEvent(GameUiEvent.RedoClicked) },
                tag = "control_redo",
                modifier = Modifier.weight(1f),
            )
            ControlActionButton(
                icon = ChessmanIcons.FlipBoard,
                label = stringResource(R.string.game_action_flip),
                enabled = true,
                onClick = { onEvent(GameUiEvent.FlipBoardClicked) },
                tag = "control_flip",
                modifier = Modifier.weight(1f),
            )
            ControlActionButton(
                icon = ChessmanIcons.Restart,
                label = stringResource(R.string.game_action_restart),
                enabled = true,
                onClick = { onEvent(GameUiEvent.RequestRestartDialog) },
                tag = "control_restart",
                modifier = Modifier.weight(1f),
            )
            ControlActionButton(
                icon = ChessmanIcons.Save,
                label = stringResource(R.string.game_action_save_exit),
                enabled = !uiState.isTerminal && !uiState.isSaving,
                onClick = { onEvent(GameUiEvent.ConfirmSaveAndExit) },
                tag = "control_save_exit",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ControlActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    Column(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(PaddingValues(horizontal = 2.dp, vertical = 6.dp))
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) colors.textPrimary else colors.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GameDialogs(
    uiState: GameUiState,
    onEvent: (GameUiEvent) -> Unit,
) {
    val pendingPromotion = uiState.pendingPromotion
    if (pendingPromotion != null) {
        PromotionDialog(
            color = pendingPromotion.color,
            options = pendingPromotion.options,
            onSelectPiece = { onEvent(GameUiEvent.PromotionSelected(it)) },
            onDismiss = { onEvent(GameUiEvent.PromotionDismissed) },
        )
    }

    if (uiState.isMoveHistorySheetVisible) {
        MoveHistorySheet(
            rows = uiState.moveHistoryRows,
            onDismiss = { onEvent(GameUiEvent.CloseMoveHistorySheet) },
        )
    }

    when (uiState.activeDialog) {
        GameDialogType.RESIGN -> {
            val resignColor = if (uiState.mode == GameMode.VS_AI) {
                uiState.humanColor ?: PieceColor.WHITE
            } else {
                uiState.activeColor
            }
            val resigningName = if (resignColor == PieceColor.WHITE) {
                uiState.whitePlayerCustomName ?: stringResource(R.string.player_white)
            } else {
                uiState.blackPlayerCustomName ?: stringResource(R.string.player_black)
            }
            ResignConfirmationDialog(
                playerName = resigningName,
                onConfirm = { onEvent(GameUiEvent.ConfirmResign) },
                onDismiss = { onEvent(GameUiEvent.DismissDialog) },
            )
        }
        GameDialogType.AGREE_DRAW -> {
            AgreeDrawConfirmationDialog(
                onConfirm = { onEvent(GameUiEvent.ConfirmAgreeDraw) },
                onDismiss = { onEvent(GameUiEvent.DismissDialog) },
            )
        }
        GameDialogType.RESTART -> {
            RestartGameDialog(
                initialTimeControl = uiState.selectedTimeControl,
                onConfirmRestart = { onEvent(GameUiEvent.ConfirmRestart(it)) },
                onDismiss = { onEvent(GameUiEvent.DismissDialog) },
            )
        }
        GameDialogType.EXIT -> {
            ExitGameConfirmationDialog(
                onSaveAndExit = { onEvent(GameUiEvent.ConfirmSaveAndExit) },
                onDiscardAndExit = { onEvent(GameUiEvent.ConfirmDiscardAndExit) },
                onDismiss = { onEvent(GameUiEvent.DismissDialog) },
            )
        }
        null -> Unit
    }

    if (uiState.showResultDialog && uiState.isTerminal) {
        GameResultDialog(
            result = uiState.result,
            moveCount = uiState.plyCount,
            durationMillis = uiState.durationMillis,
            onNewGame = { onEvent(GameUiEvent.StartNewGameFromResult) },
            onReturnHome = { onEvent(GameUiEvent.ReturnHomeFromResult) },
            onReviewBoard = { onEvent(GameUiEvent.DismissResultDialog) },
        )
    }
}

@Composable
private fun statusLabelFor(uiState: GameUiState): String = when {
    uiState.isManuallyPaused && !uiState.isTerminal -> stringResource(R.string.game_status_paused)
    uiState.isAiThinking && !uiState.isTerminal -> stringResource(R.string.game_ai_thinking)
    uiState.status == GameStatus.ACTIVE -> stringResource(
        if (uiState.activeColor == PieceColor.WHITE) R.string.game_turn_white else R.string.game_turn_black,
    )
    uiState.status == GameStatus.CHECK -> stringResource(R.string.game_status_check)
    uiState.status == GameStatus.CHECKMATE -> stringResource(R.string.game_status_checkmate)
    uiState.status == GameStatus.STALEMATE -> stringResource(R.string.game_status_stalemate)
    uiState.status == GameStatus.RESIGNED -> stringResource(R.string.game_status_resigned)
    uiState.status == GameStatus.TIMEOUT -> stringResource(R.string.game_status_timeout)
    else -> stringResource(R.string.game_status_draw)
}
