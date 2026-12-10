package com.yetazero.crity.settings

import com.hypixel.hytale.server.core.Message
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class Shared(val done: Boolean, val message: Message)

class Sharing(private val looks: () -> ServerLooks, private val save: () -> Unit) {
    private val lastShared = ConcurrentHashMap<UUID, Long>()

    val waiting: Int get() = lastShared.size

    @Synchronized
    fun share(name: String, look: Look, owner: UUID, admin: Boolean, nowMs: Long = System.currentTimeMillis()): Shared {
        val server = looks()
        if (Feature.SHARING.key in server.disabled) return refused("server.crity.feature.off")
        if (!name.matches(ServerLooks.NAME)) return refused("server.crity.share.badName")
        val existing = server.shared[name]
        if (existing != null && existing.owner != owner.toString() && !admin) return refused("server.crity.share.taken", "name" to name)
        if (!admin) {
            val waitMs = server.shareWaitSeconds * 1000L - (nowMs - (lastShared[owner] ?: Long.MIN_VALUE / 2))
            if (waitMs > 0) return refused("server.crity.share.wait", "seconds" to ((waitMs + 999) / 1000).toString())
            val yours = server.shared.values.count { it.owner == owner.toString() }
            if (existing == null && yours >= server.mostPerPlayer) return refused("server.crity.share.tooMany", "most" to server.mostPerPlayer.toString())
        }
        if (existing == null && server.shared.size >= server.mostShared) return refused("server.crity.share.full", "most" to server.mostShared.toString())
        server.shared[name] = SharedLook(existing?.owner ?: owner.toString(), look.copy().clean())
        lastShared[owner] = nowMs
        save()
        return Shared(true, Message.translation("server.crity.share.done").param("name", name))
    }

    @Synchronized
    fun remove(name: String, owner: UUID, admin: Boolean): Shared {
        val server = looks()
        val existing = server.shared[name] ?: return refused("server.crity.use.missing", "name" to name)
        if (existing.owner != owner.toString() && !admin) return refused("server.crity.unshare.denied", "name" to name)
        server.shared.remove(name)
        save()
        return Shared(true, Message.translation("server.crity.unshare.done").param("name", name))
    }

    fun listed(): List<Pair<String, SharedLook>> = looks().shared.toList().sortedByDescending { it.second.featured }

    @Synchronized
    fun toggleFeatured(name: String): Shared {
        val existing = looks().shared[name] ?: return refused("server.crity.use.missing", "name" to name)
        existing.featured = !existing.featured
        save()
        return Shared(true, Message.translation(if (existing.featured) "server.crity.share.featured" else "server.crity.share.unfeatured").param("name", name))
    }

    @Synchronized
    fun offer(name: String, look: Look, featured: Boolean): Boolean {
        val server = looks()
        if (!name.matches(ServerLooks.NAME) || server.shared[name]?.let { it.owner != MOD } == true) return false
        server.shared[name] = SharedLook(MOD, look.copy().clean(), featured)
        save()
        return true
    }

    @Synchronized
    fun withdraw(name: String): Boolean {
        val server = looks()
        if (server.shared[name]?.owner != MOD) return false
        server.shared.remove(name)
        save()
        return true
    }

    fun mayRemove(name: String, owner: UUID, admin: Boolean): Boolean = admin || looks().shared[name]?.owner == owner.toString()

    fun forget(owner: UUID) {
        lastShared.remove(owner)
    }

    private companion object {
        const val MOD = "mod"
    }

    private fun refused(key: String, vararg params: Pair<String, String>): Shared =
        Shared(false, params.fold(Message.translation(key)) { message, (name, value) -> message.param(name, value) })
}
