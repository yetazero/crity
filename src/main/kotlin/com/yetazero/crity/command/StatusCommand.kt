package com.yetazero.crity.command

import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.yetazero.crity.watch.Health
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class StatusCommand : CommandBase("status", "server.crity.commands.crity.status") {
    init {
        requirePermission(ADMIN)
        addSubCommand(Clear())
    }

    override fun executeSync(context: CommandContext) {
        val report = Health.report()
        val nowMs = System.currentTimeMillis()
        context.sendMessage(Message.translation(if (report.healthy) "server.crity.health.works" else "server.crity.health.trouble"))
        for (module in Module.entries) {
            val trouble = report.troubles[module]
            val state = if (trouble == null) Message.translation("server.crity.health.ok")
            else Message.translation("server.crity.health.failing").param("count", trouble.count).param("seconds", (nowMs - trouble.atMs) / 1000)
                .param("error", trouble.last)
            context.sendMessage(Message.join(Message.translation("server.crity.module.${module.key}"), Message.raw(" - "), state))
        }
        for (asset in report.missing) context.sendMessage(Message.translation("server.crity.health.missing").param("name", asset))
        if (report.gameNumbersBack) context.sendMessage(Message.translation("server.crity.health.gameNumbers"))
        Health.kept().thenAccept { kept ->
            context.sendMessage(Message.translation("server.crity.health.kept").param("texts", kept.texts).param("glows", kept.glows)
                .param("weapons", kept.weapons).param("traces", kept.traces).param("waits", kept.waits))
            LOG.atInfo().log("Crity status: %d modules failing, %d assets missing, game numbers %s; kept %d texts, %d glows, %d items, %d traces, %d waits",
                report.troubles.size, report.missing.size, if (report.gameNumbersBack) "back" else "replaced", kept.texts, kept.glows, kept.weapons, kept.traces,
                kept.waits)
        }
    }

    private class Clear : CommandBase("clear", "server.crity.commands.crity.status.clear") {
        init {
            requirePermission(ADMIN)
        }

        override fun executeSync(context: CommandContext) {
            Watch.forgive()
            context.sendMessage(Message.translation("server.crity.health.cleared"))
        }
    }

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
    }
}
