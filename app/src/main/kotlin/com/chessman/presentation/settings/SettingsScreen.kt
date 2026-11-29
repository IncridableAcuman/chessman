package com.chessman.presentation.settings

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chessman.R
import com.chessman.core.designsystem.component.ChessmanCard
import com.chessman.core.designsystem.component.ChessmanDialog
import com.chessman.core.designsystem.component.ChessmanOutlinedButton
import com.chessman.core.designsystem.component.ChessmanTopBar
import com.chessman.core.designsystem.theme.ChessmanTheme
import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.ChessBoard
import com.chessman.domain.model.PieceTheme
import com.chessman.presentation.game.board.InteractiveBoardState
import com.chessman.presentation.game.board.InteractiveChessBoard

@Composable
fun SettingsRoute(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onThemeModeSelected = viewModel::setThemeMode,
        onLanguageSelected = viewModel::setLanguage,
        onSoundToggled = viewModel::setSoundEnabled,
        onBoardThemeSelected = viewModel::setBoardTheme,
        onPieceThemeSelected = viewModel::setPieceTheme,
        onCoordinatesToggled = viewModel::setCoordinatesEnabled,
        onLegalHintsToggled = viewModel::setLegalMoveHintsEnabled,
        onResetRequested = viewModel::requestReset,
        onResetConfirmed = viewModel::confirmReset,
        onResetDismissed = viewModel::dismissReset,
    )
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onNavigateBack: () -> Unit,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onSoundToggled: (Boolean) -> Unit,
    onBoardThemeSelected: (BoardTheme) -> Unit,
    onPieceThemeSelected: (PieceTheme) -> Unit,
    onCoordinatesToggled: (Boolean) -> Unit,
    onLegalHintsToggled: (Boolean) -> Unit,
    onResetRequested: () -> Unit,
    onResetConfirmed: () -> Unit,
    onResetDismissed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing
    val settings = uiState.settings

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        topBar = {
            ChessmanTopBar(
                title = stringResource(R.string.settings_title),
                onNavigateBack = onNavigateBack,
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
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                AppearanceSettingsCard(
                    settings = settings,
                    onThemeModeSelected = onThemeModeSelected,
                    onLanguageSelected = onLanguageSelected,
                )

                BoardSettingsCard(
                    settings = settings,
                    onBoardThemeSelected = onBoardThemeSelected,
                    onPieceThemeSelected = onPieceThemeSelected,
                    onCoordinatesToggled = onCoordinatesToggled,
                    onLegalHintsToggled = onLegalHintsToggled,
                )

                ChessmanCard {
                    ToggleSettingRow(
                        title = stringResource(R.string.settings_sound_label),
                        description = stringResource(R.string.settings_sound_desc),
                        checked = settings.soundEnabled,
                        onCheckedChange = onSoundToggled,
                        tag = "settings_sound_switch",
                    )
                }

                ChessmanOutlinedButton(
                    text = stringResource(R.string.settings_reset_button),
                    onClick = onResetRequested,
                    modifier = Modifier.testTag("settings_reset_button"),
                )
            }
        }
    }

    if (uiState.isResetDialogVisible) {
        ChessmanDialog(
            title = stringResource(R.string.settings_reset_title),
            message = stringResource(R.string.settings_reset_message),
            confirmText = stringResource(R.string.settings_reset_confirm),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = onResetConfirmed,
            onDismiss = onResetDismissed,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettingsCard(
    settings: AppSettings,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    ChessmanCard {
        SectionTitle(text = stringResource(R.string.settings_section_appearance))
        Spacer(modifier = Modifier.height(spacing.sm))
        Text(
            text = stringResource(R.string.settings_theme_mode_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppThemeMode.entries.forEach { mode ->
                SettingsChip(
                    label = stringResource(mode.labelRes()),
                    selected = settings.themeMode == mode,
                    onClick = { onThemeModeSelected(mode) },
                    tag = "settings_theme_${mode.name}",
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.md))

        Text(
            text = stringResource(R.string.settings_language_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppLanguage.entries.forEach { language ->
                SettingsChip(
                    label = stringResource(language.labelRes()),
                    selected = settings.language == language,
                    onClick = { onLanguageSelected(language) },
                    tag = "settings_language_${language.name}",
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoardSettingsCard(
    settings: AppSettings,
    onBoardThemeSelected: (BoardTheme) -> Unit,
    onPieceThemeSelected: (PieceTheme) -> Unit,
    onCoordinatesToggled: (Boolean) -> Unit,
    onLegalHintsToggled: (Boolean) -> Unit,
) {
    val colors = ChessmanTheme.colors
    val spacing = ChessmanTheme.spacing

    ChessmanCard {
        SectionTitle(text = stringResource(R.string.settings_section_board))
        Spacer(modifier = Modifier.height(spacing.sm))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            InteractiveChessBoard(
                state = InteractiveBoardState(
                    board = ChessBoard.initial(),
                    showCoordinates = settings.coordinatesEnabled,
                    boardTheme = settings.boardTheme,
                    pieceTheme = settings.pieceTheme,
                    isInteractive = false,
                ),
                onSquareClick = {},
                modifier = Modifier
                    .size(180.dp)
                    .testTag("settings_board_preview"),
            )
        }

        Spacer(modifier = Modifier.height(spacing.md))

        Text(
            text = stringResource(R.string.settings_board_theme_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BoardTheme.entries.forEach { theme ->
                SettingsChip(
                    label = stringResource(theme.labelRes()),
                    selected = settings.boardTheme == theme,
                    onClick = { onBoardThemeSelected(theme) },
                    tag = "settings_board_theme_${theme.name}",
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.md))

        Text(
            text = stringResource(R.string.settings_piece_theme_label),
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PieceTheme.entries.forEach { theme ->
                SettingsChip(
                    label = stringResource(theme.labelRes()),
                    selected = settings.pieceTheme == theme,
                    onClick = { onPieceThemeSelected(theme) },
                    tag = "settings_piece_theme_${theme.name}",
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.sm))

        ToggleSettingRow(
            title = stringResource(R.string.settings_coordinates_label),
            description = stringResource(R.string.settings_coordinates_desc),
            checked = settings.coordinatesEnabled,
            onCheckedChange = onCoordinatesToggled,
            tag = "settings_coordinates_switch",
        )
        ToggleSettingRow(
            title = stringResource(R.string.settings_legal_hints_label),
            description = stringResource(R.string.settings_legal_hints_desc),
            checked = settings.legalMoveHintsEnabled,
            onCheckedChange = onLegalHintsToggled,
            tag = "settings_legal_hints_switch",
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = ChessmanTheme.colors.textPrimary,
    )
}

@Composable
private fun SettingsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    val colors = ChessmanTheme.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.primary.copy(alpha = 0.22f),
            selectedLabelColor = colors.primary,
        ),
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun ToggleSettingRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    val colors = ChessmanTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.primary,
                checkedThumbColor = colors.onPrimary,
            ),
            modifier = Modifier
                .size(width = 52.dp, height = 32.dp)
                .testTag(tag),
        )
    }
}

private fun AppThemeMode.labelRes(): Int = when (this) {
    AppThemeMode.SYSTEM -> R.string.settings_theme_system
    AppThemeMode.LIGHT -> R.string.settings_theme_light
    AppThemeMode.DARK -> R.string.settings_theme_dark
}

private fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.EN -> R.string.language_english
    AppLanguage.UZ -> R.string.language_uzbek
    AppLanguage.RU -> R.string.language_russian
}

private fun BoardTheme.labelRes(): Int = when (this) {
    BoardTheme.CLASSIC -> R.string.board_theme_classic
    BoardTheme.WALNUT -> R.string.board_theme_walnut
    BoardTheme.TOURNAMENT_GREEN -> R.string.board_theme_tournament_green
    BoardTheme.SLATE -> R.string.board_theme_slate
    BoardTheme.OCEAN -> R.string.board_theme_ocean
}

private fun PieceTheme.labelRes(): Int = when (this) {
    PieceTheme.STAUNTON -> R.string.piece_theme_staunton
    PieceTheme.NEO -> R.string.piece_theme_neo
    PieceTheme.MINIMAL -> R.string.piece_theme_minimal
}
