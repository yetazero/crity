package com.yetazero.crity.aim

import com.hypixel.hytale.component.ComponentAccessor
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.protocol.Direction
import com.hypixel.hytale.protocol.HorizontalSelector
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.protocol.RaycastSelector
import com.hypixel.hytale.protocol.StabSelector
import com.hypixel.hytale.server.core.asset.type.item.config.Item
import com.hypixel.hytale.server.core.asset.type.projectile.config.Projectile
import com.hypixel.hytale.server.core.entity.InteractionContext
import com.hypixel.hytale.server.core.entity.InteractionManager
import com.hypixel.hytale.server.core.inventory.InventoryComponent
import com.hypixel.hytale.server.core.modules.interaction.components.CarriedBlock
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChainingInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChargingInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.Collector
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.CollectorTag
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.StringTag
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.SelectInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.StatsConditionBaseInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.selector.SelectorType
import com.hypixel.hytale.server.core.modules.projectile.config.BallisticData
import com.hypixel.hytale.server.core.modules.projectile.config.BallisticDataProvider
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsConfig
import com.hypixel.hytale.server.core.modules.projectile.interaction.ProjectileInteraction
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import java.lang.reflect.Field
import java.util.concurrent.ConcurrentHashMap
import org.joml.Vector3d
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class Swing(val charge: Float, val selector: SelectorType, val runTime: Float) {
    val reach: Float?
        get() = when (val shape = selector.toPacket()) {
            is StabSelector -> shape.endDistance
            is HorizontalSelector -> shape.endDistance
            is RaycastSelector -> shape.distance.toFloat()
            else -> null
        }
}

class Shot(val charge: Float, val speed: Double, val body: Body, val spawn: Spawn, val blast: Blast? = null, val fuse: Float? = null,
           val source: BallisticData? = null, val aim: Aim = Aim()) {
    val fall: Double get() = body.gravity
}

class WeaponProfile private constructor(val swings: List<Swing>, val volleys: List<List<Shot>>, private val specialAttack: Special? = null) {
    val shots get() = volleys.flatten()
    val everyShot: List<Shot> get() = shots + special?.shots.orEmpty()
    val charged get() = (swings.map { it.charge } + shots.map { it.charge }).any { it > 0f }
    val ranged get() = volleys.isNotEmpty()

    fun volleyAt(heldSeconds: Float): List<Shot> =
        volleys.filter { it.first().charge <= heldSeconds }.maxByOrNull { it.first().charge } ?: volleys.minByOrNull { it.first().charge }.orEmpty()

    fun shotAt(heldSeconds: Float): Shot? = volleyAt(heldSeconds).firstOrNull()

    fun swingsAt(heldSeconds: Float): List<Swing> {
        val level = swings.map { it.charge }.filter { it <= heldSeconds }.maxOrNull() ?: swings.minOfOrNull { it.charge } ?: return emptyList()
        return swings.filter { it.charge == level }
    }

    val fullCharge get() = (shots.map { it.charge } + swings.map { it.charge }).maxOrNull() ?: 0f

    val special: WeaponProfile? get() = specialAttack?.profile

    fun now(player: Ref<EntityStore>, accessor: ComponentAccessor<EntityStore>): WeaponProfile =
        specialAttack?.takeIf { it.affordable(player, accessor) }?.profile ?: this

    private class Special(private val condition: StatsConditionBaseInteraction, val profile: WeaponProfile) {
        fun affordable(player: Ref<EntityStore>, accessor: ComponentAccessor<EntityStore>): Boolean = try {
            CAN_AFFORD.invoke(condition, player, accessor) as Boolean
        } catch (failure: ReflectiveOperationException) {
            false
        }
    }

    companion object {
        private const val SHORTEST_RUN = 0.05f
        private val SELECTOR = SelectInteraction::class.java.getDeclaredField("selector").apply { isAccessible = true }
        private val RAW_COSTS = StatsConditionBaseInteraction::class.java.getDeclaredField("rawCosts").apply { isAccessible = true }
        private val CAN_AFFORD = StatsConditionBaseInteraction::class.java.getDeclaredMethod("canAfford", Ref::class.java, ComponentAccessor::class.java)
            .apply { isAccessible = true }
        private val NEXT = StringTag.of("Next")
        private val FAILED = StringTag.of("Failed")
        private const val SIGNATURE = "Signature"
        private const val CARRIED = "carried:"
        private val EYE = Vector3d()
        private val AHEAD = Vector3d(0.0, 0.0, -1.0)
        private val known = ConcurrentHashMap<String, WeaponProfile>()
        private val NONE = WeaponProfile(emptyList(), emptyList())

        val read: Int get() = known.size

        fun forget() = known.clear()

        fun of(item: Item): WeaponProfile? = known.getOrPut(item.id) { read(item, item.interactions) }.takeIf { it !== NONE }

        fun carried(item: Item): WeaponProfile? = known.getOrPut(CARRIED + item.id) { read(item, item.carryInteractions) }.takeIf { it !== NONE }

        fun inHands(player: Ref<EntityStore>, accessor: ComponentAccessor<EntityStore>): WeaponProfile? {
            val carried = accessor.getComponent(player, CarriedBlock.getComponentType())?.carriedItemId?.let { Item.getAssetMap().getAsset(it) }
            val profile = carried?.let(::carried) ?: InventoryComponent.getItemInHand(accessor, player)?.item?.let(::of)
            return profile?.now(player, accessor)
        }

        private fun read(item: Item, interactions: Map<InteractionType, String>?): WeaponProfile = try {
            val primary = walk(item, interactions, InteractionType.Primary)
            val ranged = primary?.takeIf { it.attacks.fired.isNotEmpty() } ?: walk(item, interactions, InteractionType.Secondary)?.takeIf { it.attacks.fired.isNotEmpty() }
            val attacks = Attacks().also { found ->
                primary?.let { found.swings += it.attacks.swings }
                ranged?.let { found.fired += it.attacks.fired }
            }
            if (attacks.none) NONE
            else profile(attacks, ranged?.special?.let { (condition, special) -> Special(condition, profile(special, null)) })
        } catch (failure: Exception) {
            Watch.failed(Module.WEAPONS, failure, item.id)
            NONE
        }

        private fun walk(item: Item, interactions: Map<InteractionType, String>?, type: InteractionType): Reader? {
            val root = interactions?.get(type)?.let { RootInteraction.getAssetMap().getAsset(it) } ?: return null
            val context = InteractionContext.withoutEntity()
            context.setInteractionVarsGetter { item.interactionVars }
            return Reader().also { InteractionManager.walkChain(it, type, context, root) }
        }

        private fun profile(attacks: Attacks, special: Special?): WeaponProfile {
            val volleys = attacks.fired.groupBy { it.shot.charge to it.branch }.values
                .map { together -> together.map { it.shot }.distinctBy { it.source ?: it } }
                .distinctBy { it.first().charge }
                .map { volley -> volley.sortedBy { shot -> shot.spawn.launch(EYE, AHEAD).velocity.angle(AHEAD) } }
            return WeaponProfile(attacks.swings.distinctBy { it.selector }, volleys, special)
        }
    }

