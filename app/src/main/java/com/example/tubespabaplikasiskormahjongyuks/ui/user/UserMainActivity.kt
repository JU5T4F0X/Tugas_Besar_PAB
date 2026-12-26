package com.example.tubespabaplikasiskormahjongyuks.ui.user

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.databinding.ActivityUserMainBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.auth.RegisterActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.user.detail.UserEventDetailActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.user.events.UserEventsFragment
import com.example.tubespabaplikasiskormahjongyuks.ui.user.leaderboard.UserLeaderboardFragment
import com.example.tubespabaplikasiskormahjongyuks.ui.user.profile.UserProfileFragment
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Activity utama untuk Pemain Terdaftar (User) dan Pengunjung (Guest).
 * Menyediakan akses baca (Read-Only) ke jadwal event, skor ronde HKOS, leaderboard, serta profil akun.
 */
class UserMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserMainBinding
    private val viewModel: UserViewModel by viewModels()
    private var renderedTab: UserTab? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.bottomNavUser.setOnItemSelectedListener { item ->
            val targetTab = when (item.itemId) {
                R.id.nav_user_events -> UserTab.EVENTS
                R.id.nav_user_leaderboard -> UserTab.LEADERBOARD
                R.id.nav_user_profile -> UserTab.PROFILE
                else -> UserTab.EVENTS
            }
            if (viewModel.uiState.value.activeTab != targetTab) {
                viewModel.selectTab(targetTab)
            }
            showTabFragment(targetTab)
            true
        }

        observeState()
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (renderedTab != state.activeTab) {
                        showTabFragment(state.activeTab)
                        val itemId = when (state.activeTab) {
                            UserTab.EVENTS -> R.id.nav_user_events
                            UserTab.LEADERBOARD -> R.id.nav_user_leaderboard
                            UserTab.PROFILE -> R.id.nav_user_profile
                        }
                        if (binding.bottomNavUser.selectedItemId != itemId) {
                            binding.bottomNavUser.selectedItemId = itemId
                        }
                    }

                    val msg = state.snackbarMessage
                    if (msg != null) {
                        Snackbar.make(binding.rootUserContainer, msg, Snackbar.LENGTH_SHORT)
                            .setAnchorView(binding.bottomNavUser)
                            .show()
                        viewModel.consumeSnackbar()
                    }
                }
            }
        }
    }

    private fun showTabFragment(tab: UserTab) {
        if (renderedTab == tab && supportFragmentManager.findFragmentById(R.id.userFragmentContainer) != null) {
            return
        }
        renderedTab = tab
        val fragment: Fragment = when (tab) {
            UserTab.EVENTS -> UserEventsFragment()
            UserTab.LEADERBOARD -> UserLeaderboardFragment()
            UserTab.PROFILE -> UserProfileFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.userFragmentContainer, fragment)
            .commit()
    }

    fun openEventDetail(eventId: Long, initialSection: Int = UserEventDetailActivity.SECTION_LEADERBOARD) {
        val intent = Intent(this, UserEventDetailActivity::class.java).apply {
            putExtra(UserEventDetailActivity.EXTRA_EVENT_ID, eventId)
            putExtra(UserEventDetailActivity.EXTRA_INITIAL_SECTION, initialSection)
        }
        startActivity(intent)
    }

    fun returnToLogin() {
        lifecycleScope.launch {
            viewModel.logoutSession()
            finish()
        }
    }

    fun openRegisterFromGuest() {
        lifecycleScope.launch {
            viewModel.logoutSession()
            startActivity(Intent(this@UserMainActivity, RegisterActivity::class.java))
            finish()
        }
    }
}
