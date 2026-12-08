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

class PropertyCatalogAdapter(
    private val onPropertyClick: (PropertyItem) -> Unit
) : ListAdapter<PropertyItem, PropertyCatalogAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_property_catalog, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val frameMedia: FrameLayout = itemView.findViewById(R.id.frameCatalogMedia)
        private val ivPhoto: ImageView = itemView.findViewById(R.id.ivCatalogPhoto)
        private val tvCategory: TextView = itemView.findViewById(R.id.tvCatalogCategoryPill)
        private val tvStatus: TextView = itemView.findViewById(R.id.tvCatalogStatusPill)
        private val tvName: TextView = itemView.findViewById(R.id.tvCatalogName)
        private val tvRating: TextView = itemView.findViewById(R.id.tvCatalogRating)
        private val tvAddress: TextView = itemView.findViewById(R.id.tvCatalogAddress)
        private val tvFacilities: TextView = itemView.findViewById(R.id.tvCatalogFacilities)
        private val tvPrice: TextView = itemView.findViewById(R.id.tvCatalogPrice)
        private val btnDetail: TextView = itemView.findViewById(R.id.btnCatalogDetail)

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
                prop.isAvailable -> "Tersedia (${prop.availableUnits} unit)"
                prop.isMaintenance -> "Perlu Pemeriksaan"
                else -> "Penuh (Waiting List)"
            }
            tvStatus.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (prop.isAvailable) R.color.brand_800 else R.color.danger_800
                )
            )

            tvName.text = prop.name
            if (prop.reviewsCount > 0) {
                tvRating.text = "★ %.1f (%d)".format(prop.averageRating, prop.reviewsCount)
                tvRating.visibility = View.VISIBLE
            } else {
                tvRating.visibility = View.GONE
            }

            tvAddress.text = prop.address

            if (prop.facilities.isNotEmpty()) {
                tvFacilities.text = prop.facilities.take(4).joinToString(" • ") { it.name }
                tvFacilities.visibility = View.VISIBLE
            } else {
                tvFacilities.visibility = View.GONE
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
