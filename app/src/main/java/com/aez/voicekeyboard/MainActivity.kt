package com.aez.voicekeyboard

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("aez_settings", MODE_PRIVATE)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 28, 24, 28)
            setBackgroundColor(0xFF101116.toInt())
        }
        val title = TextView(this).apply {
            text = "AEZ VOICE KEYBOARD"
            textSize = 24f
            setTextColor(0xFFFF4545.toInt())
            gravity = Gravity.CENTER
        }
        val info = TextView(this).apply {
            text = "برای تایپ صوتی در همه برنامه‌ها، کلید سرویس را تنظیم کن، مجوز میکروفون را بده و صفحه‌کلید AEZ را فعال کن."
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(4, 18, 4, 16)
        }
        val keyLabel = TextView(this).apply {
            text = "کلید API سرویس Soniox"
            textSize = 14f
            setTextColor(0xFFFF7777.toInt())
        }
        val keyInput = EditText(this).apply {
            hint = "Soniox API key"
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("soniox_api_key", "") ?: "")
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF999999.toInt())
        }
        val saveKey = Button(this).apply {
            text = "ذخیره کلید روی همین گوشی"
            setOnClickListener {
                val key = keyInput.text.toString().trim()
                if (key.isEmpty()) {
                    prefs.edit().remove("soniox_api_key").apply()
                    Toast.makeText(this@MainActivity, "کلید پاک شد", Toast.LENGTH_SHORT).show()
                } else {
                    prefs.edit().putString("soniox_api_key", key).apply()
                    Toast.makeText(this@MainActivity, "کلید ذخیره شد", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val warning = TextView(this).apply {
            text = "هشدار: کلید اصلی را در گیت‌هاب یا برای دیگران ارسال نکن. واردکردن کلید دائمی در اپ موبایل برای استفاده شخصی و آزمایشی است؛ برای انتشار عمومی باید کلید موقت از سرور امن دریافت شود."
            textSize = 12f
            setTextColor(0xFFFFC56B.toInt())
            setPadding(4, 8, 4, 16)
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
        layout.addView(title)
        layout.addView(info)
        layout.addView(keyLabel)
        layout.addView(keyInput)
        layout.addView(saveKey)
        layout.addView(warning)
        layout.addView(permission)
        layout.addView(enable)
        layout.addView(choose)
        setContentView(layout)
    }
}
