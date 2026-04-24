package com.example.cleaner.app.ui.cache

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
            updateDeleteButton()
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
            updateDeleteButton()
            viewModel.loadInstalledApps(requireContext())
        }

        // Select All button
        binding.btnSelectAll.setOnClickListener {
            val allSelected = selectedApps.size == adapter.currentList.size
            if (allSelected) {
                selectedApps.clear()
                adapter.selectAll(false)
            } else {
                adapter.currentList.forEach { selectedApps.add(it.packageName) }
                adapter.selectAll(true)
            }
            updateDeleteButton()
        }

        // Clear cache button — opens app settings for each selected app
        binding.btnClearCache.setOnClickListener {
            if (selectedApps.isEmpty()) return@setOnClickListener

            // Open settings for first selected app
            // User has to manually clear cache there
            val packageName = selectedApps.first()
            openAppSettings(packageName)
        }
    }

    private fun openAppSettings(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun updateDeleteButton() {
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
