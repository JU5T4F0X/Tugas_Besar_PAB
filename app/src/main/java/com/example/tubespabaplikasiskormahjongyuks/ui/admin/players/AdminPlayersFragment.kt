package com.example.tubespabaplikasiskormahjongyuks.ui.admin.players

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Filter
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.databinding.DialogPlayerFormBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentAdminPlayersBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemHomeRowBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemSeatRowBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemTableCardBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminViewModel
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.PlayersSubView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class AdminPlayersFragment : Fragment() {

    private var _binding: FragmentAdminPlayersBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by activityViewModels()

    private var playerDialog: BottomSheetDialog? = null
    private var playerDialogBinding: DialogPlayerFormBinding? = null
    private var lastSuggestedCandidates: List<String> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdminPlayersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnAddPlayerTop.setOnClickListener {
            viewModel.openAddPlayerForm()
        }

        binding.toggleSubView.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                val target = if (checkedId == R.id.btnSubLeaderboard) {
                    PlayersSubView.LEADERBOARD
                } else {
                    PlayersSubView.TABLES
                }
                viewModel.setPlayersSubView(target)
            }
        }

        binding.etSearchLeaderboard.doAfterTextChanged { text ->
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

    private fun render(state: AdminUiState) {
        if (state.playerForm.isOpen && playerDialog == null) {
            showPlayerFormDialog()
        } else if (!state.playerForm.isOpen && playerDialog != null) {
            playerDialog?.dismiss()
            playerDialog = null
            playerDialogBinding = null
            lastSuggestedCandidates = emptyList()
        } else if (state.playerForm.isOpen) {
            syncPlayerDialogState(state)
        }

        val activeEvent = state.selectedEvent
        binding.btnAddPlayerTop.isVisible = activeEvent != null
        binding.scrollEvents.isVisible = state.events.isNotEmpty()
        binding.toggleSubView.isVisible = state.events.isNotEmpty()

        if (state.events.isEmpty() || activeEvent == null) {
            binding.layoutTablesSection.isVisible = false
            binding.cardLeaderboard.isVisible = false
            binding.tilSearchLeaderboard.isVisible = false
            binding.stateView.layoutStateRoot.isVisible = true
            binding.stateView.cardLoading.isVisible = false
            binding.stateView.cardError.isVisible = false
            binding.stateView.cardEmpty.isVisible = true
            binding.stateView.tvEmptyTitle.text = "Belum Ada Event untuk Dikelola"
            binding.stateView.tvEmptyDesc.text = "Buat event terlebih dahulu sebelum mendaftarkan pemain ke meja."
            binding.stateView.btnEmptyAction.text = "Buat Event"
            binding.stateView.btnEmptyAction.setOnClickListener {
                viewModel.openCreateEventForm(switchToEventsTab = true)
            }
            return
        }

        renderEventChips(state, activeEvent.id)

        val expectedBtn = if (state.playersSubView == PlayersSubView.LEADERBOARD) {
            R.id.btnSubLeaderboard
        } else {
            R.id.btnSubTables
        }
        if (binding.toggleSubView.checkedButtonId != expectedBtn) {
            binding.toggleSubView.check(expectedBtn)
        }

        binding.tilSearchLeaderboard.isVisible =
            state.playersSubView == PlayersSubView.LEADERBOARD && state.dataMode == UiDataMode.NORMAL

        when (state.dataMode) {
            UiDataMode.LOADING -> {
                binding.layoutTablesSection.isVisible = false
                binding.cardLeaderboard.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = true
                binding.stateView.cardError.isVisible = false
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvLoadingTitle.text = "Memuat pembagian meja dan klasemen..."
            }
            UiDataMode.ERROR -> {
                binding.layoutTablesSection.isVisible = false
                binding.cardLeaderboard.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = false
                binding.stateView.cardError.isVisible = true
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvErrorTitle.text = "Data Pemain Gagal Dimuat"
                binding.stateView.tvErrorDesc.text = "Terjadi kendala saat mengambil daftar pemain pada event ini."
            }
            UiDataMode.NORMAL -> {
                if (state.playersSubView == PlayersSubView.TABLES) {
                    binding.cardLeaderboard.isVisible = false
                    renderTablesView(state, activeEvent.id)
                } else {
                    binding.layoutTablesSection.isVisible = false
                    renderLeaderboardView(state)
                }
            }
        }
    }

    private fun renderEventChips(state: AdminUiState, selectedId: Long) {
        val group = binding.cgPlayerEvents
        group.removeAllViews()
        state.events.forEach { ev ->
            val chip = Chip(requireContext()).apply {
                text = "${ev.title} (${ev.timeRangeLabel})"
                isCheckable = true
                isChecked = ev.id == selectedId
                setOnClickListener { viewModel.selectEvent(ev.id) }
            }
            group.addView(chip)
        }
    }

    private fun renderTablesView(state: AdminUiState, eventId: Long) {
        val activeEvent = state.selectedEvent ?: return
        val totalTables = activeEvent.effectiveTableCount(state.selectedEventPlayers)
        val grouped = state.selectedEventPlayers.groupBy { it.tableNumber }

        binding.stateView.layoutStateRoot.isVisible = false
        binding.layoutTablesSection.isVisible = true

        val container = binding.containerTables
        container.removeAllViews()

        for (tableNum in 1..totalTables) {
            val tablePlayers = grouped[tableNum].orEmpty()
            val tableRounds = state.selectedEventRounds.count { it.tableNumber == tableNum }
            val card = ItemTableCardBinding.inflate(layoutInflater, container, false)
            val isFull = tablePlayers.size == 4
            card.cardTableRoot.strokeColor = ContextCompat.getColor(
                requireContext(),
                if (isFull) R.color.gold else R.color.line_soft,
            )
            card.tvTableTitle.text = "Meja $tableNum"
            card.tvTableSeatCount.text = if (isFull) {
                "4 / 4 kursi lengkap · Siap main ($tableRounds ronde tercatat)"
            } else {
                "${tablePlayers.size} / 4 kursi terisi · Tetapkan ${4 - tablePlayers.size} pemain lagi"
            }

            card.btnScoreTable.isVisible = true
            card.btnScoreTable.isEnabled = isFull
            card.btnScoreTable.alpha = if (isFull) 1.0f else 0.55f
            card.btnScoreTable.text = if (isFull) "Catat Skor" else "${tablePlayers.size}/4 Kursi"
            card.btnScoreTable.setOnClickListener {
                if (isFull) {
                    viewModel.openEventScoring(eventId, tableNum)
                }
            }

            val byWind = tablePlayers.associateBy { it.seatWind }
            SeatWind.entries.forEach { wind ->
                val seatRow = ItemSeatRowBinding.inflate(layoutInflater, card.containerSeats, false)
                seatRow.tvWindKanji.text = wind.kanji
                seatRow.tvWindKanji.setBackgroundResource(
                    if (wind == SeatWind.EAST) R.drawable.bg_wind_tile_gold else R.drawable.bg_wind_tile
                )
                val occupant = byWind[wind]
                if (occupant != null) {
                    seatRow.tvSeatPlayerName.text = occupant.playerName
                    seatRow.tvSeatWindLabel.text = wind.labelId
                    val sc = occupant.totalScore
                    seatRow.tvSeatScore.text = if (sc > 0) "+$sc" else "$sc"
                    seatRow.tvSeatScore.setTextColor(
                        ContextCompat.getColor(
                            requireContext(),
                            when {
                                sc > 0 -> R.color.jade
                                sc < 0 -> R.color.error_red
                                else -> R.color.ink_muted
                            }
                        )
                    )
                    seatRow.btnEditSeat.isVisible = true
                    seatRow.btnDeleteSeat.isVisible = true
                    seatRow.btnEditSeat.setOnClickListener { viewModel.openEditPlayerForm(occupant) }
                    seatRow.btnDeleteSeat.setOnClickListener { confirmDeletePlayer(occupant) }
                } else {
                    seatRow.tvSeatPlayerName.text = "Kursi ${wind.labelId} kosong"
                    seatRow.tvSeatPlayerName.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.ink_muted)
                    )
                    seatRow.tvSeatWindLabel.text = "Ketuk untuk menetapkan pemain ke Meja $tableNum"
                    seatRow.tvSeatScore.text = "+ Isi"
                    seatRow.tvSeatScore.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.jade)
                    )
                    seatRow.btnEditSeat.isVisible = false
                    seatRow.btnDeleteSeat.isVisible = false
                    seatRow.rowSeatRoot.setOnClickListener {
                        viewModel.openAddPlayerForm(suggestedTable = tableNum, suggestedWind = wind)
                    }
                }
                card.containerSeats.addView(seatRow.root)
            }
            container.addView(card.root)
        }

        val nextTable = (totalTables + 1).coerceAtMost(30)
        binding.btnOpenNewTable.isVisible = totalTables < 30
        binding.btnOpenNewTable.text = "Tambah Meja Baru (Meja $nextTable)"
        binding.btnOpenNewTable.setOnClickListener {
            viewModel.addTableToSelectedEvent()
        }
    }

    private fun renderLeaderboardView(state: AdminUiState) {
        val standings = state.leaderboardPlayers
        if (standings.isEmpty()) {
            binding.cardLeaderboard.isVisible = false
            binding.stateView.layoutStateRoot.isVisible = true
            binding.stateView.cardLoading.isVisible = false
            binding.stateView.cardError.isVisible = false
            binding.stateView.cardEmpty.isVisible = true

            val searching = state.leaderboardSearchQuery.isNotBlank()
            binding.stateView.tvEmptyTitle.text =
                if (searching) "Pemain Tidak Ditemukan" else "Leaderboard Belum Terisi"
            binding.stateView.tvEmptyDesc.text =
                if (searching) "Tidak ada pemain dengan nama \"${state.leaderboardSearchQuery}\" pada event ini."
                else "Daftarkan pemain terlebih dahulu agar papan peringkat terbentuk."
            binding.stateView.btnEmptyAction.text =
                if (searching) "Hapus Kata Kunci" else "Tambah Pemain"
            binding.stateView.btnEmptyAction.setOnClickListener {
                if (searching) {
                    binding.etSearchLeaderboard.setText("")
                    viewModel.onLeaderboardSearchChange("")
                } else {
                    viewModel.openAddPlayerForm(suggestedTable = 1, suggestedWind = SeatWind.EAST)
                }
            }
            return
        }

        binding.stateView.layoutStateRoot.isVisible = false
        binding.cardLeaderboard.isVisible = true

        val rowsContainer = binding.containerLeaderboardRows
        rowsContainer.removeAllViews()
        standings.forEachIndexed { idx, player ->
            val row = ItemHomeRowBinding.inflate(layoutInflater, rowsContainer, false)
            row.tvBadgeLeft.text = "${idx + 1}"
            row.tvBadgeLeft.setBackgroundResource(
                if (idx == 0) R.drawable.bg_wind_tile_gold else R.drawable.bg_wind_tile
            )
            row.tvRowTitle.text = player.playerName
            row.tvRowSubtitle.text = "Meja ${player.tableNumber} · Kursi ${player.seatWind.kanji} ${player.seatWind.apiValue}"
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
            row.root.setOnClickListener { viewModel.openEditPlayerForm(player) }
            rowsContainer.addView(row.root)
        }
    }

    private fun showPlayerFormDialog() {
        val form = viewModel.uiState.value.playerForm
        val dialog = BottomSheetDialog(requireContext())
        val db = DialogPlayerFormBinding.inflate(layoutInflater)
        dialog.setContentView(db.root)

        db.tvPlayerDialogTitle.text =
            if (form.editingId == null) "Daftarkan Pemain ke Meja" else "Ubah Kursi / Nama Pemain"
        db.btnSavePlayer.text =
            if (form.editingId == null) "Tempatkan Pemain" else "Simpan Kursi"
        db.etPlayerName.setDropDownBackgroundResource(R.color.pure_white)
        db.etPlayerName.setText(form.playerName, false)
        db.tvSelectedTable.text = "Meja ${form.tableNumber}"

        when (form.seatWind) {
            SeatWind.EAST -> db.chipEast.isChecked = true
            SeatWind.SOUTH -> db.chipSouth.isChecked = true
            SeatWind.WEST -> db.chipWest.isChecked = true
            SeatWind.NORTH -> db.chipNorth.isChecked = true
        }

        db.btnTableMinus.setOnClickListener {
            val cur = viewModel.uiState.value.playerForm.tableNumber
            if (cur > 1) {
                viewModel.updatePlayerForm { it.copy(tableNumber = cur - 1, errorMessage = null) }
            }
        }
        db.btnTablePlus.setOnClickListener {
            val stateSnap = viewModel.uiState.value
            val maxTable = (stateSnap.selectedEvent?.effectiveTableCount(stateSnap.selectedEventPlayers) ?: 1)
                .coerceAtMost(30)
            val cur = stateSnap.playerForm.tableNumber
            if (cur < maxTable) {
                viewModel.updatePlayerForm { it.copy(tableNumber = cur + 1, errorMessage = null) }
            }
        }
        db.cgSeatWind.setOnCheckedStateChangeListener { _, checkedIds ->
            val wind = when (checkedIds.firstOrNull()) {
                R.id.chipSouth -> SeatWind.SOUTH
                R.id.chipWest -> SeatWind.WEST
                R.id.chipNorth -> SeatWind.NORTH
                else -> SeatWind.EAST
            }
            viewModel.updatePlayerForm { it.copy(seatWind = wind, errorMessage = null) }
        }
        db.btnCancelPlayer.setOnClickListener {
            viewModel.dismissPlayerForm()
        }
        db.btnSavePlayer.setOnClickListener {
            viewModel.updatePlayerForm {
                it.copy(playerName = db.etPlayerName.text?.toString().orEmpty())
            }
            viewModel.savePlayer()
        }

        dialog.setOnDismissListener {
            playerDialog = null
            playerDialogBinding = null
            lastSuggestedCandidates = emptyList()
            if (viewModel.uiState.value.playerForm.isOpen) {
                viewModel.dismissPlayerForm()
            }
        }

        playerDialog = dialog
        playerDialogBinding = db
        lastSuggestedCandidates = emptyList()
        syncPlayerDialogState(viewModel.uiState.value)
        dialog.show()
    }

    private fun syncPlayerDialogState(state: AdminUiState) {
        val db = playerDialogBinding ?: return
        val form = state.playerForm
        val maxTables = state.selectedEvent?.effectiveTableCount(state.selectedEventPlayers) ?: 1
        db.tvSelectedTable.text = "Meja ${form.tableNumber}"
        db.tvTableRangeHint.text = "Pilih dari $maxTables meja event (maks. 4 kursi/meja)"
        db.tvPlayerFormError.text = form.errorMessage
        db.tvPlayerFormError.isVisible = form.errorMessage != null

        val seatedNamesLower = state.selectedEventPlayers
            .filter { it.id != form.editingId }
            .map { it.playerName.trim().lowercase() }
            .toSet()

        val candidateMap = linkedMapOf<String, String>()
        state.registeredUsers.forEach { user ->
            val clean = user.name.trim()
            val key = clean.lowercase()
            if (clean.isNotEmpty() && key !in seatedNamesLower && key !in candidateMap) {
                candidateMap[key] = clean
            }
        }
        state.allPlayers.forEach { existing ->
            val clean = existing.playerName.trim()
            val key = clean.lowercase()
            if (clean.isNotEmpty() && key !in seatedNamesLower && key !in candidateMap) {
                candidateMap[key] = clean
            }
        }
        val candidates = candidateMap.values.sortedBy { it.lowercase() }

        if (candidates != lastSuggestedCandidates) {
            lastSuggestedCandidates = candidates
            db.etPlayerName.setAdapter(
                PlayerSuggestionAdapter(requireContext(), candidates)
            )
        }
    }

    /**
     * Adapter dropdown & autocomplete yang menampilkan seluruh kandidat saat panah dropdown diketuk
     * serta menyaring rekomendasi nama yang cocok (startsWith diutamakan, lalu contains) saat diketik.
     */
    private class PlayerSuggestionAdapter(
        context: Context,
        private val allNames: List<String>,
    ) : ArrayAdapter<String>(context, R.layout.item_player_dropdown, ArrayList(allNames)) {

        private val filteredItems = ArrayList<String>(allNames)

        override fun getCount(): Int = filteredItems.size

        override fun getItem(position: Int): String? = filteredItems.getOrNull(position)

        override fun getFilter(): Filter = object : Filter() {
            override fun performFiltering(constraint: CharSequence?): FilterResults {
                val query = constraint?.toString()?.trim().orEmpty()
                val matches = if (query.isEmpty()) {
                    allNames
                } else {
                    val starts = allNames.filter { it.startsWith(query, ignoreCase = true) }
                    val contains = allNames.filter {
                        !it.startsWith(query, ignoreCase = true) &&
                            it.contains(query, ignoreCase = true)
                    }
                    starts + contains
                }
                return FilterResults().apply {
                    values = matches
                    count = matches.size
                }
            }

            @Suppress("UNCHECKED_CAST")
            override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
                filteredItems.clear()
                val list = results?.values as? List<String>
                if (!list.isNullOrEmpty()) {
                    filteredItems.addAll(list)
                    notifyDataSetChanged()
                } else {
                    notifyDataSetInvalidated()
                }
            }
        }
    }

    private fun confirmDeletePlayer(player: EventPlayer) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hapus Pemain?")
            .setMessage("Keluarkan ${player.playerName} dari Meja ${player.tableNumber} (${player.seatWind.kanji})?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                viewModel.requestDeletePlayer(player)
                viewModel.confirmDeletePlayer()
            }
            .show()
    }

    override fun onDestroyView() {
        playerDialog?.setOnDismissListener(null)
        playerDialog?.dismiss()
        playerDialog = null
        playerDialogBinding = null
        super.onDestroyView()
        _binding = null
    }
}
