package com.example.cleaner.app

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import com.example.cleaner.app.ui.appmanager.AppManagerFragment
import com.example.cleaner.app.ui.backgroundapps.BackgroundAppsFragment
import com.example.cleaner.app.ui.battery.BatteryUsageFragment
import com.example.cleaner.app.ui.cache.CacheFragment
import com.example.cleaner.app.ui.dashboard.DashboardFragment
import com.example.cleaner.app.ui.download.DownloadCleanerFragment
import com.example.cleaner.app.ui.duplicate.DuplicateFragment
import com.example.cleaner.app.ui.emptyfolder.EmptyFolderFragment
import com.example.cleaner.app.ui.largefile.LargeFileFragment
import com.example.cleaner.app.ui.oldfile.OldFileCleanerFragment
import com.example.cleaner.app.ui.rambooster.RamBoosterFragment
import com.example.cleaner.app.ui.screenshot.ScreenshotCleanerFragment
import com.example.cleaner.app.ui.similarphoto.SimilarPhotoFinderFragment
import com.example.cleaner.app.ui.storage.StorageAnalysisFragment
import com.example.cleaner.app.ui.thumbnail.ThumbnailCleanerFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationView

class MainActivity : BaseActivity() {

    private lateinit var drawerLayout: DrawerLayout
    lateinit var bottomNavigation: BottomNavigationView
        private set
    private lateinit var navigationView: NavigationView

    private val bottomNavFragments: Map<Int, () -> Fragment> = mapOf(
        R.id.nav_home    to { DashboardFragment() },
        R.id.nav_cache   to { CacheFragment() },
        R.id.nav_ram     to { RamBoosterFragment() },
        R.id.nav_storage to { StorageAnalysisFragment() },
        R.id.nav_apps    to { AppManagerFragment() }
    )

    private val requestStoragePermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setupCustomToolbar()
        checkPermissions()
        setupBottomNavProgrammatically()
        setupDrawerNavigation()

