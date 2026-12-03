package com.yetazero.crity.settings

import org.bson.BsonDocument
import java.util.Locale

enum class Section {
    DAMAGE, HEAL, HEALTH, HIGHLIGHT, RETICLE, AIM, ZOOM, STYLES;

    val key: String get() = name.lowercase(Locale.ROOT)

    val features: List<Feature> get() = Feature.entries.filter { it.section == this }

    companion object {
        fun of(key: String): Section? = entries.firstOrNull { it.key == key.lowercase(Locale.ROOT) }
    }
}

enum class Rule { PLAYERS, SERVER, OFF }

enum class Feature(val section: Section, private val settings: List<String>, private val off: ((Look) -> Unit)?) {
    DAMAGE_NUMBERS(Section.DAMAGE, listOf("DamageNumbers", "Damage.Animation", "Damage.Color", "Damage.Text"),
        { if (it.damageNumbers == Show.CRITY) it.damageNumbers = Show.GAME }),
    CRITICAL_LABEL(Section.DAMAGE, listOf("Damage.CriticalLabel"), { it.damage.criticalLabel = false }),
    DAMAGE_SPREAD(Section.DAMAGE, listOf("Damage.Spread", "Damage.SpreadFrom", "Damage.SpreadTo"), { it.damage.spread = false }),
    MERGE_HITS(Section.DAMAGE, listOf("Damage.Merge", "Damage.MergeMs", "Damage.TotalByRule", "Damage.TotalColor", "Damage.TotalText", "Damage.TotalAngle"),
        { it.damage.merge = Merge.OFF }),
    COLOR_RULES(Section.DAMAGE, listOf("Damage.Rules"), { it.damage.rules = emptyList() }),
    HEAL_NUMBERS(Section.HEAL, listOf("Heal"), { it.heal.enabled = false }),
    HEALTH_BAR(Section.HEALTH, listOf("HealthBar", "Health.Style", "Health.Orientation", "Health.Reverse", "Health.Length", "Health.Thickness",
        "Health.Segments", "Health.Padding", "Health.Color", "Health.EmptyColor", "Health.PanelColor", "Health.PanelOpacity", "Health.VisibleMs"),
        { if (it.healthBar == Show.CRITY) it.healthBar = Show.GAME }),
    BAR_PLACEMENT(Section.HEALTH, listOf("Health.Placement", "Health.X", "Health.Y"), null),
    BAR_TEXT(Section.HEALTH, listOf("Health.ShowText", "Health.Text", "Health.TextSize", "Health.TextColor"), { it.health.showText = false }),
    DAMAGE_TRAIL(Section.HEALTH, listOf("Health.Trail", "Health.TrailColor", "Health.TrailDelayMs", "Health.TrailSpeed"), { it.health.trail = false }),
    BAR_HEAL(Section.HEALTH, listOf("Health.HealShown", "Health.HealColor"), { it.health.healShown = false }),
    TARGET_NAME(Section.HEALTH, listOf("Health.ShowName", "Health.NameSize", "Health.NameColor"), { it.health.showName = false }),
    TARGET_EFFECTS(Section.HEALTH, listOf("Health.ShowEffects", "Health.EffectSize", "Health.HiddenEffects"), { it.health.showEffects = false }),
    EFFECT_TIMERS(Section.HEALTH, listOf("Health.EffectTimers"), { it.health.effectTimers = false }),
    HIGHLIGHT(Section.HIGHLIGHT, listOf("Highlight.Enabled", "Highlight.Style", "Highlight.Color", "Highlight.Brightness", "Highlight.GlowMs"),
        { it.highlight.enabled = false }),
    GLOW(Section.HIGHLIGHT, listOf("Highlight.Thickness"), { if (it.highlight.style == HighlightStyle.GLOW) it.highlight.enabled = false }),
    BOXES(Section.HIGHLIGHT, listOf("Highlight.BoxFill"), { if (it.highlight.style == HighlightStyle.BOUNDS) it.highlight.enabled = false }),
    NEARBY_BOXES(Section.HIGHLIGHT, listOf("Highlight.BoxesOn", "Highlight.BoxRange", "Highlight.MostBoxes"), { it.highlight.boxesOn = BoxesOn.TARGET }),
    OWN_BOX(Section.HIGHLIGHT, listOf("Highlight.OwnBox"), { it.highlight.ownBox = false }),
    RETICLE(Section.RETICLE, listOf("Reticle.Enabled", "Reticle.Pick", "Reticle.Melee"), { it.reticle.enabled = false }),
    RANGED_RETICLE(Section.RETICLE, listOf("Reticle.Ranged"), { it.reticle.pick = ReticlePick.MELEE }),
    TARGET_RETICLE(Section.RETICLE, listOf("Reticle.OnTarget", "Reticle.TargetColor", "Reticle.Target", "Reticle.ReachByWeapon", "Reticle.MeleeReach",
        "Reticle.RangedReach"), { it.reticle.onTarget = OnTarget.OFF }),
    AIM(Section.AIM, listOf("Aim.Enabled", "Aim.Gap", "Aim.Length"), { it.aim.enabled = false }),
    AIM_VERTICAL(Section.AIM, listOf("Aim.Vertical", "Aim.VerticalSide"), { it.aim.vertical = false }),
    AIM_HORIZONTAL(Section.AIM, listOf("Aim.Horizontal", "Aim.HorizontalEdge"), { it.aim.horizontal = false }),
    SHOT_ARC(Section.AIM, listOf("Aim.Arc"), { it.aim.arc = false }),
    AIM_ZONE(Section.AIM, listOf("Aim.ZoneColor", "Aim.Range"), null),
    ZOOM(Section.ZOOM, listOf("Zoom"), { it.zoom.enabled = false }),
    PRESETS(Section.STYLES, emptyList(), {}),
    SHARING(Section.STYLES, emptyList(), {});

