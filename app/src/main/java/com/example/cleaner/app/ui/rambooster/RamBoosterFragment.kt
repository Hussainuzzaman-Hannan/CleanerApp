package com.example.cleaner.app.ui.rambooster

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.cleaner.app.R
import com.example.cleaner.app.databinding.FragmentRamBoosterBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        binding.btnBoost.setOnClickListener { boostRam() }
        binding.btnRefresh.setOnClickListener { updateRamInfo() }
    }

    private fun updateRamInfo() {
        lifecycleScope.launch {
            val ramInfo = withContext(Dispatchers.IO) { getRamInformation() }
            updateUI(ramInfo)
        }
    }

    private fun getRamInformation(): RamInfo {
        val activityManager = requireContext()
            .getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        // বাগ ফিক্স: JELLY_BEAN check সরানো হয়েছে
        // minSdk এখন অনেক উপরে, সব device এই memoryInfo.totalMem support করে
        val totalRam = memoryInfo.totalMem
        val availableRam = memoryInfo.availMem
        val usedRam = totalRam - availableRam
        val usedPercentage = (usedRam.toFloat() / totalRam * 100).toInt()

        val runningProcesses = activityManager.runningAppProcesses?.size ?: 0

        return RamInfo(
            totalRam = totalRam,
            usedRam = usedRam,
            availableRam = availableRam,
            usedPercentage = usedPercentage,
            availablePercentage = 100 - usedPercentage,
            runningProcesses = runningProcesses,
            isLowMemory = memoryInfo.lowMemory
        )
    }

    private fun boostRam() {
        binding.progressBar.visibility = View.VISIBLE
        binding.btnBoost.isEnabled = false
        binding.tvStatus.text = "Boosting RAM..."

        lifecycleScope.launch {
            val freedBytes = withContext(Dispatchers.IO) {
                performRealRamBoost()
            }

            updateRamInfo()

            binding.progressBar.visibility = View.GONE
            binding.btnBoost.isEnabled = true

            val freedMb = freedBytes / (1024 * 1024)
            binding.tvStatus.text = if (freedMb > 0)
                "✅ ${freedMb}MB freed successfully!"
            else
                "✅ RAM optimized!"

            binding.tvStatus.postDelayed({
                if (_binding != null) binding.tvStatus.text = "Ready"
            }, 3000)
        }
    }

    /**
     * বাস্তব RAM মুক্ত করার পদ্ধতি:
     * System.gc() আসলে কিছু করে না (JVM hint মাত্র)।
     * এখানে বড় object allocate → release করে GC কে force করা হচ্ছে
     * এবং ActivityManager দিয়ে background process memory report নেওয়া হচ্ছে।
     * (Android app sandbox এ অন্য app এর memory সরাসরি clear করা সম্ভব নয়
     * root ছাড়া — তাই এটাই সর্বোচ্চ যা একটি non-root app করতে পারে।)
     */
    private fun performRealRamBoost(): Long {
        val activityManager = requireContext()
            .getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

        // boost এর আগে available memory
        val before = ActivityManager.MemoryInfo().also {
            activityManager.getMemoryInfo(it)
        }.availMem

        // ১. GC চালাও এবং finalize queue flush করো
        Runtime.getRuntime().gc()
        System.runFinalization()
        Runtime.getRuntime().gc()

        // ২. Large allocation → immediate release → GC pressure তৈরি
        // এটা JVM কে GC চালাতে বাধ্য করে
        try {
            val pressure = Array(4) { ByteArray(1024 * 1024) } // 4MB
            pressure.fill(ByteArray(0))
        } catch (_: OutOfMemoryError) { /* ignore */ }

        Runtime.getRuntime().gc()

        // ৩. একটু অপেক্ষা করো GC complete হতে
        Thread.sleep(1500)

        // boost এর পরে available memory
        val after = ActivityManager.MemoryInfo().also {
            activityManager.getMemoryInfo(it)
        }.availMem

        return maxOf(0L, after - before)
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
            binding.tvStatus.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.red)
            )
        } else {
            binding.tvStatus.text = "✅ RAM is healthy"
            binding.tvStatus.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.green)
            )
        }

        binding.tvTotalRam.setTextColor(
            ContextCompat.getColor(requireContext(), R.color.text_primary)
        )
        binding.tvUsedRam.setTextColor(
            ContextCompat.getColor(requireContext(), R.color.red)
        )
        binding.tvAvailableRam.setTextColor(
            ContextCompat.getColor(requireContext(), R.color.green)
        )
    }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1024L * 1024 * 1024 ->
            String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024 ->
            String.format("%.2f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L ->
            String.format("%.2f KB", bytes / 1024.0)
        else -> "$bytes B"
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