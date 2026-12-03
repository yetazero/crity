package com.yetazero.crity.servercheck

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
import com.hypixel.hytale.math.vector.Rotation3f
import com.hypixel.hytale.server.core.asset.type.item.config.Item
import com.hypixel.hytale.server.core.entity.Frozen
import com.hypixel.hytale.server.core.modules.entity.component.Invulnerable
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig
import com.hypixel.hytale.server.npc.NPCPlugin
import com.yetazero.crity.aim.Aiming
import com.yetazero.crity.aim.Flight
import com.yetazero.crity.aim.Shot
import com.yetazero.crity.aim.Surroundings
import com.yetazero.crity.aim.WeaponProfile
import org.joml.Vector3d
import java.lang.reflect.Field
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class AimLane(val name: String, val shot: Shot, val eye: Vector3d, val target: Ref<EntityStore>, val look: Vector3d) {
    val tries = ArrayList<AimTry>()
    var box: Box? = null
    var zones = ""
}

class AimTry(val turn: Double, val elevation: Double, val direction: Vector3d, val expected: Boolean, from: Vector3d) {
    var projectile: Ref<EntityStore>? = null
    var before = Vector3d(from)
    var last = Vector3d(from)
}

class Aimer : Component<EntityStore> {
    var lanes: List<AimLane>? = null
    var placing = false
    var ticks = 0

    override fun clone(): Component<EntityStore> = this

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, Aimer>
    }
}

