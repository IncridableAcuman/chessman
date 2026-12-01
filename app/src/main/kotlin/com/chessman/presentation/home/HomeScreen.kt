package com.chessman.presentation.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanButton
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanDialog
import com.chessman.core.designsystem.component.ChessmanOutlinedButton
import com.chessman.core.designsystem.component.ChessmanTopBar
import com.chessman.core.designsystem.icon.ChessmanIcons
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.model.SavedGameSummary
import com.chessman.presentation.game.GameLaunchRequest
import com.chessman.presentation.game.TimeControlOption
import com.chessman.presentation.game.board.InteractiveBoardState
import com.chessman.presentation.game.board.InteractiveChessBoard

@Composable
fun HomeRoute(
    onNavigateToGame: (GameLaunchRequest) -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToAiSetup: () -> Unit = {},
    onNavigateToPuzzles: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeEffect.NavigateToGame -> onNavigateToGame(
                    GameLaunchRequest(
                        mode = effect.mode,
                        savedGameId = effect.savedGameId,
                        timeMinutes = effect.timeControl.minutes,
                        incrementSeconds = effect.timeControl.incrementSeconds,
                    ),
                )
                HomeEffect.NavigateToAiSetup -> onNavigateToAiSetup()
                HomeEffect.NavigateToLogin -> onNavigateToLogin()
                HomeEffect.NavigateToOnboarding -> onNavigateToOnboarding()
            }
        }
    }

    HomeScreen(
        uiState = uiState,
        isDarkTheme = uiState.darkThemeOverride ?: ChessmanTheme.colors.isDark,
        onSelectTimeControl = viewModel::selectTimeControl,
        onStartLocalTwoPlayer = viewModel::startLocalTwoPlayer,
        onStartLocalPractice = viewModel::startLocalPractice,
        onOpenAiSetup = viewModel::openAiSetup,
        onResumeSavedGame = viewModel::resumeSavedGame,
        onDeleteSavedGame = viewModel::deleteSavedGame,
        onToggleTheme = viewModel::toggleTheme,
        onSignOutToLogin = viewModel::signOutToLogin,
        onReplayOnboarding = viewModel::replayOnboarding,
        onOpenPuzzles = onNavigateToPuzzles,
        onOpenHistory = onNavigateToHistory,
        onOpenProfile = onNavigateToProfile,
        onOpenSettings = onNavigateToSettings,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    isDarkTheme: Boolean,
    onSelectTimeControl: (TimeControlOption) -> Unit,
    onStartLocalTwoPlayer: () -> Unit,
    onStartLocalPractice: () -> Unit,
    onResumeSavedGame: (SavedGameSummary) -> Unit,
    onDeleteSavedGame: (String) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onSignOutToLogin: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAiSetup: () -> Unit = {},
    onOpenPuzzles: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing
    var pendingDeleteGameId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChessmanTopBar(
                title = stringResource(R.string.home_title),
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
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                // Header card with guest badge and compact board preview respecting DataStore themes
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
                                text = if (!uiState.authenticatedUsername.isNullOrBlank()) {
                                    stringResource(R.string.home_authenticated_badge, uiState.authenticatedUsername)
                                } else {
                                    stringResource(R.string.home_guest_badge)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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

                    Spacer(modifier = Modifier.height(spacing.md))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InteractiveChessBoard(
                            state = InteractiveBoardState(
                                board = ChessBoard.initial(),
                                showCoordinates = uiState.appSettings.coordinatesEnabled,
                                boardTheme = uiState.appSettings.boardTheme,
                                pieceTheme = uiState.appSettings.pieceTheme,
                                isInteractive = false,
                            ),
                            onSquareClick = {},
                            modifier = Modifier.size(104.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.home_placeholder_heading),
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.textPrimary,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.home_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }

                // Resume Saved Game section (only displayed when saved games exist)
                if (uiState.savedGames.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.home_resume_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    uiState.savedGames.forEach { summary ->
                        SavedGameCard(
                            summary = summary,
                            onResume = { onResumeSavedGame(summary) },
                            onDelete = { pendingDeleteGameId = summary.gameId },
                        )
                    }
                }

                // Play Modes
                Text(
                    text = stringResource(R.string.home_play_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )

                ChessmanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ChessmanIcons.Ai,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(
                            text = stringResource(R.string.home_play_vs_ai_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.home_play_vs_ai_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(spacing.md))
                    ChessmanButton(
                        text = stringResource(R.string.home_play_vs_ai_title),
                        onClick = onOpenAiSetup,
                        leadingIcon = ChessmanIcons.Ai,
                        modifier = Modifier.testTag("home_play_vs_ai_button"),
                    )
                }

                ChessmanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ChessmanIcons.TwoPlayer,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(
                            text = stringResource(R.string.home_local_two_player_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.home_local_two_player_desc),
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
                                selected = option == uiState.selectedTimeControl,
                                onClick = { onSelectTimeControl(option) },
                                label = {
                                    Text(text = stringResource(option.labelResId))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.primary.copy(alpha = 0.22f),
                                    selectedLabelColor = colors.primary,
                                ),
                                modifier = Modifier.testTag("time_control_${option.name}"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(spacing.md))
                    ChessmanButton(
                        text = stringResource(R.string.home_local_two_player_title),
                        onClick = onStartLocalTwoPlayer,
                        leadingIcon = ChessmanIcons.Play,
                        modifier = Modifier.testTag("home_local_two_player_button"),
                    )
                }

                ChessmanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ChessmanIcons.Practice,
                            contentDescription = null,
                            tint = colors.secondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(
                            text = stringResource(R.string.home_local_practice_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.home_local_practice_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(spacing.md))
                    ChessmanOutlinedButton(
                        text = stringResource(R.string.home_local_practice_title),
                        onClick = onStartLocalPractice,
                        leadingIcon = ChessmanIcons.Practice,
                        modifier = Modifier.testTag("home_local_practice_button"),
                    )
                }

                // Training, records, and preferences entry points
                Text(
                    text = stringResource(R.string.home_section_explore),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    HomeShortcutTile(
                        icon = ChessmanIcons.Puzzle,
                        title = stringResource(R.string.home_nav_puzzles),
                        description = stringResource(R.string.home_nav_puzzles_desc),
                        onClick = onOpenPuzzles,
                        tag = "home_nav_puzzles",
                        modifier = Modifier.weight(1f),
                    )
                    HomeShortcutTile(
                        icon = ChessmanIcons.History,
                        title = stringResource(R.string.home_nav_history),
                        description = stringResource(R.string.home_nav_history_desc),
                        onClick = onOpenHistory,
                        tag = "home_nav_history",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    HomeShortcutTile(
                        icon = ChessmanIcons.Account,
                        title = stringResource(R.string.home_nav_profile),
                        description = stringResource(R.string.home_nav_profile_desc),
                        onClick = onOpenProfile,
                        tag = "home_nav_profile",
                        modifier = Modifier.weight(1f),
                    )
                    HomeShortcutTile(
                        icon = ChessmanIcons.Settings,
                        title = stringResource(R.string.home_nav_settings),
                        description = stringResource(R.string.home_nav_settings_desc),
                        onClick = onOpenSettings,
                        tag = "home_nav_settings",
                        modifier = Modifier.weight(1f),
                    )
                }

                // Session actions preserved from entry flow
                Text(
                    text = stringResource(R.string.home_account_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textSecondary,
                )
                ChessmanOutlinedButton(
                    text = stringResource(R.string.home_sign_out_button),
                    onClick = onSignOutToLogin,
                    leadingIcon = ChessmanIcons.Logout,
                )
                ChessmanOutlinedButton(
                    text = stringResource(R.string.home_replay_onboarding_button),
                    onClick = onReplayOnboarding,
                    leadingIcon = ChessmanIcons.Refresh,
                )
            }
        }
    }

    val deleteTargetId = pendingDeleteGameId
    if (deleteTargetId != null) {
        ChessmanDialog(
            title = stringResource(R.string.home_delete_saved_title),
            message = stringResource(R.string.home_delete_saved_message),
            confirmText = stringResource(R.string.home_delete_saved_confirm),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                pendingDeleteGameId = null
                onDeleteSavedGame(deleteTargetId)
            },
            onDismiss = { pendingDeleteGameId = null },
        )
    }
}

@Composable
private fun HomeShortcutTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    Surface(
        modifier = modifier
            .testTag(tag)
            .clickable(onClick = onClick),
        shape = ChessmanTheme.shapes.card,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(ChessmanTheme.spacing.md)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.xs))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SavedGameCard(
    summary: SavedGameSummary,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = ChessmanTheme.colors
    val aiOpponentLabel = if (summary.mode == GameMode.VS_AI) {
        val aiPlayer = listOf(summary.whitePlayer, summary.blackPlayer).firstOrNull { !it.isHuman }
        aiPlayer?.name
    } else {
        null
    }
    val modeLabel = when (summary.mode) {
        GameMode.LOCAL_MULTIPLAYER -> stringResource(R.string.game_mode_local_two_player)
        GameMode.LOCAL_PRACTICE -> stringResource(R.string.game_mode_local_practice)
        GameMode.VS_AI -> aiOpponentLabel?.let {
            "${stringResource(R.string.game_mode_vs_ai)} • $it"
        } ?: stringResource(R.string.game_mode_vs_ai)
    }
    val turnLabel = stringResource(
        if (summary.activeColor == PieceColor.WHITE) {
            R.string.home_saved_turn_white
        } else {
            R.string.home_saved_turn_black
        },
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_game_card_${summary.gameId}"),
        shape = ChessmanTheme.shapes.card,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(ChessmanTheme.spacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$turnLabel • ${stringResource(R.string.home_saved_move_count, summary.moveCount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = ChessmanIcons.Delete,
                        contentDescription = stringResource(R.string.home_delete_saved_cd),
                        tint = colors.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(ChessmanTheme.spacing.sm))
            ChessmanButton(
                text = stringResource(R.string.home_resume_button),
                onClick = onResume,
                leadingIcon = ChessmanIcons.Play,
                modifier = Modifier.testTag("resume_saved_game_${summary.gameId}"),
            )
        }
    }
}
