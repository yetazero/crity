package com.yetazero.crity.aim

import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.ComponentAccessor
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.math.shape.Box
import com.hypixel.hytale.protocol.InteractionState
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.server.core.entity.InteractionManager
import com.hypixel.hytale.server.core.meta.MetaKey
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems.EntityViewer
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChargingInteraction
import com.hypixel.hytale.server.core.modules.interaction.interaction.operation.Operation
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.hypixel.hytale.server.core.util.TargetUtil
import org.joml.Vector3d
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class AimStatus { NO_TARGET, IN_REACH, OUT_OF_REACH, ON_TARGET, ADJUST, TOO_FAR }

data class AimView(
    val status: AimStatus,
    val elevation: Double = 0.0,
    val heading: Double = 0.0,
    val vertical: List<Pair<Double, Double>> = emptyList(),
    val horizontal: List<Pair<Double, Double>> = emptyList(),
    val steadyElevation: Double? = null,
    val steadyHeading: Double? = null
) {
    fun aimedAlong(look: Vector3d) = copy(elevation = Math.toDegrees(Flight.elevation(look)), heading = Aiming.heading(look))
}

class ShotPath(val points: List<Vector3d>, val landing: Vector3d?, val onTarget: Boolean)

data class AimZones(val vertical: List<Pair<Double, Double>>, val horizontal: List<Pair<Double, Double>>, val aimedAt: Double?)

class Candidate(val ref: Ref<EntityStore>, val box: Box, val bearing: Double, val across: Double)

object Aiming {
    private const val SIDE_DEGREES = 90.0
    private const val SCAN_LOW = -70.0
    private const val SCAN_HIGH = 85.0
    private const val SCAN_STEP = 2.5
    private const val BISECTIONS = 10
    private const val EDGE_INSET = 0.05
    private const val ZONE_REACH = 20.0
    private const val SWING_LOOKUP = 12f
    private const val MOST_CANDIDATES = 24
    private const val PREVIOUS_BONUS = 0.6

    @Suppress("UNCHECKED_CAST")
    private val CHARGE_START = ChargingInteraction::class.java.getDeclaredField("CHARGE_START_NANOS").apply { isAccessible = true }.get(null) as MetaKey<Long>

    fun heldSeconds(manager: InteractionManager, before: Float?, stepSeconds: Float): Float? {
        for (chain in manager.chains.values) {
            if (chain.type != InteractionType.Primary || chain.serverState != InteractionState.NotFinished) continue
            val started = chain.getInteraction(chain.operationIndex)?.metaStore?.getIfPresentMetaObject(CHARGE_START)
            if (started != null && started > 0) return ((System.nanoTime() - started) / 1e9).toFloat()
            if (innermost(chain.rootInteraction?.getOperation(chain.operationIndex)) is ChargingInteraction) return (before ?: 0f) + stepSeconds
        }
        return null
    }

    private fun innermost(operation: Operation?): Operation? {
        var current = operation
        while (current?.innerOperation != null && current.innerOperation !== current) current = current.innerOperation
        return current
    }

    fun alive(buffer: ComponentAccessor<EntityStore>, target: Ref<EntityStore>): Boolean =
        (buffer.getComponent(target, EntityStatMap.getComponentType())?.get(DefaultEntityStatTypes.getHealth())?.get() ?: 0f) > 0f

    fun box(buffer: ComponentAccessor<EntityStore>, target: Ref<EntityStore>): Box? {
        val at = buffer.getComponent(target, TransformComponent.getComponentType())?.position ?: return null
        val bounds = buffer.getComponent(target, BoundingBox.getComponentType())?.boundingBox ?: return null
        return Box(Vector3d(bounds.min).add(at), Vector3d(bounds.max).add(at))
    }

    fun melee(buffer: CommandBuffer<EntityStore>, self: Ref<EntityStore>, swings: List<Swing>): AimView {
        val target = TargetUtil.getTargetEntity(self, SWING_LOOKUP, buffer)?.takeIf { alive(buffer, it) } ?: return AimView(AimStatus.NO_TARGET)
        val reached = swings.isNotEmpty() && swings.all { swing -> Swings.hits(swing, buffer, self) { it == target } != null }
        return AimView(if (reached) AimStatus.IN_REACH else AimStatus.OUT_OF_REACH)
    }

