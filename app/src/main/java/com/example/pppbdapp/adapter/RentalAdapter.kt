package com.example.pppbdapp.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.R
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.ImageLoader
import com.example.pppbdapp.network.RentalItem

class RentalAdapter(
    private val onRentalClick: (RentalItem) -> Unit
) : ListAdapter<RentalItem, RentalAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_rental, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val frameThumb: FrameLayout = itemView.findViewById(R.id.frameRentalThumb)
        private val ivThumb: ImageView = itemView.findViewById(R.id.ivRentalThumb)
        private val tvStatusPill: TextView = itemView.findViewById(R.id.tvRentalStatusPill)
        private val tvPropName: TextView = itemView.findViewById(R.id.tvRentalPropName)
        private val tvPeriod: TextView = itemView.findViewById(R.id.tvRentalPeriod)
        private val tvUnpaidNotice: TextView = itemView.findViewById(R.id.tvRentalUnpaidNotice)
        private val btnDetail: TextView = itemView.findViewById(R.id.btnRentalDetail)

        fun bind(rental: RentalItem) {
            val ctx = itemView.context

            frameThumb.setBackgroundResource(
                if (rental.isRuko) R.drawable.bg_booking_thumb_ruko else R.drawable.bg_booking_thumb_kos
            )
            ImageLoader.load(ivThumb, rental.propertyImageUrl)

            val (pillBg, pillTextCol) = statusColors(rental.status)
            tvStatusPill.setBackgroundResource(pillBg)
            tvStatusPill.setTextColor(ContextCompat.getColor(ctx, pillTextCol))
            tvStatusPill.text = FormatUtils.rentalStatusLabel(rental.status)

            tvPropName.text = rental.propertyName
            tvPeriod.text =
                "${FormatUtils.formatDate(rental.startDate)} s/d ${FormatUtils.formatDate(rental.endDate)} (${rental.durationLabel})"

            val unpaidBill = rental.bills.firstOrNull { it.isPayable }
            if (unpaidBill != null && rental.status.lowercase() !in listOf("batal", "dihentikan")) {
                tvUnpaidNotice.text =
                    "Tagihan belum lunas: ${FormatUtils.rupiah(unpaidBill.amount)} (Jatuh tempo ${FormatUtils.formatDate(unpaidBill.dueDate)})"
                tvUnpaidNotice.visibility = View.VISIBLE
            } else {
                tvUnpaidNotice.visibility = View.GONE
            }

            btnDetail.text = when {
                rental.status.equals("pembayaran", ignoreCase = true) -> "Bayar / Lihat Detail Sewaan"
                rental.status.equals("selesai", ignoreCase = true) && !rental.hasReviewed -> "Lihat Detail & Beri Review"
                else -> "Lihat Detail Sewaan"
            }

            val clickListener = View.OnClickListener { onRentalClick(rental) }
            itemView.setOnClickListener(clickListener)
            btnDetail.setOnClickListener(clickListener)
        }

        private fun statusColors(status: String): Pair<Int, Int> {
            return when (status.lowercase()) {
                "aktif", "menunggu", "selesai" -> R.drawable.bg_status_available_pill to R.color.brand_800
                "pembayaran" -> R.drawable.bg_status_booking_pill to R.color.warning_text
                else -> R.drawable.bg_status_unavailable_pill to R.color.danger_800
            }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<RentalItem>() {
            override fun areItemsTheSame(oldItem: RentalItem, newItem: RentalItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: RentalItem, newItem: RentalItem): Boolean =
                oldItem == newItem
        }
    }
}
