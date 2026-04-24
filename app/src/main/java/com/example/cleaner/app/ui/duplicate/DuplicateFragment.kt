package com.example.cleaner.app.ui.duplicate

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.CleanerApplication
import com.example.cleaner.app.databinding.FragmentDuplicateBinding
import com.example.cleaner.app.utils.FileSizeFormatter

class DuplicateFragment : Fragment() {

    private var _binding: FragmentDuplicateBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: DuplicateViewModel
    private lateinit var adapter: DuplicateAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDuplicateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val repository = (requireActivity().application as CleanerApplication).fileRepository
        val factory = DuplicateViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[DuplicateViewModel::class.java]

        // Adapter setup
        adapter = DuplicateAdapter { selectedCount ->
            binding.btnDelete.isEnabled = selectedCount > 0
            binding.btnDelete.text = if (selectedCount == 0) "Delete Selected"
                else "Delete ($selectedCount files)"
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        // Observe scanning state
        viewModel.isScanning.observe(viewLifecycleOwner) { isScanning ->
            binding.btnScan.isEnabled = !isScanning
            binding.btnDelete.isEnabled = false
            if (isScanning) {
                binding.progressBar.visibility = View.VISIBLE
                binding.tvDuplicateCount.text = "Scanning..."
            } else {
                binding.progressBar.visibility = View.GONE
            }
        }

        // Observe scan progress
        viewModel.scanProgress.observe(viewLifecycleOwner) { progress ->
            binding.progressBar.progress = (progress.progress * 100).toInt()
            binding.tvProgress.text = "Scanned: ${progress.filesScanned} / ${progress.totalFiles} files"
        }

        // Observe duplicate results
        viewModel.duplicateGroups.observe(viewLifecycleOwner) { groups ->
            adapter.submitList(groups)
            binding.tvDuplicateCount.text = if (groups.isEmpty()) "No duplicates found"
                else "${groups.size} duplicate groups found"
        }

        // Observe reclaimable space
        viewModel.totalSpaceToFree.observe(viewLifecycleOwner) { space ->
            binding.tvTotalSpace.text = "Space that can be freed: ${FileSizeFormatter.format(space)}"
        }

        // Scan button
        binding.btnScan.setOnClickListener {
            viewModel.scanForDuplicates()
        }

        // Delete button — deletes selected files directly
        binding.btnDelete.setOnClickListener {
            val selectedFiles = adapter.getSelectedFiles()
            if (selectedFiles.isNotEmpty()) {
                val groups = viewModel.duplicateGroups.value ?: emptyList()
                val selectedMap = selectedFiles.groupBy { file ->
                    groups.find { group ->
                        group.files.any { it.path == file.path }
                    }?.hash ?: ""
                }
                viewModel.deleteSelected(groups, selectedMap)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
