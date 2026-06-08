package com.example.cleaner.app.ui.similarphoto

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.R
import com.example.cleaner.app.utils.FileSizeFormatter

class SimilarPhotoAdapter(
    private val onDeleteClick: (SimilarPhotoGroup) -> Unit
) : RecyclerView.Adapter<SimilarPhotoAdapter.ViewHolder>() {

    private var groups = listOf<SimilarPhotoGroup>()

    fun submitList(list: List<SimilarPhotoGroup>) {
        groups = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_similar_photo, parent, false)
        return ViewHolder(view, onDeleteClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(groups[position])
    }

    override fun getItemCount(): Int = groups.size

    class ViewHolder(
        itemView: View,
        private val onDeleteClick: (SimilarPhotoGroup) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val tvPhotoCount: TextView = itemView.findViewById(R.id.tvPhotoCount)
        private val llPhotosPreview: ViewGroup = itemView.findViewById(R.id.llPhotosPreview)
        private val btnDeleteGroup: View = itemView.findViewById(R.id.btnDeleteGroup)

        fun bind(group: SimilarPhotoGroup) {
            tvPhotoCount.text = "${group.photos.size} photos"

            // Clear previous previews
            llPhotosPreview.removeAllViews()

            // Show up to 3 photo previews
            val previewCount = minOf(group.photos.size, 3)
            for (i in 0 until previewCount) {
                val imageView = ImageView(itemView.context).apply {
                    layoutParams = ViewGroup.LayoutParams(80, 80)
                    setPadding(4, 4, 4, 4)
                    setImageResource(android.R.drawable.ic_menu_gallery)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                llPhotosPreview.addView(imageView)
            }

            btnDeleteGroup.setOnClickListener {
                onDeleteClick(group)
            }
        }
    }
}