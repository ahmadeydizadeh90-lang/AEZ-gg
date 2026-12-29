package com.aez.voicekeyboard

import android.inputmethodservice.InputMethodService
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import org.json.JSONArray
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class AezImeService : InputMethodService() {
    private var listening = false
    private var audioRecord: AudioRecord? = null
    private var audioThread: Thread? = null
    private var socket: WebSocket? = null
    private val handler = Handler(Looper.getMainLooper())
    private val client by lazy {
        OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }
    private lateinit var status: TextView
    private lateinit var micButton: Button

    override fun onCreateInputView(): View {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 10, 12, 10)
            setBackgroundColor(0xFF171820.toInt())
        }
        val brand = TextView(this).apply {
            text = "AEZ  •  SONIOX LIVE VOICE"
            textSize = 15f
            setTextColor(0xFFFF5555.toInt())
            setPadding(8, 4, 8, 8)
        }
        status = TextView(this).apply {
            text = "برای شروع، میکروفون را بزن"
            textSize = 13f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(8, 4, 8, 8)
        }
        micButton = Button(this).apply {
            text = "🎙  شروع تایپ صوتی"
            setOnClickListener { if (listening) stopListening() else startListening() }
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val space = Button(this).apply { text = "فاصله"; setOnClickListener { currentInputConnection?.commitText(" ", 1) } }
        val delete = Button(this).apply { text = "⌫"; setOnClickListener { currentInputConnection?.deleteSurroundingText(1, 0) } }
        val enter = Button(this).apply { text = "↵"; setOnClickListener { currentInputConnection?.commitText("\n", 1) } }
        row.addView(space, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(delete, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(enter, LinearLayout.LayoutParams(0, -2, 1f))
        panel.addView(brand)
        panel.addView(status)
        panel.addView(micButton)
        panel.addView(row)
        return panel
    }

    private fun startListening() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            status.text = "اول مجوز میکروفون را در برنامه AEZ فعال کن"
            return
        }
        val apiKey = getSharedPreferences("aez_settings", MODE_PRIVATE)
            .getString("soniox_api_key", "")?.trim().orEmpty()
        if (apiKey.isEmpty()) {
            status.text = "ابتدا کلید Soniox را در برنامه AEZ ذخیره کن"
            return
        }
        listening = true
        micButton.text = "■  توقف"
        status.text = "در حال اتصال امن به Soniox..."
        val request = Request.Builder()
            .url("wss://stt-rt.soniox.com/transcribe-websocket")
            .header("Authorization", "Bearer $apiKey")
            .build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val config = JSONObject().apply {
                    put("model", "stt-rt-v6")
                    put("audio_format", "pcm_s16le")
                    put("sample_rate", 16000)
                    put("num_channels", 1)
                    put("language_hints", JSONArray().put("fa"))
                    put("enable_endpoint_detection", true)
                }
                webSocket.send(config.toString())
                handler.post {
                    if (listening) {
                        status.text = "وصل شد؛ صحبت کن..."
                        startAudioCapture()
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val responseJson = JSONObject(text)
                    if (responseJson.has("error_code")) {
                        val message = responseJson.optString("error_message", "خطای سرویس")
                        handler.post { status.text = "خطای Soniox: $message" }
                        return
                    }
                    val tokens = responseJson.optJSONArray("tokens") ?: return
                    val finalText = StringBuilder()
                    val previewText = StringBuilder()
                    for (i in 0 until tokens.length()) {
                        val token = tokens.optJSONObject(i) ?: continue
                        val value = token.optString("text", "")
                        if (value.isEmpty()) continue
                        if (token.optBoolean("is_final", false)) finalText.append(value)
                        else previewText.append(value)
                    }
                    val committed = finalText.toString()
                    if (committed.isNotEmpty()) {
                        handler.post {
                            if (listening) {
                                currentInputConnection?.commitText(committed, 1)
                                status.text = "متن وارد شد؛ ادامه بده..."
                            }
                        }
                    } else if (previewText.isNotEmpty()) {
                        handler.post {
                            if (listening) status.text = previewText.toString()
                        }
                    }
                    if (responseJson.optBoolean("finished", false)) {
                        handler.post { if (listening) status.text = "گفتار پردازش شد" }
                    }
                } catch (_: Exception) {
                    handler.post { if (listening) status.text = "پاسخ نامعتبر از سرویس دریافت شد" }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handler.post {
                    if (listening) {
                        status.text = "اتصال Soniox ناموفق بود: ${t.message ?: "خطای شبکه"}"
                        stopListening()
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handler.post { if (listening) status.text = "اتصال بسته شد: $reason" }
            }
        })
    }

    private fun startAudioCapture() {
        if (!listening || audioRecord != null) return
        val sampleRate = 16000
        val minSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minSize <= 0) {
            status.text = "این گوشی ورودی صوتی ۱۶ کیلوهرتز را پشتیبانی نکرد"
            stopListening()
            return
        }
        val bufferSize = maxOf(minSize * 2, 6400)
        try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                status.text = "راه‌اندازی میکروفون ناموفق بود"
                stopListening()
                return
            }
            audioRecord = recorder
            recorder.startRecording()
            audioThread = thread(name = "AEZ-AudioRecord") {
                val buffer = ByteArray(3200)
                while (listening && !Thread.currentThread().isInterrupted) {
                    val count = try { recorder.read(buffer, 0, buffer.size) } catch (_: Exception) { -1 }
                    if (count > 0 && listening) {
                        val packet = buffer.copyOf(count)
                        if (socket?.send(ByteString.of(*packet)) != true) {
                            handler.post { if (listening) status.text = "ارسال صدا قطع شد" }
                            break
                        }
                    } else if (count < 0) {
                        handler.post { if (listening) status.text = "خطا در خواندن میکروفون: $count" }
                        break
                    }
                }
            }
        } catch (e: Exception) {
            status.text = "خطای میکروفون: ${e.message ?: "نامشخص"}"
            stopListening()
        }
    }

    private fun stopListening() {
        listening = false
        try { audioRecord?.stop() } catch (_: Exception) {}
        try { audioRecord?.release() } catch (_: Exception) {}
        audioRecord = null
        audioThread?.interrupt()
        audioThread = null
        socket?.send("")
        socket?.close(1000, "User stopped")
        socket = null
        if (::micButton.isInitialized) micButton.text = "🎙  شروع تایپ صوتی"
        if (::status.isInitialized) status.text = "تایپ صوتی متوقف شد"
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopListening()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        stopListening()
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
        super.onDestroy()
    }
}
