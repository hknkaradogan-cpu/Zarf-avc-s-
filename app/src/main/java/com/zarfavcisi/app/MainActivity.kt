package com.zarfavcisi.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(Prefs.NAME, MODE_PRIVATE) }
    private var pointInfo: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(0xFF101827.toInt())
        }
        val full = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        fun text(value: String, size: Float, color: Int = 0xFFFFFFFF.toInt()) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); setPadding(0, 8, 0, 8)
        }
        fun field(key: String, def: Int) = EditText(this).apply {
            setText(prefs.getInt(key, def).toString())
            hint = def.toString()
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF94A3B8.toInt())
            setPadding(16, 12, 16, 12)
            setBackgroundColor(0xFF263449.toInt())
        }

        root.addView(text("ZARF AVCISI 2.0", 28f))
        root.addView(text("Çok noktalı, sıralı otomatik dokunma", 15f, 0xFFCBD5E1.toInt()))
        root.addView(text(
            "1. Erişilebilirlik iznini aç\n" +
            "2. Oyuna dön, yüzen panelde + NOKTA EKLE'ye bas\n" +
            "3. Ekranda sırayla 1, 2, 3… yerlere dokun, ✓ TAMAM'a bas\n" +
            "4. ▶ BAŞLAT: 1 → 2 → 3 → tekrar 1 şeklinde döner", 15f))

        root.addView(text("Noktalar arası bekleme (ms, ${Prefs.MIN_INTERVAL}–${Prefs.MAX_INTERVAL})", 14f))
        val interval = field(Prefs.KEY_INTERVAL, Prefs.DEF_INTERVAL)
        root.addView(interval, full)

        root.addView(text("Tur sonu ek bekleme (ms, son noktadan sonra; 0 = yok)", 14f))
        val pause = field(Prefs.KEY_CYCLE_PAUSE, Prefs.DEF_CYCLE_PAUSE)
        root.addView(pause, full)

        root.addView(text("Dokunma süresi (ms, ${Prefs.MIN_TAP}–${Prefs.MAX_TAP}; kısa = daha seri)", 14f))
        val tap = field(Prefs.KEY_TAP_MS, Prefs.DEF_TAP_MS)
        root.addView(tap, full)

        root.addView(text("Tur sayısı (0 = durdurana kadar)", 14f))
        val cycles = field(Prefs.KEY_CYCLES, Prefs.DEF_CYCLES)
        root.addView(cycles, full)

        root.addView(Button(this).apply {
            text = "AYARLARI KAYDET"
            setOnClickListener {
                val i = interval.text.toString().toIntOrNull()
                val p = pause.text.toString().toIntOrNull()
                val t = tap.text.toString().toIntOrNull()
                val c = cycles.text.toString().toIntOrNull()
                val error = when {
                    i == null || i !in Prefs.MIN_INTERVAL..Prefs.MAX_INTERVAL -> "Bekleme ${Prefs.MIN_INTERVAL}–${Prefs.MAX_INTERVAL} ms olmalı."
                    p == null || p !in 0..Prefs.MAX_CYCLE_PAUSE -> "Tur sonu bekleme 0–${Prefs.MAX_CYCLE_PAUSE} ms olmalı."
                    t == null || t !in Prefs.MIN_TAP..Prefs.MAX_TAP -> "Dokunma süresi ${Prefs.MIN_TAP}–${Prefs.MAX_TAP} ms olmalı."
                    c == null || c < 0 -> "Tur sayısı 0 veya daha büyük olmalı."
                    t >= i -> "Dokunma süresi, noktalar arası beklemeden kısa olmalı."
                    else -> null
                }
                if (error != null) {
                    Toast.makeText(this@MainActivity, error, Toast.LENGTH_LONG).show()
                } else {
                    prefs.edit()
                        .putInt(Prefs.KEY_INTERVAL, i!!)
                        .putInt(Prefs.KEY_CYCLE_PAUSE, p!!)
                        .putInt(Prefs.KEY_TAP_MS, t!!)
                        .putInt(Prefs.KEY_CYCLES, c!!)
                        .apply()
                    Toast.makeText(this@MainActivity, "Kaydedildi. Bir sonraki BAŞLAT'ta geçerli.", Toast.LENGTH_SHORT).show()
                }
            }
        }, full)

        root.addView(Button(this).apply {
            text = "ERİŞİLEBİLİRLİK AYARLARINI AÇ"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }, full)

        pointInfo = text("", 15f, 0xFF86EFAC.toInt())
        root.addView(pointInfo)
        root.addView(text(
            "İpucu: Panel bir noktanın üstüne gelirse başlığından (⠿) tutup kenara sürükle. " +
            "Ekran açık ve oyun ön planda olmalı. Oyunun kullanım koşullarını kontrol et.",
            13f, 0xFFCBD5E1.toInt()))

        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF101827.toInt())
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        val n = Prefs.loadPoints(prefs).size
        pointInfo?.text = if (n == 0) "Kayıtlı nokta yok" else "Kayıtlı nokta: $n"
    }
}
