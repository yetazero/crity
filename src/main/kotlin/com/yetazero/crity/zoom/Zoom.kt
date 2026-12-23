package com.yetazero.crity.zoom

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.protocol.InteractionState
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.server.core.entity.InteractionChain
import com.hypixel.hytale.server.core.entity.InteractionContext
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent
import com.hypixel.hytale.server.core.event.events.player.PlayerInputActionEvent
import com.hypixel.hytale.server.core.modules.entity.component.Spectating
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.ZoomLook
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch
import kotlin.math.abs

enum class ZoomCause { CROUCH, KEY, MOD, WHEEL }

class ZoomState : Component<EntityStore> {
    var crouching = false
    var lastPressMs = 0L
    var keyHeld = false
    var forced: Float? = null
    var chain: InteractionChain? = null
    var cause: ZoomCause? = null
    var strength = 0f
    var step = 0
    var startedMs = 0L

    fun turn(turned: Int, steps: Int): Boolean {
        val next = (step + turned).coerceAtLeast(0)
        if (next == step) return false
        step = next.coerceAtMost(steps)
        return true
    }

    override fun clone(): Component<EntityStore> = ZoomState().also {
        it.crouching = crouching
        it.lastPressMs = lastPressMs
        it.keyHeld = keyHeld
        it.forced = forced
        it.chain = chain
        it.cause = cause
        it.strength = strength
        it.step = step
        it.startedMs = startedMs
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
            val free = chunk.getComponent(index, Spectating.getComponentType()) == null
            val now = System.currentTimeMillis()
            val tapped = look.onCrouch && crouching && !state.crouching && now - state.lastPressMs <= look.tapMs
            if (crouching && !state.crouching) state.lastPressMs = now
            state.crouching = crouching
            val wheel = free && look.enabled && look.onWheel
            state.step = if (wheel) state.step.coerceAtMost(Wheel.steps(look)) else 0
            Wheel.give(buffer, ref, wheel && (state.step > 0 || look.wheelAlways || crouching && !Wheel.holdsBlock(buffer, ref)))
            val forced = state.forced
            val wanted = when {
                !free -> null
                forced != null -> ZoomCause.MOD
                !look.enabled -> null
                state.keyHeld -> ZoomCause.KEY
                look.onCrouch && state.cause == ZoomCause.CROUCH && crouching || tapped -> ZoomCause.CROUCH
                state.step > 0 -> ZoomCause.WHEEL
                else -> null
            }
            val strength = if (wanted == ZoomCause.WHEEL) STRENGTHS[state.step - 1] else nearest(forced ?: look.strength)
            val ended = wanted == ZoomCause.WHEEL && state.chain?.serverState != InteractionState.NotFinished && now - state.startedMs > RENEW_MS
            if (wanted == state.cause && !ended && (wanted == null || strength == state.strength)) return
            state.chain?.let(manager::cancelChains)
            state.chain = null
            state.cause = null
            val root = wanted?.let { RootInteraction.getAssetMap().getAsset(asset(strength)) } ?: return
            val context = InteractionContext.forInteraction(manager, ref, InteractionType.EntityStatEffect, buffer)
            state.chain = manager.initChain(InteractionType.EntityStatEffect, context, root, true).also(manager::queueExecuteChain)
            state.cause = wanted
            state.strength = strength
            state.startedMs = now
        }
    }

    companion object {
        const val ACTION = "Crity_Zoom"
        private const val RENEW_MS = 1000L

        fun hold(event: PlayerInputActionEvent, held: Boolean) {
            val ref = event.playerRef
            ref.store.externalData.world.execute {
                if (ref.isValid) ref.store.ensureAndGetComponent(ref, ZoomState.TYPE).keyHeld = held
            }
        }

        val STRENGTHS = listOf(1.5f, 2f, 2.5f, 3f, 4f, 5f, 6f, 8f, 10f)

        fun nearest(strength: Float) = STRENGTHS.minBy { abs(it - strength) }

        fun asset(look: ZoomLook): String = asset(nearest(look.strength))

        private fun asset(strength: Float): String {
            val label = if (strength % 1f == 0f) strength.toInt().toString() else strength.toString().replace('.', '_')
            return "Crity_Zoom_$label"
        }
    }
}
