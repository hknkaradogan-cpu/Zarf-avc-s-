package com.zarfavcisi.app

import android.content.SharedPreferences
import android.graphics.PointF

/** Ayarlar ve kayıtlı noktalar tek yerde tutulur. */
object Prefs {
    const val NAME = "zarf_settings"

    const val KEY_INTERVAL = "interval"       // noktalar arası bekleme (ms)
    const val KEY_CYCLE_PAUSE = "cycle_pause" // son noktadan sonra ek bekleme (ms)
    const val KEY_TAP_MS = "tap_ms"           // dokunmanın basılı kalma süresi (ms)
    const val KEY_CYCLES = "cycles"           // tur sayısı, 0 = sonsuz
    const val KEY_POINTS = "points"

    const val DEF_INTERVAL = 300
    const val DEF_CYCLE_PAUSE = 0
    const val DEF_TAP_MS = 40
    const val DEF_CYCLES = 0

    const val MIN_INTERVAL = 30
    const val MAX_INTERVAL = 60000
    const val MIN_TAP = 10
    const val MAX_TAP = 500
    const val MAX_CYCLE_PAUSE = 600000

    data class Settings(
        val intervalMs: Long,
        val cyclePauseMs: Long,
        val tapMs: Long,
        val cycles: Int
    )

    fun settings(p: SharedPreferences): Settings {
        val tap = p.getInt(KEY_TAP_MS, DEF_TAP_MS).coerceIn(MIN_TAP, MAX_TAP).toLong()
        // Bir sonraki dokunma öncekini iptal etmesin diye aralık, dokunma süresinden uzun tutulur.
        val interval = p.getInt(KEY_INTERVAL, DEF_INTERVAL).coerceIn(MIN_INTERVAL, MAX_INTERVAL)
            .toLong().coerceAtLeast(tap + 10)
        val pause = p.getInt(KEY_CYCLE_PAUSE, DEF_CYCLE_PAUSE).coerceIn(0, MAX_CYCLE_PAUSE).toLong()
        val cycles = p.getInt(KEY_CYCLES, DEF_CYCLES).coerceIn(0, 1_000_000)
        return Settings(interval, pause, tap, cycles)
    }

    fun loadPoints(p: SharedPreferences): MutableList<PointF> =
        p.getString(KEY_POINTS, "").orEmpty()
            .split(";")
            .mapNotNull { item ->
                val parts = item.split(",")
                if (parts.size != 2) return@mapNotNull null
                val x = parts[0].toFloatOrNull()
                val y = parts[1].toFloatOrNull()
                if (x != null && y != null) PointF(x, y) else null
            }
            .toMutableList()

    fun savePoints(p: SharedPreferences, points: List<PointF>) {
        p.edit().putString(KEY_POINTS, points.joinToString(";") { "${it.x},${it.y}" }).apply()
    }
}
