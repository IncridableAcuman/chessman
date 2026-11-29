package com.chessman.presentation.home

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.chess.ChessBoardPreview
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanOutlinedButton
import com.chessman.core.designsystem.component.ChessmanTopBar
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessBoard

@Composable
fun HomePlaceholderRoute(
    onNavigateToLogin: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
    viewModel: HomePlaceholderViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                HomePlaceholderEffect.NavigateToLogin -> onNavigateToLogin()
                HomePlaceholderEffect.NavigateToOnboarding -> onNavigateToOnboarding()
            }
        }
    }

    HomePlaceholderScreen(
        isDarkTheme = uiState.darkThemeOverride ?: ChessmanTheme.colors.isDark,
        onToggleTheme = viewModel::toggleTheme,
        onSignOutToLogin = viewModel::signOutToLogin,
        onReplayOnboarding = viewModel::replayOnboarding,
    )
}

/**
 * Milestone 3 Home destination placeholder confirming entry flow completion
 * without introducing Milestone 5 gameplay or Milestone 7 dashboard features.
 */
@Composable
fun HomePlaceholderScreen(
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onSignOutToLogin: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChessmanTopBar(
                title = stringResource(R.string.home_placeholder_title),
                actions = {
                    IconButton(onClick = { onToggleTheme(isDarkTheme) }) {
                        Icon(
                            imageVector = if (isDarkTheme) ChessmanIcons.LightMode else ChessmanIcons.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                            tint = colors.primary,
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
                .padding(horizontal = spacing.xl, vertical = spacing.lg),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ChessmanCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.primary.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = stringResource(R.string.home_guest_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        Text(
                            text = stringResource(
                                if (isDarkTheme) R.string.home_theme_dark else R.string.home_theme_light,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.height(spacing.lg))

                    ChessBoardPreview(
                        board = ChessBoard.initial(),
                        showCoordinates = true,
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .fillMaxWidth(0.85f)
                            .align(Alignment.CenterHorizontally),
                    )

                    Spacer(modifier = Modifier.height(spacing.lg))

                    Text(
                        text = stringResource(R.string.home_placeholder_heading),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Text(
                        text = stringResource(R.string.home_placeholder_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                ChessmanButton(
                    text = stringResource(R.string.home_sign_out_button),
                    onClick = onSignOutToLogin,
                    leadingIcon = ChessmanIcons.Logout,
                )

                Spacer(modifier = Modifier.height(spacing.md))

                ChessmanOutlinedButton(
                    text = stringResource(R.string.home_replay_onboarding_button),
                    onClick = onReplayOnboarding,
                    leadingIcon = ChessmanIcons.Refresh,
                )
            }
        }
    }
}
