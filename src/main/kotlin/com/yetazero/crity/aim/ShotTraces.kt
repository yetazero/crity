package com.yetazero.crity.aim

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.SystemGroup
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.EntityEventSystem
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.logger.HytaleLogger
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule
import com.hypixel.hytale.server.core.modules.physics.util.PhysicsMath
import com.hypixel.hytale.server.core.modules.projectile.event.ProjectileLaunchEvent
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.hypixel.hytale.server.core.util.TargetUtil
import org.joml.Vector3d
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.hypot
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class TracedShot(val number: Int, val player: String, val shooter: Ref<EntityStore>, var shot: Shot, val eye: Vector3d, val look: Vector3d,
                 val projectile: Ref<EntityStore>) {
    var start: Vector3d? = null
    var rotation: Rotation3f? = null
    var flight: Flight? = null
}

object ShotTraces {
    private val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
    private const val KEPT = 64
    private val traced: MutableSet<UUID> = ConcurrentHashMap.newKeySet()
    private val shots = ArrayDeque<TracedShot>()
    private var count = 0

    fun toggle(player: UUID): Boolean = if (traced.remove(player)) false else traced.add(player)

    fun forget(player: UUID) {
        traced.remove(player)
    }

    fun traces(player: UUID) = player in traced

    val kept: Int
        @Synchronized get() = shots.size + traced.size

    @Synchronized
    fun launched(player: String, shooter: Ref<EntityStore>, shot: Shot, eye: Vector3d, look: Vector3d, projectile: Ref<EntityStore>): TracedShot {
        val traced = TracedShot(++count, player, shooter, shot, eye, look, projectile)
        shots.addLast(traced)
        if (shots.size > KEPT) shots.removeFirst()
        return traced
    }

    @Synchronized
    fun waiting(shooter: Ref<EntityStore>): List<TracedShot> = shots.filter { it.shooter == shooter && it.start != null && it.flight == null }

    @Synchronized
    fun of(projectile: Ref<EntityStore>): TracedShot? = shots.lastOrNull { it.projectile == projectile }

    fun fly(traced: TracedShot, around: Surroundings, tps: Int) {
        val start = traced.start ?: return
        val rotation = traced.rotation ?: return
        val heading = PhysicsMath.vectorFromAngles(rotation.yaw(), rotation.pitch(), Vector3d())
        val real = Launch(Vector3d(start), Vector3d(heading).mul(traced.shot.speed), rotation.pitch())
        val flight = Flight.fly(traced.shot.body, real, tps, RANGE, traced.shot.fuse, around)
        traced.flight = flight
        val aimed = traced.shot.spawn.launch(traced.eye, traced.look)
        LOG.atInfo().log(String.format(Locale.ROOT,
            "Crity trace %s shot %d: real start %s up %.2f heading %.2f; Crity eye %s, start %s up %.2f heading %.2f; apart %.3f blocks %.2f° up %.2f° heading; real launch lands %s%s",
            traced.player, traced.number, text(start), Math.toDegrees(Flight.elevation(heading)), Aiming.heading(heading),
            text(traced.eye), text(aimed.start), Math.toDegrees(Flight.elevation(aimed.velocity)), Aiming.heading(aimed.velocity),
            start.distance(aimed.start), Math.toDegrees(Flight.elevation(heading)) - Math.toDegrees(Flight.elevation(aimed.velocity)),
            Math.IEEEremainder(Aiming.heading(heading) - Aiming.heading(aimed.velocity), 360.0),
            flight.landing?.at?.let(::text) ?: "nowhere", flight.landing?.struck?.let { " on ${it.index}" }.orEmpty()))
    }

