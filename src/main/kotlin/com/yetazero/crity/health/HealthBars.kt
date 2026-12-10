package com.yetazero.crity.health

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.SystemGroup
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.server.core.entity.entities.Player
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.api.CrityEvent
import com.yetazero.crity.api.CrityTargetBarEvent
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.Show
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class HitBars : DamageEventSystem() {
    override fun getGroup(): SystemGroup<EntityStore> = DamageModule.get().inspectDamageGroup

    override fun getQuery(): Query<EntityStore> = EntityStatMap.getComponentType()

    override fun handle(index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, damage: Damage) {
        Watch.guard(Module.HEALTH_BAR) {
            if (damage.isCancelled || !damage.amount.isFinite() || damage.amount <= 0f) return
            val attacker = (damage.source as? Damage.EntitySource)?.ref?.takeIf { it.isValid } ?: return
            val playerRef = buffer.getComponent(attacker, PlayerRef.getComponentType())?.takeIf { it.isValid } ?: return
            val player = buffer.getComponent(attacker, Player.getComponentType()) ?: return
            val look = PlayerLook.of(buffer, attacker)
            if (look.healthBar != Show.CRITY) return
            val health = chunk.getComponent(index, EntityStatMap.getComponentType())?.get(DefaultEntityStatTypes.getHealth()) ?: return
            if (!health.get().isFinite() || !health.max.isFinite() || health.max <= 0f) return
            val target = chunk.getReferenceTo(index)
            val event = CrityEvent.fire { CrityTargetBarEvent(attacker, target, TargetInfo.name(buffer, target)) }
            if (event?.isCancelled == true) return
            val shown = buffer.getComponent(attacker, ShownBar.TYPE)?.bar
            val bar = shown ?: TargetBar(playerRef, look.health).also {
                player.hudManager.addCustomHud(playerRef, it)
                buffer.putComponent(attacker, ShownBar.TYPE, ShownBar(it))
            }
            bar.restyle(look.health)
            val name = when {
                event != null -> event.name
                bar.target == target -> bar.name
                else -> TargetInfo.name(buffer, target)
            }
            bar.hit(target, name, health.get(), health.max, damage.amount)
        }
    }
}

class FadeBars : EntityTickingSystem<EntityStore>() {
    private val query = Query.and(ShownBar.TYPE, Player.getComponentType(), PlayerRef.getComponentType())

    override fun getQuery(): Query<EntityStore> = query

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.HEALTH_BAR) {
            val bar = chunk.getComponent(index, ShownBar.TYPE)?.bar ?: return
            val player = chunk.getReferenceTo(index)
            val look = PlayerLook.of(buffer, player)
            bar.restyle(look.health)
            bar.target?.takeIf { it.isValid && it.store === store }?.let { target ->
                buffer.getComponent(target, EntityStatMap.getComponentType())?.get(DefaultEntityStatTypes.getHealth())?.let { bar.follow(it.get(), it.max) }
                if (look.health.showEffects) bar.effects(TargetInfo.effects(buffer, target, look.health))
            }
            if (look.healthBar == Show.CRITY && bar.step((dt * 1000).toLong())) return
            val playerRef = chunk.getComponent(index, PlayerRef.getComponentType()) ?: return
            val hud = chunk.getComponent(index, Player.getComponentType())?.hudManager
            if (hud?.getCustomHud(TargetBar.KEY) === bar) hud.removeCustomHud(playerRef, TargetBar.KEY)
            buffer.removeComponent(player, ShownBar.TYPE)
        }
    }
}
