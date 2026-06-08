package com.example.cleaner.app.ui.similarphoto

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.databinding.FragmentSimilarPhotoFinderBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

class SimilarPhotoFinderFragment : Fragment() {

    private var _binding: FragmentSimilarPhotoFinderBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: SimilarPhotoAdapter
    private val similarGroups = mutableListOf<SimilarPhotoGroup>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSimilarPhotoFinderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()

        binding.btnScan.setOnClickListener {
            findSimilarPhotos()
        }

        binding.btnDeleteAll.setOnClickListener {
            deleteAllSimilar()
        }
    }

    private fun setupRecyclerView() {
        adapter = SimilarPhotoAdapter { group ->
            deletePhotoGroup(group)
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun findSimilarPhotos() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.tvStatus.text = "Scanning for similar photos..."
            similarGroups.clear()

            val groups = withContext(Dispatchers.IO) {
                findSimilarImages()
            }

            similarGroups.addAll(groups)
            adapter.submitList(groups.toList())

            val totalSize = groups.sumOf { group -> group.photos.sumOf { it.size } }
            binding.tvPhotoCount.text = "Found ${groups.size} similar groups"
            binding.tvTotalSpace.text = "Total size: ${formatSize(totalSize)}"
            binding.btnDeleteAll.isEnabled = groups.isNotEmpty()

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true
            binding.tvStatus.text = if (groups.isEmpty()) "No similar photos found" else "Scan complete"
        }
    }

    private fun findSimilarImages(): List<SimilarPhotoGroup> {
        val imageFiles = getImageFiles()
        val similarityThreshold = 0.85 // 85% similarity threshold

        val groups = mutableListOf<SimilarPhotoGroup>()
        val processed = mutableSetOf<String>()

        for (i in imageFiles.indices) {
            val file1 = imageFiles[i]
            if (processed.contains(file1.path)) continue

            val similar = mutableListOf<PhotoInfo>()
            similar.add(PhotoInfo(file1.name, file1.path, file1.length()))

            val hash1 = getImageHash(file1)

            for (j in i + 1 until imageFiles.size) {
                val file2 = imageFiles[j]
                if (processed.contains(file2.path)) continue

                val hash2 = getImageHash(file2)
                val similarity = compareHash(hash1, hash2)

                if (similarity >= similarityThreshold) {
                    similar.add(PhotoInfo(file2.name, file2.path, file2.length()))
                    processed.add(file2.path)
                }
            }

            if (similar.size > 1) {
                groups.add(SimilarPhotoGroup(
                    id = groups.size,
                    photos = similar,
                    similarity = similarityThreshold
                ))
            }
            processed.add(file1.path)
        }

        return groups
    }

    private fun getImageFiles(): List<File> {
        val imageFiles = mutableListOf<File>()
        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val dcimDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)

        scanDirectoryForImages(picturesDir, imageFiles)
        scanDirectoryForImages(dcimDir, imageFiles)

        return imageFiles
    }

    private fun scanDirectoryForImages(directory: File, imageFiles: MutableList<File>) {
        if (!directory.exists() || !directory.canRead()) return

        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                if (!shouldSkipDirectory(file)) {
                    scanDirectoryForImages(file, imageFiles)
                }
            } else if (isImageFile(file)) {
                if (file.length() > 50 * 1024) { // Minimum 50KB
                    imageFiles.add(file)
                }
            }
        }
    }

    private fun isImageFile(file: File): Boolean {
        val extensions = listOf("jpg", "jpeg", "png", "bmp", "webp")
        return extensions.any { file.name.lowercase().endsWith(it) }
    }

    private fun shouldSkipDirectory(dir: File): Boolean {
        val skipDirs = listOf("thumbnails", ".thumbnails", "cache", ".cache")
        return skipDirs.any { dir.absolutePath.lowercase().contains(it) }
    }

    private fun getImageHash(file: File): String {
        return try {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
            if (bitmap != null) {
                val hash = calculatePerceptualHash(bitmap)
                bitmap.recycle()
                hash
            } else {
                ""
            }
        } catch (e: Exception) {
            ""
        }
    }

    private fun calculatePerceptualHash(bitmap: Bitmap): String {
        // Resize to 8x8
        val resized = Bitmap.createScaledBitmap(bitmap, 8, 8, true)

        // Convert to grayscale and calculate average
        val pixels = IntArray(64)
        resized.getPixels(pixels, 0, 8, 0, 0, 8, 8)

        var sum = 0L
        for (i in pixels.indices) {
            val r = (pixels[i] shr 16) and 0xFF
            val g = (pixels[i] shr 8) and 0xFF
            val b = pixels[i] and 0xFF
            val gray = (r + g + b) / 3
            pixels[i] = gray
            sum += gray
        }

        val avg = sum / 64

        // Create hash
        val hash = StringBuilder()
        for (i in pixels.indices) {
            hash.append(if (pixels[i] > avg) "1" else "0")
        }

        resized.recycle()
        return hash.toString()
    }

    private fun compareHash(hash1: String, hash2: String): Double {
        if (hash1.isEmpty() || hash2.isEmpty()) return 0.0

        var different = 0
        for (i in 0 until minOf(hash1.length, hash2.length)) {
            if (hash1[i] != hash2[i]) different++
        }

        return 1.0 - (different.toDouble() / hash1.length)
    }

    private fun deletePhotoGroup(group: SimilarPhotoGroup) {
        lifecycleScope.launch {
            var deletedCount = 0
            var freedSpace = 0L

            withContext(Dispatchers.IO) {
                // Keep the first photo, delete others
                for (i in 1 until group.photos.size) {
                    val photo = group.photos[i]
                    val file = File(photo.path)
                    if (file.exists() && file.delete()) {
                        deletedCount++
                        freedSpace += photo.size
                    }
                }
            }

            similarGroups.remove(group)
            adapter.submitList(similarGroups.toList())

            Toast.makeText(requireContext(),
                "Deleted $deletedCount similar photos, freed ${formatSize(freedSpace)}",
                Toast.LENGTH_SHORT).show()

            updateUI()
        }
    }

    private fun deleteAllSimilar() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            var totalDeleted = 0
            var totalFreed = 0L

            withContext(Dispatchers.IO) {
                similarGroups.forEach { group ->
                    for (i in 1 until group.photos.size) {
                        val photo = group.photos[i]
                        val file = File(photo.path)
                        if (file.exists() && file.delete()) {
                            totalDeleted++
                            totalFreed += photo.size
                        }
                    }
                }
            }

            similarGroups.clear()
            adapter.submitList(emptyList())
            updateUI()

            binding.progressBar.visibility = View.GONE
            Toast.makeText(requireContext(),
                "Deleted $totalDeleted similar photos, freed ${formatSize(totalFreed)}",
                Toast.LENGTH_LONG).show()
        }
    }

    private fun updateUI() {
        val totalSize = similarGroups.sumOf { group -> group.photos.sumOf { it.size } }
        binding.tvPhotoCount.text = "Found ${similarGroups.size} similar groups"
        binding.tvTotalSpace.text = "Total size: ${formatSize(totalSize)}"
        binding.btnDeleteAll.isEnabled = similarGroups.isNotEmpty()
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

data class SimilarPhotoGroup(
    val id: Int,
    val photos: List<PhotoInfo>,
    val similarity: Double
)

data class PhotoInfo(
    val name: String,
    val path: String,
    val size: Long
)