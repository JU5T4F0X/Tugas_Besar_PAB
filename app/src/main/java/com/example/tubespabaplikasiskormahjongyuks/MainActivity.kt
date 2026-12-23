package com.example.tubespabaplikasiskormahjongyuks

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.databinding.ActivityMainBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminMainActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.auth.AuthViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.auth.RegisterActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserMainActivity
import com.google.android.material.snackbar.Snackbar

/**
 * Halaman Login Terpadu Mahjongyuks (1 pintu untuk Admin dan Pengguna).
 * Deteksi Role sementara tanpa backend: jika email mengandung kata "admin", masuk ke AdminMainActivity.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val authViewModel: AuthViewModel by viewModels()

    private val registerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val registeredName = result.data?.getStringExtra(RegisterActivity.EXTRA_REGISTERED_NAME)
            val registeredEmail = result.data?.getStringExtra(RegisterActivity.EXTRA_REGISTERED_EMAIL)

            if (!registeredEmail.isNullOrBlank()) {
                binding.etEmail.setText(registeredEmail)
                binding.etPassword.text?.clear()
                binding.etPassword.requestFocus()
            }

            val label = registeredName ?: "Pemain"
            Snackbar.make(
                binding.root,
                "Akun $label berhasil dibuat. Silakan masukkan password untuk masuk.",
                Snackbar.LENGTH_LONG,
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupInputs()
        setupButtons()
    }

    private fun setupInputs() {
        binding.etEmail.doAfterTextChanged { text ->
            authViewModel.onEmailChanged(text?.toString().orEmpty())
            binding.tilEmail.error = null
        }

        binding.etPassword.doAfterTextChanged { text ->
            authViewModel.onPasswordChanged(text?.toString().orEmpty())
            binding.tilPassword.error = null
        }

        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin()
                true
            } else {
                false
            }
        }
    }

    private fun setupButtons() {
        binding.btnLogin.setOnClickListener {
            attemptLogin()
        }

        binding.btnGuest.setOnClickListener {
            val guestProfile = authViewModel.continueAsGuest()
            navigateByRole(guestProfile)
        }

        binding.btnGoRegister.setOnClickListener {
            registerLauncher.launch(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun attemptLogin() {
        authViewModel.onEmailChanged(binding.etEmail.text?.toString().orEmpty())
        authViewModel.onPasswordChanged(binding.etPassword.text?.toString().orEmpty())

        val profile = authViewModel.submitLogin()
        val state = authViewModel.formState.value
        binding.tilEmail.error = state.emailError
        binding.tilPassword.error = state.passwordError

        if (profile != null) {
            binding.etPassword.text?.clear()
            navigateByRole(profile)
        }
    }

    private fun navigateByRole(user: UserProfile) {
        when (user.role) {
            UserRole.ADMIN -> {
                startActivity(Intent(this, AdminMainActivity::class.java))
            }
            UserRole.USER, UserRole.GUEST -> {
                startActivity(Intent(this, UserMainActivity::class.java))
            }
        }
    }
}
