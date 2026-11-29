package com.chessman.presentation.game.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chessman.R
import com.chessman.core.designsystem.chess.ChessPieceVectors
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.PieceType

@Composable
fun PromotionDialog(
    color: PieceColor,
    options: List<PieceType>,
    onSelectPiece: (PieceType) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("promotion_dialog"),
            shape = ChessmanTheme.shapes.dialog,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline),
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.game_promotion_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Text(
                    text = stringResource(R.string.game_promotion_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(spacing.lg))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    options.forEach { pieceType ->
                        val piece = ChessPiece(type = pieceType, color = color)
                        val label = pieceTypeLabel(pieceType)
                        Surface(
                            onClick = { onSelectPiece(pieceType) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("promotion_choice_${pieceType.name}"),
                            shape = ChessmanTheme.shapes.button,
                            color = colors.surfaceVariant,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Image(
                                    imageVector = ChessPieceVectors.forPiece(piece),
                                    contentDescription = label,
                                    modifier = Modifier.size(42.dp),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun pieceTypeLabel(type: PieceType): String = when (type) {
    PieceType.QUEEN -> stringResource(R.string.piece_type_queen)
    PieceType.ROOK -> stringResource(R.string.piece_type_rook)
    PieceType.BISHOP -> stringResource(R.string.piece_type_bishop)
    PieceType.KNIGHT -> stringResource(R.string.piece_type_knight)
    PieceType.KING -> stringResource(R.string.piece_type_king)
    PieceType.PAWN -> stringResource(R.string.piece_type_pawn)
}
