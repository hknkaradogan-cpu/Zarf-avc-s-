package com.zarfavcisi.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Yüzen panel + çok noktalı sıralı dokunma.
 * Noktalar 1, 2, 3 ... sırasıyla tıklanır, son noktadan sonra tekrar 1'e döner.
 */
class ClickAccessibilityService : AccessibilityService() {
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences(Prefs.NAME, MODE_PRIVATE) }

    private var panel: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var statusText: TextView? = null
    private var pickButton: Button? = null
    private var pickOverlay: View? = null

    private val points = mutableListOf<PointF>()
    private val markers = mutableListOf<TextView>()

    private var running = false
    private var index = 0
    private var cyclesDone = 0
    private var settings = Prefs.Settings(300, 0, 40, 0)
    private val tick = Runnable { step() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        points.clear()
        points.addAll(Prefs.loadPoints(prefs))
        showPanel()
        rebuildLayers()
        updateStatus()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { stopClicks() }

    override fun onDestroy() {
        stopClicks()
        removePickOverlay()
        removeMarkers()
        panel?.let { safeRemove(it) }
        panel = null
        super.onDestroy()
    }

    // ---------- Yardımcılar ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun safeRemove(v: View) { try { wm.removeView(v) } catch (_: Exception) {} }

    private fun overlayParams(w: Int, h: Int, touchable: Boolean = true) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun roundBg(color: Int, radius: Float, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun smallButton(label: String, color: Int, onClick: () -> Unit) = Button(this).apply {
        text = label
        textSize = 12f
        setTextColor(Color.WHITE)
        isAllCaps = false
        minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
        setPadding(dp(10), dp(6), dp(10), dp(6))
        background = roundBg(color, dp(10).toFloat())
        setOnClickListener { onClick() }
    }

    private fun row(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        views.forEachIndexed { i, v ->
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (i > 0) lp.leftMargin = dp(6)
            addView(v, lp)
        }
    }

    // ---------- Panel ----------

    private fun showPanel() {
        if (panel != null) return
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(8))
            background = roundBg(0xEE172235.toInt(), dp(14).toFloat(), 0xFF22C55E.toInt())
        }
        val title = TextView(this).apply {
            text = "⠿ ZARF AVCISI"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }
        val status = TextView(this).apply {
            setTextColor(0xFF86EFAC.toInt())
            textSize = 11f
            setPadding(dp(4), 0, dp(4), dp(6))
        }
        val pick = smallButton("+ NOKTA EKLE", 0xFF2563EB.toInt()) { togglePick() }
        val undo = smallButton("↶ SON", 0xFF475569.toInt()) { removeLastPoint() }
        val clear = smallButton("✕ TÜMÜ", 0xFF7F1D1D.toInt()) { clearPoints() }
        val start = smallButton("▶ BAŞLAT", 0xFF16A34A.toInt()) { startClicks() }
        val stop = smallButton("■ DURDUR", 0xFFDC2626.toInt()) { stopClicks() }

        box.addView(title)
        box.addView(status)
        box.addView(pick, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        box.addView(row(undo, clear).apply { setPadding(0, dp(6), 0, 0) })
        box.addView(row(start, stop).apply { setPadding(0, dp(6), 0, 0) })

        val params = overlayParams(dp(190), WindowManager.LayoutParams.WRAP_CONTENT).apply { x = dp(12); y = dp(140) }
        enableDrag(title, box, params)

        panel = box
        panelParams = params
        statusText = status
        pickButton = pick
    }

    /** Paneli başlığından tutup sürükleyerek noktaların üstünden çekebilirsin. */
    private fun enableDrag(handle: View, target: View, params: WindowManager.LayoutParams) {
        var startX = 0; var startY = 0; var touchX = 0f; var touchY = 0f
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { startX = params.x; startY = params.y; touchX = e.rawX; touchY = e.rawY }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (e.rawX - touchX).toInt()
                    params.y = startY + (e.rawY - touchY).toInt()
                    try { wm.updateViewLayout(target, params) } catch (_: Exception) {}
                }
            }
            true
        }
    }

    private fun updateStatus() {
        val n = points.size
        statusText?.text = when {
            pickOverlay != null -> "Seçim: ekrana sırayla dokun ($n nokta)"
            running -> "Çalışıyor · $n nokta · tur ${cyclesDone + 1}" +
                (if (settings.cycles > 0) "/${settings.cycles}" else "")
            n == 0 -> "Nokta yok"
            else -> "Hazır · $n nokta"
        }
        pickButton?.text = if (pickOverlay != null) "✓ TAMAM" else "+ NOKTA EKLE"
    }

    // ---------- Katmanlar: seçim perdesi < numaralar < panel ----------

    private fun rebuildLayers() {
        removeMarkers()
        panel?.let { safeRemove(it) }

        val size = dp(30)
        points.forEachIndexed { i, p ->
            val m = TextView(this).apply {
                text = (i + 1).toString()
                textSize = 12f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0xCCF59E0B.toInt())
                    setStroke(dp(2), Color.WHITE)
                }
            }
            val lp = overlayParams(size, size, touchable = false).apply {
                x = p.x.toInt() - size / 2
                y = p.y.toInt() - size / 2
            }
            try { wm.addView(m, lp); markers.add(m) } catch (_: Exception) {}
        }

        val pnl = panel
        val pp = panelParams
        if (pnl != null && pp != null) {
            try { wm.addView(pnl, pp) } catch (_: Exception) {}
        }
    }

    private fun removeMarkers() {
        markers.forEach { safeRemove(it) }
        markers.clear()
    }

    private fun highlight(active: Int) {
        markers.forEachIndexed { i, m ->
            (m.background as? GradientDrawable)?.setColor(
                if (i == active) 0xEE22C55E.toInt() else 0xCCF59E0B.toInt()
            )
        }
    }

    // ---------- Nokta seçimi ----------

    private fun togglePick() { if (pickOverlay == null) beginPick() else endPick() }

    private fun beginPick() {
        stopClicks()
        val overlay = View(this).apply { setBackgroundColor(0x3300AEEF) }
        overlay.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_UP) addPoint(e.rawX, e.rawY)
            true
        }
        try {
            wm.addView(overlay, overlayParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT))
        } catch (_: Exception) {
            toast("Seçim ekranı açılamadı."); return
        }
        pickOverlay = overlay
        rebuildLayers()   // numaralar ve panel perdenin üstüne gelsin
        updateStatus()
        toast("Dokunulacak yerlere sırayla bas: 1, 2, 3… Bitince ✓ TAMAM")
    }

    private fun endPick() {
        removePickOverlay()
        updateStatus()
        if (points.isNotEmpty()) toast("${points.size} nokta kaydedildi.")
    }

    private fun removePickOverlay() {
        pickOverlay?.let { safeRemove(it) }
        pickOverlay = null
    }

    private fun addPoint(x: Float, y: Float) {
        points.add(PointF(x, y))
        Prefs.savePoints(prefs, points)
        rebuildLayers()
        updateStatus()
    }

    private fun removeLastPoint() {
        if (points.isEmpty()) return
        stopClicks()
        points.removeAt(points.size - 1)
        Prefs.savePoints(prefs, points)
        rebuildLayers()
        updateStatus()
    }

    private fun clearPoints() {
        stopClicks()
        points.clear()
        Prefs.savePoints(prefs, points)
        rebuildLayers()
        updateStatus()
    }

    // ---------- Dokunma döngüsü ----------

    private fun startClicks() {
        if (pickOverlay != null) endPick()
        if (points.isEmpty()) { toast("Önce + NOKTA EKLE ile en az bir nokta seç."); return }
        if (running) return
        settings = Prefs.settings(prefs)   // ayarlar başta bir kez okunur, döngü hafif kalır
        running = true
        index = 0
        cyclesDone = 0
        updateStatus()
        handler.post(tick)
    }

    private fun step() {
        if (!running || points.isEmpty()) return
        if (index >= points.size) index = 0

        tap(points[index], settings.tapMs)
        highlight(index)

        val wasLast = index == points.size - 1
        index = (index + 1) % points.size
        var delay = settings.intervalMs

        if (wasLast) {
            cyclesDone++
            if (settings.cycles in 1..cyclesDone) {
                handler.postDelayed({ stopClicks(quiet = true); toast("$cyclesDone tur tamamlandı.") }, settings.tapMs + 20)
                return
            }
            delay += settings.cyclePauseMs
            updateStatus()
        }
        handler.postDelayed(tick, delay)
    }

    private fun tap(p: PointF, durationMs: Long) {
        val path = Path().apply { moveTo(p.x, p.y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun stopClicks(quiet: Boolean = false) {
        val was = running
        running = false
        handler.removeCallbacksAndMessages(null)
        highlight(-1)
        updateStatus()
        if (was && !quiet) toast("Durduruldu.")
    }
}
