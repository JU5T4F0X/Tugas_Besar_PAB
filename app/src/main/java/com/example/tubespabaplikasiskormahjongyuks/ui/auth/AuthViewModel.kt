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
    val emailError: String? = null,
    val passwordError: String? = null,
)

data class RegisterFormState(
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val fullNameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
)

class AuthViewModel(
    private val repository: MahjongRepository = InMemoryMahjongRepository,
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

    fun onRegisterNameChanged(value: String) {
        _registerState.update { state ->
            state.copy(
                fullName = value,
                fullNameError = if (state.fullNameError != null) validateName(value) else null,
            )
        }
    }

    fun onRegisterEmailChanged(value: String) {
        _registerState.update { state ->
            state.copy(
                email = value,
                emailError = if (state.emailError != null) validateRegisterEmail(value) else null,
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
            )
        }
    }

    fun submitRegister(): UserProfile? {
        val current = _registerState.value
        val nameErr = validateName(current.fullName)
        val emailErr = validateRegisterEmail(current.email)
        val passErr = validatePassword(current.password)
        val confirmErr = validateConfirmPassword(current.password, current.confirmPassword)

        if (nameErr != null || emailErr != null || passErr != null || confirmErr != null) {
            _registerState.update {
                it.copy(
                    fullNameError = nameErr,
                    emailError = emailErr,
                    passwordError = passErr,
                    confirmPasswordError = confirmErr,
                )
            }
            return null
        }

        val result = repository.registerPlayer(
            name = current.fullName,
            email = current.email,
            password = current.password,
        )
        return result.fold(
            onSuccess = { created ->
                _registerState.value = RegisterFormState()
                created
            },
            onFailure = { err ->
                _registerState.update {
                    it.copy(emailError = err.message ?: "Registrasi gagal diproses")
                }
                null
            },
        )
    }

    fun continueAsGuest(): UserProfile {
        _formState.value = LoginFormState()
        return repository.loginAsGuest()
    }

    fun logout() {
        repository.logout()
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
