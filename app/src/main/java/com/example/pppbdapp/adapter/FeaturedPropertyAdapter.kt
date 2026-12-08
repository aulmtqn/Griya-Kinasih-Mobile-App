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
import com.example.pppbdapp.network.PropertyItem

class FeaturedPropertyAdapter(
    private val onPropertyClick: (PropertyItem) -> Unit
) : ListAdapter<PropertyItem, FeaturedPropertyAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_featured_property, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val frameMedia: FrameLayout = itemView.findViewById(R.id.frameFeaturedMedia)
        private val ivPhoto: ImageView = itemView.findViewById(R.id.ivFeaturedPhoto)
        private val tvCategory: TextView = itemView.findViewById(R.id.tvFeaturedCategory)
        private val tvStatus: TextView = itemView.findViewById(R.id.tvFeaturedStatus)
        private val tvName: TextView = itemView.findViewById(R.id.tvFeaturedName)
        private val tvAddress: TextView = itemView.findViewById(R.id.tvFeaturedAddress)
        private val tvRating: TextView = itemView.findViewById(R.id.tvFeaturedRating)
        private val tvPrice: TextView = itemView.findViewById(R.id.tvFeaturedPrice)
        private val btnDetail: TextView = itemView.findViewById(R.id.btnFeaturedDetail)

        fun bind(prop: PropertyItem) {
            val ctx = itemView.context
            val accentColor = ContextCompat.getColor(
                ctx,
                if (prop.isRuko) R.color.danger_700 else R.color.brand_800
            )

            frameMedia.setBackgroundResource(
                if (prop.isRuko) R.drawable.bg_ruko_media_gradient else R.drawable.bg_kos_media_gradient
            )
            ImageLoader.load(ivPhoto, prop.primaryImageUrl)

            tvCategory.text = prop.categoryLabel
            tvCategory.setTextColor(accentColor)

            tvStatus.setBackgroundResource(
                if (prop.isAvailable) R.drawable.bg_status_available_pill else R.drawable.bg_status_unavailable_pill
            )
            tvStatus.text = when {
                prop.isAvailable -> "Tersedia (${prop.availableUnits})"
                prop.isMaintenance -> "Pemeriksaan"
                else -> "Penuh"
            }
            tvStatus.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (prop.isAvailable) R.color.brand_800 else R.color.danger_800
                )
            )

            tvName.text = prop.name
            tvAddress.text = prop.address

            if (prop.reviewsCount > 0) {
                tvRating.text = "★ %.1f (%d ulasan)".format(prop.averageRating, prop.reviewsCount)
                tvRating.visibility = View.VISIBLE
            } else {
                tvRating.visibility = View.GONE
            }

            tvPrice.text = "${FormatUtils.rupiah(prop.price)} ${prop.periodSuffix}"
            tvPrice.setTextColor(accentColor)

            btnDetail.setBackgroundResource(
                if (prop.isRuko) R.drawable.bg_btn_lihat_detail_ruko else R.drawable.bg_btn_lihat_detail_kos
            )
            btnDetail.setTextColor(accentColor)

            val clickListener = View.OnClickListener { onPropertyClick(prop) }
            itemView.setOnClickListener(clickListener)
            btnDetail.setOnClickListener(clickListener)
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<PropertyItem>() {
            override fun areItemsTheSame(oldItem: PropertyItem, newItem: PropertyItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: PropertyItem, newItem: PropertyItem): Boolean =
                oldItem == newItem
        }
    }
}
