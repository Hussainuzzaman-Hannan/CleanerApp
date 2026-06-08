package com.example.cleaner.app.ui.emptyfolder

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.databinding.ItemEmptyFolderBinding
import java.text.SimpleDateFormat
import java.util.*

class EmptyFolderAdapter(
    private val onDeleteClick: (EmptyFolderInfo) -> Unit
) : RecyclerView.Adapter<EmptyFolderAdapter.ViewHolder>() {

    private var folders = listOf<EmptyFolderInfo>()

    fun submitList(list: List<EmptyFolderInfo>) {
        folders = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemEmptyFolderBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onDeleteClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(folders[position])
    }

    override fun getItemCount(): Int = folders.size

    class ViewHolder(
        private val binding: ItemEmptyFolderBinding,
        private val onDeleteClick: (EmptyFolderInfo) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(folder: EmptyFolderInfo) {
            binding.tvFolderName.text = folder.name
            binding.tvFolderPath.text = folder.path

            val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            binding.tvLastModified.text = "Last modified: ${dateFormat.format(Date(folder.lastModified))}"

            binding.btnDelete.setOnClickListener {
                onDeleteClick(folder)
            }
        }
    }
}