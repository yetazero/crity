package com.yetazero.crity.heal

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.dependency.Dependency
import com.hypixel.hytale.component.dependency.Order
import com.hypixel.hytale.component.dependency.SystemDependency
import com.hypixel.hytale.component.dependency.SystemTypeDependency
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems.EntityViewer
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatsModule
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatsSystems
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.api.CrityTextEvent
import com.yetazero.crity.damage.EntityText
import com.yetazero.crity.damage.EntityTexts
import com.yetazero.crity.damage.Label
import com.yetazero.crity.damage.TextStyle
import com.yetazero.crity.settings.HealLook
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch
import kotlin.math.floor
import com.yetazero.crity.settings.Crity

class HealPending : Component<EntityStore> {
    var amount = 0f
    var waitedMs = 0L

    override fun clone(): Component<EntityStore> = HealPending().also {
        it.amount = amount
        it.waitedMs = waitedMs
    }

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, HealPending>
    }
}

class HealNumbers : EntityTickingSystem<EntityStore>() {
    private val dependencies: Set<Dependency<EntityStore>> = setOf(
        SystemDependency(Order.BEFORE, EntityStatsSystems.ClearChanges::class.java),
        SystemTypeDependency(Order.AFTER, EntityStatsModule.get().statModifyingSystemType)
    )
    private val query = Query.and(EntityStatMap.getComponentType(), TransformComponent.getComponentType())

    override fun getDependencies(): Set<Dependency<EntityStore>> = dependencies

    override fun getQuery(): Query<EntityStore> = query

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.HEAL_NUMBERS) {
            val stats = chunk.getComponent(index, EntityStatMap.getComponentType()) ?: return
            val healed = healedThisTick(stats)
            val target = chunk.getReferenceTo(index)
            val pending = chunk.getComponent(index, HealPending.TYPE)
            if (healed <= 0f && pending == null) return
            val gathered = (pending ?: HealPending().also { buffer.putComponent(target, HealPending.TYPE, it) })
            gathered.amount += healed
            gathered.waitedMs += (dt * 1000).toLong()
            if (gathered.waitedMs < Crity.tuning.healGatherMs) return
            if (gathered.amount > 0f) show(store, buffer, target, gathered.amount)
            buffer.removeComponent(target, HealPending.TYPE)
        }
    }

    private fun healedThisTick(stats: EntityStatMap): Float {
        val health = DefaultEntityStatTypes.getHealth()
        val values = stats.selfStatValues.get(health) ?: return 0f
        var healed = 0f
        for (i in 0 until values.size / 3) healed += (values.getFloat(i * 3 + 1) - values.getFloat(i * 3)).coerceAtLeast(0f)
        return healed
    }

    private fun show(store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, target: Ref<EntityStore>, amount: Float) {
        val at = buffer.getComponent(target, TransformComponent.getComponentType())?.position ?: return
        val texts = store.getResource(EntityTexts.TYPE)
        for (player in store.externalData.world.playerRefs) {
            val ref = player.reference?.takeIf { it.isValid && it.store === store } ?: continue
            val viewer = buffer.getComponent(ref, EntityViewer.getComponentType()) ?: continue
            if (!viewer.visible.contains(target) || !viewer.sent.containsKey(target)) continue
            val look = PlayerLook.of(buffer, ref)
            val heal = look.heal
            if (!heal.enabled || amount < heal.smallest) continue
            val from = buffer.getComponent(ref, TransformComponent.getComponentType())?.position ?: continue
            if (from.distanceSquared(at) > heal.range.toDouble() * heal.range) continue
            texts.say(target, ref, TextStyle.of(look), CrityTextEvent.Kind.HEAL, null, amount, 0f, Label(text(amount, heal), EntityText.rgb(heal.color)), 0f)
        }
    }

    companion object {

        fun text(amount: Float, heal: HealLook): String = heal.text.replace("{amount}", floor(amount.toDouble()).toLong().coerceAtLeast(1).toString())
    }
}
