package com.example.cleaner.app.ui.screenshot

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.R
import java.text.SimpleDateFormat
import java.util.*

class ScreenshotAdapter(
    private val onItemCheckChanged: () -> Unit,
    private val onDeleteClick: (ScreenshotInfo) -> Unit
) : RecyclerView.Adapter<ScreenshotAdapter.ViewHolder>() {

    private var screenshots = listOf<ScreenshotInfo>()

    fun submitList(list: List<ScreenshotInfo>) {
        screenshots = list
        notifyDataSetChanged()
    }

    fun getSelectedScreenshots(): List<ScreenshotInfo> {
        return screenshots.filter { it.isSelected }
    }

    fun getSelectedCount(): Int {
        return screenshots.count { it.isSelected }
    }

    fun selectAll() {
        val allSelected = screenshots.all { it.isSelected }
        val newList = screenshots.map { it.copy(isSelected = !allSelected) }
        screenshots = newList
        notifyDataSetChanged()
        onItemCheckChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_screenshot, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(screenshots[position])
    }

    override fun getItemCount(): Int = screenshots.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivIcon)
        private val tvFileName: TextView = itemView.findViewById(R.id.tvFileName)
        private val tvFileSize: TextView = itemView.findViewById(R.id.tvFileSize)
        private val tvFileDate: TextView = itemView.findViewById(R.id.tvFileDate)
        private val btnDelete: Button = itemView.findViewById(R.id.btnDelete)

        fun bind(screenshot: ScreenshotInfo) {
            tvFileName.text = screenshot.name
            tvFileSize.text = formatSize(screenshot.size)

            val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            tvFileDate.text = dateFormat.format(Date(screenshot.date))

            ivIcon.setImageResource(android.R.drawable.ic_menu_camera)

            cbSelect.isChecked = screenshot.isSelected

            cbSelect.setOnCheckedChangeListener(null)
            cbSelect.isChecked = screenshot.isSelected
            cbSelect.setOnCheckedChangeListener { _, isChecked ->
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val updatedList = screenshots.toMutableList()
                    updatedList[position] = updatedList[position].copy(isSelected = isChecked)
                    screenshots = updatedList
                    onItemCheckChanged()
                }
            }

            btnDelete.setOnClickListener {
                onDeleteClick(screenshot)
            }

            itemView.setOnClickListener {
                cbSelect.isChecked = !cbSelect.isChecked
            }
        }

        private fun formatSize(bytes: Long): String {
            return when {
                bytes >= 1024 * 1024 * 1024 -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024 * 1024 -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024 -> String.format("%.2f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }
}