package com.yetazero.crity.aim

import com.hypixel.hytale.math.shape.Box
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType
import com.hypixel.hytale.server.core.entity.ExplosionConfig
import com.hypixel.hytale.server.core.entity.InteractionContext
import com.hypixel.hytale.server.core.entity.InteractionManager
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ExplodeInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.Collector
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.CollectorTag
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.SelectInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.selector.AOECircleSelector
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.util.TargetUtil
import org.joml.Vector3d

class Blast(val radius: Float, private val walls: Walls?) {
    fun hits(world: World, at: Vector3d, position: Vector3d, box: Box): Boolean {
        if (at.distance(position) > radius) return false
        val stops = walls ?: return true
        val toward = Vector3d((box.min.x + box.max.x) / 2, (box.min.y + box.max.y) / 2, (box.min.z + box.max.z) / 2).sub(at)
        val length = toward.length()
        if (length == 0.0) return true
        return TargetUtil.getTargetBlock(world, { block, _ -> stops.stop(block) }, at.x, at.y, at.z, toward.x, toward.y, toward.z, length) == null
    }

    class Walls(private val breaksBlocks: Boolean) {
        fun stop(block: Int): Boolean {
            if (block == BlockType.EMPTY_ID || block == BlockType.UNKNOWN_ID) return false
            if (breaksBlocks) return true
            val type = BlockType.getAssetMap().getAsset(block) ?: return false
            return type.explosionReactionState != null || type.gathering?.isSoft != true
        }
    }
}

object Blasts {
    private val CONFIG = ExplodeInteraction::class.java.getDeclaredField("config").apply { isAccessible = true }
    private val DAMAGES_ENTITIES = ExplosionConfig::class.java.getDeclaredField("damageEntities").apply { isAccessible = true }
    private val DAMAGES_BLOCKS = ExplosionConfig::class.java.getDeclaredField("damageBlocks").apply { isAccessible = true }
    private val ENTITY_RADIUS = ExplosionConfig::class.java.getDeclaredField("entityDamageRadius").apply { isAccessible = true }
    private val SELECTOR = SelectInteraction::class.java.getDeclaredField("selector").apply { isAccessible = true }
    private val CIRCLE_RANGE = AOECircleSelector::class.java.getDeclaredField("range").apply { isAccessible = true }
    private val ENDINGS = listOf(InteractionType.ProjectileHit, InteractionType.ProjectileMiss, InteractionType.ProjectileSpawn)

    fun of(config: ProjectileConfig): Blast? = ENDINGS.mapNotNull { walk(config, it)?.blast }.maxByOrNull { it.radius }

    fun fuse(config: ProjectileConfig): Float? = walk(config, InteractionType.ProjectileSpawn)?.takeIf { it.blast != null }?.secondsBefore

    fun of(explosion: ExplosionConfig): Blast? {
        if (!DAMAGES_ENTITIES.getBoolean(explosion)) return null
        return Blast(ENTITY_RADIUS.getFloat(explosion), Blast.Walls(DAMAGES_BLOCKS.getBoolean(explosion))).takeIf { it.radius > 0f }
    }

    private fun of(interaction: Interaction?): Blast? = when (interaction) {
        is ExplodeInteraction -> (CONFIG.get(interaction) as? ExplosionConfig)?.let(::of)
        is SelectInteraction -> (SELECTOR.get(interaction) as? AOECircleSelector)?.let { Blast(CIRCLE_RANGE.getFloat(it), null) }?.takeIf { it.radius > 0f }
        else -> null
    }

    private fun walk(config: ProjectileConfig, type: InteractionType): Finder? {
        val root = config.interactions[type]?.let { RootInteraction.getAssetMap().getAsset(it) } ?: return null
        return Finder().also { InteractionManager.walkChain(it, type, InteractionContext.withoutEntity(), root) }
    }

    private class Finder : Collector {
        var blast: Blast? = null
        var secondsBefore = 0f

        override fun start() {
            blast = null
            secondsBefore = 0f
        }

        override fun into(context: InteractionContext, interaction: Interaction?) {
            val found = of(interaction)
            if (found != null && found.radius > (blast?.radius ?: 0f)) blast = found
            else if (blast == null && interaction != null) secondsBefore += interaction.runTime.coerceAtLeast(0f)
        }

        override fun collect(tag: CollectorTag, context: InteractionContext, interaction: Interaction): Boolean = false

        override fun outof() {}

        override fun finished() {}
    }
}
