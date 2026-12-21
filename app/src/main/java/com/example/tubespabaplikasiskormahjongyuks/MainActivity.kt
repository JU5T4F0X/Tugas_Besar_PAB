package com.example.tubespabaplikasiskormahjongyuks

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserProfile
import com.example.tubespabaplikasiskormahjongyuks.data.model.UserRole
import com.example.tubespabaplikasiskormahjongyuks.databinding.ActivityMainBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminMainActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.auth.AuthViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.auth.NonAdminPreviewActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Halaman Login Terpadu Mahjongyuks (1 pintu untuk Admin dan Pengguna).
 * Deteksi Role sementara tanpa backend: jika email mengandung kata "admin", masuk ke AdminMainActivity.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val authViewModel: AuthViewModel by viewModels()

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
            MaterialAlertDialogBuilder(this)
                .setTitle("Halaman Registrasi Menyusul")
                .setMessage(
                    "Sesuai tahapan pengerjaan saat ini, seluruh tampilan Role Admin diselesaikan lebih dulu. Halaman Register User akan dibangun pada tahap berikutnya."
                )
                .setPositiveButton("Mengerti", null)
                .show()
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
                startActivity(Intent(this, NonAdminPreviewActivity::class.java))
            }
        }
    }
}
