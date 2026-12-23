package com.yetazero.crity

import com.google.gson.JsonParser
import com.hypixel.hytale.codec.ExtraInfo
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.math.shape.Box
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.modules.projectile.config.StandardPhysicsConfig
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.aim.AimPanel
import com.yetazero.crity.aim.AimStatus
import com.yetazero.crity.aim.AimView
import com.yetazero.crity.aim.Aiming
import com.yetazero.crity.aim.Body
import com.yetazero.crity.aim.Flight
import com.yetazero.crity.aim.Launch
import com.yetazero.crity.aim.Shot
import com.yetazero.crity.aim.Spawn
import com.yetazero.crity.api.BarSkin
import com.yetazero.crity.api.CrityAddon
import com.yetazero.crity.api.CrityTextEvent
import com.yetazero.crity.api.TextContext
import com.yetazero.crity.api.TextPlaceholder
import com.yetazero.crity.command.CrityCommand
import com.yetazero.crity.damage.DamageText
import com.yetazero.crity.damage.Hit
import com.yetazero.crity.damage.HitLadder
import com.yetazero.crity.damage.HitRatio
import com.yetazero.crity.damage.HitTags
import com.yetazero.crity.damage.Placeholders
import com.yetazero.crity.damage.Refusal
import com.yetazero.crity.damage.Streak
import com.yetazero.crity.damage.TextAnimations
import com.yetazero.crity.damage.TextStyle
import com.yetazero.crity.heal.HealNumbers
import com.yetazero.crity.health.BarSkins
import com.yetazero.crity.health.EffectIcons
import com.yetazero.crity.health.HealthLayout
import com.yetazero.crity.health.ShownEffect
import com.yetazero.crity.health.TargetInfo
import com.yetazero.crity.panel.Draft
import com.yetazero.crity.panel.Field
import com.yetazero.crity.panel.Fields
import com.yetazero.crity.panel.Kind
import com.yetazero.crity.panel.PageEvent
import com.yetazero.crity.panel.PanelView
import com.yetazero.crity.panel.PreviewTarget
import com.yetazero.crity.panel.ReticleSlot
import com.yetazero.crity.panel.Tab
import com.yetazero.crity.reticle.ReticleDrawing
import com.yetazero.crity.reticle.ReticleShapes
import com.yetazero.crity.settings.Addons
import com.yetazero.crity.settings.AimLook
import com.yetazero.crity.settings.BarStyle
import com.yetazero.crity.settings.BoxesOn
import com.yetazero.crity.settings.ColorRule
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.DamageLook
import com.yetazero.crity.settings.Feature
import com.yetazero.crity.settings.HealthLook
import com.yetazero.crity.settings.HighlightLook
import com.yetazero.crity.settings.Limit
import com.yetazero.crity.settings.Limits
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.Merge
import com.yetazero.crity.settings.OldSettings
import com.yetazero.crity.settings.OnTarget
import com.yetazero.crity.settings.Orientation
import com.yetazero.crity.settings.Parts
import com.yetazero.crity.settings.Preset
import com.yetazero.crity.settings.ReticleDesign
import com.yetazero.crity.settings.ReticleShape
import com.yetazero.crity.settings.Section
import com.yetazero.crity.settings.ServerLooks
import com.yetazero.crity.settings.SharedLook
import com.yetazero.crity.settings.Sharing
import com.yetazero.crity.settings.SharingLimits
import com.yetazero.crity.settings.Show
import com.yetazero.crity.settings.Styles
import com.yetazero.crity.settings.cleanText
import com.yetazero.crity.settings.document
import com.yetazero.crity.settings.read
import com.yetazero.crity.watch.Budget
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch
import com.yetazero.crity.zoom.Wheel
import com.yetazero.crity.zoom.ZoomState
import com.yetazero.crity.zoom.Zooms
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random
import org.bson.BsonDocument
import org.bson.BsonInt32
import org.bson.BsonString
import org.bson.BsonValue
import org.joml.Vector3d

private val RESOURCES = Path.of("src/main/resources")

fun main() {
    val checks = listOf(::settings, ::damage, ::health, ::reticle, ::panel, ::oldSettings, ::zoom, ::heal, ::merging, ::onTarget, ::targetInfo, ::aiming, ::features, ::sharing, ::api, ::presets, ::translations, ::commands, ::documents, ::screens, ::abuse, ::extensions)
    for (check in checks) {
        try {
            check()
        } catch (failure: Throwable) {
            println("${check.name.uppercase()}_FAIL $failure")
            failure.stackTrace.filter { it.className.startsWith("com.yetazero") }.forEach { println("  at $it") }
            kotlin.system.exitProcess(1)
        }
        println("${check.name.uppercase()}_OK")
    }
    println("CHECKS_OK ${checks.size}")
}

private fun settings() {
    val look = Look()
    val back = Look.CODEC.read(Look.CODEC.document(look))
    val stored = Look.CODEC.document(look).also { it.getDocument("Damage").put("Decimals", BsonInt32(1)); it.getDocument("Heal").put("Decimals", BsonInt32(2)) }
    check(Look.CODEC.read(stored).sameAs(look)) { "a look saved with a setting Crity no longer has must still load" }
    check(back.sameAs(look) && back.damage.rules.size == 4)
    val broken = Look().apply {
        damage.color = "red"
        damage.spreadFrom = 50f
        damage.spreadTo = 10f
        health.length = 5
        highlight.brightness = Float.NaN
        reticle.melee.size = 400
    }.clean()
    check(broken.damage.color == "#00d2d3" && broken.damage.spreadTo >= broken.damage.spreadFrom)
    check(broken.health.length == 80 && broken.highlight.brightness == 0.7f && broken.reticle.melee.size == 40)
    val copy = look.copy()
    copy.damage.rules = emptyList()
    check(look.damage.rules.isNotEmpty() && !copy.sameAs(look))
}