        if (savedInstanceState == null) {
            loadFragment(DashboardFragment())
        }
    }

    private fun setupCustomToolbar() {
        setToolbarTitle("Cleaner Pro")
        toolbar.setTitleTextColor(Color.WHITE)
        toolbar.setNavigationOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }
    }

    private fun setupBottomNavProgrammatically() {
        drawerLayout = findViewById(R.id.drawerLayout)
        val container = findViewById<FrameLayout>(R.id.bottomNavContainer)

        val themedContext = android.view.ContextThemeWrapper(
            this,
            com.google.android.material.R.style.Theme_Material3_DayNight_NoActionBar
        )

        // রঙের state list — selected/unselected
        val purple      = Color.parseColor("#6200EE")
        val grayLight   = Color.parseColor("#9E9E9E")

        val colorStates = ColorStateList(
            arrayOf(
                intArrayOf(-android.R.attr.state_checked),  // unselected
                intArrayOf(android.R.attr.state_checked)    // selected
            ),
            intArrayOf(grayLight, purple)
        )

        bottomNavigation = BottomNavigationView(themedContext).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )

            setBackgroundColor(Color.WHITE)
            elevation = 16f * resources.displayMetrics.density

            inflateMenu(R.menu.bottom_nav_menu)
            labelVisibilityMode = BottomNavigationView.LABEL_VISIBILITY_LABELED

            // Icon রঙ
            itemIconTintList = colorStates
            // Label রঙ
            itemTextColor = colorStates
            // Icon আকার
            itemIconSize = (22f * resources.displayMetrics.density).toInt()
        }

        container.addView(bottomNavigation)

        bottomNavigation.setOnItemSelectedListener { item ->
            val factory = bottomNavFragments[item.itemId]
            if (factory != null) {
                loadFragment(factory())
                updateToolbarTitle(item.itemId)
                true
            } else false
        }
    }

    private fun setupDrawerNavigation() {
        navigationView = findViewById(R.id.navigationView)

        navigationView.setNavigationItemSelectedListener { item ->
            val fragment: Fragment? = when (item.itemId) {
                R.id.drawer_duplicates    -> DuplicateFragment()
                R.id.drawer_large_files   -> LargeFileFragment()
                R.id.drawer_battery       -> BatteryUsageFragment()
                R.id.drawer_background    -> BackgroundAppsFragment()
                R.id.drawer_empty_folder  -> EmptyFolderFragment()
                R.id.drawer_old_files     -> OldFileCleanerFragment()
                R.id.drawer_downloads     -> DownloadCleanerFragment()
                R.id.drawer_similar_photo -> SimilarPhotoFinderFragment()
                R.id.drawer_screenshots   -> ScreenshotCleanerFragment()
                R.id.drawer_thumbnails    -> ThumbnailCleanerFragment()
                else -> null
            }
            fragment?.let {
                loadFragment(it)
                updateToolbarTitleFromDrawer(item.itemId)
                bottomNavigation.menu.setGroupCheckable(0, false, true)
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    private fun updateToolbarTitle(itemId: Int) {
        val title = when (itemId) {
            R.id.nav_home    -> "Cleaner Pro"
            R.id.nav_cache   -> "Cache Cleaner"
            R.id.nav_ram     -> "RAM Booster"
            R.id.nav_storage -> "Storage Analysis"
            R.id.nav_apps    -> "App Manager"
            else             -> "Cleaner Pro"
        }
        setToolbarTitle(title)
        bottomNavigation.menu.setGroupCheckable(0, true, true)
    }

    private fun updateToolbarTitleFromDrawer(itemId: Int) {
        val title = when (itemId) {
            R.id.drawer_duplicates    -> "Duplicate Files"
            R.id.drawer_large_files   -> "Large Files"
            R.id.drawer_battery       -> "Battery Usage"
            R.id.drawer_background    -> "Background Apps"
            R.id.drawer_empty_folder  -> "Empty Folders"
            R.id.drawer_old_files     -> "Old Files"
            R.id.drawer_downloads     -> "Downloads"
            R.id.drawer_similar_photo -> "Similar Photos"
            R.id.drawer_screenshots   -> "Screenshots"
            R.id.drawer_thumbnails    -> "Thumbnails"
            else                      -> "Cleaner Pro"
        }
        setToolbarTitle(title)
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = Uri.parse("package:$packageName")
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

    fun navigateTo(destination: NavigationDestination) {
        val (fragment, bottomNavId) = when (destination) {
            NavigationDestination.HOME       -> DashboardFragment()       to R.id.nav_home
            NavigationDestination.CACHE      -> CacheFragment()           to R.id.nav_cache
            NavigationDestination.RAM        -> RamBoosterFragment()      to R.id.nav_ram
            NavigationDestination.STORAGE    -> StorageAnalysisFragment() to R.id.nav_storage
            NavigationDestination.APPS       -> AppManagerFragment()      to R.id.nav_apps
            NavigationDestination.BATTERY    -> BatteryUsageFragment()    to null
            NavigationDestination.BACKGROUND -> BackgroundAppsFragment()  to null
            NavigationDestination.DUPLICATES -> DuplicateFragment()       to null
            NavigationDestination.EMPTY      -> EmptyFolderFragment()     to null
        }
        loadFragment(fragment)
        if (bottomNavId != null) {
            bottomNavigation.selectedItemId = bottomNavId
            updateToolbarTitle(bottomNavId)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            drawerLayout.isDrawerOpen(GravityCompat.START) ->
                drawerLayout.closeDrawer(GravityCompat.START)
            bottomNavigation.selectedItemId != R.id.nav_home ->
                bottomNavigation.selectedItemId = R.id.nav_home
            else -> super.onBackPressed()
        }
    }
}

enum class NavigationDestination {
    HOME, CACHE, RAM, STORAGE, APPS,
    BATTERY, BACKGROUND, DUPLICATES, EMPTY
}