package com.chessman.presentation.game.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chessman.R
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme

@Immutable
data class MoveHistoryRowItem(
    val moveNumber: Int,
    val whiteSan: String?,
    val blackSan: String?,
    val isWhiteLatest: Boolean,
    val isBlackLatest: Boolean,
)

@Composable
fun MoveHistoryStrip(
    rows: List<MoveHistoryRowItem>,
    onExpandHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val listState = rememberLazyListState()

    LaunchedEffect(rows.size, rows.lastOrNull()?.blackSan) {
        if (rows.isNotEmpty()) {
            listState.animateScrollToItem(rows.lastIndex)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("move_history_strip"),
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .padding(start = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (rows.isEmpty()) {
                Text(
                    text = stringResource(R.string.game_move_history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyRow(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(items = rows, key = { it.moveNumber }) { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${item.moveNumber}.",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                            )
                            if (item.whiteSan != null) {
                                MoveTokenPill(
                                    san = item.whiteSan,
                                    isLatest = item.isWhiteLatest,
                                )
                            } else {
                                Text(
                                    text = "…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary,
                                )
                            }
                            if (item.blackSan != null) {
                                MoveTokenPill(
                                    san = item.blackSan,
                                    isLatest = item.isBlackLatest,
                                )
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = onExpandHistory,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = ChessmanIcons.History,
                    contentDescription = stringResource(R.string.game_action_move_history),
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun MoveHistoryPanel(
    rows: List<MoveHistoryRowItem>,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val listState = rememberLazyListState()

    LaunchedEffect(rows.size, rows.lastOrNull()?.blackSan) {
        if (rows.isNotEmpty()) {
            listState.animateScrollToItem(rows.lastIndex)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("move_history_panel"),
        shape = ChessmanTheme.shapes.card,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(R.string.game_move_history_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (rows.isEmpty()) {
                Text(
                    text = stringResource(R.string.game_move_history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(items = rows, key = { it.moveNumber }) { item ->
                        MoveHistoryTableRow(item = item)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveHistorySheet(
    rows: List<MoveHistoryRowItem>,
    onDismiss: () -> Unit,
) {
    val colors = ChessmanTheme.colors
    val listState = rememberLazyListState()

    LaunchedEffect(rows.size, rows.lastOrNull()?.blackSan) {
        if (rows.isNotEmpty()) {
            listState.animateScrollToItem(rows.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = ChessmanTheme.shapes.bottomSheet,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.game_move_history_title),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (rows.isEmpty()) {
                Text(
                    text = stringResource(R.string.game_move_history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(items = rows, key = { it.moveNumber }) { item ->
                        MoveHistoryTableRow(item = item)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveHistoryTableRow(item: MoveHistoryRowItem) {
    val colors = ChessmanTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${item.moveNumber}.",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            modifier = Modifier.width(36.dp),
        )
        BoxCell(
            san = item.whiteSan ?: "…",
            isLatest = item.isWhiteLatest,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        BoxCell(
            san = item.blackSan.orEmpty(),
            isLatest = item.isBlackLatest,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BoxCell(
    san: String,
    isLatest: Boolean,
    modifier: Modifier = Modifier,
) {
    if (san.isEmpty()) {
        Spacer(modifier = modifier)
    } else {
        MoveTokenPill(
            san = san,
            isLatest = isLatest,
            modifier = modifier,
        )
    }
}

@Composable
private fun MoveTokenPill(
    san: String,
    isLatest: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = if (isLatest) colors.primary.copy(alpha = 0.22f) else colors.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Text(
            text = san,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isLatest) colors.primary else colors.textPrimary,
            fontWeight = if (isLatest) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
