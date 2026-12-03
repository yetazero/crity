package com.yetazero.crity.aim

import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.math.shape.Box
import com.hypixel.hytale.server.core.entity.UUIDComponent
import com.hypixel.hytale.server.core.universe.world.World
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import org.joml.Vector3d
import java.util.UUID
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

class Surroundings(val world: World, val buffer: CommandBuffer<EntityStore>, val shooter: Ref<EntityStore>) {
    val shooterId: UUID? by lazy { buffer.getComponent(shooter, UUIDComponent.getComponentType())?.uuid }
}

class Landing(val at: Vector3d, val struck: Ref<EntityStore>?)

class Flight(val points: List<Vector3d>, val halfSize: Vector3d, val landing: Landing?) {
    fun entersBox(box: Box): Int {
        for (i in 1 until points.size) if (segmentHits(points[i - 1], points[i], box)) return i
        return -1
    }

    fun heightAt(origin: Vector3d, distance: Double): Double? {
        for (i in 1 until points.size) {
            val before = hypot(points[i - 1].x - origin.x, points[i - 1].z - origin.z)
            val after = hypot(points[i].x - origin.x, points[i].z - origin.z)
            if (after >= distance && after > before) {
                val part = (distance - before) / (after - before)
                return points[i - 1].y + (points[i].y - points[i - 1].y) * part
            }
        }
        return null
    }

    private fun segmentHits(from: Vector3d, to: Vector3d, box: Box): Boolean {
        var enter = 0.0
        var leave = 1.0
        for (axis in 0..2) {
            val origin = from.get(axis)
            val step = to.get(axis) - origin
            val low = box.min.get(axis) - halfSize.get(axis)
            val high = box.max.get(axis) + halfSize.get(axis)
            if (abs(step) < 1e-9) {
                if (origin < low || origin > high) return false
            } else {
                var near = (low - origin) / step
                var far = (high - origin) / step
                if (near > far) near = far.also { far = near }
                enter = maxOf(enter, near)
                leave = minOf(leave, far)
                if (enter > leave) return false
            }
        }
        return true
    }

    companion object {
        const val MOST_TICKS = 240

        fun of(shot: Shot, eye: Vector3d, direction: Vector3d, tps: Int, until: Double, around: Surroundings? = null): Flight =
            fly(shot.body, shot.spawn.launch(eye, direction), tps, until, shot.fuse, around)

        fun fly(body: Body, launch: Launch, tps: Int, until: Double, fuse: Float? = null, around: Surroundings? = null,
                tickSeconds: (Int) -> Double = { 1.0 / tps }): Flight {
            val motion = around?.let { body.inWorld(launch, it) } ?: OpenAir(body, launch)
            val fuseTicks = fuse?.let { (it * tps).roundToInt() }
            val points = arrayListOf(Vector3d(motion.position))
            var landing: Landing? = null
            while (landing == null && points.size < MOST_TICKS && travelled(points) < until) {
                landing = motion.step(tickSeconds(points.size - 1)) ?: Landing(Vector3d(motion.position), null).takeIf { motion.position == points.last() }
                points.add(Vector3d(motion.position))
                if (landing == null && fuseTicks != null && points.size > fuseTicks) landing = Landing(Vector3d(motion.position), null)
            }
            return Flight(points, Vector3d(body.box.width() / 2, body.box.height() / 2, body.box.depth() / 2), landing)
        }

        fun range(shot: Shot, tps: Int, height: Double = EYE_HEIGHT): Double {
            val start = Vector3d(0.0, height, 0.0)
            val east = Vector3d(1.0, 0.0, 0.0)
            return (0..RANGE_STEPS).maxOf { step ->
                val flight = of(shot, start, direction(east, Math.toRadians(step * 60.0 / RANGE_STEPS)), tps, RANGE_LIMIT)
                flight.points.lastOrNull { it.y >= 0.0 }?.x ?: 0.0
            }
        }

        fun direction(horizontal: Vector3d, elevation: Double): Vector3d =
            Vector3d(horizontal.x * cos(elevation), sin(elevation), horizontal.z * cos(elevation))

        fun elevation(direction: Vector3d): Double = asin((direction.y / direction.length()).coerceIn(-1.0, 1.0))

        private fun travelled(points: List<Vector3d>): Double {
            val first = points.first()
            val last = points.last()
            return if (last.y < first.y - FALL_LIMIT) Double.MAX_VALUE else hypot(last.x - first.x, last.z - first.z)
        }

        private const val FALL_LIMIT = 64.0
        private const val EYE_HEIGHT = 1.6
        private const val RANGE_STEPS = 24
        private const val RANGE_LIMIT = 512.0
    }
}
