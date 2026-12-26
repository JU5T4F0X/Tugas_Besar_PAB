package com.example.tubespabaplikasiskormahjongyuks.ui.user.events

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemUserEventBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.common.ImageLoaderHelper

data class UserEventItemUi(
    val event: MahjongEvent,
    val playerCount: Int,
    val tableCount: Int,
    val roundCount: Int,
)

class UserEventAdapter(
    private val onOpenLeaderboard: (MahjongEvent) -> Unit,
    private val onOpenScores: (MahjongEvent) -> Unit,
) : RecyclerView.Adapter<UserEventAdapter.UserEventViewHolder>() {

    private val items = mutableListOf<UserEventItemUi>()

    fun submitList(newItems: List<UserEventItemUi>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserEventViewHolder {
        val binding = ItemUserEventBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return UserEventViewHolder(binding)
    }

    override fun onBindViewHolder(holder: UserEventViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class UserEventViewHolder(
        private val binding: ItemUserEventBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: UserEventItemUi) {
            val ev = item.event
            val ctx = binding.root.context

            val hasBanner = ImageLoaderHelper.loadUriInto(
                binding.ivUserEventBanner,
                ev.bannerUri,
                binding.layoutUserBannerFallback,
            )
            binding.ivUserEventBanner.isVisible = hasBanner
            binding.layoutUserBannerFallback.isVisible = !hasBanner
            binding.tvUserBannerFan.text = "Aturan HKOS ${ev.minFan}-${ev.maxFan} Fan"

            binding.cardUserEvent.strokeColor = ContextCompat.getColor(
                ctx,
                if (ev.status == EventStatus.ONGOING) R.color.gold else R.color.line_soft,
            )

            binding.tvUserEventTitle.text = ev.title
            binding.tvUserEventStatus.text = ev.status.label
            binding.tvUserEventStatus.setBackgroundResource(
                when (ev.status) {
                    EventStatus.ONGOING -> R.drawable.bg_tag_gold
                    EventStatus.UPCOMING -> R.drawable.bg_tag_jade
                    EventStatus.FINISHED -> R.drawable.bg_tag_subtle
                }
            )
            binding.tvUserEventStatus.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    when (ev.status) {
                        EventStatus.ONGOING -> R.color.gold_deep
                        EventStatus.UPCOMING -> R.color.jade_deep
                        EventStatus.FINISHED -> R.color.ink_muted
                    }
                )
            )

            binding.tvUserEventDate.text =
                "${ev.scheduleLabel} · Min ${ev.minFan} Fan / Limit ${ev.maxFan} Fan"
            binding.tvUserEventLocation.text = ev.location
            binding.tvUserEventStats.text =
                "${item.tableCount} Meja   ·   ${item.playerCount}/${item.tableCount * 4} Pemain   ·   ${item.roundCount} Ronde"

            binding.cardUserEvent.setOnClickListener { onOpenLeaderboard(ev) }
            binding.btnUserViewLeaderboard.setOnClickListener { onOpenLeaderboard(ev) }
            binding.btnUserViewScores.setOnClickListener { onOpenScores(ev) }
        }
    }
}
