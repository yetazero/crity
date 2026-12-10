package com.yetazero.crity.damage

import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Resource
import com.hypixel.hytale.component.ResourceType
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.SystemGroup
import com.hypixel.hytale.component.dependency.Dependency
import com.hypixel.hytale.component.dependency.Order
import com.hypixel.hytale.component.dependency.SystemDependency
import com.hypixel.hytale.component.system.tick.TickingSystem
import com.hypixel.hytale.protocol.CombatTextUpdate
import com.hypixel.hytale.protocol.UIComponentsUpdate
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems
import com.hypixel.hytale.server.core.modules.entityui.UIComponentList
import com.hypixel.hytale.server.core.modules.entityui.UIComponentSystems
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.api.CrityEvent
import com.yetazero.crity.api.CrityTextEvent
import com.yetazero.crity.api.TextContext
import com.yetazero.crity.settings.DamageLook
import com.yetazero.crity.settings.Merge
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class ViewerText(var style: TextStyle) {
    val pending = ArrayList<CombatTextUpdate>()
    var changed = true
}

class Streak(var look: DamageLook, var style: TextStyle) {
    private var total = 0f
    var strongest: Hit? = null
        private set
    private var hits = 0
    private var shownHits = 0
    private var sinceShownMs = 0L
    private var sinceHitMs = 0L
    private val worth get() = hits >= if (look.merge == Merge.BOTH) 2 else 1

    val over get() = sinceHitMs >= look.mergeMs && (hits == shownHits || !worth)

    fun hit(hit: Hit): Float? {
        total += hit.amount
        if (hit.ratio >= (strongest?.ratio ?: -1f)) strongest = hit
        hits++
        sinceHitMs = 0
        return if (shownHits == 0 && look.merge == Merge.TOTAL) shown() else null
    }

    fun advance(stepMs: Long): Float? {
        sinceShownMs += stepMs
        sinceHitMs += stepMs
        return if (worth && hits > shownHits && sinceShownMs >= look.mergeMs) shown() else null
    }

    private fun shown(): Float {
        shownHits = hits
        sinceShownMs = 0
        return total
    }
}

class TargetTexts {
    val viewers = HashMap<Ref<EntityStore>, ViewerText>()
    var serverIds = IntArray(0)
}

class EntityTexts : Resource<EntityStore> {
    private val targets = HashMap<Ref<EntityStore>, TargetTexts>()
    private val streaks = HashMap<Pair<Ref<EntityStore>, Ref<EntityStore>>, Streak>()

    val kept: Int
        @Synchronized get() = targets.values.sumOf { it.viewers.size } + streaks.size

    @Synchronized
    fun hit(target: Ref<EntityStore>, viewer: Ref<EntityStore>, style: TextStyle, look: DamageLook, hit: Hit, damage: Damage, angle: Float) {
        val single = DamageText.label(hit, look).takeIf { look.merge != Merge.TOTAL }
        if (single == null) show(target, viewer, style, null)
        else say(target, viewer, style, CrityTextEvent.Kind.HIT, damage, hit.amount, hit.ratio, single, angle)
        if (look.merge == Merge.OFF) return
        val streak = streaks.getOrPut(target to viewer) { Streak(look, style) }
        streak.look = look
        streak.style = style
        streak.hit(hit)?.let { total(target, viewer, streak, it) }
    }

    private fun advance(stepMs: Long) {
        val each = streaks.entries.iterator()
        while (each.hasNext()) {
            val (key, streak) = each.next()
            streak.advance(stepMs)?.let { total(key.first, key.second, streak, it) }
            if (streak.over) each.remove()
        }
    }

    private fun total(target: Ref<EntityStore>, viewer: Ref<EntityStore>, streak: Streak, amount: Float) {
        val label = DamageText.total(amount, streak.strongest, streak.look)
        say(target, viewer, streak.style, CrityTextEvent.Kind.TOTAL, null, amount, streak.strongest?.ratio ?: 0f, label, streak.look.totalAngle)
    }

