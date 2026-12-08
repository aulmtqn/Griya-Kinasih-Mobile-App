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
import com.example.pppbdapp.UiKit
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.NotificationItem
import com.google.android.material.card.MaterialCardView

class NotificationAdapter(
    private val onNotificationClick: (NotificationItem) -> Unit
) : ListAdapter<NotificationItem, NotificationAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_notification, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val card: MaterialCardView = itemView.findViewById(R.id.cardNotificationItem)
        private val tvTitle: TextView = itemView.findViewById(R.id.tvNotifTitle)
        private val tvNewBadge: TextView = itemView.findViewById(R.id.tvNotifNewBadge)
        private val tvMessage: TextView = itemView.findViewById(R.id.tvNotifMessage)
        private val tvDate: TextView = itemView.findViewById(R.id.tvNotifDate)

        fun bind(item: NotificationItem) {
            val ctx = itemView.context
            card.cardElevation = UiKit.dp(ctx, if (item.isRead) 1 else 2).toFloat()
            card.setCardBackgroundColor(
                ContextCompat.getColor(ctx, if (item.isRead) R.color.white else R.color.brand_50)
            )
            card.strokeColor = ContextCompat.getColor(
                ctx,
                if (item.isRead) R.color.card_stroke else R.color.bijo_200
            )

            tvTitle.text = item.title
            tvNewBadge.visibility = if (item.isRead) View.GONE else View.VISIBLE
            tvMessage.text = item.message
            tvDate.text = FormatUtils.formatDateTime(item.createdAt)

            card.setOnClickListener { onNotificationClick(item) }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<NotificationItem>() {
            override fun areItemsTheSame(oldItem: NotificationItem, newItem: NotificationItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: NotificationItem, newItem: NotificationItem): Boolean =
                oldItem == newItem
        }
    }
}
