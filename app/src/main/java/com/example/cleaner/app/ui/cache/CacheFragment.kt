package com.example.cleaner.app.ui.cache

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.databinding.FragmentCacheBinding
import com.example.cleaner.app.service.CacheCleanerService
import com.example.cleaner.app.utils.FileSizeFormatter

class CacheFragment : Fragment() {

    private var _binding: FragmentCacheBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: CacheViewModel
    private lateinit var adapter: AppListAdapter
    private val selectedApps = mutableSetOf<String>()

    // Sequential auto-clear এর জন্য
    private var clearQueue: List<String> = emptyList()
    private var clearIndex = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCacheBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(this)[CacheViewModel::class.java]

        setupRecyclerView()
        observeViewModel()
        setupButtons()

        viewModel.loadInstalledApps(requireContext())
    }

    override fun onResume() {
        super.onResume()
        updateServiceBanner()

        // Sequential clear চলছিল কিনা — পরের app এ যাও
        if (clearQueue.isNotEmpty() && clearIndex < clearQueue.size) {
            advanceClearQueue()
        }
    }

    private fun setupRecyclerView() {
        adapter = AppListAdapter { appInfo, isSelected ->
            if (isSelected) selectedApps.add(appInfo.packageName)
            else selectedApps.remove(appInfo.packageName)
            updateClearButton()
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun observeViewModel() {
        viewModel.appList.observe(viewLifecycleOwner) { apps ->
            adapter.submitList(apps)
        }
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            binding.btnScan.isEnabled = !isLoading
        }
        viewModel.statusMessage.observe(viewLifecycleOwner) { msg ->
            binding.tvStatus.text = msg
        }
        viewModel.totalCacheSize.observe(viewLifecycleOwner) { size ->
            binding.tvTotalCache.text = "Total cache: ${FileSizeFormatter.format(size)}"
        }
    }

    private fun setupButtons() {
        binding.btnScan.setOnClickListener {
            selectedApps.clear()
            clearQueue = emptyList()
            clearIndex = 0
            adapter.clearSelection()
            updateClearButton()
            viewModel.loadInstalledApps(requireContext())
        }

        binding.btnSelectAll.setOnClickListener {
            val currentList = adapter.currentList
            if (selectedApps.size == currentList.size && currentList.isNotEmpty()) {
                selectedApps.clear()
                adapter.selectAll(false)
            } else {
                selectedApps.clear()
                currentList.forEach { selectedApps.add(it.packageName) }
                adapter.selectAll(true)
            }
            updateClearButton()
        }

        binding.btnClearCache.setOnClickListener {
            if (selectedApps.isEmpty()) {
                Toast.makeText(requireContext(), "Select apps to clear cache", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startClearFlow()
        }

        // Accessibility Service enable বাটন
        binding.btnEnableService.setOnClickListener {
            openAccessibilitySettings()
        }
    }

    // ─── Service Banner ─────────────────────────────────────────────────────

    private fun updateServiceBanner() {
        val serviceEnabled = isAccessibilityServiceEnabled()
        binding.cardServiceBanner.visibility = if (serviceEnabled) View.GONE else View.VISIBLE
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val service = "${requireContext().packageName}/${CacheCleanerService::class.java.canonicalName}"
        return try {
            val enabled = Settings.Secure.getInt(
                requireContext().contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED
            )
            if (enabled != 1) return false
            val services = Settings.Secure.getString(
                requireContext().contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            services.contains(service)
        } catch (e: Exception) {
            false
        }
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(
                requireContext(),
                "Enable '${getString(com.example.cleaner.app.R.string.app_name)}' → Accessibility",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Cannot open accessibility settings", Toast.LENGTH_SHORT).show()
        }
    }

    // ─── Clear Flow ──────────────────────────────────────────────────────────

    private fun startClearFlow() {
        val serviceEnabled = isAccessibilityServiceEnabled()
        val count = selectedApps.size

        if (serviceEnabled) {
            // ✅ Accessibility Service আছে → auto sequential clear
            showAutoClearDialog(count)
        } else {
            // ⚠️ Service নেই → guided manual clear (পুরনো UX এর চেয়ে ভালো)
            showGuidedClearDialog(count)
        }
    }

    private fun showAutoClearDialog(count: Int) {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Auto Clear Cache")
            .setMessage(
                "Accessibility Service চালু আছে ✅\n\n" +
                        "$count টি অ্যাপের cache স্বয়ংক্রিয়ভাবে পরিষ্কার করা হবে।\n\n" +
                        "প্রতিটি অ্যাপের Settings খুলবে এবং অটো-ক্লিক হবে। " +
                        "ফোন ব্যবহার করবেন না।"
            )
            .setPositiveButton("শুরু করুন") { _, _ ->
                clearQueue = selectedApps.toList()
                clearIndex = 0
                binding.tvStatus.text = "Clearing 1 / ${clearQueue.size}..."
                openNextAppForClear()
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    private fun showGuidedClearDialog(count: Int) {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Cache Clear করুন")
            .setMessage(
                "$count টি অ্যাপ selected।\n\n" +
                        "সেরা অভিজ্ঞতার জন্য Accessibility Service চালু করুন — এতে cache স্বয়ংক্রিয়ভাবে পরিষ্কার হবে।\n\n" +
                        "অথবা এখনই প্রতিটি অ্যাপের Settings খুলুন এবং :\n" +
                        "Storage → Clear Cache ট্যাপ করুন।"
            )
            .setPositiveButton("Enable Auto-Clear") { _, _ ->
                openAccessibilitySettings()
            }
            .setNeutralButton("Manual Clear ($count apps)") { _, _ ->
                clearQueue = selectedApps.toList()
                clearIndex = 0
                binding.tvStatus.text = "Opening 1 / ${clearQueue.size}..."
                openNextAppForClear()
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    private fun openNextAppForClear() {
        if (clearIndex >= clearQueue.size) {
            onClearComplete()
            return
        }
        val packageName = clearQueue[clearIndex]
        openAppSettings(packageName)
        updateClearProgress()
    }

    private fun advanceClearQueue() {
        clearIndex++
        if (clearIndex < clearQueue.size) {
            // পরের অ্যাপের আগে জানাও
            Toast.makeText(
                requireContext(),
                "✅ Done! Opening next app (${clearIndex + 1}/${clearQueue.size})",
                Toast.LENGTH_SHORT
            ).show()
            openNextAppForClear()
        } else {
            onClearComplete()
        }
    }

    private fun onClearComplete() {
        clearQueue = emptyList()
        clearIndex = 0
        selectedApps.clear()
        adapter.clearSelection()
        updateClearButton()
        binding.tvStatus.text = "✅ Cache clearing complete!"
        Toast.makeText(requireContext(), "All selected apps processed!", Toast.LENGTH_SHORT).show()
        viewModel.loadInstalledApps(requireContext())
    }

    private fun updateClearProgress() {
        val remaining = clearQueue.size - clearIndex
        binding.tvStatus.text =
            if (clearQueue.isNotEmpty())
                "Clearing ${clearIndex + 1} / ${clearQueue.size} — $remaining remaining"
            else "Ready"
    }

    private fun openAppSettings(packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            // Fallback
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS))
            } catch (ex: Exception) {
                Toast.makeText(requireContext(), "Cannot open settings for $packageName", Toast.LENGTH_SHORT).show()
                advanceClearQueue() // এই app skip করে পরেরটা
            }
        }
    }

    private fun updateClearButton() {
        val count = selectedApps.size
        binding.btnClearCache.isEnabled = count > 0
        binding.btnClearCache.text = if (count == 0) "Clear Cache"
        else "Clear Cache ($count apps)"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}