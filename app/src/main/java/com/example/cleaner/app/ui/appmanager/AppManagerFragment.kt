package com.example.cleaner.app.ui.appmanager

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.R
import com.example.cleaner.app.databinding.FragmentAppManagerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class AppManagerFragment : Fragment() {

    private var _binding: FragmentAppManagerBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: AppManagerAdapter
    private val appList = mutableListOf<AppInfo>()
    private var showSystemApps = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAppManagerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupListeners()
        loadApps()
    }

    private fun setupRecyclerView() {
        adapter = AppManagerAdapter(
            onItemClick = { appInfo ->
                showAppDetails(appInfo)
            },
            onBackupClick = { appInfo ->
                backupApp(appInfo)
            },
            onUninstallClick = { appInfo ->
                uninstallApp(appInfo)
            }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnRefresh.setOnClickListener {
            loadApps()
        }

        binding.chkShowSystem.setOnCheckedChangeListener { _, isChecked ->
            showSystemApps = isChecked
            filterApps()
        }

        binding.btnSortSize.setOnClickListener {
            sortBySize()
        }

        binding.btnSortName.setOnClickListener {
            sortByName()
        }
    }

    private fun loadApps() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.tvStatus.text = "Loading apps..."

            val apps = withContext(Dispatchers.IO) {
                getInstalledApps()
            }

            appList.clear()
            appList.addAll(apps)
            filterApps()

            binding.progressBar.visibility = View.GONE
            binding.tvStatus.text = "${appList.size} apps found"
        }
    }

    private fun getInstalledApps(): List<AppInfo> {
        val pm = requireContext().packageManager
        val installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val apps = mutableListOf<AppInfo>()

        for (appInfo in installedApps) {
            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            val appSize = getAppSize(appInfo)
            val appDataSize = getAppDataSize(appInfo)
            val cacheSize = getCacheSize(appInfo)

            apps.add(
                AppInfo(
                    appName = pm.getApplicationLabel(appInfo).toString(),
                    packageName = appInfo.packageName,
                    icon = pm.getApplicationIcon(appInfo),
                    isSystemApp = isSystemApp,
                    appSize = appSize,
                    dataSize = appDataSize,
                    cacheSize = cacheSize,
                    totalSize = appSize + appDataSize + cacheSize,
                    installDate = getInstallDate(appInfo),
                    versionName = getVersionName(appInfo.packageName)
                )
            )
        }

        return apps.sortedByDescending { it.totalSize }
    }

    private fun getAppSize(appInfo: ApplicationInfo): Long {
        return try {
            val sourceDir = File(appInfo.sourceDir)
            if (sourceDir.exists()) sourceDir.length() else 0L
        } catch (e: Exception) {
            0L
        }
    }

    private fun getAppDataSize(appInfo: ApplicationInfo): Long {
        return try {
            val dataDir = File(appInfo.dataDir)
            getDirectorySize(dataDir)
        } catch (e: Exception) {
            0L
        }
    }

    private fun getCacheSize(appInfo: ApplicationInfo): Long {
        return try {
            val cacheDir = File(appInfo.dataDir, "cache")
            getDirectorySize(cacheDir)
        } catch (e: Exception) {
            0L
        }
    }

    private fun getDirectorySize(directory: File): Long {
        var size = 0L
        try {
            if (directory.exists()) {
                directory.listFiles()?.forEach { file ->
                    size += if (file.isDirectory) {
                        getDirectorySize(file)
                    } else {
                        file.length()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return size
    }

    private fun getInstallDate(appInfo: ApplicationInfo): Long {
        return try {
            val pm = requireContext().packageManager
            val packageInfo = pm.getPackageInfo(appInfo.packageName, 0)
            packageInfo.firstInstallTime
        } catch (e: Exception) {
            0L
        }
    }

    private fun getVersionName(packageName: String): String {
        return try {
            val pm = requireContext().packageManager
            val packageInfo = pm.getPackageInfo(packageName, 0)
            packageInfo.versionName ?: "Unknown"
        } catch (e: Exception) {
            "Unknown"
        }
    }

    private fun filterApps() {
        val filtered = if (showSystemApps) {
            appList.toList()
        } else {
            appList.filter { !it.isSystemApp }
        }
        adapter.submitList(filtered)
        binding.tvStatus.text = "${filtered.size} apps (${if (showSystemApps) "including" else "excluding"} system apps)"
    }

    private fun sortBySize() {
        val currentList = adapter.currentList.toList()
        val sorted = currentList.sortedByDescending { it.totalSize }
        adapter.submitList(sorted)
        Toast.makeText(requireContext(), "Sorted by size", Toast.LENGTH_SHORT).show()
    }

    private fun sortByName() {
        val currentList = adapter.currentList.toList()
        val sorted = currentList.sortedBy { it.appName.lowercase() }
        adapter.submitList(sorted)
        Toast.makeText(requireContext(), "Sorted by name", Toast.LENGTH_SHORT).show()
    }

    private fun showAppDetails(appInfo: AppInfo) {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(appInfo.appName)
            .setMessage("""
                Package: ${appInfo.packageName}
                Version: ${appInfo.versionName}
                App Size: ${formatSize(appInfo.appSize)}
                Data Size: ${formatSize(appInfo.dataSize)}
                Cache Size: ${formatSize(appInfo.cacheSize)}
                Total: ${formatSize(appInfo.totalSize)}
                Type: ${if (appInfo.isSystemApp) "System App" else "User App"}
            """.trimIndent())
            .setPositiveButton("OK") { _, _ -> }
            .setNeutralButton("Open Settings") { _, _ ->
                openAppSettings(appInfo.packageName)
            }
            .show()
    }

    private fun backupApp(appInfo: AppInfo) {
        lifecycleScope.launch {
            Toast.makeText(requireContext(), "Backing up ${appInfo.appName}...", Toast.LENGTH_SHORT).show()

            val success = withContext(Dispatchers.IO) {
                try {
                    val pm = requireContext().packageManager
                    val sourceFile = File(pm.getApplicationInfo(appInfo.packageName, 0).sourceDir)

                    val backupDir = File(
                        Environment.getExternalStorageDirectory(),
                        "CleanerApp/Backups"
                    )
                    if (!backupDir.exists()) {
                        backupDir.mkdirs()
                    }

                    val destFile = File(backupDir, "${appInfo.appName}_${appInfo.versionName}.apk")

                    FileInputStream(sourceFile).use { input ->
                        FileOutputStream(destFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    true
                } catch (e: Exception) {
                    e.printStackTrace()
                    false
                }
            }

            if (success) {
                Toast.makeText(requireContext(), "Backup successful!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(requireContext(), "Backup failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun uninstallApp(appInfo: AppInfo) {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Uninstall ${appInfo.appName}")
            .setMessage("Are you sure you want to uninstall this app?")
            .setPositiveButton("Uninstall") { _, _ ->
                try {
                    val intent = android.content.Intent(android.content.Intent.ACTION_UNINSTALL_PACKAGE)
                    intent.data = Uri.parse("package:${appInfo.packageName}")
                    startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "Cannot uninstall system app", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openAppSettings(packageName: String) {
        try {
            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            intent.data = Uri.parse("package:$packageName")
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Cannot open settings", Toast.LENGTH_SHORT).show()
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

data class AppInfo(
    val appName: String,
    val packageName: String,
    val icon: android.graphics.drawable.Drawable,
    val isSystemApp: Boolean,
    val appSize: Long,
    val dataSize: Long,
    val cacheSize: Long,
    val totalSize: Long,
    val installDate: Long,
    val versionName: String
)