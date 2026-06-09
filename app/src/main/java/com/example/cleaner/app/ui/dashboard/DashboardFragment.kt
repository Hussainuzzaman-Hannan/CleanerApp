package com.example.cleaner.app.ui.dashboard

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.cleaner.app.MainActivity
import com.example.cleaner.app.NavigationDestination
import com.example.cleaner.app.R
import com.example.cleaner.app.databinding.FragmentDashboardBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        updateDashboard()
        setupClickListeners()
    }

    private fun setupClickListeners() {
        // Quick Clean Button
        binding.btnQuickClean.setOnClickListener {
            quickClean()
        }

        // Feature Cards
        binding.cardStorage.setOnClickListener {
            navigateTo(NavigationDestination.STORAGE)
        }

        binding.cardRam.setOnClickListener {
            navigateTo(NavigationDestination.RAM)
        }

        binding.cardBattery.setOnClickListener {
            navigateTo(NavigationDestination.BATTERY)
        }

        binding.cardCache.setOnClickListener {
            navigateTo(NavigationDestination.CACHE)
        }

        binding.cardApps.setOnClickListener {
            navigateTo(NavigationDestination.BACKGROUND)
        }

        binding.cardCleanup.setOnClickListener {
            navigateTo(NavigationDestination.EMPTY)
        }
    }

    private fun navigateTo(destination: NavigationDestination) {
        try {
            val activity = requireActivity()
            if (activity is MainActivity) {
                activity.navigateTo(destination)
            } else {
                Toast.makeText(requireContext(), "Feature coming soon", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Feature coming soon", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateDashboard() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE

            val stats = withContext(Dispatchers.IO) {
                getDeviceStats()
            }

            updateUI(stats)
            binding.progressBar.visibility = View.GONE
        }
    }

    private fun getDeviceStats(): DashboardStats {
        val totalStorage = getTotalStorage()
        val freeStorage = getFreeStorage()
        val usedStorage = totalStorage - freeStorage
        val storagePercent = if (totalStorage > 0) (usedStorage.toFloat() / totalStorage * 100).toInt() else 0

        val ramInfo = getRamInfo()

        val batteryPercent = getBatteryPercentage()

        val totalCache = getTotalCacheSize()

        val totalFiles = getTotalFilesCount()

        return DashboardStats(
            totalStorage = totalStorage,
            usedStorage = usedStorage,
            storagePercent = storagePercent,
            totalRam = ramInfo.total,
            usedRam = ramInfo.used,
            ramPercent = ramInfo.percent,
            batteryPercent = batteryPercent,
            totalCache = totalCache,
            totalFiles = totalFiles
        )
    }

    private fun getTotalStorage(): Long {
        val path = Environment.getDataDirectory().path
        val stat = StatFs(path)
        return stat.blockCountLong * stat.blockSizeLong
    }

    private fun getFreeStorage(): Long {
        val path = Environment.getDataDirectory().path
        val stat = StatFs(path)
        return stat.availableBlocksLong * stat.blockSizeLong
    }

    private fun getRamInfo(): RamStats {
        val activityManager = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val total = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
            memoryInfo.totalMem
        } else {
            getTotalRamFromSystem()
        }

        val available = memoryInfo.availMem
        val used = total - available
        val percent = if (total > 0) (used.toFloat() / total * 100).toInt() else 0

        return RamStats(total, used, percent)
    }

    private fun getTotalRamFromSystem(): Long {
        return try {
            val br = java.io.BufferedReader(java.io.FileReader("/proc/meminfo"))
            val line = br.readLine()
            br.close()
            val parts = line.split("\\s+".toRegex())
            if (parts.size >= 2) {
                parts[1].toLong() * 1024
            } else {
                0L
            }
        } catch (e: Exception) {
            0L
        }
    }

    private fun getBatteryPercentage(): Int {
        val batteryIntent = requireContext().registerReceiver(null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100 / scale) else 0
    }

    private fun getTotalCacheSize(): Long {
        var totalCache = 0L
        try {
            val cacheDir = requireContext().cacheDir
            totalCache = getDirectorySize(cacheDir)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return totalCache
    }

    private fun getDirectorySize(directory: File): Long {
        var size = 0L
        try {
            directory.listFiles()?.forEach { file ->
                size += if (file.isDirectory) {
                    getDirectorySize(file)
                } else {
                    file.length()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return size
    }

    private fun getTotalFilesCount(): Int {
        var count = 0
        try {
            val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dcimDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)

            if (picturesDir.exists()) count += countFiles(picturesDir)
            if (downloadDir.exists()) count += countFiles(downloadDir)
            if (dcimDir.exists()) count += countFiles(dcimDir)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return count
    }

    private fun countFiles(directory: File): Int {
        var count = 0
        try {
            directory.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    count += countFiles(file)
                } else {
                    count++
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return count
    }

    private fun updateUI(stats: DashboardStats) {
        // Storage
        binding.tvStorageUsed.text = formatSize(stats.usedStorage)
        binding.tvStorageTotal.text = "/ ${formatSize(stats.totalStorage)}"
        binding.progressStorage.progress = stats.storagePercent
        binding.tvStoragePercent.text = "${stats.storagePercent}%"

        // RAM
        binding.tvRamUsed.text = formatSize(stats.usedRam)
        binding.tvRamTotal.text = "/ ${formatSize(stats.totalRam)}"
        binding.progressRam.progress = stats.ramPercent
        binding.tvRamPercent.text = "${stats.ramPercent}%"

        // Battery
        binding.progressBattery.progress = stats.batteryPercent
        binding.tvBatteryPercent.text = "${stats.batteryPercent}%"

        // Set battery icon and color based on percentage
        when {
            stats.batteryPercent < 15 -> {
                binding.ivBattery.setImageResource(R.drawable.ic_battery_low)
                binding.tvBatteryPercent.setTextColor(ContextCompat.getColor(requireContext(), R.color.error))
            }
            stats.batteryPercent < 30 -> {
                binding.ivBattery.setImageResource(R.drawable.ic_battery_medium)
                binding.tvBatteryPercent.setTextColor(ContextCompat.getColor(requireContext(), R.color.warning))
            }
            else -> {
                binding.ivBattery.setImageResource(R.drawable.ic_battery_full)
                binding.tvBatteryPercent.setTextColor(ContextCompat.getColor(requireContext(), R.color.success))
            }
        }

        // Cache
        binding.tvCacheSize.text = formatSize(stats.totalCache)

        // Files
        binding.tvFilesCount.text = "${stats.totalFiles} files"
    }

    private fun quickClean() {
        lifecycleScope.launch {
            binding.btnQuickClean.isEnabled = false
            binding.btnQuickClean.text = "Cleaning..."

            withContext(Dispatchers.IO) {
                // Clear app cache
                val cacheDir = requireContext().cacheDir
                deleteRecursively(cacheDir)

                // Clear temp files
                val tempDir = File(requireContext().filesDir, "temp")
                if (tempDir.exists()) {
                    deleteRecursively(tempDir)
                }
            }

            updateDashboard()

            binding.btnQuickClean.isEnabled = true
            binding.btnQuickClean.text = "Quick Clean"
            Toast.makeText(requireContext(), "Quick clean completed!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun deleteRecursively(file: File): Boolean {
        var success = true
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                if (!deleteRecursively(child)) {
                    success = false
                }
            }
        }
        return if (file.delete()) success else false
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

// Helper data classes
data class DashboardStats(
    val totalStorage: Long,
    val usedStorage: Long,
    val storagePercent: Int,
    val totalRam: Long,
    val usedRam: Long,
    val ramPercent: Int,
    val batteryPercent: Int,
    val totalCache: Long,
    val totalFiles: Int
)

data class RamStats(
    val total: Long,
    val used: Long,
    val percent: Int
)