package com.example.cleaner.app.ui.storage

import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.cleaner.app.databinding.FragmentStorageAnalysisBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class StorageAnalysisFragment : Fragment() {

    private var _binding: FragmentStorageAnalysisBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStorageAnalysisBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnScan.setOnClickListener {
            analyzeStorage()
        }

        // Auto scan on start
        analyzeStorage()
    }

    private fun analyzeStorage() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.tvStatus.text = "Analyzing storage..."

            val storageStats = withContext(Dispatchers.IO) {
                getStorageStatistics()
            }

            updateUI(storageStats)

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true
            binding.tvStatus.text = "Analysis complete"
        }
    }

    private fun getStorageStatistics(): StorageStats {
        val externalStorage = Environment.getExternalStorageDirectory()
        val files = mutableListOf<File>()
        scanFiles(externalStorage, files)

        var imagesSize = 0L
        var videosSize = 0L
        var audiosSize = 0L
        var documentsSize = 0L
        var appsSize = 0L
        var othersSize = 0L
        var totalFiles = 0

        files.forEach { file ->
            val size = file.length()
            totalFiles++

            when (getFileType(file.name)) {
                FileType.IMAGE -> imagesSize += size
                FileType.VIDEO -> videosSize += size
                FileType.AUDIO -> audiosSize += size
                FileType.DOCUMENT -> documentsSize += size
                FileType.APK -> appsSize += size
                else -> othersSize += size
            }
        }

        val totalSize = imagesSize + videosSize + audiosSize + documentsSize + appsSize + othersSize

        return StorageStats(
            totalSize = totalSize,
            totalFiles = totalFiles,
            imagesSize = imagesSize,
            videosSize = videosSize,
            audiosSize = audiosSize,
            documentsSize = documentsSize,
            appsSize = appsSize,
            othersSize = othersSize
        )
    }

    private fun scanFiles(directory: File, files: MutableList<File>) {
        if (!directory.exists() || !directory.canRead()) return

        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                // Skip system directories
                if (!shouldSkipDirectory(file)) {
                    scanFiles(file, files)
                }
            } else {
                if (shouldIncludeFile(file)) {
                    files.add(file)
                }
            }
        }
    }

    private fun shouldSkipDirectory(dir: File): Boolean {
        val skipDirs = listOf(
            "Android/data",
            "Android/obb",
            "lost+found",
            "system",
            "proc",
            "dev",
            "sys",
            "root"
        )
        return skipDirs.any { dir.absolutePath.contains(it) }
    }

    private fun shouldIncludeFile(file: File): Boolean {
        // Skip very small files
        if (file.length() < 1024) return false
        return true
    }

    private fun getFileType(fileName: String): FileType {
        val extension = fileName.substringAfterLast(".", "").lowercase()

        return when (extension) {
            in listOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "svg") -> FileType.IMAGE
            in listOf("mp4", "avi", "mkv", "mov", "wmv", "flv", "webm", "3gp") -> FileType.VIDEO
            in listOf("mp3", "wav", "aac", "flac", "ogg", "m4a", "amr") -> FileType.AUDIO
            in listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf") -> FileType.DOCUMENT
            "apk" -> FileType.APK
            else -> FileType.OTHER
        }
    }

    private fun updateUI(stats: StorageStats) {
        // Update text info
        binding.tvTotalSize.text = "Total Storage: ${formatSize(stats.totalSize)}"
        binding.tvTotalFiles.text = "Total Files: ${stats.totalFiles}"

        // Update breakdown
        binding.tvImages.text = formatSize(stats.imagesSize)
        binding.tvVideos.text = formatSize(stats.videosSize)
        binding.tvAudios.text = formatSize(stats.audiosSize)
        binding.tvDocuments.text = formatSize(stats.documentsSize)
        binding.tvApps.text = formatSize(stats.appsSize)
        binding.tvOthers.text = formatSize(stats.othersSize)

        // Calculate percentages for pie chart
        if (stats.totalSize > 0) {
            val imagesPercent = (stats.imagesSize.toFloat() / stats.totalSize * 100).toInt()
            val videosPercent = (stats.videosSize.toFloat() / stats.totalSize * 100).toInt()
            val audiosPercent = (stats.audiosSize.toFloat() / stats.totalSize * 100).toInt()
            val documentsPercent = (stats.documentsSize.toFloat() / stats.totalSize * 100).toInt()
            val appsPercent = (stats.appsSize.toFloat() / stats.totalSize * 100).toInt()
            val othersPercent = (stats.othersSize.toFloat() / stats.totalSize * 100).toInt()

            binding.tvImagesPercent.text = "$imagesPercent%"
            binding.tvVideosPercent.text = "$videosPercent%"
            binding.tvAudiosPercent.text = "$audiosPercent%"
            binding.tvDocumentsPercent.text = "$documentsPercent%"
            binding.tvAppsPercent.text = "$appsPercent%"
            binding.tvOthersPercent.text = "$othersPercent%"

            // Update progress bars
            binding.progressImages.progress = imagesPercent
            binding.progressVideos.progress = videosPercent
            binding.progressAudios.progress = audiosPercent
            binding.progressDocuments.progress = documentsPercent
            binding.progressApps.progress = appsPercent
            binding.progressOthers.progress = othersPercent
        }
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

enum class FileType {
    IMAGE, VIDEO, AUDIO, DOCUMENT, APK, OTHER
}

data class StorageStats(
    val totalSize: Long,
    val totalFiles: Int,
    val imagesSize: Long,
    val videosSize: Long,
    val audiosSize: Long,
    val documentsSize: Long,
    val appsSize: Long,
    val othersSize: Long
)