private fun damage() {
    val look = Look().damage
    check(DamageText.label(Hit(42f, 0.95f), look)!!.text == "CRIT! 42")
    check(DamageText.label(Hit(42f, 0.6f), look)!!.rgb == 0xffd32a)
    check(DamageText.label(Hit(42f, 0.1f), look)!!.rgb == 0x00d2d3)
    check(DamageText.label(Hit(0f, 1f), look) == null && DamageText.label(Hit(Float.NaN, 1f), look) == null)
    look.criticalLabel = false
    check(DamageText.label(Hit(42f, 0.95f), look)!!.text == "42")
    check(DamageText.label(Hit(4.5f, 0.3f), look)!!.text == "5")
    look.rules[1].cause = "fire"
    check(DamageText.label(Hit(10f, 0.6f, "Physical"), look)!!.rgb != 0xffd32a)
    val random = Random(7)
    repeat(50) { check(DamageText.angle(0f, look, random) in look.spreadFrom..look.spreadTo) }
    look.spread = false
    check(DamageText.angle(12f, look) == 12f && DamageText.angle(Float.NaN, look) == 0f)
    check(HitRatio.of(30f, 10f, null, null) == 0.9f && HitRatio.of(10f, 10f, null, null) == 0.5f)
    val daggers = HitLadder(listOf(9f..9f, 20f..20f, 9f..9f, 30f..30f, 61f..61f, 92f..92f))
    check(daggers.ratio(9f) == 0f && daggers.ratio(20f) == 0.25f && daggers.ratio(61f) == 0.75f && daggers.ratio(92f) == 1f) { "each dagger hit takes its own place" }
    check(daggers.ratio(92.4f) == 1f && daggers.ratio(25f) in 0.25f..0.5f && daggers.ratio(200f) == 1f && daggers.ratio(1f) == 0f)
    val sword = HitLadder(listOf(15f..20f))
    check(sword.ratio(15f) == 0f && sword.ratio(17.5f) == 0.5f && sword.ratio(20f) == 1f)
    val swordAndBackstab = HitLadder(listOf(15f..20f, 30f..30f, 18f..22f))
    check(swordAndBackstab.steps == listOf(15f..22f, 30f..30f) && swordAndBackstab.ratio(30f) == 1f && swordAndBackstab.ratio(22f) == 0.5f)
    check(HitLadder(listOf(10f..10f)).ratio(10f) == 0.5f && HitLadder(emptyList()).empty)
    check(daggers.holds(61.3f) && !daggers.holds(40f) && daggers.distance(100f) == 8f && daggers.distance(40f) == 0f)
}

private fun health() {
    for (style in BarStyle.entries) for (orientation in Orientation.entries) {
        val look = Look().health.apply {
            this.style = style.name
            this.orientation = orientation
        }
        val layout = HealthLayout(look)
        val markup = layout.markup()
        check(markup.count { it == '{' } == markup.count { it == '}' }) { "$style $orientation" }
        check(layout.boxWidth > 0 && layout.boxHeight > 0)
        for (prefix in listOf("", "#Bar")) {
            val ui = UICommandBuilder()
            layout.fill(ui, prefix, 0.5f, 0.8f, 0.9f)
            check(ui.commands.isNotEmpty())
            clean(ui)
        }
    }
    check(HealthLayout(Look().health).text(65.2f, 100f) == "66 / 100")
}

private val EMPTY_MESSAGE = UICommandBuilder().set("#Probe.Text", Message.raw("")).commands.single().data

private fun clean(ui: UICommandBuilder) {
    for (command in ui.commands) {
        check(command.data != EMPTY_MESSAGE) { "\"${command.selector}\" is set to an empty message, which the client cannot read" }
        val selector = command.selector ?: continue
        check(selector.startsWith("#") && "  " !in selector && !selector.endsWith(" ")) { "bad selector \"$selector\"" }
    }
}

private fun reticle() {
    for (shape in ReticleShape.entries) {
        val markup = ReticleDrawing.markup(ReticleDesign(shape, 12))
        check(markup.count { it == '{' } == markup.count { it == '}' } && markup.contains("Background")) { "$shape" }
    }
    val image = ReticleDrawing.raster(ReticleDesign())
    check((0 until ReticleDrawing.SIZE).any { image.getRGB(it, ReticleDrawing.SIZE / 2) != 0 })
}

private fun panel() {
    val look = Look()
    for (field in Fields.all) {
        val value = field.value(look)
        when (field.kind) {
            Kind.PICK -> check(value in field.picks) { field.key }
            Kind.NUMBER -> check(value.toDouble() in field.min..field.max) { field.key }
            else -> {}
        }
        field.set(look, value)
    }
    check(look.sameAs(Look()))
    for (tab in Tab.entries) for (slot in ReticleSlot.entries) {
        val ui = UICommandBuilder()
        val events = UIEventBuilder()
        PanelView.section(ui, tab, slot, look, listOf("pvp" to SharedLook(featured = true)), true, false)
        Fields.of(tab, slot, look, false).forEachIndexed { index, field -> PanelView.row(ui, events, "#Fields", index, field, field.value(look), "field", field.key, 1) }
        check(ui.commands.size < 400 && events.events.size <= 80)
    }
    check(Fields.of(Tab.HEALTH, ReticleSlot.MELEE, Look().apply { healthBar = Show.GAME }, false).size == 1)
    check(Fields.of(Tab.HEALTH, ReticleSlot.MELEE, look, false).none { it.key == "segments" })
    check(Fields.of(Tab.HEALTH, ReticleSlot.MELEE, Look().apply { health.style = BarStyle.SEGMENTED.name }, false).any { it.key == "segments" })
    val draft = Draft(look)
    val id = draft.addRule("Big Hits!")
    check(id == "bighits" && draft.current.damage.rules.first().id == id && draft.dirty)
    draft.moveRule(id, 2)
    check(draft.current.damage.rules[2].id == id)
    draft.editRule(id, Fields.rule.first { it.key == "ruleColor" }, "#123abc")
    check(draft.rule(id).color == "#123abc")
    draft.removeRule(id)
    check(!draft.dirty)
    val ranged = Fields.of(Tab.RETICLE, ReticleSlot.RANGED, Look().apply { reticle.enabled = true }, false).first { it.key == "shape" }
    val target = Look().apply { reticle.enabled = true }
    ranged.set(target, "STAR")
    check(target.reticle.ranged.shape == ReticleShape.STAR.name && target.reticle.melee.shape == ReticleShape.CROSS.name)
    for (tab in Tab.entries) {
        val each = UICommandBuilder()
        PanelView.preview(each, look, tab)
        PanelView.frame(each, look, tab, 1_250, 0)
        clean(each)
    }
    val frame = UICommandBuilder()
    check(PanelView.frame(frame, look, Tab.DAMAGE, 350, 0) == 3)
    check(frame.commands.any { it.selector == "#T3.Visible" } && frame.commands.any { it.selector == "#SampleDamage.Text" })
    val crit = UICommandBuilder()
    PanelView.frame(crit, look, Tab.DAMAGE, 2_050, 20)
    val heal = UICommandBuilder()
    PanelView.frame(heal, look, Tab.HEAL, 1_100, 0)
    check(heal.commands.first { it.selector == "#SampleDamage.Text" }.data!!.contains("+15"))
    check(crit.commands.first { it.selector == "#SampleDamage.Text" }.data!!.contains("CRIT! 42"))
}

