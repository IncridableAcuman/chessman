package com.chessman.presentation.puzzles

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.data.puzzle.PuzzleCatalog
import com.chessman.data.puzzle.PuzzleSessionProgress
import com.chessman.domain.model.AppSettings
import com.chessman.domain.model.ChessPuzzle
import com.chessman.domain.repository.AppSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@Immutable
data class PuzzlesUiState(
    val puzzles: List<ChessPuzzle> = emptyList(),
    val solvedIds: Set<String> = emptySet(),
    val settings: AppSettings = AppSettings(),
)

@HiltViewModel
class PuzzlesViewModel @Inject constructor(
    private val puzzleCatalog: PuzzleCatalog,
    puzzleSessionProgress: PuzzleSessionProgress,
    appSettingsRepository: AppSettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<PuzzlesUiState> = combine(
        puzzleSessionProgress.solved,
        appSettingsRepository.settings,
    ) { solved, settings ->
        PuzzlesUiState(
            puzzles = puzzleCatalog.puzzles,
            solvedIds = solved,
            settings = settings,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PuzzlesUiState(puzzles = puzzleCatalog.puzzles),
    )
}
