package com.example.pppbdapp.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.R
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.WaitingListItem
import com.google.android.material.card.MaterialCardView

class WaitingListAdapter(
    private val onConfirmOffer: (WaitingListItem) -> Unit,
    private val onViewProperty: (WaitingListItem) -> Unit,
    private val onCancelWaiting: (WaitingListItem) -> Unit
) : ListAdapter<WaitingListItem, WaitingListAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_waiting_list, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val card: MaterialCardView = itemView.findViewById(R.id.cardWaitingItem)
        private val tvStatusBadge: TextView = itemView.findViewById(R.id.tvWaitingStatusBadge)
        private val tvPropName: TextView = itemView.findViewById(R.id.tvWaitingPropName)
        private val tvMeta: TextView = itemView.findViewById(R.id.tvWaitingMeta)
        private val tvOfferNotice: TextView = itemView.findViewById(R.id.tvWaitingOfferNotice)
        private val btnConfirmOffer: TextView = itemView.findViewById(R.id.btnWaitingConfirmOffer)
        private val btnViewProperty: TextView = itemView.findViewById(R.id.btnWaitingViewProperty)
        private val btnCancel: TextView = itemView.findViewById(R.id.btnWaitingCancel)

        fun bind(item: WaitingListItem) {
            val ctx = itemView.context

            card.strokeColor = ContextCompat.getColor(
                ctx,
                if (item.isOffered) R.color.bijo_200 else R.color.card_stroke
            )

            val badgeBg = when (item.status.lowercase()) {
                "ditawarkan", "dikonfirmasi" -> R.drawable.bg_status_available_pill
                "menunggu" -> R.drawable.bg_status_booking_pill
                else -> R.drawable.bg_status_unavailable_pill
            }
            val badgeColor = when (item.status.lowercase()) {
                "ditawarkan", "dikonfirmasi" -> R.color.brand_800
                "menunggu" -> R.color.warning_text
                else -> R.color.danger_800
            }
            tvStatusBadge.setBackgroundResource(badgeBg)
            tvStatusBadge.setTextColor(ContextCompat.getColor(ctx, badgeColor))
            tvStatusBadge.text = FormatUtils.waitingStatusLabel(item.status)

            tvPropName.text = item.propertyName
            val suffix = if (item.isRuko) "/ tahun" else "/ bulan"
            tvMeta.text =
                "${FormatUtils.rupiah(item.propertyPrice)} $suffix • Terdaftar ${FormatUtils.formatDateTime(item.createdAt)}"

            if (item.isOffered) {
                tvOfferNotice.text =
                    "Giliran Anda aktif! Konfirmasi sebelum ${FormatUtils.formatDateTime(item.confirmationDeadlineAt)} agar tidak dialihkan ke antrean berikutnya."
                tvOfferNotice.visibility = View.VISIBLE
                btnConfirmOffer.visibility = View.VISIBLE
                btnConfirmOffer.setOnClickListener { onConfirmOffer(item) }
            } else {
                tvOfferNotice.visibility = View.GONE
                btnConfirmOffer.visibility = View.GONE
                btnConfirmOffer.setOnClickListener(null)
            }

            btnViewProperty.setOnClickListener { onViewProperty(item) }

            if (item.canCancel) {
                btnCancel.visibility = View.VISIBLE
                btnCancel.setOnClickListener { onCancelWaiting(item) }
            } else {
                btnCancel.visibility = View.GONE
                btnCancel.setOnClickListener(null)
            }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<WaitingListItem>() {
            override fun areItemsTheSame(oldItem: WaitingListItem, newItem: WaitingListItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: WaitingListItem, newItem: WaitingListItem): Boolean =
                oldItem == newItem
        }
    }
}