private fun oldSettings() {
    val worn = Look.CODEC.document(Look()).append("Skins", BsonDocument("Weapon_Daggers_Iron", BsonString("https://example.com/a.zip")))
    check(Look.CODEC.read(worn).sameAs(Look())) { "a look saved while Crity had weapon skins still reads" }
    val entry = JsonParser.parseString("""
        {"damage":"DEFAULT","health":"OFF","visual":{
          "damage":{"color":"#112233","format":"{amount}!","decimals":1,"randomAngle":false,"template":"CrityCombatRise",
            "rules":[{"id":"big","color":"#ff0000","minPercent":0.5,"format":"BIG {amount}","enabled":true}]},
          "hud":{"position":"BOTTOM_RIGHT","width":300,"style":"SEGMENTED","invert":true,"durationMs":2000},
          "hitboxes":{"enabled":true,"mode":"BOUNDS","range":20,"durationMs":1500},
          "reticle":{"enabled":true,"mode":"RANGED","ranged":{"shape":"STAR","offsetX":3,"stretchX":120}}}}
    """).asJsonObject
    val look = OldSettings.from(entry)
    check(look.damageNumbers == Show.GAME && look.healthBar == Show.HIDDEN)
    check(look.damage.color == "#112233" && look.damage.text == "{amount}!" && !look.damage.spread)
    check(look.damage.animation == "CrityCombatRise" && look.damage.rules.single().text == "BIG {amount}")
    check(look.health.length == 300 && look.health.style == BarStyle.SEGMENTED.name && look.health.reverse && look.health.visibleMs == 2000)
    check(look.highlight.enabled && look.highlight.boxRange == 20 && look.highlight.glowMs == 1500)
    check(look.reticle.enabled && look.reticle.ranged.shape == ReticleShape.STAR.name && look.reticle.ranged.shiftRight == 3 && look.reticle.ranged.width == 120)
}

private fun zoom() {
    val look = Look().zoom
    check(Zooms.asset(look) == "Crity_Zoom_4" && Zooms.asset(look.apply { strength = 1.5f }) == "Crity_Zoom_1_5")
    check(Zooms.nearest(3.4f) == 3f && Zooms.nearest(9.5f) == 10f)
    val crouched = Look().apply { zoom.onCrouch = true; zoom.onWheel = false; zoom.wheelAlways = true }
    val saved = Look.CODEC.read(Look.CODEC.document(crouched)).zoom
    check(saved.onCrouch && !saved.onWheel && saved.wheelAlways)
    check(Look().zoom.onWheel && !Look().zoom.wheelAlways && !Look().zoom.onCrouch)
    check(Wheel.turned(3, 2, 9) == 1 && Wheel.turned(3, 4, 9) == -1 && Wheel.turned(0, 8, 9) == 1 && Wheel.turned(8, 0, 9) == -1 && Wheel.turned(1, 5, 9) == 0)
    val steps = Wheel.steps(Look().zoom)
    val state = ZoomState()
    check(steps == 5 && !state.turn(-1, steps) && state.step == 0)
    repeat(steps + 3) { check(state.turn(1, steps)) }
    check(state.step == steps && state.turn(-1, steps) && state.step == steps - 1)
    val slot = ReticleSlot.entries.first()
    check(Fields.of(Tab.ZOOM, slot, Look(), true).none { it.key == "tapMs" } && Fields.of(Tab.ZOOM, slot, crouched, true).any { it.key == "tapMs" })
    for (strength in Zooms.STRENGTHS) {
        val name = Zooms.asset(Look().zoom.apply { this.strength = strength })
        check(Files.exists(RESOURCES.resolve("Server/Item/RootInteractions/Crity/$name.json"))) { name }
        check(Files.exists(RESOURCES.resolve("Server/Item/Interactions/Crity/${name}_Hold.json"))) { name }
    }
}

private fun heal() {
    val look = Look().heal
    check(HealNumbers.text(12.7f, look) == "+12" && HealNumbers.text(0.3f, look) == "+1")
    look.text = "{amount} hp"
    check(HealNumbers.text(2.25f, look) == "2 hp")
}

private fun merging() {
    val look = Look().damage.apply { merge = Merge.TOTAL; mergeMs = 500 }
    val total = Streak(look, TextStyle(null, Show.CRITY))
    check(total.hit(Hit(12f, 0.3f)) == 12f && total.hit(Hit(35f, 0.95f)) == null && total.advance(499) == null && total.advance(1) == 47f)
    check(total.hit(Hit(56f, 0.5f)) == null && total.advance(500) == 103f && total.advance(500) == null && total.over)
    val both = Streak(Look().damage.apply { merge = Merge.BOTH; mergeMs = 400 }, TextStyle(null, Show.CRITY))
    check(both.hit(Hit(9f, 0.2f)) == null && both.advance(400) == null && both.over) { "a single hit should not show a total next to itself" }
    val pair = Streak(Look().damage.apply { merge = Merge.BOTH; mergeMs = 400 }, TextStyle(null, Show.CRITY))
    check(pair.hit(Hit(9f, 0.2f)) == null && pair.hit(Hit(4f, 0.1f)) == null && pair.advance(400) == 13f)
    check(DamageText.total(103.7f, total.strongest, look).text == "104")
    check(DamageText.total(103f, total.strongest, look).rgb == 0xff3838) { "the total should take the color of its strongest hit" }
    look.totalByRule = false
    check(DamageText.total(103f, total.strongest, look).rgb == 0xffd166)
}

private fun onTarget() {
    val reticle = Look().reticle
    val plain = reticle.design(rangedWeapon = false, aimed = false)
    val lit = reticle.design(rangedWeapon = false, aimed = true)
    check(plain === reticle.melee && lit.color == reticle.targetColor && lit.shape == plain.shape && reticle.melee.color != reticle.targetColor)
    reticle.onTarget = OnTarget.OWN
    check(reticle.design(rangedWeapon = true, aimed = true) === reticle.target)
    reticle.onTarget = OnTarget.OFF
    check(reticle.design(rangedWeapon = true, aimed = true) === reticle.ranged)
    check(reticle.reach(false) == 4f && reticle.reach(true) == 32f && reticle.usesRanged(true) && !reticle.usesRanged(false))
    check(ReticleSlot.TARGET.shown(Look()) == ReticleSlot.MELEE)
}

