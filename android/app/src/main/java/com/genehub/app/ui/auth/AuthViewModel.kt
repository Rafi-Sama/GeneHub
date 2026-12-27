package com.genehub.app.ui.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.genehub.app.data.repository.GeneHubRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AuthUiState(
    val isRegisterMode: Boolean = false,
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val accountCategory: String = "patient",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(
    private val repository: GeneHubRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun reset() {
        _uiState.value = AuthUiState()
    }

    fun setMode(isRegister: Boolean) {
        _uiState.update { it.copy(isRegisterMode = isRegister, errorMessage = null) }
    }

    fun updateFullName(value: String) {
        _uiState.update { it.copy(fullName = value, errorMessage = null) }
    }

    fun updateEmail(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun updatePassword(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(accountCategory = category) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun setGoogleLoading(loading: Boolean) {
        _uiState.update { it.copy(isGoogleLoading = loading, errorMessage = if (loading) null else it.errorMessage) }
    }

    fun onGoogleAuthError(message: String) {
        _uiState.update { it.copy(isGoogleLoading = false, errorMessage = message) }
    }

    fun loginWithGoogleIdToken(idToken: String) {
        _uiState.update { it.copy(isGoogleLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val outcome = repository.loginWithFirebaseToken(idToken)
            if (!outcome.success) {
                _uiState.update {
                    it.copy(
                        isGoogleLoading = false,
                        errorMessage = outcome.message ?: "Google sign-in failed. Please try again."
                    )
                }
            } else {
                _uiState.update { it.copy(isGoogleLoading = false, password = "") }
            }
        }
    }

    fun submit() {
        val s = _uiState.value
        if (s.isLoading || s.isGoogleLoading) return

        val email = s.email.trim()
        if (!email.contains('@') || !email.substringAfter('@').contains('.')) {
            _uiState.update { it.copy(errorMessage = "Enter a valid email address.") }
            return
        }

        if (s.isRegisterMode) {
            val nameParts = s.fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (s.fullName.trim().length < 3 || nameParts.size < 2) {
                _uiState.update { it.copy(errorMessage = "Enter both your first and last name.") }
                return
            }
            if (s.password.length < 12) {
                _uiState.update { it.copy(errorMessage = "Password must be at least 12 characters.") }
                return
            }
            if (!s.password.any { it.isLowerCase() } ||
                !s.password.any { it.isUpperCase() } ||
                !s.password.any { it.isDigit() }
            ) {
                _uiState.update {
                    it.copy(errorMessage = "Password must include an uppercase letter, lowercase letter, and number.")
                }
                return
            }
        } else if (s.password.length < 8) {
            _uiState.update { it.copy(errorMessage = "Password must be at least 8 characters.") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val outcome = if (s.isRegisterMode) {
                repository.register(s.fullName.trim(), email, s.password, s.accountCategory)
            } else {
                repository.login(email, s.password)
            }
            if (!outcome.success) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = outcome.message ?: "Authentication failed. Please try again."
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false, password = "") }
            }
        }
    }
}
