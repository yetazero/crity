package com.yetazero.crity.servercheck

import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.CommandManager
import com.hypixel.hytale.server.core.command.system.CommandSender
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.Feature
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.Show
import java.util.UUID
import java.util.concurrent.CompletableFuture

private class Sender(private val admin: Boolean) : CommandSender {
    private val id = UUID.randomUUID()

    override fun getUsername() = if (admin) "CrityTrialAdmin" else "CrityTrialGuest"

    override fun getUuid(): UUID = id

    override fun sendMessage(message: Message) {}

    override fun hasPermission(id: String) = admin

    override fun hasPermission(id: String, def: Boolean) = admin
}

class GuardTrials : CommandBase("crityguard", "server.crity.commands.crity") {
    override fun executeSync(context: CommandContext) {
        val wasOn = Crity.enabled(Feature.AIM)
        run(Sender(admin = false), "crity feature aim ${if (wasOn) "off" else "players"}", "crity feature healthbar server", "crity features").thenRun {
            val failures = ArrayList<String>()
            if (Crity.enabled(Feature.AIM) != wasOn) failures += "a guest switched the aim panel"
            if (Crity.locked(Feature.HEALTH_BAR)) failures += "a guest locked the health bar"
            run(Sender(admin = true), "crity feature healthbar server").thenRun {
                if (!Crity.locked(Feature.HEALTH_BAR)) failures += "an admin could not lock the health bar"
                val hidden = Look().apply { healthBar = Show.HIDDEN; health.color = "#010203" }
                val seen = Crity.allowed(hidden)
                if (seen.healthBar != Crity.defaults.healthBar || seen.health.color != Crity.defaults.health.color) failures += "a locked part kept the player's own look"
                if (hidden.healthBar != Show.HIDDEN) failures += "locking changed the player's saved look"
                run(Sender(admin = true), "crity feature healthbar players").thenRun {
                    if (Crity.locked(Feature.HEALTH_BAR)) failures += "an admin could not unlock the health bar"
                    if (failures.isEmpty()) LOG.atInfo().log("GUARD_OK guests refused, admins obeyed, locks applied")
                    else LOG.atWarning().log("GUARD_FAIL %s", failures.joinToString("; "))
                }
            }
        }
    }

    private fun run(sender: CommandSender, vararg commands: String): CompletableFuture<Void> =
        CompletableFuture.allOf(*commands.map { CommandManager.get().handleCommand(sender, it) }.toTypedArray())

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
    }
}