private fun targetInfo() {
    check(TargetInfo.icon("Stun", null, true) == "Stun" && TargetInfo.icon("Hit_Interrupt_Stunned", null, false) == "Stun")
    check(TargetInfo.icon("Burn", "UI/StatusEffects/Burn.png", true) == "Burn" && TargetInfo.icon("Poison_T2", null, true) == "Poison")
    check(TargetInfo.icon("Hit_Interrupt_Flinch", null, false) == null && TargetInfo.icon("Dodge_Invulnerability", null, false) == null)
    check(TargetInfo.icon("Potion_Morph_Mouse", "Icons/ItemsGenerated/Potion_Purify.png", false) == "Buff")
    check(TargetInfo.icon("Red_Flash", null, false) == null)
    val bar = Look().health
    bar.showEffect("Stun", false)
    bar.showEffect("Burn", false)
    bar.showEffect("Stun", true)
    check(bar.effectShown("Stun") && !bar.effectShown("Burn") && bar.hiddenEffects == "Burn")
    check(HealthLook.CODEC.read(HealthLook.CODEC.document(bar)).hiddenEffects == "Burn")
    check(Fields.of(Tab.HEALTH, ReticleSlot.MELEE, Look(), false).any { it.key == "effect.Stun" })
    val folder = RESOURCES.resolve("Common/UI/Custom/Crity/Effects")
    for (icon in TargetInfo.ICONS) check(Files.exists(folder.resolve("$icon.ui")) && Files.exists(folder.resolve("$icon.png"))) { "no icon for $icon" }
    val named = UICommandBuilder()
    HealthLayout(Look().health).name(named, "", null)
    clean(named)
    val aimed = UICommandBuilder()
    AimPanel.fill(aimed, "", AimView(AimStatus.NO_TARGET), AimLook())
    clean(aimed)
    val layout = HealthLayout(Look().health)
    val ui = UICommandBuilder()
    layout.effects(ui, "#MiniHud", listOf(ShownEffect("Burn", 3), ShownEffect("Stun", null)), null)
    clean(ui)
    check(ui.commands.count { it.selector == "#MiniHud #TargetEffects" } == 3)
    val again = UICommandBuilder()
    layout.effects(again, "", listOf(ShownEffect("Burn", 2), ShownEffect("Stun", null)), listOf(ShownEffect("Burn", 3), ShownEffect("Stun", null)))
    check(again.commands.size == 1 && again.commands.single().selector == "#TargetEffects[0] #Time.Text") { "only the changed timer should be sent" }
}

private fun aiming() {
    val still = StandardPhysicsConfig.CODEC.decode(BsonDocument.parse("""{"Gravity": 15, "TerminalVelocityAir": 100000}"""), ExtraInfo.THREAD_LOCAL.get())!!
    val body = Box(Vector3d(-0.1, -0.1, -0.3), Vector3d(0.1, 0.1, 0.3))
    val arrow = Shot(0f, 30.0, Body.standard(still, body), Spawn { eye, direction -> Launch(Vector3d(eye), Vector3d(direction).normalize(30.0)) })
    val eye = Vector3d(0.0, 64.0, 0.0)
    val east = Vector3d(1.0, 0.0, 0.0)
    for ((across, height) in listOf(20.0 to 64.0, 35.0 to 60.0, 12.0 to 70.0)) {
        val box = Box(Vector3d(across - 0.4, height - 0.9, -0.4), Vector3d(across + 0.4, height + 0.9, 0.4))
        val (vertical, horizontal) = Aiming.zones(arrow, eye, east, box, null, null, 30)
        check(vertical.size == 2 && vertical[0].second < 45 && vertical[1].first > 45) { "expected a flat and a lobbed zone for $across/$height, got $vertical" }
        for ((low, high) in vertical) {
            check(high > low) { "an empty zone $low..$high" }
            for (degrees in listOf(low + 0.01, (low + high) / 2, high - 0.01)) {
                val flight = Flight.of(arrow, eye, Flight.direction(east, Math.toRadians(degrees)), 30, across + 4)
                check(flight.entersBox(box) > 0) { "$degrees inside the zone $low..$high misses the box at $across/$height" }
            }
            val outside = Flight.of(arrow, eye, Flight.direction(east, Math.toRadians(high + 1.5)), 30, across + 4)
            check(outside.entersBox(box) < 0 || high + 1.5 > vertical.last().first) { "the zone $low..$high ends before the shots stop landing" }
        }
        check(horizontal.size == 1 && horizontal[0].first < 0 && horizontal[0].second > 0) { "facing the target, the turn zone should span both sides: $horizontal" }
    }
    check(Aiming.solutions(arrow, eye, east, 200.0, listOf(64.0), 30, 204.0).isEmpty()) { "a target beyond reach got an angle" }
    val straight = Flight.of(arrow, eye, east, 30, 30.0)
    check(straight.heightAt(eye, 30.0)!! < 64.0 - 4) { "gravity does not pull the arrow down" }
    val physics = StandardPhysicsConfig.CODEC.decode(BsonDocument.parse("""{"Gravity": 15, "TerminalVelocityAir": 50}"""), ExtraInfo.THREAD_LOCAL.get())!!
    val falling = Flight.fly(Body.standard(physics, body), Launch(Vector3d(0.0, 400.0, 0.0), Vector3d(0.0, -1.0, 0.0)), 30, 1000.0)
    val last = falling.points.takeLast(2)
    val speed = (last[0].y - last[1].y) * 30
    val freeFall = 15.0 * (falling.points.size - 2) / 30
    check(speed < freeFall * 0.98 && speed > freeFall * 0.5 && speed < 50.5) { "air drag looks wrong: $speed blocks/s against free fall $freeFall" }
    val flat = Flight.fly(Body.standard(physics, body), Launch(Vector3d(0.0, 64.0, 0.0), Vector3d(30.0, 0.0, 0.0)), 30, 20.0)
    check(flat.points[1].y == 64.0 && flat.points[2].y < 64.0) { "gravity should start on the second tick, as in the engine: ${flat.points.take(3)}" }
    val fused = Flight.fly(Body.standard(physics, body), Launch(Vector3d(0.0, 64.0, 0.0), Vector3d(10.0, 5.0, 0.0)), 30, 500.0, 0.5f)
    check(fused.points.size == 16 && fused.landing?.struck == null) { "a half-second fuse should end the flight after 15 ticks: ${fused.points.size}" }
}

private fun features() {
    check(Feature.of("target_reticle") == Feature.TARGET_RETICLE && Feature.of("aim") == Feature.AIM && Feature.of("nope") == null)
    check(Parts.named("all") == Parts.entries && Parts.named("section.health") == Section.HEALTH.features && Parts.named("section.nope") == null)
    val look = Preset.VIVID.look().apply { damage.merge = Merge.BOTH; reticle.onTarget = OnTarget.OWN; highlight.boxesOn = BoxesOn.NEARBY; aim.arc = true }
    Feature.entries.forEach { it.restrict(look) }
    check(look.damageNumbers == Show.GAME && look.healthBar == Show.GAME && look.damage.merge == Merge.OFF && look.damage.rules.isEmpty())
    check(!look.health.showName && !look.health.showEffects && !look.highlight.enabled && look.highlight.boxesOn == BoxesOn.TARGET)
    check(!look.reticle.enabled && look.reticle.onTarget == OnTarget.OFF && !look.aim.enabled && !look.aim.arc && !look.zoom.enabled && !look.heal.enabled)
    val server = ServerLooks().apply { disabled = setOf("aim", "nearbyboxes", "barplacement", "someaddon"); locked = setOf("targetname", "aim", "sharing", "otheraddon") }
    server.clean()
    check(server.disabled == setOf("aim", "nearbyboxes", "someaddon") && server.locked == setOf("targetname", "otheraddon")) {
        "a rule a part does not allow is dropped, and parts of addons not loaded yet are kept"
    }
    val stored = ServerLooks.CODEC.read(ServerLooks.CODEC.document(server))
    check(stored.disabled == server.disabled && stored.locked == server.locked)
    check(Crity.allowed(look) === look) { "with nothing switched off a look is used as it is" }
    val ui = UICommandBuilder()
    PanelView.row(ui, UIEventBuilder(), "#Fields", 0, Field.off<Look>(Feature.MERGE_HITS), "", "field", "off", 1)
    check(ui.commands.any { it.selector == "#Fields[0] #Label.Text" } && ui.commands.any { it.text?.contains("FieldOff.ui") == true || it.data?.contains("FieldOff.ui") == true })
    locks()
    owners()
}

