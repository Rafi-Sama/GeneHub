package com.genehub.app.ui.outbreak

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.api.ApiResult
import com.genehub.app.data.api.OutbreakData
import com.genehub.app.data.repository.GeneHubRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class OutbreakUiState(
    val region: String = "Global",
    val pathogen: String = "COVID-19",
    val horizon: String = "6 Months",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val data: OutbreakData? = null,
    val sessionExpired: Boolean = false
)

class OutbreakViewModel(
    private val repository: GeneHubRepository
) : ViewModel() {
    private val initialCache = repository.peekOutbreakCache("Global", "COVID-19", "6 Months")
    private val _uiState = MutableStateFlow(
        OutbreakUiState(
            isLoading = initialCache == null,
            data = initialCache
        )
    )
    val uiState: StateFlow<OutbreakUiState> = _uiState.asStateFlow()

    private var fetchJob: Job? = null

    init {
        fetch(isRefresh = false)
    }

    fun setRegion(region: String) {
        if (_uiState.value.region == region) return
        _uiState.update { it.copy(region = region) }
        fetch(isRefresh = false)
    }

    fun setPathogen(pathogen: String) {
        if (_uiState.value.pathogen == pathogen) return
        _uiState.update { it.copy(pathogen = pathogen) }
        fetch(isRefresh = false)
    }

    fun setHorizon(horizon: String) {
        if (_uiState.value.horizon == horizon) return
        _uiState.update { it.copy(horizon = horizon) }
        fetch(isRefresh = false)
    }

    fun refresh() = fetch(isRefresh = true)

    private fun fetch(isRefresh: Boolean) {
        fetchJob?.cancel()
        val s = _uiState.value
        val cached = if (!isRefresh) repository.peekOutbreakCache(s.region, s.pathogen, s.horizon) else null
        if (cached != null) {
            _uiState.update { it.copy(isLoading = false, isRefreshing = false, data = cached, error = null) }
            return
        }

        _uiState.update {
            if (isRefresh) it.copy(isRefreshing = true, error = null)
            else it.copy(isLoading = true, error = null)
        }
        fetchJob = viewModelScope.launch {
            when (val res = repository.fetchOutbreak(s.region, s.pathogen, s.horizon, forceRefresh = isRefresh)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, data = res.data, error = null)
                }
                is ApiResult.Unauthorized -> {
                    repository.logout()
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false, sessionExpired = true) }
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, error = res.message)
                }
            }
        }
    }
}
