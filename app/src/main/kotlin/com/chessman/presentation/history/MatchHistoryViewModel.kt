package com.chessman.presentation.history

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chessman.domain.common.DomainResult
import com.chessman.domain.model.ChessGameResult
import com.chessman.domain.model.GameHistoryRecord
import com.chessman.domain.repository.GameHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class HistoryFilter {
    ALL,
    DECISIVE,
    DRAWS,
    ONGOING;

    fun matches(record: GameHistoryRecord): Boolean = when (this) {
        ALL -> true
        DECISIVE -> record.result is ChessGameResult.Win
        DRAWS -> record.result is ChessGameResult.Draw
        ONGOING -> record.result is ChessGameResult.Ongoing
    }
}

@Immutable
data class MatchHistoryUiState(
    val records: List<GameHistoryRecord> = emptyList(),
    val filter: HistoryFilter = HistoryFilter.ALL,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isClearDialogVisible: Boolean = false,
    val totalGames: Int = 0,
    val decisiveGames: Int = 0,
    val drawnGames: Int = 0,
)

@HiltViewModel
class MatchHistoryViewModel @Inject constructor(
    private val gameHistoryRepository: GameHistoryRepository,
) : ViewModel() {

    private val filter = MutableStateFlow(HistoryFilter.ALL)
    private val isClearDialogVisible = MutableStateFlow(false)

    val uiState: StateFlow<MatchHistoryUiState> = combine(
        gameHistoryRepository.observeAllGames(),
        filter,
        isClearDialogVisible,
    ) { result, selectedFilter, dialogVisible ->
        val allRecords = when (result) {
            is DomainResult.Success -> result.value
            is DomainResult.Failure -> emptyList()
        }
        MatchHistoryUiState(
            records = allRecords.filter(selectedFilter::matches),
            filter = selectedFilter,
            isLoading = false,
            hasError = result is DomainResult.Failure,
            isClearDialogVisible = dialogVisible,
            totalGames = allRecords.size,
            decisiveGames = allRecords.count { it.result is ChessGameResult.Win },
            drawnGames = allRecords.count { it.result is ChessGameResult.Draw },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MatchHistoryUiState(),
    )

    fun selectFilter(selected: HistoryFilter) {
        filter.value = selected
    }

    fun requestClearHistory() {
        isClearDialogVisible.value = true
    }

    fun dismissClearHistory() {
        isClearDialogVisible.value = false
    }

    fun confirmClearHistory() {
        isClearDialogVisible.value = false
        viewModelScope.launch { gameHistoryRepository.deleteAllHistory() }
    }
}
