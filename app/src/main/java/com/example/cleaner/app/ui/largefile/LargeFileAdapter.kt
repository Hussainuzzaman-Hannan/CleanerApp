package com.example.cleaner.app.ui.largefile

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.R
import com.example.cleaner.app.data.models.FileInfo
import com.example.cleaner.app.utils.FileSizeFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LargeFileAdapter(
    private val onSelectionChanged: (List<FileInfo>) -> Unit
) : RecyclerView.Adapter<LargeFileAdapter.ViewHolder>() {

    private var files: List<FileInfo> = emptyList()
    private val selectedFiles = mutableSetOf<String>()

    fun submitList(newFiles: List<FileInfo>) {
        files = newFiles
        selectedFiles.clear()
        notifyDataSetChanged()
        onSelectionChanged(emptyList())
    }

    fun getSelectedFiles(): List<FileInfo> {
        return files.filter { selectedFiles.contains(it.path) }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_large_file, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(files[position])
    }

    override fun getItemCount() = files.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvFileName: TextView = itemView.findViewById(R.id.tvFileName)
        private val tvFilePath: TextView = itemView.findViewById(R.id.tvFilePath)
        private val tvFileSize: TextView = itemView.findViewById(R.id.tvFileSize)
        private val tvLastModified: TextView = itemView.findViewById(R.id.tvLastModified)
        private val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)

        fun bind(file: FileInfo) {
            tvFileName.text = file.name
            tvFilePath.text = file.path
            tvFileSize.text = FileSizeFormatter.format(file.size)

            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            tvLastModified.text = sdf.format(Date(file.lastModified))

            cbSelect.isChecked = selectedFiles.contains(file.path)
            cbSelect.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) selectedFiles.add(file.path)
                else selectedFiles.remove(file.path)
                onSelectionChanged(getSelectedFiles())
            }

            itemView.setOnClickListener {
                cbSelect.isChecked = !cbSelect.isChecked
            }
        }
    }
}
