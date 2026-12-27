package com.example.tubespabaplikasiskormahjongyuks.ui.admin

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.repository.InMemoryMahjongRepository
import com.example.tubespabaplikasiskormahjongyuks.databinding.ActivityAdminMainBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.dashboard.AdminHomeFragment
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.events.AdminEventsFragment
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.players.AdminPlayersFragment
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.profile.AdminProfileFragment
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.scoring.AdminScoringFragment
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Activity utama untuk Role Admin dengan BottomNavigationView (5 Fragment).
 */
class AdminMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminMainBinding
    private val viewModel: AdminViewModel by viewModels()
    private var renderedTab: AdminTab? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.bottomNavAdmin.setOnItemSelectedListener { item ->
            val targetTab = when (item.itemId) {
                R.id.nav_home -> AdminTab.HOME
                R.id.nav_events -> AdminTab.EVENTS
                R.id.nav_players -> AdminTab.PLAYERS
                R.id.nav_scoring -> AdminTab.SCORING
                R.id.nav_profile -> AdminTab.PROFILE
                else -> AdminTab.HOME
            }
            if (viewModel.uiState.value.activeTab != targetTab) {
                viewModel.selectTab(targetTab)
            }
            showTabFragment(targetTab)
            true
        }

        observeViewModel()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (renderedTab != state.activeTab) {
                        showTabFragment(state.activeTab)
                        val menuId = when (state.activeTab) {
                            AdminTab.HOME -> R.id.nav_home
                            AdminTab.EVENTS -> R.id.nav_events
                            AdminTab.PLAYERS -> R.id.nav_players
                            AdminTab.SCORING -> R.id.nav_scoring
                            AdminTab.PROFILE -> R.id.nav_profile
                        }
                        if (binding.bottomNavAdmin.selectedItemId != menuId) {
                            binding.bottomNavAdmin.selectedItemId = menuId
                        }
                    }

                    val message = state.snackbarMessage
                    if (message != null) {
                        Snackbar.make(binding.rootAdminContainer, message, Snackbar.LENGTH_SHORT)
                            .setAnchorView(binding.bottomNavAdmin)
                            .show()
                        viewModel.consumeSnackbar()
                    }
                }
            }
        }
    }

    private fun showTabFragment(tab: AdminTab) {
        if (renderedTab == tab && supportFragmentManager.findFragmentById(R.id.adminFragmentContainer) != null) {
            return
        }
        renderedTab = tab
        val fragment: Fragment = when (tab) {
            AdminTab.HOME -> AdminHomeFragment()
            AdminTab.EVENTS -> AdminEventsFragment()
            AdminTab.PLAYERS -> AdminPlayersFragment()
            AdminTab.SCORING -> AdminScoringFragment()
            AdminTab.PROFILE -> AdminProfileFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.adminFragmentContainer, fragment)
            .commit()
    }

    fun performAdminLogout() {
        lifecycleScope.launch {
            viewModel.logoutSession()
            finish()
        }
    }
}
