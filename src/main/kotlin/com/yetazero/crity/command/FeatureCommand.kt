package com.yetazero.crity.command

import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.Feature
import com.yetazero.crity.settings.Rule
import java.util.Locale

class FeaturesCommand : CommandBase("features", "server.crity.commands.crity.features") {
    init {
        requirePermission(ADMIN)
    }

    override fun executeSync(context: CommandContext) {
        for (feature in Feature.entries) context.sendMessage(Message.translation(LISTED.getValue(Crity.rule(feature))).param("feature", feature.key))
    }

    private companion object {
        val LISTED = mapOf(Rule.PLAYERS to "server.crity.feature.listPlayers", Rule.SERVER to "server.crity.feature.listServer", Rule.OFF to "server.crity.feature.listOff")
    }
}

class FeatureCommand : CommandBase("feature", "server.crity.commands.crity.feature") {
    private val name = withRequiredArg("name", "server.crity.commands.crity.feature.name", ArgTypes.STRING)
    private val state = withRequiredArg("state", "server.crity.commands.crity.feature.state", ArgTypes.STRING)

    init {
        requirePermission(ADMIN)
    }

    override fun executeSync(context: CommandContext) {
        val named = name.get(context).lowercase(Locale.ROOT)
        val features = Feature.named(named)
        val rule = Rule.entries.firstOrNull { it.name.equals(state.get(context), ignoreCase = true) }
        if (features == null || rule == null) {
            context.sendMessage(Message.translation("server.crity.feature.unknown").param("names", Feature.entries.joinToString(", ") { it.key }))
            return
        }
        if (features.none { it.allows(rule) }) {
            context.sendMessage(Message.translation("server.crity.feature.notAllowed").param("name", named))
            return
        }
        Crity.setRule(features, rule)
        context.sendMessage(Message.translation(DONE.getValue(rule)).param("name", named))
    }

    private companion object {
        val DONE = mapOf(Rule.PLAYERS to "server.crity.feature.setPlayers", Rule.SERVER to "server.crity.feature.setServer", Rule.OFF to "server.crity.feature.setOff")
    }
}
