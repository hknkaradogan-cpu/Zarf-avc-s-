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
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.SeekBar
import android.widget.Toast
import org.json.JSONArray

class ClickAccessibilityService : AccessibilityService() {
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val points = mutableListOf<Pair<Float, Float>>()
    private var panel: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var picker: PickView? = null
    private var running = false
    private var selecting = false
    private var index = 0
    private var status: TextView? = null
    private var activePoints: List<Pair<Float, Float>> = emptyList()
    private var selectedPointCount = 3

    override fun onServiceConnected() { super.onServiceConnected(); wm = getSystemService(WINDOW_SERVICE) as WindowManager; selectedPointCount = getSharedPreferences("zarf_settings", MODE_PRIVATE).getInt("point_count", 3).coerceIn(1, 10); loadPoints(); showPanel() }
    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {}
    override fun onInterrupt() { stopClicks() }
    override fun onDestroy() { stopClicks(); removePicker(); removePanel(); super.onDestroy() }

    private fun params(width: Int, height: Int) = WindowManager.LayoutParams(
        width, height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun rounded(fill: Int, stroke: Int = Color.TRANSPARENT) = GradientDrawable().apply {
        setColor(fill); cornerRadius = 12f
        if (stroke != Color.TRANSPARENT) setStroke(1, stroke)
    }

    private fun showPanel() {
        if (panel != null) return
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(11, 10, 11, 11)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xE91A3155.toInt(), 0xE90A1830.toInt())).apply {
                cornerRadius = 22f; setStroke(2, 0xCC38BDF8.toInt())
            }
            elevation = 12f
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 8, 8, 9)
            val logo = ImageView(this@ClickAccessibilityService).apply {
                setImageResource(com.zarfavcisi.app.R.drawable.zarf_badge)
                layoutParams = LinearLayout.LayoutParams(42, 42).apply { rightMargin = 10 }
            }
            addView(logo)
            addView(TextView(this@ClickAccessibilityService).apply {
                text = "Zarf Avcısı"
                setTextColor(Color.WHITE); textSize = 18f; typeface = Typeface.DEFAULT_BOLD
            })
            setOnTouchListener { _, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { dragX=e.rawX; dragY=e.rawY; startX=panelParams?.x ?: 12; startY=panelParams?.y ?: 120; true }
                    MotionEvent.ACTION_MOVE -> {
                        panelParams?.let { lp ->
                            lp.x = (startX + e.rawX - dragX).toInt().coerceAtLeast(0)
                            lp.y = (startY + e.rawY - dragY).toInt().coerceAtLeast(0)
                            try { wm.updateViewLayout(box, lp) } catch (_: Exception) {}
                        }; true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                    else -> true
                }
            }
        }
        box.addView(header)
        status = TextView(this).apply {
            setTextColor(0xFFBAE6FD.toInt()); textSize = 13f
            typeface = Typeface.DEFAULT_BOLD; setPadding(5, 1, 5, 6)
        }
        box.addView(status)

        val speedRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        speedRow.addView(TextView(this).apply {
            text = "⚡  TIKLAMA HIZI"; textSize = 14f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, 42, 1f))
        val speedValue = TextView(this).apply {
            textSize = 15f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = rounded(0xFF10233D.toInt(), 0x6638BDF8)
            setPadding(12, 5, 12, 5)
        }
        speedRow.addView(speedValue)
        box.addView(speedRow)
        val speedSeek = SeekBar(this).apply {
            max = 1000
            progress = getSharedPreferences("zarf_settings", MODE_PRIVATE).getInt("interval", 0).coerceIn(0, 1000)
            progressTintList = android.content.res.ColorStateList.valueOf(0xFF16C7FF.toInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(0xFF7DE3FF.toInt())
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    speedValue.text = "$value ms"
                    if (fromUser) getSharedPreferences("zarf_settings", MODE_PRIVATE).edit().putInt("interval", value).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        speedValue.text = "${speedSeek.progress} ms"
        box.addView(speedSeek, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 38))

        box.addView(TextView(this).apply {
            text = "Kullanılacak nokta sayısı"; textSize = 12f; setTextColor(0xFFE2E8F0.toInt())
            setPadding(4, 4, 0, 2)
        })
        val countRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(1, 3, 5, 7, 10).forEach { n ->
            val b = Button(this).apply {
                text = n.toString(); textSize = 13f; isAllCaps = false
                minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
                setPadding(0, 0, 0, 0); setTextColor(Color.WHITE)
                background = rounded(if (n == selectedPointCount) 0xFF087CEB.toInt() else 0x5537475D, 0x6678BDF8)
                stateListAnimator = null
                setOnClickListener {
                    selectedPointCount = n
                    getSharedPreferences("zarf_settings", MODE_PRIVATE).edit().putInt("point_count", n).apply()
                    for (i in 0 until countRow.childCount) {
                        val child = countRow.getChildAt(i) as Button
                        val value = listOf(1, 3, 5, 7, 10)[i]
                        child.background = rounded(if (value == n) 0xFF087CEB.toInt() else 0x5537475D, 0x6678BDF8)
                    }
                    refresh()
                }
            }
            countRow.addView(b, LinearLayout.LayoutParams(0, 40, 1f).apply { rightMargin = 4 })
        }
        box.addView(countRow)

        fun add(label: String, color: Int, action: () -> Unit) {
            val button = Button(this).apply {
                text = label; textSize = 12f; isAllCaps = false
                minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
                setPadding(3, 0, 3, 0); setTextColor(Color.WHITE)
                background = rounded(color)
                stateListAnimator = null
                setOnClickListener { action() }
            }
            box.addView(button, LinearLayout.LayoutParams(244, 49).apply { bottomMargin = 6 })
        }
        add("＋  NOKTA SEÇ", 0xFF075985.toInt()) { beginPick() }
        add("✓  SEÇİMİ BİTİR", 0xFF334155.toInt()) { finishPick() }
        add("⚡  BAŞLAT", 0xFF047857.toInt()) { startClicks() }
        add("■  DURDUR", 0xFF9F1239.toInt()) { stopClicks() }
        add("⌫  TEMİZLE", 0xFF475569.toInt()) { stopClicks(); points.clear(); savePoints(); refresh() }

        panel = box
        panelParams = params(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { x = 12; y = 120 }
        try { wm.addView(box, panelParams) } catch (_: Exception) { panel = null; panelParams = null }
        refresh()
    }

    private var dragX = 0f; private var dragY = 0f; private var startX = 0; private var startY = 0

    private fun refresh() {
        status?.text = "🎯 ${points.size}/10 NOKTA   •   " + when {
            running -> "● ÇALIŞIYOR"
            selecting -> "◉ NOKTA SEÇİMİ"
            else -> "○ HAZIR"
        }
        picker?.invalidate()
    }

    private fun beginPick() {
        if (running) stopClicks()
        if (points.size >= 10) { Toast.makeText(this, "En fazla 10 nokta. Önce temizle.", Toast.LENGTH_SHORT).show(); return }
        if (picker != null) return
        selecting = true
        val view = PickView(); picker = view
        try {
            wm.addView(view, params(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            panel?.let { p -> wm.removeView(p); wm.addView(p, panelParams) }
        } catch (_: Exception) { picker = null; selecting = false }
        refresh()
    }

    private fun finishPick() { selecting = false; removePicker(); refresh() }
    private fun removePicker() { picker?.let { try { wm.removeView(it) } catch (_: Exception) {} }; picker = null }

    private inner class PickView : View(this@ClickAccessibilityService) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            points.forEachIndexed { i, p ->
                // Sadece numara göster: 1, 2, 3... Nokta işareti çizme.
                paint.color = Color.WHITE; paint.textSize = 25f; paint.typeface = Typeface.DEFAULT_BOLD
                paint.setShadowLayer(5f, 1f, 2f, Color.BLACK)
                canvas.drawText("${i + 1}", p.first - 7f, p.second - 12f, paint)
                paint.clearShadowLayer()
            }
            paint.color = 0xEEFFFFFF.toInt(); paint.textSize = 23f; paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText("NOKTAYA DOKUN  ${points.size}/10", 20f, 48f, paint)
        }
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_UP && points.size < 10) {
                points.add(Pair(event.rawX, event.rawY)); savePoints(); invalidate(); refresh()
                Toast.makeText(this@ClickAccessibilityService, "Nokta ${points.size} kaydedildi", Toast.LENGTH_SHORT).show()
                if (points.size == 10) finishPick()
            }
            return true
        }
    }

    private fun startClicks() {
        if (points.isEmpty()) { Toast.makeText(this, "Önce nokta seç.", Toast.LENGTH_SHORT).show(); return }
        finishPick(); if (running) return
        activePoints = points.take(selectedPointCount.coerceAtMost(points.size))
        running = true; index = 0; refresh(); clickLoop()
        Toast.makeText(this, "Hızlı tıklama başladı.", Toast.LENGTH_SHORT).show()
    }

    private fun clickLoop() {
        if (!running || activePoints.isEmpty()) return
        val point = activePoints[index % activePoints.size]
        val path = Path().apply { moveTo(point.first, point.second) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 1)).build()
        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (!running) return
                index = (index + 1) % activePoints.size
                val interval = getSharedPreferences("zarf_settings", MODE_PRIVATE)
                    .getInt("interval", 0).toLong().coerceIn(0, 60000)
                if (interval == 0L) handler.post { clickLoop() }
                else handler.postDelayed({ clickLoop() }, interval)
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (running) handler.postDelayed({ clickLoop() }, 2L)
            }
        }, handler)
        if (!accepted && running) handler.postDelayed({ clickLoop() }, 2L)
    }

    private fun stopClicks() { running = false; activePoints = emptyList(); handler.removeCallbacksAndMessages(null); refresh() }

    private fun savePoints() {
        val a = JSONArray(); points.forEach { a.put(JSONArray().put(it.first.toDouble()).put(it.second.toDouble())) }
        getSharedPreferences("zarf_points", MODE_PRIVATE).edit().putString("points", a.toString()).apply()
    }

    private fun loadPoints() {
        points.clear()
        try {
            val a = JSONArray(getSharedPreferences("zarf_points", MODE_PRIVATE).getString("points", "[]"))
            for (i in 0 until a.length()) { val p = a.getJSONArray(i); points.add(Pair(p.getDouble(0).toFloat(), p.getDouble(1).toFloat())) }
        } catch (_: Exception) {}
    }

    private fun removePanel() { panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }; panel = null; panelParams = null }
}