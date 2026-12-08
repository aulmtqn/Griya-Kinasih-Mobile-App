package com.example.pppbdapp.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.pppbdapp.R
import com.example.pppbdapp.network.GalleryItem
import com.example.pppbdapp.network.ImageLoader

class GalleryAdapter : ListAdapter<GalleryItem, GalleryAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_home_gallery, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivPhoto: ImageView = itemView.findViewById(R.id.ivGalleryPhoto)
        private val tvTitle: TextView = itemView.findViewById(R.id.tvGalleryTitle)
        private val tvCaption: TextView = itemView.findViewById(R.id.tvGalleryCaption)

        fun bind(item: GalleryItem) {
            ImageLoader.load(ivPhoto, item.imageUrl)
            tvTitle.text = item.title
            if (item.caption.isNotBlank()) {
                tvCaption.text = item.caption
                tvCaption.visibility = View.VISIBLE
            } else {
                tvCaption.visibility = View.GONE
            }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<GalleryItem>() {
            override fun areItemsTheSame(oldItem: GalleryItem, newItem: GalleryItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: GalleryItem, newItem: GalleryItem): Boolean =
                oldItem == newItem
        }
    }
}