    fun hit(traced: TracedShot, target: Ref<EntityStore>, at: Vector3d?, buffer: CommandBuffer<EntityStore>) {
        val box = Aiming.box(buffer, target)
        val path = traced.flight?.points
        val start = traced.start
        val off = if (at != null && path != null && start != null) {
            val height = traced.flight?.heightAt(start, hypot(at.x - start.x, at.z - start.z))
            String.format(Locale.ROOT, ", %.3f blocks from Crity's path, %s above it", path.zipWithNext().minOf { (from, to) -> distance(at, from, to) },
                height?.let { String.format(Locale.ROOT, "%.3f", at.y - it) } ?: "?")
        } else ""
        LOG.atInfo().log(String.format(Locale.ROOT, "Crity trace %s shot %d hit %d at %s, its box %s%s, Crity said %s",
            traced.player, traced.number, target.index, at?.let(::text) ?: "?", box?.let { "${text(it.min)}..${text(it.max)}" } ?: "?", off,
            if (traced.flight?.landing?.struck == target) "a hit" else "a miss"))
    }

    private fun distance(point: Vector3d, from: Vector3d, to: Vector3d): Double {
        val along = Vector3d(to).sub(from)
        val length = along.lengthSquared()
        val part = if (length == 0.0) 0.0 else (Vector3d(point).sub(from).dot(along) / length).coerceIn(0.0, 1.0)
        return Vector3d(from).fma(part, along).distance(point)
    }

    private fun text(at: Vector3d) = String.format(Locale.ROOT, "%.2f %.2f %.2f", at.x, at.y, at.z)

    private const val RANGE = 128.0
}

class TraceLaunches : EntityEventSystem<EntityStore, ProjectileLaunchEvent>(ProjectileLaunchEvent::class.java) {
    override fun getQuery(): Query<EntityStore> = PlayerRef.getComponentType()

    override fun handle(index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, event: ProjectileLaunchEvent) {
        Watch.guard(Module.TRACES) {
            val player = chunk.getComponent(index, PlayerRef.getComponentType()) ?: return
            if (!ShotTraces.traces(player.uuid)) return
            val ref = chunk.getReferenceTo(index)
            val profile = WeaponProfile.inHands(ref, buffer) ?: return
            val volley = profile.volleyAt(buffer.getComponent(ref, AimState.TYPE)?.heldSeconds ?: profile.fullCharge).ifEmpty { return }
            val look = TargetUtil.getLook(ref, buffer)
            val traced = ShotTraces.launched(player.username, ref, volley.first(), Vector3d(look.position), Vector3d(look.direction), event.projectileRef)
            buffer.run { placed ->
                val transform = placed.getComponent(traced.projectile, TransformComponent.getComponentType()) ?: return@run
                val rotation = Rotation3f(transform.rotation)
                val heading = PhysicsMath.vectorFromAngles(rotation.yaw(), rotation.pitch(), Vector3d())
                traced.rotation = rotation
                traced.start = Vector3d(transform.position)
                traced.shot = volley.minBy { it.spawn.launch(traced.eye, traced.look).velocity.angle(heading) }
            }
        }
    }
}

class TraceFlights : EntityTickingSystem<EntityStore>() {
    override fun getQuery(): Query<EntityStore> = PlayerRef.getComponentType()

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.TRACES) {
            val player = chunk.getComponent(index, PlayerRef.getComponentType()) ?: return
            if (!ShotTraces.traces(player.uuid)) return
            val ref = chunk.getReferenceTo(index)
            val world = store.externalData.world
            for (traced in ShotTraces.waiting(ref)) ShotTraces.fly(traced, Surroundings(world, buffer, ref), world.tps)
        }
    }
}

class TraceHits : DamageEventSystem() {
    override fun getGroup(): SystemGroup<EntityStore> = DamageModule.get().inspectDamageGroup

    override fun getQuery(): Query<EntityStore> = TransformComponent.getComponentType()

    override fun handle(index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, damage: Damage) {
        Watch.guard(Module.TRACES) {
            val projectile = (damage.source as? Damage.ProjectileSource)?.projectile ?: return
            val traced = ShotTraces.of(projectile) ?: return
            val at = damage.getIfPresentMetaObject(Damage.HIT_LOCATION)?.let { Vector3d(it.x, it.y, it.z) }
            ShotTraces.hit(traced, chunk.getReferenceTo(index), at, buffer)
        }
    }
}
