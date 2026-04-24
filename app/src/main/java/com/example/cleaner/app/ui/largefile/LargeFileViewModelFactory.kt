package com.example.cleaner.app.ui.largefile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.cleaner.app.data.repository.FileRepository

class LargeFileViewModelFactory(
    private val repository: FileRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LargeFileViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LargeFileViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
