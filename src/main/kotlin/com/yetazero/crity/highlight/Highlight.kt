package com.yetazero.crity.highlight

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Resource
import com.hypixel.hytale.component.ResourceType
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.SystemGroup
import com.hypixel.hytale.component.dependency.Dependency
import com.hypixel.hytale.component.dependency.Order
import com.hypixel.hytale.component.dependency.SystemDependency
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.component.system.tick.TickingSystem
import com.hypixel.hytale.protocol.Color
import com.hypixel.hytale.protocol.ComponentUpdate
import com.hypixel.hytale.protocol.EffectOp
import com.hypixel.hytale.protocol.EntityEffectUpdate
import com.hypixel.hytale.protocol.EntityEffectsUpdate
import com.hypixel.hytale.protocol.EntityUpdate
import com.hypixel.hytale.protocol.UpdateType
import com.hypixel.hytale.protocol.packets.assets.UpdateModelvfxs
import com.hypixel.hytale.protocol.packets.entities.EntityUpdates
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect
import com.hypixel.hytale.server.core.asset.type.modelvfx.config.ModelVFX
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems.EntityViewer
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.api.CrityEvent
import com.yetazero.crity.api.CrityHighlightEvent
import com.yetazero.crity.settings.HighlightLook
import com.yetazero.crity.settings.HighlightStyle
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.document
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch
import org.bson.BsonDocument
import com.yetazero.crity.settings.Crity

class Highlighted : Component<EntityStore> {
    var target: Ref<EntityStore>? = null
    var leftMs = 0L
    var tint: BsonDocument? = null
    var glowing = false

    override fun clone(): Component<EntityStore> = Highlighted().also {
        it.target = target
        it.leftMs = leftMs
        it.tint = tint
        it.glowing = glowing
    }

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, Highlighted>
    }
}

class GlowEffects : Resource<EntityStore> {
    private val glowing = HashSet<Pair<Ref<EntityStore>, Ref<EntityStore>>>()
    private val renewed = HashSet<Pair<Ref<EntityStore>, Ref<EntityStore>>>()
    private val returning = HashSet<Pair<Ref<EntityStore>, Ref<EntityStore>>>()
    private val dimmed = HashSet<Pair<Ref<EntityStore>, Ref<EntityStore>>>()

    val kept: Int
        @Synchronized get() = glowing.size + returning.size

    @Synchronized
    fun light(viewer: Ref<EntityStore>, target: Ref<EntityStore>) {
        val pair = viewer to target
        glowing.add(pair)
        renewed.add(pair)
        dimmed.remove(pair)
    }

    @Synchronized
    fun dim(viewer: Ref<EntityStore>, target: Ref<EntityStore>) {
        val pair = viewer to target
        if (glowing.remove(pair)) dimmed.add(pair)
        renewed.remove(pair)
        returning.remove(pair)
    }

    @Synchronized
    fun noteEngineChanges(store: Store<EntityStore>) {
        glowing.removeIf { (viewer, target) -> !viewer.isValid || !target.isValid }
        for (pair in glowing) {
            val viewer = viewerOf(store, pair) ?: continue
            val queued = viewer.updates[pair.second]?.toUpdatesArray().orEmpty()
            if (queued.any { it is EntityEffectsUpdate }) renewed.add(pair)
        }
    }

    @Synchronized
    fun send(store: Store<EntityStore>) {
        for (pair in returning) {
            if (pair in glowing && pair !in renewed) write(store, pair, listOfNotNull(change(EffectOp.Add)))
        }
        returning.clear()
        for (pair in renewed) {
            if (pair !in glowing) continue
            write(store, pair, listOfNotNull(change(EffectOp.Remove)))
            returning.add(pair)
        }
        for (pair in dimmed) write(store, pair, listOfNotNull(change(EffectOp.Remove)))
        renewed.clear()
        dimmed.clear()
    }

    private fun write(store: Store<EntityStore>, pair: Pair<Ref<EntityStore>, Ref<EntityStore>>, changes: List<EntityEffectUpdate>) {
        val viewer = viewerOf(store, pair) ?: return
        val networkId = viewer.sent.getInt(pair.second)
        if (changes.isEmpty()) return
        val update = EntityUpdate(networkId, null, arrayOf<ComponentUpdate>(EntityEffectsUpdate(changes.toTypedArray())))
        viewer.packetReceiver.writeNoCache(EntityUpdates(null, arrayOf(update)))
    }

    private fun viewerOf(store: Store<EntityStore>, pair: Pair<Ref<EntityStore>, Ref<EntityStore>>): EntityViewer? {
        val (viewerRef, target) = pair
        if (!viewerRef.isValid || !target.isValid) return null
        val viewer = store.getComponent(viewerRef, EntityViewer.getComponentType()) ?: return null
        return viewer.takeIf { it.visible.contains(target) && it.sent.containsKey(target) }
    }

    override fun clone(): Resource<EntityStore> = GlowEffects()

