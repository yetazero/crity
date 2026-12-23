package com.yetazero.crity.panel

import com.yetazero.crity.panel.Field.Companion.color
import com.yetazero.crity.panel.Field.Companion.decimal
import com.yetazero.crity.panel.Field.Companion.pick
import com.yetazero.crity.panel.Field.Companion.text
import com.yetazero.crity.panel.Field.Companion.toggle
import com.yetazero.crity.panel.Field.Companion.whole
import com.yetazero.crity.api.CrityAddon
import com.yetazero.crity.damage.HitTags
import com.yetazero.crity.damage.TextAnimations
import com.yetazero.crity.health.BarSkins
import com.yetazero.crity.health.EffectIcons
import com.yetazero.crity.reticle.ReticleShapes
import com.yetazero.crity.settings.Addons
import com.yetazero.crity.settings.AimEdge
import com.yetazero.crity.settings.AimSide
import com.yetazero.crity.settings.BoxesOn
import com.yetazero.crity.settings.CenterShape
import com.yetazero.crity.settings.ColorRule
import com.yetazero.crity.settings.HighlightLook
import com.yetazero.crity.settings.HighlightStyle
import com.yetazero.crity.settings.SharingLimits
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.Feature
import com.yetazero.crity.settings.Limits
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.Merge
import com.yetazero.crity.settings.OnTarget
import com.yetazero.crity.settings.Orientation
import com.yetazero.crity.settings.Placement
import com.yetazero.crity.settings.ReticleDesign
import com.yetazero.crity.settings.ReticlePick
import com.yetazero.crity.settings.Part
import com.yetazero.crity.settings.Rule
import com.yetazero.crity.settings.Section
import com.yetazero.crity.settings.Show
import com.yetazero.crity.settings.cleanColor
import com.yetazero.crity.settings.cleanText
import com.yetazero.crity.settings.document
import com.yetazero.crity.zoom.Zooms

enum class ReticleSlot(val feature: Feature) {
    MELEE(Feature.RETICLE), RANGED(Feature.RANGED_RETICLE), TARGET(Feature.TARGET_RETICLE);

    fun shown(look: Look) = if (this == TARGET && (look.reticle.onTarget != OnTarget.OWN || !Crity.enabled(Feature.TARGET_RETICLE))) MELEE else this
}

enum class Tab(val key: String, val base: Feature?, private val section: Section?) {
    DAMAGE("Damage", Feature.DAMAGE_NUMBERS, null),
    RULES("Rules", Feature.DAMAGE_NUMBERS, null),
    HEAL("Heal", Feature.HEAL_NUMBERS, Section.HEAL),
    HEALTH("Health", Feature.HEALTH_BAR, Section.HEALTH),
    HIGHLIGHT("Highlight", Feature.HIGHLIGHT, Section.HIGHLIGHT),
    RETICLE("Reticle", Feature.RETICLE, Section.RETICLE),
    AIM("Aim", null, Section.AIM),
    ZOOM("Zoom", Feature.ZOOM, Section.ZOOM),
    ADDONS("Addons", null, Section.ADDONS),
    STYLES("Styles", null, Section.STYLES),
    SERVER("Server", null, null);

    val features: List<Part> get() = when (this) {
        DAMAGE -> Section.DAMAGE.features - Feature.COLOR_RULES
        RULES -> listOf(Feature.COLOR_RULES)
        else -> section?.features ?: emptyList()
    }
}

object Fields {
    private fun List<Field<Look>>.whenShown(test: (Look) -> Boolean) = map { it.whenShown(test) }

    private fun List<Field<Look>>.under(part: Part) = map { it.under(part) }

    private val merging: (Look) -> Boolean = { it.damage.merge != Merge.OFF }

