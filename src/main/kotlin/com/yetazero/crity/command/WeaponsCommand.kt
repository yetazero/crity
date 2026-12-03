package com.yetazero.crity.command

import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.asset.type.item.config.Item
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.hypixel.hytale.server.core.universe.world.World
import com.yetazero.crity.aim.Flight
import com.yetazero.crity.aim.WeaponProfile
import com.yetazero.crity.damage.HitRatio
import java.util.Locale

class WeaponsCommand : CommandBase("weapons", "server.crity.commands.crity.weapons") {
    init {
        requirePermission(ADMIN)
    }

    override fun executeSync(context: CommandContext) {
        var read = 0
        for (item in Item.getAssetMap().assetMap.values.filter { it.weapon != null }.sortedBy { it.id }) {
            val profile = WeaponProfile.of(item) ?: continue
            read++
            LOG.atInfo().log("Crity weapon %s: %s", item.id, describe(profile))
            LOG.atInfo().log("Crity damage %s: %s", item.id, hits(item))
        }
        for (item in Item.getAssetMap().assetMap.values.filter { !it.carryInteractions.isNullOrEmpty() }.sortedBy { it.id }) {
            val profile = WeaponProfile.carried(item)?.takeIf { it.ranged } ?: continue
            read++
            LOG.atInfo().log("Crity weapon %s carried: %s", item.id, describe(profile))
        }
        context.sendMessage(Message.translation("server.crity.weapons.done").param("count", read))
    }

    private fun hits(item: Item) = HitRatio.ladders(item).entries.joinToString("; ") { (group, ladder) ->
        val steps = ladder.steps.joinToString(", ") { step ->
            if (step.endInclusive > step.start) String.format(Locale.ROOT, "%.1f-%.1f", step.start, step.endInclusive) else String.format(Locale.ROOT, "%.1f", step.start)
        }
        "${group.type}${if (group.charged) " charged" else ""} $steps"
    }

    private fun describe(profile: WeaponProfile): String {
        val swings = profile.swings.map { swing ->
            String.format(Locale.ROOT, "swing %.2fs reach %s", swing.charge, swing.reach?.let { String.format(Locale.ROOT, "%.2f", it) } ?: "area")
        }
        val shots = profile.volleys.map { volley ->
            val shot = volley.first()
            val blast = shot.blast?.let { String.format(Locale.ROOT, " blast %.1f", it.radius) }.orEmpty()
            val fuse = shot.fuse?.let { String.format(Locale.ROOT, " fuse %.2fs", it) }.orEmpty()
            val count = if (volley.size > 1) " x${volley.size}" else ""
            String.format(Locale.ROOT, "projectile %.2fs%s speed %.1f gravity %.1f range %.1f%s%s", shot.charge, count, shot.speed, shot.fall, Flight.range(shot, World.TPS), blast, fuse)
        }
        val special = profile.special?.let { " | special: " + describe(it) }.orEmpty()
        return (swings + shots).joinToString("; ") + special
    }

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
    }
}
