package com.example.pppbdapp.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.R
import com.example.pppbdapp.UiKit
import com.example.pppbdapp.network.FormatUtils
import com.example.pppbdapp.network.ReviewItem
import com.google.android.material.card.MaterialCardView

class ReviewAdapter(
    private val compact: Boolean = false
) : ListAdapter<ReviewItem, ReviewAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_review, parent, false)
        return ViewHolder(view, compact)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(itemView: View, compact: Boolean) : RecyclerView.ViewHolder(itemView) {
        private val card: MaterialCardView = itemView.findViewById(R.id.cardReviewItem)
        private val box: LinearLayout = itemView.findViewById(R.id.boxReviewContent)
        private val tvAuthorStars: TextView = itemView.findViewById(R.id.tvReviewAuthorStars)
        private val tvComment: TextView = itemView.findViewById(R.id.tvReviewComment)
        private val tvDate: TextView = itemView.findViewById(R.id.tvReviewDate)

        init {
            if (compact) {
                val ctx = itemView.context
                card.radius = UiKit.dp(ctx, 12).toFloat()
                val pad = UiKit.dp(ctx, 12)
                box.setPadding(pad, pad, pad, pad)
                tvAuthorStars.textSize = 12.5f
                tvComment.textSize = 12.5f
                val vPad = UiKit.dp(ctx, 4)
                tvComment.setPadding(0, vPad, 0, vPad)
            }
        }

        fun bind(rev: ReviewItem) {
            tvAuthorStars.text = "${rev.userName}  •  ${FormatUtils.starsText(rev.rating)}"
            tvComment.text = rev.comment
            tvDate.text = FormatUtils.formatDate(rev.createdAt)
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ReviewItem>() {
            override fun areItemsTheSame(oldItem: ReviewItem, newItem: ReviewItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: ReviewItem, newItem: ReviewItem): Boolean =
                oldItem == newItem
        }
    }
}