    companion object {
        const val ASSET = "CrityTargetHighlight"
        lateinit var TYPE: ResourceType<EntityStore, GlowEffects>

        private fun change(op: EffectOp): EntityEffectUpdate? =
            EntityEffect.getAssetMap().getIndex(ASSET).takeIf { it >= 0 }?.let { EntityEffectUpdate(op, it, 0f, true, false, null) }

        fun tinted(look: HighlightLook): UpdateModelvfxs? {
            val map = ModelVFX.getAssetMap()
            val index = map.getIndex(ASSET).takeIf { it >= 0 } ?: return null
            val rgb = look.color.removePrefix("#").toInt(16)
            fun dimmed(shift: Int) = (((rgb shr shift) and 255) * look.brightness).toInt().toByte()
            val vfx = map.getAsset(index)!!.toPacket().clone().also {
                it.highlightColor = Color(dimmed(16), dimmed(8), dimmed(0))
                it.highlightThickness = look.thickness * Crity.tuning.glowThicknessScale
                it.postColor = Color((rgb shr 16).toByte(), (rgb shr 8).toByte(), rgb.toByte())
                it.postColorOpacity = Crity.tuning.glowPostColor * look.brightness
                it.opacity = 1f
            }
            return UpdateModelvfxs(UpdateType.AddOrUpdate, mapOf(index to vfx))
        }
    }
}

class NoteGlowRenewals : TickingSystem<EntityStore>() {
    private val dependencies = setOf<Dependency<EntityStore>>(SystemDependency(Order.AFTER, EntityTrackerSystems.EffectControllerSystem::class.java))

    override fun getGroup(): SystemGroup<EntityStore> = EntityTrackerSystems.QUEUE_UPDATE_GROUP

    override fun getDependencies(): Set<Dependency<EntityStore>> = dependencies

    override fun tick(dt: Float, index: Int, store: Store<EntityStore>) {
        Watch.guard(Module.HIGHLIGHT) {
            store.getResource(GlowEffects.TYPE).noteEngineChanges(store)
        }
    }
}

class SendGlowEffects : TickingSystem<EntityStore>() {
    private val dependencies = setOf<Dependency<EntityStore>>(SystemDependency(Order.AFTER, EntityTrackerSystems.SendPackets::class.java))

    override fun getGroup(): SystemGroup<EntityStore> = EntityStore.SEND_PACKET_GROUP

    override fun getDependencies(): Set<Dependency<EntityStore>> = dependencies

    override fun tick(dt: Float, index: Int, store: Store<EntityStore>) {
        Watch.guard(Module.HIGHLIGHT) {
            store.getResource(GlowEffects.TYPE).send(store)
        }
    }
}

class HighlightHits : DamageEventSystem() {
    override fun getGroup(): SystemGroup<EntityStore> = DamageModule.get().inspectDamageGroup

    override fun getQuery(): Query<EntityStore> = Query.any()

    override fun handle(index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, damage: Damage) {
        Watch.guard(Module.HIGHLIGHT) {
            if (damage.isCancelled || damage.amount <= 0f) return
            val attacker = (damage.source as? Damage.EntitySource)?.ref?.takeIf { it.isValid } ?: return
            val player = buffer.getComponent(attacker, PlayerRef.getComponentType())?.takeIf { it.isValid } ?: return
            val look = PlayerLook.of(buffer, attacker).highlight
            if (!look.enabled) return
            val target = chunk.getReferenceTo(index)
            if (target == attacker) return
            if (CrityEvent.fire { CrityHighlightEvent(attacker, target) }?.isCancelled == true) return
            val marked = buffer.getComponent(attacker, Highlighted.TYPE) ?: Highlighted().also { buffer.putComponent(attacker, Highlighted.TYPE, it) }
            val glows = store.getResource(GlowEffects.TYPE)
            val previous = marked.target
            if (previous != target && previous != null && marked.glowing) glows.dim(attacker, previous)
            marked.target = target
            marked.leftMs = look.glowMs.toLong()
            marked.glowing = look.style == HighlightStyle.GLOW
            if (!marked.glowing) return
            val tint = HighlightLook.CODEC.document(look)
            if (marked.tint != tint) GlowEffects.tinted(look)?.let { player.packetHandler.write(it) }
            marked.tint = tint
            glows.light(attacker, target)
        }
    }
}

class HighlightFade : EntityTickingSystem<EntityStore>() {
    private val query = Query.and(Highlighted.TYPE, EntityViewer.getComponentType())

    override fun getQuery(): Query<EntityStore> = query

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.HIGHLIGHT) {
            val marked = chunk.getComponent(index, Highlighted.TYPE) ?: return
            val viewer = chunk.getComponent(index, EntityViewer.getComponentType())
            val player = chunk.getReferenceTo(index)
            val look = PlayerLook.of(buffer, player).highlight
            marked.leftMs -= (dt * 1000).toLong()
            val target = marked.target
            val alive = target != null && target.isValid && viewer?.visible?.contains(target) == true
            val sameStyle = (look.style == HighlightStyle.GLOW) == marked.glowing
            if (alive && marked.leftMs > 0 && look.enabled && sameStyle) return
            if (target != null && marked.glowing) store.getResource(GlowEffects.TYPE).dim(player, target)
            buffer.removeComponent(player, Highlighted.TYPE)
        }
    }
}
