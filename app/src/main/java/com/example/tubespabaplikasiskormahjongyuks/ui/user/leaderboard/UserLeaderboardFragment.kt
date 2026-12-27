package com.example.tubespabaplikasiskormahjongyuks.ui.user.leaderboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentUserLeaderboardBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemHomeRowBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserViewModel
import kotlinx.coroutines.launch

/**
 * Halaman Papan Peringkat Global Komunitas:
 * Menampilkan akumulasi poin pemain dari seluruh event yang diikuti.
 * Untuk peringkat khusus 1 event, pengguna membuka Detail Event dari tab Jadwal.
 */
class UserLeaderboardFragment : Fragment() {

    private var _binding: FragmentUserLeaderboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: UserViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentUserLeaderboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.etUserLbSearch.doAfterTextChanged { text ->
            val q = text?.toString().orEmpty()
            if (viewModel.uiState.value.leaderboardSearchQuery != q) {
                viewModel.onLeaderboardSearchChange(q)
            }
        }

        binding.stateView.btnRetry.setOnClickListener {
            viewModel.retryDataLoad()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun render(state: UserUiState) {
        val totalUniquePlayers = state.allPlayers
            .map { it.playerName.trim().lowercase() }
            .distinct()
            .size
        val hasPlayers = totalUniquePlayers > 0

        binding.tvGlobalSummary.isVisible = state.dataMode == UiDataMode.NORMAL && state.events.isNotEmpty()
        binding.tvGlobalSummary.text =
            "Akumulasi ${state.events.size} Event   ·   $totalUniquePlayers Pemain   ·   ${state.allRounds.size} Ronde"
        binding.tilUserLbSearch.isVisible = hasPlayers && state.dataMode == UiDataMode.NORMAL

        when (state.dataMode) {
            UiDataMode.LOADING -> {
                binding.layoutLbContent.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = true
                binding.stateView.cardError.isVisible = false
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvLoadingTitle.text = "Memuat papan peringkat global..."
            }
            UiDataMode.ERROR -> {
                binding.layoutLbContent.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = false
                binding.stateView.cardError.isVisible = true
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvErrorTitle.text = "Papan Peringkat Gagal Dimuat"
                binding.stateView.tvErrorDesc.text =
                    "Terjadi kendala saat mengambil data skor pemain."
            }
            UiDataMode.NORMAL -> {
                val standings = state.globalLeaderboard
                if (standings.isEmpty()) {
                    binding.layoutLbContent.isVisible = false
                    binding.stateView.layoutStateRoot.isVisible = true
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = true

                    val searching = state.leaderboardSearchQuery.isNotBlank()
                    binding.stateView.tvEmptyTitle.text =
                        if (searching) "Pemain Tidak Ditemukan" else "Belum Ada Data Peringkat"
                    binding.stateView.tvEmptyDesc.text =
                        if (searching) {
                            "Tidak ditemukan pemain bernama \"${state.leaderboardSearchQuery}\" di peringkat global."
                        } else {
                            "Peringkat keseluruhan akan tampil setelah panitia mendaftarkan pemain pada event."
                        }
                    binding.stateView.btnEmptyAction.isVisible = searching
                    binding.stateView.btnEmptyAction.text = "Bersihkan Pencarian"
                    binding.stateView.btnEmptyAction.setOnClickListener {
                        binding.etUserLbSearch.setText("")
                        viewModel.onLeaderboardSearchChange("")
                    }
                    return
                }

                binding.stateView.layoutStateRoot.isVisible = false
                binding.layoutLbContent.isVisible = true

                val leader = standings.first()
                binding.cardLeaderHighlight.isVisible = state.leaderboardSearchQuery.isBlank()
                binding.tvLeaderWind.text = "#1"
                binding.tvLeaderName.text = leader.playerName
                binding.tvLeaderTable.text =
                    "${leader.eventsPlayed} Event diikuti · ${leader.roundsWon} kali menang ronde"
                binding.tvLeaderScore.text =
                    if (leader.totalScore > 0) "+${leader.totalScore}" else "0"

                val currentName = state.currentUser?.name.orEmpty()
                val container = binding.containerUserLbRows
                container.removeAllViews()

                standings.forEach { entry ->
                    val row = ItemHomeRowBinding.inflate(layoutInflater, container, false)
                    row.tvBadgeLeft.text = "${entry.rank}"
                    row.tvBadgeLeft.setBackgroundResource(
                        if (entry.rank == 1) R.drawable.bg_wind_tile_gold else R.drawable.bg_wind_tile
                    )
                    val isMe = currentName.isNotBlank() &&
                        entry.playerName.equals(currentName, ignoreCase = true)
                    row.tvRowTitle.text =
                        if (isMe) "${entry.playerName} (Anda)" else entry.playerName
                    row.tvRowSubtitle.text =
                        "${entry.eventsPlayed} Event · ${entry.roundsWon} menang ronde"

                    val sc = entry.totalScore
                    row.tvRowScore.text = if (sc > 0) "+$sc" else "0"
                    row.tvRowScore.setTextColor(
                        ContextCompat.getColor(
                            requireContext(),
                            if (sc > 0) R.color.jade else R.color.ink_muted,
                        )
                    )
                    container.addView(row.root)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
