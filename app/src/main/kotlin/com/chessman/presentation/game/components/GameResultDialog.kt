package com.chessman.presentation.game.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanOutlinedButton
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.DrawReason
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.WinReason

@Composable
fun GameResultDialog(
    result: ChessGameResult,
    moveCount: Int,
    durationMillis: Long,
    onNewGame: () -> Unit,
    onReturnHome: () -> Unit,
    onReviewBoard: () -> Unit,
) {
    if (result is ChessGameResult.Ongoing) return
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    val title = when (result) {
        is ChessGameResult.Win -> when (result.winner) {
            PieceColor.WHITE -> stringResource(R.string.game_result_white_wins)
            PieceColor.BLACK -> stringResource(R.string.game_result_black_wins)
        }
        is ChessGameResult.Draw -> stringResource(R.string.game_result_draw)
    }

    val reasonText = when (result) {
        is ChessGameResult.Win -> when (result.reason) {
            WinReason.CHECKMATE -> stringResource(R.string.game_result_reason_checkmate)
            WinReason.RESIGNATION -> stringResource(R.string.game_result_reason_resignation)
            WinReason.TIMEOUT -> stringResource(R.string.game_result_reason_timeout)
        }
        is ChessGameResult.Draw -> when (result.reason) {
            DrawReason.STALEMATE -> stringResource(R.string.game_result_reason_stalemate)
            DrawReason.INSUFFICIENT_MATERIAL -> stringResource(R.string.game_result_reason_insufficient_material)
            DrawReason.THREEFOLD_REPETITION -> stringResource(R.string.game_result_reason_threefold)
            DrawReason.FIVEFOLD_REPETITION -> stringResource(R.string.game_result_reason_fivefold)
            DrawReason.FIFTY_MOVE_RULE -> stringResource(R.string.game_result_reason_fifty_move)
            DrawReason.SEVENTY_FIVE_MOVE_RULE -> stringResource(R.string.game_result_reason_seventy_five_move)
            DrawReason.AGREEMENT -> stringResource(R.string.game_result_reason_agreement)
        }
    }

    val accentColor = when (result) {
        is ChessGameResult.Win -> colors.primary
        is ChessGameResult.Draw -> colors.secondary
    }

    Dialog(onDismissRequest = onReviewBoard) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("game_result_dialog"),
            shape = ChessmanTheme.shapes.dialog,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline),
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = ChessmanIcons.Trophy,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(spacing.sm))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Text(
                    text = reasonText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = accentColor,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(spacing.lg))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ChessmanTheme.shapes.card,
                    color = colors.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.md, horizontal = spacing.lg),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatMetric(
                            label = stringResource(R.string.game_result_moves_label),
                            value = ((moveCount + 1) / 2).toString(),
                        )
                        StatMetric(
                            label = stringResource(R.string.game_result_duration_label),
                            value = formatDurationMillis(durationMillis),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                ChessmanButton(
                    text = stringResource(R.string.game_result_new_game),
                    onClick = onNewGame,
                    leadingIcon = ChessmanIcons.Restart,
                )
                Spacer(modifier = Modifier.height(spacing.sm))
                ChessmanOutlinedButton(
                    text = stringResource(R.string.game_result_return_home),
                    onClick = onReturnHome,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                TextButton(onClick = onReviewBoard) {
                    Text(
                        text = stringResource(R.string.game_result_review_board),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatMetric(
    label: String,
    value: String,
) {
    val colors = ChessmanTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
        )
    }
}
