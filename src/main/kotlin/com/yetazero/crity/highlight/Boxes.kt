package com.yetazero.crity.highlight

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.dependency.Dependency
import com.hypixel.hytale.component.dependency.Order
import com.hypixel.hytale.component.dependency.SystemDependency
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.math.matrix.Matrix4dUtil
import com.hypixel.hytale.math.shape.Box
import com.hypixel.hytale.protocol.DebugFlags
import com.hypixel.hytale.protocol.DebugShape
import com.hypixel.hytale.protocol.packets.player.DisplayDebug
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems.EntityViewer
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.aim.Aims
import com.yetazero.crity.settings.BoxesOn
import com.yetazero.crity.settings.HighlightLook
import com.yetazero.crity.settings.HighlightStyle
import com.yetazero.crity.settings.PlayerLook
import org.joml.Matrix4d
import org.joml.Vector3d
import org.joml.Vector3dc
import org.joml.Vector3f
import java.util.PriorityQueue
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class Boxes : EntityTickingSystem<EntityStore>() {
    private val query = Query.and(PlayerRef.getComponentType(), EntityViewer.getComponentType(), TransformComponent.getComponentType())
    private val dependencies = setOf<Dependency<EntityStore>>(SystemDependency(Order.AFTER, Aims::class.java))

    override fun getQuery(): Query<EntityStore> = query

    override fun getDependencies(): Set<Dependency<EntityStore>> = dependencies

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.BOXES) {
            val self = chunk.getReferenceTo(index)
            val look = PlayerLook.of(buffer, self).highlight
            if (!look.enabled || look.style != HighlightStyle.BOUNDS) return
            val player = chunk.getComponent(index, PlayerRef.getComponentType()) ?: return
            val viewer = chunk.getComponent(index, EntityViewer.getComponentType()) ?: return
            val origin = chunk.getComponent(index, TransformComponent.getComponentType())?.position ?: return
            val nearest = Nearest<Ref<EntityStore>>(look.mostBoxes, look.boxRange)
            if (look.boxesOn == BoxesOn.TARGET) {
                val marked = chunk.getComponent(index, Highlighted.TYPE)?.target?.takeIf { it.isValid && it.store === store && viewer.sent.containsKey(it) }
                marked?.let { nearest.offer(it, 0.0) }
            } else for (target in viewer.visible) {
                if (target == self || !target.isValid || target.store !== store || !viewer.sent.containsKey(target)) continue
                if (buffer.getComponent(target, BoundingBox.getComponentType())?.boundingBox?.hasVolume() != true) continue
                val at = buffer.getComponent(target, TransformComponent.getComponentType())?.position ?: continue
                nearest.offer(target, origin.distanceSquared(at))
            }
            if (look.ownBox && look.boxesOn == BoxesOn.NEARBY) nearest.offer(self, 0.0)
            for (target in nearest.values()) {
                val bounds = buffer.getComponent(target, BoundingBox.getComponentType())?.boundingBox ?: continue
                val at = buffer.getComponent(target, TransformComponent.getComponentType())?.position ?: continue
                shapes(origin, at, bounds, look, dt).forEach(player.packetHandler::write)
            }
        }
    }

    private fun shapes(viewer: Vector3dc, at: Vector3dc, bounds: Box, look: HighlightLook, dt: Float): List<DisplayDebug> {
        val low = Vector3d(at.x() + bounds.min.x, at.y() + bounds.min.y, at.z() + bounds.min.z)
        val high = Vector3d(at.x() + bounds.max.x, at.y() + bounds.max.y, at.z() + bounds.max.z)
        val size = Vector3d(high).sub(low)
        if (!low.isFinite || !high.isFinite || size.x <= 0 || size.y <= 0 || size.z <= 0) return emptyList()
        val centre = Vector3d(low).add(high).mul(0.5)
        val bar = maxOf(THINNEST, centre.distance(viewer.x(), viewer.y(), viewer.z()) * BAR_PER_BLOCK)
        val rgb = look.color.removePrefix("#").toInt(16)
        val color = Vector3f((rgb shr 16 and 255) / 255f, (rgb shr 8 and 255) / 255f, (rgb and 255) / 255f)
        val lifetime = if (dt.isFinite() && dt > 0f) (dt * 1.05f).coerceIn(0.016f, 0.1f) else 0.05f
        fun cube(middle: Vector3d, scale: Vector3d, opacity: Float) = DisplayDebug(DebugShape.Cube,
            Matrix4dUtil.asFloatData(Matrix4d().translation(middle.x, middle.y, middle.z).scale(scale.x, scale.y, scale.z)),
            color, lifetime, DebugFlags.NoWireframe, null, opacity, null)
        val edges = ArrayList<DisplayDebug>()
        for (a in listOf(low, high)) for (b in listOf(low, high)) {
            edges.add(cube(Vector3d(centre.x, a.y, b.z), Vector3d(size.x + bar, bar, bar), look.brightness))
            edges.add(cube(Vector3d(a.x, centre.y, b.z), Vector3d(bar, size.y + bar, bar), look.brightness))
            edges.add(cube(Vector3d(a.x, b.y, centre.z), Vector3d(bar, bar, size.z + bar), look.brightness))
        }
        if (look.boxFill) edges.add(cube(centre, size, look.brightness * FILL))
        return edges
    }

    private companion object {
        const val THINNEST = 0.03
        const val BAR_PER_BLOCK = 0.004
        const val FILL = 0.35f
    }
}

class Nearest<T>(private val limit: Int, range: Int) {
    private data class Entry<T>(val value: T, val distanceSquared: Double)
    private val rangeSquared = range.toDouble() * range
    private val kept = PriorityQueue<Entry<T>>(compareByDescending { it.distanceSquared })

    fun offer(value: T, distanceSquared: Double) {
        if (!distanceSquared.isFinite() || distanceSquared < 0 || distanceSquared > rangeSquared || limit <= 0) return
        if (kept.size < limit) kept.add(Entry(value, distanceSquared))
        else if (distanceSquared < kept.peek().distanceSquared) {
            kept.poll()
            kept.add(Entry(value, distanceSquared))
        }
    }

    fun values(): List<T> = kept.sortedBy { it.distanceSquared }.map { it.value }
}
