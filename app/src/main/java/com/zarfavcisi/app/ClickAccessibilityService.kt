package com.zarfavcisi.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

class ClickAccessibilityService : AccessibilityService() {
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var panel: View? = null
    private var picker: View? = null
    private var running = false
    private var x = -1f
    private var y = -1f

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showPanel()
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {}
    override fun onInterrupt() { stopClicks() }
    override fun onDestroy() { stopClicks(); removePanel(); super.onDestroy() }

    private fun lp() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 180 }

    private fun showPanel() {
        if (panel != null) return
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 10, 12, 10)
            background = GradientDrawable().apply { setColor(0xEE172235.toInt()); cornerRadius = 22f; setStroke(2, 0xFF22C55E.toInt()) }
        }
        val title = TextView(this).apply { text = "ZARF AVCISI"; setTextColor(Color.WHITE); textSize = 13f; setPadding(4, 2, 4, 8) }
        val select = Button(this).apply { text = "NOKTA SEÇ"; setOnClickListener { beginPick() } }
        val start = Button(this).apply { text = "BAŞLAT"; setOnClickListener { startClicks() } }
        val stop = Button(this).apply { text = "DURDUR"; setOnClickListener { stopClicks() } }
        box.addView(title); box.addView(select); box.addView(start); box.addView(stop)
        panel = box
        try { wm.addView(box, lp()) } catch (_: Exception) { panel = null }
    }

    private fun removePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
    }

    private fun beginPick() {
        if (running) stopClicks()
        val overlay = View(this).apply { setBackgroundColor(0x2200AEEF) }
        overlay.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                x = event.rawX
                y = event.rawY
                try { wm.removeView(overlay) } catch (_: Exception) {}
                picker = null
                Toast.makeText(this, "Nokta kaydedildi: ${x.toInt()}, ${y.toInt()}", Toast.LENGTH_LONG).show()
                true
            } else true
        }
        val full = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        picker = overlay
        try { wm.addView(overlay, full) } catch (_: Exception) { picker = null }
    }

    private fun startClicks() {
        if (x < 0 || y < 0) {
            Toast.makeText(this, "Önce NOKTA SEÇ düğmesine bas.", Toast.LENGTH_SHORT).show()
            return
        }
        if (running) return
        running = true
        clickLoop()
        Toast.makeText(this, "Otomatik dokunma başladı.", Toast.LENGTH_SHORT).show()
    }

    private fun clickLoop() {
        if (!running) return
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 70))
            .build()
        dispatchGesture(gesture, null, null)
        val interval = getSharedPreferences("zarf_settings", MODE_PRIVATE)
            .getInt("interval", 1000).toLong().coerceIn(300, 60000)
        handler.postDelayed({ clickLoop() }, interval)
    }

    private fun stopClicks() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }
}
