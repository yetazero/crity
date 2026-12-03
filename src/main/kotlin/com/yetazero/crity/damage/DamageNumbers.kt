package com.yetazero.crity.damage

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.SystemGroup
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.protocol.Color
import com.hypixel.hytale.protocol.CombatTextUpdate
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
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.Show
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class DamageNumbers : DamageEventSystem() {
    private val query = Query.and(EntityModule.get().visibleComponentType, EntityUIModule.get().uiComponentListType)

    override fun getGroup(): SystemGroup<EntityStore> = DamageModule.get().inspectDamageGroup

    override fun getQuery(): Query<EntityStore> = query

    override fun handle(index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>, damage: Damage) {
        Watch.guard(Module.DAMAGE_NUMBERS) {
            val amount = damage.amount
            if (damage.isCancelled || !amount.isFinite() || amount <= 0f) return
            val attacker = (damage.source as? Damage.EntitySource)?.ref?.takeIf { it.isValid } ?: return
            if (buffer.getComponent(attacker, PlayerRef.getComponentType())?.isValid != true) return
            val viewer = buffer.getComponent(attacker, EntityViewer.getComponentType()) ?: return
            val look = PlayerLook.of(buffer, attacker)
            val target = chunk.getReferenceTo(index)
            val cause = DamageCause.getAssetMap().getAsset(damage.damageCauseIndex)
            val item = InventoryComponent.getItemInHand(buffer, attacker)?.item
            if (!viewer.visible.contains(target) || !viewer.sent.containsKey(target)) return
            val texts = store.getResource(EntityTexts.TYPE)
            val hitAngle = damage.getIfPresentMetaObject(Damage.HIT_ANGLE)?.takeIf { it.isFinite() } ?: 0f
            when (look.damageNumbers) {
                Show.HIDDEN -> texts.show(target, attacker, EntityText.template(look), look.healthBar, null)
                Show.GAME -> texts.show(target, attacker, EntityText.template(look), look.healthBar,
                    CombatTextUpdate(hitAngle, amount.toInt().toString(), cause?.resolveDamageTextColor() ?: WHITE))
                Show.CRITY -> {
                    val hit = Hit(amount, HitRatio.of(amount, damage.initialAmount, item, damage.getIfPresentMetaObject(Damage.INTERACTION_TYPE)), cause?.id.orEmpty(), item?.id.orEmpty())
                    val label = DamageText.label(hit, look.damage)
                    val single = label?.let { CombatTextUpdate(DamageText.angle(hitAngle, look.damage), it.text, EntityText.color(it.rgb)) }
                    texts.hit(target, attacker, EntityText.template(look), look.healthBar, look.damage, hit, single)
                }
            }
        }
    }

    companion object {
        private val WHITE = Color(-1, -1, -1)
    }
}
