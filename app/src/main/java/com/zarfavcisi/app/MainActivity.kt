package com.zarfavcisi.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("zarf_settings", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(0xFF101827.toInt())
        }
        fun text(value: String, size: Float, color: Int = 0xFFFFFFFF.toInt()) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); setPadding(0, 8, 0, 12)
        }
        root.addView(text("ZARF AVCISI", 28f))
        root.addView(text("Manuel nokta seçmeli otomatik dokunma", 15f, 0xFFCBD5E1.toInt()))
        root.addView(text("1. Erişilebilirlik iznini aç\n2. Oyuna dön ve yüzen panelden nokta seç\n3. Başlat düğmesine bas", 16f))
        root.addView(text("Tıklama aralığı (milisaniye)", 15f))
        val interval = EditText(this).apply {
            setText(prefs.getInt("interval", 1000).toString())
            hint = "1000"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF94A3B8.toInt())
            setPadding(16, 12, 16, 12)
            setBackgroundColor(0xFF263449.toInt())
        }
        root.addView(interval, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply {
            text = "HIZI KAYDET"
            setOnClickListener {
                val value = interval.text.toString().toLongOrNull()
                if (value == null || value < 300 || value > 60000) {
                    Toast.makeText(this@MainActivity, "300–60000 ms arasında bir değer gir.", Toast.LENGTH_LONG).show()
                } else {
                    prefs.edit().putInt("interval", value.toInt()).apply()
                    Toast.makeText(this@MainActivity, "Tıklama aralığı kaydedildi.", Toast.LENGTH_SHORT).show()
                }
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply {
            text = "ERİŞİLEBİLİRLİK AYARLARINI AÇ"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(text("Durum: Hazır", 15f, 0xFF86EFAC.toInt()))
        root.addView(text("Not: Otomasyon yalnızca sen başlattığında çalışır. Ekran açık ve oyun ön planda olmalıdır. Oyunun kullanım koşullarını kontrol et.", 13f, 0xFFCBD5E1.toInt()))
        setContentView(root)
    }
}
