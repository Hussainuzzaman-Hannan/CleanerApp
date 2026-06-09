package com.example.cleaner.app.ui.dashboard

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.net.Uri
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
import com.example.cleaner.app.utils.FileSizeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    // Quick Clean এর জন্য: কোন app এর Settings খুলতে হবে
    private var cacheQueue: List<String> = emptyList()
    private var cacheQueueIndex = 0
    private var junkFreedBytes = 0L
    private var cacheAppsCleared = 0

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

    override fun onResume() {
        super.onResume()
        // Cache queue চলছিল কিনা — পরের app এ যাও
        if (cacheQueue.isNotEmpty() && cacheQueueIndex < cacheQueue.size) {
            cacheQueueIndex++
            if (cacheQueueIndex < cacheQueue.size) {
                cacheAppsCleared++
                openAppSettingsForCache(cacheQueue[cacheQueueIndex])
            } else {
                cacheAppsCleared++
                finishQuickClean()
            }
        }
    }

    private fun setupClickListeners() {
        binding.btnQuickClean.setOnClickListener { startQuickClean() }
        binding.cardStorage.setOnClickListener   { navigateTo(NavigationDestination.STORAGE) }
        binding.cardRam.setOnClickListener       { navigateTo(NavigationDestination.RAM) }
        binding.cardBattery.setOnClickListener   { navigateTo(NavigationDestination.BATTERY) }
        binding.cardCache.setOnClickListener     { navigateTo(NavigationDestination.CACHE) }
        binding.cardApps.setOnClickListener      { navigateTo(NavigationDestination.BACKGROUND) }
        binding.cardCleanup.setOnClickListener   { navigateTo(NavigationDestination.EMPTY) }
    }

    private fun navigateTo(destination: NavigationDestination) {
        try {
            val activity = requireActivity()
            if (activity is MainActivity) activity.navigateTo(destination)
            else Toast.makeText(requireContext(), "Feature coming soon", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Feature coming soon", Toast.LENGTH_SHORT).show()
        }
    }

    // ─── Dashboard Stats ───────────────────────────────────────────────────

    private fun updateDashboard() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE

            val result = runCatching {
                withContext(Dispatchers.IO) { getDeviceStats() }
            }

            binding.progressBar.visibility = View.GONE

            result
                .onSuccess { updateUI(it) }
                .onFailure {
                    Toast.makeText(
                        requireContext(),
                        "Failed to load stats: ${it.localizedMessage}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }
    }

    private fun getDeviceStats(): DashboardStats {
        val totalStorage   = getTotalStorage()
        val freeStorage    = getFreeStorage()
        val usedStorage    = totalStorage - freeStorage
        val storagePercent = if (totalStorage > 0)
            (usedStorage.toFloat() / totalStorage * 100).toInt() else 0
        val ramInfo        = getRamInfo()
        val batteryPercent = getBatteryPercentage()
        val totalCache     = getTotalCacheSize()
        val totalFiles     = getTotalFilesCount()

        return DashboardStats(
            totalStorage, usedStorage, storagePercent,
            ramInfo.total, ramInfo.used, ramInfo.percent,
            batteryPercent, totalCache, totalFiles
        )
    }

    private fun getTotalStorage(): Long {
        val stat = StatFs(Environment.getDataDirectory().path)
        return stat.blockCountLong * stat.blockSizeLong
    }

    private fun getFreeStorage(): Long {
        val stat = StatFs(Environment.getDataDirectory().path)
        return stat.availableBlocksLong * stat.blockSizeLong
    }

    private fun getRamInfo(): RamStats {
        val am = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val total   = memInfo.totalMem
        val used    = total - memInfo.availMem
        val percent = if (total > 0) (used.toFloat() / total * 100).toInt() else 0
        return RamStats(total, used, percent)
    }

    private fun getBatteryPercentage(): Int {
        return try {
            val intent = requireContext().registerReceiver(
                null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        } catch (e: Exception) { 0 }
    }

    private fun getTotalCacheSize(): Long =
        getDirectorySize(requireContext().cacheDir)

    private fun getDirectorySize(dir: File): Long {
        var size = 0L
        dir.listFiles()?.forEach { file ->
            size += if (file.isDirectory) getDirectorySize(file) else file.length()
        }
        return size
    }

    private fun getTotalFilesCount(): Int {
        val dirs = listOf(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        )
        return dirs.filter { it.exists() }.sumOf { countFiles(it) }
    }

    private fun countFiles(dir: File): Int {
        var count = 0
        dir.listFiles()?.forEach { count += if (it.isDirectory) countFiles(it) else 1 }
        return count
    }

    // ─── Quick Clean ────────────────────────────────────────────────────────

    private fun startQuickClean() {
        binding.btnQuickClean.isEnabled = false
        binding.cardCleanResult.visibility = View.GONE
        binding.cardCleanProgress.visibility = View.VISIBLE
        junkFreedBytes = 0L
        cacheAppsCleared = 0
        cacheQueue = emptyList()
        cacheQueueIndex = 0

        lifecycleScope.launch {
            // ─ Step 1: Junk files (ExternalStorage) ─
            setCleanStep("🔍 Scanning junk files...")
            val junkResult = runCatching {
                withContext(Dispatchers.IO) { scanAndDeleteJunk() }
            }
            junkFreedBytes = junkResult.getOrDefault(0L)

            // ─ Step 2: App own cache ─
            setCleanStep("🗑️ Clearing app cache...")
            runCatching {
                withContext(Dispatchers.IO) {
                    deleteRecursively(requireContext().cacheDir)
                    val tempDir = File(requireContext().filesDir, "temp")
                    if (tempDir.exists()) deleteRecursively(tempDir)
                }
            }

            // ─ Step 3: Top 5 cache-heavy apps ─
            setCleanStep("📱 Finding top cache apps...")
            val topApps = withContext(Dispatchers.IO) { getTopCacheApps(limit = 5) }

            if (topApps.isNotEmpty()) {
                setCleanStep("📱 Clearing cache: app 1 / ${topApps.size}...")
                cacheQueue = topApps
                cacheQueueIndex = 0
                delay(500)
                openAppSettingsForCache(topApps[0])
                // onResume() বাকি queue handle করবে
            } else {
                // Cache apps না পেলে সরাসরি finish
                finishQuickClean()
            }
        }
    }

    /**
     * ExternalStorage এ থাকা জাঙ্ক ফাইল খোঁজে এবং delete করে।
     * এগুলো shared storage এ থাকে — root ছাড়াই access করা যায়।
     */
    private fun scanAndDeleteJunk(): Long {
        var freed = 0L
        val junkExtensions = setOf(
            ".tmp", ".temp", ".log", ".bak", ".old",
            ".dmp", ".crash", ".trace"
        )

        // Android/data এ প্রতিটি app এর cache folder
        val androidData = File(
            Environment.getExternalStorageDirectory(),
            "Android/data"
        )
        if (androidData.exists() && androidData.canRead()) {
            androidData.listFiles()?.forEach { appDir ->
                val cacheDir = File(appDir, "cache")
                if (cacheDir.exists() && cacheDir.canWrite()) {
                    freed += deleteDirectoryContents(cacheDir)
                }
            }
        }

        // Downloads এ জাঙ্ক extension ফাইল
        val downloadsDir = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DOWNLOADS
        )
        if (downloadsDir.exists()) {
            downloadsDir.walkTopDown()
                .filter { it.isFile && it.extension.lowercase() in junkExtensions.map { e -> e.trimStart('.') } }
                .forEach { file ->
                    freed += file.length()
                    file.delete()
                }
        }

        // খালি folder delete করো
        freed += deleteEmptyFolders(Environment.getExternalStorageDirectory())

        return freed
    }

    private fun deleteDirectoryContents(dir: File): Long {
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            freed += file.length()
            if (file.isDirectory) freed += deleteDirectoryContents(file)
            file.delete()
        }
        return freed
    }

    private fun deleteEmptyFolders(dir: File): Long {
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                freed += deleteEmptyFolders(file)
                if (file.listFiles().isNullOrEmpty()) {
                    freed += 4096 // directory entry size estimate
                    file.delete()
                }
            }
        }
        return freed
    }

    /**
     * সবচেয়ে বেশি cache আছে এমন top N app এর packageName return করে।
     * Accessibility Service দিয়ে এদের Settings খুলে auto-clear করা হবে।
     */
    private fun getTopCacheApps(limit: Int): List<String> {
        return try {
            val pm = requireContext().packageManager
            val installedApps = pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 } // user apps only

            // প্রতিটি app এর external cache dir এর size মাপো
            installedApps
                .mapNotNull { app ->
                    val extCache = File(
                        Environment.getExternalStorageDirectory(),
                        "Android/data/${app.packageName}/cache"
                    )
                    val size = if (extCache.exists()) getDirectorySize(extCache) else 0L
                    if (size > 1024 * 1024) app.packageName to size else null // 1MB এর বেশি হলে নাও
                }
                .sortedByDescending { it.second }
                .take(limit)
                .map { it.first }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun openAppSettingsForCache(packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
            setCleanStep("📱 Clear cache: ${cacheQueueIndex + 1} / ${cacheQueue.size}")
        } catch (e: Exception) {
            // এই app skip করো
            cacheQueueIndex++
            if (cacheQueueIndex < cacheQueue.size) {
                openAppSettingsForCache(cacheQueue[cacheQueueIndex])
            } else {
                finishQuickClean()
            }
        }
    }

    private fun finishQuickClean() {
        if (_binding == null) return

        binding.cardCleanProgress.visibility = View.GONE
        binding.btnQuickClean.isEnabled = true

        // Result দেখাও
        val totalFreed = junkFreedBytes
        binding.tvResultJunk.text = "🗑️ Junk files: ${FileSizeFormatter.format(junkFreedBytes)} deleted"
        binding.tvResultCache.text = "📱 Cache: $cacheAppsCleared apps cleared"
        binding.tvResultTotal.text = "💾 Total freed: ${FileSizeFormatter.format(totalFreed)}"
        binding.cardCleanResult.visibility = View.VISIBLE

        // ৫ সেকেন্ড পর result card লুকাও
        binding.cardCleanResult.postDelayed({
            if (_binding != null) {
                binding.cardCleanResult.visibility = View.GONE
            }
        }, 5000)

        // Dashboard refresh করো
        updateDashboard()

        // Queue রিসেট
        cacheQueue = emptyList()
        cacheQueueIndex = 0
    }

    private fun setCleanStep(message: String) {
        if (_binding != null) binding.tvCleanStep.text = message
    }

    private fun deleteRecursively(file: File): Boolean {
        var success = true
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                if (!deleteRecursively(child)) success = false
            }
        }
        return if (file.delete()) success else false
    }

    // ─── UI ────────────────────────────────────────────────────────────────

    private fun updateUI(stats: DashboardStats) {
        binding.tvStorageUsed.text       = FileSizeFormatter.format(stats.usedStorage)
        binding.tvStorageTotal.text      = "/ ${FileSizeFormatter.format(stats.totalStorage)}"
        binding.progressStorage.progress = stats.storagePercent
        binding.tvStoragePercent.text    = "${stats.storagePercent}%"

        binding.tvRamUsed.text       = FileSizeFormatter.format(stats.usedRam)
        binding.tvRamTotal.text      = "/ ${FileSizeFormatter.format(stats.totalRam)}"
        binding.progressRam.progress = stats.ramPercent
        binding.tvRamPercent.text    = "${stats.ramPercent}%"

        binding.progressBattery.progress = stats.batteryPercent
        binding.tvBatteryPercent.text    = "${stats.batteryPercent}%"

        when {
            stats.batteryPercent < 15 -> {
                binding.ivBattery.setImageResource(R.drawable.ic_battery_low)
                binding.tvBatteryPercent.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.error)
                )
            }
            stats.batteryPercent < 30 -> {
                binding.ivBattery.setImageResource(R.drawable.ic_battery_medium)
                binding.tvBatteryPercent.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.warning)
                )
            }
            else -> {
                binding.ivBattery.setImageResource(R.drawable.ic_battery_full)
                binding.tvBatteryPercent.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.success)
                )
            }
        }

        binding.tvCacheSize.text  = FileSizeFormatter.format(stats.totalCache)
        binding.tvFilesCount.text = "${stats.totalFiles} files"

        // Device status message
        binding.tvDeviceStatus.text = when {
            stats.storagePercent > 85 -> "⚠️ Storage almost full!"
            stats.ramPercent > 80     -> "⚠️ RAM usage is high"
            else                      -> "✅ Your device is running smoothly"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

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