private fun locks() {
    val server = Preset.VIVID.look().apply { damage.merge = Merge.BOTH; reticle.enabled = true; reticle.onTarget = OnTarget.OWN; aim.arc = false }
    val player = Look().apply { damage.merge = Merge.TOTAL; damage.color = "#010203"; health.showName = false; health.color = "#020304"; aim.gap = 12 }
    val numbers = Parts.lock(player, server, setOf(Feature.DAMAGE_NUMBERS))
    check(numbers.damage.color == server.damage.color && numbers.damage.merge == Merge.TOTAL && numbers.damage.rules.size == player.damage.rules.size)
    check(player.damage.color == "#010203") { "locking works on a copy" }
    val named = Parts.lock(player, server, setOf(Feature.TARGET_NAME))
    check(named.health.showName == server.health.showName && named.health.color == "#020304")
    val tapes = Parts.lock(player, server, setOf(Feature.AIM))
    check(tapes.aim.gap == server.aim.gap && tapes.aim.arc)
    check(Parts.lock(Look().apply { damage.merge = Merge.TOTAL; reticle.target.size = 30 }, server, Feature.entries.toSet()).sameAs(server)) {
        "locking every part leaves nothing of the player's own look"
    }
    check(Feature.entries.filterNot { it.lockable } == listOf(Feature.PRESETS, Feature.SHARING))
    check(Feature.entries.filterNot { it.switchable } == listOf(Feature.BAR_PLACEMENT, Feature.AIM_ZONE))
}

private fun owners() {
    fun leaves(document: BsonDocument, prefix: String = ""): Map<String, BsonValue> = document.entries.flatMap { (key, value) ->
        val path = prefix + key
        if (value.isDocument) leaves(value.asDocument(), "$path.").entries.map { it.toPair() } else listOf(path to value)
    }.toMap()
    val plain = leaves(Look.CODEC.document(Look()))
    for (path in plain.keys) check(Feature.entries.count { it.owns(path) } == 1) { "$path belongs to ${Feature.entries.filter { it.owns(path) }}" }
    for (field in Fields.all) {
        val feature = checkNotNull(field.feature) { "${field.key} is filed under no part" }
        val changed = when (field.kind) {
            Kind.TOGGLE -> listOf((!field.value(Look()).toBoolean()).toString())
            Kind.PICK -> field.picks.filter { it != field.value(Look()) }
            Kind.NUMBER -> listOf(field.min.toString(), field.max.toString())
            Kind.COLOR -> listOf("#123456")
            Kind.TEXT -> listOf(field.value(Look()) + "!")
            Kind.HEADING, Kind.OFF, Kind.LOCKED -> emptyList()
        }.map { value -> Look().also { field.set(it, value); it.clean() } }.firstOrNull { !it.sameAs(Look()) }
        checkNotNull(changed) { "${field.key} changes nothing" }
        val paths = leaves(Look.CODEC.document(changed)).filter { (path, value) -> plain[path] != value }.keys
        check(paths.isNotEmpty() && paths.all(feature::owns)) { "${field.key} under $feature changes $paths" }
    }
}

private fun api() {
    TargetInfo.choose("Mod_Shocked", "Stun")
    check(TargetInfo.icon("Mod_Shocked", null, true) == "Stun") { "a chosen effect icon was not used" }
    TargetInfo.choose("Burn_Tutorial", null)
    check(TargetInfo.icon("Burn_Tutorial", "UI/StatusEffects/Burn.png", true) == null) { "a hidden effect still showed" }
    TargetInfo.forget("Burn_Tutorial")
    TargetInfo.forget("Mod_Shocked")
    check(TargetInfo.icon("Burn_Tutorial", null, true) == "Burn" && TargetInfo.icon("Mod_Shocked", null, true) == null)
    check(runCatching { TargetInfo.choose("Mod_Shocked", "Sparkles") }.isFailure) { "an icon Crity does not have was accepted" }
    val server = ServerLooks()
    val sharing = Sharing({ server }) {}
    val player = UUID.randomUUID()
    check(sharing.offer("ModPvp", Look(), true) && server.shared.getValue("ModPvp").featured)
    check(!sharing.share("ModPvp", Look(), player, false, 0).done) { "a player took over a look a mod offers" }
    check(sharing.share("Mine", Look(), player, false, 0).done && !sharing.offer("Mine", Look(), false)) { "a mod replaced a player's look" }
    check(!sharing.withdraw("Mine") && sharing.withdraw("ModPvp") && "ModPvp" !in server.shared)
    val english = Files.readString(RESOURCES.resolve("Server/Languages/en-US/server.lang"))
    for (refusal in Refusal.entries) check("\n" + refusal.key.removePrefix("server.") + " =" in "\n" + english) { "no text for ${refusal.key}" }
}

private fun sharing() {
    val server = ServerLooks()
    var saves = 0
    val sharing = Sharing({ server }) { saves++ }
    val alice = UUID.randomUUID()
    val bob = UUID.randomUUID()
    val look = Look()
    check(!sharing.share("bad name", look, alice, false, 0).done)
    check(sharing.share("pvp", look, alice, false, 0).done && saves == 1)
    check(!sharing.share("pvp2", look, alice, false, 1_000).done) { "a second share inside the wait went through" }
    check(sharing.share("pvp", look, alice, false, 31_000).done) { "the author could not update their own look" }
    check(!sharing.share("pvp", look, bob, false, 0).done) { "another player took over a shared name" }
    check(sharing.share("a2", look, alice, false, 62_000).done && sharing.share("a3", look, alice, false, 93_000).done)
    check(!sharing.share("a4", look, alice, false, 124_000).done) { "a player shared more than ${server.mostPerPlayer} looks" }
    check(sharing.share("a4", look, alice, true, 124_000).done) { "an admin was held to the player limit" }
    server.mostShared = server.shared.size
    check(!sharing.share("b1", look, bob, false, 0).done) { "the server went over its shared look limit" }
    check(!sharing.remove("pvp", bob, false).done && server.shared.containsKey("pvp"))
    check(sharing.remove("pvp", alice, false).done && !server.shared.containsKey("pvp"))
    check(sharing.remove("a2", bob, true).done && !sharing.remove("missing", alice, true).done)
    val stored = ServerLooks.CODEC.read(ServerLooks.CODEC.document(server))
    check(stored.shared.keys == server.shared.keys && stored.shared.values.all { it.owner == alice.toString() })
    check(stored.mostShared == server.mostShared && stored.shareWaitSeconds == 30)
    val crowded = ServerLooks().apply {
        mostShared = 2
        shared = (1..5).associateTo(LinkedHashMap()) { "n$it" to SharedLook(alice.toString(), Look()) }
        shared["bad name"] = SharedLook()
    }
    check(ServerLooks.CODEC.read(ServerLooks.CODEC.document(crowded)).shared.keys == setOf("n1", "n2", "n3", "n4", "n5")) { "a lower limit removed looks already shared" }
    check(sharing.toggleFeatured("a4").done && sharing.listed().first().first == "a4" && !sharing.toggleFeatured("missing").done)
    check(ServerLooks.CODEC.read(ServerLooks.CODEC.document(server)).shared.getValue("a4").featured)
    check(sharing.toggleFeatured("a4").done && !server.shared.getValue("a4").featured)
    server.limits = SharingLimits(-5, 999, 99_999)
    check(server.mostShared == 0 && server.mostPerPlayer == SharingLimits.MOST_PER_PLAYER && server.shareWaitSeconds == SharingLimits.LONGEST_WAIT)
    server.limits = SharingLimits(50, 0, 0)
    check(!sharing.share("c1", look, bob, false, 999_000).done && sharing.share("c1", look, bob, true, 999_000).done) { "0 per player must leave sharing to admins" }
}