    private val damage: List<Field<Look>> = listOf(
        pick<Look, Show>("damageNumbers", { it.damageNumbers }, { look, value -> look.damageNumbers = value }).under(Feature.DAMAGE_NUMBERS)
    ) + (listOf(
        Field.chosen<Look>("animation", TextAnimations.choices, { it.damage.animation }, { look, value -> look.damage.animation = value }).hinted(),
        color<Look>("damageColor", { it.damage.color }, { look, value -> look.damage.color = cleanColor(value, look.damage.color) }).hinted(),
        text<Look>("damageText", { it.damage.text }, { look, value -> look.damage.text = cleanText(value, look.damage.text) }).hinted(),
    ).under(Feature.DAMAGE_NUMBERS) + listOf(
        toggle<Look>("criticalLabel", { it.damage.criticalLabel }, { look, value -> look.damage.criticalLabel = value }).hinted()
    ).under(Feature.CRITICAL_LABEL) + listOf(
        toggle<Look>("explain", { it.damage.explain }, { look, value -> look.damage.explain = value }).hinted()
    ).under(Feature.EXPLAIN) + listOf(
        toggle<Look>("spread", { it.damage.spread }, { look, value -> look.damage.spread = value }).hinted(),
        decimal<Look>("spreadFrom", -180.0, 180.0, 1.0, { it.damage.spreadFrom }, { look, value -> look.damage.spreadFrom = value }).whenShown { it.damage.spread },
        decimal<Look>("spreadTo", -180.0, 180.0, 1.0, { it.damage.spreadTo }, { look, value -> look.damage.spreadTo = value }).whenShown { it.damage.spread }
    ).under(Feature.DAMAGE_SPREAD) + listOf(
        pick<Look, Merge>("merge", { it.damage.merge }, { look, value -> look.damage.merge = value }).hinted(),
        whole<Look>("mergeTime", 100, 2000, { it.damage.mergeMs }, { look, value -> look.damage.mergeMs = value }).hinted().whenShown(merging),
        toggle<Look>("totalByRule", { it.damage.totalByRule }, { look, value -> look.damage.totalByRule = value }).hinted().whenShown(merging),
        color<Look>("totalColor", { it.damage.totalColor }, { look, value -> look.damage.totalColor = cleanColor(value, look.damage.totalColor) })
            .whenShown { it.damage.merge != Merge.OFF && !it.damage.totalByRule },
        text<Look>("totalText", { it.damage.totalText }, { look, value -> look.damage.totalText = cleanText(value, look.damage.totalText) }).hinted().whenShown(merging),
        decimal<Look>("totalAngle", -180.0, 180.0, 1.0, { it.damage.totalAngle }, { look, value -> look.damage.totalAngle = value }).hinted().whenShown(merging)
    ).under(Feature.MERGE_HITS)).whenShown { it.damageNumbers == Show.CRITY }

