package com.yetazero.crity.servercheck

import com.hypixel.hytale.codec.builder.BuilderCodec
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.server.core.HytaleServer
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.hypixel.hytale.server.core.entity.InteractionContext
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent
import com.hypixel.hytale.server.core.inventory.InventoryComponent
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.ChangeActiveSlotInteraction
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.hypixel.hytale.server.npc.NPCPlugin
import com.yetazero.crity.zoom.ZoomState
import org.joml.Vector3d
import java.util.concurrent.TimeUnit

class WheelTrials : CommandBase("critywheel", "server.crity.commands.crity") {
    private class Turn(val what: String, val gated: Boolean, val from: Int, val to: Int, val step: Int, val slotAfter: Int, val stepAfter: Int)

    private val turns = listOf(
        Turn("a plain wheel", false, 3, 2, 0, 2, 0),
        Turn("the wheel in", true, 3, 2, 0, 3, 1),
        Turn("the wheel in over the first slot", true, 0, 8, 1, 0, 2),
        Turn("the wheel in at the closest", true, 3, 2, 4, 3, 4),
        Turn("the wheel out", true, 3, 4, 2, 3, 1),
        Turn("the wheel out with no zoom", true, 3, 4, 0, 4, 0),
        Turn("a number key far away", true, 1, 6, 2, 6, 2))

    override fun executeSync(context: CommandContext) {
        val world = Universe.get().defaultWorld ?: return
        world.execute {
            val swap = checkNotNull(RootInteraction.getAssetMap().getAsset(ChangeActiveSlotInteraction.DEFAULT_ROOT.id))
            if (!swap.interactionIds.contentEquals(arrayOf("Crity_Wheel_Gate"))) {
                LOG.atWarning().log("WHEEL_FAIL slot changes run %s", swap.interactionIds.joinToString())
                return@execute
            }
            val store = world.entityStore.store
            val sheep = checkNotNull(NPCPlugin.get().spawnNPC(store, "Sheep", null, Vector3d(0.5, HEIGHT, 0.5), Rotation3f())).first()
            store.putComponent(sheep, InventoryComponent.Hotbar.getComponentType(), InventoryComponent.Hotbar(SLOTS))
            store.putComponent(sheep, ZoomState.TYPE, ZoomState())
            next(world, sheep, 0, ArrayList())
        }
    }

    private fun next(world: World, sheep: Ref<EntityStore>, number: Int, failures: MutableList<String>) {
        val store = world.entityStore.store
        val turn = turns.getOrNull(number)
        if (turn == null) {
            if (failures.isEmpty()) LOG.atInfo().log("WHEEL_OK %d turns: the wheel zooms, everything else changes the slot", turns.size)
            else LOG.atWarning().log("WHEEL_FAIL %s", failures.joinToString("; "))
            return
        }
        start(store, sheep, turn)
        HytaleServer.get().taskScheduler.schedule({
            world.execute {
                val slot = hotbar(store, sheep).activeSlot.toInt()
                val step = store.getComponent(sheep, ZoomState.TYPE)!!.step
                if (slot != turn.slotAfter || step != turn.stepAfter) failures += "${turn.what}: slot $slot step $step, expected ${turn.slotAfter} and ${turn.stepAfter}"
                next(world, sheep, number + 1, failures)
            }
        }, WAIT_MS, TimeUnit.MILLISECONDS)
    }

    private fun start(store: Store<EntityStore>, sheep: Ref<EntityStore>, turn: Turn) {
        hotbar(store, sheep).setActiveSlot(turn.from.toByte(), sheep, store)
        store.getComponent(sheep, ZoomState.TYPE)!!.step = turn.step
        val effects = store.ensureAndGetComponent(sheep, EffectControllerComponent.getComponentType())
        val gate = EntityEffect.getAssetMap().getIndex("Crity_Wheel")
        effects.removeEffect(sheep, gate, store)
        if (turn.gated) effects.addInfiniteEffect(sheep, gate, checkNotNull(EntityEffect.getAssetMap().getAsset(gate)), store)
        val manager = checkNotNull(store.getComponent(sheep, InteractionModule.get().interactionManagerComponent))
        val context = InteractionContext.forInteraction(manager, sheep, InteractionType.SwapFrom, store)
        context.metaStore.putMetaObject(Interaction.TARGET_SLOT, turn.to)
        manager.queueExecuteChain(manager.initChain(InteractionType.SwapFrom, context, checkNotNull(RootInteraction.getAssetMap().getAsset(ROOT)), false))
    }

    private fun hotbar(store: Store<EntityStore>, sheep: Ref<EntityStore>) =
        checkNotNull(store.getComponent(sheep, InventoryComponent.Hotbar.getComponentType()))

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
        const val ROOT = "Crity_Check_Swap"
        const val SLOTS: Short = 9
        const val HEIGHT = 200.0
        const val WAIT_MS = 300L
    }
}

class CheckSlotInteraction : SimpleInstantInteraction() {
    override fun firstRun(type: InteractionType, context: InteractionContext, cooldown: CooldownHandler) {
        val buffer = checkNotNull(context.commandBuffer)
        val slot = context.metaStore.getMetaObject(TARGET_SLOT).toByte()
        checkNotNull(buffer.getComponent(context.entity, InventoryComponent.Hotbar.getComponentType())).setActiveSlot(slot, context.entity, buffer)
    }

    override fun simulateFirstRun(type: InteractionType, context: InteractionContext, cooldown: CooldownHandler) {}

    companion object {
        const val ID = "CrityCheckSlot"
        val CODEC: BuilderCodec<CheckSlotInteraction> =
            BuilderCodec.builder(CheckSlotInteraction::class.java, ::CheckSlotInteraction, SimpleInstantInteraction.CODEC).build()
    }
}
