package com.genehub.app.ui.reports

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.api.AnalysisHistoryItem
import com.genehub.app.data.api.ApiResult
import com.genehub.app.data.api.ClinicalReport
import com.genehub.app.data.repository.GeneHubRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@Immutable
data class ReportsUiState(
    val selectedTab: Int = 0, // 0 = Reports, 1 = History
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isGenerating: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val reports: List<ClinicalReport> = emptyList(),
    val history: List<AnalysisHistoryItem> = emptyList(),
    val sessionExpired: Boolean = false
)

class ReportsViewModel(
    private val repository: GeneHubRepository
) : ViewModel() {
    private val cachedReports = repository.cachedReports.value
    private val cachedHistory = repository.cachedHistory.value

    private val _uiState = MutableStateFlow(
        ReportsUiState(
            isLoading = cachedReports == null && cachedHistory == null,
            reports = cachedReports.orEmpty(),
            history = cachedHistory.orEmpty()
        )
    )
    val uiState: StateFlow<ReportsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(isRefresh = false)
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun refresh() = load(isRefresh = true)

    fun load(isRefresh: Boolean) {
        loadJob?.cancel()
        _uiState.update {
            if (isRefresh) it.copy(isRefreshing = true, error = null)
            else it.copy(isLoading = cachedReports == null && cachedHistory == null && it.reports.isEmpty() && it.history.isEmpty(), error = null)
        }
        val handledUnauthorized = AtomicBoolean(false)

        loadJob = viewModelScope.launch {
            suspend fun handleUnauthorized() {
                if (handledUnauthorized.compareAndSet(false, true)) {
                    repository.logout()
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false, sessionExpired = true) }
                }
            }

            val reportsJob = launch {
                when (val res = repository.fetchReports()) {
                    is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, reports = res.data) }
                    is ApiResult.Unauthorized -> handleUnauthorized()
                    is ApiResult.Error -> _uiState.update { it.copy(isLoading = false, error = res.message) }
                }
            }

            val historyJob = launch {
                when (val res = repository.fetchAnalysisHistory()) {
                    is ApiResult.Success -> _uiState.update { it.copy(isLoading = false, history = res.data) }
                    is ApiResult.Unauthorized -> handleUnauthorized()
                    is ApiResult.Error -> _uiState.update {
                        it.copy(isLoading = false, error = it.error ?: res.message)
                    }
                }
            }

            joinAll(reportsJob, historyJob)
            _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
        }
    }

    fun generateReport() {
        if (_uiState.value.isGenerating) return
        _uiState.update { it.copy(isGenerating = true, message = null) }
        viewModelScope.launch {
            when (val res = repository.generateReport()) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isGenerating = false, message = "Clinical report generated.") }
                    load(isRefresh = true)
                }
                is ApiResult.Unauthorized -> {
                    repository.logout()
                    _uiState.update { it.copy(isGenerating = false, sessionExpired = true) }
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isGenerating = false, message = res.message)
                }
            }
        }
    }
}
