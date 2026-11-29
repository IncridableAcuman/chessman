package com.chessman.presentation.game.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chessman.R
import com.chessman.core.designsystem.chess.ChessPieceVectors
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessPiece
import com.chessman.domain.model.PieceColor
import java.util.Locale

@Composable
fun PlayerInfoBar(
    playerName: String,
    color: PieceColor,
    isActiveTurn: Boolean,
    isPaused: Boolean,
    remainingMillis: Long?,
    capturedPieces: List<ChessPiece>,
    materialAdvantage: Int,
    modifier: Modifier = Modifier,
    isThinking: Boolean = false,
) {
    val colors = ChessmanTheme.colors
    val borderColor = when {
        isActiveTurn && !isPaused -> colors.primary
        else -> colors.outlineVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("player_bar_${color.name.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        color = if (isActiveTurn) colors.surface else colors.surface.copy(alpha = 0.85f),
        border = BorderStroke(if (isActiveTurn) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (isActiveTurn) 3.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(
                            if (color == PieceColor.WHITE) Color(0xFFF5F0E6) else Color(0xFF202730),
                        )
                        .then(
                            Modifier.padding(1.dp),
                        ),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = playerName,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isActiveTurn) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isPaused) colors.secondary else colors.primary),
                            )
                        }
                        if (isThinking) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.game_ai_thinking),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (capturedPieces.isNotEmpty() || materialAdvantage > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            capturedPieces.take(8).forEach { captured ->
                                Image(
                                    imageVector = ChessPieceVectors.forPiece(captured),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            if (capturedPieces.size > 8) {
                                Text(
                                    text = "+${capturedPieces.size - 8}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                            if (materialAdvantage > 0) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.game_material_advantage, materialAdvantage),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            ClockChip(
                remainingMillis = remainingMillis,
                isActive = isActiveTurn && !isPaused,
                color = color,
            )
        }
    }
}

@Composable
private fun ClockChip(
    remainingMillis: Long?,
    isActive: Boolean,
    color: PieceColor,
) {
    val colors = ChessmanTheme.colors
    val isLowTime = remainingMillis != null && remainingMillis in 1L..29_999L
    val isFlagged = remainingMillis == 0L

    val containerColor = when {
        isFlagged -> colors.error.copy(alpha = 0.22f)
        isLowTime && isActive -> colors.error.copy(alpha = 0.18f)
        isActive -> colors.primary.copy(alpha = 0.20f)
        else -> colors.surfaceVariant
    }
    val contentColor = when {
        isFlagged || (isLowTime && isActive) -> colors.error
        isActive -> colors.primary
        else -> colors.textSecondary
    }

    Surface(
        modifier = Modifier.testTag("clock_${color.name.lowercase()}"),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) contentColor.copy(alpha = 0.6f) else Color.Transparent,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = ChessmanIcons.Timer,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (remainingMillis == null) "∞" else formatClockMillis(remainingMillis),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

fun formatClockMillis(millis: Long): String {
    val clamped = millis.coerceAtLeast(0L)
    if (clamped < 10_000L) {
        val totalSeconds = clamped / 1_000L
        val tenths = (clamped % 1_000L) / 100L
        return String.format(Locale.US, "0:%02d.%d", totalSeconds, tenths)
    }
    val totalSeconds = (clamped + 999L) / 1_000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatDurationMillis(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L)) / 1_000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
