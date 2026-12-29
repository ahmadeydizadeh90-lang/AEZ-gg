package com.aez.voicekeyboard

import android.inputmethodservice.InputMethodService
import android.content.Intent
import android.os.Bundle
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
            text = "برای گفتن متن، میکروفون را بزن"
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
        panel.addView(brand); panel.addView(status); panel.addView(micButton); panel.addView(row)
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
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { sr ->
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { status.text = "در حال گوش‌دادن..." }
                override fun onBeginningOfSpeech() { status.text = "صدات دریافت شد..." }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { status.text = "در حال تبدیل صدا به متن..." }
                override fun onError(error: Int) {
                    listening = false
                    micButton.text = "🎙  شروع تایپ صوتی"
                    status.text = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "خطای میکروفون؛ مجوز و ورودی صدا را بررسی کن"
                        SpeechRecognizer.ERROR_CLIENT -> "خطای سرویس تشخیص گفتار؛ سرویس گفتار گوشی را بررسی کن"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "مجوز میکروفون داده نشده؛ برنامه AEZ را باز کن و مجوز بده"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "اتصال یا سرویس تشخیص گفتار در دسترس نیست"
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "زبان فارسی در سرویس گفتار نصب یا پشتیبانی نمی‌شود"
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "صدایی تشخیص داده نشد؛ نزدیک‌تر صحبت کن و دوباره بزن"
                        else -> "خطای تشخیص گفتار کد $error"
                    }
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        currentInputConnection?.commitText(spoken + " ", 1)
                        status.text = "متن وارد شد ✓"
                    } else status.text = "متنی تشخیص داده نشد"
                    listening = false
                    micButton.text = "🎙  شروع تایپ صوتی"
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!partial.isNullOrBlank()) status.text = partial
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        listening = true
        micButton.text = "■  توقف"
        recognizer?.startListening(intent)
    }

    private fun stopListening() {
        recognizer?.stopListening()
        listening = false
        if (::micButton.isInitialized) micButton.text = "🎙  شروع تایپ صوتی"
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopListening()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        recognizer?.destroy()
        recognizer = null
        super.onDestroy()
    }
}