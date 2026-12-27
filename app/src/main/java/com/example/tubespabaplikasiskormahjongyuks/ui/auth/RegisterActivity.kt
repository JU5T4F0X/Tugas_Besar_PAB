package com.example.tubespabaplikasiskormahjongyuks.ui.auth

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.tubespabaplikasiskormahjongyuks.databinding.ActivityRegisterBinding
import kotlinx.coroutines.launch

/**
 * Halaman Registrasi Pemain Baru terhubung ke POST /api/auth/register (PRD FR-01 & FR-12).
 */
class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val authViewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupInputs()
        setupButtons()
        observeRegisterState()
    }

    private fun setupInputs() {
        binding.etFullName.doAfterTextChanged { text ->
            authViewModel.onRegisterNameChanged(text?.toString().orEmpty())
            binding.tilFullName.error = null
        }

        binding.etRegisterEmail.doAfterTextChanged { text ->
            authViewModel.onRegisterEmailChanged(text?.toString().orEmpty())
            binding.tilRegisterEmail.error = null
        }

        binding.etRegisterPassword.doAfterTextChanged { text ->
            authViewModel.onRegisterPasswordChanged(text?.toString().orEmpty())
            binding.tilRegisterPassword.error = null
        }

        binding.etConfirmPassword.doAfterTextChanged { text ->
            authViewModel.onRegisterConfirmPasswordChanged(text?.toString().orEmpty())
            binding.tilConfirmPassword.error = null
        }

        binding.etConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptRegister()
                true
            } else {
                false
            }
        }
    }

    private fun setupButtons() {
        binding.btnBackArrow.setOnClickListener { finish() }
        binding.btnBackToLogin.setOnClickListener { finish() }
        binding.btnSubmitRegister.setOnClickListener { attemptRegister() }
    }

    private fun observeRegisterState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                authViewModel.registerState.collect { state ->
                    binding.btnSubmitRegister.isEnabled = !state.isLoading
                    binding.btnSubmitRegister.text =
                        if (state.isLoading) "Mendaftarkan Akun..." else "Buat Akun Pemain"

                    binding.tilFullName.error = state.fullNameError
                    binding.tilRegisterEmail.error = state.emailError
                    binding.tilRegisterPassword.error = state.passwordError
                    binding.tilConfirmPassword.error = state.confirmPasswordError
                }
            }
        }
    }

    private fun attemptRegister() {
        authViewModel.onRegisterNameChanged(binding.etFullName.text?.toString().orEmpty())
        authViewModel.onRegisterEmailChanged(binding.etRegisterEmail.text?.toString().orEmpty())
        authViewModel.onRegisterPasswordChanged(binding.etRegisterPassword.text?.toString().orEmpty())
        authViewModel.onRegisterConfirmPasswordChanged(binding.etConfirmPassword.text?.toString().orEmpty())

        authViewModel.submitRegister { createdProfile ->
            val resultIntent = Intent().apply {
                putExtra(EXTRA_REGISTERED_NAME, createdProfile.name)
                putExtra(EXTRA_REGISTERED_EMAIL, createdProfile.email)
            }
            setResult(Activity.RESULT_OK, resultIntent)
            finish()
        }
    }

    companion object {
        const val EXTRA_REGISTERED_NAME = "extra_registered_name"
        const val EXTRA_REGISTERED_EMAIL = "extra_registered_email"
    }
}
