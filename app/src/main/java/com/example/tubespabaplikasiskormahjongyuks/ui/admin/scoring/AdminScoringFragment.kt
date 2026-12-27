package com.example.tubespabaplikasiskormahjongyuks.ui.admin.scoring

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.HandCategory
import com.example.tubespabaplikasiskormahjongyuks.data.model.HkosCalculator
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.SeatWind
import com.example.tubespabaplikasiskormahjongyuks.data.model.UiDataMode
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHand
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHandCalculator
import com.example.tubespabaplikasiskormahjongyuks.databinding.FragmentAdminScoringBinding
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemWinningHandTileBinding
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

        binding.btnClearHands.setOnClickListener {
            viewModel.clearWinningHands()
        }

        binding.btnCancelEditRound.setOnClickListener {
            viewModel.cancelEditRound()
        }

        binding.btnSubmitScore.setOnClickListener {
            viewModel.submitRoundScore()
        }

        binding.cgHistoryTableFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            val onlyActive = checkedIds.firstOrNull() != R.id.chipHistoryAllTables
            if (viewModel.uiState.value.scoreHistoryOnlyActiveTable != onlyActive) {
                viewModel.setScoreHistoryOnlyActiveTable(onlyActive)
            }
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
                val totalTables = activeEvent.effectiveTableCount(eventPlayers)
                val tables = (1..totalTables).toList()

                if (eventPlayers.isEmpty()) {
                    binding.layoutScoringContent.isVisible = false
                    binding.stateView.layoutStateRoot.isVisible = true
                    binding.stateView.cardLoading.isVisible = false
                    binding.stateView.cardError.isVisible = false
                    binding.stateView.cardEmpty.isVisible = true
                    binding.stateView.tvEmptyTitle.text = "Pemain Belum Ditetapkan ke Meja"
                    binding.stateView.tvEmptyDesc.text =
                        "Event \"${activeEvent.title}\" (${activeEvent.timeRangeLabel}) menyiapkan $totalTables meja. Tetapkan 4 pemain pada meja sebelum mencatat skor ronde."
                    binding.stateView.btnEmptyAction.text = "Tetapkan Pemain ke Meja"
                    binding.stateView.btnEmptyAction.setOnClickListener {
                        viewModel.openEventPlayers(activeEvent.id)
                    }
                    return
                }

                binding.stateView.layoutStateRoot.isVisible = false
                binding.layoutScoringContent.isVisible = true

                renderTableChips(tables, state)
                renderScoreFormOrIncompleteGuard(state)
                renderRoundHistorySection(state)
            }
        }
    }

    private fun renderEventChips(state: AdminUiState, selectedId: Long) {
        val cg = binding.cgScoringEvents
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

    private fun renderTableChips(tables: List<Int>, state: AdminUiState) {
        val cg = binding.cgScoringTables
        cg.removeAllViews()
        tables.forEach { tableNum ->
            val count = state.selectedEventPlayers.count { it.tableNumber == tableNum }
            val lastRound = state.selectedEventRounds
                .filter { it.tableNumber == tableNum }
                .maxOfOrNull { it.roundNumber } ?: 0
            val label = if (count == 4) {
                "Meja $tableNum · Ronde #${lastRound + 1}"
            } else {
                "Meja $tableNum ($count/4 Kursi)"
            }
            val chip = Chip(requireContext()).apply {
                text = label
                isCheckable = true
                isChecked = state.scoreForm.tableNumber == tableNum
                setOnClickListener {
                    viewModel.updateScoreForm {
                        it.copy(
                            editingRoundId = null,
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

    private fun renderScoreFormOrIncompleteGuard(state: AdminUiState) {
        val event = state.selectedEvent ?: return
        val form = state.scoreForm
        val tablePlayers = state.selectedEventPlayers
            .filter { it.tableNumber == form.tableNumber }
            .sortedBy { it.seatWind.ordinal }

        if (tablePlayers.size < 4 && form.editingRoundId == null) {
            binding.cardScoreInput.isVisible = false
            binding.cardTableIncomplete.isVisible = true

            val occupiedWinds = tablePlayers.map { it.seatWind }.toSet()
            val missingWinds = SeatWind.entries
                .filter { it !in occupiedWinds }
                .joinToString(", ") { "${it.kanji} ${it.labelId}" }
            val nextMissingWind = SeatWind.entries.firstOrNull { it !in occupiedWinds } ?: SeatWind.EAST

            binding.tvIncompleteTitle.text =
                "Meja ${form.tableNumber} Belum Siap (${tablePlayers.size}/4 Pemain)"
            binding.tvIncompleteDesc.text =
                "Tetapkan 4 pemain lengkap pada Meja ${form.tableNumber} sebelum mencatat ronde.\nKursi belum terisi: $missingWinds."
            binding.btnAssignTablePlayers.text =
                "Tetapkan Pemain ke Meja ${form.tableNumber}"
            binding.btnAssignTablePlayers.setOnClickListener {
                viewModel.openAddPlayerForm(
                    switchToPlayersTab = true,
                    suggestedTable = form.tableNumber,
                    suggestedWind = nextMissingWind,
                )
            }
            return
        }

        binding.cardTableIncomplete.isVisible = false
        binding.cardScoreInput.isVisible = true
        renderScoreForm(state, tablePlayers)
    }

    private fun renderScoreForm(
        state: AdminUiState,
        tablePlayers: List<com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer>,
    ) {
        val event = state.selectedEvent ?: return
        val form = state.scoreForm
        val isEditing = form.editingRoundId != null
        val editingRound = state.selectedEventRounds.firstOrNull { it.id == form.editingRoundId }
        val completedRoundsOnTable = state.selectedEventRounds.count { it.tableNumber == form.tableNumber }
        val nextRoundOnTable = (state.selectedEventRounds
            .filter { it.tableNumber == form.tableNumber }
            .maxOfOrNull { it.roundNumber } ?: 0) + 1

        binding.cardScoreInput.strokeColor = ContextCompat.getColor(
            requireContext(),
            if (isEditing) R.color.gold else R.color.line_soft,
        )
        binding.tvScoreFormTitle.text = if (isEditing && editingRound != null) {
            "Edit Meja ${editingRound.tableNumber} · Ronde #${editingRound.roundNumber}"
        } else {
            "Input Meja ${form.tableNumber} · Ronde #$nextRoundOnTable"
        }
        binding.tvScoreFanBounds.text =
            "${event.scheduleLabel} · ${event.minFan}-${event.maxFan} Fan · $completedRoundsOnTable ronde tercatat di Meja ${form.tableNumber}"
        binding.tvActiveTableRoster.text = buildString {
            append("Pemain Meja ${form.tableNumber}: ")
            tablePlayers.forEachIndexed { index, p ->
                val sc = if (p.totalScore > 0) "+${p.totalScore}" else "${p.totalScore}"
                append("${p.seatWind.kanji} ${p.playerName} ($sc)")
                if (index != tablePlayers.lastIndex) append("  ·  ")
            }
        }
        binding.btnCancelEditRound.isVisible = isEditing
        binding.btnSubmitScore.text = if (isEditing) {
            "Simpan Perubahan Ronde"
        } else {
            "Simpan Meja ${form.tableNumber} · Ronde #$nextRoundOnTable"
        }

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

            populateWinningHandGrid(
                container = binding.containerRegularHands,
                hands = WinningHand.entries.filter { it.category == HandCategory.REGULAR },
                selected = form.selectedHands,
            )
            populateWinningHandGrid(
                container = binding.containerSpecialHands,
                hands = WinningHand.entries.filter { it.category == HandCategory.SPECIAL },
                selected = form.selectedHands,
            )
            binding.btnClearHands.isEnabled = form.selectedHands.isNotEmpty()
            binding.btnClearHands.alpha = if (form.selectedHands.isNotEmpty()) 1.0f else 0.5f

            val rawFan = WinningHandCalculator.rawFan(form.selectedHands)
            val isLimit = WinningHandCalculator.isLimit(form.selectedHands, event.maxFan)
            val baseDiscard = HkosCalculator.discardBasePoints(form.fanCount)
            val totalZimo = HkosCalculator.zimoTotalPoints(form.fanCount)

            binding.tvFanValue.text = when {
                isLimit -> "${form.fanCount} Fan (Limit)"
                else -> "${form.fanCount} Fan"
            }

            binding.tvFanBreakdown.text = when {
                form.selectedHands.isEmpty() ->
                    "Belum ada kombinasi dipilih (min. ${event.minFan} Fan)"
                rawFan > event.maxFan ->
                    "${WinningHandCalculator.breakdown(form.selectedHands)} = $rawFan Fan (dibatasi limit ${event.maxFan} Fan)"
                else -> WinningHandCalculator.breakdown(form.selectedHands)
            }

            binding.tvFanFormulaHint.text = when {
                form.fanCount < event.minFan ->
                    "Kurang ${event.minFan - form.fanCount} Fan lagi dari syarat minimal event (${event.minFan} Fan)"
                form.winType == WinType.ZIMO ->
                    "Zimo: +$totalZimo poin untuk pemenang (tanpa pengurangan lawan)"
                else ->
                    "Discard: +$baseDiscard poin untuk pemenang (tanpa pengurangan lawan)"
            }
        }

        val canPreviewImpact = form.winType == WinType.DRAW || form.fanCount >= event.minFan
        val impacts = if (canPreviewImpact) {
            HkosCalculator.calculateImpacts(
                tablePlayers = tablePlayers,
                winType = form.winType,
                winnerId = form.winnerPlayerId,
                discarderId = form.discarderPlayerId,
                fanCount = form.fanCount,
            )
        } else {
            emptyList()
        }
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

    private fun populateWinningHandGrid(
        container: LinearLayout,
        hands: List<WinningHand>,
        selected: Set<WinningHand>,
    ) {
        container.removeAllViews()
        val ctx = requireContext()
        val dp = { value: Int -> (value * resources.displayMetrics.density).toInt() }
        val rowGap = dp(6)
        val colGap = dp(6)

        val rows = hands.chunked(2)
        rows.forEachIndexed { rowIndex, pair ->
            val rowLayout = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    if (rowIndex > 0) topMargin = rowGap
                }
            }

            val isSingleLast = pair.size == 1
            pair.forEachIndexed { colIndex, hand ->
                val tileBinding = ItemWinningHandTileBinding.inflate(layoutInflater, rowLayout, false)
                val isSelected = hand in selected
                val isSpecial = hand.category == HandCategory.SPECIAL

                tileBinding.tvHandName.text = hand.shortLabel
                tileBinding.tvHandSub.text = hand.hint
                tileBinding.tvHandSub.isVisible = !hand.hint.isNullOrBlank()
                tileBinding.tvHandFan.text = "${hand.fan}F"

                tileBinding.cardHandTile.setCardBackgroundColor(
                    ContextCompat.getColor(
                        ctx,
                        when {
                            isSelected && isSpecial -> R.color.gold_mist
                            isSelected -> R.color.jade_mist
                            else -> R.color.pure_white
                        }
                    )
                )
                tileBinding.cardHandTile.strokeColor = ContextCompat.getColor(
                    ctx,
                    when {
                        isSelected && isSpecial -> R.color.gold
                        isSelected -> R.color.jade
                        else -> R.color.line_soft
                    }
                )
                tileBinding.cardHandTile.strokeWidth = dp(if (isSelected) 2 else 1)

                tileBinding.tvHandName.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        when {
                            isSelected && isSpecial -> R.color.gold_deep
                            isSelected -> R.color.jade_deep
                            else -> R.color.ink_dark
                        }
                    )
                )
                tileBinding.tvHandSub.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        when {
                            isSelected && isSpecial -> R.color.gold_deep
                            isSelected -> R.color.jade_deep
                            else -> R.color.ink_muted
                        }
                    )
                )
                tileBinding.tvHandFan.setBackgroundResource(
                    when {
                        isSelected && isSpecial -> R.drawable.bg_tag_gold
                        isSelected -> R.drawable.bg_tag_jade
                        else -> R.drawable.bg_tag_subtle
                    }
                )
                tileBinding.tvHandFan.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        when {
                            isSelected && isSpecial -> R.color.gold_deep
                            isSelected -> R.color.jade_deep
                            else -> R.color.ink_muted
                        }
                    )
                )

                tileBinding.cardHandTile.setOnClickListener {
                    viewModel.toggleWinningHand(hand)
                }

                tileBinding.root.layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1f,
                ).apply {
                    if (!isSingleLast) {
                        if (colIndex == 0) marginEnd = colGap / 2 else marginStart = colGap / 2
                    }
                }
                rowLayout.addView(tileBinding.root)
            }

            container.addView(rowLayout)
        }
    }

    private fun renderRoundHistorySection(state: AdminUiState) {
        val activeTable = state.scoreForm.tableNumber
        val allRounds = state.selectedEventRounds
        val activeTableRounds = allRounds.filter { it.tableNumber == activeTable }

        binding.chipHistoryActiveTable.text = "Meja $activeTable (${activeTableRounds.size} ronde)"
        binding.chipHistoryAllTables.text = "Semua Meja (${allRounds.size} ronde)"

        val expectedFilterChip = if (state.scoreHistoryOnlyActiveTable) {
            R.id.chipHistoryActiveTable
        } else {
            R.id.chipHistoryAllTables
        }
        if (binding.cgHistoryTableFilter.checkedChipId != expectedFilterChip) {
            binding.cgHistoryTableFilter.check(expectedFilterChip)
        }

        val displayedRounds = if (state.scoreHistoryOnlyActiveTable) {
            activeTableRounds
        } else {
            allRounds
        }

        binding.tvHistoryHeader.text = if (state.scoreHistoryOnlyActiveTable) {
            "Riwayat Skor Meja $activeTable"
        } else {
            "Riwayat Skor Semua Meja"
        }

        if (displayedRounds.isEmpty()) {
            binding.rvRoundHistory.isVisible = false
            binding.tvEmptyRoundHistory.isVisible = true
            binding.tvEmptyRoundHistory.text = if (state.scoreHistoryOnlyActiveTable) {
                "Belum ada skor ronde tercatat pada Meja $activeTable."
            } else {
                "Belum ada skor ronde tercatat pada event ini."
            }
        } else {
            binding.tvEmptyRoundHistory.isVisible = false
            binding.rvRoundHistory.isVisible = true
            roundAdapter.submitData(
                newRounds = displayedRounds,
                playersMap = state.selectedEventPlayers.associateBy { it.id },
                activeEditId = state.scoreForm.editingRoundId,
            )
        }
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
