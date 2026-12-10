package com.yetazero.crity.damage

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.SystemGroup
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.server.core.inventory.InventoryComponent
import com.hypixel.hytale.server.core.modules.entity.EntityModule
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule
import com.hypixel.hytale.server.core.modules.entity.tracker.EntityTrackerSystems.EntityViewer
import com.hypixel.hytale.server.core.modules.entityui.EntityUIModule
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.api.CrityEvent
import com.yetazero.crity.api.CrityHitEvent
import com.yetazero.crity.api.CrityRefusedHitEvent
import com.yetazero.crity.api.CrityTextEvent
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.Show
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch
import com.yetazero.crity.settings.Crity

class DamageNumbers : DamageEventSystem() {
    private val query = Query.and(EntityModule.get().visibleComponentType, EntityUIModule.get().uiComponentListType)

    override fun getGroup(): SystemGroup<EntityStore> = DamageModule.get().inspectDamageGroup

    override fun getQuery(): Query<EntityStore> = query

    override fun handle(index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, damage: Damage) {
        Watch.guard(Module.DAMAGE_NUMBERS) {
            val attacker = (damage.source as? Damage.EntitySource)?.ref?.takeIf { it.isValid } ?: return
            val player = buffer.getComponent(attacker, PlayerRef.getComponentType())?.takeIf { it.isValid } ?: return
            val viewer = buffer.getComponent(attacker, EntityViewer.getComponentType()) ?: return
            val target = chunk.getReferenceTo(index)
            if (!viewer.visible.contains(target) || !viewer.sent.containsKey(target)) return
            val look = PlayerLook.of(buffer, attacker)
            val texts = store.getResource(EntityTexts.TYPE)
            val style = TextStyle.of(look)
            val amount = damage.amount
            if (damage.isCancelled || !amount.isFinite() || amount <= 0f) {
                if (look.damage.explain && look.damageNumbers != Show.HIDDEN) explain(buffer, damage, attacker, target, player, texts, style)
                return
            }
            val cause = DamageCause.getAssetMap().getAsset(damage.damageCauseIndex)
            val hitAngle = damage.getIfPresentMetaObject(Damage.HIT_ANGLE)?.takeIf { it.isFinite() } ?: 0f
            when (look.damageNumbers) {
                Show.HIDDEN -> texts.show(target, attacker, style, null)
                Show.GAME -> {
                    val label = Label(amount.toInt().toString(), cause?.resolveDamageTextColor()?.let { EntityText.rgb(it) } ?: WHITE)
                    texts.say(target, attacker, style, CrityTextEvent.Kind.HIT, damage, amount, 0f, label, hitAngle)
                }
                Show.CRITY -> {
                    val item = InventoryComponent.getItemInHand(buffer, attacker)?.item
                    val ratio = HitRatio.of(amount, damage.initialAmount, item, damage.getIfPresentMetaObject(Damage.INTERACTION_TYPE))
                    val tags = HitTags.of(damage, target, buffer)
                    val rated = CrityEvent.fire { CrityHitEvent(attacker, target, damage, amount, ratio, tags) }
                    if (rated?.isCancelled == true) return texts.show(target, attacker, style, null)
                    val hit = Hit(amount, (rated?.ratio ?: ratio).takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: ratio, cause?.id.orEmpty(), item?.id.orEmpty(), tags)
                    texts.hit(target, attacker, style, look.damage, hit, damage, DamageText.angle(hitAngle, look.damage))
                }
            }
        }
    }

    private fun explain(buffer: CommandBuffer<EntityStore>, damage: Damage, attacker: Ref<EntityStore>, target: Ref<EntityStore>, player: PlayerRef,
                        texts: EntityTexts, style: TextStyle) {
        val found = Refusal.of(damage, attacker, target, buffer)?.key
        val event = CrityEvent.fire { CrityRefusedHitEvent(attacker, target, damage, found) }
        val reason = (if (event == null) found else event.reason.takeUnless { event.isCancelled }) ?: return
        val label = Label(EntityText.translated(player.language, reason), EntityText.rgb(Crity.tuning.reasonColor))
        texts.say(target, attacker, style, CrityTextEvent.Kind.REASON, damage, 0f, 0f, label, 0f)
    }

    private companion object {
        const val WHITE = 0xffffff
    }
}
