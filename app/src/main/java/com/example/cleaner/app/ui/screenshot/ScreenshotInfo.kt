package com.example.cleaner.app.ui.screenshot

data class ScreenshotInfo(
    val name: String,
    val path: String,
    val size: Long,
    val date: Long,
    var isSelected: Boolean = false
)