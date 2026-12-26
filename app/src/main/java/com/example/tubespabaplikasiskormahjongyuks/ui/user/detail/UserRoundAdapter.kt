package com.example.tubespabaplikasiskormahjongyuks.ui.user.detail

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
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemUserRoundBinding

/**
 * Adapter Read-Only untuk menampilkan riwayat skor ronde permainan bagi Pemain dan Guest.
 */
class UserRoundAdapter : RecyclerView.Adapter<UserRoundAdapter.ViewHolder>() {

    private val items = mutableListOf<MatchRoundScore>()
    private var playersById: Map<Long, EventPlayer> = emptyMap()

    fun submitData(rounds: List<MatchRoundScore>, playersMap: Map<Long, EventPlayer>) {
        items.clear()
        items.addAll(rounds)
        playersById = playersMap
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemUserRoundBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(
        private val binding: ItemUserRoundBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(round: MatchRoundScore) {
            val ctx = binding.root.context
            binding.tvUserRoundWind.text = round.windRound.kanji
            binding.tvUserRoundMeta.text =
                "Meja ${round.tableNumber} · Ronde #${round.roundNumber} · Pukul ${round.recordedAt}"

            val winner = round.winnerPlayerId?.let { playersById[it]?.playerName } ?: "Pemain"
            val discarder = round.discarderPlayerId?.let { playersById[it]?.playerName }

            binding.tvUserRoundTitle.text = when (round.winType) {
                WinType.ZIMO -> "$winner menang Self-Draw / Zimo (${round.fanCount} Fan)"
                WinType.DISCARD -> "$winner menang Discard (${round.fanCount} Fan)"
                WinType.DRAW -> "Ronde berakhir Seri (Draw)"
            }

            if (round.winType != WinType.DRAW && round.winningHands.isNotEmpty()) {
                binding.tvUserRoundHands.isVisible = true
                binding.tvUserRoundHands.text = WinningHandCalculator.breakdown(round.winningHands)
            } else {
                binding.tvUserRoundHands.isVisible = false
            }

            when (round.winType) {
                WinType.ZIMO -> {
                    binding.tvUserRoundSub.isVisible = true
                    binding.tvUserRoundSub.text =
                        "${round.opponentIdsAtRound.size} lawan masing-masing -${round.loserPaymentEach} poin"
                    binding.tvUserRoundSub.setTextColor(ContextCompat.getColor(ctx, R.color.ink_muted))
                }
                WinType.DISCARD -> {
                    binding.tvUserRoundSub.isVisible = true
                    binding.tvUserRoundSub.text =
                        "Ubin buangan dari ${discarder ?: "-"} (-${round.loserPaymentEach} poin)"
                    binding.tvUserRoundSub.setTextColor(ContextCompat.getColor(ctx, R.color.error_red))
                }
                WinType.DRAW -> {
                    binding.tvUserRoundSub.isVisible = false
                }
            }

            binding.tvUserRoundDelta.text =
                if (round.pointsDelta > 0) "+${round.pointsDelta}" else "0"
            binding.tvUserRoundDelta.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (round.pointsDelta > 0) R.color.jade else R.color.ink_muted,
                )
            )
        }
    }
}
