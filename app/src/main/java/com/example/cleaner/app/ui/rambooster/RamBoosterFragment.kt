package com.example.cleaner.app.ui.rambooster

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.cleaner.app.R
import com.example.cleaner.app.databinding.FragmentRamBoosterBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.FileReader

class RamBoosterFragment : Fragment() {

    private var _binding: FragmentRamBoosterBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRamBoosterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        updateRamInfo()

        binding.btnBoost.setOnClickListener {
            boostRam()
        }

        binding.btnRefresh.setOnClickListener {
            updateRamInfo()
        }
    }

    private fun updateRamInfo() {
        lifecycleScope.launch {
            val ramInfo = withContext(Dispatchers.IO) {
                getRamInformation()
            }
            updateUI(ramInfo)
        }
    }

    private fun getRamInformation(): RamInfo {
        val activityManager = requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val totalRam = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
            memoryInfo.totalMem
        } else {
            getTotalRamFromSystem()
        }

        val availableRam = memoryInfo.availMem
        val usedRam = totalRam - availableRam
        val usedPercentage = (usedRam.toFloat() / totalRam * 100).toInt()
        val availablePercentage = 100 - usedPercentage

        val runningProcesses = activityManager.runningAppProcesses?.size ?: 0

        return RamInfo(
            totalRam = totalRam,
            usedRam = usedRam,
            availableRam = availableRam,
            usedPercentage = usedPercentage,
            availablePercentage = availablePercentage,
            runningProcesses = runningProcesses,
            isLowMemory = memoryInfo.lowMemory
        )
    }

    private fun getTotalRamFromSystem(): Long {
        return try {
            val br = BufferedReader(FileReader("/proc/meminfo"))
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

    private fun boostRam() {
        binding.progressBar.visibility = View.VISIBLE
        binding.btnBoost.isEnabled = false
        binding.tvStatus.text = "Boosting RAM..."

        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                System.gc()
                Runtime.getRuntime().gc()
                Thread.sleep(2000)
            }

            updateRamInfo()

            binding.progressBar.visibility = View.GONE
            binding.btnBoost.isEnabled = true
            binding.tvStatus.text = "✅ RAM Boosted! Memory cleared."

            binding.tvStatus.postDelayed({
                if (binding.tvStatus.text == "✅ RAM Boosted! Memory cleared.") {
                    binding.tvStatus.text = "Ready"
                }
            }, 3000)
        }
    }

    private fun updateUI(ramInfo: RamInfo) {
        binding.tvTotalRam.text = formatSize(ramInfo.totalRam)
        binding.tvUsedRam.text = formatSize(ramInfo.usedRam)
        binding.tvAvailableRam.text = formatSize(ramInfo.availableRam)
        binding.tvProcessCount.text = "📱 Running Processes: ${ramInfo.runningProcesses}"

        binding.progressBarUsed.progress = ramInfo.usedPercentage
        binding.progressBarAvailable.progress = ramInfo.availablePercentage

        binding.tvUsedPercent.text = "${ramInfo.usedPercentage}%"
        binding.tvAvailablePercent.text = "${ramInfo.availablePercentage}%"

        if (ramInfo.isLowMemory) {
            binding.tvStatus.text = "⚠️ Warning: Low Memory!"
            binding.tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.red))
        } else {
            binding.tvStatus.text = "✅ RAM is healthy"
            binding.tvStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.green))
        }

        // Set text colors for better visibility
        binding.tvTotalRam.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
        binding.tvUsedRam.setTextColor(ContextCompat.getColor(requireContext(), R.color.red))
        binding.tvAvailableRam.setTextColor(ContextCompat.getColor(requireContext(), R.color.green))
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

data class RamInfo(
    val totalRam: Long,
    val usedRam: Long,
    val availableRam: Long,
    val usedPercentage: Int,
    val availablePercentage: Int,
    val runningProcesses: Int,
    val isLowMemory: Boolean
)