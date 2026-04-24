package com.example.cleaner.app.ui.largefile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.CleanerApplication
import com.example.cleaner.app.databinding.FragmentLargefileBinding
import com.example.cleaner.app.utils.FileSizeFormatter

class LargeFileFragment : Fragment() {

    private var _binding: FragmentLargefileBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: LargeFileViewModel
    private lateinit var adapter: LargeFileAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLargefileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ViewModel setup
        val repository = (requireActivity().application as CleanerApplication).fileRepository
        val factory = LargeFileViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[LargeFileViewModel::class.java]

        // Adapter setup
        adapter = LargeFileAdapter { selectedFiles ->
            binding.btnDelete.isEnabled = selectedFiles.isNotEmpty()
            binding.btnDelete.text = if (selectedFiles.isEmpty()) "Delete"
                else "Delete (${selectedFiles.size})"
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        // Observe scanning state
        viewModel.isScanning.observe(viewLifecycleOwner) { isScanning ->
            binding.btnScan.isEnabled = !isScanning
            if (isScanning) {
                binding.progressBar.visibility = View.VISIBLE
                binding.tvFileCount.text = "Scanning..."
                binding.btnDelete.isEnabled = false
            } else {
                binding.progressBar.visibility = View.GONE
            }
        }

        // Observe scan progress
        viewModel.scanProgress.observe(viewLifecycleOwner) { progress ->
            binding.progressBar.progress = (progress.progress * 100).toInt()
            binding.tvProgress.text = "Scanned: ${progress.filesScanned} / ${progress.totalFiles} files"
        }

        // Observe large file results
        viewModel.largeFiles.observe(viewLifecycleOwner) { files ->
            adapter.submitList(files)
            binding.tvFileCount.text = if (files.isEmpty()) "No large files found"
                else "${files.size} large files found"
        }

        // Observe total size
        viewModel.totalSize.observe(viewLifecycleOwner) { size ->
            binding.tvTotalSize.text = "Total: ${FileSizeFormatter.format(size)}"
        }

        // Scan button
        binding.btnScan.setOnClickListener {
            val minSize = binding.etMinSize.text.toString().toIntOrNull() ?: 50
            viewModel.scanLargeFiles(minSize)
        }

        // Delete button
        binding.btnDelete.setOnClickListener {
            val selected = adapter.getSelectedFiles()
            if (selected.isNotEmpty()) {
                viewModel.deleteFiles(selected)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
