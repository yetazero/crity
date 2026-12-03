package com.yetazero.crity.health

import com.hypixel.hytale.component.ComponentAccessor
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent
import com.hypixel.hytale.server.core.modules.entity.component.DisplayNameComponent
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.hypixel.hytale.server.npc.components.NPCComponent
import com.yetazero.crity.settings.HealthLook
import java.util.Locale
import kotlin.math.ceil

data class ShownEffect(val icon: String, val seconds: Int?)

object TargetInfo {
    private val KINDS = listOf(
        "Stun" to listOf("stun"),
        "Root" to listOf("root", "snare", "entangle"),
        "Freeze" to listOf("freez", "frozen", "frost"),
        "Slow" to listOf("slow"),
        "Vulnerable" to listOf("vulnerab", "weaken", "expose"),
        "Immune" to listOf("immun", "invulnerab", "shield"),
        "Burn" to listOf("burn", "fire", "lava", "flame"),
        "Poison" to listOf("poison", "toxic", "venom"),
        "Bleed" to listOf("bleed"),
        "Regen" to listOf("regen", "health", "heal"),
        "Stamina" to listOf("stamina"),
        "Mana" to listOf("mana")
    )
    private val HIDDEN = listOf("hit_interrupt", "dodge", "spectator", "camera", "cinematic", "red_flash")
    const val MOST_EFFECTS = 8
    val ICONS = KINDS.map { it.first } + listOf("Buff", "Debuff")

    fun icon(id: String, gameIcon: String?, debuff: Boolean): String? {
        val name = id.lowercase(Locale.ROOT)
        if (HIDDEN.any { it in name } && "stun" !in name) return null
        KINDS.firstOrNull { (_, words) -> words.any { it in name } }?.let { return it.first }
        if (gameIcon.isNullOrBlank()) return null
        return if (debuff) "Debuff" else "Buff"
    }

    fun effects(store: ComponentAccessor<EntityStore>, target: Ref<EntityStore>, look: HealthLook): List<ShownEffect> {
        val controller = store.getComponent(target, EffectControllerComponent.getComponentType()) ?: return emptyList()
        val assets = EntityEffect.getAssetMap()
        return controller.allActiveEntityEffects.orEmpty().mapNotNull { active ->
            val effect = assets.getAsset(active.entityEffectIndex) ?: return@mapNotNull null
            val icon = icon(effect.id, effect.statusEffectIcon, active.isDebuff || effect.isDebuff)?.takeIf(look::effectShown) ?: return@mapNotNull null
            ShownEffect(icon, if (active.isInfinite) null else ceil(active.remainingDuration).toInt().coerceAtLeast(1))
        }.distinctBy { it.icon }.take(MOST_EFFECTS)
    }

    fun name(store: ComponentAccessor<EntityStore>, target: Ref<EntityStore>): Message? {
        store.getComponent(target, PlayerRef.getComponentType())?.let { return Message.raw(it.username) }
        store.getComponent(target, DisplayNameComponent.getComponentType())?.displayName?.let { return it }
        val role = NPCComponent.getComponentType()?.let { store.getComponent(target, it) }?.role ?: return null
        return role.nameTranslationKey?.takeIf { it.isNotBlank() }?.let(Message::translation)
            ?: Message.raw(role.roleName.replace('_', ' '))
    }
}
