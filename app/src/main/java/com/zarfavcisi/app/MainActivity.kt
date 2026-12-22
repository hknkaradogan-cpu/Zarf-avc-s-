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
            setPadding(22, 30, 22, 24)
            setBackgroundColor(0xFF050B18.toInt())
        }
        fun text(v: String, s: Float, c: Int = 0xFFFFFFFF.toInt()) =
            TextView(this).apply { text = v; textSize = s; setTextColor(c); setPadding(0, 8, 0, 10) }

        root.addView(text("🦂  AKREX", 30f))
        root.addView(text("EKRAN TIKLAYICI", 17f, 0xFF00C8FF.toInt()))
        root.addView(text("Çoklu hedef otomasyonu", 15f, 0xFFB8C8E8.toInt()))
        root.addView(text("Hız ayarı • Ek bekleme (ms)", 14f))
        val interval = EditText(this).apply {
            setText(prefs.getInt("interval", 0).toString())
            hint = "0 = en hızlı"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(-1); setHintTextColor(0xFF8BA4C7.toInt())
            setPadding(14, 12, 14, 12)
            setBackgroundColor(0xFF14233B.toInt())
        }
        root.addView(interval, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply {
            text = "HIZI KAYDET"
            setOnClickListener {
                val v = interval.text.toString().toLongOrNull()
                if (v == null || v < 0 || v > 60000)
                    Toast.makeText(this@MainActivity, "0–60000 ms arasında değer gir.", Toast.LENGTH_LONG).show()
                else {
                    prefs.edit().putInt("interval", v.toInt()).apply()
                    Toast.makeText(this@MainActivity, "Hız kaydedildi.", Toast.LENGTH_SHORT).show()
                }
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply {
            text = "ERİŞİLEBİLİRLİK İZNİNİ AÇ"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(text("Kullanım: İzni aç, ekrana dön, yüzen AKREX panelinden nokta ekle ve başlat.", 13f, 0xFFB8C8E8.toInt()))
        root.addView(text("1 • 3 • 5 • 7 • 10 hedef   |   Sürüklenebilir panel", 12f, 0xFF00C8FF.toInt()))
        setContentView(root)
    }
}