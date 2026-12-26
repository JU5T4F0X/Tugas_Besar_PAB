package com.example.tubespabaplikasiskormahjongyuks.ui.user.detail

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.databinding.ActivityUserEventDetailBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemHomeRowBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemSeatRowBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemTableCardBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.common.ImageLoaderHelper
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.user.UserViewModel
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

/**
 * Halaman Detail Event, Leaderboard (dengan pencarian pemain), Riwayat Skor Ronde, & Pembagian Meja
 * dalam mode Read-Only untuk Pemain Terdaftar (User) maupun Pengunjung (Guest).
 */
class UserEventDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserEventDetailBinding
    private val viewModel: UserViewModel by viewModels()
    private lateinit var roundAdapter: UserRoundAdapter

    private var activeSection: Int = SECTION_LEADERBOARD
    private var selectedTableFilter: Int? = null
    private var localPlayerSearch: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserEventDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, -1L)
        if (eventId != -1L) {
            viewModel.selectEvent(eventId)
        }
        activeSection = intent.getIntExtra(EXTRA_INITIAL_SECTION, SECTION_LEADERBOARD)

        roundAdapter = UserRoundAdapter()
        binding.rvDetailRounds.layoutManager = LinearLayoutManager(this)
        binding.rvDetailRounds.adapter = roundAdapter

        binding.btnDetailBack.setOnClickListener { finish() }

        val initialBtnId = when (activeSection) {
            SECTION_SCORES -> R.id.btnSectionScores
            SECTION_TABLES -> R.id.btnSectionTables
            else -> R.id.btnSectionLeaderboard
        }
        binding.toggleDetailSection.check(initialBtnId)

        binding.toggleDetailSection.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                activeSection = when (checkedId) {
                    R.id.btnSectionScores -> SECTION_SCORES
                    R.id.btnSectionTables -> SECTION_TABLES
                    else -> SECTION_LEADERBOARD
                }
                render(viewModel.uiState.value)
            }
        }

        binding.etDetailSearchPlayer.doAfterTextChanged { text ->
            localPlayerSearch = text?.toString().orEmpty()
            render(viewModel.uiState.value)
        }

        binding.stateView.btnRetry.setOnClickListener {
            viewModel.retryDataLoad()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun render(state: UserUiState) {
        val event = state.selectedEvent
        if (event == null) {
            hideAllSections()
            binding.tilDetailSearchPlayer.isVisible = false
            binding.scrollRoundTableFilter.isVisible = false
            binding.stateView.layoutStateRoot.isVisible = true
            when (state.dataMode) {
                UiDataMode.LOADING -> {
                    binding.stateView.cardLoading.isVisible = true
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = false
                    binding.stateView.tvLoadingTitle.text = "Memuat detail turnamen dan skor ronde..."
                }
                UiDataMode.ERROR -> {
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = true
                    binding.stateView.cardEmpty.isVisible = false
                    binding.stateView.tvErrorTitle.text = "Gagal Memuat Detail Turnamen"
                    binding.stateView.tvErrorDesc.text = "Data skor dan papan peringkat belum dapat diambil."
                }
                UiDataMode.NORMAL -> {
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = true
                    binding.stateView.tvEmptyTitle.text = "Event Tidak Ditemukan"
                    binding.stateView.tvEmptyDesc.text = "Jadwal turnamen yang dipilih sudah tidak tersedia."
                    binding.stateView.btnEmptyAction.isVisible = true
                    binding.stateView.btnEmptyAction.text = "Kembali"
                    binding.stateView.btnEmptyAction.setOnClickListener { finish() }
                }
            }
            return
        }

        val hasBanner = ImageLoaderHelper.loadUriInto(binding.ivDetailBanner, event.bannerUri)
        binding.cardDetailBanner.isVisible = hasBanner

        binding.tvDetailTitle.text = event.title
        binding.tvDetailStatus.text = event.status.label
        binding.tvDetailStatus.setBackgroundResource(
            when (event.status) {
                EventStatus.ONGOING -> R.drawable.bg_tag_gold
                EventStatus.UPCOMING -> R.drawable.bg_tag_jade
                EventStatus.FINISHED -> R.drawable.bg_tag_subtle
            }
        )
        binding.tvDetailStatus.setTextColor(
            ContextCompat.getColor(
                this,
                when (event.status) {
                    EventStatus.ONGOING -> R.color.gold_deep
                    EventStatus.UPCOMING -> R.color.jade_deep
                    EventStatus.FINISHED -> R.color.ink_muted
                }
            )
        )
        binding.tvDetailMeta.text =
            "${event.scheduleLabel} · ${event.location}\nAturan HKOS: Minimal ${event.minFan} Fan, Limit ${event.maxFan} Fan"

        val evPlayers = state.allPlayers.filter { it.eventId == event.id }
        val evRounds = state.allRounds.filter { it.eventId == event.id }
        val totalTables = event.effectiveTableCount(evPlayers)
        val tableNumbers = (1..totalTables).toList()

        binding.tvDetailCounters.text =
            "$totalTables Meja   ·   ${evPlayers.size}/${totalTables * 4} Pemain   ·   ${evRounds.size} Ronde"

        binding.tilDetailSearchPlayer.isVisible =
            activeSection == SECTION_LEADERBOARD && state.dataMode == UiDataMode.NORMAL
        binding.scrollRoundTableFilter.isVisible =
            activeSection == SECTION_SCORES && state.dataMode == UiDataMode.NORMAL && tableNumbers.size > 1

        when (state.dataMode) {
            UiDataMode.LOADING -> {
                hideAllSections()
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = true
                binding.stateView.cardError.isVisible = false
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvLoadingTitle.text = "Memuat detail klasemen dan riwayat skor..."
            }
            UiDataMode.ERROR -> {
                hideAllSections()
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = false
                binding.stateView.cardError.isVisible = true
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvErrorTitle.text = "Gagal Memuat Detail Turnamen"
                binding.stateView.tvErrorDesc.text = "Data skor dan papan peringkat belum dapat diambil."
            }
            UiDataMode.NORMAL -> {
                when (activeSection) {
                    SECTION_LEADERBOARD -> renderLeaderboardSection(state, evPlayers)
                    SECTION_SCORES -> renderScoresSection(evPlayers, evRounds, tableNumbers)
                    SECTION_TABLES -> renderTablesSection(state, evPlayers, evRounds, totalTables)
                }
            }
        }
    }

    private fun hideAllSections() {
        binding.cardDetailLeaderboard.isVisible = false
        binding.rvDetailRounds.isVisible = false
        binding.containerDetailTables.isVisible = false
    }

    private fun renderLeaderboardSection(state: UserUiState, evPlayers: List<EventPlayer>) {
        binding.rvDetailRounds.isVisible = false
        binding.containerDetailTables.isVisible = false

        val query = localPlayerSearch.trim()
        val ranked = evPlayers
            .sortedWith(compareByDescending<EventPlayer> { it.totalScore }.thenBy { it.playerName })
            .filter { query.isEmpty() || it.playerName.contains(query, ignoreCase = true) }

        if (ranked.isEmpty()) {
            binding.cardDetailLeaderboard.isVisible = false
            binding.stateView.layoutStateRoot.isVisible = true
            binding.stateView.cardLoading.isVisible = false
            binding.stateView.cardError.isVisible = false
            binding.stateView.cardEmpty.isVisible = true

            val searching = query.isNotEmpty()
            binding.stateView.tvEmptyTitle.text =
                if (searching) "Pemain Tidak Ditemukan" else "Belum Ada Klasemen Pemain"
            binding.stateView.tvEmptyDesc.text =
                if (searching) "Tidak ditemukan pemain dengan nama \"$query\" pada turnamen ini."
                else "Panitia belum mendaftarkan peserta ke dalam meja pertandingan."
            binding.stateView.btnEmptyAction.isVisible = searching
            binding.stateView.btnEmptyAction.text = "Hapus Pencarian"
            binding.stateView.btnEmptyAction.setOnClickListener {
                binding.etDetailSearchPlayer.setText("")
            }
            return
        }

        binding.stateView.layoutStateRoot.isVisible = false
        binding.cardDetailLeaderboard.isVisible = true

        val currentName = if (!state.isGuest) state.currentUser?.name.orEmpty() else ""
        val container = binding.containerDetailLeaderboard
        container.removeAllViews()

        ranked.forEachIndexed { idx, player ->
            val row = ItemHomeRowBinding.inflate(layoutInflater, container, false)
            row.tvBadgeLeft.text = "${idx + 1}"
            row.tvBadgeLeft.setBackgroundResource(
                if (idx == 0) R.drawable.bg_wind_tile_gold else R.drawable.bg_wind_tile
            )
            val isMe = currentName.isNotBlank() && player.playerName.equals(currentName, ignoreCase = true)
            row.tvRowTitle.text = if (isMe) "${player.playerName} (Anda)" else player.playerName
            row.tvRowSubtitle.text =
                "Meja ${player.tableNumber} · Kursi ${player.seatWind.kanji} ${player.seatWind.apiValue}"

            val sc = player.totalScore
            row.tvRowScore.text = if (sc > 0) "+$sc" else "$sc"
            row.tvRowScore.setTextColor(
                ContextCompat.getColor(
                    this,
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

    private fun renderScoresSection(
        evPlayers: List<EventPlayer>,
        evRounds: List<com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore>,
        tableNumbers: List<Int>,
    ) {
        binding.cardDetailLeaderboard.isVisible = false
        binding.containerDetailTables.isVisible = false

        if (tableNumbers.size > 1) {
            val cg = binding.cgRoundTableFilter
            cg.removeAllViews()
            val allChip = Chip(this).apply {
                text = "Semua Meja"
                isCheckable = true
                isChecked = selectedTableFilter == null
                setOnClickListener {
                    selectedTableFilter = null
                    render(viewModel.uiState.value)
                }
            }
            cg.addView(allChip)
            tableNumbers.forEach { tableNum ->
                val chip = Chip(this).apply {
                    text = "Meja $tableNum"
                    isCheckable = true
                    isChecked = selectedTableFilter == tableNum
                    setOnClickListener {
                        selectedTableFilter = tableNum
                        render(viewModel.uiState.value)
                    }
                }
                cg.addView(chip)
            }
        }

        val filteredRounds = evRounds.filter {
            selectedTableFilter == null || it.tableNumber == selectedTableFilter
        }

        if (filteredRounds.isEmpty()) {
            binding.rvDetailRounds.isVisible = false
            binding.stateView.layoutStateRoot.isVisible = true
            binding.stateView.cardLoading.isVisible = false
            binding.stateView.cardError.isVisible = false
            binding.stateView.cardEmpty.isVisible = true
            binding.stateView.tvEmptyTitle.text = "Belum Ada Skor Ronde Tercatat"
            binding.stateView.tvEmptyDesc.text =
                "Panitia belum menginput hasil ronde untuk pilihan meja saat ini."
            binding.stateView.btnEmptyAction.isVisible = selectedTableFilter != null
            binding.stateView.btnEmptyAction.text = "Tampilkan Semua Meja"
            binding.stateView.btnEmptyAction.setOnClickListener {
                selectedTableFilter = null
                render(viewModel.uiState.value)
            }
            return
        }

        binding.stateView.layoutStateRoot.isVisible = false
        binding.rvDetailRounds.isVisible = true
        roundAdapter.submitData(filteredRounds, evPlayers.associateBy { it.id })
    }

    private fun renderTablesSection(
        state: UserUiState,
        evPlayers: List<EventPlayer>,
        evRounds: List<com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore>,
        totalTables: Int,
    ) {
        binding.cardDetailLeaderboard.isVisible = false
        binding.rvDetailRounds.isVisible = false
        binding.stateView.layoutStateRoot.isVisible = false
        binding.containerDetailTables.isVisible = true

        val grouped = evPlayers.groupBy { it.tableNumber }
        val currentName = if (!state.isGuest) state.currentUser?.name.orEmpty() else ""
        val container = binding.containerDetailTables
        container.removeAllViews()

        for (tableNum in 1..totalTables) {
            val tablePlayers = grouped[tableNum].orEmpty()
            val tableRoundCount = evRounds.count { it.tableNumber == tableNum }
            val card = ItemTableCardBinding.inflate(layoutInflater, container, false)
            card.cardTableRoot.strokeColor = ContextCompat.getColor(
                this,
                if (tablePlayers.size == 4) R.color.gold else R.color.line_soft,
            )
            card.tvTableTitle.text = "Meja $tableNum"
            card.tvTableSeatCount.text =
                "${tablePlayers.size} / 4 kursi terisi · $tableRoundCount ronde selesai"
            card.btnScoreTable.isVisible = false

            val byWind = tablePlayers.associateBy { it.seatWind }
            SeatWind.entries.forEach { wind ->
                val seat = ItemSeatRowBinding.inflate(layoutInflater, card.containerSeats, false)
                seat.tvWindKanji.text = wind.kanji
                seat.tvWindKanji.setBackgroundResource(
                    if (wind == SeatWind.EAST) R.drawable.bg_wind_tile_gold else R.drawable.bg_wind_tile
                )
                seat.btnEditSeat.isVisible = false
                seat.btnDeleteSeat.isVisible = false

                val occupant = byWind[wind]
                if (occupant != null) {
                    val isMe = currentName.isNotBlank() &&
                        occupant.playerName.equals(currentName, ignoreCase = true)
                    seat.tvSeatPlayerName.text =
                        if (isMe) "${occupant.playerName} (Anda)" else occupant.playerName
                    seat.tvSeatWindLabel.text = wind.labelId
                    val sc = occupant.totalScore
                    seat.tvSeatScore.text = if (sc > 0) "+$sc" else "$sc"
                    seat.tvSeatScore.setTextColor(
                        ContextCompat.getColor(
                            this,
                            when {
                                sc > 0 -> R.color.jade
                                sc < 0 -> R.color.error_red
                                else -> R.color.ink_muted
                            }
                        )
                    )
                } else {
                    seat.tvSeatPlayerName.text = "Kursi ${wind.labelId} belum terisi"
                    seat.tvSeatPlayerName.setTextColor(ContextCompat.getColor(this, R.color.ink_muted))
                    seat.tvSeatWindLabel.text = "Menunggu penempatan panitia"
                    seat.tvSeatScore.text = "-"
                    seat.tvSeatScore.setTextColor(ContextCompat.getColor(this, R.color.ink_muted))
                }
                card.containerSeats.addView(seat.root)
            }
            container.addView(card.root)
        }
    }

    companion object {
        const val EXTRA_EVENT_ID = "extra_event_id"
        const val EXTRA_INITIAL_SECTION = "extra_initial_section"
        const val SECTION_LEADERBOARD = 0
        const val SECTION_SCORES = 1
        const val SECTION_TABLES = 2
    }
}
