package com.aez.voicekeyboard

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Search and download helper for public 3D asset files.
 * Downloads are restricted to links returned by the app's own web search,
 * HTTPS only, a small extension allowlist and a 100 MiB size ceiling.
 */
class NexusAssetTools(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
    private val allowedUrls = linkedSetOf<String>()
    private val downloadDir = File(context.filesDir, "asset_downloads").apply { mkdirs() }
    private var lastDownloaded: File? = null

    @Synchronized
    fun searchAssets(query: String): String {
        val q = query.trim()
        if (q.isBlank()) return "عبارت جست‌وجو خالی است."
        val url = "https://html.duckduckgo.com/html/?q=" + Uri.encode("$q 3D model download GLB FBX OBJ")
        val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android) AEZ-NEXUS/1.4").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return "جست‌وجوی وب ناموفق بود: HTTP ${response.code}"
            val html = response.body?.string().orEmpty()
            val doc = Jsoup.parse(html)
            val results = doc.select("a.result__a").take(8)
            if (results.isEmpty()) return "نتیجهٔ قابل‌استفاده‌ای پیدا نشد. عبارت دقیق‌تری امتحان کن."
            allowedUrls.clear()
            val lines = results.mapIndexedNotNull { index, a ->
                val href = a.attr("href")
                val resolved = resolveSearchUrl(href) ?: return@mapIndexedNotNull null
                if (!resolved.startsWith("https://")) return@mapIndexedNotNull null
                allowedUrls.add(resolved)
                val snippet = a.parent()?.parent()?.selectFirst(".result__snippet")?.text().orEmpty()
                "${index + 1}. ${a.text().take(180)}\nURL: $resolved\n${snippet.take(240)}"
            }
            if (lines.isEmpty()) return "نتایج پیدا شدند اما لینک امن و قابل‌دانلودی نداشتند."
            return "نتایج وب (قبل از دانلود، مجوز و فرمت را بررسی کن):\n\n" + lines.joinToString("\n\n")
        }
    }

    private fun resolveSearchUrl(raw: String): String? {
        return try {
            val parsed = URI(raw)
            if (parsed.host?.contains("duckduckgo.com") == true) {
                val target = Uri.parse(raw).getQueryParameter("uddg")
                if (target.isNullOrBlank()) null else URI(target).toASCIIString()
            } else parsed.toASCIIString()
        } catch (_: Exception) { null }
    }

    @Synchronized
    fun downloadAsset(rawUrl: String): String {
        val url = rawUrl.trim()
        if (url !in allowedUrls) return "دانلود رد شد: فقط لینک‌هایی که NEXUS در جست‌وجوی همین نشست پیدا کرده قابل استفاده‌اند."
        val uri = Uri.parse(url)
        if (uri.scheme != "https") return "فقط لینک HTTPS پذیرفته می‌شود."
        val path = uri.path.orEmpty().lowercase()
        val extension = listOf("glb", "gltf", "fbx", "obj", "zip").firstOrNull { path.endsWith(".$it") }
            ?: return "فرمت لینک پشتیبانی نمی‌شود. فقط GLB، GLTF، FBX، OBJ یا ZIP."
        val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 AEZ-NEXUS/1.4").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return "دانلود ناموفق بود: HTTP ${response.code}"
            val body = response.body ?: return "سرور فایل خالی برگرداند."
            val declared = body.contentLength()
            val maxBytes = 100L * 1024L * 1024L
            if (declared > maxBytes) return "فایل بزرگ‌تر از سقف ۱۰۰ مگابایت است؛ دانلود متوقف شد."
            val nameFromUrl = path.substringAfterLast('/').substringBefore('?').take(100)
            val safeName = nameFromUrl.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "asset.$extension" }
            val out = File(downloadDir, safeName)
            val temp = File(downloadDir, safeName + ".part")
            var total = 0L
            body.byteStream().use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > maxBytes) {
                            temp.delete()
                            return "فایل از سقف ۱۰۰ مگابایت عبور کرد؛ دانلود متوقف شد."
                        }
                        output.write(buffer, 0, count)
                    }
                }
            }
            if (total == 0L) { temp.delete(); return "فایل دانلودشده خالی است." }
            if (!looksLikeExpectedFile(temp, extension)) { temp.delete(); return "محتوای دانلودشده با پسوند فایل مطابقت ندارد؛ احتمالاً صفحهٔ وب به‌جای مدل دریافت شده است." }
            if (out.exists()) out.delete()
            if (!temp.renameTo(out)) { temp.delete(); return "ذخیرهٔ فایل در حافظهٔ برنامه ناموفق بود." }
            lastDownloaded = out
            return "دانلود کامل شد: ${out.name} (${total / 1024} KB). فایل در فضای خصوصی NEXUS ذخیره شد."
        }
    }

    private fun looksLikeExpectedFile(file: File, extension: String): Boolean {
        val head = ByteArray(512)
        val count = file.inputStream().use { it.read(head) }
        if (count <= 0) return false
        val text = String(head, 0, count, Charsets.UTF_8).trimStart()
        return when (extension) {
            "glb" -> count >= 4 && String(head, 0, 4, Charsets.US_ASCII) == "glTF"
            "gltf" -> text.startsWith("{") && text.contains("\"asset\"")
            "zip" -> count >= 4 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte()
            "fbx" -> text.startsWith("Kaydara FBX Binary") || text.startsWith("; FBX")
            "obj" -> Regex("(?m)^(v|o|g|mtllib|#)\\s").containsMatchIn(text)
            else -> false
        }
    }

    @Synchronized
    fun shareLastDownload(): Intent? {
        val file = lastDownloaded?.takeIf { it.exists() } ?: downloadDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.maxByOrNull { it.lastModified() } ?: return null
        val contentUri: Uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = when (file.extension.lowercase()) {
                "glb" -> "model/gltf-binary"
                "gltf" -> "model/gltf+json"
                "fbx" -> "application/octet-stream"
                "obj" -> "text/plain"
                else -> "application/zip"
            }
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