    private class Fired(val shot: Shot, val branch: Int)

    private class Attacks {
        val swings = ArrayList<Swing>()
        val fired = ArrayList<Fired>()
        val none get() = swings.isEmpty() && fired.isEmpty()

        fun add(other: Attacks) {
            swings += other.swings
            fired += other.fired
        }

        fun clear() {
            swings.clear()
            fired.clear()
        }
    }

    private class Step(val charge: Float, val branch: Int, val signature: Boolean, val interaction: Interaction?) {
        val attacks = Attacks()
        val signatureAttacks = Attacks()
    }

    private class Reader : Collector {
        val attacks = Attacks()
        var special: Pair<StatsConditionBaseInteraction, Attacks>? = null
        private val steps = ArrayDeque<Step>()
        private var charge: Float? = null
        private var signature = false
        private var otherBranch = false
        private var branches = 0

        override fun start() {
            attacks.clear()
            special = null
            steps.clear()
            charge = null
            signature = false
            otherBranch = false
            branches = 0
        }

        override fun collect(tag: CollectorTag, context: InteractionContext, interaction: Interaction): Boolean {
            if (tag is ChargingInteraction.ChargingTag) charge = tag.seconds.toFloat()
            signature = tag == NEXT && spendsSignature(steps.lastOrNull()?.interaction)
            otherBranch = tag == FAILED || tag is ChainingInteraction.ChainingTag
            return false
        }

        override fun into(context: InteractionContext, interaction: Interaction?) {
            val parent = steps.lastOrNull()
            val branch = if (otherBranch) ++branches else parent?.branch ?: 0
            val step = Step(charge ?: parent?.charge ?: 0f, branch, signature, interaction)
            charge = null
            signature = false
            otherBranch = false
            steps.addLast(step)
            when (interaction) {
                is SelectInteraction -> step.attacks.swings.add(Swing(step.charge, SELECTOR.get(interaction) as SelectorType, interaction.runTime.coerceAtLeast(SHORTEST_RUN)))
                is ProjectileInteraction -> interaction.config?.let { shot(step, it, interaction) }
                is BallisticDataProvider -> interaction.ballisticData?.let { shot(step, it, interaction) }
                else -> {}
            }
        }

        override fun outof() {
            val step = steps.removeLastOrNull() ?: return
            if (!step.signatureAttacks.none) {
                val condition = step.interaction as StatsConditionBaseInteraction
                if (step.attacks.none) step.attacks.add(step.signatureAttacks)
                else if (special == null) special = condition to step.signatureAttacks
            }
            val parent = steps.lastOrNull()
            when {
                parent == null -> attacks.add(step.attacks)
                step.signature -> parent.signatureAttacks.add(step.attacks)
                else -> parent.attacks.add(step.attacks)
            }
        }

        override fun finished() {}

        private fun spendsSignature(interaction: Interaction?): Boolean {
            if (interaction !is StatsConditionBaseInteraction) return false
            val costs = RAW_COSTS.get(interaction) as? Map<*, *> ?: return false
            return costs.keys.any { (it as? String)?.startsWith(SIGNATURE) == true }
        }

        private fun shot(step: Step, data: BallisticData, interaction: Interaction) {
            val aim = Aim(flag(interaction, "ignorePitch"), flag(interaction, "ignoreYaw"), field(interaction, "rotationOffset")?.get(interaction) as? Direction)
            val physics = (data as? ProjectileConfig)?.physicsConfig as? StandardPhysicsConfig
            val shot = when {
                physics != null -> Projectiles.standard(step.charge, data, physics, aim)
                data is Projectile -> Projectiles.legacy(step.charge, data, aim)
                else -> return
            }
            step.attacks.fired.add(Fired(shot, step.branch))
        }

        private fun flag(interaction: Interaction, name: String) = field(interaction, name)?.getBoolean(interaction) ?: false

        private fun field(interaction: Interaction, name: String): Field? =
            generateSequence<Class<*>>(interaction.javaClass) { it.superclass }.firstNotNullOfOrNull { type -> type.declaredFields.firstOrNull { it.name == name } }
                ?.apply { isAccessible = true }
    }
}
