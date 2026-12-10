package com.yetazero.crity.damage

import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.settings.Choices

object HitTags {
    const val KILL = "kill"
    const val PLAYER = "player"
    const val PROJECTILE = "projectile"

    val choices = Choices<Unit>(KILL).also { choices ->
        for (tag in listOf(KILL, PLAYER, PROJECTILE)) choices.add(tag, "server.crity.tag.$tag", Unit)
    }

    fun of(damage: Damage, target: Ref<EntityStore>, buffer: CommandBuffer<EntityStore>): MutableSet<String> {
        val tags = HashSet<String>()
        if (damage.source is Damage.ProjectileSource) tags += PROJECTILE
        if (buffer.getComponent(target, PlayerRef.getComponentType()) != null) tags += PLAYER
        val health = buffer.getComponent(target, EntityStatMap.getComponentType())?.get(DefaultEntityStatTypes.getHealth())
        if (health != null && health.get() <= health.min) tags += KILL
        return tags
    }
}
