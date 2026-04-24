package com.example.cleaner.app.ui.cache

import android.app.usage.StorageStatsManager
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
                getInstalledAppsWithCache(context)
            }

            _appList.value = apps
            _totalCacheSize.value = apps.sumOf { it.cacheSize }
            _statusMessage.value = "${apps.size} apps found"
            _isLoading.value = false
        }
    }

    private fun getInstalledAppsWithCache(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val apps = mutableListOf<AppInfo>()

        val installedApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        for (appInfo in installedApps) {
            // Skip system apps
            if (appInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0) continue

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
                val storageStatsManager =
                    context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
                val storageManager =
                    context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
                val uuid = storageManager.primaryStorageVolume.let {
                    StorageManager.UUID_DEFAULT
                }
                val uid = context.packageManager
                    .getApplicationInfo(packageName, 0).uid
                val stats = storageStatsManager.queryStatsForUid(uuid, uid)
                stats.cacheBytes
            } else {
                0L
            }
        } catch (e: Exception) {
            0L
        }
    }
}
