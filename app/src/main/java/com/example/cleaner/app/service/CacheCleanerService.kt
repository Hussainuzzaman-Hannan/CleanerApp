package com.example.cleaner.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class CacheCleanerService : AccessibilityService() {

    companion object {
        const val ACTION_CLEAR_CACHE = "com.example.cleaner.app.ACTION_CLEAR_CACHE"
        var instance: CacheCleanerService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            notificationTimeout = 100
        }
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val packageName = event.packageName?.toString() ?: return
            if (packageName == "com.android.settings") {
                findAndClickClearCache()
            }
        }
    }

    override fun onInterrupt() {
        // Service interrupted
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    private fun findAndClickClearCache() {
        val root = rootInActiveWindow ?: return
        findNodeAndClick(root, "Clear cache") ||
        findNodeAndClick(root, "Clear Cache") ||
        findNodeAndClick(root, "ক্যাশ সাফ করুন")
    }

    private fun findNodeAndClick(node: AccessibilityNodeInfo, text: String): Boolean {
        if (node.text?.toString()?.contains(text, ignoreCase = true) == true) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            return true
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findNodeAndClick(child, text)) return true
        }
        return false
    }

    fun clearCacheForPackage(packageName: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setClassName(
                    "com.android.settings",
                    "com.android.settings.applications.InstalledAppDetailsTop"
                )
                putExtra("package", packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
