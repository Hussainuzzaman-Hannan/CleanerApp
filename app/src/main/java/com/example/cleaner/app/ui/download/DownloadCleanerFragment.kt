package com.example.cleaner.app.ui.download

import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.databinding.FragmentDownloadCleanerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class DownloadCleanerFragment : Fragment() {

    private var _binding: FragmentDownloadCleanerBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: DownloadFileAdapter
    private val downloadFiles = mutableListOf<DownloadFileInfo>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDownloadCleanerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupClickListeners()

        // Auto scan on start
        scanDownloadFolder()
    }

    private fun setupRecyclerView() {
        adapter = DownloadFileAdapter(
            onItemCheckChanged = { updateDeleteButton() }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun setupClickListeners() {
        binding.btnScan.setOnClickListener {
            scanDownloadFolder()
        }

        binding.btnDeleteAll.setOnClickListener {
            confirmDeleteAll()
        }

        binding.btnDeleteSelected.setOnClickListener {
            deleteSelectedFiles()
        }

        binding.btnSelectAll.setOnClickListener {
            adapter.selectAll()
            updateDeleteButton()
        }
    }

    private fun scanDownloadFolder() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.tvStatus.text = "Scanning Download folder..."
            downloadFiles.clear()

            val files = withContext(Dispatchers.IO) {
                scanDownloadDirectory()
            }

            downloadFiles.addAll(files)
            adapter.submitList(files.toList())

            val totalSize = files.sumOf { it.size }
            binding.tvFileCount.text = "${files.size} files"
            binding.tvTotalSpace.text = formatSize(totalSize)

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true

            binding.tvStatus.text = if (files.isEmpty()) {
                "✅ Download folder is clean"
            } else {
                "📊 Found ${files.size} files, Total: ${formatSize(totalSize)}"
            }

            updateDeleteButton()
        }
    }

    private fun scanDownloadDirectory(): List<DownloadFileInfo> {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val filesList = mutableListOf<DownloadFileInfo>()

        if (!downloadDir.exists()) {
            return filesList
        }

        if (!downloadDir.canRead()) {
            return filesList
        }

        downloadDir.listFiles()?.forEach { file ->
            if (file.isFile && file.exists()) {
                filesList.add(
                    DownloadFileInfo(
                        name = file.name,
                        path = file.absolutePath,
                        size = file.length(),
                        lastModified = file.lastModified(),
                        isSelected = false
                    )
                )
            }
        }

        return filesList.sortedByDescending { it.lastModified }
    }

    private fun deleteSelectedFiles() {
        val selectedFiles = adapter.getSelectedFiles()
        if (selectedFiles.isEmpty()) {
            Toast.makeText(requireContext(), "Please select files to delete", Toast.LENGTH_SHORT).show()
            return
        }

        // Confirmation dialog
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Delete Files")
            .setMessage("Are you sure you want to delete ${selectedFiles.size} file(s)?")
            .setPositiveButton("Delete") { _, _ ->
                performDeleteSelected(selectedFiles)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performDeleteSelected(selectedFiles: List<DownloadFileInfo>) {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.btnDeleteSelected.isEnabled = false
            binding.btnDeleteAll.isEnabled = false

            var deletedCount = 0
            var freedSpace = 0L

            withContext(Dispatchers.IO) {
                selectedFiles.forEach { file ->
                    val f = File(file.path)
                    if (f.exists() && f.delete()) {
                        deletedCount++
                        freedSpace += file.size
                        downloadFiles.remove(file)
                    }
                }
            }

            adapter.submitList(downloadFiles.toList())
            updateUI()

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true

            val message = if (deletedCount > 0) {
                "🗑️ Deleted $deletedCount files, freed ${formatSize(freedSpace)}"
            } else {
                "❌ Failed to delete files"
            }

            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
            binding.tvStatus.text = message
        }
    }

    private fun confirmDeleteAll() {
        if (downloadFiles.isEmpty()) {
            Toast.makeText(requireContext(), "No files to delete", Toast.LENGTH_SHORT).show()
            return
        }

        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Delete All Files")
            .setMessage("Are you sure you want to delete all ${downloadFiles.size} files from Download folder?")
            .setPositiveButton("Delete All") { _, _ ->
                deleteAllFiles()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteAllFiles() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.btnDeleteSelected.isEnabled = false
            binding.btnDeleteAll.isEnabled = false

            var deletedCount = 0
            var freedSpace = 0L

            withContext(Dispatchers.IO) {
                val iterator = downloadFiles.iterator()
                while (iterator.hasNext()) {
                    val file = iterator.next()
                    val f = File(file.path)
                    if (f.exists() && f.delete()) {
                        deletedCount++
                        freedSpace += file.size
                        iterator.remove()
                    }
                }
            }

            adapter.submitList(downloadFiles.toList())
            updateUI()

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true

            val message = if (deletedCount > 0) {
                "🗑️ Deleted $deletedCount files, freed ${formatSize(freedSpace)}"
            } else {
                "❌ Failed to delete files"
            }

            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
            binding.tvStatus.text = message
            updateDeleteButton()
        }
    }

    private fun updateUI() {
        val totalSize = downloadFiles.sumOf { it.size }
        binding.tvFileCount.text = "${downloadFiles.size} files"
        binding.tvTotalSpace.text = formatSize(totalSize)

        if (downloadFiles.isEmpty()) {
            binding.tvStatus.text = "✅ Download folder is clean"
        }
    }

    private fun updateDeleteButton() {
        val selectedCount = adapter.getSelectedCount()
        binding.btnDeleteSelected.isEnabled = selectedCount > 0
        binding.btnDeleteSelected.text = if (selectedCount == 0) "Delete"
        else "Delete ($selectedCount)"

        binding.btnDeleteAll.isEnabled = downloadFiles.isNotEmpty()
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

data class DownloadFileInfo(
    val name: String,
    val path: String,
    val size: Long,
    val lastModified: Long,
    var isSelected: Boolean = false
)