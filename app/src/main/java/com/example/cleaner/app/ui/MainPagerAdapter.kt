package com.example.cleaner.app.ui

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.cleaner.app.ui.cache.CacheFragment
import com.example.cleaner.app.ui.duplicate.DuplicateFragment
import com.example.cleaner.app.ui.largefile.LargeFileFragment

class MainPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 3

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> DuplicateFragment()
            1 -> LargeFileFragment()
            2 -> CacheFragment()
            else -> DuplicateFragment()
        }
    }
}
