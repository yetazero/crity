package com.yetazero.crity.servercheck

import com.hypixel.hytale.component.AddReason
import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.RemoveReason
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.math.shape.Box
import com.hypixel.hytale.math.util.ChunkUtil
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.protocol.BlockMaterial
import com.hypixel.hytale.server.core.HytaleServer
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType
import com.hypixel.hytale.server.core.asset.type.item.config.Item
import com.hypixel.hytale.server.core.asset.type.projectile.config.Projectile
import com.hypixel.hytale.server.core.command.system.CommandContext
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase
import com.hypixel.hytale.server.core.entity.UUIDComponent
import com.hypixel.hytale.server.core.entity.entities.ProjectileComponent
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction
import com.hypixel.hytale.server.core.modules.physics.util.PhysicsMath
import com.hypixel.hytale.server.core.modules.projectile.ProjectileModule
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsConfig
import com.hypixel.hytale.server.core.modules.time.TimeResource
import com.hypixel.hytale.server.core.plugin.JavaPlugin
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader
import com.hypixel.hytale.server.core.universe.world.chunk.section.ChunkSection
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.aim.Body
import com.yetazero.crity.aim.Flight
import com.yetazero.crity.aim.Shot
import com.yetazero.crity.aim.Surroundings
import com.yetazero.crity.aim.WeaponProfile
import org.joml.Vector3d
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class ServerCheckPlugin(init: JavaPluginInit) : JavaPlugin(init) {
    override fun setup() {
        getCodecRegistry(Interaction.CODEC).register(CheckSlotInteraction.ID, CheckSlotInteraction::class.java, CheckSlotInteraction.CODEC)
        Shooter.TYPE = entityStoreRegistry.registerComponent(Shooter::class.java) { Shooter() }
        entityStoreRegistry.registerSystem(ShotTrials())
        Aimer.TYPE = entityStoreRegistry.registerComponent(Aimer::class.java) { Aimer() }
        entityStoreRegistry.registerSystem(AimTrials())
        commandRegistry.registerCommand(TrialCommand("crityshots") { it.addComponent(Shooter.TYPE, Shooter()) })
        commandRegistry.registerCommand(TrialCommand("crityaim") { it.addComponent(Aimer.TYPE, Aimer()) })
        commandRegistry.registerCommand(GuardTrials())
        commandRegistry.registerCommand(LeakTrials())
        commandRegistry.registerCommand(WheelTrials())
    }
}

class Trial(val name: String, val shot: Shot, val eye: Vector3d, val direction: Vector3d) {
    var projectile: Ref<EntityStore>? = null
    val seen = ArrayList<Vector3d>()
    var movedTick = 0
    var rested = false
    var box: Box? = null
}

class Shooter : Component<EntityStore> {
    var trials: List<Trial>? = null
    var ticks = 0
    val tickSeconds = ArrayList<Double>()

    override fun clone(): Component<EntityStore> = this

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, Shooter>
    }
}

