package com.example.cleaner.app.ui.oldfile

import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.databinding.FragmentOldFileCleanerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class OldFileCleanerFragment : Fragment() {

    private var _binding: FragmentOldFileCleanerBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: OldFileAdapter
    private val oldFiles = mutableListOf<OldFileInfo>()
    private var selectedMonths = 6

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOldFileCleanerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupClickListeners()
    }

    private fun setupRecyclerView() {
        adapter = OldFileAdapter(
            onItemCheckChanged = { updateDeleteButton() }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun setupClickListeners() {
        binding.btnScan.setOnClickListener {
            selectedMonths = getSelectedMonths()
            scanOldFiles()
        }

        binding.btnDeleteAll.setOnClickListener {
            deleteAllOldFiles()
        }
    }

    private fun getSelectedMonths(): Int {
        return when (binding.radioGroup.checkedRadioButtonId) {
            binding.rb6Months.id -> 6
            binding.rb1Year.id -> 12
            binding.rb2Years.id -> 24
            else -> 6
        }
    }

    private fun scanOldFiles() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.tvStatus.text = "Scanning for old files (${selectedMonths} months)..."
            oldFiles.clear()

            val files = withContext(Dispatchers.IO) {
                findOldFiles(Environment.getExternalStorageDirectory(), selectedMonths)
            }

            oldFiles.addAll(files)
            adapter.submitList(files.toList())

            val totalSize = files.sumOf { it.size }
            binding.tvFileCount.text = "${files.size} files"
            binding.tvTotalSpace.text = formatSize(totalSize)
            binding.btnDeleteAll.isEnabled = files.isNotEmpty()

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true

            binding.tvStatus.text = if (files.isEmpty()) {
                "✅ No old files found"
            } else {
                "📊 Found ${files.size} old files, Total: ${formatSize(totalSize)}"
            }
        }
    }

    private fun findOldFiles(directory: File, months: Int): List<OldFileInfo> {
        val oldFilesList = mutableListOf<OldFileInfo>()
        val cutoffDate = System.currentTimeMillis() - (months * 30L * 24 * 60 * 60 * 1000L)

        if (!directory.exists() || !directory.canRead()) return oldFilesList

        directory.listFiles()?.forEach { file ->
            if (file.isDirectory && !shouldSkipDirectory(file)) {
                oldFilesList.addAll(findOldFiles(file, months))
            } else if (file.isFile && file.lastModified() < cutoffDate) {
                if (shouldIncludeFile(file)) {
                    oldFilesList.add(
                        OldFileInfo(
                            name = file.name,
                            path = file.absolutePath,
                            size = file.length(),
                            lastModified = file.lastModified(),
                            isSelected = false
                        )
                    )
                }
            }
        }

        return oldFilesList
    }

    private fun shouldSkipDirectory(dir: File): Boolean {
        val skipDirs = listOf(
            "Android/data",
            "Android/obb",
            "system",
            "proc",
            "dev",
            "sys",
            "lost+found"
        )
        return skipDirs.any { dir.absolutePath.contains(it) }
    }

    private fun shouldIncludeFile(file: File): Boolean {
        return file.length() >= 1024 // Skip files smaller than 1KB
    }

    private fun deleteAllOldFiles() {
        if (oldFiles.isEmpty()) {
            Toast.makeText(requireContext(), "No files to delete", Toast.LENGTH_SHORT).show()
            return
        }

        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Delete All Old Files")
            .setMessage("Are you sure you want to delete all ${oldFiles.size} old files?")
            .setPositiveButton("Delete All") { _, _ ->
                performDeleteAll()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performDeleteAll() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            var deletedCount = 0
            var freedSpace = 0L

            withContext(Dispatchers.IO) {
                val iterator = oldFiles.iterator()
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

            adapter.submitList(oldFiles.toList())
            updateUI()
            binding.progressBar.visibility = View.GONE

            val message = if (deletedCount > 0) {
                "🗑️ Deleted $deletedCount files, freed ${formatSize(freedSpace)}"
            } else {
                "❌ Failed to delete files"
            }

            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
            binding.tvStatus.text = message
        }
    }

    private fun updateUI() {
        val totalSize = oldFiles.sumOf { it.size }
        binding.tvFileCount.text = "${oldFiles.size} files"
        binding.tvTotalSpace.text = formatSize(totalSize)
        binding.btnDeleteAll.isEnabled = oldFiles.isNotEmpty()
    }

    private fun updateDeleteButton() {
        // For future implementation if needed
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

data class OldFileInfo(
    val name: String,
    val path: String,
    val size: Long,
    val lastModified: Long,
    var isSelected: Boolean = false
)