package com.example.cleaner.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

open class BaseActivity : AppCompatActivity() {

    protected lateinit var toolbar: com.google.android.material.appbar.MaterialToolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun setContentView(layoutResID: Int) {
        super.setContentView(layoutResID)
        setupToolbar()
    }

    private fun setupToolbar() {
        val materialToolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        if (materialToolbar != null) {
            toolbar = materialToolbar
            setSupportActionBar(toolbar)
            // বাগ ফিক্স: false ছিল → true করা হয়েছে
            // false থাকলে setToolbarTitle() কখনো কাজ করে না
            supportActionBar?.setDisplayShowTitleEnabled(true)
        }
    }

    fun setToolbarTitle(title: String) {
        // toolbar.title সরাসরি set — supportActionBar relay এড়িয়ে
        if (::toolbar.isInitialized) {
            toolbar.title = title
        } else {
            supportActionBar?.title = title
        }
    }

    fun setToolbarSubtitle(subtitle: String) {
        if (::toolbar.isInitialized) {
            toolbar.subtitle = subtitle
        } else {
            supportActionBar?.subtitle = subtitle
        }
    }
}