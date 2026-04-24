package com.example.cleaner.app.ui.largefile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cleaner.app.data.models.FileInfo
import com.example.cleaner.app.data.models.ScanProgress
import com.example.cleaner.app.data.repository.FileRepository
import kotlinx.coroutines.launch

class LargeFileViewModel(
    private val repository: FileRepository
) : ViewModel() {

    private val _scanProgress = MutableLiveData<ScanProgress>()
    val scanProgress: LiveData<ScanProgress> = _scanProgress

    private val _largeFiles = MutableLiveData<List<FileInfo>>()
    val largeFiles: LiveData<List<FileInfo>> = _largeFiles

    private val _isScanning = MutableLiveData(false)
    val isScanning: LiveData<Boolean> = _isScanning

    private val _totalSize = MutableLiveData(0L)
    val totalSize: LiveData<Long> = _totalSize

    private var minSizeMB = 50

    fun scanLargeFiles(minMB: Int = minSizeMB) {
        if (_isScanning.value == true) return

        minSizeMB = minMB
        viewModelScope.launch {
            _isScanning.value = true

            try {
                val allFiles = repository.scanAllFiles { progress ->
                    _scanProgress.postValue(progress)
                }

                val largeFiles = repository.findLargeFiles(allFiles, minSizeMB)
                _largeFiles.value = largeFiles
                _totalSize.value = largeFiles.sumOf { it.size }

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun deleteFiles(files: List<FileInfo>) {
        viewModelScope.launch {
            val deleted = repository.deleteFiles(files)
            if (deleted > 0) {
                scanLargeFiles()
            }
        }
    }

    fun setMinSizeMB(sizeMB: Int) {
        minSizeMB = sizeMB
    }
}
