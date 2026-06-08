package com.example.cleaner.app.ui.duplicate

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.R
import com.example.cleaner.app.data.models.DuplicateGroup
import com.example.cleaner.app.data.models.FileInfo
import com.example.cleaner.app.utils.FileSizeFormatter

class DuplicateAdapter(
    private val onSelectionChanged: (Int) -> Unit
) : ListAdapter<DuplicateGroup, DuplicateAdapter.ViewHolder>(DiffCallback()) {

    private val selectedFiles = mutableMapOf<String, FileInfo>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_duplicate_group, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun getSelectedFiles(): List<FileInfo> {
        return selectedFiles.values.toList()
    }

    fun clearSelection() {
        selectedFiles.clear()
        notifyDataSetChanged()
        onSelectionChanged(0)
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)
        private val ivIcon: ImageView = itemView.findViewById(R.id.ivIcon)
        private val tvFileName: TextView = itemView.findViewById(R.id.tvFileName)
        private val tvFileSize: TextView = itemView.findViewById(R.id.tvFileSize)
        private val tvFileCount: TextView = itemView.findViewById(R.id.tvFileCount)

        fun bind(group: DuplicateGroup) {
            val firstFile = group.files.firstOrNull()

            tvFileName.text = firstFile?.name ?: "Unknown"
            tvFileSize.text = "Size: ${FileSizeFormatter.format(firstFile?.size ?: 0)}"
            tvFileCount.text = "${group.files.size} files"

            // শুধু Android built-in drawable ব্যবহার করুন (কোনো কাস্টম নেই)
            ivIcon.setImageResource(android.R.drawable.ic_menu_save)

            // Checkbox state
            val isSelected = selectedFiles.containsKey(group.hash)
            cbSelect.isChecked = isSelected

            // Remove previous listener to avoid double triggering
            cbSelect.setOnCheckedChangeListener(null)
            cbSelect.isChecked = isSelected
            cbSelect.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    selectedFiles[group.hash] = group.files.first()
                } else {
                    selectedFiles.remove(group.hash)
                }
                onSelectionChanged(selectedFiles.size)
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<DuplicateGroup>() {
        override fun areItemsTheSame(oldItem: DuplicateGroup, newItem: DuplicateGroup): Boolean {
            return oldItem.hash == newItem.hash
        }

        override fun areContentsTheSame(oldItem: DuplicateGroup, newItem: DuplicateGroup): Boolean {
            return oldItem == newItem
        }
    }
}