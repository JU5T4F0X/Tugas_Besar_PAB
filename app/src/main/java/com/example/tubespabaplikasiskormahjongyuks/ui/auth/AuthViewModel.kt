package com.example.tubespabaplikasiskormahjongyuks.ui.auth

import androidx.lifecycle.ViewModel
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.repository.InMemoryMahjongRepository
import com.example.tubespabaplikasiskormahjongyuks.data.repository.MahjongRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private val EmailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

data class LoginFormState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val showRegisterRoadmapDialog: Boolean = false,
)

class AuthViewModel(
    private val repository: MahjongRepository = InMemoryMahjongRepository,
) : ViewModel() {

    val currentUser: StateFlow<UserProfile?> = repository.currentUser

    private val _formState = MutableStateFlow(LoginFormState())
    val formState: StateFlow<LoginFormState> = _formState.asStateFlow()

    fun onEmailChanged(value: String) {
        _formState.update { state ->
            state.copy(
                email = value,
                emailError = if (state.emailError != null) validateEmail(value) else null,
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _formState.update { state ->
            state.copy(
                password = value,
                passwordError = if (state.passwordError != null) validatePassword(value) else null,
            )
        }
    }

    fun togglePasswordVisibility() {
        _formState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun setRegisterRoadmapDialog(visible: Boolean) {
        _formState.update { it.copy(showRegisterRoadmapDialog = visible) }
    }

    fun submitLogin(): UserProfile? {
        val current = _formState.value
        val emailErr = validateEmail(current.email)
        val passErr = validatePassword(current.password)
        _formState.update {
            it.copy(emailError = emailErr, passwordError = passErr)
        }
        if (emailErr != null || passErr != null) return null

        val profile = repository.loginWithKeywordRule(current.email)
        _formState.value = LoginFormState()
        return profile
    }

    fun continueAsGuest(): UserProfile {
        _formState.value = LoginFormState()
        return repository.loginAsGuest()
    }

    fun logout() {
        repository.logout()
    }

    private fun validateEmail(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isBlank() -> "Email wajib diisi"
            !EmailRegex.matches(trimmed) -> "Format email belum valid (contoh: nama@domain.com)"
            else -> null
        }
    }

    private fun validatePassword(raw: String): String? = when {
        raw.isBlank() -> "Password wajib diisi"
        raw.length < 6 -> "Password minimal 6 karakter"
        else -> null
    }
}
