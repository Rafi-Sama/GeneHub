package com.genehub.app.ui.overview

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.api.ApiResult
import com.genehub.app.data.api.AppNotification
import com.genehub.app.data.api.OverviewData
import com.genehub.app.data.api.ServiceHealth
import com.genehub.app.data.api.UserProfile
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
data class OverviewUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isCheckingServices: Boolean = false,
    val error: String? = null,
    val overview: OverviewData? = null,
    val profile: UserProfile? = null,
    val services: List<ServiceHealth> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val selectedTimeframe: String = "30",
    val sessionExpired: Boolean = false
)

class OverviewViewModel(
    private val repository: GeneHubRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        OverviewUiState(
            isLoading = repository.cachedOverview.value == null,
            overview = repository.cachedOverview.value,
            profile = repository.cachedProfile.value,
            services = repository.cachedServices.value,
            notifications = repository.cachedNotifications.value.orEmpty()
        )
    )
    val uiState: StateFlow<OverviewUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var prewarmedOutbreak = false

    init {
        load(isRefresh = false)
    }

    fun selectTimeframe(timeframe: String) {
        _uiState.update { it.copy(selectedTimeframe = timeframe) }
    }

    fun refresh() = load(isRefresh = true)

    fun load(isRefresh: Boolean) {
        loadJob?.cancel()
        _uiState.update {
            if (isRefresh) it.copy(isRefreshing = true, error = null)
            else it.copy(isLoading = it.overview == null, error = null)
        }

        val handledUnauthorized = AtomicBoolean(false)

        loadJob = viewModelScope.launch {
            suspend fun handleUnauthorized() {
                if (handledUnauthorized.compareAndSet(false, true)) {
                    repository.logout()
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false, isCheckingServices = false, sessionExpired = true) }
                }
            }

            // Launch every request independently so slow Render/notification calls never block the dashboard.
            val overviewJob = launch {
                when (val res = repository.fetchOverview()) {
                    is ApiResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                overview = res.data,
                                error = null
                            )
                        }
                        if (!prewarmedOutbreak) {
                            prewarmedOutbreak = true
                            // Silently pre-warm the default outbreak forecast so switching tabs feels instant.
                            launch { repository.fetchOutbreak("Global", "COVID-19", "6 Months") }
                        }
                    }
                    is ApiResult.Unauthorized -> handleUnauthorized()
                    is ApiResult.Error -> _uiState.update {
                        it.copy(isLoading = false, error = res.message)
                    }
                }
            }

            val profileJob = launch {
                when (val res = repository.fetchProfile()) {
                    is ApiResult.Success -> _uiState.update { it.copy(profile = res.data) }
                    is ApiResult.Unauthorized -> handleUnauthorized()
                    is ApiResult.Error -> Unit
                }
            }

            val notifsJob = launch {
                when (val res = repository.fetchNotifications()) {
                    is ApiResult.Success -> _uiState.update { it.copy(notifications = res.data) }
                    is ApiResult.Unauthorized -> handleUnauthorized()
                    is ApiResult.Error -> Unit
                }
            }

            val healthJob = launch {
                _uiState.update { it.copy(isCheckingServices = true) }
                repository.checkServicesHealth(
                    forceRefresh = isRefresh,
                    onProgress = { snapshot ->
                        _uiState.update { it.copy(services = snapshot) }
                    }
                )
                _uiState.update { it.copy(isCheckingServices = false) }
            }

            // Stop pull-to-refresh spinner as soon as primary data finishes (don't wait for cold Render pings).
            joinAll(overviewJob, profileJob, notifsJob)
            _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
            healthJob.join()
        }
    }
}
