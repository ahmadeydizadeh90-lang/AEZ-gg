package com.aez.voicekeyboard
import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Limited, user-enabled navigation bridge.
 * It exposes only Android global navigation actions; it does not inspect screen text,
 * tap arbitrary controls, read passwords, or automate sensitive transactions.
 */
class NexusAccessibilityService : AccessibilityService() {
 override fun onServiceConnected() { super.onServiceConnected(); instance = this }
 override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
 override fun onInterrupt() {}
 override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }
 companion object {
  @Volatile var instance: NexusAccessibilityService? = null
   private set
 }
}