    private val health: List<Field<Look>> = listOf(
        pick<Look, Show>("healthBar", { it.healthBar }, { look, value -> look.healthBar = value }).under(Feature.HEALTH_BAR)
    ) + (listOf(
        pick<Look, Placement>("placement", { it.health.placement }, { look, value -> look.health.placement = value }).hinted().under(Feature.BAR_PLACEMENT)
    ) + listOf(
        Field.chosen<Look>("barStyle", BarSkins.choices, { it.health.style }, { look, value -> look.health.style = value }),
        pick<Look, Orientation>("orientation", { it.health.orientation }, { look, value -> look.health.orientation = value }),
        toggle<Look>("reverse", { it.health.reverse }, { look, value -> look.health.reverse = value }).hinted(),
        whole<Look>("length", 80, 1200, { it.health.length }, { look, value -> look.health.length = value }),
        whole<Look>("thickness", 2, 100, { it.health.thickness }, { look, value -> look.health.thickness = value }),
        whole<Look>("segments", 2, 40, { it.health.segments }, { look, value -> look.health.segments = value }).whenShown { BarSkins.choices[it.health.style].value.segmented },
        whole<Look>("padding", 0, 32, { it.health.padding }, { look, value -> look.health.padding = value }),
        color<Look>("barColor", { it.health.color }, { look, value -> look.health.color = cleanColor(value, look.health.color) }),
        color<Look>("emptyColor", { it.health.emptyColor }, { look, value -> look.health.emptyColor = cleanColor(value, look.health.emptyColor) }),
        color<Look>("panelColor", { it.health.panelColor }, { look, value -> look.health.panelColor = cleanColor(value, look.health.panelColor) }),
        decimal<Look>("panelOpacity", 0.0, 1.0, 0.01, { it.health.panelOpacity }, { look, value -> look.health.panelOpacity = value }),
        whole<Look>("visibleFor", 500, 60000, { it.health.visibleMs }, { look, value -> look.health.visibleMs = value }).hinted()
    ).under(Feature.HEALTH_BAR) + listOf(
        toggle<Look>("showText", { it.health.showText }, { look, value -> look.health.showText = value }),
        text<Look>("healthText", { it.health.text }, { look, value -> look.health.text = cleanText(value, look.health.text) }).hinted()
            .whenShown { it.health.showText },
        whole<Look>("textSize", 8, 48, { it.health.textSize }, { look, value -> look.health.textSize = value }).whenShown { it.health.showText },
        color<Look>("textColor", { it.health.textColor }, { look, value -> look.health.textColor = cleanColor(value, look.health.textColor) }).whenShown { it.health.showText }
    ).under(Feature.BAR_TEXT) + listOf(
        toggle<Look>("trail", { it.health.trail }, { look, value -> look.health.trail = value }).hinted(),
        color<Look>("trailColor", { it.health.trailColor }, { look, value -> look.health.trailColor = cleanColor(value, look.health.trailColor) }).whenShown { it.health.trail },
        whole<Look>("trailDelay", 0, 10000, { it.health.trailDelayMs }, { look, value -> look.health.trailDelayMs = value }).whenShown { it.health.trail },
        decimal<Look>("trailSpeed", 0.01, 1.0, 0.01, { it.health.trailSpeed }, { look, value -> look.health.trailSpeed = value }).whenShown { it.health.trail }
    ).under(Feature.DAMAGE_TRAIL) + listOf(
        toggle<Look>("barHeal", { it.health.healShown }, { look, value -> look.health.healShown = value }).hinted(),
        color<Look>("barHealColor", { it.health.healColor }, { look, value -> look.health.healColor = cleanColor(value, look.health.healColor) })
            .whenShown { it.health.healShown }
    ).under(Feature.BAR_HEAL) + listOf(
        toggle<Look>("showName", { it.health.showName }, { look, value -> look.health.showName = value }).hinted(),
        whole<Look>("nameSize", 8, 40, { it.health.nameSize }, { look, value -> look.health.nameSize = value }).whenShown { it.health.showName },
        color<Look>("nameColor", { it.health.nameColor }, { look, value -> look.health.nameColor = cleanColor(value, look.health.nameColor) }).whenShown { it.health.showName }
    ).under(Feature.TARGET_NAME) + listOf(
        toggle<Look>("showEffects", { it.health.showEffects }, { look, value -> look.health.showEffects = value }).hinted(),
        whole<Look>("effectSize", 12, 64, { it.health.effectSize }, { look, value -> look.health.effectSize = value }).whenShown { it.health.showEffects }
    ).under(Feature.TARGET_EFFECTS) + listOf(
        toggle<Look>("effectTimers", { it.health.effectTimers }, { look, value -> look.health.effectTimers = value }).whenShown { it.health.showEffects }
    ).under(Feature.EFFECT_TIMERS)).whenShown { it.healthBar == Show.CRITY }

    private fun effects(): List<Field<Look>> = EffectIcons.choices.all.map { icon ->
        Field<Look>("effect.${icon.id}", Kind.TOGGLE, { it.health.effectShown(icon.id).toString() }, { look, value -> look.health.showEffect(icon.id, value.toBoolean()) },
            labelKey = icon.label).whenShown { it.healthBar == Show.CRITY && it.health.showEffects }.under(Feature.TARGET_EFFECTS)
    }

    val placement: List<Field<Look>> = listOf(
        whole<Look>("x", -4096, 4096, { it.health.x }, { look, value -> look.health.x = value }),
        whole<Look>("y", -4096, 4096, { it.health.y }, { look, value -> look.health.y = value })
    ).under(Feature.BAR_PLACEMENT)

    private val glow: (Look) -> Boolean = { it.highlight.enabled && it.highlight.style == HighlightStyle.GLOW }
    private val boxes: (Look) -> Boolean = { it.highlight.enabled && it.highlight.style == HighlightStyle.BOUNDS }
    private val nearby: (Look) -> Boolean = { boxes(it) && it.highlight.boxesOn == BoxesOn.NEARBY }

