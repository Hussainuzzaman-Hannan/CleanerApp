package com.example.cleaner.app.ui.screenshot

import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.databinding.FragmentScreenshotCleanerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ScreenshotCleanerFragment : Fragment() {

    private var _binding: FragmentScreenshotCleanerBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: ScreenshotAdapter
    private val screenshots = mutableListOf<ScreenshotInfo>()
    private var daysThreshold = 30

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScreenshotCleanerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupListeners()
    }

    private fun setupRecyclerView() {
        adapter = ScreenshotAdapter(
            onItemCheckChanged = { updateDeleteButton() },
            onDeleteClick = { deleteSingleScreenshot(it) }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnScan.setOnClickListener {
            daysThreshold = getSelectedDays()
            scanScreenshots()
        }

        binding.btnSelectAll.setOnClickListener {
            adapter.selectAll()
            updateDeleteButton()
        }

        binding.btnDeleteSelected.setOnClickListener {
            deleteSelected()
        }

        binding.btnDeleteAll.setOnClickListener {
            deleteAll()
        }
    }

    private fun getSelectedDays(): Int {
        return when (binding.radioGroup.checkedRadioButtonId) {
            binding.rb1Month.id -> 30
            binding.rb3Months.id -> 90
            binding.rb6Months.id -> 180
            else -> 30
        }
    }

    private fun scanScreenshots() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.tvStatus.text = "Scanning for old screenshots..."
            screenshots.clear()

            val cutoffDate = System.currentTimeMillis() - (daysThreshold * 24L * 60 * 60 * 1000)

            val screenshotsList = withContext(Dispatchers.IO) {
                findScreenshots(cutoffDate)
            }

            screenshots.addAll(screenshotsList)
            adapter.submitList(screenshotsList.toList())

            val totalSize = screenshotsList.sumOf { it.size }
            binding.tvScreenshotCount.text = "${screenshotsList.size} screenshots"
            binding.tvTotalSpace.text = "Total: ${formatSize(totalSize)}"
            binding.btnDeleteSelected.isEnabled = false
            binding.btnDeleteAll.isEnabled = screenshotsList.isNotEmpty()

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true
            binding.tvStatus.text = if (screenshotsList.isEmpty()) "No old screenshots found" else "Scan complete"
        }
    }

    private fun findScreenshots(cutoffDate: Long): List<ScreenshotInfo> {
        val screenshotsList = mutableListOf<ScreenshotInfo>()
        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val screenshotDir = File(picturesDir, "Screenshots")

        if (!screenshotDir.exists() || !screenshotDir.canRead()) return screenshotsList

        screenshotDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoffDate) {
                if (isScreenshotFile(file)) {
                    screenshotsList.add(
                        ScreenshotInfo(
                            name = file.name,
                            path = file.absolutePath,
                            size = file.length(),
                            date = file.lastModified(),
                            isSelected = false
                        )
                    )
                }
            }
        }

        return screenshotsList.sortedByDescending { it.date }
    }

    private fun isScreenshotFile(file: File): Boolean {
        val name = file.name.lowercase()
        return name.contains("screenshot") ||
                name.contains("screencap") ||
                name.contains("截屏") ||
                name.startsWith("screenshot_")
    }

    private fun deleteSingleScreenshot(screenshot: ScreenshotInfo) {
        lifecycleScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                val file = File(screenshot.path)
                if (file.exists()) file.delete() else false
            }

            if (deleted) {
                screenshots.remove(screenshot)
                adapter.submitList(screenshots.toList())
                updateUI()
                Toast.makeText(requireContext(), "Deleted: ${screenshot.name}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deleteSelected() {
        val selected = adapter.getSelectedScreenshots()
        if (selected.isEmpty()) {
            Toast.makeText(requireContext(), "Select screenshots to delete", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            var deletedCount = 0
            var freedSpace = 0L

            withContext(Dispatchers.IO) {
                selected.forEach { screenshot ->
                    val file = File(screenshot.path)
                    if (file.exists() && file.delete()) {
                        deletedCount++
                        freedSpace += screenshot.size
                        screenshots.remove(screenshot)
                    }
                }
            }

            adapter.submitList(screenshots.toList())
            updateUI()
            binding.progressBar.visibility = View.GONE
            Toast.makeText(requireContext(), "Deleted $deletedCount screenshots, freed ${formatSize(freedSpace)}", Toast.LENGTH_LONG).show()
        }
    }

    private fun deleteAll() {
        if (screenshots.isEmpty()) {
            Toast.makeText(requireContext(), "No screenshots to delete", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            var deletedCount = 0
            var freedSpace = 0L

            withContext(Dispatchers.IO) {
                screenshots.toList().forEach { screenshot ->
                    val file = File(screenshot.path)
                    if (file.exists() && file.delete()) {
                        deletedCount++
                        freedSpace += screenshot.size
                        screenshots.remove(screenshot)
                    }
                }
            }

            adapter.submitList(screenshots.toList())
            updateUI()
            binding.progressBar.visibility = View.GONE
            Toast.makeText(requireContext(), "Deleted $deletedCount screenshots, freed ${formatSize(freedSpace)}", Toast.LENGTH_LONG).show()
        }
    }

    private fun updateUI() {
        val totalSize = screenshots.sumOf { it.size }
        binding.tvScreenshotCount.text = "${screenshots.size} screenshots"
        binding.tvTotalSpace.text = "Total: ${formatSize(totalSize)}"
        binding.btnDeleteAll.isEnabled = screenshots.isNotEmpty()
        updateDeleteButton()
    }

    private fun updateDeleteButton() {
        val selectedCount = adapter.getSelectedCount()
        binding.btnDeleteSelected.isEnabled = selectedCount > 0
        binding.btnDeleteSelected.text = if (selectedCount == 0) "Delete"
        else "Delete ($selectedCount)"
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