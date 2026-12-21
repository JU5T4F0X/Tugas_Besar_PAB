package com.example.tubespabaplikasiskormahjongyuks.ui.auth

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.tubespabaplikasiskormahjongyuks.databinding.ActivityNonAdminPreviewBinding

class NonAdminPreviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNonAdminPreviewBinding
    private val authViewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNonAdminPreviewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val user = authViewModel.currentUser.value
        binding.tvRoleTitle.text = "Masuk sebagai ${user?.role?.label ?: "Pengguna"}"
        binding.tvAccountEmail.text = "Akun: ${user?.email ?: "-"}"

        binding.btnBackLogin.setOnClickListener {
            authViewModel.logout()
            finish()
        }
    }
}
