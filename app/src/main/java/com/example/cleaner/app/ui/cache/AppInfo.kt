package com.example.cleaner.app.ui.cache

import android.graphics.drawable.Drawable

data class AppInfo(
    val appName: String,
    val packageName: String,
    val cacheSize: Long,
    val icon: Drawable?
)
