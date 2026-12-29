package com.aez.voicekeyboard

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(0xFF101116.toInt())
        }
        val title = TextView(this).apply {
            text = "AEZ VOICE KEYBOARD"
            textSize = 25f
            setTextColor(0xFFFF4545.toInt())
            gravity = Gravity.CENTER
        }
        val info = TextView(this).apply {
            text = "\\nبرای تایپ صوتی در همه برنامه‌ها، مجوز میکروفون را بده و صفحه‌کلید AEZ را فعال کن.\\n\\nبعد از فعال‌سازی، از تنظیمات ورودی گوشی آن را انتخاب کن."
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val permission = Button(this).apply {
            text = "۱) اجازه دسترسی به میکروفون"
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
                else Toast.makeText(this@MainActivity, "مجوز میکروفون فعال است", Toast.LENGTH_SHORT).show()
            }
        }
        val enable = Button(this).apply {
            text = "۲) فعال‌کردن صفحه‌کلید AEZ"
            setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        }
        val choose = Button(this).apply {
            text = "۳) انتخاب صفحه‌کلید AEZ"
            setOnClickListener {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }
        }
        layout.addView(title); layout.addView(info); layout.addView(permission)
        layout.addView(enable); layout.addView(choose)
        setContentView(layout)
    }
}
