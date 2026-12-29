package com.aez.voicekeyboard
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
class NexusBubbleService : Service() {
 private var wm: WindowManager? = null
 private var view: TextView? = null
 override fun onCreate() {
  super.onCreate()
  wm = getSystemService(WINDOW_SERVICE) as WindowManager
  val v = TextView(this).apply {
   text = "N"; textSize = 21f; gravity = Gravity.CENTER; setTextColor(-1); setBackgroundColor(0xFFCE2635.toInt())
   setOnClickListener { startActivity(Intent(this@NexusBubbleService, NexusActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
  }
  val kind = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
  val p = WindowManager.LayoutParams(58, 58, kind, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 16; y = 220 }
  wm?.addView(v, p); view = v
 }
 override fun onDestroy() { getSharedPreferences("nexus_runtime", MODE_PRIVATE).edit().putBoolean("bubble_enabled", false).apply(); view?.let { try { wm?.removeView(it) } catch (_: Exception) {} }; view = null; super.onDestroy() }
 override fun onBind(i: Intent?): IBinder? = null
}