class ShotTrials : EntityTickingSystem<EntityStore>() {
    override fun getQuery(): Query<EntityStore> = Shooter.TYPE

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        val shooter = chunk.getComponent(index, Shooter.TYPE) ?: return
        val self = chunk.getReferenceTo(index)
        val world = store.externalData.world
        val trials = shooter.trials ?: return run { shooter.trials = trials(buffer.getComponent(self, TransformComponent.getComponentType())!!.position) }
        val tick = shooter.ticks++ - SETTLE_TICKS
        when {
            tick < 0 -> return
            tick == 0 -> trials.forEach { it.projectile = fire(buffer, self, it.shot, it.eye, it.direction) }
            tick <= WATCH_TICKS -> {
                shooter.tickSeconds.add(dt.toDouble())
                trials.forEach { watch(it, buffer, tick) }
            }
            tick == WATCH_TICKS + 1 -> trials.forEach { clear(it, buffer, tick) }
            else -> {
                report(trials, world, Surroundings(world, buffer, self), shooter.tickSeconds)
                buffer.removeEntity(self, RemoveReason.REMOVE)
            }
        }
    }

    private fun watch(trial: Trial, buffer: CommandBuffer<EntityStore>, tick: Int) {
        val projectile = trial.projectile?.takeIf { it.isValid } ?: return
        val at = buffer.getComponent(projectile, TransformComponent.getComponentType())?.position ?: return
        if (trial.box == null) trial.box = buffer.getComponent(projectile, BoundingBox.getComponentType())?.boundingBox?.clone()
        if (trial.seen.lastOrNull()?.equals(at) == true) return
        trial.seen.add(Vector3d(at))
        trial.movedTick = tick
    }

    private fun clear(trial: Trial, buffer: CommandBuffer<EntityStore>, tick: Int) {
        val projectile = trial.projectile?.takeIf { it.isValid } ?: return
        trial.rested = tick - trial.movedTick >= REST_TICKS
        buffer.removeEntity(projectile, RemoveReason.REMOVE)
    }

    private fun trials(origin: Vector3d): List<Trial> {
        val shots = Item.getAssetMap().assetMap.values.filter { it.weapon != null }.sortedBy { it.id }
            .flatMap { item -> WeaponProfile.of(item)?.everyShot.orEmpty().map { item.id to it } }
            .distinctBy { (_, shot) -> shot.source }
        return shots.flatMapIndexed { lane, (name, shot) ->
            val eye = Vector3d(origin).add(0.0, 0.0, (lane - shots.size / 2) * LANE_WIDTH)
            val kind = shot.source?.javaClass?.simpleName
            listOf(Trial("$name $kind", shot, eye, FLAT), Trial("$name $kind lobbed", shot, Vector3d(eye), LOBBED))
        }
    }

    private fun body(trial: Trial): Body {
        val box = trial.box ?: return trial.shot.body
        val physics = (trial.shot.source as? ProjectileConfig)?.physicsConfig as? StandardPhysicsConfig ?: return trial.shot.body
        val given = trial.shot.body.box
        if (box.min.distance(given.min) < SAME_SIZE && box.max.distance(given.max) < SAME_SIZE) return trial.shot.body
        return Body.standard(physics, box)
    }

    private fun report(trials: List<Trial>, world: World, around: Surroundings, tickSeconds: List<Double>) {
        var worst = 0.0
        for (trial in trials) {
            val shot = trial.shot
            val seconds = { tick: Int -> if (shot.source is Projectile) tickSeconds.getOrElse(tick) { 1.0 / world.tps } else 1.0 / world.tps }
            val body = body(trial)
            val predicted = Flight.fly(body, shot.spawn.launch(trial.eye, trial.direction), world.tps, REACH, shot.fuse, around, seconds)
            val points = predicted.points
            val path = trial.seen.take(points.size - 1).maxOfOrNull { seen -> points.minOf { it.distance(seen) } } ?: Double.MAX_VALUE
            val rested = trial.rested
            val landing = predicted.landing?.at
            val end = if (rested && landing != null && predicted.landing?.struck == null) trial.seen.last().distance(landing) else 0.0
            worst = maxOf(worst, path, end)
            val real = trial.seen.lastOrNull()?.let { String.format(Locale.ROOT, "%.2f %.2f %.2f%s", it.x, it.y, it.z, if (rested) " resting" else "") } ?: "none"
            val expected = landing?.let { String.format(Locale.ROOT, "lands %.2f %.2f %.2f", it.x, it.y, it.z) } ?: "flies on"
            val sized = if (body === shot.body) "" else " (flown with the size it was given at launch)"
            LOG.atInfo().log(String.format(Locale.ROOT, "Crity shot %s%s: %d positions, farthest from the flight %.4f, real end %s, Crity %s after %d ticks, end apart %.4f",
                trial.name, sized, trial.seen.size, path, real, expected, points.size - 1, end))
        }
        LOG.atInfo().log(if (worst < CLOSE_ENOUGH) "SHOTS_OK ${trials.size}" else String.format(Locale.ROOT, "SHOTS_FAIL worst %.4f over %d shots", worst, trials.size))
    }

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
        val FLAT: Vector3d = Flight.direction(Vector3d(1.0, 0.0, 0.0), Math.toRadians(12.0))
        val LOBBED: Vector3d = Flight.direction(Vector3d(-1.0, 0.0, 0.0), Math.toRadians(70.0))
        const val SETTLE_TICKS = 5
        const val WATCH_TICKS = 200
        const val REST_TICKS = 20
        const val REACH = 1000.0
        const val LANE_WIDTH = 2.5
        const val CLOSE_ENOUGH = 0.01
        const val SAME_SIZE = 1e-6
    }
}
