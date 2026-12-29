package com.aez.voicekeyboard

import android.content.Context
import android.os.Build
import android.app.ActivityManager
import android.content.IntentFilter
import android.os.BatteryManager
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Local private tools. Notes and activity records stay in app-private storage. */
class NexusAgentTools(private val context: Context) {
    private val notesFile get() = java.io.File(context.filesDir, "nexus_notes.txt")
    private val journalFile get() = java.io.File(context.filesDir, "nexus_activity.jsonl")

    fun currentTime(): String =
        SimpleDateFormat("EEEE, yyyy-MM-dd HH:mm:ss z", Locale.getDefault()).format(Date())

    fun deviceInfo(): String = buildString {
        append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
        append("\nAndroid: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(')')
        append("\nApp package: ").append(context.packageName)
        append("\nAvailable app-private storage: ").append(context.filesDir.usableSpace / (1024L * 1024L)).append(" MB")
    }

    fun deviceHealth(): String {
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val percent = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val batteryIntent = context.registerReceiver(null, IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val temperature = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)
        return "باتری: " + (if (percent >= 0) "$percent%" else "نامشخص") +
            "\nدمای باتری: " + (if (temperature >= 0) String.format(Locale.getDefault(), "%.1f°C", temperature / 10f) else "نامشخص") +
            "\nRAM آزاد: " + (memory.availMem / (1024L * 1024L)) + " MB" +
            "\nRAM کم: " + (if (memory.lowMemory) "بله" else "خیر") +
            "\nفضای آزاد برنامه: " + (context.filesDir.usableSpace / (1024L * 1024L)) + " MB"
    }

    fun listPrivateFiles(): String {
        val root = context.filesDir
        val files = root.walkTopDown().filter { it.isFile }.take(80).toList()
        if (files.isEmpty()) return "هنوز فایلی در فضای خصوصی برنامه وجود ندارد."
        return files.joinToString("\n") { "• " + it.relativeTo(root).path + " (" + (it.length() / 1024) + " KB)" }.take(6000)
    }

    fun webResearch(query: String): String {
        val client = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
        val url = "https://html.duckduckgo.com/html/?q=" + java.net.URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android) AEZ-NEXUS/1.7").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return "جست‌وجوی وب با خطای HTTP " + response.code + " روبه‌رو شد."
            val document = Jsoup.parse(response.body?.string().orEmpty())
            val results = document.select(".result").take(7)
            if (results.isEmpty()) return "نتیجهٔ قابل‌استخراجی پیدا نشد؛ ممکن است موتور جست‌وجو محدودیت اعمال کرده باشد."
            val output = StringBuilder("نتایج جست‌وجو برای: " + query + "\n")
            for ((index, item) in results.withIndex()) {
                val title = item.selectFirst(".result__title")?.text().orEmpty()
                val link = item.selectFirst("a.result__url, a.result__a")?.absUrl("href").orEmpty()
                val snippet = item.selectFirst(".result__snippet")?.text().orEmpty()
                if (title.isNotBlank()) {
                    output.append(index + 1).append(". ").append(title.take(180)).append("\n")
                    if (snippet.isNotBlank()) output.append(snippet.take(320)).append("\n")
                    if (link.isNotBlank()) output.append(link.take(500)).append("\n")
                    output.append("\n")
                }
            }
            return output.toString().take(6500)
        }
    }
    fun saveNote(note: String): String {
        val clean = note.trim()
        if (clean.isBlank()) return "یادداشت خالی بود و ذخیره نشد."
        if (clean.length > 4000) return "یادداشت بیش از ۴۰۰۰ نویسه است؛ کوتاه‌ترش کن."
        notesFile.appendText("\n\n[" + currentTime() + "]\n" + clean, Charsets.UTF_8)
        record("note_saved", clean.take(160))
        return "یادداشت در حافظهٔ خصوصی NEXUS ذخیره شد."
    }

    fun listNotes(): String {
        if (!notesFile.exists()) return "هنوز یادداشتی ذخیره نشده است."
        val text = notesFile.readText(Charsets.UTF_8).trim()
        return if (text.isBlank()) "هنوز یادداشتی ذخیره نشده است." else text.takeLast(6000)
    }

    fun memorySummary(): String {
        if (!notesFile.exists()) return "حافظهٔ بلندمدت هنوز خالی است."
        val content = notesFile.readText(Charsets.UTF_8).trim()
        if (content.isBlank()) return "حافظهٔ بلندمدت هنوز خالی است."
        val entries = Regex("(?m)^\\[.*?\\]$").findAll(content).count()
        return "حافظهٔ محلی NEXUS\nیادداشت‌ها: $entries\nحجم: " + (notesFile.length() / 1024) + " KB\n\n" + content.takeLast(5200)
    }

    fun clearNotes(): String {
        return try {
            if (notesFile.exists()) notesFile.writeText("", Charsets.UTF_8)
            record("memory_cleared", "user_confirmed")
            "یادداشت‌های حافظهٔ بلندمدت پاک شدند."
        } catch (_: Exception) {
            "پاک‌سازی حافظه انجام نشد."
        }
    }

    fun record(event: String, detail: String) {
        try {
            val row = JSONObject().put("time", currentTime()).put("event", event.take(80)).put("detail", detail.take(500))
            journalFile.appendText(row.toString() + "\n", Charsets.UTF_8)
        } catch (_: Exception) {
            // Logging must never block a task.
        }
    }

    fun recentActivity(): String {
        if (!journalFile.exists()) return "هنوز سابقهٔ فعالیتی ثبت نشده است."
        return journalFile.readLines(Charsets.UTF_8).takeLast(12).joinToString("\n").takeLast(5000)
    }
}
