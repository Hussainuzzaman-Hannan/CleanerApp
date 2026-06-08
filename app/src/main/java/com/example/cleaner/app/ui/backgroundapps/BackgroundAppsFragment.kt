package com.example.cleaner.app.ui.backgroundapps

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.databinding.FragmentBackgroundAppsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BackgroundAppsFragment : Fragment() {

    private var _binding: FragmentBackgroundAppsBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: BackgroundAppAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBackgroundAppsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        loadBackgroundApps()

        binding.btnKillAll.setOnClickListener {
            killAllBackgroundApps()
        }

        binding.btnRefresh.setOnClickListener {
            loadBackgroundApps()
        }
    }

    private fun setupRecyclerView() {
        adapter = BackgroundAppAdapter { appInfo ->
            killApp(appInfo)
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun loadBackgroundApps() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.tvStatus.visibility = View.GONE

            val apps = withContext(Dispatchers.IO) {
                getBackgroundApps()
            }

            adapter.submitList(apps)
            binding.tvCount.text = "${apps.size} apps running in background"

            if (apps.isEmpty()) {
                binding.tvStatus.visibility = View.VISIBLE
                binding.tvStatus.text = "No background apps found"
            }

            binding.progressBar.visibility = View.GONE
        }
    }

    private fun getBackgroundApps(): List<BackgroundAppInfo> {
        val activityManager = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val packageManager = requireContext().packageManager

        val backgroundApps = mutableListOf<BackgroundAppInfo>()

        // Get running processes
        val runningProcesses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            activityManager.runningAppProcesses
        } else {
            @Suppress("DEPRECATION")
            activityManager.runningAppProcesses
        }

        runningProcesses?.forEach { process ->
            // Filter for background processes
            if (process.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
                try {
                    val appInfo = packageManager.getApplicationInfo(process.processName, 0)
                    val appName = packageManager.getApplicationLabel(appInfo).toString()
                    val icon = packageManager.getApplicationIcon(appInfo)
                    val memory = getAppMemoryUsage(process.pid)

                    backgroundApps.add(
                        BackgroundAppInfo(
                            appName = appName,
                            packageName = process.processName,
                            icon = icon,
                            memoryUsage = memory,
                            pid = process.pid,
                            importance = getImportanceString(process.importance)
                        )
                    )
                } catch (e: Exception) {
                    // System process or uninstalled app
                }
            }
        }

        // Remove duplicates and sort by memory usage
        return backgroundApps.distinctBy { it.packageName }
            .sortedByDescending { it.memoryUsage }
    }

    private fun getAppMemoryUsage(pid: Int): Long {
        val activityManager = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfoArray = activityManager.getProcessMemoryInfo(intArrayOf(pid))
        return if (memoryInfoArray.isNotEmpty()) {
            memoryInfoArray[0].totalPrivateDirty.toLong() * 1024
        } else {
            0L
        }
    }

    private fun getImportanceString(importance: Int): String {
        return when (importance) {
            ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "Foreground"
            ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "Visible"
            ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "Service"
            ActivityManager.RunningAppProcessInfo.IMPORTANCE_BACKGROUND -> "Background"
            ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "Cached"
            else -> "Unknown"
        }
    }

    private fun killApp(appInfo: BackgroundAppInfo) {
        val activityManager = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        activityManager.killBackgroundProcesses(appInfo.packageName)

        // Remove from list
        val currentList = adapter.currentList.toMutableList()
        currentList.removeAll { it.packageName == appInfo.packageName }
        adapter.submitList(currentList)
        binding.tvCount.text = "${currentList.size} apps running in background"

        // Show toast
        android.widget.Toast.makeText(
            requireContext(),
            "Killed: ${appInfo.appName}",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    private fun killAllBackgroundApps() {
        val apps = adapter.currentList
        if (apps.isEmpty()) return

        val activityManager = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        apps.forEach { app ->
            activityManager.killBackgroundProcesses(app.packageName)
        }

        adapter.submitList(emptyList())
        binding.tvCount.text = "0 apps running in background"

        android.widget.Toast.makeText(
            requireContext(),
            "Killed ${apps.size} background apps",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

data class BackgroundAppInfo(
    val appName: String,
    val packageName: String,
    val icon: android.graphics.drawable.Drawable,
    val memoryUsage: Long,
    val pid: Int,
    val importance: String
)