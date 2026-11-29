package com.chessman.presentation.game.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanDialog
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.presentation.game.TimeControlOption

@Composable
fun ResignConfirmationDialog(
    playerName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ChessmanDialog(
        title = stringResource(R.string.game_resign_title),
        message = stringResource(R.string.game_resign_message, playerName),
        confirmText = stringResource(R.string.game_resign_confirm),
        dismissText = stringResource(R.string.action_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
fun AgreeDrawConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ChessmanDialog(
        title = stringResource(R.string.game_agree_draw_title),
        message = stringResource(R.string.game_agree_draw_message),
        confirmText = stringResource(R.string.game_agree_draw_confirm),
        dismissText = stringResource(R.string.action_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RestartGameDialog(
    initialTimeControl: TimeControlOption,
    onConfirmRestart: (TimeControlOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing
    var selected by remember(initialTimeControl) { mutableStateOf(initialTimeControl) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = ChessmanTheme.shapes.dialog,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Column(modifier = Modifier.padding(spacing.xl)) {
                Text(
                    text = stringResource(R.string.game_restart_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Text(
                    text = stringResource(R.string.game_restart_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(spacing.md))
                Text(
                    text = stringResource(R.string.home_time_control_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TimeControlOption.entries.forEach { option ->
                        FilterChip(
                            selected = option == selected,
                            onClick = { selected = option },
                            label = {
                                Text(text = stringResource(option.labelResId))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.primary.copy(alpha = 0.22f),
                                selectedLabelColor = colors.primary,
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(spacing.lg))
                ChessmanButton(
                    text = stringResource(R.string.game_restart_confirm),
                    onClick = { onConfirmRestart(selected) },
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExitGameConfirmationDialog(
    onSaveAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ChessmanTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChessmanTheme.shapes.dialog,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.game_exit_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.game_exit_message),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onSaveAndExit) {
                Text(
                    text = stringResource(R.string.game_exit_save_action),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDiscardAndExit) {
                    Text(
                        text = stringResource(R.string.game_exit_discard_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.error,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        },
    )
}
