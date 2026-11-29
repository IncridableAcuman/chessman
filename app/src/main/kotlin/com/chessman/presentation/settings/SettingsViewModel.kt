package com.chessman.presentation.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.domain.model.AppLanguage
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.AppThemeMode
import com.chessman.domain.model.BoardTheme
import com.chessman.domain.model.PieceTheme
import com.chessman.domain.repository.AppSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val isResetDialogVisible: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val appSettingsRepository: AppSettingsRepository,
) : ViewModel() {

    private val isResetDialogVisible = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        appSettingsRepository.settings,
        isResetDialogVisible,
    ) { settings, resetDialog ->
        SettingsUiState(settings = settings, isResetDialogVisible = resetDialog)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch { appSettingsRepository.setThemeMode(themeMode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { appSettingsRepository.setLanguage(language) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { appSettingsRepository.setSoundEnabled(enabled) }
    }

    fun setBoardTheme(boardTheme: BoardTheme) {
        viewModelScope.launch { appSettingsRepository.setBoardTheme(boardTheme) }
    }

    fun setPieceTheme(pieceTheme: PieceTheme) {
        viewModelScope.launch { appSettingsRepository.setPieceTheme(pieceTheme) }
    }

    fun setCoordinatesEnabled(enabled: Boolean) {
        viewModelScope.launch { appSettingsRepository.setCoordinatesEnabled(enabled) }
    }

    fun setLegalMoveHintsEnabled(enabled: Boolean) {
        viewModelScope.launch { appSettingsRepository.setLegalMoveHintsEnabled(enabled) }
    }

    fun requestReset() {
        isResetDialogVisible.value = true
    }

    fun dismissReset() {
        isResetDialogVisible.value = false
    }

    fun confirmReset() {
        isResetDialogVisible.value = false
        viewModelScope.launch { appSettingsRepository.resetSettings() }
    }
}
