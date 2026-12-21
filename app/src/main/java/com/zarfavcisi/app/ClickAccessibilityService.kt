package com.zarfavcisi.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import org.json.JSONArray

class ClickAccessibilityService : AccessibilityService() {
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val points = mutableListOf<Pair<Float, Float>>()
    private var panel: LinearLayout? = null
    private var picker: PickView? = null
    private var running = false
    private var selecting = false
    private var index = 0
    private var status: TextView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        loadPoints()
        showPanel()
    }
    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {}
    override fun onInterrupt() { stopClicks() }
    override fun onDestroy() { stopClicks(); removePicker(); removePanel(); super.onDestroy() }

    private fun params(width: Int, height: Int) = WindowManager.LayoutParams(
        width, height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun showPanel() {
        if (panel != null) return
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 8, 10, 8)
            background = GradientDrawable().apply { setColor(0xEE172235.toInt()); cornerRadius = 20f; setStroke(2, 0xFF22C55E.toInt()) }
        }
        box.addView(TextView(this).apply { text = "ZARF AVCISI • ÇOKLU NOKTA"; setTextColor(Color.WHITE); textSize = 12f; typeface = Typeface.DEFAULT_BOLD })
        status = TextView(this).apply { setTextColor(Color.WHITE); textSize = 11f; setPadding(0,5,0,5) }
        box.addView(status)
        fun add(label: String, action: () -> Unit) {
            box.addView(Button(this).apply { text = label; textSize = 11f; setOnClickListener { action() } })
        }
        add("NOKTA EKLE / SEÇ") { beginPick() }
        add("SEÇİMİ BİTİR") { finishPick() }
        add("BAŞLAT") { startClicks() }
        add("DURDUR") { stopClicks() }
        add("NOKTALARI TEMİZLE") { stopClicks(); points.clear(); savePoints(); refresh() }
        panel = box
        try { wm.addView(box, params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply { x=18; y=160 }) } catch (_: Exception) { panel=null }
        refresh()
    }

    private fun refresh() {
        status?.text = "Noktalar: ${points.size}/10  •  " + when { running -> "ÇALIŞIYOR"; selecting -> "NOKTA SEÇİMİ"; else -> "HAZIR" }
        picker?.invalidate()
    }
    private fun beginPick() {
        if (running) stopClicks()
        if (points.size >= 10) { Toast.makeText(this, "En fazla 10 nokta. Önce temizle.", Toast.LENGTH_SHORT).show(); return }
        if (picker != null) return
        selecting = true
        val view = PickView()
        picker = view
        try {
            wm.addView(view, params(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT))
            // Put the control panel above the transparent capture layer so SEÇİMİ BİTİR remains usable.
            panel?.let { p -> wm.removeView(p); wm.addView(p, params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply { x=18; y=160 }) }
        } catch (_: Exception) { picker=null; selecting=false }
        refresh()
    }
    private fun finishPick() { selecting=false; removePicker(); refresh() }
    private fun removePicker() { picker?.let { try { wm.removeView(it) } catch (_: Exception) {} }; picker=null }

    private inner class PickView : View(this@ClickAccessibilityService) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            points.forEachIndexed { i, p ->
                paint.color = 0xDD00C853.toInt(); paint.style=Paint.Style.FILL; canvas.drawCircle(p.first,p.second,17f,paint)
                paint.color=Color.WHITE; paint.textSize=23f; paint.typeface=Typeface.DEFAULT_BOLD; canvas.drawText("${i+1}",p.first+21f,p.second-15f,paint)
            }
            paint.color=0xDDFFFFFF.toInt(); paint.textSize=26f; paint.typeface=Typeface.DEFAULT_BOLD
            canvas.drawText("NOKTALARA DOKUN  ${points.size}/10",24f,55f,paint)
        }
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_UP && points.size < 10) {
                points.add(Pair(event.rawX,event.rawY)); savePoints(); invalidate(); refresh()
                Toast.makeText(this@ClickAccessibilityService,"Nokta ${points.size} kaydedildi",Toast.LENGTH_SHORT).show()
                if (points.size == 10) finishPick()
            }
            return true
        }
    }

    private fun startClicks() {
        if (points.isEmpty()) { Toast.makeText(this,"Önce NOKTA EKLE / SEÇ ile nokta kaydet.",Toast.LENGTH_SHORT).show(); return }
        finishPick()
        if (running) return
        running=true; index=0; refresh(); clickLoop()
        Toast.makeText(this,"Çoklu nokta başladı.",Toast.LENGTH_SHORT).show()
    }
    private fun clickLoop() {
        if (!running || points.isEmpty()) return

        val point = points[index % points.size]
        val path = Path().apply { moveTo(point.first, point.second) }
        // Keep only one gesture in flight. The next tap is scheduled after Android
        // confirms completion, preventing a queue of overlapping gestures.
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 1))
            .build()

        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (!running) return
                index = (index + 1) % points.size
                val interval = getSharedPreferences("zarf_settings", MODE_PRIVATE)
                    .getInt("interval", 3).toLong().coerceIn(3, 60000)
                handler.postDelayed({ clickLoop() }, interval)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (!running) return
                handler.postDelayed({ clickLoop() }, 10L)
            }
        }, handler)

        if (!accepted && running) {
            // Android may temporarily reject a gesture; retry briefly rather than
            // spinning in a tight loop and freezing the overlay.
            handler.postDelayed({ clickLoop() }, 10L)
        }
    }
    private fun stopClicks() { running=false; handler.removeCallbacksAndMessages(null); refresh() }
    private fun savePoints() {
        val array=JSONArray()
        points.forEach { array.put(JSONArray().put(it.first.toDouble()).put(it.second.toDouble())) }
        getSharedPreferences("zarf_points",MODE_PRIVATE).edit().putString("points",array.toString()).apply()
    }
    private fun loadPoints() {
        points.clear()
        try {
            val array=JSONArray(getSharedPreferences("zarf_points",MODE_PRIVATE).getString("points","[]"))
            for (i in 0 until array.length()) { val p=array.getJSONArray(i); points.add(Pair(p.getDouble(0).toFloat(),p.getDouble(1).toFloat())) }
        } catch (_: Exception) {}
    }
    private fun removePanel() { panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }; panel=null }
}
