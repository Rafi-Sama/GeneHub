package com.genehub.app.ui.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.api.ApiResult
import com.genehub.app.data.api.ServiceHealth
import com.genehub.app.data.api.UpdateProfileRequest
import com.genehub.app.data.api.UserProfile
import com.genehub.app.data.repository.GeneHubRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ProfileUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val profile: UserProfile? = null,
    val services: List<ServiceHealth> = emptyList(),
    val isPinging: Boolean = false
)

class ProfileViewModel(
    private val repository: GeneHubRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        ProfileUiState(
            isLoading = repository.cachedProfile.value == null,
            profile = repository.cachedProfile.value,
            services = repository.cachedServices.value
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(isRefresh = false)
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun refresh() = load(isRefresh = true)

    fun load(isRefresh: Boolean) {
        loadJob?.cancel()
        _uiState.update {
            if (isRefresh) it.copy(isRefreshing = true, error = null)
            else it.copy(isLoading = it.profile == null, error = null)
        }
        loadJob = viewModelScope.launch {
            val healthJob = launch {
                _uiState.update { it.copy(isPinging = true) }
                repository.checkServicesHealth(
                    forceRefresh = isRefresh,
                    onProgress = { snapshot ->
                        _uiState.update { it.copy(services = snapshot) }
                    }
                )
                _uiState.update { it.copy(isPinging = false) }
            }

            when (val res = repository.fetchProfile()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, profile = res.data, error = null)
                }
                is ApiResult.Unauthorized -> {
                    repository.logout()
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, isRefreshing = false, error = res.message)
                }
            }
            healthJob.join()
        }
    }

    fun pingServices() {
        if (_uiState.value.isPinging) return
        _uiState.update { it.copy(isPinging = true) }
        viewModelScope.launch {
            repository.checkServicesHealth(
                forceRefresh = true,
                onProgress = { snapshot ->
                    _uiState.update { it.copy(services = snapshot) }
                }
            )
            _uiState.update { it.copy(isPinging = false) }
        }
    }

    fun saveProfile(
        firstName: String,
        lastName: String,
        organization: String,
        bio: String,
        onSaved: () -> Unit
    ) {
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = repository.updateProfile(
                UpdateProfileRequest(
                    firstName = firstName.trim().ifBlank { null },
                    lastName = lastName.trim().ifBlank { null },
                    organization = organization.trim(),
                    bio = bio.trim()
                )
            )
            when (res) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isSaving = false, profile = res.data, message = "Profile updated.") }
                    onSaved()
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isSaving = false) }
                    repository.logout()
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSaving = false, message = res.message)
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.logout()
        }
    }
}
