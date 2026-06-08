package com.example.cleaner.app.ui.download

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.R
import java.text.SimpleDateFormat
import java.util.*

class DownloadFileAdapter(
    private val onItemCheckChanged: () -> Unit
) : RecyclerView.Adapter<DownloadFileAdapter.ViewHolder>() {

    private var files = listOf<DownloadFileInfo>()

    fun submitList(list: List<DownloadFileInfo>) {
        files = list
        notifyDataSetChanged()
    }

    fun getSelectedFiles(): List<DownloadFileInfo> {
        return files.filter { it.isSelected }
    }

    fun getSelectedCount(): Int {
        return files.count { it.isSelected }
    }

    fun selectAll() {
        val allSelected = files.all { it.isSelected }
        val newList = files.map { it.copy(isSelected = !allSelected) }
        files = newList
        notifyDataSetChanged()
        onItemCheckChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_download_file, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(files[position], position)
    }

    override fun getItemCount(): Int = files.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivIcon)
        private val tvFileName: TextView = itemView.findViewById(R.id.tvFileName)
        private val tvFileSize: TextView = itemView.findViewById(R.id.tvFileSize)
        private val tvFileDate: TextView = itemView.findViewById(R.id.tvFileDate)

        fun bind(file: DownloadFileInfo, position: Int) {
            tvFileName.text = file.name
            tvFileSize.text = formatSize(file.size)

            val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            tvFileDate.text = dateFormat.format(Date(file.lastModified))

            // Set icon based on file type
            setFileIcon(file.name)

            cbSelect.isChecked = file.isSelected

            // Remove previous listener to avoid double triggering
            cbSelect.setOnCheckedChangeListener(null)
            cbSelect.isChecked = file.isSelected
            cbSelect.setOnCheckedChangeListener { _, isChecked ->
                val currentPosition = adapterPosition
                if (currentPosition != RecyclerView.NO_POSITION) {
                    val updatedFile = files[currentPosition].copy(isSelected = isChecked)
                    files = files.toMutableList().apply {
                        set(currentPosition, updatedFile)
                    }
                    onItemCheckChanged()
                }
            }

            itemView.setOnClickListener {
                cbSelect.isChecked = !cbSelect.isChecked
            }
        }

        private fun setFileIcon(fileName: String) {
            val iconRes = when {
                fileName.endsWith(".jpg") || fileName.endsWith(".png") ||
                        fileName.endsWith(".jpeg") || fileName.endsWith(".gif") -> android.R.drawable.ic_menu_gallery
                fileName.endsWith(".mp4") || fileName.endsWith(".avi") ||
                        fileName.endsWith(".mkv") -> android.R.drawable.ic_media_play
                fileName.endsWith(".mp3") || fileName.endsWith(".wav") -> android.R.drawable.ic_media_play
                fileName.endsWith(".pdf") -> android.R.drawable.ic_menu_report_image
                fileName.endsWith(".apk") -> android.R.drawable.ic_menu_manage
                else -> android.R.drawable.ic_menu_save
            }
            ivIcon.setImageResource(iconRes)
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