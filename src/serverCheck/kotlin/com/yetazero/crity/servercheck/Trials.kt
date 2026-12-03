package com.yetazero.crity.servercheck

import com.hypixel.hytale.component.AddReason
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Holder
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.math.util.ChunkUtil
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.protocol.BlockMaterial
import com.hypixel.hytale.server.core.HytaleServer
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType
import com.hypixel.hytale.server.core.asset.type.projectile.config.Projectile
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.hypixel.hytale.server.core.entity.UUIDComponent
import com.hypixel.hytale.server.core.entity.entities.ProjectileComponent
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.modules.physics.util.PhysicsMath
import com.hypixel.hytale.server.core.modules.projectile.ProjectileModule
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig
import com.hypixel.hytale.server.core.modules.time.TimeResource
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader
import com.hypixel.hytale.server.core.universe.world.chunk.section.ChunkSection
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.aim.Shot
import org.joml.Vector3d
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class TrialCommand(name: String, private val trial: (Holder<EntityStore>) -> Unit) : CommandBase(name, "server.crity.commands.crity") {
    override fun executeSync(context: CommandContext) {
        val world = Universe.get().defaultWorld ?: return
        val sections = (CHUNKS_WEST..CHUNKS_EAST).flatMap { cx -> (CHUNKS_NORTH..CHUNKS_SOUTH).flatMap { cz -> (0 until SECTIONS).map { sy -> world.chunkStore.getChunkSectionReferenceAsync(cx, sy, cz) } } }
        val chunks = (CHUNKS_WEST..CHUNKS_EAST).flatMap { cx -> (CHUNKS_NORTH..CHUNKS_SOUTH).map { cz -> world.chunkStore.getChunkReferenceAsync(ChunkUtil.indexChunk(cx, cz)) } }
        CompletableFuture.allOf(*(sections + chunks).toTypedArray()).thenRun {
            val held = sections.mapNotNull { it.join() }
            HytaleServer.get().taskScheduler.scheduleAtFixedRate({ world.execute { held.forEach(::keepTicking) } }, 0, 100, TimeUnit.MILLISECONDS)
            world.execute {
                held.forEach(::keepTicking)
                val ground = ground(world, 0, 0)
                val holder = EntityStore.REGISTRY.newHolder()
                holder.addComponent(TransformComponent.getComponentType(), TransformComponent(Vector3d(0.5, ground + EYE, 0.5), Rotation3f()))
                holder.addComponent(UUIDComponent.getComponentType(), UUIDComponent.randomUUID())
                trial(holder)
                world.entityStore.store.addEntity(holder, AddReason.SPAWN)
                LOG.atInfo().log("Crity trial %s from 0.5 %.1f 0.5", name, ground + EYE)
            }
        }
    }

    private fun keepTicking(ref: Ref<ChunkStore>) {
        if (!ref.isValid) return
        val section = ref.store.getComponent(ref, ChunkSection.getComponentType()) ?: return
        section.addKeepLoaded()
        section.resetActiveTimer()
        section.resetKeepAlive()
        ref.store.tryRemoveComponent(ref, ChunkStore.REGISTRY.nonTickingComponentType)
    }

    private fun ground(world: World, x: Int, z: Int): Int {
        val reader = SectionReader(world.chunkStore)
        for (y in TOP downTo 1) {
            if (!reader.hasStorageInMemory(x, y, z)) continue
            if (BlockType.getAssetMap().getAsset(reader.getBlock(x, y, z))?.material == BlockMaterial.Solid) return y + 1
        }
        return SEA
    }

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
        const val CHUNKS_WEST = -6
        const val CHUNKS_EAST = 6
        const val CHUNKS_NORTH = -9
        const val CHUNKS_SOUTH = 8
        const val SECTIONS = 10
        const val TOP = 319
        const val SEA = 100
        const val EYE = 30.0
    }
}

fun fire(buffer: CommandBuffer<EntityStore>, self: Ref<EntityStore>, shot: Shot, eye: Vector3d, direction: Vector3d): Ref<EntityStore>? {
    val rotation = shot.aim.rotation(direction)
    return when (val source = shot.source) {
        is ProjectileConfig -> ProjectileModule.get().spawnProjectile(null, buffer, source, Vector3d(eye), PhysicsMath.vectorFromAngles(rotation.yaw(), rotation.pitch(), Vector3d()))
        is Projectile -> {
            val holder = ProjectileComponent.assembleDefaultProjectile(buffer.getResource(TimeResource.getResourceType()), source.id, Vector3d(eye), rotation)
            val component = holder.getComponent(ProjectileComponent.getComponentType())!!
            component.initialize()
            component.shoot(holder, buffer.getComponent(self, UUIDComponent.getComponentType())!!.uuid, eye.x, eye.y, eye.z, rotation.yaw(), rotation.pitch())
            buffer.addEntity(holder, AddReason.SPAWN)
        }
        else -> null
    }
}

