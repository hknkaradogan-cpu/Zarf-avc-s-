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
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL; setPadding(24,32,24,24); setBackgroundColor(0xFF101827.toInt()) }
        fun text(v:String,s:Float,c:Int=0xFFFFFFFF.toInt())=TextView(this).apply { text=v; textSize=s; setTextColor(c); setPadding(0,8,0,10) }
        root.addView(text("✉  ZARF AVCISI  ⚡",27f))
        root.addView(text("Hızlı çoklu nokta otomasyonu",15f,0xFF7DD3FC.toInt()))
        root.addView(text("1. Erişilebilirlik iznini aç\n2. Oyuna dön, küçük paneli başlığından sürükle\n3. Noktaları seç ve başlat",15f))
        root.addView(text("Ek bekleme (ms) — 0 = en hızlı",14f))
        val interval=EditText(this).apply { setText(prefs.getInt("interval",0).toString()); hint="0"; inputType=android.text.InputType.TYPE_CLASS_NUMBER; setTextColor(-1); setHintTextColor(0xFF94A3B8.toInt()); setPadding(14,10,14,10); setBackgroundColor(0xFF263449.toInt()) }
        root.addView(interval,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply { text="HIZI KAYDET"; setOnClickListener {
            val v=interval.text.toString().toLongOrNull()
            if(v==null || v<0 || v>60000) Toast.makeText(this@MainActivity,"0–60000 ms arasında değer gir.",Toast.LENGTH_LONG).show()
            else { prefs.edit().putInt("interval",v.toInt()).apply(); Toast.makeText(this@MainActivity,"Hız kaydedildi.",Toast.LENGTH_SHORT).show() }
        } },LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(Button(this).apply { text="ERİŞİLEBİLİRLİK AYARLARI"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } },LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(text("Not: Gerçek hız Android'in dokunma/erişilebilirlik sınırlarına bağlıdır.",12f,0xFFCBD5E1.toInt()))
        setContentView(root)
    }
}