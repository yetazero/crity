package com.yetazero.crity.aim

import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import kotlin.math.ceil

object Swings {
    private const val STEPS_PER_SECOND = 30f
    private const val MOST_STEPS = 30

    fun hits(swing: Swing, buffer: CommandBuffer<EntityStore>, attacker: Ref<EntityStore>, wanted: (Ref<EntityStore>) -> Boolean): Ref<EntityStore>? {
        val selector = swing.selector.newSelector()
        val steps = ceil(swing.runTime * STEPS_PER_SECOND).toInt().coerceIn(1, MOST_STEPS)
        var found: Ref<EntityStore>? = null
        for (step in 1..steps) {
            selector.tick(buffer, attacker, swing.runTime * step / steps, swing.runTime)
            selector.selectTargetEntities(buffer, attacker, { target, _ -> if (found == null) found = target }) { it != attacker && wanted(it) }
            if (found != null) return found
        }
        return null
    }
}
