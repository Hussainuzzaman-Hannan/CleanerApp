package com.example.cleaner.app.ui.backgroundapps

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.databinding.ItemBackgroundAppBinding

class BackgroundAppAdapter(
    private val onKillClick: (BackgroundAppInfo) -> Unit
) : ListAdapter<BackgroundAppInfo, BackgroundAppAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemBackgroundAppBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onKillClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        private val binding: ItemBackgroundAppBinding,
        private val onKillClick: (BackgroundAppInfo) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(app: BackgroundAppInfo) {
            binding.ivIcon.setImageDrawable(app.icon)
            binding.tvAppName.text = app.appName
            binding.tvMemory.text = formatMemory(app.memoryUsage)
            binding.tvImportance.text = app.importance

            binding.btnKill.setOnClickListener {
                onKillClick(app)
            }
        }

        private fun formatMemory(bytes: Long): String {
            return when {
                bytes >= 1024 * 1024 -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024 -> String.format("%.2f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<BackgroundAppInfo>() {
        override fun areItemsTheSame(oldItem: BackgroundAppInfo, newItem: BackgroundAppInfo): Boolean {
            return oldItem.packageName == newItem.packageName
        }

        override fun areContentsTheSame(oldItem: BackgroundAppInfo, newItem: BackgroundAppInfo): Boolean {
            return oldItem == newItem
        }
    }
}