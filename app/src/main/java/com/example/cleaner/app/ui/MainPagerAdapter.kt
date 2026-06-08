package com.example.cleaner.app.ui

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.cleaner.app.ui.dashboard.DashboardFragment
import com.example.cleaner.app.ui.cache.CacheFragment
import com.example.cleaner.app.ui.duplicate.DuplicateFragment
import com.example.cleaner.app.ui.largefile.LargeFileFragment
import com.example.cleaner.app.ui.rambooster.RamBoosterFragment
import com.example.cleaner.app.ui.battery.BatteryUsageFragment
import com.example.cleaner.app.ui.backgroundapps.BackgroundAppsFragment
import com.example.cleaner.app.ui.storage.StorageAnalysisFragment
import com.example.cleaner.app.ui.emptyfolder.EmptyFolderFragment
import com.example.cleaner.app.ui.oldfile.OldFileCleanerFragment
import com.example.cleaner.app.ui.download.DownloadCleanerFragment
import com.example.cleaner.app.ui.similarphoto.SimilarPhotoFinderFragment
import com.example.cleaner.app.ui.screenshot.ScreenshotCleanerFragment
import com.example.cleaner.app.ui.thumbnail.ThumbnailCleanerFragment
import com.example.cleaner.app.ui.appmanager.AppManagerFragment

class MainPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 15

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> DashboardFragment()
            1 -> DuplicateFragment()
            2 -> LargeFileFragment()
            3 -> CacheFragment()
            4 -> RamBoosterFragment()
            5 -> BatteryUsageFragment()
            6 -> BackgroundAppsFragment()
            7 -> StorageAnalysisFragment()
            8 -> EmptyFolderFragment()
            9 -> OldFileCleanerFragment()
            10 -> DownloadCleanerFragment()
            11 -> SimilarPhotoFinderFragment()
            12 -> ScreenshotCleanerFragment()
            13 -> ThumbnailCleanerFragment()
            14 -> AppManagerFragment()
            else -> DuplicateFragment()
        }
    }
}