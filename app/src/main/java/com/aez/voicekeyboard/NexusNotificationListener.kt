package com.aez.voicekeyboard

import android.service.notification.NotificationListenerService

/** Reads active notifications only after explicit user opt-in and per-request confirmation. */
class NexusNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() { super.onListenerConnected(); instance = this }
    override fun onListenerDisconnected() { if (instance === this) instance = null; super.onListenerDisconnected() }

    fun summarizeActiveNotifications(): String {
        return try {
            val rows = activeNotifications.filterNot { it.isOngoing }.takeLast(25).mapNotNull { item ->
                val extras = item.notification.extras
                val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
                val body = extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty()
                val app = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(item.packageName, 0)).toString() } catch (_: Exception) { item.packageName }
                if (title.isBlank() && body.isBlank()) null else app + ": " + (title + " " + body).trim().take(360)
            }
            if (rows.isEmpty()) "اعلان فعالی برای خلاصه‌سازی پیدا نشد."
            else "اعلان‌های فعال (بدون ذخیره):\n" + rows.joinToString("\n")
        } catch (_: Exception) { "خواندن اعلان‌ها ممکن نشد. دسترسی را بررسی کن." }
    }

    companion object {
        @Volatile var instance: NexusNotificationListener? = null
            private set
    }
}