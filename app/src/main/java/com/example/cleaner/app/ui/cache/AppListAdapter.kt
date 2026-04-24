package com.example.cleaner.app.ui.cache

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.cleaner.app.R
import com.example.cleaner.app.utils.FileSizeFormatter

class AppListAdapter(
    private val onAppSelected: (AppInfo, Boolean) -> Unit
) : RecyclerView.Adapter<AppListAdapter.ViewHolder>() {

    private var apps: List<AppInfo> = emptyList()
    private val selectedStates = mutableMapOf<String, Boolean>()

    val currentList: List<AppInfo>
        get() = apps

    fun submitList(newApps: List<AppInfo>) {
        apps = newApps
        selectedStates.clear()
        notifyDataSetChanged()
    }

    fun selectAll(selected: Boolean) {
        apps.forEach { app ->
            selectedStates[app.packageName] = selected
            onAppSelected(app, selected)
        }
        notifyDataSetChanged()
    }

    fun clearSelection() {
        selectedStates.clear()
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(apps[position])
    }

    override fun getItemCount(): Int = apps.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivAppIcon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        private val tvAppName: TextView = itemView.findViewById(R.id.tvAppName)
        private val tvPackageName: TextView = itemView.findViewById(R.id.tvPackageName)
        private val tvCacheSize: TextView = itemView.findViewById(R.id.tvCacheSize)
        private val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)

        fun bind(app: AppInfo) {
            ivAppIcon.setImageDrawable(app.icon)
            tvAppName.text = app.appName
            tvPackageName.text = app.packageName
            tvCacheSize.text = "Cache: ${FileSizeFormatter.format(app.cacheSize)}"

            cbSelect.isChecked = selectedStates[app.packageName] ?: false
            cbSelect.setOnCheckedChangeListener { _, isChecked ->
                selectedStates[app.packageName] = isChecked
                onAppSelected(app, isChecked)
            }

            itemView.setOnClickListener {
                cbSelect.isChecked = !cbSelect.isChecked
            }
        }
    }
}
