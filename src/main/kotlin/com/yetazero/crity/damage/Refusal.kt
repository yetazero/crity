package com.yetazero.crity.damage

import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.protocol.GameMode
import com.hypixel.hytale.server.core.entity.entities.Player
import com.hypixel.hytale.server.core.modules.entity.component.Invulnerable
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import java.util.Locale

enum class Refusal {
    CREATIVE, INVULNERABLE, PVP_OFF, BLOCKED, NO_DAMAGE;

    val key: String get() = "server.crity.hit.${name.lowercase(Locale.ROOT)}"

    companion object {
        fun of(damage: Damage, attacker: Ref<EntityStore>, target: Ref<EntityStore>, buffer: CommandBuffer<EntityStore>): Refusal? {
            if (buffer.getComponent(target, Invulnerable.getComponentType()) != null) return INVULNERABLE
            val player = buffer.getComponent(target, Player.getComponentType())
            if (player?.gameMode == GameMode.Creative) return CREATIVE
            if (player != null && !buffer.store.externalData.world.worldConfig.isPvpEnabled &&
                buffer.getComponent(attacker, PlayerRef.getComponentType()) != null) return PVP_OFF
            if (damage.initialAmount.isFinite() && damage.initialAmount > 0f) return BLOCKED
            return if (damage.isCancelled) NO_DAMAGE else null
        }
    }
}
