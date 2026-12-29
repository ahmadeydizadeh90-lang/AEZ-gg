package com.aez.voicekeyboard

import android.inputmethodservice.InputMethodService
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class AezImeService : InputMethodService() {
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var micButton: Button

    override fun onCreateInputView(): View {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 10, 12, 10)
            setBackgroundColor(0xFF171820.toInt())
        }
        val brand = TextView(this).apply {
            text = "AEZ  •  VOICE KEYBOARD"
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
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "تشخیص گفتار در این گوشی در دسترس نیست"
            return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            status.text = "اول مجوز میکروفون را در برنامه AEZ فعال کن"
            Toast.makeText(this, "مجوز میکروفون لازم است", Toast.LENGTH_LONG).show()
            return
        }

        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (listening) status.text = "در حال گوش‌دادن... برای پایان، توقف را بزن"
            }
            override fun onBeginningOfSpeech() {
                if (listening) status.text = "صدات دریافت شد..."
            }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                if (listening) status.text = "در حال تبدیل گفتار..."
            }
            override fun onError(error: Int) {
                if (!listening) return
                if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                    status.text = "هنوز گوش می‌دهم..."
                    restartListening(500)
                } else {
                    listening = false
                    micButton.text = "🎙  شروع تایپ صوتی"
                    status.text = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "خطای میکروفون؛ ورودی صدا را بررسی کن"
                        SpeechRecognizer.ERROR_CLIENT -> "خطای سرویس تشخیص گفتار"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "مجوز میکروفون داده نشده"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "اتصال یا سرویس تشخیص گفتار در دسترس نیست"
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "زبان فارسی پشتیبانی یا نصب نشده"
                        else -> "خطای تشخیص گفتار کد $error"
                    }
                }
            }
            override fun onResults(results: Bundle?) {
                if (!listening) return
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    currentInputConnection?.commitText(spoken + " ", 1)
                    status.text = "متن وارد شد؛ همچنان گوش می‌دهم..."
                }
                restartListening(300)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (listening && !partial.isNullOrBlank()) status.text = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        listening = true
        micButton.text = "■  توقف"
        beginRecognition()
    }

    private fun beginRecognition() {
        if (!listening) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 10000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 8000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2000L)
        }
        try {
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            if (listening) {
                status.text = "اتصال دوباره به میکروفون..."
                restartListening(700)
            }
        }
    }

    private fun restartListening(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            if (listening) beginRecognition()
        }, delayMs)
    }

    private fun stopListening() {
        listening = false
        handler.removeCallbacksAndMessages(null)
        try { recognizer?.cancel() } catch (_: Exception) {}
        if (::micButton.isInitialized) micButton.text = "🎙  شروع تایپ صوتی"
        if (::status.isInitialized) status.text = "تایپ صوتی متوقف شد"
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopListening()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        stopListening()
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }
}