    val key: String get() = name.lowercase(Locale.ROOT).replace("_", "")

    val lockable: Boolean get() = settings.isNotEmpty()

    val switchable: Boolean get() = off != null

    fun allows(rule: Rule) = when (rule) {
        Rule.PLAYERS -> true
        Rule.SERVER -> lockable
        Rule.OFF -> switchable
    }

    fun restrict(look: Look) {
        off?.invoke(look)
    }

    fun owns(path: String) = settings.any { path == it || path.startsWith("$it.") }

    companion object {
        fun of(key: String): Feature? = entries.firstOrNull { it.key == key.lowercase(Locale.ROOT).replace("_", "") }

        fun named(name: String): List<Feature>? = when {
            name == ALL -> entries
            name.startsWith(SECTION) -> Section.of(name.removePrefix(SECTION))?.features
            else -> of(name)?.let(::listOf)
        }

        const val ALL = "all"
        const val SECTION = "section."

        fun parse(list: String): Set<Feature> = list.split(',').mapNotNull { of(it.trim()) }.toSet()

        fun write(features: Set<Feature>): String = features.sortedBy { it.ordinal }.joinToString(",") { it.key }

        fun lock(look: Look, server: Look, locked: Set<Feature>): Look {
            val own = Look.CODEC.document(look)
            val set = Look.CODEC.document(server)
            for (path in locked.flatMap { it.settings }) copy(set, own, path.split('.'))
            return Look.CODEC.read(own)
        }

        private fun copy(from: BsonDocument, into: BsonDocument, path: List<String>) {
            val name = path.first()
            if (path.size > 1) {
                val inner = from[name]?.takeIf { it.isDocument }?.asDocument() ?: return
                val target = into[name]?.takeIf { it.isDocument }?.asDocument() ?: BsonDocument().also { into[name] = it }
                return copy(inner, target, path.drop(1))
            }
            val value = from[name]
            if (value == null) into.remove(name) else into[name] = value
        }
    }
}
