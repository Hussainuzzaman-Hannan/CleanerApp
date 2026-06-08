package com.example.cleaner.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.viewpager2.widget.ViewPager2
import com.example.cleaner.app.ui.MainPagerAdapter
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

class MainActivity : BaseActivity() {

    lateinit var viewPager: ViewPager2
    private lateinit var tabLayout: TabLayout

    private val requestStoragePermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (!allGranted && Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            // Handle permission denial for older Android versions
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // টুলবার কাস্টমাইজ করুন
        setupCustomToolbar()

        viewPager = findViewById(R.id.viewPager)
        tabLayout = findViewById(R.id.tabLayout)

        checkPermissions()
        setupViewPager()
    }

    private fun setupCustomToolbar() {
        // টুলবারের টাইটেল সেট করুন
        setToolbarTitle("Cleaner Pro")

        // টুলবারের রঙ কাস্টমাইজ করুন
        toolbar.setTitleTextColor(Color.WHITE)
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                val uri = Uri.parse("package:$packageName")
                intent.data = uri
                startActivity(intent)
            }
        } else {
            requestStoragePermission.launch(
                arrayOf(
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    private fun setupViewPager() {
        val pagerAdapter = MainPagerAdapter(this)
        viewPager.adapter = pagerAdapter

        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "Home"
                1 -> "Duplicates"
                2 -> "Large Files"
                3 -> "Cache"
                4 -> "RAM"
                5 -> "Battery"
                6 -> "Background"
                7 -> "Storage"
                8 -> "Empty"
                9 -> "Old Files"
                10 -> "Downloads"
                11 -> "Similar"
                12 -> "Screenshots"
                13 -> "Thumbnails"
                14 -> "App Manager"
                else -> ""
            }
        }.attach()
    }

    // DashboardFragment থেকে navigate করার জন্য public method
    fun switchToTab(position: Int) {
        if (::viewPager.isInitialized) {
            viewPager.currentItem = position
        }
    }
}