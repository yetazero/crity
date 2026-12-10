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

    private val server: ServerLooks? get() = if (::config.isInitialized) config.get() else null

    val tuning: Tuning get() = server?.tuning ?: DEFAULT_TUNING

    val numberLimits: Map<String, Limit> get() = server?.numberLimits ?: emptyMap()

    fun enabled(part: Part) = part.key !in (server?.disabled ?: emptySet())

    fun locked(part: Part) = part.key in (server?.locked ?: emptySet())

    fun rule(part: Part): Rule = when {
        !enabled(part) -> Rule.OFF
        locked(part) -> Rule.SERVER
        else -> Rule.PLAYERS
    }

    fun setRule(parts: Collection<Part>, rule: Rule) = change { server ->
        val ruled = parts.filter { it.allows(rule) }.map { it.key }.toSet()
        server.disabled = if (rule == Rule.OFF) server.disabled + ruled else server.disabled - ruled
        server.locked = if (rule == Rule.SERVER) server.locked + ruled else server.locked - ruled
    }

    fun limitNumber(path: String, limit: Limit?) = change { server ->
        if (limit == null) server.numberLimits.remove(path) else server.numberLimits[path] = limit
    }

    val limits: SharingLimits get() = config.get().limits

    fun limitSharing(limits: SharingLimits) = change { it.limits = limits }

    fun makeDefault(look: Look) = change { it.defaults = look.copy().clean() }

    @Synchronized
    fun allowed(look: Look): Look {
        val server = server ?: return look
        if (server.disabled.isEmpty() && server.locked.isEmpty() && server.numberLimits.isEmpty()) return look
        restricted[look]?.takeIf { it.first == changes }?.let { return it.second }
        val parts = Parts.entries
        val own = Look.CODEC.document(look)
        Parts.lock(own, Look.CODEC.document(server.defaults), parts.filter { it.key in server.locked })
        Limits.clamp(own, server.numberLimits)
        val copy = Look.CODEC.read(own)
        parts.filter { it.key in server.disabled }.forEach { it.restrict(copy) }
        restricted[look] = changes to copy
        return copy
    }

    fun save() {
        config.save()
    }

    private val DEFAULT_TUNING = Tuning()

    @Synchronized
    private fun change(edit: (ServerLooks) -> Unit) {
        edit(config.get())
        changes++
        config.save()
    }
}
