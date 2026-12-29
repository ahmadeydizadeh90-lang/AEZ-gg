package com.aez.voicekeyboard

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

/**
 * User-enabled, narrowly scoped Instagram feed scroller.
 * User-enabled service. Visible non-editable labels are exposed only on explicit request.
 * Reels gestures remain scoped to Instagram.
 */
class NexusAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var autoScrollRunnable: Runnable? = null
    @Volatile private var scrolling = false
    private var intervalMs = 15000L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (scrolling && !isInstagramForeground()) stopAutoScroll()
    }

    override fun onInterrupt() {
        stopAutoScroll()
    }

    fun isInstagramActive(): Boolean = isInstagramForeground()
    fun isAutoScrollRunning(): Boolean = scrolling

    fun visibleScreenSummary(): String {
        return try {
            val root = rootInActiveWindow ?: return "صفحهٔ فعالی برای خواندن پیدا نشد."
            val output = StringBuilder()
            output.append("برنامهٔ فعال: ").append(root.packageName ?: "نامشخص").append("\n")
            var count = 0
            fun walk(node: android.view.accessibility.AccessibilityNodeInfo?) {
                if (node == null || count >= 70) return
                if (!node.isPassword && !node.isEditable) {
                    val label = listOf(node.text, node.contentDescription)
                        .mapNotNull { it?.toString()?.trim()?.takeIf { value -> value.isNotBlank() } }
                        .distinct().joinToString(" ")
                    if (label.isNotBlank()) {
                        output.append("• ").append(label.take(240)).append("\n")
                        count++
                    }
                }
                for (i in 0 until node.childCount) walk(node.getChild(i))
            }
            walk(root)
            if (count == 0) "متن قابل‌مشاهده‌ای از این صفحه دریافت نشد." else output.toString().take(7000)
        } catch (_: Exception) {
            "خواندن متن قابل‌مشاهدهٔ صفحه ناموفق بود."
        }
    }

    fun startAutoScroll(requestedIntervalMs: Long): Boolean {
        if (instance !== this) return false
        intervalMs = requestedIntervalMs.coerceIn(5000L, 120000L)
        if (!isInstagramForeground()) return false
        stopAutoScroll()
        scrolling = true
        scheduleNext(intervalMs)
        return true
    }

    fun stopAutoScroll(): Boolean {
        val wasRunning = scrolling
        scrolling = false
        autoScrollRunnable?.let { handler.removeCallbacks(it) }
        autoScrollRunnable = null
        return wasRunning
    }

    private fun scheduleNext(delayMs: Long) {
        autoScrollRunnable?.let { handler.removeCallbacks(it) }
        val task = Runnable {
            if (!scrolling) return@Runnable
            if (!isInstagramForeground()) {
                stopAutoScroll()
                return@Runnable
            }
            performVerticalSwipe()
        }
        autoScrollRunnable = task
        handler.postDelayed(task, delayMs)
    }

    private fun performVerticalSwipe() {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = metrics.heightPixels * 0.82f
        val endY = metrics.heightPixels * 0.28f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 350))
            .build()
        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (scrolling) scheduleNext(intervalMs)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (scrolling) scheduleNext(intervalMs)
            }
        }, null)
        if (!accepted && scrolling) scheduleNext(intervalMs)
    }

    private fun isInstagramForeground(): Boolean {
        return try {
            rootInActiveWindow?.packageName?.toString() == "com.instagram.android"
        } catch (_: Exception) {
            false
        }
    }

    override fun onDestroy() {
        stopAutoScroll()
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile var instance: NexusAccessibilityService? = null
            private set
    }
}
