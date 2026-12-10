package com.yetazero.crity.command

import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.yetazero.crity.panel.Fields
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.Limit

class LimitCommand : CommandBase("limit", "server.crity.commands.crity.limit") {
    init {
        requirePermission(ADMIN)
        addSubCommand(Set())
        addSubCommand(Clear())
        addSubCommand(Paths())
    }

    override fun executeSync(context: CommandContext) {
        val limits = Crity.numberLimits
        if (limits.isEmpty()) return context.sendMessage(Message.translation("server.crity.limit.none"))
        for ((path, limit) in limits) context.sendMessage(Message.translation("server.crity.limit.listed").param("path", path).param("min", limit.min).param("max", limit.max))
    }

    private class Set : CommandBase("set", "server.crity.commands.crity.limit.set") {
        private val path = withRequiredArg("path", "server.crity.commands.crity.limit.path", ArgTypes.STRING)
        private val min = withRequiredArg("min", "server.crity.commands.crity.limit.min", ArgTypes.DOUBLE)
        private val max = withRequiredArg("max", "server.crity.commands.crity.limit.max", ArgTypes.DOUBLE)

        init {
            requirePermission(ADMIN)
        }

        override fun executeSync(context: CommandContext) {
            val named = known(context, path.get(context)) ?: return
            val limit = Limit(min.get(context), max.get(context)).clean() ?: return context.sendMessage(Message.translation("server.crity.limit.backwards"))
            Crity.limitNumber(named, limit)
            context.sendMessage(Message.translation("server.crity.limit.set").param("path", named).param("min", limit.min).param("max", limit.max))
        }
    }

    private class Clear : CommandBase("clear", "server.crity.commands.crity.limit.clear") {
        private val path = withRequiredArg("path", "server.crity.commands.crity.limit.path", ArgTypes.STRING)

        init {
            requirePermission(ADMIN)
        }

        override fun executeSync(context: CommandContext) {
            val named = known(context, path.get(context)) ?: return
            Crity.limitNumber(named, null)
            context.sendMessage(Message.translation("server.crity.limit.cleared").param("path", named))
        }
    }

    private class Paths : CommandBase("paths", "server.crity.commands.crity.limit.paths") {
        init {
            requirePermission(ADMIN)
        }

        override fun executeSync(context: CommandContext) {
            context.sendMessage(Message.translation("server.crity.limit.paths").param("paths", Fields.numberPaths.joinToString(", ")))
        }
    }

    private companion object {
        fun known(context: CommandContext, typed: String): String? {
            val path = Fields.numberPaths.firstOrNull { it.equals(typed, ignoreCase = true) }
            if (path == null) context.sendMessage(Message.translation("server.crity.limit.unknown").param("path", typed))
            return path
        }
    }
}
