package com.chessman.presentation.puzzles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanEmptyState
import com.chessman.core.designsystem.component.ChessmanOutlinedButton
import com.chessman.core.designsystem.component.ChessmanTopBar
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.PuzzleTheme
import com.chessman.presentation.game.board.InteractiveBoardState
import com.chessman.presentation.game.board.InteractiveChessBoard

@Composable
fun PuzzleSolverRoute(
    onNavigateBack: () -> Unit,
    viewModel: PuzzleSolverViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PuzzleSolverScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSquareTapped = viewModel::onSquareTapped,
        onHintRequested = viewModel::requestHint,
        onRestart = viewModel::restart,
    )
}

@Composable
fun PuzzleSolverScreen(
    uiState: PuzzleSolverUiState,
    onNavigateBack: () -> Unit,
    onSquareTapped: (com.chessman.domain.model.Square) -> Unit,
    onHintRequested: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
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
            showCoordinates = uiState.showCoordinates,
            showLegalHints = uiState.showLegalHints,
            boardTheme = uiState.boardTheme,
            pieceTheme = uiState.pieceTheme,
            isInteractive = !uiState.isSolved && !uiState.isOpponentThinking,
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChessmanTopBar(
                title = stringResource(R.string.puzzles_title),
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = onRestart,
                        modifier = Modifier.testTag("puzzle_restart_button"),
                    ) {
                        Icon(
                            imageVector = ChessmanIcons.Restart,
                            contentDescription = stringResource(R.string.puzzle_restart_button),
                            tint = colors.textSecondary,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (uiState.notFound) {
                ChessmanEmptyState(
                    title = stringResource(R.string.puzzle_not_found),
                    description = stringResource(R.string.puzzles_subtitle),
                    icon = ChessmanIcons.Error,
                    actionLabel = stringResource(R.string.puzzle_back_to_list),
                    onAction = onNavigateBack,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    val puzzle = uiState.puzzle
                    if (puzzle != null) {
                        ChessmanCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(puzzle.theme.labelRes()),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primary,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.puzzle_meta,
                                        stringResource(puzzle.difficulty.labelRes()),
                                        puzzle.rating,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }

                    InteractiveChessBoard(
                        state = boardState,
                        onSquareClick = onSquareTapped,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("puzzle_board"),
                    )

                    PuzzleStatusPanel(
                        uiState = uiState,
                        onHintRequested = onHintRequested,
                        onRestart = onRestart,
                        onNavigateBack = onNavigateBack,
                    )
                }
            }
        }
    }
}

@Composable
private fun PuzzleStatusPanel(
    uiState: PuzzleSolverUiState,
    onHintRequested: () -> Unit,
    onRestart: () -> Unit,
    onNavigateBack: () -> Unit,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ChessmanTheme.shapes.card,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                uiState.isSolved -> {
                    Icon(
                        imageVector = ChessmanIcons.Trophy,
                        contentDescription = null,
                        tint = colors.success,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.puzzle_solved_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.success,
                    )
                    Text(
                        text = stringResource(R.string.puzzle_solved_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(spacing.md))
                    ChessmanButton(
                        text = stringResource(R.string.puzzle_back_to_list),
                        onClick = onNavigateBack,
                        leadingIcon = ChessmanIcons.Back,
                    )
                }
                uiState.wrongMove -> {
                    Text(
                        text = stringResource(R.string.puzzle_wrong_move),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                        modifier = Modifier.testTag("puzzle_wrong_move"),
                    )
                }
                uiState.isOpponentThinking -> {
                    Text(
                        text = stringResource(R.string.puzzle_opponent_thinking),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
                else -> {
                    Text(
                        text = stringResource(R.string.puzzle_your_turn),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    uiState.hint?.let { hint ->
                        Spacer(modifier = Modifier.height(spacing.xs))
                        Text(
                            text = stringResource(R.string.puzzle_hint_text, hint.fromAlgebraic, hint.toAlgebraic),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondary,
                            modifier = Modifier.testTag("puzzle_hint"),
                        )
                    }
                }
            }

            if (!uiState.isSolved) {
                Spacer(modifier = Modifier.height(spacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    ChessmanOutlinedButton(
                        text = stringResource(R.string.puzzle_hint_button),
                        onClick = onHintRequested,
                        leadingIcon = ChessmanIcons.Hint,
                        modifier = Modifier.weight(1f),
                    )
                    ChessmanOutlinedButton(
                        text = stringResource(R.string.puzzle_restart_button),
                        onClick = onRestart,
                        leadingIcon = ChessmanIcons.Restart,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PuzzleTheme.labelRes(): Int = when (this) {
    PuzzleTheme.MATE_IN_ONE -> R.string.puzzle_theme_mate_in_one
    PuzzleTheme.MATE_IN_TWO -> R.string.puzzle_theme_mate_in_two
    PuzzleTheme.FORK -> R.string.puzzle_theme_fork
    PuzzleTheme.PIN -> R.string.puzzle_theme_pin
    PuzzleTheme.SKEWER -> R.string.puzzle_theme_skewer
    PuzzleTheme.DISCOVERED_ATTACK -> R.string.puzzle_theme_discovered_attack
    PuzzleTheme.SACRIFICE -> R.string.puzzle_theme_sacrifice
    PuzzleTheme.ENDGAME -> R.string.puzzle_theme_endgame
}

@Composable
private fun ChessDifficulty.labelRes(): Int = when (this) {
    ChessDifficulty.BEGINNER -> R.string.puzzle_difficulty_beginner
    ChessDifficulty.EASY -> R.string.puzzle_difficulty_easy
    ChessDifficulty.MEDIUM -> R.string.puzzle_difficulty_medium
    ChessDifficulty.HARD -> R.string.puzzle_difficulty_hard
    ChessDifficulty.EXPERT -> R.string.puzzle_difficulty_expert
}
