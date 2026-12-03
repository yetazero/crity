package com.yetazero.crity.watch

class Budget(private val most: Int, private val perSecond: Int) {
    private var left = most.toDouble()
    private var lastMs = -1L

    @Synchronized
    fun take(nowMs: Long): Boolean {
        if (lastMs >= 0) left = minOf(most.toDouble(), left + (nowMs - lastMs).coerceAtLeast(0) * perSecond / 1000.0)
        lastMs = nowMs
        if (left < 1) return false
        left -= 1
        return true
    }
}
