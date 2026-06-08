package com.example.cleaner.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar

open class BaseActivity : AppCompatActivity() {

    protected lateinit var toolbar: androidx.appcompat.widget.Toolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun setContentView(layoutResID: Int) {
        super.setContentView(layoutResID)

        // টুলবার সেটআপ করুন
        setupToolbar()
    }

    private fun setupToolbar() {
        // MaterialToolbar কে AppCompat Toolbar হিসেবে সেটআপ
        val materialToolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        if (materialToolbar != null) {
            toolbar = materialToolbar
            setSupportActionBar(toolbar)
            supportActionBar?.setDisplayShowTitleEnabled(false)
        }
    }

    // টুলবারের টাইটেল পরিবর্তনের জন্য হেল্পার মেথড
    fun setToolbarTitle(title: String) {
        supportActionBar?.title = title
    }

    // টুলবারের সাবটাইটেল পরিবর্তনের জন্য
    fun setToolbarSubtitle(subtitle: String) {
        supportActionBar?.subtitle = subtitle
    }
}