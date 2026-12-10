package com.yetazero.crity.panel

import com.yetazero.crity.damage.Animation

object PreviewTarget {
    const val BEAT_MS = 1000L
    const val FRAME_MS = 100L
    const val FRAMES = 30
    const val HEAD_TOP = 80
    const val IDLE_FRAME = 9

    fun frame(elapsedMs: Long): Int = ((elapsedMs / FRAME_MS) % FRAMES).toInt()

    data class Motion(val seconds: Float, val fontSize: Int, val rise: Int, val spread: Int)

    fun motion(asset: String): Motion = when (Animation.of(asset)) {
        Animation.SMALL -> Motion(0.75f, 22, 30, 30)
        Animation.RISE -> Motion(0.9f, 28, 40, 0)
        Animation.BURST -> Motion(0.6f, 34, 34, 40)
        Animation.HUGE -> Motion(0.95f, 46, 44, 50)
    }
}
