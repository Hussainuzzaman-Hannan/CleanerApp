package com.example.cleaner.app.ui.thumbnail

import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.cleaner.app.databinding.FragmentThumbnailCleanerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ThumbnailCleanerFragment : Fragment() {

    private var _binding: FragmentThumbnailCleanerBinding? = null
    private val binding get() = _binding!!

    private var thumbnailSize = 0L
    private var thumbnailCount = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentThumbnailCleanerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnScan.setOnClickListener {
            scanThumbnails()
        }

        binding.btnDelete.setOnClickListener {
            deleteThumbnails()
        }
    }

    private fun scanThumbnails() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.tvStatus.text = "Scanning thumbnail caches..."

            val result = withContext(Dispatchers.IO) {
                findThumbnailCaches()
            }

            thumbnailCount = result.first
            thumbnailSize = result.second

            binding.tvThumbnailCount.text = "Found $thumbnailCount thumbnail files"
            binding.tvThumbnailSize.text = "Total size: ${formatSize(thumbnailSize)}"
            binding.btnDelete.isEnabled = thumbnailCount > 0

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true
            binding.tvStatus.text = if (thumbnailCount == 0) "No thumbnails found" else "Scan complete"
        }
    }

    private fun findThumbnailCaches(): Pair<Int, Long> {
        var count = 0
        var totalSize = 0L

        // Check various thumbnail locations
        val thumbnailLocations = getThumbnailLocations()

        thumbnailLocations.forEach { location ->
            val file = File(location)
            if (file.exists() && file.canRead()) {
                if (file.isDirectory) {
                    val result = scanDirectory(file)
                    count += result.first
                    totalSize += result.second
                } else if (file.isFile && isThumbnailFile(file)) {
                    count++
                    totalSize += file.length()
                }
            }
        }

        // Also check DCIM/.thumbnails
        val dcimDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
        val thumbnailDir = File(dcimDir, ".thumbnails")
        if (thumbnailDir.exists() && thumbnailDir.isDirectory) {
            val result = scanDirectory(thumbnailDir)
            count += result.first
            totalSize += result.second
        }

        return Pair(count, totalSize)
    }

    private fun getThumbnailLocations(): List<String> {
        val locations = mutableListOf<String>()

        // External storage thumbnail locations
        val externalStorage = Environment.getExternalStorageDirectory()
        locations.add("${externalStorage.absolutePath}/DCIM/.thumbnails")
        locations.add("${externalStorage.absolutePath}/Pictures/.thumbnails")
        locations.add("${externalStorage.absolutePath}/Android/data/com.android.providers.media/thumbnails")

        // Cache directories
        val cacheDir = requireContext().cacheDir
        locations.add(cacheDir.absolutePath)

        return locations
    }

    private fun scanDirectory(directory: File): Pair<Int, Long> {
        var count = 0
        var totalSize = 0L

        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                val result = scanDirectory(file)
                count += result.first
                totalSize += result.second
            } else if (isThumbnailFile(file)) {
                count++
                totalSize += file.length()
            }
        }

        return Pair(count, totalSize)
    }

    private fun isThumbnailFile(file: File): Boolean {
        val name = file.name.lowercase()
        return name.contains("thumb") ||
                name.contains(".thumb") ||
                name.endsWith(".thumbdata") ||
                name.startsWith("thumb_") ||
                file.extension.lowercase() in listOf("thumb", "thm")
    }

    private fun deleteThumbnails() {
        if (thumbnailCount == 0) {
            Toast.makeText(requireContext(), "No thumbnails to delete", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnDelete.isEnabled = false

            var deletedCount = 0
            var freedSpace = 0L

            withContext(Dispatchers.IO) {
                val thumbnailLocations = getThumbnailLocations()

                thumbnailLocations.forEach { location ->
                    val file = File(location)
                    if (file.exists()) {
                        if (file.isDirectory) {
                            val result = deleteDirectoryContents(file)
                            deletedCount += result.first
                            freedSpace += result.second
                        } else if (isThumbnailFile(file) && file.delete()) {
                            deletedCount++
                            freedSpace += file.length()
                        }
                    }
                }

                // Clean DCIM/.thumbnails
                val dcimDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
                val thumbnailDir = File(dcimDir, ".thumbnails")
                if (thumbnailDir.exists()) {
                    val result = deleteDirectoryContents(thumbnailDir)
                    deletedCount += result.first
                    freedSpace += result.second
                }
            }

            thumbnailCount = 0
            thumbnailSize = 0

            binding.tvThumbnailCount.text = "Found 0 thumbnail files"
            binding.tvThumbnailSize.text = "Total size: 0 MB"
            binding.btnDelete.isEnabled = false

            binding.progressBar.visibility = View.GONE
            binding.tvStatus.text = "Deleted $deletedCount thumbnail files, freed ${formatSize(freedSpace)}"
            Toast.makeText(requireContext(), "Deleted $deletedCount thumbnails, freed ${formatSize(freedSpace)}", Toast.LENGTH_LONG).show()
        }
    }

    private fun deleteDirectoryContents(directory: File): Pair<Int, Long> {
        var count = 0
        var totalSize = 0L

        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                val result = deleteDirectoryContents(file)
                count += result.first
                totalSize += result.second
            } else if (file.delete()) {
                count++
                totalSize += file.length()
            }
        }

        return Pair(count, totalSize)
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