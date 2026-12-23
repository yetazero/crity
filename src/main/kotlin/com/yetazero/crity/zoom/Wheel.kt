package com.yetazero.crity.zoom

import com.hypixel.hytale.codec.builder.BuilderCodec
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.protocol.InteractionCooldown
import com.hypixel.hytale.protocol.InteractionState
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.protocol.WaitForDataFrom
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect
import com.hypixel.hytale.server.core.entity.InteractionContext
import com.hypixel.hytale.server.core.entity.InteractionManager
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent
import com.hypixel.hytale.server.core.inventory.InventoryComponent
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.ChangeActiveSlotInteraction
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.ZoomLook

object Wheel {
    private const val PACK = "yetazero:Crity"
    private const val EFFECT = "Crity_Wheel"
    private const val GATE = "Crity_Wheel_Gate"

    fun attach() {
        val swap = ChangeActiveSlotInteraction.DEFAULT_ROOT
        val cooldown = InteractionCooldown("ChangeActiveSlot", 0f, false, InteractionManager.DEFAULT_CHARGE_TIMES, true, false)
        RootInteraction.getAssetStore().loadAssets(PACK, listOf(RootInteraction(swap.id, cooldown, GATE)))
    }

    fun detach() {
        RootInteraction.getAssetStore().loadAssets(PACK, listOf(ChangeActiveSlotInteraction.DEFAULT_ROOT))
    }

    fun turned(from: Int, to: Int, slots: Int): Int = when (Math.floorMod(to - from, slots)) {
        1 -> -1
        slots - 1 -> 1
        else -> 0
    }

    fun steps(look: ZoomLook): Int = Zooms.STRENGTHS.count { it <= Zooms.nearest(look.strength) }

    fun give(buffer: CommandBuffer<EntityStore>, player: Ref<EntityStore>, wanted: Boolean) {
        val effects = buffer.getComponent(player, EffectControllerComponent.getComponentType()) ?: return
        val index = EntityEffect.getAssetMap().getIndex(EFFECT)
        val effect = EntityEffect.getAssetMap().getAsset(index) ?: return
        if (effects.hasEffect(index) == wanted) return
        if (wanted) effects.addInfiniteEffect(player, index, effect, buffer)
        else effects.removeEffect(player, index, buffer)
    }

    fun holdsBlock(buffer: CommandBuffer<EntityStore>, player: Ref<EntityStore>): Boolean =
        buffer.getComponent(player, InventoryComponent.Hotbar.getComponentType())?.activeItem?.item?.hasBlockType() == true
}

class WheelInteraction : SimpleInstantInteraction() {
    override fun getWaitForDataFrom() = WaitForDataFrom.Server

    override fun firstRun(type: InteractionType, context: InteractionContext, cooldown: CooldownHandler) {
        if (!zoomed(context)) context.state.state = InteractionState.Failed
    }

    override fun simulateFirstRun(type: InteractionType, context: InteractionContext, cooldown: CooldownHandler) {}

    private fun zoomed(context: InteractionContext): Boolean {
        val buffer = context.commandBuffer ?: return false
        if (context.metaStore.getIfPresentMetaObject(ChangeActiveSlotInteraction.PLACE_MOVED_ITEM) != null) return false
        val target = context.metaStore.getIfPresentMetaObject(TARGET_SLOT) ?: return false
        val hotbar = buffer.getComponent(context.entity, InventoryComponent.Hotbar.getComponentType()) ?: return false
        val state = buffer.getComponent(context.entity, ZoomState.TYPE) ?: return false
        val turned = Wheel.turned(hotbar.activeSlot.toInt(), target, hotbar.inventory.capacity.toInt())
        return turned != 0 && state.turn(turned, Wheel.steps(PlayerLook.of(buffer, context.entity).zoom))
    }

    companion object {
        const val ID = "CrityWheel"
        val CODEC: BuilderCodec<WheelInteraction> =
            BuilderCodec.builder(WheelInteraction::class.java, ::WheelInteraction, SimpleInstantInteraction.CODEC).build()
    }
}