    private val highlight: List<Field<Look>> = listOf(
        toggle<Look>("highlight", { it.highlight.enabled }, { look, value -> look.highlight.enabled = value }),
        pick<Look, HighlightStyle>("highlightStyle", { it.highlight.style }, { look, value -> look.highlight.style = value }).whenShown { it.highlight.enabled },
        color<Look>("highlightColor", { it.highlight.color }, { look, value -> look.highlight.color = cleanColor(value, look.highlight.color) }).whenShown { it.highlight.enabled },
        decimal<Look>("brightness", 0.1, 1.0, 0.01, { it.highlight.brightness }, { look, value -> look.highlight.brightness = value }).whenShown { it.highlight.enabled },
        whole<Look>("glowTime", 250, 60000, { it.highlight.glowMs }, { look, value -> look.highlight.glowMs = value }).hinted()
            .whenShown { glow(it) || boxes(it) && it.highlight.boxesOn == BoxesOn.TARGET }
    ).under(Feature.HIGHLIGHT) + listOf(
        decimal<Look>("glowThickness", 0.05, 2.0, 0.05, { it.highlight.thickness }, { look, value -> look.highlight.thickness = value }).whenShown(glow).under(Feature.GLOW),
        toggle<Look>("boxFill", { it.highlight.boxFill }, { look, value -> look.highlight.boxFill = value }).hinted().whenShown(boxes).under(Feature.BOXES)
    ) + listOf(
        pick<Look, BoxesOn>("boxesOn", { it.highlight.boxesOn }, { look, value -> look.highlight.boxesOn = value }).hinted().whenShown(boxes),
        whole<Look>("boxRange", 4, HighlightLook.MOST_BOX_RANGE, { it.highlight.boxRange }, { look, value -> look.highlight.boxRange = value }).whenShown(nearby),
        whole<Look>("mostBoxes", 1, HighlightLook.MOST_BOXES, { it.highlight.mostBoxes }, { look, value -> look.highlight.mostBoxes = value }).whenShown(nearby)
    ).under(Feature.NEARBY_BOXES) + listOf(
        toggle<Look>("ownBox", { it.highlight.ownBox }, { look, value -> look.highlight.ownBox = value }).whenShown(nearby).under(Feature.OWN_BOX)
    )

    private val reticleOn: (Look) -> Boolean = { it.reticle.enabled }

    private val reticleTop: List<Field<Look>> = listOf(
        toggle<Look>("reticle", { it.reticle.enabled }, { look, value -> look.reticle.enabled = value }),
        pick<Look, ReticlePick>("reticlePick", { it.reticle.pick }, { look, value -> look.reticle.pick = value }).hinted().whenShown(reticleOn)
    ).under(Feature.RETICLE) + listOf(
        pick<Look, OnTarget>("onTarget", { it.reticle.onTarget }, { look, value -> look.reticle.onTarget = value }).hinted().whenShown(reticleOn),
        color<Look>("targetColor", { it.reticle.targetColor }, { look, value -> look.reticle.targetColor = cleanColor(value, look.reticle.targetColor) })
            .whenShown { it.reticle.enabled && it.reticle.onTarget == OnTarget.HIGHLIGHT },
        toggle<Look>("reachByWeapon", { it.reticle.reachByWeapon }, { look, value -> look.reticle.reachByWeapon = value }).hinted()
            .whenShown { it.reticle.enabled && it.reticle.onTarget != OnTarget.OFF },
        whole<Look>("meleeReach", 1, 16, { it.reticle.meleeReach }, { look, value -> look.reticle.meleeReach = value }).hinted()
            .whenShown { it.reticle.enabled && it.reticle.onTarget != OnTarget.OFF },
        whole<Look>("rangedReach", 4, 128, { it.reticle.rangedReach }, { look, value -> look.reticle.rangedReach = value })
            .whenShown { it.reticle.enabled && it.reticle.onTarget != OnTarget.OFF }
    ).under(Feature.TARGET_RETICLE)

