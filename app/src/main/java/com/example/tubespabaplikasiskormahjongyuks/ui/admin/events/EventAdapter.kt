package com.example.tubespabaplikasiskormahjongyuks.ui.admin.events

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.example.tubespabaplikasiskormahjongyuks.R
import com.example.tubespabaplikasiskormahjongyuks.data.model.EventStatus
import com.example.tubespabaplikasiskormahjongyuks.data.model.MahjongEvent
import com.example.tubespabaplikasiskormahjongyuks.databinding.ItemAdminEventBinding
import com.example.tubespabaplikasiskormahjongyuks.ui.common.ImageLoaderHelper

data class EventRowUi(
    val event: MahjongEvent,
    val tableCount: Int,
    val playerCount: Int,
    val roundCount: Int,
)

class EventAdapter(
    private val onEdit: (MahjongEvent) -> Unit,
    private val onDelete: (MahjongEvent) -> Unit,
    private val onOpenPlayers: (MahjongEvent) -> Unit,
    private val onOpenScoring: (MahjongEvent) -> Unit,
) : RecyclerView.Adapter<EventAdapter.EventViewHolder>() {

    private val items = mutableListOf<EventRowUi>()

    fun submitList(newItems: List<EventRowUi>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EventViewHolder {
        val binding = ItemAdminEventBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return EventViewHolder(binding)
    }

    override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class EventViewHolder(
        private val binding: ItemAdminEventBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(row: EventRowUi) {
            val ev = row.event
            val ctx = binding.root.context

            val loaded = ImageLoaderHelper.loadUriInto(
                binding.ivEventBanner,
                ev.bannerUri,
                binding.layoutBannerFallback,
            )
            binding.ivEventBanner.isVisible = loaded
            binding.layoutBannerFallback.isVisible = !loaded
            binding.tvBannerRule.text = "HKOS ${ev.minFan}-${ev.maxFan} Fan"

            binding.cardEventItem.strokeColor = ContextCompat.getColor(
                ctx,
                if (ev.status == EventStatus.ONGOING) R.color.gold else R.color.line_soft,
            )

            binding.tvEventTitle.text = ev.title
            binding.tvEventStatus.text = ev.status.label
            binding.tvEventStatus.setBackgroundResource(
                when (ev.status) {
                    EventStatus.ONGOING -> R.drawable.bg_tag_gold
                    EventStatus.UPCOMING -> R.drawable.bg_tag_jade
                    EventStatus.FINISHED -> R.drawable.bg_tag_subtle
                }
            )
            binding.tvEventStatus.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    when (ev.status) {
                        EventStatus.ONGOING -> R.color.gold_deep
                        EventStatus.UPCOMING -> R.color.jade_deep
                        EventStatus.FINISHED -> R.color.ink_muted
                    }
                )
            )

            binding.tvEventDateAndFan.text =
                "${ev.scheduleLabel} · Min ${ev.minFan} Fan / Limit ${ev.maxFan} Fan"
            binding.tvEventLocation.text = ev.location
            binding.tvEventStats.text =
                "${row.tableCount} Meja · ${row.playerCount}/${row.tableCount * 4} Pemain · ${row.roundCount} Ronde"
            binding.btnEventPlayers.text = "Meja & Pemain"

            binding.btnEditEvent.setOnClickListener { onEdit(ev) }
            binding.btnDeleteEvent.setOnClickListener { onDelete(ev) }
            binding.btnEventPlayers.setOnClickListener { onOpenPlayers(ev) }
            binding.btnEventScoring.setOnClickListener { onOpenScoring(ev) }
        }
    }
}
