package com.example.cleaner.app.ui.appmanager

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.R

class AppManagerAdapter(
    private val onItemClick: (AppInfo) -> Unit,
    private val onBackupClick: (AppInfo) -> Unit,
    private val onUninstallClick: (AppInfo) -> Unit
) : ListAdapter<AppInfo, AppManagerAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app_manager, parent, false)
        return ViewHolder(view, onItemClick, onBackupClick, onUninstallClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        itemView: View,
        private val onItemClick: (AppInfo) -> Unit,
        private val onBackupClick: (AppInfo) -> Unit,
        private val onUninstallClick: (AppInfo) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val ivIcon: ImageView = itemView.findViewById(R.id.ivIcon)
        private val tvAppName: TextView = itemView.findViewById(R.id.tvAppName)
        private val tvPackageName: TextView = itemView.findViewById(R.id.tvPackageName)
        private val tvAppSize: TextView = itemView.findViewById(R.id.tvAppSize)
        private val tvDataType: TextView = itemView.findViewById(R.id.tvDataType)
        private val btnBackup: Button = itemView.findViewById(R.id.btnBackup)
        private val btnUninstall: Button = itemView.findViewById(R.id.btnUninstall)

        fun bind(appInfo: AppInfo) {
            ivIcon.setImageDrawable(appInfo.icon)
            tvAppName.text = appInfo.appName
            tvPackageName.text = appInfo.packageName
            tvAppSize.text = formatSize(appInfo.totalSize)

            val dataInfo = "📦 ${formatSize(appInfo.appSize)} | 💾 ${formatSize(appInfo.dataSize)} | 🗑️ ${formatSize(appInfo.cacheSize)}"
            tvDataType.text = dataInfo

            // System app হলে uninstall বাটন নিষ্ক্রিয় করুন
            if (appInfo.isSystemApp) {
                btnUninstall.isEnabled = false
                btnUninstall.alpha = 0.5f
            } else {
                btnUninstall.isEnabled = true
                btnUninstall.alpha = 1.0f
            }

            itemView.setOnClickListener {
                onItemClick(appInfo)
            }

            btnBackup.setOnClickListener {
                onBackupClick(appInfo)
            }

            btnUninstall.setOnClickListener {
                onUninstallClick(appInfo)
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

    class DiffCallback : DiffUtil.ItemCallback<AppInfo>() {
        override fun areItemsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean {
            return oldItem.packageName == newItem.packageName
        }

        override fun areContentsTheSame(oldItem: AppInfo, newItem: AppInfo): Boolean {
            return oldItem == newItem
        }
    }
}