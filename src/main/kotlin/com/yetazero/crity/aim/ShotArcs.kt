package com.yetazero.crity.aim

import com.hypixel.hytale.math.matrix.Matrix4dUtil
import com.hypixel.hytale.protocol.DebugFlags
import com.hypixel.hytale.protocol.DebugShape
import com.hypixel.hytale.protocol.packets.player.ClearDebugShapes
import com.hypixel.hytale.protocol.packets.player.DisplayDebug
import com.hypixel.hytale.server.core.universe.PlayerRef
import org.joml.Matrix4d
import org.joml.Quaterniond
import org.joml.Vector3d
import org.joml.Vector3f
import kotlin.math.ceil

object ShotArcs {
    private const val WIDTH_PER_BLOCK = 0.0035
    private const val NEAREST = 2.0
    private const val PIECE_PER_BLOCK = 0.15
    private const val SHORTEST_PIECE = 0.75
    private const val MOST_PIECES = 60
    private const val BISECTIONS = 20
    private const val MARK_PER_BLOCK = 0.006
    private const val SMALLEST_MARK = 0.05
    private const val LINE_OPACITY = 0.35f
    private const val MISS_COLOR = "#ffffff"
    private const val MOVED = 0.01
    const val LASTS_SECONDS = 4f
    const val REDRAW_SECONDS = 2f
    private val UP = Vector3d(0.0, 1.0, 0.0)

    fun changed(shown: List<ShotPath>?, next: List<ShotPath>): Boolean =
        shown == null || shown.size != next.size || shown.indices.any { changed(shown[it], next[it]) }

    private fun changed(shown: ShotPath, next: ShotPath): Boolean {
        if (shown.onTarget != next.onTarget || shown.points.size != next.points.size) return true
        if ((shown.landing == null) != (next.landing == null)) return true
        if (shown.landing != null && shown.landing.distance(next.landing) > MOVED) return true
        return shown.points.indices.any { shown.points[it].distance(next.points[it]) > MOVED }
    }

    fun draw(player: PlayerRef, eye: Vector3d, paths: List<ShotPath>, blast: Float?, hitColor: String) {
        player.packetHandler.write(ClearDebugShapes())
        for (path in paths) draw(player, eye, path, blast, hitColor)
    }

    private fun draw(player: PlayerRef, eye: Vector3d, path: ShotPath, blast: Float?, hitColor: String) {
        val color = if (path.onTarget) hitColor else MISS_COLOR
        for ((from, to) in pieces(eye, path.points)) piece(eye, from, to, color)?.let(player.packetHandler::write)
        val landing = path.landing ?: return
        val mark = maxOf(SMALLEST_MARK, landing.distance(eye) * MARK_PER_BLOCK)
        player.packetHandler.write(sphere(landing, mark, color, 0.8f, DebugFlags.NoWireframe))
        if (blast != null) player.packetHandler.write(sphere(landing, blast.toDouble(), color, 0.5f, DebugFlags.NoSolid))
    }

    fun clear(player: PlayerRef) {
        player.packetHandler.write(ClearDebugShapes())
    }

    private fun pieces(eye: Vector3d, points: List<Vector3d>): List<Pair<Vector3d, Vector3d>> {
        val pieces = ArrayList<Pair<Vector3d, Vector3d>>()
        for ((from, to) in visible(eye, points).zipWithNext()) {
            val parts = ceil(from.distance(to) / maxOf(SHORTEST_PIECE, from.distance(eye) * PIECE_PER_BLOCK)).toInt().coerceAtLeast(1)
            for (part in 0 until parts) {
                if (pieces.size == MOST_PIECES) return pieces
                pieces.add(Vector3d(from).lerp(to, part.toDouble() / parts) to Vector3d(from).lerp(to, (part + 1.0) / parts))
            }
        }
        return pieces
    }

    private fun visible(eye: Vector3d, points: List<Vector3d>): List<Vector3d> {
        val first = points.indexOfFirst { it.distance(eye) >= NEAREST }
        if (first <= 0) return if (first == 0) points else emptyList()
        val from = points[first - 1]
        val to = points[first]
        var inside = 0.0
        var outside = 1.0
        repeat(BISECTIONS) {
            val middle = (inside + outside) / 2
            if (Vector3d(from).lerp(to, middle).distance(eye) < NEAREST) inside = middle else outside = middle
        }
        return listOf(Vector3d(from).lerp(to, outside)) + points.subList(first, points.size)
    }

    private fun piece(eye: Vector3d, from: Vector3d, to: Vector3d, color: String): DisplayDebug? {
        val along = Vector3d(to).sub(from)
        val length = along.length()
        if (length < 1e-4) return null
        val middle = Vector3d(from).add(to).mul(0.5)
        val width = middle.distance(eye) * WIDTH_PER_BLOCK
        val turn = Quaterniond().rotationTo(UP, along.div(length))
        val matrix = Matrix4dUtil.asFloatData(Matrix4d().translation(middle).rotate(turn).scale(width, length, width))
        return DisplayDebug(DebugShape.Cylinder, matrix, tint(color), LASTS_SECONDS, DebugFlags.NoWireframe, null, LINE_OPACITY, null)
    }

    private fun sphere(at: Vector3d, radius: Double, color: String, opacity: Float, flags: Byte): DisplayDebug {
        val matrix = Matrix4dUtil.asFloatData(Matrix4d().translation(at.x, at.y, at.z).scale(radius * 2))
        return DisplayDebug(DebugShape.Sphere, matrix, tint(color), LASTS_SECONDS, flags, null, opacity, null)
    }

    private fun tint(color: String): Vector3f {
        val rgb = color.removePrefix("#").toInt(16)
        return Vector3f((rgb shr 16 and 255) / 255f, (rgb shr 8 and 255) / 255f, (rgb and 255) / 255f)
    }
}
