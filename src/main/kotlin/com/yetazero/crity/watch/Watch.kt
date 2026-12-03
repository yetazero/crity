package com.yetazero.crity.watch

import com.hypixel.hytale.logger.HytaleLogger
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class Module {
    DAMAGE_NUMBERS, HEAL_NUMBERS, HEALTH_BAR, HIGHLIGHT, BOXES, RETICLE, AIM, TRACES, ZOOM, PANEL, WEAPONS;

    val key: String get() = name.lowercase(Locale.ROOT).replace("_", "")
}

class Trouble(val count: Long, val last: String, val atMs: Long)

object Watch {
    private val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
    private const val LOGGED_EVERY = 1000L
    private const val LONGEST_MESSAGE = 200
    private val troubles = ConcurrentHashMap<Module, Trouble>()

    inline fun guard(module: Module, work: () -> Unit) {
        try {
            work()
        } catch (failure: Exception) {
            failed(module, failure)
        }
    }

    fun failed(module: Module, failure: Exception, about: String = "") {
        val trouble = troubles.merge(module, Trouble(1, describe(failure), System.currentTimeMillis())) { old, new -> Trouble(old.count + 1, new.last, new.atMs) }!!
        if (trouble.count == 1L || trouble.count % LOGGED_EVERY == 0L) {
            LOG.atWarning().withCause(failure).log("Crity %s failed%s, %d times so far; the rest of Crity keeps working", module.key,
                if (about.isEmpty()) "" else " on $about", trouble.count)
        }
    }

    fun troubles(): Map<Module, Trouble> = troubles.toMap()

    fun forgive() {
        troubles.clear()
    }

    private fun describe(failure: Exception) = (failure.javaClass.simpleName + (failure.message?.let { ": $it" } ?: "")).take(LONGEST_MESSAGE)
}