private val SELECTOR_ID = Regex("^#([A-Za-z0-9]+)")

private fun screens() {
    val folder = RESOURCES.resolve("Common/UI/Custom/Crity")
    val documents = Files.walk(folder).filter { it.toString().endsWith(".ui") }.map(Files::readString).toList().joinToString("\n")
    val known = Regex("#([A-Za-z0-9]+)").findAll(documents).map { it.groupValues[1] }.toMutableSet()
    val touched = mutableListOf<String>()
    fun take(ui: UICommandBuilder) {
        for (command in ui.commands) {
            for (markup in listOfNotNull(command.data, command.text)) Regex("#([A-Za-z0-9]+)\\s*\\{").findAll(markup).forEach { known += it.groupValues[1] }
            check(command.data != EMPTY_MESSAGE) { "\"${command.selector}\" is set to an empty message, which the client cannot read" }
            command.selector?.let(touched::add)
        }
    }
    val events = UIEventBuilder()
    PanelView.bindPage(events)
    val looks = Preset.entries.map { it.look() } + Look().apply { reticle.enabled = true; reticle.onTarget = OnTarget.OWN; damage.merge = Merge.BOTH } +
        Look().apply { damageNumbers = Show.GAME; healthBar = Show.HIDDEN; highlight.enabled = false; reticle.enabled = true; zoom.enabled = false }
    for (look in looks) for (tab in Tab.entries) for (slot in ReticleSlot.entries) for (shared in listOf(emptyList(), listOf("pvp" to SharedLook(), "build" to SharedLook()))) {
        val ui = UICommandBuilder()
        PanelView.section(ui, tab, slot, look, shared, shared.isEmpty(), shared.isNotEmpty())
        if (tab == Tab.SERVER) PanelView.server(ui, events, 1)
        Fields.of(tab, slot, look, false).forEachIndexed { index, field -> PanelView.row(ui, events, "#Fields", index, field, field.value(look), "field", field.key, 1) }
        PanelView.preview(ui, look, tab)
        var shown = 0
        for (elapsed in 0L..6_000L step PreviewTarget.FRAME_MS) shown = PanelView.frame(ui, look, tab, elapsed, shown)
        take(ui)
    }
    for (selector in touched + events.events.mapNotNull { it.selector }) {
        val parts = selector.split(' ')
        for ((index, part) in parts.withIndex()) {
            val id = SELECTOR_ID.find(part)?.groupValues?.get(1)
            check(id != null && part.removePrefix("#$id").let { rest -> rest.isEmpty() || rest.startsWith(".") && index == parts.lastIndex || rest.matches(Regex("\\[\\d+](\\..+)?")) }) { "bad selector \"$selector\"" }
            check(id in known) { "\"$selector\" touches #$id, which no document or appended markup has" }
        }
    }
}

private fun presets() {
    val looks = Preset.entries.map { it.look() }
    check(looks.first().sameAs(Look()))
    for (i in looks.indices) for (j in i + 1 until looks.size) check(!looks[i].sameAs(looks[j]))
    for (look in looks) check(Look.CODEC.read(Look.CODEC.document(look)).sameAs(look))
    for (tab in listOf(Tab.HEAL, Tab.ZOOM)) check(Fields.of(tab, ReticleSlot.MELEE, Look(), false).isNotEmpty())
}

private fun lang(language: String): Map<String, String> {
    val pairs = Files.readAllLines(RESOURCES.resolve("Server/Languages/$language/server.lang")).filter { '=' in it }
        .map { line -> line.substringBefore('=').trim() to line.substringAfter('=').trim() }
    val repeated = pairs.groupingBy { it.first }.eachCount().filterValues { it > 1 }.keys
    check(repeated.isEmpty()) { "$language repeats keys: $repeated" }
    return pairs.toMap()
}

private val LANGUAGES = listOf("en-US", "es-ES", "fr-FR", "pt-BR", "ru-RU", "tr-TR", "uk-UA", "zh-CN")
private val PLACEHOLDER = Regex("\\{[a-z]+}")

private fun commands() {
    CrityCommand()
}

private fun translations() {
    val english = lang("en-US")
    for (language in LANGUAGES) {
        val texts = lang(language)
        check(texts.keys == english.keys) { "$language keys differ: ${(texts.keys - english.keys) + (english.keys - texts.keys)}" }
        for ((key, text) in texts) {
            check(text.isNotBlank()) { "$language $key is empty" }
            check(PLACEHOLDER.findAll(text).map { it.value }.toSet() == PLACEHOLDER.findAll(english.getValue(key)).map { it.value }.toSet()) {
                "$language $key changes the placeholders"
            }
        }
    }
    val shipped = Files.list(RESOURCES.resolve("Server/Languages")).map { it.fileName.toString() }.toList().toSet()
    check(shipped == LANGUAGES.toSet()) { "languages on disk: $shipped" }
    val needed = mutableSetOf<String>()
    val fields: List<Field<*>> = Fields.all + Fields.rule + Fields.limits
    for (field in fields) {
        needed += field.label.removePrefix("server.")
        if (field.hint) needed += field.hintKey.removePrefix("server.")
        field.picks.forEach { needed += field.pickLabel(it).removePrefix("server.") }
    }
    for (tab in Tab.entries) needed += listOf("crity.tab.${tab.key.lowercase()}") + if (tab == Tab.RETICLE) emptyList() else listOf("crity.tab.${tab.key.lowercase()}.hint")
    for (preset in Preset.entries) needed += "crity.preset.${preset.name.lowercase()}"
    for (feature in Feature.entries) needed += "crity.feature.${feature.key}"
    for (section in Section.entries) needed += "crity.section.${section.key}"
    val sources = Files.walk(Path.of("src/main/kotlin")).filter { it.toString().endsWith(".kt") }.map(Files::readString).toList().joinToString("\n")
    needed += Regex("\"server\\.(crity\\.[A-Za-z.]+[A-Za-z])\"").findAll(sources).map { it.groupValues[1] }
    val missing = needed - english.keys
    check(missing.isEmpty()) { "missing translations: $missing" }
    val staticTexts = Files.walk(RESOURCES.resolve("Common/UI/Custom/Crity")).filter { it.toString().endsWith(".ui") && "%server." in Files.readString(it) }.toList()
    check(staticTexts.isEmpty()) { "texts written into .ui show in English before the client gets its language; set them from code: $staticTexts" }
    val textless = Files.walk(RESOURCES.resolve("Common/UI/Custom/Crity")).filter { it.toString().endsWith(".ui") }.toList().flatMap { file ->
        Files.readAllLines(file).filter { TEXT_TEMPLATE.containsMatchIn(it) && "@Text =" !in it }.map { "${file.fileName}: ${it.trim()}" }
    }
    check(textless.isEmpty()) { "game templates that print @Text fail to parse without it and the client cannot join: $textless" }
}

