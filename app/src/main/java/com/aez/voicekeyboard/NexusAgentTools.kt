package com.aez.voicekeyboard

import android.content.Context
import android.os.Build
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

    fun saveNote(note: String): String {
        val clean = note.trim()
        if (clean.isBlank()) return "یادداشت خالی بود و ذخیره نشد."
        if (clean.length > 4000) return "یادداشت بیش از ۴۰۰۰ نویسه است؛ کوتاه‌ترش کن."
        notesFile.appendText("\n\n[").append(currentTime()).append("]\n").append(clean)
        record("note_saved", clean.take(160))
        return "یادداشت در حافظهٔ خصوصی NEXUS ذخیره شد."
    }

    fun listNotes(): String {
        if (!notesFile.exists()) return "هنوز یادداشتی ذخیره نشده است."
        val text = notesFile.readText(Charsets.UTF_8).trim()
        return if (text.isBlank()) "هنوز یادداشتی ذخیره نشده است." else text.takeLast(6000)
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
