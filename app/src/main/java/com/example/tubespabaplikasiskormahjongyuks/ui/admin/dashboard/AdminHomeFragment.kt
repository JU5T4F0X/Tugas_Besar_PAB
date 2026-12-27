package com.example.tubespabaplikasiskormahjongyuks.ui.admin.dashboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentAdminHomeBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemDashboardMonitoredEventBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemHomeRowBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminMainActivity
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.PlayersSubView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class AdminHomeFragment : Fragment() {

    private var _binding: FragmentAdminHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdminHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnHeaderLogout.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar dari Akun Admin?")
                .setMessage("Sesi lokal akan ditutup dan kembali ke halaman Login utama.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Keluar") { _, _ ->
                    (activity as? AdminMainActivity)?.performAdminLogout()
                }
                .show()
        }

        binding.btnQuickEvent.setOnClickListener {
            viewModel.openCreateEventForm(switchToEventsTab = true)
        }
        binding.btnQuickPlayer.setOnClickListener {
            val focusEv = viewModel.uiState.value.monitoredDashboardEvents.firstOrNull()
            if (focusEv != null) {
                viewModel.selectEvent(focusEv.id)
                viewModel.openAddPlayerForm(switchToPlayersTab = true)
            } else {
                viewModel.openCreateEventForm(switchToEventsTab = true)
            }
        }
        binding.stateView.btnRetry.setOnClickListener {
            viewModel.retryDataLoad()
        }
        binding.stateView.btnEmptyAction.setOnClickListener {
            viewModel.openCreateEventForm(switchToEventsTab = true)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun render(state: AdminUiState) {
        val activeEventsAll = state.events.filter { it.status != EventStatus.FINISHED }
        val activeTablesCount = activeEventsAll.sumOf { ev ->
            ev.effectiveTableCount(state.allPlayers.filter { it.eventId == ev.id })
        }

        binding.tvAdminName.text = state.currentUser?.name ?: "Panitia Mahjongyuks"
        binding.tvMetricEvents.text = activeEventsAll.size.toString()
        binding.tvMetricTables.text = activeTablesCount.toString()
        binding.tvMetricRounds.text = state.allRounds.count { r ->
            activeEventsAll.any { it.id == r.eventId }
        }.toString()

        when (state.dataMode) {
            UiDataMode.LOADING -> {
                binding.layoutNormalContent.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = true
                binding.stateView.cardError.isVisible = false
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvLoadingTitle.text = "Memuat ringkasan turnamen dan skor meja..."
            }
            UiDataMode.ERROR -> {
                binding.layoutNormalContent.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = false
                binding.stateView.cardError.isVisible = true
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvErrorTitle.text = "Gagal Memuat Ringkasan Operasional"
                binding.stateView.tvErrorDesc.text = "Koneksi terputus. Periksa jaringan lalu muat ulang data meja."
            }
            UiDataMode.NORMAL -> {
                if (state.events.isEmpty()) {
                    binding.layoutNormalContent.isVisible = false
                    binding.stateView.layoutStateRoot.isVisible = true
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = true
                    binding.stateView.tvEmptyTitle.text = "Belum Ada Event Terjadwal"
                    binding.stateView.tvEmptyDesc.text =
                        "Buat event pertama untuk mulai membagi meja 4 mata angin dan mencatat skor HKOS."
                    binding.stateView.btnEmptyAction.text = "Buat Event Pertama"
                    return
                }

                binding.stateView.layoutStateRoot.isVisible = false
                binding.layoutNormalContent.isVisible = true

                val monitored = state.monitoredDashboardEvents
                binding.tvMonitoredCount.text = "${monitored.size} / 3 aktif"

                if (monitored.isEmpty()) {
                    binding.containerMonitoredEvents.isVisible = false
                    binding.cardNoActiveEvents.isVisible = true
                    binding.layoutActiveHighlights.isVisible = false
                    binding.btnQuickScore.setOnClickListener {
                        viewModel.openCreateEventForm(switchToEventsTab = true)
                    }
                    return
                }

                binding.cardNoActiveEvents.isVisible = false
                binding.containerMonitoredEvents.isVisible = true
                binding.layoutActiveHighlights.isVisible = true

                renderMonitoredEventCards(monitored, state)

                val primaryEvent = monitored.first()
                binding.btnQuickScore.setOnClickListener {
                    viewModel.openEventScoring(primaryEvent.id)
                }
                binding.btnSeeAllLeaderboard.setOnClickListener {
                    viewModel.openEventPlayers(primaryEvent.id, PlayersSubView.LEADERBOARD)
                }
                binding.btnSeeAllRounds.setOnClickListener {
                    viewModel.openEventScoring(primaryEvent.id)
                }

                binding.tvTopPlayersHeading.text = "Peringkat Teratas · ${primaryEvent.title}"
                binding.tvRecentRoundsHeading.text = "Log Skor Terbaru · ${primaryEvent.title}"

                val primaryPlayers = state.allPlayers
                    .filter { it.eventId == primaryEvent.id }
                    .sortedWith(compareByDescending<EventPlayer> { it.totalScore }.thenBy { it.playerName })
                val primaryRounds = state.allRounds.filter { it.eventId == primaryEvent.id }

                renderTopPlayers(primaryPlayers)
                renderRecentRounds(primaryPlayers, primaryRounds)
            }
        }
    }

    private fun renderMonitoredEventCards(monitored: List<MahjongEvent>, state: AdminUiState) {
        val container = binding.containerMonitoredEvents
        container.removeAllViews()
        val ctx = requireContext()

        monitored.forEach { ev ->
            val card = ItemDashboardMonitoredEventBinding.inflate(layoutInflater, container, false)
            val evPlayers = state.allPlayers.filter { it.eventId == ev.id }
            val evRounds = state.allRounds.filter { it.eventId == ev.id }
            val tableCount = ev.effectiveTableCount(evPlayers)

            card.cardMonitoredRoot.strokeColor = ContextCompat.getColor(
                ctx,
                if (ev.status == EventStatus.ONGOING) R.color.gold else R.color.line_soft,
            )
            card.tvMonitoredTitle.text = ev.title
            card.tvMonitoredStatus.text = ev.status.label
            card.tvMonitoredStatus.setBackgroundResource(
                if (ev.status == EventStatus.ONGOING) R.drawable.bg_tag_gold else R.drawable.bg_tag_jade
            )
            card.tvMonitoredStatus.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (ev.status == EventStatus.ONGOING) R.color.gold_deep else R.color.jade_deep,
                )
            )
            card.tvMonitoredMeta.text =
                "${ev.scheduleLabel} · ${ev.location} · ${ev.minFan}-${ev.maxFan} Fan"
            card.tvMonitoredSummary.text =
                "$tableCount Meja   ·   ${evPlayers.size}/${tableCount * 4} Pemain   ·   ${evRounds.size} Ronde"

            card.btnMonitoredPlayers.setOnClickListener {
                viewModel.openEventPlayers(ev.id, PlayersSubView.TABLES)
            }
            card.btnMonitoredScoring.setOnClickListener {
                viewModel.openEventScoring(ev.id)
            }
            container.addView(card.root)
        }
    }

    private fun renderTopPlayers(players: List<EventPlayer>) {
        val container = binding.containerTopPlayers
        container.removeAllViews()
        val top = players.take(3)
        if (top.isEmpty()) {
            container.addView(makeEmptyHint("Belum ada pemain terdaftar di event aktif ini."))
            return
        }
        top.forEachIndexed { idx, player ->
            val row = ItemHomeRowBinding.inflate(layoutInflater, container, false)
            row.tvBadgeLeft.text = "${idx + 1}"
            row.tvBadgeLeft.setBackgroundResource(
                if (idx == 0) R.drawable.bg_wind_tile_gold else R.drawable.bg_wind_tile
            )
            row.tvRowTitle.text = player.playerName
            row.tvRowSubtitle.text = "Meja ${player.tableNumber} · Kursi ${player.seatWind.kanji} ${player.seatWind.apiValue}"
            row.tvRowScore.text = if (player.totalScore > 0) "+${player.totalScore}" else "0"
            row.tvRowScore.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (player.totalScore > 0) R.color.jade else R.color.ink_muted,
                )
            )
            container.addView(row.root)
        }
    }

    private fun renderRecentRounds(players: List<EventPlayer>, rounds: List<MatchRoundScore>) {
        val container = binding.containerRecentRounds
        container.removeAllViews()
        val recent = rounds.take(4)
        if (recent.isEmpty()) {
            container.addView(makeEmptyHint("Belum ada ronde tercatat pada event aktif ini."))
            return
        }
        val playersMap = players.associateBy { it.id }
        recent.forEach { round ->
            val row = ItemHomeRowBinding.inflate(layoutInflater, container, false)
            row.tvBadgeLeft.text = round.windRound.kanji
            val winner = round.winnerPlayerId?.let { playersMap[it]?.playerName } ?: "Ronde Seri"
            val discarder = round.discarderPlayerId?.let { playersMap[it]?.playerName }
            row.tvRowTitle.text = winner
            row.tvRowSubtitle.text = when (round.winType) {
                WinType.ZIMO -> "Zimo · ${round.fanCount} Fan · Meja ${round.tableNumber} (#${round.roundNumber})"
                WinType.DISCARD -> "Discard dari ${discarder ?: "-"} · ${round.fanCount} Fan · Meja ${round.tableNumber}"
                WinType.DRAW -> "Seri (Draw) · Meja ${round.tableNumber} (#${round.roundNumber})"
            }
            row.tvRowScore.text = if (round.pointsDelta > 0) "+${round.pointsDelta}" else "0"
            row.tvRowScore.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (round.pointsDelta > 0) R.color.gold_deep else R.color.ink_muted
                )
            )
            container.addView(row.root)
        }
    }

    private fun makeEmptyHint(message: String): TextView = TextView(requireContext()).apply {
        text = message
        setPadding(40, 36, 40, 36)
        setTextColor(ContextCompat.getColor(requireContext(), R.color.ink_muted))
        textSize = 13f
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
