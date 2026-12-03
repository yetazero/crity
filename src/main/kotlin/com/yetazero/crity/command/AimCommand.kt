package com.yetazero.crity.command

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand
import com.hypixel.hytale.server.core.inventory.InventoryComponent
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.aim.AimState
import com.yetazero.crity.aim.Aiming
import com.yetazero.crity.aim.ShotTraces
import com.yetazero.crity.aim.WeaponProfile
import com.yetazero.crity.settings.PlayerLook
import java.util.function.BiPredicate

class AimCommand : AbstractPlayerCommand("aim", "server.crity.commands.crity.aim") {
    init {
        requirePermission(ADMIN)
        addSubCommand(Trace())
    }

    override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
        val item = InventoryComponent.getItemInHand(store, ref)?.item?.id ?: "an empty hand"
        val profile = WeaponProfile.inHands(ref, store)
        val line = when {
            profile == null -> "no weapon read from $item"
            !profile.ranged -> "$item is a melee weapon"
            else -> "$item: " + described(store, world, ref, profile)
        }
        LOG.atInfo().log("Crity aim %s: %s", player.username, line)
        context.sendMessage(Message.translation("server.crity.aim.logged"))
    }

    private fun described(store: Store<EntityStore>, world: World, ref: Ref<EntityStore>, profile: WeaponProfile): String {
        var line = ""
        store.forEachChunk(BiPredicate<ArchetypeChunk<EntityStore>, CommandBuffer<EntityStore>> { _, buffer ->
            line = Aiming.describe(buffer, world, ref, profile, buffer.getComponent(ref, AimState.TYPE)?.heldSeconds, PlayerLook.of(buffer, ref).aim.range.toDouble())
            true
        })
        return line
    }

    private class Trace : AbstractPlayerCommand("trace", "server.crity.commands.crity.aim.trace") {
        init {
            requirePermission(ADMIN)
        }

        override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
            context.sendMessage(Message.translation(if (ShotTraces.toggle(player.uuid)) "server.crity.aim.trace.on" else "server.crity.aim.trace.off"))
        }
    }

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
    }
}
