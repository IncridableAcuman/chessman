package com.chessman.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chessman.R
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme

/**
 * Gold-accented loading indicator with optional status caption.
 */
@Composable
fun ChessmanLoadingIndicator(
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    val colors = ChessmanTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(36.dp),
            color = colors.primary,
            trackColor = colors.surfaceVariant,
            strokeWidth = 3.dp,
        )
        if (!message.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.md))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Reusable empty-state presentation block with optional primary action.
 */
@Composable
fun ChessmanEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = ChessmanIcons.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = ChessmanTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(ChessmanTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.height(ChessmanTheme.spacing.md))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(ChessmanTheme.spacing.sm))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.lg))
            ChessmanOutlinedButton(
                text = actionLabel,
                onClick = onAction,
                fillMaxWidth = false,
            )
        }
    }
}

/**
 * Reusable error-state presentation block with optional retry action.
 */
@Composable
fun ChessmanErrorState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.action_retry),
    onRetry: (() -> Unit)? = null,
) {
    val colors = ChessmanTheme.colors
    ChessmanCard(
        modifier = modifier,
        useVariantSurface = true,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = ChessmanIcons.Error,
                contentDescription = null,
                tint = colors.error,
                modifier = Modifier.size(32.dp),
            )
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.sm))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.error,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.xs))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(ChessmanTheme.spacing.md))
                ChessmanOutlinedButton(
                    text = retryLabel,
                    onClick = onRetry,
                    leadingIcon = ChessmanIcons.Refresh,
                    fillMaxWidth = false,
                )
            }
        }
    }
}
