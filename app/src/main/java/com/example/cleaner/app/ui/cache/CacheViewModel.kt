package com.example.cleaner.app.ui.cache

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.storage.StorageManager
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class CacheViewModel : ViewModel() {

    private val _appList = MutableLiveData<List<AppInfo>>()
    val appList: LiveData<List<AppInfo>> = _appList

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _totalCacheSize = MutableLiveData(0L)
    val totalCacheSize: LiveData<Long> = _totalCacheSize

    private val _statusMessage = MutableLiveData("")
    val statusMessage: LiveData<String> = _statusMessage

    fun loadInstalledApps(context: Context) {
        viewModelScope.launch {
            _isLoading.value = true
            _statusMessage.value = "Loading apps..."

            val apps = withContext(Dispatchers.IO) {
                getInstalledApps(context)
            }

            _appList.value = apps
            _totalCacheSize.value = apps.sumOf { it.cacheSize }
            _statusMessage.value = "${apps.size} apps installed"
            _isLoading.value = false
        }
    }

    private fun getInstalledApps(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val apps = mutableListOf<AppInfo>()

        val installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        for (appInfo in installedApps) {
            // Skip system apps (optional)
            if (appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0) continue

            // Get cache size (may be 0 for most apps due to Android restrictions)
            val cacheSize = getAppCacheSize(context, appInfo.packageName)

            apps.add(
                AppInfo(
                    appName = pm.getApplicationLabel(appInfo).toString(),
                    packageName = appInfo.packageName,
                    cacheSize = cacheSize,
                    icon = pm.getApplicationIcon(appInfo)
                )
            )
        }

        return apps.sortedByDescending { it.cacheSize }
    }

    private fun getAppCacheSize(context: Context, packageName: String): Long {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Try to get cache size using StorageStatsManager
                val storageStatsManager = context.getSystemService(Context.STORAGE_STATS_SERVICE)
                        as android.app.usage.StorageStatsManager
                val storageManager = context.getSystemService(Context.STORAGE_SERVICE)
                        as StorageManager

                // Get UUID properly
                val uuid: UUID = try {
                    storageManager.primaryStorageVolume?.uuid?.let {
                        UUID.fromString(it)
                    } ?: StorageManager.UUID_DEFAULT
                } catch (e: Exception) {
                    StorageManager.UUID_DEFAULT
                }

                val uid = context.packageManager.getApplicationInfo(packageName, 0).uid
                val stats = storageStatsManager.queryStatsForUid(uuid, uid)
                stats.cacheBytes
            } else {
                // For older Android versions
                getCacheSizeFromDirectory(context, packageName)
            }
        } catch (e: SecurityException) {
            // Cannot access other apps' cache stats
            0L
        } catch (e: Exception) {
            e.printStackTrace()
            0L
        }
    }

    private fun getCacheSizeFromDirectory(context: Context, packageName: String): Long {
        var totalSize = 0L
        try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            val cacheDir = File(appInfo.dataDir, "cache")
            if (cacheDir.exists()) {
                totalSize = getDirectorySize(cacheDir)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return totalSize
    }

    private fun getDirectorySize(directory: File): Long {
        var size = 0L
        try {
            directory.listFiles()?.forEach { file ->
                size += if (file.isDirectory) {
                    getDirectorySize(file)
                } else {
                    file.length()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return size
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 * 1024 -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024 * 1024 -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024 -> String.format("%.2f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}