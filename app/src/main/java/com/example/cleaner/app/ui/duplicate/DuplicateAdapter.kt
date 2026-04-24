package com.example.cleaner.app.ui.duplicate

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.R
import com.example.cleaner.app.data.models.DuplicateGroup
import com.example.cleaner.app.data.models.FileInfo
import com.example.cleaner.app.utils.FileSizeFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DuplicateAdapter(
    private val onSelectionChanged: (Int) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_GROUP_HEADER = 0
        private const val TYPE_FILE_ITEM = 1
    }

    private data class ListItem(
        val type: Int,
        val group: DuplicateGroup? = null,
        val file: FileInfo? = null,
        val groupIndex: Int = 0
    )

    private var items: List<ListItem> = emptyList()
    private val selectedFiles = mutableSetOf<String>()

    fun submitList(groups: List<DuplicateGroup>) {
        val newItems = mutableListOf<ListItem>()
        selectedFiles.clear()

        groups.forEachIndexed { index, group ->
            newItems.add(ListItem(TYPE_GROUP_HEADER, group = group, groupIndex = index))
            group.files.forEach { file ->
                newItems.add(ListItem(TYPE_FILE_ITEM, file = file, groupIndex = index))
            }
        }

        items = newItems
        notifyDataSetChanged()
        onSelectionChanged(0)
    }

    fun getSelectedFiles(): List<FileInfo> {
        return items
            .filter { it.type == TYPE_FILE_ITEM && selectedFiles.contains(it.file?.path) }
            .mapNotNull { it.file }
    }

    override fun getItemViewType(position: Int) = items[position].type

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == TYPE_GROUP_HEADER) {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_duplicate_group, parent, false)
            GroupViewHolder(view)
        } else {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_duplicate_file, parent, false)
            FileViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = items[position]
        when (holder) {
            is GroupViewHolder -> holder.bind(item.group!!)
            is FileViewHolder -> holder.bind(item.file!!, item.groupIndex)
        }
    }

    override fun getItemCount() = items.size

    inner class GroupViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvGroupTitle: TextView = itemView.findViewById(R.id.tvGroupTitle)
        private val tvGroupInfo: TextView = itemView.findViewById(R.id.tvGroupInfo)

        fun bind(group: DuplicateGroup) {
            tvGroupTitle.text = "Group — ${group.files.size} identical files"
            tvGroupInfo.text = "Wasted: ${FileSizeFormatter.format(group.totalSize - (group.files.firstOrNull()?.size ?: 0))}"
        }
    }

    inner class FileViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvFileName: TextView = itemView.findViewById(R.id.tvFileName)
        private val tvFilePath: TextView = itemView.findViewById(R.id.tvFilePath)
        private val tvFileSize: TextView = itemView.findViewById(R.id.tvFileSize)
        private val tvLastModified: TextView = itemView.findViewById(R.id.tvLastModified)
        private val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)

        fun bind(file: FileInfo, groupIndex: Int) {
            tvFileName.text = file.name
            tvFilePath.text = file.path
            tvFileSize.text = FileSizeFormatter.format(file.size)

            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            tvLastModified.text = sdf.format(Date(file.lastModified))

            cbSelect.isChecked = selectedFiles.contains(file.path)
            cbSelect.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) selectedFiles.add(file.path)
                else selectedFiles.remove(file.path)
                onSelectionChanged(selectedFiles.size)
            }

            itemView.setOnClickListener {
                cbSelect.isChecked = !cbSelect.isChecked
            }
        }
    }
}
