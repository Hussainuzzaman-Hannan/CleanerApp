package com.example.cleaner.app

import android.app.Application
import com.example.cleaner.app.data.repository.FileRepository

class CleanerApplication : Application() {

    lateinit var fileRepository: FileRepository
        private set

    override fun onCreate() {
        super.onCreate()
        fileRepository = FileRepository(this)
    }
}