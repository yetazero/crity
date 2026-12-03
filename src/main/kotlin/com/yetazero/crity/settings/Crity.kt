package com.yetazero.crity.settings

import com.hypixel.hytale.server.core.util.Config
import java.util.WeakHashMap

object Crity {
    private lateinit var config: Config<ServerLooks>
    lateinit var sharing: Sharing
        private set
    private val restricted = WeakHashMap<Look, Pair<Int, Look>>()
    private var changes = 0

    fun use(config: Config<ServerLooks>) {
        this.config = config
        sharing = Sharing({ config.get() }, ::save)
    }

    val defaults: Look get() = config.get().defaults

    val shared: Map<String, SharedLook> get() = config.get().shared

    val disabled: Set<Feature> get() = if (::config.isInitialized) config.get().disabled else emptySet()

    val locked: Set<Feature> get() = if (::config.isInitialized) config.get().locked else emptySet()

    fun enabled(feature: Feature) = feature !in disabled

    fun locked(feature: Feature) = feature in locked

    fun rule(feature: Feature): Rule = when (feature) {
        in disabled -> Rule.OFF
        in locked -> Rule.SERVER
        else -> Rule.PLAYERS
    }

    fun setRule(features: Collection<Feature>, rule: Rule) = change { server ->
        val ruled = features.filter { it.allows(rule) }.toSet()
        server.disabled = if (rule == Rule.OFF) server.disabled + ruled else server.disabled - ruled
        server.locked = if (rule == Rule.SERVER) server.locked + ruled else server.locked - ruled
    }

    val limits: SharingLimits get() = config.get().limits

    fun limitSharing(limits: SharingLimits) = change { it.limits = limits }

    fun makeDefault(look: Look) = change { it.defaults = look.copy().clean() }

    @Synchronized
    fun allowed(look: Look): Look {
        if (!::config.isInitialized) return look
        val server = config.get()
        if (server.disabled.isEmpty() && server.locked.isEmpty()) return look
        restricted[look]?.takeIf { it.first == changes }?.let { return it.second }
        val copy = if (server.locked.isEmpty()) look.copy() else Feature.lock(look, server.defaults, server.locked)
        server.disabled.forEach { it.restrict(copy) }
        restricted[look] = changes to copy
        return copy
    }

    fun save() {
        config.save()
    }

    @Synchronized
    private fun change(edit: (ServerLooks) -> Unit) {
        edit(config.get())
        changes++
        config.save()
    }
}
