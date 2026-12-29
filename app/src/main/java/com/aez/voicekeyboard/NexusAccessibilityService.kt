package com.aez.voicekeyboard

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

/**
 * User-enabled, narrowly scoped Instagram feed scroller.
 * It checks only the active package name and dispatches a vertical swipe.
 * It does not inspect screen text or interact with other apps.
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
