package com.yetazero.crity.zoom

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.server.core.entity.InteractionChain
import com.hypixel.hytale.server.core.entity.InteractionContext
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent
import com.hypixel.hytale.server.core.modules.entity.component.Spectating
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.ZoomLook
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class ZoomState : Component<EntityStore> {
    var crouching = false
    var lastPressMs = 0L
    var chain: InteractionChain? = null

    override fun clone(): Component<EntityStore> = ZoomState().also {
        it.crouching = crouching
        it.lastPressMs = lastPressMs
        it.chain = chain
    }

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, ZoomState>
    }
}

class Zooms : EntityTickingSystem<EntityStore>() {
    private val query = Query.and(PlayerRef.getComponentType(), MovementStatesComponent.getComponentType(),
        InteractionModule.get().interactionManagerComponent)

    override fun getQuery(): Query<EntityStore> = query

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.ZOOM) {
            val ref = chunk.getReferenceTo(index)
            val manager = chunk.getComponent(index, InteractionModule.get().interactionManagerComponent) ?: return
            val crouching = chunk.getComponent(index, MovementStatesComponent.getComponentType())?.movementStates?.crouching == true
            val state = chunk.getComponent(index, ZoomState.TYPE) ?: ZoomState().also { buffer.putComponent(ref, ZoomState.TYPE, it) }
            val look = PlayerLook.of(buffer, ref).zoom
            val watching = chunk.getComponent(index, Spectating.getComponentType()) != null
            val now = System.currentTimeMillis()
            if (crouching && !state.crouching) {
                if (look.enabled && !watching && state.chain == null && now - state.lastPressMs <= look.tapMs) {
                    val root = RootInteraction.getAssetMap().getAsset(asset(look))
                    if (root != null) {
                        val context = InteractionContext.forInteraction(manager, ref, InteractionType.EntityStatEffect, buffer)
                        state.chain = manager.initChain(InteractionType.EntityStatEffect, context, root, true).also(manager::queueExecuteChain)
                    }
                }
                state.lastPressMs = now
            }
            state.crouching = crouching
            val chain = state.chain ?: return
            if (crouching && !watching && look.enabled) return
            manager.cancelChains(chain)
            state.chain = null
        }
    }

    companion object {
        val STRENGTHS = listOf(1.5f, 2f, 2.5f, 3f, 4f, 5f, 6f, 8f, 10f)

        fun nearest(strength: Float) = STRENGTHS.minBy { kotlin.math.abs(it - strength) }

        fun asset(look: ZoomLook): String {
            val strength = nearest(look.strength)
            val label = if (strength % 1f == 0f) strength.toInt().toString() else strength.toString().replace('.', '_')
            return "Crity_Zoom_$label"
        }
    }
}
