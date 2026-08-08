package com.example.cleaner.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.cleaner.app.MainActivity

class CacheCleanerService : AccessibilityService() {

    companion object {
        var instance: CacheCleanerService? = null
            private set

        // "Clear cache" বাটনের সম্ভাব্য লেবেল — ভাষা ও OEM (Samsung/MIUI/stock) ভেদে ভিন্ন হয়
        private val CLEAR_CACHE_LABELS = listOf(
            "Clear cache", "CLEAR CACHE", "Clear Cache",
            "ক্যাশ সাফ করুন", "ক্যাশে সাফ করুন", "ক্যাশ মুছুন", "ক্যাশ ক্লিয়ার করুন"
        )

        // App Info স্ক্রিন থেকে Storage সাব-স্ক্রিনে যাওয়ার বাটন লেবেল
        // (আধুনিক Android-এ Clear cache সরাসরি App Info-তে থাকে না, আগে Storage-এ ঢুকতে হয়)
        private val STORAGE_ENTRY_LABELS = listOf(
            "Storage & cache", "Storage", "STORAGE",
            "স্টোরেজ ও ক্যাশ", "স্টোরেজ"
        )
    }

    private val handler = Handler(Looper.getMainLooper())

    private var targetPackage: String? = null
    private var onResult: ((success: Boolean) -> Unit)? = null
    private var isProcessing = false
    private var attempt = 0
    private var enteredStorageScreen = false

    private val maxAttempts = 12 // প্রতি attempt ~250ms, মোট ~3s স্ক্যান করবে

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                    AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            notificationTimeout = 100
        }
    }

    /**
     * CacheFragment এটা কল করে প্রতিটি অ্যাপের Settings ওপেন করার ঠিক আগে।
     * পুরো flow (Storage খুঁজে বের করা → Clear cache ক্লিক → ফিরে আসা) স্বয়ংক্রিয়ভাবে
     * হয়ে গেলে callback(true/false) আসবে এবং আমাদের অ্যাপ নিজে থেকেই সামনে চলে আসবে।
     * এর জন্য ইউজারের ম্যানুয়ালি ব্যাক চাপার দরকার নেই।
     */
    fun startClearingCache(packageName: String, callback: (success: Boolean) -> Unit) {
        targetPackage = packageName
        onResult = callback
        isProcessing = false
        attempt = 0
        enteredStorageScreen = false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (targetPackage == null) return // কোনো auto-clear flow চলছে না, কিছু করার দরকার নেই

        val eventPackage = event?.packageName?.toString() ?: return
        val isSettingsScreen = eventPackage == "com.android.settings" || eventPackage.contains("settings")
        if (!isSettingsScreen) return

        // একসাথে অনেক event আসতে পারে (window+content changed) — একবারে একটাই attempt চলবে
        if (isProcessing) return
        scheduleAttempt(delayMs = 250)
    }

    private fun scheduleAttempt(delayMs: Long) {
        isProcessing = true
        handler.postDelayed({
            isProcessing = false
            tryClickOnCurrentScreen()
        }, delayMs)
    }

    private fun tryClickOnCurrentScreen() {
        if (targetPackage == null) return // ইতিমধ্যে finish হয়ে গেছে

        val root = rootInActiveWindow
        if (root == null) {
            retryOrGiveUp()
            return
        }

        // ধাপ ১: সরাসরি "Clear cache" আছে কিনা দেখো (কিছু stock Android-এ App Info স্ক্রিনেই থাকে)
        if (findAndClick(root, CLEAR_CACHE_LABELS)) {
            onClearClicked()
            return
        }

        // ধাপ ২: এখনো Storage সাব-স্ক্রিনে ঢুকিনি — তাহলে "Storage" / "Storage & cache" এ ক্লিক করো
        if (!enteredStorageScreen && findAndClick(root, STORAGE_ENTRY_LABELS)) {
            enteredStorageScreen = true
            attempt = 0
            // নতুন স্ক্রিন লোড হওয়ার সময় দাও, তারপর আবার চেষ্টা করো
            scheduleAttempt(delayMs = 400)
            return
        }

        retryOrGiveUp()
    }

    private fun retryOrGiveUp() {
        attempt++
        if (attempt < maxAttempts) {
            scheduleAttempt(delayMs = 250)
        } else {
            finishClear(success = false)
        }
    }

    private fun onClearClicked() {
        // ক্লিক রেজিস্টার হওয়ার সময় দিয়ে তারপর ফিরে আসো
        handler.postDelayed({
            finishClear(success = true)
        }, 350)
    }

    private fun finishClear(success: Boolean) {
        val backCount = if (enteredStorageScreen) 2 else 1
        enteredStorageScreen = false
        attempt = 0

        repeat(backCount) { performGlobalAction(GLOBAL_ACTION_BACK) }

        handler.postDelayed({
            bringAppToFront()

            val callback = onResult
            targetPackage = null
            onResult = null

            // আমাদের অ্যাপ সামনে আসার সময় দিয়ে callback ফায়ার করো
            handler.postDelayed({
                callback?.invoke(success)
            }, 300)
        }, 200)
    }

    private fun bringAppToFront() {
        try {
            // getLaunchIntentForPackage() সবসময় SplashActivity (launcher) টার্গেট করে, আর
            // SplashActivity নিজেকে finish() করে ফেলে — তাই সেটা ব্যবহার করলে প্রতিবার
            // fresh splash + fresh MainActivity তৈরি হয়ে যেত (fragment state হারিয়ে)।
            // এখানে সরাসরি MainActivity টার্গেট করা হচ্ছে, যাতে বিদ্যমান instance-টাই
            // (CacheFragment সহ) সামনে চলে আসে, splash flicker ছাড়াই।
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun findAndClick(node: AccessibilityNodeInfo, labels: List<String>): Boolean {
        val text = node.text?.toString()
        val desc = node.contentDescription?.toString()
        val matches = labels.any { label ->
            text?.equals(label, ignoreCase = true) == true ||
                    desc?.equals(label, ignoreCase = true) == true
        }
        if (matches) {
            // নোড নিজে ক্লিকযোগ্য না হলে ক্লিকযোগ্য parent খুঁজে বের করো
            var clickable: AccessibilityNodeInfo? = node
            while (clickable != null && !clickable.isClickable) {
                clickable = clickable.parent
            }
            val target = clickable ?: node
            return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findAndClick(child, labels)) return true
        }
        return false
    }

    override fun onInterrupt() {
        // Service interrupted
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        targetPackage = null
        onResult = null
        instance = null
    }

    // Manual flow এর জন্য এখনো রাখা হয়েছে (ব্যবহৃত না হলেও future use এর জন্য উপযোগী)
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