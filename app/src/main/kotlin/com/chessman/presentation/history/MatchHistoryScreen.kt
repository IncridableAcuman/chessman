package com.chessman.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanDialog
import com.chessman.core.designsystem.component.ChessmanEmptyState
import com.chessman.core.designsystem.component.ChessmanLoadingIndicator
import com.chessman.core.designsystem.component.ChessmanTopBar
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.GameHistoryRecord
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.rules.FenCodec
import com.chessman.presentation.game.board.InteractiveBoardState
import com.chessman.presentation.game.board.InteractiveChessBoard
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MatchHistoryRoute(
    onNavigateBack: () -> Unit,
    viewModel: MatchHistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    MatchHistoryScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onFilterSelected = viewModel::selectFilter,
        onClearRequested = viewModel::requestClearHistory,
        onClearConfirmed = viewModel::confirmClearHistory,
        onClearDismissed = viewModel::dismissClearHistory,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchHistoryScreen(
    uiState: MatchHistoryUiState,
    onNavigateBack: () -> Unit,
    onFilterSelected: (HistoryFilter) -> Unit,
    onClearRequested: () -> Unit,
    onClearConfirmed: () -> Unit,
    onClearDismissed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChessmanTopBar(
                title = stringResource(R.string.history_title),
                onNavigateBack = onNavigateBack,
                actions = {
                    if (uiState.totalGames > 0) {
                        IconButton(onClick = onClearRequested) {
                            Icon(
                                imageVector = ChessmanIcons.Delete,
                                contentDescription = stringResource(R.string.history_clear_button),
                                tint = colors.textSecondary,
                            )
                        }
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (uiState.isLoading) {
                    ChessmanLoadingIndicator(
                        modifier = Modifier.padding(top = spacing.xxl),
                        message = stringResource(R.string.splash_loading),
                    )
                } else if (uiState.totalGames == 0) {
                    ChessmanEmptyState(
                        title = stringResource(R.string.history_empty_title),
                        description = stringResource(R.string.history_empty_desc),
                        icon = ChessmanIcons.History,
                    )
                } else {
                    Text(
                        text = stringResource(
                            R.string.history_summary,
                            uiState.totalGames,
                            uiState.decisiveGames,
                            uiState.drawnGames,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HistoryFilter.entries.forEach { historyFilter ->
                            FilterChip(
                                selected = uiState.filter == historyFilter,
                                onClick = { onFilterSelected(historyFilter) },
                                label = { Text(text = stringResource(historyFilter.labelRes())) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primary.copy(alpha = 0.22f),
                                    selectedLabelColor = colors.primary,
                                ),
                            )
                        }
                    }

                    if (uiState.records.isEmpty()) {
                        ChessmanEmptyState(
                            title = stringResource(R.string.history_filter_empty_title),
                            description = stringResource(R.string.history_filter_empty_desc),
                            icon = ChessmanIcons.Info,
                        )
                    } else {
                        uiState.records.forEach { record ->
                            MatchHistoryCard(record = record)
                        }
                    }
                }

                if (uiState.hasError) {
                    Text(
                        text = stringResource(R.string.history_load_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }
            }
        }
    }

    if (uiState.isClearDialogVisible) {
        ChessmanDialog(
            title = stringResource(R.string.history_clear_title),
            message = stringResource(R.string.history_clear_message),
            confirmText = stringResource(R.string.history_clear_confirm),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = onClearConfirmed,
            onDismiss = onClearDismissed,
        )
    }
}

@Composable
private fun MatchHistoryCard(record: GameHistoryRecord) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing
    val modeLabel = when (record.mode) {
        GameMode.LOCAL_MULTIPLAYER -> stringResource(R.string.game_mode_local_two_player)
        GameMode.LOCAL_PRACTICE -> stringResource(R.string.game_mode_local_practice)
        GameMode.VS_AI -> stringResource(R.string.game_mode_vs_ai)
    }
    val resultLabel = when (val result = record.result) {
        is ChessGameResult.Win -> stringResource(
            if (result.winner == PieceColor.WHITE) {
                R.string.game_result_white_wins
            } else {
                R.string.game_result_black_wins
            },
        )
        is ChessGameResult.Draw -> stringResource(R.string.game_result_draw)
        is ChessGameResult.Ongoing -> stringResource(R.string.history_ongoing)
    }
    val resultColor = when (record.result) {
        is ChessGameResult.Win -> colors.success
        is ChessGameResult.Draw -> colors.secondary
        is ChessGameResult.Ongoing -> colors.primary
    }
    val board = remember(record.finalFen) {
        (FenCodec.parse(record.finalFen) as? DomainResult.Success)?.value?.board
    }

    ChessmanCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = modeLabel,
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = resultColor.copy(alpha = 0.16f),
            ) {
                Text(
                    text = resultLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = resultColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (board != null) {
                InteractiveChessBoard(
                    state = InteractiveBoardState(
                        board = board,
                        showCoordinates = false,
                        showLegalHints = false,
                        isInteractive = false,
                    ),
                    onSquareClick = {},
                    modifier = Modifier.size(84.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        R.string.history_players,
                        record.whitePlayer.name,
                        record.blackPlayer.name,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.history_moves_played, record.moveCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Text(
                    text = formatTimestamp(record.endedAtEpochMillis ?: record.startedAtEpochMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun HistoryFilter.labelRes(): Int = when (this) {
    HistoryFilter.ALL -> R.string.history_filter_all
    HistoryFilter.DECISIVE -> R.string.history_filter_wins
    HistoryFilter.DRAWS -> R.string.history_filter_draws
    HistoryFilter.ONGOING -> R.string.history_filter_ongoing
}

private fun formatTimestamp(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault())
    return Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(formatter)
}
