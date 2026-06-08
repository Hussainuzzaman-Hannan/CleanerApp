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
import com.example.cleaner.app.utils.FileSizeFormatter

class CacheFragment : Fragment() {

    private var _binding: FragmentCacheBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: CacheViewModel
    private lateinit var adapter: AppListAdapter
    private val selectedApps = mutableSetOf<String>()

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

        // Adapter setup
        adapter = AppListAdapter { appInfo, isSelected ->
            if (isSelected) selectedApps.add(appInfo.packageName)
            else selectedApps.remove(appInfo.packageName)
            updateClearButton()
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        // Observe app list
        viewModel.appList.observe(viewLifecycleOwner) { apps ->
            adapter.submitList(apps)
        }

        // Observe loading state
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            binding.btnScan.isEnabled = !isLoading
        }

        // Observe status
        viewModel.statusMessage.observe(viewLifecycleOwner) { msg ->
            binding.tvStatus.text = msg
        }

        // Observe total cache
        viewModel.totalCacheSize.observe(viewLifecycleOwner) { size ->
            binding.tvTotalCache.text = "Total cache: ${FileSizeFormatter.format(size)}"
        }

        // Scan button
        binding.btnScan.setOnClickListener {
            selectedApps.clear()
            adapter.clearSelection()
            updateClearButton()
            viewModel.loadInstalledApps(requireContext())
        }

        // Select All button
        binding.btnSelectAll.setOnClickListener {
            val currentList = adapter.currentList
            if (selectedApps.size == currentList.size && currentList.isNotEmpty()) {
                selectedApps.clear()
                adapter.selectAll(false)
            } else {
                selectedApps.clear()
                currentList.forEach {
                    selectedApps.add(it.packageName)
                }
                adapter.selectAll(true)
            }
            updateClearButton()
        }

        // Clear cache button - Opens app settings for user to manually clear
        binding.btnClearCache.setOnClickListener {
            if (selectedApps.isEmpty()) {
                Toast.makeText(requireContext(), "Select apps to clear cache", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Show info dialog
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Clear Cache")
                .setMessage("${selectedApps.size} app(s) selected.\n\nYou will be taken to App Settings where you can manually clear the cache.\n\nNote: Android security restrictions require manual cache clearing.")
                .setPositiveButton("Open Settings") { _, _ ->
                    openSelectedAppSettings()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        // Auto-load apps on start
        viewModel.loadInstalledApps(requireContext())
    }

    private fun openSelectedAppSettings() {
        if (selectedApps.isEmpty()) return

        // Open settings for the first selected app
        val packageName = selectedApps.first()
        openAppSettings(packageName)

        Toast.makeText(
            requireContext(),
            "Go to Storage → Clear Cache\nfor ${selectedApps.size} app(s)",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun openAppSettings(packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            // Fallback to app info settings
            val intent = Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)
            startActivity(intent)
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