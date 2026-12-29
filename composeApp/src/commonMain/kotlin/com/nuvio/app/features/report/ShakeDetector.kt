package com.nuvio.app.features.report

import kotlin.math.sqrt

/**
 * A deliberate shake: several hard jolts close together. One bump, a phone dropped on a sofa and walking are
 * not. Android only; iOS recognises a shake itself.
 */
internal class ShakeDetector {
    private val jolts = ArrayDeque<Long>()
    private var quietUntil = 0L

    /** Acceleration in m/s², gravity included. True once for each shake. */
    fun onSample(x: Float, y: Float, z: Float, nowMs: Long): Boolean {
        val g = sqrt(x * x + y * y + z * z) / GRAVITY
        if (g < HARD_G || nowMs < quietUntil) return false
        if (jolts.isNotEmpty() && nowMs - jolts.last() < APART_MS) return false
        jolts.addLast(nowMs)
        while (jolts.first() < nowMs - WITHIN_MS) jolts.removeFirst()
        if (jolts.size < JOLTS) return false
        jolts.clear()
        quietUntil = nowMs + QUIET_MS
        return true
    }

    private companion object {
        const val GRAVITY = 9.81f
        const val HARD_G = 2.4f
        const val JOLTS = 4
        const val APART_MS = 90L
        const val WITHIN_MS = 1_300L
        const val QUIET_MS = 3_000L
    }
}