private val TEXT_TEMPLATE = Regex("""[$]C\.@(\w*TextButton|Title|Subtitle|CheckBoxWithLabel)\b""")

private fun documents() {
    val english = lang("en-US").keys
    val folder = RESOURCES.resolve("Common/UI/Custom/Crity")
    for (kind in Kind.entries) {
        val name = "Field${kind.name.lowercase().replaceFirstChar { it.uppercaseChar() }}.ui"
        check(Files.exists(folder.resolve(name))) { "no $name for $kind fields" }
    }
    val sources = Files.walk(Path.of("src/main/kotlin")).filter { it.toString().endsWith(".kt") }.map(Files::readString).toList().joinToString("\n")
    val ids = Files.walk(folder).filter { it.toString().endsWith(".ui") }.map(Files::readString).toList().joinToString("\n")
        .let { text -> Regex("#([A-Za-z0-9]+)").findAll(text).map { it.groupValues[1] }.toSet() } +
        Regex("#([A-Za-z0-9]+)\\s*\\{").findAll(sources).map { it.groupValues[1] }.toSet()
    val panel = listOf("SettingsPage.kt", "PanelView.kt").map { Files.readString(Path.of("src/main/kotlin/com/yetazero/crity/panel/$it")) }.joinToString("\n")
    val used = Regex("\"#([A-Za-z]+)[.\" ]").findAll(panel).map { it.groupValues[1] }.toSet()
    val missing = used.filterNot { id -> id in ids || ids.any { it.startsWith(id) && it.drop(id.length).all(Char::isDigit) } }
    check(missing.isEmpty()) { "the panel touches elements that no menu document has: $missing" }
    for (document in Regex("\"Crity/([A-Za-z]+\\.ui)\"").findAll(sources).map { it.groupValues[1] }) {
        check(Files.exists(folder.resolve(document))) { "code appends missing Crity/$document" }
    }
    Files.walk(folder).filter { it.toString().endsWith(".ui") }.forEach { file ->
        val text = Files.readString(file)
        check(text.count { it == '{' } == text.count { it == '}' } && text.count { it == '(' } == text.count { it == ')' }) { "$file" }
        check("Area:" !in text) { "$file uses Area, which the client cannot parse" }
        val keys = Regex("%server\\.([A-Za-z0-9.]+)").findAll(text).map { it.groupValues[1] }.toSet()
        check((keys - english).isEmpty()) { "$file: ${keys - english}" }
        for (texture in Regex("TexturePath: \"([^\"]+)\"").findAll(text).map { it.groupValues[1] }) {
            if (!texture.startsWith("../")) check(Files.exists(file.parent.resolve(texture))) { "$file: $texture" }
        }
    }
}

