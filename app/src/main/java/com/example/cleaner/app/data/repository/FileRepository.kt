package com.example.cleaner.app.data.repository

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import com.example.cleaner.app.data.models.DuplicateGroup
import com.example.cleaner.app.data.models.FileInfo
import com.example.cleaner.app.data.models.ScanProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class FileRepository(private val context: Context) {

    suspend fun scanAllFiles(
        onProgress: (ScanProgress) -> Unit
    ): List<FileInfo> = withContext(Dispatchers.IO) {
        val allFiles = mutableListOf<FileInfo>()
        val storageVolumes = getStorageVolumes()

        var totalFiles = 0
        var scannedFiles = 0

        storageVolumes.forEach { volume ->
            totalFiles += countFiles(File(volume))
        }

        storageVolumes.forEach { volume ->
            scanDirectory(File(volume), allFiles) { file ->
                scannedFiles++
                onProgress(
                    ScanProgress(
                        currentPath = file.absolutePath,
                        filesScanned = scannedFiles,
                        totalFiles = totalFiles,
                        progress = scannedFiles.toFloat() / totalFiles
                    )
                )
            }
        }

        return@withContext allFiles
    }

    private suspend fun scanDirectory(
        dir: File,
        files: MutableList<FileInfo>,
        onFileScanned: (File) -> Unit
    ) {
        if (!dir.exists() || !dir.canRead()) return

        dir.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                if (!shouldSkipDirectory(file)) {
                    scanDirectory(file, files, onFileScanned)
                }
            } else {
                if (shouldIncludeFile(file)) {
                    files.add(
                        FileInfo(
                            name = file.name,
                            path = file.absolutePath,
                            size = file.length(),
                            lastModified = file.lastModified()
                        )
                    )
                    onFileScanned(file)
                }
            }
        }
    }

    suspend fun findDuplicates(
        files: List<FileInfo>,
        onProgress: (Float) -> Unit
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val sizeGroups = files.groupBy { it.size }
        val sizeFiltered = sizeGroups.filter { it.value.size > 1 }

        var processed = 0
        val totalGroups = sizeFiltered.size

        val hashGroups = mutableMapOf<String, MutableList<FileInfo>>()

        sizeFiltered.forEach { (_, sameSizeFiles) ->
            val hashMap = mutableMapOf<String, MutableList<FileInfo>>()

            sameSizeFiles.forEach { file ->
                val hash = calculateFileHash(File(file.path))
                hashMap.getOrPut(hash) { mutableListOf() }.add(file)
            }

            hashMap.filter { it.value.size > 1 }.forEach { (hash, duplicateFiles) ->
                hashGroups[hash] = duplicateFiles.toMutableList()
            }

            processed++
            onProgress(processed.toFloat() / totalGroups)
        }

        return@withContext hashGroups.map { (hash, fileList) ->
            DuplicateGroup(
                hash = hash,
                files = fileList,
                totalSize = fileList.sumOf { it.size }
            )
        }.sortedByDescending { it.totalSize }
    }

    suspend fun findLargeFiles(
        files: List<FileInfo>,
        minSizeMB: Int
    ): List<FileInfo> = withContext(Dispatchers.IO) {
        val minSizeBytes = minSizeMB.toLong() * 1024 * 1024
        return@withContext files.filter { it.size >= minSizeBytes }
            .sortedByDescending { it.size }
    }

    suspend fun deleteFiles(files: List<FileInfo>): Int = withContext(Dispatchers.IO) {
        var deletedCount = 0
        files.forEach { file ->
            try {
                val f = File(file.path)
                if (f.exists() && f.delete()) {
                    deletedCount++
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return@withContext deletedCount
    }

    private fun calculateFileHash(file: File): String {
        if (!file.exists()) return ""

        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buffer = ByteArray(8192)
                var bytesRead: Int
                while (fis.read(buffer).also { bytesRead = it } != -1) {
                    digest.update(buffer, 0, bytesRead)
                }
            }
            bytesToHex(digest.digest())
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hexChars = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            hexChars[i * 2] = "0123456789ABCDEF"[v ushr 4]
            hexChars[i * 2 + 1] = "0123456789ABCDEF"[v and 0x0F]
        }
        return String(hexChars)
    }

    private fun getStorageVolumes(): List<String> {
        val volumes = mutableListOf<String>()

        Environment.getExternalStorageDirectory().absolutePath?.let {
            volumes.add(it)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val storageManager = context.getSystemService(StorageManager::class.java)
            storageManager.storageVolumes.forEach { volume ->
                volume.directory?.absolutePath?.let { path ->
                    if (path != Environment.getExternalStorageDirectory().absolutePath) {
                        volumes.add(path)
                    }
                }
            }
        }

        return volumes
    }

    private fun countFiles(directory: File): Int {
        var count = 0
        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                if (!shouldSkipDirectory(file)) {
                    count += countFiles(file)
                }
            } else if (shouldIncludeFile(file)) {
                count++
            }
        }
        return count
    }

    private fun shouldSkipDirectory(dir: File): Boolean {
        val skipDirs = listOf(
            "Android/data",
            "Android/obb",
            "lost+found",
            "system",
            "proc",
            "dev",
            "sys"
        )
        return skipDirs.any { dir.absolutePath.contains(it) }
    }

    private fun shouldIncludeFile(file: File): Boolean {
        if (file.length() < 1024) return false

        val skipExtensions = listOf(
            "tmp", "temp", "cache", "log", "thumbs.db", ".ds_store"
        )
        val extension = file.extension.lowercase()
        return !skipExtensions.contains(extension) && file.canRead()
    }
}