    @Synchronized
    fun say(target: Ref<EntityStore>, viewer: Ref<EntityStore>, style: TextStyle, kind: CrityTextEvent.Kind, damage: Damage?, amount: Float, ratio: Float,
            label: Label, angle: Float) {
        val filled = Placeholders.fill(label.text) { TextContext(viewer, target, kind, damage, amount, language(viewer)) }
        val event = CrityEvent.fire { CrityTextEvent(viewer, target, kind, damage, amount, ratio, filled, label.rgb, angle) }
        if (event?.isCancelled == true) return show(target, viewer, style, null)
        val text = (event?.text ?: filled).take(DamageText.LONGEST)
        show(target, viewer, style, CombatTextUpdate(event?.angle ?: angle, text, EntityText.color(event?.rgb ?: label.rgb)))
    }

    private fun language(viewer: Ref<EntityStore>): String? =
        viewer.takeIf { it.isValid }?.let { it.store.getComponent(it, PlayerRef.getComponentType())?.language }

    @Synchronized
    fun show(target: Ref<EntityStore>, viewer: Ref<EntityStore>, style: TextStyle, number: CombatTextUpdate?) {
        val text = targets.getOrPut(target, ::TargetTexts).viewers.getOrPut(viewer) { ViewerText(style) }
        if (text.style != style) text.changed = true
        text.style = style
        number?.let(text.pending::add)
    }

    @Synchronized
    fun send(store: Store<EntityStore>, stepMs: Long) {
        advance(stepMs)
        val each = targets.entries.iterator()
        while (each.hasNext()) {
            val (target, texts) = each.next()
            val list = target.takeIf { it.isValid }?.let { store.getComponent(it, UIComponentList.getComponentType()) }
            val visible = target.takeIf { it.isValid }?.let { store.getComponent(it, EntityTrackerSystems.Visible.getComponentType()) }
            if (list == null || visible == null) {
                each.remove()
                continue
            }
            val ids = list.componentIds
            val serverChanged = !ids.contentEquals(texts.serverIds)
            if (serverChanged) texts.serverIds = ids.copyOf()
            val viewers = texts.viewers.entries.iterator()
            while (viewers.hasNext()) {
                val (viewerRef, text) = viewers.next()
                if (!viewerRef.isValid) {
                    viewers.remove()
                    continue
                }
                val viewer = visible.visibleTo[viewerRef]?.takeIf { it.visible.contains(target) }
                if (viewer == null) {
                    text.pending.clear()
                    text.changed = true
                    continue
                }
                if (text.changed || serverChanged || visible.newlyVisibleTo.containsKey(viewerRef)) {
                    viewer.queueUpdate(target, UIComponentsUpdate(EntityText.components(ids, text.style)))
                }
                text.pending.forEach { viewer.queueUpdate(target, it) }
                text.pending.clear()
                text.changed = false
            }
            if (texts.viewers.isEmpty()) each.remove()
        }
    }

    override fun clone(): Resource<EntityStore> = EntityTexts()

    companion object {
        lateinit var TYPE: ResourceType<EntityStore, EntityTexts>
    }
}

class SendEntityTexts : TickingSystem<EntityStore>() {
    private val dependencies = setOf<Dependency<EntityStore>>(SystemDependency(Order.AFTER, UIComponentSystems.Update::class.java))

    override fun getGroup(): SystemGroup<EntityStore> = EntityTrackerSystems.QUEUE_UPDATE_GROUP

    override fun getDependencies(): Set<Dependency<EntityStore>> = dependencies

    override fun tick(dt: Float, index: Int, store: Store<EntityStore>) {
        Watch.guard(Module.DAMAGE_NUMBERS) {
            store.getResource(EntityTexts.TYPE).send(store, (dt * 1000).toLong())
        }
    }
}
