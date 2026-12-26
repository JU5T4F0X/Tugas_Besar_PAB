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
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserMainActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.user.detail.UserEventDetailActivity
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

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
        val activeEvent = state.selectedEvent
        binding.scrollUserLbEvents.isVisible = state.events.isNotEmpty()
        binding.tilUserLbSearch.isVisible =
            activeEvent != null && state.dataMode == UiDataMode.NORMAL

        if (state.events.isEmpty() || activeEvent == null) {
            binding.layoutLbContent.isVisible = false
            binding.stateView.layoutStateRoot.isVisible = true
            binding.stateView.cardLoading.isVisible = false
            binding.stateView.cardError.isVisible = false
            binding.stateView.cardEmpty.isVisible = true
            binding.stateView.tvEmptyTitle.text = "Belum Ada Turnamen Terdaftar"
            binding.stateView.tvEmptyDesc.text =
                "Papan peringkat akan tampil setelah panitia menerbitkan jadwal pertandingan."
            binding.stateView.btnEmptyAction.isVisible = false
            return
        }

        renderEventChips(state, activeEvent.id)

        binding.btnOpenEventRounds.setOnClickListener {
            (activity as? UserMainActivity)?.openEventDetail(
                eventId = activeEvent.id,
                initialSection = UserEventDetailActivity.SECTION_SCORES,
            )
        }

        when (state.dataMode) {
            UiDataMode.LOADING -> {
                binding.layoutLbContent.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = true
                binding.stateView.cardError.isVisible = false
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvLoadingTitle.text = "Memuat papan peringkat turnamen..."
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
                val standings = state.leaderboardPlayers
                if (standings.isEmpty()) {
                    binding.layoutLbContent.isVisible = false
                    binding.stateView.layoutStateRoot.isVisible = true
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = true

                    val searching = state.leaderboardSearchQuery.isNotBlank()
                    binding.stateView.tvEmptyTitle.text =
                        if (searching) "Pemain Tidak Ditemukan" else "Belum Ada Pemain Terdaftar"
                    binding.stateView.tvEmptyDesc.text =
                        if (searching) "Tidak ditemukan peserta bernama \"${state.leaderboardSearchQuery}\" di ${activeEvent.title}."
                        else "Panitia belum menempatkan pemain ke meja untuk event ini."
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
                binding.tvLeaderWind.text = leader.seatWind.kanji
                binding.tvLeaderName.text = leader.playerName
                binding.tvLeaderTable.text =
                    "Meja ${leader.tableNumber} · Kursi ${leader.seatWind.labelId}"
                binding.tvLeaderScore.text =
                    if (leader.totalScore > 0) "+${leader.totalScore}" else "${leader.totalScore}"

                val currentName = if (!state.isGuest) state.currentUser?.name.orEmpty() else ""
                val container = binding.containerUserLbRows
                container.removeAllViews()

                standings.forEachIndexed { idx, player ->
                    val row = ItemHomeRowBinding.inflate(layoutInflater, container, false)
                    row.tvBadgeLeft.text = "${idx + 1}"
                    row.tvBadgeLeft.setBackgroundResource(
                        if (idx == 0) R.drawable.bg_wind_tile_gold else R.drawable.bg_wind_tile
                    )
                    val isMe = currentName.isNotBlank() &&
                        player.playerName.equals(currentName, ignoreCase = true)
                    row.tvRowTitle.text =
                        if (isMe) "${player.playerName} (Anda)" else player.playerName
                    row.tvRowSubtitle.text =
                        "Meja ${player.tableNumber} · Kursi ${player.seatWind.kanji} ${player.seatWind.apiValue}"

                    val sc = player.totalScore
                    row.tvRowScore.text = if (sc > 0) "+$sc" else "$sc"
                    row.tvRowScore.setTextColor(
                        ContextCompat.getColor(
                            requireContext(),
                            when {
                                sc > 0 -> R.color.jade
                                sc < 0 -> R.color.error_red
                                else -> R.color.ink_muted
                            }
                        )
                    )
                    container.addView(row.root)
                }
            }
        }
    }

    private fun renderEventChips(state: UserUiState, selectedId: Long) {
        val cg = binding.cgUserLbEvents
        cg.removeAllViews()
        state.events.forEach { ev ->
            val chip = Chip(requireContext()).apply {
                text = "${ev.title} (${ev.timeRangeLabel})"
                isCheckable = true
                isChecked = ev.id == selectedId
                setOnClickListener { viewModel.selectEvent(ev.id) }
            }
            cg.addView(chip)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
