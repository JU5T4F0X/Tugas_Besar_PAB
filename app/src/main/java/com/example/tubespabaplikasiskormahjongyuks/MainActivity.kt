package com.example.tubespabaplikasiskormahjongyuks

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.dashboard.AdminDashboardScreen
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.login.AdminLoginScreen
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.TubesPABAplikasiSkorMahjongyuksTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TubesPABAplikasiSkorMahjongyuksTheme {
                // Sementara tanpa backend: login selalu sukses jika input valid.
                var loggedIn by rememberSaveable { mutableStateOf(false) }
                if (loggedIn) {
                    AdminDashboardScreen(onLogout = { loggedIn = false })
                } else {
                    AdminLoginScreen(onLoginSuccess = { loggedIn = true })
                }
            }
        }
    }
}