    private fun design(slot: ReticleSlot): List<Field<Look>> {
        val of: (Look) -> ReticleDesign = {
            when (slot) {
                ReticleSlot.MELEE -> it.reticle.melee
                ReticleSlot.RANGED -> it.reticle.ranged
                ReticleSlot.TARGET -> it.reticle.target
            }
        }
        val outlined: (Look) -> Boolean = { of(it).outline > 0 }
        val centred: (Look) -> Boolean = { of(it).center }
        val switch = toggle<Look>(if (slot == ReticleSlot.RANGED) "rangedDesign" else "meleeDesign", { of(it).enabled }, { look, value -> of(look).enabled = value }).hinted()
        val rest = listOf(
            Field.chosen<Look>("shape", ReticleShapes.choices, { of(it).shape }, { look, value -> of(look).shape = value }),
            color<Look>("reticleColor", { of(it).color }, { look, value -> of(look).color = cleanColor(value, of(look).color) }),
            decimal<Look>("opacity", 0.0, 1.0, 0.01, { of(it).opacity }, { look, value -> of(look).opacity = value }),
            whole<Look>("size", 4, 40, { of(it).size }, { look, value -> of(look).size = value }),
            whole<Look>("armLength", 2, 32, { of(it).armLength }, { look, value -> of(look).armLength = value }),
            whole<Look>("gap", 0, 24, { of(it).gap }, { look, value -> of(look).gap = value }),
            whole<Look>("lineThickness", 1, 8, { of(it).thickness }, { look, value -> of(look).thickness = value }),
            toggle<Look>("roundEnds", { of(it).roundEnds }, { look, value -> of(look).roundEnds = value }),
            whole<Look>("outline", 0, 4, { of(it).outline }, { look, value -> of(look).outline = value }).hinted(),
            color<Look>("outlineColor", { of(it).outlineColor }, { look, value -> of(look).outlineColor = cleanColor(value, of(look).outlineColor) }).whenShown(outlined),
            decimal<Look>("outlineOpacity", 0.0, 1.0, 0.01, { of(it).outlineOpacity }, { look, value -> of(look).outlineOpacity = value }).whenShown(outlined),
            toggle<Look>("center", { of(it).center }, { look, value -> of(look).center = value }),
            pick<Look, CenterShape>("centerShape", { of(it).centerShape }, { look, value -> of(look).centerShape = value }).whenShown(centred),
            color<Look>("centerColor", { of(it).centerColor }, { look, value -> of(look).centerColor = cleanColor(value, of(look).centerColor) }).whenShown(centred),
            whole<Look>("centerSize", 1, 12, { of(it).centerSize }, { look, value -> of(look).centerSize = value }).whenShown(centred),
            decimal<Look>("centerOpacity", 0.0, 1.0, 0.01, { of(it).centerOpacity }, { look, value -> of(look).centerOpacity = value }).whenShown(centred),
            whole<Look>("rotation", 0, 359, { of(it).rotation }, { look, value -> of(look).rotation = value }),
            whole<Look>("width", 50, 150, { of(it).width }, { look, value -> of(look).width = value }),
            whole<Look>("height", 50, 150, { of(it).height }, { look, value -> of(look).height = value }),
            whole<Look>("shiftRight", -24, 24, { of(it).shiftRight }, { look, value -> of(look).shiftRight = value }),
            whole<Look>("shiftDown", -24, 24, { of(it).shiftDown }, { look, value -> of(look).shiftDown = value })
        ).map { field -> field.whenShown { of(it).enabled } }
        return (if (slot == ReticleSlot.TARGET) rest else listOf(switch) + rest).whenShown(reticleOn).under(slot.feature)
    }

    private val healOn: (Look) -> Boolean = { it.heal.enabled }

    private val heal: List<Field<Look>> = listOf(
        toggle<Look>("heal", { it.heal.enabled }, { look, value -> look.heal.enabled = value }).hinted(),
        color<Look>("healColor", { it.heal.color }, { look, value -> look.heal.color = cleanColor(value, look.heal.color) }).whenShown(healOn),
        text<Look>("healText", { it.heal.text }, { look, value -> look.heal.text = cleanText(value, look.heal.text) }).hinted().whenShown(healOn),
        decimal<Look>("healSmallest", 1.0, 100.0, 1.0, { it.heal.smallest }, { look, value -> look.heal.smallest = value }).hinted().whenShown(healOn),
        whole<Look>("healRange", 4, 128, { it.heal.range }, { look, value -> look.heal.range = value }).hinted().whenShown(healOn)
    ).under(Feature.HEAL_NUMBERS)

    private val zoomOn: (Look) -> Boolean = { it.zoom.enabled }

