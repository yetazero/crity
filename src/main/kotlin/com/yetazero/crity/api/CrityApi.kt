package com.yetazero.crity.api

import com.hypixel.hytale.component.ComponentAccessor
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.protocol.CombatTextUpdate
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.server.core.asset.type.item.config.Item
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.aim.AimState
import com.yetazero.crity.aim.AimStatus
import com.yetazero.crity.damage.DamageText
import com.yetazero.crity.damage.EntityText
import com.yetazero.crity.damage.EntityTexts
import com.yetazero.crity.damage.HitRatio
import com.yetazero.crity.damage.HitTags
import com.yetazero.crity.damage.Placeholders
import com.yetazero.crity.damage.TextAnimations
import com.yetazero.crity.damage.TextStyle
import com.yetazero.crity.health.BarSkins
import com.yetazero.crity.health.EffectIcons
import com.yetazero.crity.health.TargetInfo
import com.yetazero.crity.panel.Fields
import com.yetazero.crity.reticle.ReticleShapes
import com.yetazero.crity.settings.Addons
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.Limit
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.Part
import com.yetazero.crity.settings.Parts
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.Rule
import com.yetazero.crity.settings.Show
import com.yetazero.crity.settings.Styles
import java.util.function.Supplier
import com.yetazero.crity.zoom.ZoomState

object CrityApi {
    @JvmStatic
    fun look(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>): Look = PlayerLook.of(store, player).copy()

    @JvmStatic
    fun savedLook(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>): Look = PlayerLook.saved(store, player).copy()

    @JvmStatic
    fun keepLook(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>, look: Look) = PlayerLook.keep(store, player, look)

    @JvmStatic
    fun resetLook(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>) {
        if (store.getComponent(player, PlayerLook.TYPE) != null) store.removeComponent(player, PlayerLook.TYPE)
    }

    @JvmStatic
    fun serverLook(): Look = Crity.defaults.copy()

    @JvmStatic
    fun parts(): List<Part> = Parts.entries

    @JvmStatic
    fun part(key: String): Part? = Parts.of(key)

    @JvmStatic
    fun rule(part: Part): Rule = Crity.rule(part)

    @JvmStatic
    fun setRule(part: Part, rule: Rule): Boolean {
        if (!part.allows(rule)) return false
        Crity.setRule(listOf(part), rule)
        return true
    }

    @JvmStatic
    fun numberPaths(): Set<String> = Fields.numberPaths

    @JvmStatic
    fun numberLimit(path: String): Limit? = Crity.numberLimits[path]

    @JvmStatic
    fun limitNumber(path: String, min: Double, max: Double) {
        require(path in Fields.numberPaths) { "$path is not a number setting; see numberPaths()" }
        Crity.limitNumber(path, requireNotNull(Limit(min, max).clean()) { "a limit needs min <= max" })
    }

    @JvmStatic
    fun clearNumberLimit(path: String) = Crity.limitNumber(path, null)

    @JvmStatic
    fun addReticleShape(id: String, label: String, drawer: ReticleShapeDrawer) = ReticleShapes.choices.add(id, label, drawer)

    @JvmStatic
    fun addBarStyle(id: String, label: String, skin: BarSkin) = BarSkins.choices.add(id, label, skin)

    @JvmStatic
    fun addTextAnimation(asset: String, label: String) = TextAnimations.choices.add(asset, label, Unit)

    @JvmStatic
    fun addEffectIcon(id: String, label: String, document: String) = EffectIcons.choices.add(id, label, document)

    @JvmStatic
    fun addStyle(id: String, label: String, look: Supplier<Look>) = Styles.choices.add(id, label) { look.get() }

    @JvmStatic
    fun addHitTag(id: String, label: String) = HitTags.choices.add(id, label, Unit)

    @JvmStatic
    fun addPlaceholder(name: String, placeholder: TextPlaceholder) = Placeholders.add(name, placeholder)

    @JvmStatic
    fun addAddon(addon: CrityAddon) = Addons.add(addon)

    @JvmStatic
    fun addonOn(addonId: String): Boolean = Addons.find(addonId)?.let { Crity.enabled(it.part) } ?: false

    @JvmStatic
    fun setting(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>, addonId: String, key: String): String {
        val addon = requireNotNull(Addons.find(addonId)) { "no addon $addonId" }
        return Addons.value(PlayerLook.of(store, player), addon, key)
    }

    @JvmStatic
    fun toggleSetting(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>, addonId: String, key: String): Boolean =
        setting(store, player, addonId, key).toBoolean()

    @JvmStatic
    fun numberSetting(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>, addonId: String, key: String): Double =
        setting(store, player, addonId, key).toDouble()

    @JvmStatic
    fun offerLook(name: String, look: Look, featured: Boolean): Boolean = Crity.sharing.offer(name, look, featured)

    @JvmStatic
    fun withdrawLook(name: String): Boolean = Crity.sharing.withdraw(name)

    @JvmStatic
    fun showText(store: Store<EntityStore>, viewer: Ref<EntityStore>, target: Ref<EntityStore>, text: String, rgb: Int, angle: Float): Boolean {
        val look = PlayerLook.of(store, viewer)
        if (look.damageNumbers == Show.HIDDEN || text.isBlank()) return false
        val number = CombatTextUpdate(angle, text.take(DamageText.LONGEST), EntityText.color(rgb))
        store.getResource(EntityTexts.TYPE).show(target, viewer, TextStyle.of(look), number)
        return true
    }

    @JvmStatic
    fun effectIcons(): List<String> = EffectIcons.choices.ids

    @JvmStatic
    fun effectIcon(effectId: String, icon: String?) = TargetInfo.choose(effectId, icon)

    @JvmStatic
    fun defaultEffectIcon(effectId: String) = TargetInfo.forget(effectId)

    @JvmStatic
    fun zoom(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>, strength: Float): Boolean {
        require(strength.isFinite()) { "zoom strength must be a number" }
        val state = store.getComponent(player, ZoomState.TYPE) ?: return false
        state.forced = strength
        return true
    }

    @JvmStatic
    fun stopZoom(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>) {
        store.getComponent(player, ZoomState.TYPE)?.forced = null
    }

    @JvmStatic
    fun zooming(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>): Boolean = store.getComponent(player, ZoomState.TYPE)?.chain != null

    @JvmStatic
    fun hitStrength(item: Item?, amount: Float, initialAmount: Float, attack: InteractionType?): Float = HitRatio.of(amount, initialAmount, item, attack)

    @JvmStatic
    fun aimStatus(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>): AimStatus? = store.getComponent(player, AimState.TYPE)?.view?.status

    @JvmStatic
    fun aimTarget(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>): Ref<EntityStore>? = store.getComponent(player, AimState.TYPE)?.target
}
