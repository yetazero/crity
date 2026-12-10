package com.yetazero.crity.damage

import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.server.core.asset.type.item.config.Item
import com.hypixel.hytale.server.core.entity.InteractionContext
import com.hypixel.hytale.server.core.entity.InteractionManager
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChargingInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.Collector
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.CollectorTag
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.StringTag
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.DamageEntityInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.combat.DamageCalculator
import com.hypixel.hytale.server.core.modules.projectile.interaction.ProjectileInteraction
import java.util.concurrent.ConcurrentHashMap

data class AttackGroup(val type: InteractionType, val charged: Boolean)

object HitRatio {
    private const val STRONG = 1.15f
    private val FALLBACKS = setOf("Failed", "Blocked")
    private val known = ConcurrentHashMap<String, Map<AttackGroup, HitLadder>>()

    fun of(amount: Float, initialAmount: Float, item: Item?, type: InteractionType?): Float {
        val ladder = item?.let { pick(ladders(it), type, initialAmount) }
        if (ladder != null) return ladder.ratio(initialAmount)
        return if (amount >= initialAmount.coerceAtLeast(1f) * STRONG) 0.9f else 0.5f
    }

    fun ladders(item: Item): Map<AttackGroup, HitLadder> = known.getOrPut(item.id) { read(item) }

    fun forget() = known.clear()

    private fun pick(ladders: Map<AttackGroup, HitLadder>, type: InteractionType?, amount: Float): HitLadder? {
        val own = ladders.filterKeys { it.type == type }.ifEmpty { ladders }.entries.sortedBy { it.key.charged }.map { it.value }
        return own.firstOrNull { it.holds(amount) } ?: own.minByOrNull { it.distance(amount) }
    }

    private fun read(item: Item): Map<AttackGroup, HitLadder> {
        val hits = Hits(item)
        for ((type, id) in item.interactions.orEmpty()) {
            val root = RootInteraction.getAssetMap().getAsset(id) ?: continue
            hits.walk(type, root)
        }
        hits.walkProjectileHits()
        return hits.found.mapValues { HitLadder(it.value) }.filterValues { !it.empty }
    }

    private class Hits(private val item: Item) : Collector {
        val found = LinkedHashMap<AttackGroup, MutableList<ClosedFloatingPointRange<Float>>>()
        private val walked = HashSet<String>()
        private val projectileHits = ArrayDeque<RootInteraction>()
        private val charged = ArrayDeque<Boolean>()
        private val range = FloatArray(2)
        private var type = InteractionType.Primary
        private var leadsInto: Boolean? = null

        fun walk(type: InteractionType, root: RootInteraction) {
            if (!walked.add(root.id)) return
            this.type = type
            val context = InteractionContext.withoutEntity()
            context.setInteractionVarsGetter { item.interactionVars }
            InteractionManager.walkChain(this, type, context, root)
        }

        fun walkProjectileHits() {
            while (projectileHits.isNotEmpty()) walk(InteractionType.ProjectileHit, projectileHits.removeFirst())
        }

        override fun start() {
            charged.clear()
            leadsInto = null
        }

        override fun collect(tag: CollectorTag, context: InteractionContext, interaction: Interaction): Boolean {
            leadsInto = when {
                tag is ChargingInteraction.ChargingTag -> tag.seconds > 0.0
                tag is StringTag && tag.tag in FALLBACKS -> false
                else -> null
            }
            return false
        }

        override fun into(context: InteractionContext, interaction: Interaction?) {
            val now = leadsInto ?: charged.lastOrNull() ?: false
            leadsInto = null
            charged.addLast(now)
            when (interaction) {
                is DamageEntityInteraction -> {
                    val group = found.getOrPut(AttackGroup(type, now)) { ArrayList() }
                    add(group, interaction.damageCalculator, interaction.runTime)
                    interaction.angledDamage?.forEach { add(group, it.damageCalculator, interaction.runTime) }
                    interaction.targetedDamage.values.forEach { add(group, it.damageCalculator, interaction.runTime) }
                }
                is ProjectileInteraction -> {
                    val hit = interaction.config?.interactions?.get(InteractionType.ProjectileHit)?.let { RootInteraction.getAssetMap().getAsset(it) }
                    if (hit != null) projectileHits.addLast(hit)
                }
            }
        }

        override fun outof() {
            charged.removeLastOrNull()
        }

        override fun finished() {}

        private fun add(group: MutableList<ClosedFloatingPointRange<Float>>, calculator: DamageCalculator?, runTime: Float) {
            val causes = calculator?.baseDamage?.values?.filter { it > 0f } ?: return
            val total = causes.sum()
            if (total <= 0f) return
            calculator.computeDamageRange(runTime.toDouble(), range)
            for (cause in causes) group += range[0] * cause / total..range[1] * cause / total
        }
    }
}
