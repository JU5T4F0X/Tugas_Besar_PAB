package com.example.tubespabaplikasiskormahjongyuks.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.repository.MahjongRepository
import com.example.tubespabaplikasiskormahjongyuks.data.repository.RemoteMahjongRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val EmailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

data class LoginFormState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val serverError: String? = null,
)

data class RegisterFormState(
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val fullNameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val serverError: String? = null,
)

class AuthViewModel(
    private val repository: MahjongRepository = RemoteMahjongRepository,
) : ViewModel() {

    val currentUser: StateFlow<UserProfile?> = repository.currentUser

    private val _formState = MutableStateFlow(LoginFormState())
    val formState: StateFlow<LoginFormState> = _formState.asStateFlow()

    private val _registerState = MutableStateFlow(RegisterFormState())
    val registerState: StateFlow<RegisterFormState> = _registerState.asStateFlow()

    fun onEmailChanged(value: String) {
        _formState.update { state ->
            state.copy(
                email = value,
                emailError = if (state.emailError != null) validateEmail(value) else null,
                serverError = null,
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _formState.update { state ->
            state.copy(
                password = value,
                passwordError = if (state.passwordError != null) validatePassword(value) else null,
                serverError = null,
            )
        }
    }

    fun submitLogin(onSuccess: (UserProfile) -> Unit) {
        val current = _formState.value
        if (current.isLoading) return

        val emailErr = validateEmail(current.email)
        val passErr = validatePassword(current.password)
        _formState.update {
            it.copy(emailError = emailErr, passwordError = passErr, serverError = null)
        }
        if (emailErr != null || passErr != null) return

        _formState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val result = repository.login(current.email, current.password)
            result.fold(
                onSuccess = { profile ->
                    _formState.value = LoginFormState()
                    onSuccess(profile)
                },
                onFailure = { err ->
                    _formState.update {
                        it.copy(
                            isLoading = false,
                            serverError = err.message ?: "Login gagal diproses.",
                        )
                    }
                },
            )
        }
    }

    fun onRegisterNameChanged(value: String) {
        _registerState.update { state ->
            state.copy(
                fullName = value,
                fullNameError = if (state.fullNameError != null) validateName(value) else null,
                serverError = null,
            )
        }
    }

    fun onRegisterEmailChanged(value: String) {
        _registerState.update { state ->
            state.copy(
                email = value,
                emailError = if (state.emailError != null) validateRegisterEmail(value) else null,
                serverError = null,
            )
        }
    }

    fun onRegisterPasswordChanged(value: String) {
        _registerState.update { state ->
            state.copy(
                password = value,
                passwordError = if (state.passwordError != null) validatePassword(value) else null,
                confirmPasswordError = if (state.confirmPasswordError != null) {
                    validateConfirmPassword(value, state.confirmPassword)
                } else {
                    null
                },
                serverError = null,
            )
        }
    }

    fun onRegisterConfirmPasswordChanged(value: String) {
        _registerState.update { state ->
            state.copy(
                confirmPassword = value,
                confirmPasswordError = if (state.confirmPasswordError != null) {
                    validateConfirmPassword(state.password, value)
                } else {
                    null
                },
                serverError = null,
            )
        }
    }

    fun validateRegisterSnapshot(): Boolean {
        val current = _registerState.value
        val nameErr = validateName(current.fullName)
        val emailErr = validateRegisterEmail(current.email)
        val passErr = validatePassword(current.password)
        val confirmErr = validateConfirmPassword(current.password, current.confirmPassword)

        _registerState.update {
            it.copy(
                fullNameError = nameErr,
                emailError = emailErr,
                passwordError = passErr,
                confirmPasswordError = confirmErr,
                serverError = null,
            )
        }
        return nameErr == null && emailErr == null && passErr == null && confirmErr == null
    }

    fun submitRegister(onSuccess: (UserProfile) -> Unit) {
        if (_registerState.value.isLoading) return
        if (!validateRegisterSnapshot()) return

        val current = _registerState.value
        _registerState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val result = repository.registerPlayer(
                name = current.fullName,
                email = current.email,
                password = current.password,
            )
            result.fold(
                onSuccess = { created ->
                    _registerState.value = RegisterFormState()
                    onSuccess(created)
                },
                onFailure = { err ->
                    _registerState.update {
                        it.copy(
                            isLoading = false,
                            emailError = err.message ?: "Registrasi gagal diproses.",
                        )
                    }
                },
            )
        }
    }

    fun consumeLoginServerError() {
        _formState.update { it.copy(serverError = null) }
    }

    fun continueAsGuest(): UserProfile {
        _formState.value = LoginFormState()
        return repository.loginAsGuest()
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
        }
    }

    private fun validateName(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isBlank() -> "Nama pemain wajib diisi"
            trimmed.length < 3 -> "Nama pemain minimal 3 karakter"
            else -> null
        }
    }

    private fun validateEmail(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.isBlank() -> "Email wajib diisi"
            !EmailRegex.matches(trimmed) -> "Format email belum valid (contoh: nama@domain.com)"
            else -> null
        }
    }

    private fun validateRegisterEmail(raw: String): String? {
        val baseErr = validateEmail(raw)
        if (baseErr != null) return baseErr
        if (raw.trim().contains("admin", ignoreCase = true)) {
            return "Kata \"admin\" dicadangkan untuk sistem. Gunakan email pribadi Anda"
        }
        return null
    }

    private fun validatePassword(raw: String): String? = when {
        raw.isBlank() -> "Password wajib diisi"
        raw.length < 6 -> "Password minimal 6 karakter"
        else -> null
    }

    private fun validateConfirmPassword(password: String, confirm: String): String? = when {
        confirm.isBlank() -> "Konfirmasi password wajib diisi"
        confirm != password -> "Konfirmasi password tidak sama dengan password"
        else -> null
    }
}
