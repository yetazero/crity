package com.yetazero.crity.command

import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand
import com.hypixel.hytale.server.core.entity.entities.Player
import com.hypixel.hytale.server.core.permissions.PermissionsModule
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.panel.SettingsPage
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.Feature
import com.yetazero.crity.settings.HighlightStyle
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.Show
import java.util.Locale

class CrityCommand : AbstractPlayerCommand("crity", "server.crity.commands.crity") {
    init {
        requireNoPermission()
        addSubCommand(Choice("damage", Show.entries.map { it.name.lowercase(Locale.ROOT) }) { look, pick -> look.damageNumbers = Show.valueOf(pick.uppercase(Locale.ROOT)) })
        addSubCommand(Choice("health", Show.entries.map { it.name.lowercase(Locale.ROOT) }) { look, pick -> look.healthBar = Show.valueOf(pick.uppercase(Locale.ROOT)) })
        addSubCommand(Choice("highlight", listOf("glow", "bounds", "off")) { look, pick ->
            look.highlight.enabled = pick != "off"
            if (pick != "off") look.highlight.style = HighlightStyle.valueOf(pick.uppercase(Locale.ROOT))
        })
        addSubCommand(Choice("reticle", listOf("on", "off")) { look, pick -> look.reticle.enabled = pick == "on" })
        addSubCommand(Reset())
        addSubCommand(Share())
        addSubCommand(Use())
        addSubCommand(Shared())
        addSubCommand(Unshare())
        addSubCommand(Defaults())
        addSubCommand(WeaponsCommand())
        addSubCommand(AimCommand())
        addSubCommand(FeaturesCommand())
        addSubCommand(FeatureCommand())
        addSubCommand(LimitCommand())
        addSubCommand(StatusCommand())
    }

    override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
        val owner = store.getComponent(ref, Player.getComponentType()) ?: return
        owner.pageManager.openCustomPage(ref, store, SettingsPage(player, PlayerLook.saved(store, ref)))
    }

    private class Choice(name: String, picks: List<String>, change: (Look, String) -> Unit) :
        AbstractPlayerCommand(name, "server.crity.commands.crity.$name") {
        init {
            requireNoPermission()
            for (pick in picks) addSubCommand(object : AbstractPlayerCommand(pick, "server.crity.commands.crity.$name.$pick") {
                init { requireNoPermission() }

                override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
                    val look = PlayerLook.saved(store, ref).copy()
                    change(look, pick)
                    PlayerLook.keep(store, ref, look)
                    context.sendMessage(Message.translation("server.crity.saved"))
                }
            })
        }

        override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
            context.sendMessage(Message.translation("server.crity.commands.crity.$name"))
        }
    }

    private class Reset : AbstractPlayerCommand("reset", "server.crity.commands.crity.reset") {
        init { requireNoPermission() }

        override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
            if (store.getComponent(ref, PlayerLook.TYPE) != null) store.removeComponent(ref, PlayerLook.TYPE)
            context.sendMessage(Message.translation("server.crity.reset"))
        }
    }

    private class Share : AbstractPlayerCommand("share", "server.crity.commands.crity.share") {
        private val name = withRequiredArg("name", "server.crity.commands.crity.share.name", ArgTypes.STRING)

        init { requireNoPermission() }

        override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
            context.sendMessage(Crity.sharing.share(name.get(context), PlayerLook.saved(store, ref), player.uuid, isAdmin(player)).message)
        }
    }

    private class Use : AbstractPlayerCommand("use", "server.crity.commands.crity.use") {
        private val name = withRequiredArg("name", "server.crity.commands.crity.use.name", ArgTypes.STRING)

        init { requireNoPermission() }

        override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
            if (!Crity.enabled(Feature.SHARING)) {
                context.sendMessage(Message.translation("server.crity.feature.off"))
                return
            }
            val title = name.get(context)
            val look = Crity.shared[title]?.look
            if (look == null) {
                context.sendMessage(Message.translation("server.crity.use.missing").param("name", title))
                return
            }
            PlayerLook.keep(store, ref, look)
            context.sendMessage(Message.translation("server.crity.use.done").param("name", title))
        }
    }

    private class Unshare : AbstractPlayerCommand("unshare", "server.crity.commands.crity.unshare") {
        private val name = withRequiredArg("name", "server.crity.commands.crity.use.name", ArgTypes.STRING)

        init { requireNoPermission() }

        override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
            context.sendMessage(Crity.sharing.remove(name.get(context), player.uuid, isAdmin(player)).message)
        }
    }

    private class Shared : AbstractPlayerCommand("shared", "server.crity.commands.crity.shared") {
        init { requireNoPermission() }

        override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
            val names = Crity.sharing.listed().map { it.first }
            context.sendMessage(if (names.isEmpty()) Message.translation("server.crity.shared.none")
                else Message.translation("server.crity.shared.list").param("names", names.joinToString(", ")))
        }
    }

    private class Defaults : AbstractPlayerCommand("defaults", "server.crity.commands.crity.defaults") {
        init { requirePermission(ADMIN) }

        override fun execute(context: CommandContext, store: Store<EntityStore>, ref: Ref<EntityStore>, player: PlayerRef, world: World) {
            Crity.makeDefault(PlayerLook.saved(store, ref))
            context.sendMessage(Message.translation("server.crity.defaults.done"))
        }
    }
}

internal fun isAdmin(player: PlayerRef): Boolean = PermissionsModule.get().hasPermission(player.uuid, ADMIN)

internal const val ADMIN = "crity.admin"
