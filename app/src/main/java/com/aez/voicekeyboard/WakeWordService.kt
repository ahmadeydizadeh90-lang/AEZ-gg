package com.aez.voicekeyboard
import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
class WakeWordService : Service() {
 private var recognizer: SpeechRecognizer? = null
 private val handler = Handler(Looper.getMainLooper())
 private var active = false
 override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
  if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(
   NotificationChannel("nexus_wake", "NEXUS Wake Word", NotificationManager.IMPORTANCE_LOW))
  val pending = PendingIntent.getActivity(this, 0, Intent(this, NexusActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val notification = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "nexus_wake") else Notification.Builder(this)
  startForeground(501, notification.setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("AEZ NEXUS فعال است")
   .setContentText("گوش‌به‌فرمان «سلام نکسوس»؛ برای توقف به برنامه برگرد").setContentIntent(pending).setOngoing(true).build())
  if (!active) { active = true; listen() }
  return START_NOT_STICKY
 }
 private fun listen() {
  if (!active) return
  if (!SpeechRecognizer.isRecognitionAvailable(this)) { stopSelf(); return }
  try {
   recognizer?.destroy()
   recognizer = SpeechRecognizer.createSpeechRecognizer(this)
   recognizer?.setRecognitionListener(object : RecognitionListener {
    override fun onReadyForSpeech(p: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(v: Float) {}
    override fun onBufferReceived(b: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onError(e: Int) { restart() }
    override fun onPartialResults(b: Bundle?) {}
    override fun onEvent(t: Int, b: Bundle?) {}
    override fun onResults(b: Bundle?) {
     val phrase = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.joinToString(" ")?.lowercase().orEmpty()
     if (phrase.contains("سلام نکسوس") || phrase.contains("هی نکسوس") || phrase.contains("hey nexus")) {
      val openApp = PendingIntent.getActivity(this@WakeWordService, 1,
       Intent(this@WakeWordService, NexusActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
       PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
      val manager = getSystemService(NotificationManager::class.java)
      val alert = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this@WakeWordService, "nexus_wake") else Notification.Builder(this@WakeWordService)
      manager.notify(502, alert.setSmallIcon(android.R.drawable.ic_btn_speak_now)
       .setContentTitle("NEXUS صدایت را شنید").setContentText("برای بازکردن دستیار لمس کن")
       .setContentIntent(openApp).setAutoCancel(true).build())
      stopSelf()
     } else restart()
    }
   })
   recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 2)
   })
  } catch (_: Exception) { restart() }
 }
 private fun restart() { if (active) handler.postDelayed({ listen() }, 1000) }
 override fun onDestroy() { active = false; getSharedPreferences("nexus_runtime", MODE_PRIVATE).edit().putBoolean("wake_enabled", false).apply(); handler.removeCallbacksAndMessages(null); recognizer?.cancel(); recognizer?.destroy(); super.onDestroy() }
 override fun onBind(i: Intent?): IBinder? = null
}
