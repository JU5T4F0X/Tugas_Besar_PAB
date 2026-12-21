package com.example.tubespabaplikasiskormahjongyuks.ui.admin.scoring

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.HkosCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentAdminScoringBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminUiState
import com.example.tubespabaplikasiskormahjongyuks.ui.admin.AdminViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class AdminScoringFragment : Fragment() {

    private var _binding: FragmentAdminScoringBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AdminViewModel by activityViewModels()
    private lateinit var roundAdapter: RoundHistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdminScoringBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        roundAdapter = RoundHistoryAdapter(
            onEdit = { round -> viewModel.startEditRound(round) },
            onDelete = { round -> confirmDeleteRound(round) },
        )
        binding.rvRoundHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRoundHistory.adapter = roundAdapter

        setupFormControls()

        binding.stateView.btnRetry.setOnClickListener {
            viewModel.retryDataLoad()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { render(it) }
            }
        }
    }

    private fun setupFormControls() {
        binding.cgWindRound.setOnCheckedStateChangeListener { _, checkedIds ->
            val wind = when (checkedIds.firstOrNull()) {
                R.id.chipRoundSouth -> SeatWind.SOUTH
                R.id.chipRoundWest -> SeatWind.WEST
                R.id.chipRoundNorth -> SeatWind.NORTH
                else -> SeatWind.EAST
            }
            if (viewModel.uiState.value.scoreForm.windRound != wind) {
                viewModel.updateScoreForm { it.copy(windRound = wind) }
            }
        }

        binding.cgWinType.setOnCheckedStateChangeListener { _, checkedIds ->
            val type = when (checkedIds.firstOrNull()) {
                R.id.chipTypeDiscard -> WinType.DISCARD
                R.id.chipTypeDraw -> WinType.DRAW
                else -> WinType.ZIMO
            }
            if (viewModel.uiState.value.scoreForm.winType != type) {
                viewModel.updateScoreForm { current ->
                    current.copy(
                        winType = type,
                        discarderPlayerId = if (type == WinType.DISCARD) current.discarderPlayerId else null,
                        winnerPlayerId = if (type == WinType.DRAW) null else current.winnerPlayerId,
                    )
                }
            }
        }

        binding.btnFanMinus.setOnClickListener {
            val ev = viewModel.uiState.value.selectedEvent ?: return@setOnClickListener
            val cur = viewModel.uiState.value.scoreForm.fanCount
            if (cur > ev.minFan) {
                viewModel.updateScoreForm { it.copy(fanCount = cur - 1) }
            }
        }

        binding.btnFanPlus.setOnClickListener {
            val ev = viewModel.uiState.value.selectedEvent ?: return@setOnClickListener
            val cur = viewModel.uiState.value.scoreForm.fanCount
            if (cur < ev.maxFan) {
                viewModel.updateScoreForm { it.copy(fanCount = cur + 1) }
            }
        }

        binding.btnCancelEditRound.setOnClickListener {
            viewModel.cancelEditRound()
        }

        binding.btnSubmitScore.setOnClickListener {
            viewModel.submitRoundScore()
        }
    }

    private fun render(state: AdminUiState) {
        val activeEvent = state.selectedEvent
        binding.scrollScoringEvents.isVisible = state.events.isNotEmpty()

        if (state.events.isEmpty() || activeEvent == null) {
            binding.layoutScoringContent.isVisible = false
            binding.stateView.layoutStateRoot.isVisible = true
            binding.stateView.cardLoading.isVisible = false
            binding.stateView.cardError.isVisible = false
            binding.stateView.cardEmpty.isVisible = true
            binding.stateView.tvEmptyTitle.text = "Belum Ada Event Aktif"
            binding.stateView.tvEmptyDesc.text =
                "Buat event dan tempatkan pemain di meja sebelum menginput skor."
            binding.stateView.btnEmptyAction.text = "Buat Event"
            binding.stateView.btnEmptyAction.setOnClickListener {
                viewModel.openCreateEventForm(switchToEventsTab = true)
            }
            return
        }

        renderEventChips(state, activeEvent.id)

        when (state.dataMode) {
            UiDataMode.LOADING -> {
                binding.layoutScoringContent.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = true
                binding.stateView.cardError.isVisible = false
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvLoadingTitle.text = "Memuat kalkulator skor meja dan riwayat ronde..."
            }
            UiDataMode.ERROR -> {
                binding.layoutScoringContent.isVisible = false
                binding.stateView.layoutStateRoot.isVisible = true
                binding.stateView.cardLoading.isVisible = false
                binding.stateView.cardError.isVisible = true
                binding.stateView.cardEmpty.isVisible = false
                binding.stateView.tvErrorTitle.text = "Layanan Skoring Tidak Merespons"
                binding.stateView.tvErrorDesc.text = "Riwayat ronde pada event ini belum dapat diambil."
            }
            UiDataMode.NORMAL -> {
                val eventPlayers = state.selectedEventPlayers
                val tables = eventPlayers.map { it.tableNumber }.distinct().sorted()
                if (tables.isEmpty() || eventPlayers.size < 2) {
                    binding.layoutScoringContent.isVisible = false
                    binding.stateView.layoutStateRoot.isVisible = true
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = true
                    binding.stateView.tvEmptyTitle.text = "Pemain di Meja Belum Cukup"
                    binding.stateView.tvEmptyDesc.text =
                        "Daftarkan minimal 2 sampai 4 pemain pada satu meja di event \"${activeEvent.title}\" untuk mencatat skor."
                    binding.stateView.btnEmptyAction.text = "Atur Pemain & Meja"
                    binding.stateView.btnEmptyAction.setOnClickListener {
                        viewModel.openEventPlayers(activeEvent.id)
                    }
                    return
                }

                binding.stateView.layoutStateRoot.isVisible = false
                binding.layoutScoringContent.isVisible = true

                renderTableChips(tables, eventPlayers.size, state)
                renderScoreForm(state)

                val playersById = eventPlayers.associateBy { it.id }
                binding.tvHistoryHeader.text = "Riwayat Skor Ronde (${state.selectedEventRounds.size})"
                roundAdapter.submitData(
                    newRounds = state.selectedEventRounds,
                    playersMap = playersById,
                    activeEditId = state.scoreForm.editingRoundId,
                )
            }
        }
    }

    private fun renderEventChips(state: AdminUiState, selectedId: Long) {
        val cg = binding.cgScoringEvents
        cg.removeAllViews()
        state.events.forEach { ev ->
            val chip = Chip(requireContext()).apply {
                text = ev.title
                isCheckable = true
                isChecked = ev.id == selectedId
                setOnClickListener { viewModel.selectEvent(ev.id) }
            }
            cg.addView(chip)
        }
    }

    private fun renderTableChips(tables: List<Int>, totalPlayers: Int, state: AdminUiState) {
        val cg = binding.cgScoringTables
        cg.removeAllViews()
        tables.forEach { tableNum ->
            val count = state.selectedEventPlayers.count { it.tableNumber == tableNum }
            val chip = Chip(requireContext()).apply {
                text = "Meja $tableNum ($count kursi)"
                isCheckable = true
                isChecked = state.scoreForm.tableNumber == tableNum
                setOnClickListener {
                    viewModel.updateScoreForm {
                        it.copy(
                            tableNumber = tableNum,
                            winnerPlayerId = null,
                            discarderPlayerId = null,
                        )
                    }
                }
            }
            cg.addView(chip)
        }
    }

    private fun renderScoreForm(state: AdminUiState) {
        val event = state.selectedEvent ?: return
        val form = state.scoreForm
        val isEditing = form.editingRoundId != null

        binding.cardScoreInput.strokeColor = ContextCompat.getColor(
            requireContext(),
            if (isEditing) R.color.gold else R.color.line_soft,
        )
        binding.tvScoreFormTitle.text =
            if (isEditing) "Edit Skor Ronde Tersimpan" else "Input Hasil Ronde · Meja ${form.tableNumber}"
        binding.tvScoreFanBounds.text = "Batas event: ${event.minFan} sampai ${event.maxFan} Fan"
        binding.btnCancelEditRound.isVisible = isEditing
        binding.btnSubmitScore.text =
            if (isEditing) "Simpan Perubahan Ronde" else "Simpan Skor Ronde"

        val windId = when (form.windRound) {
            SeatWind.EAST -> R.id.chipRoundEast
            SeatWind.SOUTH -> R.id.chipRoundSouth
            SeatWind.WEST -> R.id.chipRoundWest
            SeatWind.NORTH -> R.id.chipRoundNorth
        }
        if (binding.cgWindRound.checkedChipId != windId) {
            binding.cgWindRound.check(windId)
        }

        val typeId = when (form.winType) {
            WinType.ZIMO -> R.id.chipTypeZimo
            WinType.DISCARD -> R.id.chipTypeDiscard
            WinType.DRAW -> R.id.chipTypeDraw
        }
        if (binding.cgWinType.checkedChipId != typeId) {
            binding.cgWinType.check(typeId)
        }

        val tablePlayers = state.selectedEventPlayers
            .filter { it.tableNumber == form.tableNumber }
            .sortedBy { it.seatWind.ordinal }

        binding.layoutNonDrawFields.isVisible = form.winType != WinType.DRAW
        binding.layoutDiscarderSection.isVisible = form.winType == WinType.DISCARD

        if (form.winType != WinType.DRAW) {
            binding.cgWinner.removeAllViews()
            tablePlayers.forEach { player ->
                val chip = Chip(requireContext()).apply {
                    text = "${player.seatWind.kanji} ${player.playerName}"
                    isCheckable = true
                    isChecked = form.winnerPlayerId == player.id
                    setOnClickListener {
                        viewModel.updateScoreForm { cur ->
                            cur.copy(
                                winnerPlayerId = player.id,
                                discarderPlayerId = if (cur.discarderPlayerId == player.id) null else cur.discarderPlayerId,
                            )
                        }
                    }
                }
                binding.cgWinner.addView(chip)
            }

            if (form.winType == WinType.DISCARD) {
                binding.cgDiscarder.removeAllViews()
                tablePlayers.filter { it.id != form.winnerPlayerId }.forEach { player ->
                    val chip = Chip(requireContext()).apply {
                        text = "${player.seatWind.kanji} ${player.playerName}"
                        isCheckable = true
                        isChecked = form.discarderPlayerId == player.id
                        setOnClickListener {
                            viewModel.updateScoreForm { it.copy(discarderPlayerId = player.id) }
                        }
                    }
                    binding.cgDiscarder.addView(chip)
                }
            }

            val baseDiscard = HkosCalculator.discardBasePoints(form.fanCount)
            val perLoserZimo = HkosCalculator.zimoPerLoserPoints(form.fanCount)
            binding.tvFanValue.text = "${form.fanCount} Fan"
            binding.tvFanFormulaHint.text = if (form.winType == WinType.ZIMO) {
                "Zimo: $perLoserZimo poin dari tiap lawan"
            } else {
                "Discard: $baseDiscard poin dari Discarder"
            }
        }

        val impacts = HkosCalculator.calculateImpacts(
            tablePlayers = tablePlayers,
            winType = form.winType,
            winnerId = form.winnerPlayerId,
            discarderId = form.discarderPlayerId,
            fanCount = form.fanCount,
        )
        if (impacts.isNotEmpty()) {
            binding.tvImpactPreview.isVisible = true
            binding.tvImpactPreview.text = buildString {
                append("Pratinjau Perubahan Skor Meja ${form.tableNumber}:\n")
                impacts.forEachIndexed { i, imp ->
                    val sign = if (imp.delta > 0) "+${imp.delta}" else "${imp.delta}"
                    append("${imp.seatWind.kanji} ${imp.playerName}: $sign poin")
                    if (i != impacts.lastIndex) append("\n")
                }
            }
        } else {
            binding.tvImpactPreview.isVisible = false
        }

        binding.tvScoreError.text = form.errorMessage
        binding.tvScoreError.isVisible = form.errorMessage != null
    }

    private fun confirmDeleteRound(round: MatchRoundScore) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hapus Skor Ronde?")
            .setMessage("Hapus Ronde #${round.roundNumber} pada Meja ${round.tableNumber}? Seluruh poin pemain dan leaderboard akan dihitung ulang.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                viewModel.requestDeleteRound(round)
                viewModel.confirmDeleteRound()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