    private val zoom: List<Field<Look>> = listOf(
        toggle<Look>("zoom", { it.zoom.enabled }, { look, value -> look.zoom.enabled = value }).hinted(),
        Field.listed<Look>("zoomStrength", { Zooms.STRENGTHS.map { it.toString() } }, { "server.crity.pick.zoomstrength.$it" },
            { Zooms.nearest(it.zoom.strength).toString() }, { look, value -> look.zoom.strength = value.toFloat() }).hinted().whenShown(zoomOn),
        toggle<Look>("zoomWheel", { it.zoom.onWheel }, { look, value -> look.zoom.onWheel = value }).hinted().whenShown(zoomOn),
        toggle<Look>("zoomWheelAlways", { it.zoom.wheelAlways }, { look, value -> look.zoom.wheelAlways = value }).hinted().whenShown { zoomOn(it) && it.zoom.onWheel },
        toggle<Look>("zoomCrouch", { it.zoom.onCrouch }, { look, value -> look.zoom.onCrouch = value }).hinted().whenShown(zoomOn),
        whole<Look>("tapMs", 150, 800, { it.zoom.tapMs }, { look, value -> look.zoom.tapMs = value }).hinted().whenShown { zoomOn(it) && it.zoom.onCrouch }
    ).under(Feature.ZOOM)

    private val aimOn: (Look) -> Boolean = { it.aim.enabled }
    private val aimOrArc: (Look) -> Boolean = { it.aim.enabled || it.aim.arc }

    private val aim: List<Field<Look>> = listOf(
        toggle<Look>("aim", { it.aim.enabled }, { look, value -> look.aim.enabled = value }).hinted().under(Feature.AIM),
        toggle<Look>("aimVertical", { it.aim.vertical }, { look, value -> look.aim.vertical = value }).whenShown(aimOn).under(Feature.AIM_VERTICAL),
        pick<Look, AimSide>("aimSide", { it.aim.side }, { look, value -> look.aim.side = value }).whenShown { it.aim.enabled && it.aim.vertical }.under(Feature.AIM_VERTICAL),
        toggle<Look>("aimHorizontal", { it.aim.horizontal }, { look, value -> look.aim.horizontal = value }).whenShown(aimOn).under(Feature.AIM_HORIZONTAL),
        pick<Look, AimEdge>("aimEdge", { it.aim.edge }, { look, value -> look.aim.edge = value }).whenShown { it.aim.enabled && it.aim.horizontal }.under(Feature.AIM_HORIZONTAL),
        whole<Look>("aimGap", 0, 600, { it.aim.gap }, { look, value -> look.aim.gap = value }).hinted().whenShown(aimOn).under(Feature.AIM),
        whole<Look>("aimLength", 80, 480, { it.aim.length }, { look, value -> look.aim.length = value }).whenShown(aimOn).under(Feature.AIM),
        color<Look>("aimZoneColor", { it.aim.zoneColor }, { look, value -> look.aim.zoneColor = cleanColor(value, look.aim.zoneColor) }).hinted().whenShown(aimOrArc)
            .under(Feature.AIM_ZONE),
        toggle<Look>("shotArc", { it.aim.arc }, { look, value -> look.aim.arc = value }).hinted().under(Feature.SHOT_ARC),
        whole<Look>("aimRange", 8, 256, { it.aim.range }, { look, value -> look.aim.range = value }).hinted().whenShown(aimOrArc).under(Feature.AIM_ZONE)
    )

    val rule: List<Field<ColorRule>> = listOf(
        toggle<ColorRule>("ruleEnabled", { it.enabled }, { rule, value -> rule.enabled = value }),
        color<ColorRule>("ruleColor", { it.color }, { rule, value -> rule.color = cleanColor(value, rule.color) }),
        text<ColorRule>("ruleText", { it.text }, { rule, value -> rule.text = cleanText(value, rule.text) }).hinted(),
        decimal<ColorRule>("ruleFromRatio", 0.0, 1.0, 0.01, { it.fromRatio }, { rule, value -> rule.fromRatio = value }).hinted(),
        text<ColorRule>("ruleFromAmount", { if (it.fromAmount == 0f) "" else it.fromAmount.toString() },
            { rule, value -> rule.fromAmount = value.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f }).hinted(),
        text<ColorRule>("ruleToAmount", { if (it.toAmount == Float.MAX_VALUE) "" else it.toAmount.toString() },
            { rule, value -> rule.toAmount = value.toFloatOrNull()?.coerceAtLeast(rule.fromAmount) ?: Float.MAX_VALUE }).hinted(),
        text<ColorRule>("ruleCause", { it.cause }, { rule, value -> rule.cause = value.trim().take(128) }).hinted(),
        text<ColorRule>("ruleWeapon", { it.weapon }, { rule, value -> rule.weapon = value.trim().take(128) }).hinted(),
        Field.listed<ColorRule>("ruleTag", { listOf("") + HitTags.choices.ids }, { HitTags.choices.find(it)?.label ?: ANY_TAG }, { it.tag },
            { rule, value -> rule.tag = value }).hinted()
    )

