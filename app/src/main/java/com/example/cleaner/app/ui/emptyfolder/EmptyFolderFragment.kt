package com.example.cleaner.app.ui.emptyfolder

import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.cleaner.app.databinding.FragmentEmptyFolderBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class EmptyFolderFragment : Fragment() {

    private var _binding: FragmentEmptyFolderBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: EmptyFolderAdapter
    private val emptyFolders = mutableListOf<EmptyFolderInfo>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEmptyFolderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()

        binding.btnScan.setOnClickListener {
            scanEmptyFolders()
        }

        binding.btnDeleteAll.setOnClickListener {
            deleteAllEmptyFolders()
        }
    }

    private fun setupRecyclerView() {
        adapter = EmptyFolderAdapter { folder ->
            deleteSingleFolder(folder)
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
    }

    private fun scanEmptyFolders() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnScan.isEnabled = false
            binding.tvStatus.text = "Scanning for empty folders..."
            emptyFolders.clear()

            val folders = withContext(Dispatchers.IO) {
                findEmptyFolders(Environment.getExternalStorageDirectory())
            }

            emptyFolders.addAll(folders)
            adapter.submitList(folders.toList())

            binding.tvFolderCount.text = "Found ${folders.size} empty folders"
            binding.tvTotalSpace.text = "Space to free: 0 KB"
            binding.btnDeleteAll.isEnabled = folders.isNotEmpty()

            binding.progressBar.visibility = View.GONE
            binding.btnScan.isEnabled = true
            binding.tvStatus.text = if (folders.isEmpty()) "No empty folders found" else "Scan complete"
        }
    }

    private fun findEmptyFolders(directory: File): List<EmptyFolderInfo> {
        val emptyFoldersList = mutableListOf<EmptyFolderInfo>()

        if (!directory.exists() || !directory.canRead()) return emptyFoldersList

        directory.listFiles()?.forEach { file ->
            if (file.isDirectory && !shouldSkipDirectory(file)) {
                if (isEmptyDirectory(file)) {
                    emptyFoldersList.add(
                        EmptyFolderInfo(
                            name = file.name,
                            path = file.absolutePath,
                            lastModified = file.lastModified()
                        )
                    )
                } else {
                    emptyFoldersList.addAll(findEmptyFolders(file))
                }
            }
        }

        return emptyFoldersList
    }

    private fun isEmptyDirectory(directory: File): Boolean {
        val files = directory.listFiles()
        return files == null || files.isEmpty()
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

    private fun deleteSingleFolder(folder: EmptyFolderInfo) {
        lifecycleScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                val file = File(folder.path)
                if (file.exists() && file.isDirectory) {
                    file.delete()
                } else false
            }

            if (deleted) {
                emptyFolders.remove(folder)
                adapter.submitList(emptyFolders.toList())
                binding.tvFolderCount.text = "Found ${emptyFolders.size} empty folders"
                binding.btnDeleteAll.isEnabled = emptyFolders.isNotEmpty()
                Toast.makeText(requireContext(), "Deleted: ${folder.name}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deleteAllEmptyFolders() {
        lifecycleScope.launch {
            binding.progressBar.visibility = View.VISIBLE
            var deletedCount = 0

            withContext(Dispatchers.IO) {
                emptyFolders.toList().forEach { folder ->
                    val file = File(folder.path)
                    if (file.exists() && file.isDirectory && file.delete()) {
                        deletedCount++
                        emptyFolders.remove(folder)
                    }
                }
            }

            adapter.submitList(emptyFolders.toList())
            binding.tvFolderCount.text = "Found ${emptyFolders.size} empty folders"
            binding.btnDeleteAll.isEnabled = emptyFolders.isNotEmpty()
            binding.progressBar.visibility = View.GONE

            Toast.makeText(requireContext(), "Deleted $deletedCount empty folders", Toast.LENGTH_LONG).show()
            binding.tvStatus.text = "Deleted $deletedCount folders"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

data class EmptyFolderInfo(
    val name: String,
    val path: String,
    val lastModified: Long
)