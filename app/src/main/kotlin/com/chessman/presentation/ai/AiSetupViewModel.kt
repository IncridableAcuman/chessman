package com.chessman.presentation.ai

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.R
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.ChessDifficulty
import com.chessman.domain.model.GameMode
import com.chessman.domain.model.PieceColor
import com.chessman.domain.repository.AppSettingsRepository
import com.chessman.presentation.game.GameLaunchRequest
import com.chessman.presentation.game.TimeControlOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random

enum class AiColorChoice(@param:StringRes val labelResId: Int) {
    WHITE(R.string.ai_color_white),
    BLACK(R.string.ai_color_black),
    RANDOM(R.string.ai_color_random),
    ;

    fun resolveColor(random: Random = Random): PieceColor = when (this) {
        WHITE -> PieceColor.WHITE
        BLACK -> PieceColor.BLACK
        RANDOM -> if (random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
    }
}

@Immutable
data class AiSetupUiState(
    val selectedDifficulty: ChessDifficulty = ChessDifficulty.MEDIUM,
    val selectedColor: AiColorChoice = AiColorChoice.WHITE,
    val selectedTimeControl: TimeControlOption = TimeControlOption.TEN_MINUTES,
    val isStarting: Boolean = false,
)

sealed interface AiSetupEffect {
    data class StartAiMatch(val launchRequest: GameLaunchRequest) : AiSetupEffect
}

@HiltViewModel
class AiSetupViewModel @Inject constructor(
    private val appSettingsRepository: AppSettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiSetupUiState())
    val uiState: StateFlow<AiSetupUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<AiSetupEffect>(replay = 0, extraBufferCapacity = 2)
    val effects: SharedFlow<AiSetupEffect> = _effects.asSharedFlow()

    private var userModifiedSelection = false

    init {
        viewModelScope.launch {
            val saved = appSettingsRepository.settings.first()
            if (!userModifiedSelection) {
                _uiState.value = AiSetupUiState(
                    selectedDifficulty = saved.lastAiDifficulty,
                    selectedColor = when (saved.lastAiHumanColor) {
                        PieceColor.WHITE -> AiColorChoice.WHITE
                        PieceColor.BLACK -> AiColorChoice.BLACK
                    },
                    selectedTimeControl = TimeControlOption.fromMinutes(
                        saved.lastAiTimeControlMinutes ?: AppSettings.DEFAULT_AI_TIME_CONTROL_MINUTES.takeIf {
                            saved.lastAiTimeControlMinutes != null
                        },
                    ),
                )
            }
        }
    }

    fun selectDifficulty(difficulty: ChessDifficulty) {
        userModifiedSelection = true
        _uiState.update { it.copy(selectedDifficulty = difficulty) }
    }

    fun selectColor(colorChoice: AiColorChoice) {
        userModifiedSelection = true
        _uiState.update { it.copy(selectedColor = colorChoice) }
    }

    fun selectTimeControl(timeControl: TimeControlOption) {
        userModifiedSelection = true
        _uiState.update { it.copy(selectedTimeControl = timeControl) }
    }

    fun startMatch(random: Random = Random) {
        val current = _uiState.value
        if (current.isStarting) return
        _uiState.update { it.copy(isStarting = true) }

        val resolvedColor = current.selectedColor.resolveColor(random)
        val launchRequest = GameLaunchRequest(
            mode = GameMode.VS_AI,
            savedGameId = null,
            timeMinutes = current.selectedTimeControl.minutes,
            incrementSeconds = current.selectedTimeControl.incrementSeconds,
            aiDifficulty = current.selectedDifficulty,
            humanColor = resolvedColor,
        )

        viewModelScope.launch {
            try {
                appSettingsRepository.setAiSetupPreferences(
                    difficulty = current.selectedDifficulty,
                    humanColor = resolvedColor,
                    timeControlMinutes = current.selectedTimeControl.minutes,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Preference write errors must not block starting the match.
            }
            _effects.emit(AiSetupEffect.StartAiMatch(launchRequest))
            _uiState.update { it.copy(isStarting = false) }
        }
    }
}