    private fun addon(addon: CrityAddon): List<Field<Look>> = listOf(Field.heading<Look>("addon.${addon.id}", addon.title)) + addon.settings.map { setting ->
        val key = "addon.${addon.id}.${setting.key}"
        val get: (Look) -> String = { Addons.value(it, addon, setting.key) }
        val put: (Look, String) -> Unit = { look, value -> Addons.put(look, addon, setting.key, value) }
        when (setting.kind) {
            CrityAddon.Kind.TOGGLE -> Field(key, Kind.TOGGLE, get, put, labelKey = setting.label)
            CrityAddon.Kind.NUMBER -> Field(key, Kind.NUMBER, get, put, setting.min, setting.max, setting.step, labelKey = setting.label)
            CrityAddon.Kind.COLOR -> Field(key, Kind.COLOR, get, put, labelKey = setting.label)
            CrityAddon.Kind.TEXT -> Field(key, Kind.TEXT, get, put, labelKey = setting.label)
            CrityAddon.Kind.CHOICE -> Field(key, Kind.PICK, get, put, pickIds = { setting.options.map { it.first } },
                pickLabels = { pick -> setting.options.firstOrNull { it.first == pick }?.second ?: pick }, labelKey = setting.label)
        }
    }.map { it.under(addon.part) }

    fun of(tab: Tab, slot: ReticleSlot, look: Look, free: Boolean): List<Field<Look>> {
        if (off(tab, free)) return emptyList()
        val fields = when (tab) {
            Tab.DAMAGE -> damage
            Tab.HEALTH -> health + effects()
            Tab.HIGHLIGHT -> highlight
            Tab.RETICLE -> reticleTop + design(slot.shown(look))
            Tab.HEAL -> heal
            Tab.ZOOM -> zoom
            Tab.AIM -> aim
            Tab.ADDONS -> Addons.all.flatMap(::addon)
            Tab.RULES, Tab.STYLES, Tab.SERVER -> emptyList()
        }.filter { it.shown(look) }
        if (free) return fields
        val closed = tab.features.filter { Crity.rule(it) != Rule.PLAYERS }
        return fields.filter { it.feature !in closed }.map(::limited) + closed.map { if (Crity.enabled(it)) Field.locked(it) else Field.off(it) }
    }

    private fun limited(field: Field<Look>): Field<Look> {
        val limits = Crity.numberLimits
        if (field.kind != Kind.NUMBER || limits.isEmpty()) return field
        val limit = pathOf(field)?.let(limits::get) ?: return field
        return field.within(limit.min, limit.max)
    }

    val numberPaths: Set<String> by lazy { all.filter { it.kind == Kind.NUMBER }.mapNotNullTo(sortedSetOf(), ::pathOf) }

    internal fun pathOf(field: Field<Look>): String? {
        val look = Look()
        val before = Look.CODEC.document(look)
        field.set(look, (if (field.number(look) == field.min) field.max else field.min).toString())
        return Limits.changed(before, Look.CODEC.document(look)).singleOrNull()
    }

    fun off(tab: Tab, free: Boolean): Boolean = !free && tab.base?.let { !Crity.enabled(it) } ?: false

    fun locked(tab: Tab, free: Boolean): Boolean = !free && tab.features.any { it.lockable } && tab.features.filter { it.lockable }.all { Crity.locked(it) }

    fun open(feature: Part, free: Boolean): Boolean = free || Crity.rule(feature) == Rule.PLAYERS

    val limits: List<Field<SharingLimits>> = listOf(
        whole<SharingLimits>("shareMost", 0, SharingLimits.MOST, { it.most }, { limits, value -> limits.most = value }).hinted(),
        whole<SharingLimits>("sharePerPlayer", 0, SharingLimits.MOST_PER_PLAYER, { it.perPlayer }, { limits, value -> limits.perPlayer = value }).hinted(),
        whole<SharingLimits>("shareWait", 0, SharingLimits.LONGEST_WAIT, { it.waitSeconds }, { limits, value -> limits.waitSeconds = value }).hinted()
    )

    val all: List<Field<Look>> get() = damage + health + effects() + placement + highlight + reticleTop + ReticleSlot.entries.flatMap(::design) + heal + zoom + aim

    private const val ANY_TAG = "server.crity.pick.ruletag.any"
}