class AimTrials : EntityTickingSystem<EntityStore>() {
    override fun getQuery(): Query<EntityStore> = Aimer.TYPE

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        val aimer = chunk.getComponent(index, Aimer.TYPE) ?: return
        val self = chunk.getReferenceTo(index)
        val world = store.externalData.world
        val lanes = aimer.lanes
        if (lanes == null) {
            if (aimer.placing) return
            aimer.placing = true
            val origin = Vector3d(buffer.getComponent(self, TransformComponent.getComponentType())!!.position)
            world.execute { aimer.lanes = place(store, origin) }
            return
        }
        val tick = aimer.ticks++
        when {
            tick == SETTLE_TICKS -> lanes.forEach { aim(it, buffer, Surroundings(world, buffer, self), world.tps) }
            tick == FIRE_TICK -> lanes.forEach { lane -> lane.tries.forEach { it.projectile = fire(buffer, self, lane.shot, lane.eye, it.direction) } }
            tick < SETTLE_TICKS + WATCH_TICKS -> lanes.forEach { lane -> lane.tries.forEach { watch(it, buffer) } }
            else -> {
                report(lanes, buffer)
                lanes.forEach { lane -> if (lane.target.isValid) buffer.removeEntity(lane.target, RemoveReason.REMOVE) }
                buffer.removeEntity(self, RemoveReason.REMOVE)
            }
        }
    }

    private fun place(store: Store<EntityStore>, origin: Vector3d): List<AimLane> {
        val shots = Item.getAssetMap().assetMap.values.filter { it.weapon != null }.sortedBy { it.id }
            .flatMap { item -> WeaponProfile.of(item)?.everyShot.orEmpty().map { item.id to it } }
            .distinctBy { (_, shot) -> shot.source }
            .filter { (_, shot) -> shot.blast == null && !randomSize(shot) }
        return shots.mapIndexedNotNull { lane, (name, shot) ->
            val eye = Vector3d(origin).add(0.0, 0.0, (lane - shots.size / 2) * LANE_WIDTH)
            val distance = (Flight.range(shot, TPS) * REACHED).coerceIn(NEAREST, DISTANCE)
            val feet = Vector3d(eye).add(distance, -EYE_HEIGHT, SIDE)
            val target = NPCPlugin.get().spawnNPC(store, TARGET_ROLE, null, feet, Rotation3f())?.first() ?: return@mapIndexedNotNull null
            store.putComponent(target, Frozen.getComponentType(), Frozen.get())
            store.putComponent(target, Invulnerable.getComponentType(), Invulnerable.INSTANCE)
            AimLane(name, shot, eye, target, Vector3d(cos(Math.toRadians(LOOK_ASIDE)), 0.0, -sin(Math.toRadians(LOOK_ASIDE))))
        }
    }

    private fun aim(lane: AimLane, buffer: CommandBuffer<EntityStore>, around: Surroundings, tps: Int) {
        val box = Aiming.box(buffer, lane.target) ?: return
        lane.box = box
        val zones = Aiming.zones(lane.shot, lane.eye, lane.look, box, lane.target, around, tps)
        lane.zones = "up/down " + zones.vertical.joinToString { (low, high) -> String.format(Locale.ROOT, "%.2f..%.2f", low, high) } +
            ", turn " + zones.horizontal.joinToString { (low, high) -> String.format(Locale.ROOT, "%.2f..%.2f", low, high) }
        val facing = Vector3d(lane.look.x, 0.0, lane.look.z).normalize()
        val right = Vector3d(-facing.z, 0.0, facing.x)
        val toward = Vector3d((box.min.x + box.max.x) / 2 - lane.eye.x, 0.0, (box.min.z + box.max.z) / 2 - lane.eye.z)
        val turn = Math.toDegrees(atan2(toward.dot(right), toward.dot(facing)))
        fun inside(zones: List<Pair<Double, Double>>, value: Double) = zones.any { (low, high) -> value in low..high }
        fun shoot(turnDegrees: Double, elevation: Double, expected: Boolean) {
            val heading = Vector3d(facing).mul(cos(Math.toRadians(turnDegrees))).add(Vector3d(right).mul(sin(Math.toRadians(turnDegrees))))
            val direction = Flight.direction(heading, Math.toRadians(elevation))
            lane.tries.add(AimTry(turnDegrees, elevation, direction, expected, lane.eye))
        }
        val margin = maxOf(MARGIN, Math.toDegrees(atan2(MARGIN_BLOCKS, toward.length())))
        for ((low, high) in zones.vertical) {
            shoot(turn, (low + high) / 2, true)
            if (!inside(zones.vertical, high + margin)) shoot(turn, high + margin, false)
            if (!inside(zones.vertical, low - margin)) shoot(turn, low - margin, false)
        }
        if (zones.vertical.isEmpty()) for (elevation in SWEEP) shoot(turn, elevation.toDouble(), false)
        val elevation = zones.aimedAt ?: return
        for ((low, high) in zones.horizontal) {
            shoot((low + high) / 2, elevation, true)
            shoot(high + margin, elevation, false)
            shoot(low - margin, elevation, false)
        }
    }

    private fun randomSize(shot: Shot) = (shot.source as? ProjectileConfig)?.let { USES_MODEL_SCALE.getBoolean(it) } == true

    private fun watch(trial: AimTry, buffer: CommandBuffer<EntityStore>) {
        val projectile = trial.projectile?.takeIf { it.isValid } ?: return
        val at = buffer.getComponent(projectile, TransformComponent.getComponentType())?.position ?: return
        if (at == trial.last) return
        trial.before = trial.last
        trial.last = Vector3d(at)
    }

    private fun report(lanes: List<AimLane>, buffer: CommandBuffer<EntityStore>) {
        var wrong = 0
        var empty = 0
        for (lane in lanes) {
            val box = lane.box
            if (box == null) empty++
            val moved = box != null && Aiming.box(buffer, lane.target)?.let { it.min.distance(box.min) > STILL } != false
            if (moved) wrong++
            val results = lane.tries.map { trial ->
                val landed = box != null && reached(trial, grown(box, lane.shot.body.box), reach(lane.shot))
                if (landed != trial.expected) wrong++
                String.format(Locale.ROOT, "%s%.2f/%.2f %s", if (landed == trial.expected) "" else "WRONG ", trial.turn, trial.elevation,
                    if (landed) "hit" else "miss")
            }
            LOG.atInfo().log("Crity aim %s: %s%s; %s", lane.name, lane.zones, if (moved) ", TARGET MOVED" else "", results.joinToString())
        }
        LOG.atInfo().log(if (wrong == 0 && empty == 0) "AIM_OK ${lanes.size}" else "AIM_FAIL $wrong wrong, $empty without a target over ${lanes.size} weapons")
    }

    private fun reached(trial: AimTry, box: Box, reach: Double): Boolean {
        val step = Vector3d(trial.last).sub(trial.before)
        return (0..SAMPLES).any { distance(Vector3d(trial.last).fma(it.toDouble() / SAMPLES, step), box) < reach + CONTACT }
    }

    private fun reach(shot: Shot) = (shot.source as? ProjectileConfig)?.hitSphere?.radius ?: 0.0

    private fun grown(box: Box, by: Box) = Box(Vector3d(box.min).add(-by.width() / 2, -by.height() / 2, -by.depth() / 2),
        Vector3d(box.max).add(by.width() / 2, by.height() / 2, by.depth() / 2))

    private fun distance(point: Vector3d, box: Box): Double {
        val x = point.x - point.x.coerceIn(box.min.x, box.max.x)
        val y = point.y - point.y.coerceIn(box.min.y, box.max.y)
        val z = point.z - point.z.coerceIn(box.min.z, box.max.z)
        return sqrt(x * x + y * y + z * z)
    }

    private companion object {
        val LOG: HytaleLogger = HytaleLogger.forEnclosingClass()
        const val TARGET_ROLE = "Sheep"
        const val SETTLE_TICKS = 10
        const val FIRE_TICK = SETTLE_TICKS + 3
        const val WATCH_TICKS = Flight.MOST_TICKS + 20
        const val LANE_WIDTH = 4.0
        const val DISTANCE = 20.0
        const val NEAREST = 4.0
        const val REACHED = 0.6
        const val TPS = 30
        const val SIDE = 2.0
        const val LOOK_ASIDE = 8.0
        const val EYE_HEIGHT = 1.6
        const val MARGIN = 1.0
        const val MARGIN_BLOCKS = 0.3
        const val CONTACT = 0.03
        const val SAMPLES = 20
        const val STILL = 0.05
        val SWEEP = -60..85 step 5
        val USES_MODEL_SCALE: Field = ProjectileConfig::class.java.getDeclaredField("useModelScale").apply { isAccessible = true }
    }
}
