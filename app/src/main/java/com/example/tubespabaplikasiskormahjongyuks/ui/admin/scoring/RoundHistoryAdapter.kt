package com.example.tubespabaplikasiskormahjongyuks.ui.admin.scoring

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventPlayer
import com.example.tubespabaplikasiskormahjongyuks.data.model.MatchRoundScore
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinType
import com.example.tubespabaplikasiskormahjongyuks.data.model.WinningHandCalculator
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemRoundHistoryBinding

class RoundHistoryAdapter(
    private val onEdit: (MatchRoundScore) -> Unit,
    private val onDelete: (MatchRoundScore) -> Unit,
) : RecyclerView.Adapter<RoundHistoryAdapter.RoundViewHolder>() {

    private val rounds = mutableListOf<MatchRoundScore>()
    private var playersById: Map<Long, EventPlayer> = emptyMap()
    private var editingRoundId: Long? = null

    fun submitData(
        newRounds: List<MatchRoundScore>,
        playersMap: Map<Long, EventPlayer>,
        activeEditId: Long?,
    ) {
        rounds.clear()
        rounds.addAll(newRounds)
        playersById = playersMap
        editingRoundId = activeEditId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RoundViewHolder {
        val binding = ItemRoundHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return RoundViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RoundViewHolder, position: Int) {
        holder.bind(rounds[position])
    }

    override fun getItemCount(): Int = rounds.size

    inner class RoundViewHolder(
        private val binding: ItemRoundHistoryBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(round: MatchRoundScore) {
            val ctx = binding.root.context
            val isEdited = round.id == editingRoundId
            binding.cardRoundItem.strokeColor = ContextCompat.getColor(
                ctx,
                if (isEdited) R.color.gold else R.color.line_soft,
            )

            binding.tvRoundWind.text = round.windRound.kanji
            binding.tvRoundMeta.text =
                "Meja ${round.tableNumber} · Ronde #${round.roundNumber} · ${round.recordedAt}"

            val winner = round.winnerPlayerId?.let { playersById[it]?.playerName } ?: "Pemain"
            val discarder = round.discarderPlayerId?.let { playersById[it]?.playerName }

            binding.tvRoundSummary.text = when (round.winType) {
                WinType.ZIMO -> "$winner menang Zimo (${round.fanCount} Fan)"
                WinType.DISCARD -> "$winner menang Discard (${round.fanCount} Fan)"
                WinType.DRAW -> "Ronde berakhir Seri (Draw)"
            }

            if (round.winType != WinType.DRAW && round.winningHands.isNotEmpty()) {
                binding.tvRoundHands.isVisible = true
                binding.tvRoundHands.text = WinningHandCalculator.breakdown(round.winningHands)
            } else {
                binding.tvRoundHands.isVisible = false
            }

            when (round.winType) {
                WinType.DISCARD -> {
                    binding.tvRoundLoserDetail.isVisible = true
                    binding.tvRoundLoserDetail.text =
                        "Buangan dari ${discarder ?: "-"} (-${round.loserPaymentEach} poin)"
                    binding.tvRoundLoserDetail.setTextColor(ContextCompat.getColor(ctx, R.color.error_red))
                }
                WinType.ZIMO -> {
                    binding.tvRoundLoserDetail.isVisible = true
                    binding.tvRoundLoserDetail.text =
                        "${round.opponentIdsAtRound.size} lawan masing-masing -${round.loserPaymentEach} poin"
                    binding.tvRoundLoserDetail.setTextColor(ContextCompat.getColor(ctx, R.color.ink_muted))
                }
                WinType.DRAW -> {
                    binding.tvRoundLoserDetail.isVisible = false
                }
            }

            binding.tvRoundPoints.text = if (round.pointsDelta > 0) "+${round.pointsDelta}" else "0"
            binding.tvRoundPoints.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (round.pointsDelta > 0) R.color.jade else R.color.ink_muted,
                )
            )

            binding.btnEditRound.setOnClickListener { onEdit(round) }
            binding.btnDeleteRound.setOnClickListener { onDelete(round) }
        }
    }
}
