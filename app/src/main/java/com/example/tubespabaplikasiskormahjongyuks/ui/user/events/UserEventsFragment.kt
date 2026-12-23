package com.example.tubespabaplikasiskormahjongyuks.ui.user.events

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentUserEventsBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserMainActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.user.detail.UserEventDetailActivity
import kotlinx.coroutines.launch

class UserEventsFragment : Fragment() {

    private var _binding: FragmentUserEventsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: UserViewModel by activityViewModels()
    private lateinit var eventAdapter: UserEventAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentUserEventsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        eventAdapter = UserEventAdapter(
            onOpenLeaderboard = { ev ->
                (activity as? UserMainActivity)?.openEventDetail(
                    eventId = ev.id,
                    initialSection = UserEventDetailActivity.SECTION_LEADERBOARD,
                )
            },
            onOpenScores = { ev ->
                (activity as? UserMainActivity)?.openEventDetail(
                    eventId = ev.id,
                    initialSection = UserEventDetailActivity.SECTION_SCORES,
                )
            },
        )
        binding.rvUserEvents.layoutManager = LinearLayoutManager(requireContext())
        binding.rvUserEvents.adapter = eventAdapter

        binding.etUserSearchEvent.doAfterTextChanged { text ->
            val q = text?.toString().orEmpty()
            if (viewModel.uiState.value.eventSearchQuery != q) {
                viewModel.onEventSearchChange(q)
            }
        }

        binding.cgUserEventStatus.setOnCheckedStateChangeListener { _, checkedIds ->
            val status = when (checkedIds.firstOrNull()) {
                R.id.chipUserOngoing -> EventStatus.ONGOING
                R.id.chipUserUpcoming -> EventStatus.UPCOMING
                R.id.chipUserFinished -> EventStatus.FINISHED
                else -> null
            }
            viewModel.onEventStatusFilterChange(status)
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
        val user = state.currentUser
        if (state.isGuest) {
            binding.tvUserGreetingName.text = "Pengunjung Mahjongyuks"
            binding.tvUserRoleSubtitle.text = "Mode Tamu · Akses Baca Jadwal & Skor"
            binding.tvUserRoleBadge.text = "Guest"
        } else {
            binding.tvUserGreetingName.text = user?.name ?: "Pemain Mahjongyuks"
            binding.tvUserRoleSubtitle.text = "Jadwal & Hasil Turnamen Hong Kong Style"
            binding.tvUserRoleBadge.text = "Member"
        }

        binding.chipUserAll.text = "Semua (${state.events.size})"
        binding.chipUserOngoing.text =
            "Berlangsung (${state.events.count { it.status == EventStatus.ONGOING }})"
        binding.chipUserUpcoming.text =
            "Akan Datang (${state.events.count { it.status == EventStatus.UPCOMING }})"
        binding.chipUserFinished.text =
            "Selesai (${state.events.count { it.status == EventStatus.FINISHED }})"

        when (state.dataMode) {
            UiDataMode.LOADING -> {
                binding.rvUserEvents.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = true
                binding.stateView.cardError.isVisible = false
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvLoadingTitle.text = "Memuat jadwal turnamen Mahjongyuks..."
            }
            UiDataMode.ERROR -> {
                binding.rvUserEvents.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = false
                binding.stateView.cardError.isVisible = true
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvErrorTitle.text = "Jadwal Event Tidak Dapat Dimuat"
                binding.stateView.tvErrorDesc.text =
                    "Terjadi gangguan saat mengambil jadwal pertandingan. Silakan muat ulang."
            }
            UiDataMode.NORMAL -> {
                val filtered = state.filteredEvents
                if (filtered.isEmpty()) {
                    binding.rvUserEvents.isVisible = false
                    binding.stateView.layoutStateRoot.isVisible = true
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = true

                    val hasFilter =
                        state.eventSearchQuery.isNotBlank() || state.eventStatusFilter != null
                    binding.stateView.tvEmptyTitle.text =
                        if (hasFilter) "Event Tidak Ditemukan" else "Belum Ada Jadwal Event"
                    binding.stateView.tvEmptyDesc.text =
                        if (hasFilter) "Tidak ada turnamen yang cocok dengan kata kunci atau filter status saat ini."
                        else "Panitia belum mempublikasikan jadwal pertandingan baru."
                    binding.stateView.btnEmptyAction.isVisible = hasFilter
                    binding.stateView.btnEmptyAction.text = "Reset Pencarian"
                    binding.stateView.btnEmptyAction.setOnClickListener {
                        binding.etUserSearchEvent.setText("")
                        binding.chipUserAll.isChecked = true
                        viewModel.onEventSearchChange("")
                        viewModel.onEventStatusFilterChange(null)
                    }
                } else {
                    binding.stateView.layoutStateRoot.isVisible = false
                    binding.rvUserEvents.isVisible = true
                    val rows = filtered.map { ev ->
                        val evPlayers = state.allPlayers.filter { it.eventId == ev.id }
                        UserEventItemUi(
                            event = ev,
                            playerCount = evPlayers.size,
                            tableCount = evPlayers.map { it.tableNumber }.distinct().size,
                            roundCount = state.allRounds.count { it.eventId == ev.id },
                        )
                    }
                    eventAdapter.submitList(rows)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
