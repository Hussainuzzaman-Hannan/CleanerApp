package com.example.cleaner.app.ui.duplicate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.cleaner.app.data.repository.FileRepository

class DuplicateViewModelFactory(
    private val repository: FileRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DuplicateViewModel::class.java)) {
            val viewModel = DuplicateViewModel()
            viewModel.setRepository(repository)
            @Suppress("UNCHECKED_CAST")
            return viewModel as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
