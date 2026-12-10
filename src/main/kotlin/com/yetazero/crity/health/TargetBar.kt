package com.yetazero.crity.health

import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.settings.HealthLook
import com.yetazero.crity.settings.document

class TargetBar(player: PlayerRef, private var look: HealthLook) : CustomUIHud(player, KEY) {
    private var layout = HealthLayout(look)
    var target: Ref<EntityStore>? = null
        private set
    private var health = 1f
    private var healed = 1f
    private var trail = 1f
    private var current = 0f
    private var max = 1f
    var shownMs = 0L
        private set
    var name: Message? = null
        private set
    private var effects = emptyList<ShownEffect>()
    private var shownEffects: List<ShownEffect>? = null

    override fun build(builder: UICommandBuilder) {
        builder.appendInline(null, layout.markup())
        layout.dress(builder, "")
    }

    fun restyle(next: HealthLook) {
        if (next === look) return
        val same = HealthLook.CODEC.document(next) == HealthLook.CODEC.document(look)
        look = next
        if (same) return
        layout = HealthLayout(look)
        update(true, UICommandBuilder().also(::build))
        shownEffects = null
        draw()
    }

    fun hit(who: Ref<EntityStore>, whoIs: Message?, healthNow: Float, healthMax: Float, amount: Float) {
        val before = ((healthNow + amount) / healthMax).coerceIn(0f, 1f)
        trail = if (who != target || shownMs >= look.visibleMs) before else maxOf(trail, before)
        if (who != target) effects = emptyList()
        name = whoIs
        target = who
        current = healthNow.coerceIn(0f, healthMax)
        max = healthMax
        health = current / max
        healed = health
        shownMs = 0
        draw()
    }

    fun follow(healthNow: Float, healthMax: Float) {
        if (!healthNow.isFinite() || !healthMax.isFinite() || healthMax <= 0f) return
        val now = healthNow.coerceIn(0f, healthMax)
        if (now == current && healthMax == max) return
        val rose = now > current
        current = now
        max = healthMax
        val part = current / max
        if (rose) {
            healed = part
            shownMs = 0
        } else {
            trail = maxOf(trail, health)
            health = part
            healed = part
        }
        draw()
    }

    fun effects(now: List<ShownEffect>) {
        if (now == effects) return
        effects = now
        val builder = UICommandBuilder()
        layout.effects(builder, "", effects, shownEffects)
        shownEffects = effects
        update(false, builder)
    }

    fun step(deltaMs: Long): Boolean {
        shownMs += deltaMs
        if (shownMs >= look.visibleMs) return false
        var moved = false
        if (look.trail && shownMs >= look.trailDelayMs && trail > health) {
            trail = if (trail > health + SETTLED) trail + (health - trail) * look.trailSpeed else health
            moved = true
        }
        if (healed > health) {
            health = if (healed > health + SETTLED) health + (healed - health) * look.trailSpeed else healed
            moved = true
        }
        if (moved) draw()
        return true
    }

    private fun draw() {
        val builder = UICommandBuilder()
        layout.fill(builder, "", health, trail, healed)
        builder.set("#HealthText.Text", layout.text(current, max))
        layout.name(builder, "", name)
        layout.effects(builder, "", effects, shownEffects)
        shownEffects = effects
        update(false, builder)
    }

    companion object {
        const val KEY = "CrityTargetHealth"
        private const val SETTLED = 0.003f
    }
}

class ShownBar(var bar: TargetBar? = null) : Component<EntityStore> {
    override fun clone(): Component<EntityStore> = ShownBar(bar)

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, ShownBar>
    }
}