private fun extensions() {
    check(Fields.all.filter { it.kind == Kind.NUMBER }.all { Fields.pathOf(it) != null }) {
        "number fields that do not map to one setting: ${Fields.all.filter { it.kind == Kind.NUMBER && Fields.pathOf(it) == null }.map { it.key }}"
    }
    check("Health.Length" in Fields.numberPaths && "Reticle.Target.Size" in Fields.numberPaths && "Reticle.Melee.Size" in Fields.numberPaths)
    val limited = Look.CODEC.document(Look().apply { health.length = 1000; highlight.brightness = 0.1f })
    Limits.clamp(limited, mapOf("Health.Length" to Limit(100.0, 400.0), "Highlight.Brightness" to Limit(0.5, 1.0), "Nope.Missing" to Limit(0.0, 1.0)))
    val clamped = Look.CODEC.read(limited)
    check(clamped.health.length == 400 && clamped.highlight.brightness == 0.5f) { "limits did not clamp: ${clamped.health.length} ${clamped.highlight.brightness}" }
    val field = Fields.all.first { it.key == "length" }.within(100.0, 400.0)
    check(field.min == 100.0 && field.max == 400.0 && Fields.all.first { it.key == "length" }.within(-5.0, 99999.0).max == 1200.0)
    val server = ServerLooks().apply { tuning.mostEffects = 99; tuning.reasonColor = "nope"; numberLimits["Health.Length"] = Limit(100.0, 400.0); numberLimits["bad path!"] = Limit(0.0, 1.0) }
    server.clean()
    check(server.tuning.mostEffects == 16 && server.tuning.reasonColor == "#a8b2bd" && server.numberLimits.keys == setOf("Health.Length"))
    val stored = ServerLooks.CODEC.read(ServerLooks.CODEC.document(server))
    check(stored.tuning.mostEffects == 16 && stored.numberLimits.getValue("Health.Length").max == 400.0)

    ReticleShapes.choices.add("check:star", "server.crity.pick.reticleshape.star", ReticleShapes.choices["STAR"].value)
    val drawn = ReticleDesign().apply { shape = "check:star" }
    check(ReticleDrawing.markup(drawn) == ReticleDrawing.markup(ReticleDesign().apply { shape = ReticleShape.STAR.name })) { "a shape added by a mod is not drawn" }
    check(ReticleDrawing.markup(ReticleDesign().apply { shape = "gone:mod" }) == ReticleDrawing.markup(ReticleDesign())) {
        "a shape of a missing mod should fall back to the cross"
    }
    check(Look().apply { reticle.melee.shape = "gone:mod" }.clean().reticle.melee.shape == "gone:mod") { "a shape of a mod not loaded yet was dropped" }
    BarSkins.choices.add("check:thin", "server.crity.pick.barstyle.slim", BarSkin(inset = 0, thickest = 3, segmented = true))
    check(HealthLayout(Look().health.apply { style = "check:thin"; thickness = 40 }).markup().isNotEmpty())
    check(Fields.of(Tab.HEALTH, ReticleSlot.MELEE, Look().apply { health.style = "check:thin" }, false).any { it.key == "segments" })

    val rule = ColorRule().apply { id = "kills"; tag = HitTags.KILL; text = "KO {amount}" }
    val damage = DamageLook().apply { rules = listOf(rule) }
    check(DamageText.label(Hit(30f, 0.1f, tags = setOf(HitTags.KILL)), damage)?.text == "KO 30" && DamageText.label(Hit(30f, 0.1f), damage)?.text != "KO 30")
    HitTags.choices.add("check:boss", "server.crity.tag.kill", Unit)
    check(Fields.rule.first { it.key == "ruleTag" }.picks.containsAll(listOf("", HitTags.KILL, "check:boss")))

    @Suppress("UNCHECKED_CAST")
    val nobody = Ref::class.java.getConstructor(Store::class.java).newInstance(null) as Ref<EntityStore>
    val context = TextContext(nobody, nobody, CrityTextEvent.Kind.HIT, null, 12f, "en-US")
    var asked = 0
    check(Placeholders.fill("{amount} plain", { asked++; context }) == "{amount} plain" && asked == 0) { "placeholders ran with none added" }
    Placeholders.add("checkName", TextPlaceholder { "Boss" })
    check(Placeholders.fill("{amount} on {checkName} {unknown}", { asked++; context }) == "{amount} on Boss {unknown}" && asked == 1)
    check(runCatching { Placeholders.add("amount", TextPlaceholder { "" }) }.isFailure) { "a mod replaced a built-in placeholder" }
    check(cleanText("{amount} on {checkName}", "x") == "{amount} on {checkName}")

    val addon = CrityAddon("checkmod", "server.crity.tab.addons")
        .toggle("loud", "server.crity.field.heal", true)
        .number("scale", "server.crity.field.length", 0.5, 3.0, 0.5, 1.0)
        .color("tint", "server.crity.field.barColor", "#FF0000")
        .choice("mode", "server.crity.field.merge", mapOf("a" to "server.crity.pick.merge.off", "b" to "server.crity.pick.merge.both"), "a")
        .text("note", "server.crity.field.damageText", "hi")
    check(runCatching { CrityAddon("Bad Id", "x") }.isFailure && runCatching { addon.toggle("loud", "x", false) }.isFailure)
    Addons.add(addon)
    check(runCatching { Addons.add(CrityAddon("checkmod", "x")) }.isFailure && runCatching { Addons.add(CrityAddon("aim", "x")) }.isFailure) { "an addon took a taken id" }
    val look = Look()
    check(Addons.value(look, addon, "scale") == "1" && Addons.value(look, addon, "tint") == "#ff0000" && Addons.value(look, addon, "loud") == "true")
    Addons.put(look, addon, "scale", "9")
    Addons.put(look, addon, "mode", "zzz")
    Addons.put(look, addon, "note", "bye")
    check(Addons.value(look, addon, "scale") == "3" && Addons.value(look, addon, "mode") == "a" && Addons.value(look, addon, "note") == "bye")
    val kept = Look.CODEC.read(Look.CODEC.document(look))
    check(Addons.value(kept, addon, "scale") == "3" && Addons.value(kept, addon, "note") == "bye") { "addon settings were not saved with the look" }
    look.extra = look.extra + ("other" to mapOf("x" to "y".repeat(400)))
    check("x" !in look.clean().extra.getValue("other")) { "an overlong addon value was kept" }
    val fields = Fields.of(Tab.ADDONS, ReticleSlot.MELEE, look, true)
    check(fields.first().kind == Kind.HEADING && fields.map { it.key }.containsAll(listOf("addon.checkmod.scale", "addon.checkmod.mode")))
    fields.first { it.key == "addon.checkmod.scale" }.set(look, "2.5")
    check(Addons.value(look, addon, "scale") == "2.5")
    check(addon.part in Parts.entries && Parts.of("checkmod") == addon.part && addon.part in Section.ADDONS.features && addon.part in Tab.ADDONS.features)
    val locked = Parts.lock(look, Look(), listOf(addon.part))
    check(Addons.value(locked, addon, "scale") == "1") { "locking an addon did not use the server's values" }
    val switchedOff = look.copy().also(addon.part::restrict)
    check(Addons.value(switchedOff, addon, "scale") == "1" && "checkmod" !in switchedOff.extra)
    val ui = UICommandBuilder()
    fields.forEachIndexed { index, each -> PanelView.row(ui, UIEventBuilder(), "#Fields", index, each, each.value(look), "field", each.key, 1) }
    check(ui.commands.any { it.data?.contains("FieldHeading.ui") == true || it.text?.contains("FieldHeading.ui") == true })

    Styles.choices.add("check:mine", "server.crity.preset.classic") { Look().apply { aim.gap = 77 } }
    check(Styles.look("check:mine").aim.gap == 77 && Styles.look("gone").sameAs(Styles.look(Styles.FIRST)))
    EffectIcons.choices.add("check:spark", "server.crity.field.effectStun", "Crity/Effects/Stun.ui")
    TargetInfo.choose("Mod_Spark", "check:spark")
    check(TargetInfo.icon("Mod_Spark", null, true) == "check:spark")
    TargetInfo.forget("Mod_Spark")
    TextAnimations.choices.add("CheckRise", "server.crity.pick.animation.rise", Unit)
    check(Fields.all.first { it.key == "animation" }.picks.contains("CheckRise"))
}

private fun abuse() {
    val budget = Budget(60, 30)
    check((1..60).all { budget.take(1_000) } && !budget.take(1_000)) { "a burst past the budget is refused" }
    check(budget.take(1_034) && !budget.take(1_034)) { "the budget refills at its rate" }
    check((1..100).count { budget.take(5_000) } == 60) { "a long pause refills no more than the budget" }
    check(PageEvent().apply { text = "x".repeat(257) }.tooLong() && !PageEvent().apply { text = "x".repeat(256) }.tooLong())
    Watch.forgive()
    var after = false
    Watch.guard(Module.PANEL) { error("broken on purpose") }
    Watch.guard(Module.PANEL) { after = true }
    check(after && Watch.troubles()[Module.PANEL]?.count == 1L && Watch.troubles()[Module.PANEL]?.last?.contains("broken on purpose") == true)
    Watch.forgive()
    val huge = Look().apply {
        highlight.mostBoxes = 100_000
        highlight.boxRange = 100_000
        aim.range = 100_000
        damage.text = "{amount}" + "x".repeat(10_000)
        damage.rules = (1..10_000).map { ColorRule("r$it", "#ffffff") }
        reticle.melee.size = Int.MAX_VALUE
        health.length = Int.MIN_VALUE
    }.clean()
    check(huge.highlight.mostBoxes == HighlightLook.MOST_BOXES && huge.highlight.boxRange == HighlightLook.MOST_BOX_RANGE && huge.aim.range == 256)
    check(huge.damage.text == "{amount}" && huge.damage.rules.size == DamageLook.MAX_RULES && huge.reticle.melee.size == 40 && huge.health.length == 80)
}