    fun ranged(buffer: CommandBuffer<EntityStore>, world: World, self: Ref<EntityStore>, volley: List<Shot>, eye: Vector3d, look: Vector3d,
               range: Double, previous: Ref<EntityStore>?): Pair<AimView, Ref<EntityStore>?> {
        val shot = volley.first()
        val elevation = Math.toDegrees(Flight.elevation(look))
        val heading = heading(look)
        val candidates = candidates(buffer, self, eye, look, range)
        if (candidates.isEmpty()) return AimView(AimStatus.NO_TARGET, elevation, heading) to null
        val around = Surroundings(world, buffer, self)
        val struck = volley.firstNotNullOfOrNull { fired ->
            Flight.of(fired, eye, look, world.tps, range, around).landing?.let { candidates.firstOrNull { candidate -> reaches(around, fired, it, candidate.ref, candidate.box) } }
        }
        val guide = candidates.minBy { if (it.ref == previous) it.bearing * PREVIOUS_BONUS else it.bearing }
        val zones = zones(shot, eye, look, guide.box, guide.ref, around, world.tps)
        val headings = zones.horizontal.map { (low, high) -> heading + low to heading + high }
        val status = when {
            struck != null -> AimStatus.ON_TARGET
            zones.vertical.isEmpty() -> AimStatus.TOO_FAR
            else -> AimStatus.ADJUST
        }
        val steadyElevation = zones.vertical.minByOrNull { (low, high) -> abs((low + high) / 2 - elevation) }?.let { (low, high) -> (low + high) / 2 }
        val steadyHeading = headings.firstOrNull()?.let { (low, high) -> (low + high) / 2 }
        return AimView(status, elevation, heading, zones.vertical, headings, steadyElevation, steadyHeading) to (struck?.ref ?: guide.ref)
    }

    fun zones(shot: Shot, eye: Vector3d, look: Vector3d, box: Box, target: Ref<EntityStore>?, around: Surroundings?, tps: Int): AimZones {
        val facing = Vector3d(look.x, 0.0, look.z).let { if (it.lengthSquared() < 1e-9) Vector3d(0.0, 0.0, 1.0) else it.normalize() }
        val right = Vector3d(-facing.z, 0.0, facing.x)
        val centre = centre(box)
        val toward = Vector3d(centre.x - eye.x, 0.0, centre.z - eye.z)
        val across = toward.length()
        val turn = Math.toDegrees(atan2(toward.dot(right), toward.dot(facing)))
        val until = across + box.width() + 2
        fun heading(degrees: Double) = Vector3d(facing).mul(cos(Math.toRadians(degrees))).add(Vector3d(right).mul(sin(Math.toRadians(degrees))))
        fun lands(turnDegrees: Double, elevation: Double): Boolean {
            val flight = Flight.of(shot, eye, Flight.direction(heading(turnDegrees), Math.toRadians(elevation)), tps, until, around)
            if (around == null || target == null) return flight.entersBox(box) >= 0
            return flight.landing?.let { reaches(around, shot, it, target, box) } == true
        }
        val heights = listOf(centre.y, box.min.y + EDGE_INSET, box.max.y - EDGE_INSET)
        val vertical = merged(solutions(shot, eye, heading(turn), across, heights, tps, until)
            .filter { lands(turn, it) }
            .map { zone(it) { elevation -> lands(turn, elevation) } })
        val current = Math.toDegrees(Flight.elevation(look))
        val aimed = if (vertical.any { (low, high) -> current in low..high }) current
            else vertical.minByOrNull { (low, high) -> abs((low + high) / 2 - current) }?.let { (low, high) -> (low + high) / 2 }
        val horizontal = aimed?.let { elevation -> listOf(zone(turn) { lands(it, elevation) }) }.orEmpty()
        return AimZones(vertical, horizontal, aimed)
    }

    private fun merged(zones: List<Pair<Double, Double>>): List<Pair<Double, Double>> {
        val joined = ArrayList<Pair<Double, Double>>()
        for (zone in zones.sortedBy { it.first }) {
            val last = joined.lastOrNull()
            if (last != null && zone.first <= last.second) joined[joined.size - 1] = last.first to maxOf(last.second, zone.second)
            else joined.add(zone)
        }
        return joined
    }

    private fun zone(centre: Double, lands: (Double) -> Boolean): Pair<Double, Double> {
        fun edge(direction: Int): Double {
            val far = centre + direction * ZONE_REACH
            if (lands(far)) return far
            var inside = centre
            var outside = far
            repeat(BISECTIONS) {
                val middle = (inside + outside) / 2
                if (lands(middle)) inside = middle else outside = middle
            }
            return inside
        }
        return edge(-1) to edge(1)
    }

    private fun reaches(around: Surroundings, shot: Shot, landing: Landing, target: Ref<EntityStore>, box: Box): Boolean {
        if (landing.struck == target) return true
        val blast = shot.blast ?: return false
        val position = around.buffer.getComponent(target, TransformComponent.getComponentType())?.position ?: return false
        return blast.hits(around.world, landing.at, position, box)
    }

    fun path(buffer: CommandBuffer<EntityStore>, world: World, self: Ref<EntityStore>, shot: Shot, eye: Vector3d, look: Vector3d, range: Double): ShotPath {
        val around = Surroundings(world, buffer, self)
        val flight = Flight.of(shot, eye, look, world.tps, range, around)
        val landing = flight.landing ?: return ShotPath(flight.points, null, false)
        val struck = landing.struck?.takeIf { it.isValid && alive(buffer, it) } != null
        val blasted = shot.blast != null && candidates(buffer, self, eye, look, range).any { reaches(around, shot, landing, it.ref, it.box) }
        return ShotPath(flight.points, landing.at, struck || blasted)
    }

