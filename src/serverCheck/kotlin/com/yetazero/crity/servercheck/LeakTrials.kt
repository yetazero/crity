package com.yetazero.crity.servercheck

import com.hypixel.hytale.component.AddReason
import com.hypixel.hytale.component.RemoveReason
import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.server.core.HytaleServer
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.hypixel.hytale.server.core.entity.UUIDComponent
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.damage.EntityTexts
import com.yetazero.crity.damage.TextStyle
import com.yetazero.crity.highlight.GlowEffects
import com.yetazero.crity.settings.Show
import org.joml.Vector3d
import java.util.concurrent.TimeUnit

class LeakTrials : CommandBase("crityleaks", "server.crity.commands.crity") {
    override fun executeSync(context: CommandContext) {
        val world = Universe.get().defaultWorld ?: return
        world.execute {
            val store = world.entityStore.store
            val texts = store.getResource(EntityTexts.TYPE)
            val glows = store.getResource(GlowEffects.TYPE)
            val before = texts.kept to glows.kept
            val spawned = (1..PAIRS * 2).map { number ->
                val holder = EntityStore.REGISTRY.newHolder()
                holder.addComponent(TransformComponent.getComponentType(), TransformComponent(Vector3d(number.toDouble(), HEIGHT, 0.5), Rotation3f()))
                holder.addComponent(UUIDComponent.getComponentType(), UUIDComponent.randomUUID())
                checkNotNull(store.addEntity(holder, AddReason.SPAWN))
            }
            for ((viewer, target) in spawned.chunked(2).map { it[0] to it[1] }) {
                glows.light(viewer, target)
                texts.show(target, viewer, TextStyle(null, Show.CRITY), null)
            }
            val filled = texts.kept to glows.kept
            spawned.filter { it.isValid }.forEach { store.removeEntity(it, RemoveReason.REMOVE) }
            HytaleServer.get().taskScheduler.schedule({
                world.execute {
                    val after = texts.kept to glows.kept
                    if (filled.first < before.first + PAIRS || filled.second < before.second + PAIRS) LOG.atWarning().log("LEAKS_FAIL the trial kept nothing: %s", filled)
                    else if (after != before) LOG.atWarning().log("LEAKS_FAIL texts and glows %s before, %s with %d pairs, %s after they left", before, filled, PAIRS, after)
                    else LOG.atInfo().log("LEAKS_OK %d pairs of texts and glows let go once their entities left", PAIRS)
                }
            }, WAIT_MS, TimeUnit.MILLISECONDS)
        }
    }

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
        const val PAIRS = 200
        const val HEIGHT = 200.0
        const val WAIT_MS = 2000L
    }
}
