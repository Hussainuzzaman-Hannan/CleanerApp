package com.example.cleaner.app.data.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class FileInfo(
    val id: Long = System.currentTimeMillis(),
    val name: String,
    val path: String,
    val size: Long,
    val hash: String = "",
    val lastModified: Long
) : Parcelable

@Parcelize
data class DuplicateGroup(
    val hash: String,
    val files: List<FileInfo>,
    val totalSize: Long
) : Parcelable

@Parcelize
data class ScanProgress(
    val currentPath: String = "",
    val filesScanned: Int = 0,
    val totalFiles: Int = 0,
    val progress: Float = 0f
) : Parcelable