    fun describe(buffer: CommandBuffer<EntityStore>, world: World, self: Ref<EntityStore>, profile: WeaponProfile, held: Float?, range: Double): String {
        val look = TargetUtil.getLook(self, buffer)
        val volley = profile.volleyAt(held ?: profile.fullCharge)
        val shot = volley.firstOrNull() ?: return "no shot"
        val found = candidates(buffer, self, look.position, look.direction, range)
        val (view, target) = ranged(buffer, world, self, volley, look.position, look.direction, range, null)
        val path = path(buffer, world, self, shot, look.position, look.direction, range)
        val start = path.points.first()
        val described = found.take(5).joinToString { String.format(Locale.ROOT, "%s %.1fm %.0f°", it.ref.index, it.across, it.bearing) }
        val landing = path.landing?.let { String.format(Locale.ROOT, "%.2f %.2f %.2f after %d ticks", it.x, it.y, it.z, path.points.size - 1) } ?: "nowhere in range"
        fun zones(list: List<Pair<Double, Double>>) = list.joinToString { (low, high) -> String.format(Locale.ROOT, "%.1f..%.1f", low, high) }
        return String.format(Locale.ROOT,
            "held %s, %d shots, shot speed %.1f gravity %.1f%s%s, eye %.2f %.2f %.2f, leaves at %.2f %.2f %.2f, lands %s%s, %d targets [%s], status %s, elevation %.1f, heading %.1f, up/down zones %s, heading zones %s, target %s",
            held?.let { String.format(Locale.ROOT, "%.2fs", it) } ?: "none", volley.size, shot.speed, shot.fall,
            shot.blast?.let { String.format(Locale.ROOT, " blast %.1f", it.radius) }.orEmpty(), shot.fuse?.let { String.format(Locale.ROOT, " fuse %.2fs", it) }.orEmpty(),
            look.position.x, look.position.y, look.position.z, start.x, start.y, start.z, landing, if (path.onTarget) " on target" else "",
            found.size, described, view.status, view.elevation, view.heading, zones(view.vertical), zones(view.horizontal), target?.index)
    }

    fun solutions(shot: Shot, eye: Vector3d, horizontal: Vector3d, across: Double, heights: List<Double>, tps: Int, until: Double): List<Double> {
        fun heightAt(degrees: Double): Double? = Flight.of(shot, eye, Flight.direction(horizontal, Math.toRadians(degrees)), tps, until).heightAt(eye, across)
        val angles = generateSequence(SCAN_LOW) { it + SCAN_STEP }.takeWhile { it <= SCAN_HIGH }.toList()
        val swept = angles.map(::heightAt)
        val found = ArrayList<Double>()
        for (height in heights) {
            for (i in 1 until angles.size) {
                val before = swept[i - 1]?.minus(height) ?: continue
                val after = swept[i]?.minus(height) ?: continue
                if ((before <= 0) == (after <= 0)) continue
                val rising = before <= 0
                var below = angles[i - 1]
                var above = angles[i]
                repeat(BISECTIONS) {
                    val middle = (below + above) / 2
                    val result = heightAt(middle)?.minus(height) ?: return@repeat
                    if ((result < 0) == rising) below = middle else above = middle
                }
                found.add((below + above) / 2)
            }
        }
        return found
    }

    private fun candidates(buffer: ComponentAccessor<EntityStore>, self: Ref<EntityStore>, eye: Vector3d, look: Vector3d, range: Double): List<Candidate> {
        val seen = buffer.getComponent(self, EntityViewer.getComponentType())?.visible ?: return emptyList()
        return seen.asSequence()
            .filter { it != self && it.isValid && alive(buffer, it) }
            .mapNotNull { ref -> box(buffer, ref)?.let { box -> Candidate(ref, box, abs(signedBearing(eye, look, box)), hypot(centre(box).x - eye.x, centre(box).z - eye.z)) } }
            .filter { it.bearing <= SIDE_DEGREES && it.across <= range }
            .sortedBy { it.bearing }
            .take(MOST_CANDIDATES)
            .toList()
    }

    fun heading(look: Vector3d): Double = Math.toDegrees(atan2(look.x, -look.z)).mod(360.0)

    private fun signedBearing(eye: Vector3d, look: Vector3d, box: Box): Double {
        val centre = centre(box)
        val toTarget = atan2(centre.x - eye.x, centre.z - eye.z)
        val facing = atan2(look.x, look.z)
        return Math.toDegrees(Math.IEEEremainder(toTarget - facing, 2 * Math.PI))
    }

    private fun centre(box: Box) = Vector3d((box.min.x + box.max.x) / 2, (box.min.y + box.max.y) / 2, (box.min.z + box.max.z) / 2)
}
