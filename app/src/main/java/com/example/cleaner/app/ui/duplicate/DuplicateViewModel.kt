package com.example.cleaner.app.ui.duplicate

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cleaner.app.data.models.DuplicateGroup
import com.example.cleaner.app.data.models.FileInfo
import com.example.cleaner.app.data.models.ScanProgress
import com.example.cleaner.app.data.repository.FileRepository
import kotlinx.coroutines.launch

class DuplicateViewModel : ViewModel() {

    private lateinit var repository: FileRepository

    private val _scanProgress = MutableLiveData<ScanProgress>()
    val scanProgress: LiveData<ScanProgress> = _scanProgress

    private val _duplicateGroups = MutableLiveData<List<DuplicateGroup>>()
    val duplicateGroups: LiveData<List<DuplicateGroup>> = _duplicateGroups

    private val _isScanning = MutableLiveData(false)
    val isScanning: LiveData<Boolean> = _isScanning

    private val _totalSpaceToFree = MutableLiveData(0L)
    val totalSpaceToFree: LiveData<Long> = _totalSpaceToFree

    fun setRepository(repository: FileRepository) {
        this.repository = repository
    }

    fun scanForDuplicates() {
        if (_isScanning.value == true) return

        viewModelScope.launch {
            _isScanning.value = true
            _totalSpaceToFree.value = 0L

            try {
                val allFiles = repository.scanAllFiles { progress ->
                    _scanProgress.postValue(progress)
                }

                val duplicates = repository.findDuplicates(allFiles) { progress ->
                    _scanProgress.postValue(
                        _scanProgress.value?.copy(progress = progress) ?: ScanProgress()
                    )
                }

                _duplicateGroups.value = duplicates
                _totalSpaceToFree.value = calculateReclaimableSpace(duplicates)

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun deleteSelected(selectedGroups: List<DuplicateGroup>, selectedFiles: Map<String, List<FileInfo>>) {
        viewModelScope.launch {
            val filesToDelete = mutableListOf<FileInfo>()

            selectedGroups.forEach { group ->
                val keepFile = selectedFiles[group.hash]?.firstOrNull()
                group.files.forEach { file ->
                    if (keepFile?.path != file.path) {
                        filesToDelete.add(file)
                    }
                }
            }

            val deleted = repository.deleteFiles(filesToDelete)
            if (deleted > 0) {
                scanForDuplicates()
            }
        }
    }

    private fun calculateReclaimableSpace(duplicates: List<DuplicateGroup>): Long {
        var total = 0L
        duplicates.forEach { group ->
            if (group.files.size > 1) {
                total += group.files.drop(1).sumOf { it.size }
            }
        }
        return total
    }

    fun cancelScan() {
        _isScanning.value = false
    }
}
