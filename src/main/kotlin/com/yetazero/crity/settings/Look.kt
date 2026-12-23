package com.yetazero.crity.settings

import com.hypixel.hytale.codec.Codec
import com.hypixel.hytale.codec.builder.BuilderCodec
import com.hypixel.hytale.codec.codecs.map.MapCodec
import kotlin.math.roundToInt

enum class Show { CRITY, GAME, HIDDEN }
enum class Placement { TOP_LEFT, TOP, TOP_RIGHT, LEFT, CENTER, RIGHT, BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT }
enum class BarStyle { CLASSIC, SLIM, TEXT, BRACKET, SEGMENTED }
enum class Orientation { HORIZONTAL, VERTICAL }
enum class HighlightStyle { GLOW, BOUNDS }

enum class ReticleShape { DOT, CROSS, PLUS, T_CROSS, X_CROSS, RING, DOUBLE_RING, RING_CROSS, DIAMOND, DIAMOND_CROSS, SQUARE, BRACKETS, CHEVRON, TRIANGLE, HEXAGON, STAR }
enum class CenterShape { DOT, SQUARE, DIAMOND, RING }
enum class ReticlePick { BY_WEAPON, MELEE, RANGED }
enum class Merge { OFF, TOTAL, BOTH }
enum class BoxesOn { TARGET, NEARBY }
enum class AimSide { LEFT, RIGHT }
enum class AimEdge { ABOVE, BELOW }
enum class OnTarget { OFF, HIGHLIGHT, OWN }

private val COLOR = Regex("#[0-9a-f]{6}")

internal fun cleanColor(value: String, fallback: String): String {
    val hex = value.trim().lowercase().removePrefix("#")
    val full = when (hex.length) {
        3 -> hex.map { "$it$it" }.joinToString("")
        8 -> hex.take(6)
        else -> hex
    }
    return "#$full".takeIf { it.matches(COLOR) } ?: fallback
}

private val PLACEHOLDER = Regex("\\{[A-Za-z]{1,32}}")
private val ID = Regex("[A-Za-z0-9_.:-]{1,64}")

internal fun cleanText(value: String, fallback: String): String {
    val rest = value.replace(PLACEHOLDER, "")
    val fine = value.isNotBlank() && value.length <= 96 && value.none { it.isISOControl() } && '{' !in rest && '}' !in rest
    return if (fine) value else fallback
}

internal fun cleanId(value: String, fallback: String): String = value.takeIf { it.matches(ID) } ?: fallback

class ColorRule() {
    var id = "rule"
    var enabled = true
    var color = "#ffffff"
    var text = "{amount}"
    var fromRatio = 0f
    var fromAmount = 0f
    var toAmount = Float.MAX_VALUE
    var cause = ""
    var weapon = ""
    var tag = ""

    constructor(id: String, color: String, fromRatio: Float = 0f, text: String = "{amount}") : this() {
        this.id = id
        this.color = color
        this.fromRatio = fromRatio
        this.text = text
    }

    fun clean() {
        id = id.lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(32).ifEmpty { "rule" }
        color = cleanColor(color, "#ffffff")
        text = cleanText(text, "{amount}")
        fromRatio = fromRatio.finite(0f).coerceIn(0f, 1f)
        fromAmount = fromAmount.finite(0f).coerceAtLeast(0f)
        toAmount = toAmount.finite(Float.MAX_VALUE).coerceAtLeast(fromAmount)
        cause = cause.take(128)
        weapon = weapon.take(128)
        tag = if (tag.isEmpty()) "" else cleanId(tag, "")
    }

    fun matches(ratio: Float, amount: Float, hitCause: String, hitWeapon: String, tags: Set<String>) = enabled && ratio >= fromRatio &&
        amount in fromAmount..toAmount && (cause.isEmpty() || cause.equals(hitCause, ignoreCase = true)) &&
        (weapon.isEmpty() || hitWeapon.startsWith(weapon, ignoreCase = true)) && (tag.isEmpty() || tag in tags)

    companion object {
        val CODEC: BuilderCodec<ColorRule> = codec(ColorRule::class.java, ::ColorRule) {
            field("Id", Codec.STRING, ColorRule::id)
            field("Enabled", Codec.BOOLEAN, ColorRule::enabled)
            field("Color", Codec.STRING, ColorRule::color)
            field("Text", Codec.STRING, ColorRule::text)
            field("FromRatio", Codec.FLOAT, ColorRule::fromRatio)
            field("FromAmount", Codec.FLOAT, ColorRule::fromAmount)
            field("ToAmount", Codec.FLOAT, ColorRule::toAmount)
            field("Cause", Codec.STRING, ColorRule::cause)
            field("Weapon", Codec.STRING, ColorRule::weapon)
            field("Tag", Codec.STRING, ColorRule::tag)
        }
    }
}

class DamageLook {
    var animation = "CrityCombat"
    var color = "#00d2d3"
    var text = "{amount}"
    var criticalLabel = true
    var explain = true
    var spread = true
    var spreadFrom = -75f
    var spreadTo = 75f
    var merge = Merge.OFF
    var mergeMs = 500
    var totalByRule = true
    var totalColor = "#ffd166"
    var totalText = "{amount}"
    var totalAngle = 0f
    var rules: List<ColorRule> = listOf(
        ColorRule("critical", "#ff3838", 0.80f, "CRIT! {amount}"),
        ColorRule("high", "#ffd32a", 0.55f),
        ColorRule("medium", "#2ed573", 0.25f),
        ColorRule("low", "#00d2d3")
    )

    fun onlyRule(rule: ColorRule): DamageLook = CODEC.duplicate(this).also { it.rules = listOf(rule) }

    fun clean() {
        animation = cleanId(animation, "CrityCombat")
        color = cleanColor(color, "#00d2d3")
        text = cleanText(text, "{amount}")
        spreadFrom = spreadFrom.finite(-75f).coerceIn(-180f, 180f)
        spreadTo = spreadTo.finite(75f).coerceIn(spreadFrom, 180f)
        mergeMs = mergeMs.coerceIn(100, 2000)
        totalColor = cleanColor(totalColor, "#ffd166")
        totalText = cleanText(totalText, "{amount}")
        totalAngle = totalAngle.finite(0f).coerceIn(-180f, 180f)
        rules.forEach(ColorRule::clean)
        rules = rules.distinctBy { it.id }.take(MAX_RULES)
    }

    companion object {
        const val MAX_RULES = 64
        val CODEC: BuilderCodec<DamageLook> = codec(DamageLook::class.java, ::DamageLook) {
            field("Animation", Codec.STRING, DamageLook::animation)
            field("Color", Codec.STRING, DamageLook::color)
            field("Text", Codec.STRING, DamageLook::text)
            field("CriticalLabel", Codec.BOOLEAN, DamageLook::criticalLabel)
            field("Explain", Codec.BOOLEAN, DamageLook::explain)
            field("Spread", Codec.BOOLEAN, DamageLook::spread)
            field("SpreadFrom", Codec.FLOAT, DamageLook::spreadFrom)
            field("SpreadTo", Codec.FLOAT, DamageLook::spreadTo)
            choice("Merge", DamageLook::merge)
            field("MergeMs", Codec.INTEGER, DamageLook::mergeMs)
            field("TotalByRule", Codec.BOOLEAN, DamageLook::totalByRule)
            field("TotalColor", Codec.STRING, DamageLook::totalColor)
            field("TotalText", Codec.STRING, DamageLook::totalText)
            field("TotalAngle", Codec.FLOAT, DamageLook::totalAngle)
            list("Rules", ColorRule.CODEC, DamageLook::rules)
        }
    }
}

class HealthLook {
    var placement = Placement.TOP
    var x = 0
    var y = 58
    var style = BarStyle.CLASSIC.name
    var orientation = Orientation.HORIZONTAL
    var reverse = false
    var length = 420
    var thickness = 20
    var segments = 10
    var padding = 8
    var color = "#e74c3c"
    var emptyColor = "#141414"
    var panelColor = "#000000"
    var panelOpacity = 0.75f
    var showText = true
    var text = "{current} / {max}"
    var textSize = 13
    var textColor = "#ffffff"
    var trail = true
    var trailColor = "#e67e22"
    var trailDelayMs = 450
    var trailSpeed = 0.15f
    var healShown = true
    var healColor = "#2ecc71"
    var visibleMs = 5000
    var showName = true
    var nameSize = 14
    var nameColor = "#ffffff"
    var showEffects = true
    var effectSize = 26
    var effectTimers = true
    var hiddenEffects = ""

    fun effectShown(icon: String) = icon !in hiddenEffects.split(',')

    fun showEffect(icon: String, shown: Boolean) {
        val hidden = hiddenEffects.split(',').filter { it.isNotBlank() && it != icon }
        hiddenEffects = (if (shown) hidden else hidden + icon).sorted().joinToString(",")
    }

    fun clean() {
        style = cleanId(style, BarStyle.CLASSIC.name)
        x = x.coerceIn(-4096, 4096)
        y = y.coerceIn(-4096, 4096)
        length = length.coerceIn(80, 1200)
        thickness = thickness.coerceIn(2, 100)
        segments = segments.coerceIn(2, 40)
        padding = padding.coerceIn(0, 32)
        color = cleanColor(color, "#e74c3c")
        emptyColor = cleanColor(emptyColor, "#141414")
        panelColor = cleanColor(panelColor, "#000000")
        panelOpacity = panelOpacity.finite(0.75f).coerceIn(0f, 1f)
        text = cleanText(text, "{current} / {max}")
        textSize = textSize.coerceIn(8, 48)
        textColor = cleanColor(textColor, "#ffffff")
        trailColor = cleanColor(trailColor, "#e67e22")
        trailDelayMs = trailDelayMs.coerceIn(0, 10_000)
        trailSpeed = trailSpeed.finite(0.15f).coerceIn(0.01f, 1f)
        healColor = cleanColor(healColor, "#2ecc71")
        visibleMs = visibleMs.coerceIn(500, 60_000)
        nameSize = nameSize.coerceIn(8, 40)
        nameColor = cleanColor(nameColor, "#ffffff")
        effectSize = effectSize.coerceIn(12, 64)
        hiddenEffects = hiddenEffects.split(',').filter { it.matches(ID) }.distinct().sorted().joinToString(",")
    }

    companion object {
        val CODEC: BuilderCodec<HealthLook> = codec(HealthLook::class.java, ::HealthLook) {
            choice("Placement", HealthLook::placement)
            field("X", Codec.INTEGER, HealthLook::x)
            field("Y", Codec.INTEGER, HealthLook::y)
            field("Style", Codec.STRING, HealthLook::style)
            choice("Orientation", HealthLook::orientation)
            field("Reverse", Codec.BOOLEAN, HealthLook::reverse)
            field("Length", Codec.INTEGER, HealthLook::length)
            field("Thickness", Codec.INTEGER, HealthLook::thickness)
            field("Segments", Codec.INTEGER, HealthLook::segments)
            field("Padding", Codec.INTEGER, HealthLook::padding)
            field("Color", Codec.STRING, HealthLook::color)
            field("EmptyColor", Codec.STRING, HealthLook::emptyColor)
            field("PanelColor", Codec.STRING, HealthLook::panelColor)
            field("PanelOpacity", Codec.FLOAT, HealthLook::panelOpacity)
            field("ShowText", Codec.BOOLEAN, HealthLook::showText)
            field("Text", Codec.STRING, HealthLook::text)
            field("TextSize", Codec.INTEGER, HealthLook::textSize)
            field("TextColor", Codec.STRING, HealthLook::textColor)
            field("Trail", Codec.BOOLEAN, HealthLook::trail)
            field("TrailColor", Codec.STRING, HealthLook::trailColor)
            field("TrailDelayMs", Codec.INTEGER, HealthLook::trailDelayMs)
            field("TrailSpeed", Codec.FLOAT, HealthLook::trailSpeed)
            field("HealShown", Codec.BOOLEAN, HealthLook::healShown)
            field("HealColor", Codec.STRING, HealthLook::healColor)
            field("VisibleMs", Codec.INTEGER, HealthLook::visibleMs)
            field("ShowName", Codec.BOOLEAN, HealthLook::showName)
            field("NameSize", Codec.INTEGER, HealthLook::nameSize)
            field("NameColor", Codec.STRING, HealthLook::nameColor)
            field("ShowEffects", Codec.BOOLEAN, HealthLook::showEffects)
            field("EffectSize", Codec.INTEGER, HealthLook::effectSize)
            field("EffectTimers", Codec.BOOLEAN, HealthLook::effectTimers)
            field("HiddenEffects", Codec.STRING, HealthLook::hiddenEffects)
        }
    }
}

class HighlightLook {
    var enabled = false
    var style = HighlightStyle.GLOW
    var color = "#d7e3eb"
    var brightness = 0.7f
    var thickness = 1f
    var glowMs = 5000
    var boxesOn = BoxesOn.TARGET
    var boxFill = false
    var boxRange = 32
    var mostBoxes = 64
    var ownBox = false

    fun clean() {
        color = cleanColor(color, "#d7e3eb")
        brightness = brightness.finite(0.7f).coerceIn(0.1f, 1f)
        thickness = thickness.finite(1f).coerceIn(0.05f, 2f)
        glowMs = glowMs.coerceIn(250, 60_000)
        boxRange = boxRange.coerceIn(4, MOST_BOX_RANGE)
        mostBoxes = mostBoxes.coerceIn(1, MOST_BOXES)
    }

    companion object {
        const val MOST_BOXES = 64
        const val MOST_BOX_RANGE = 64

        val CODEC: BuilderCodec<HighlightLook> = codec(HighlightLook::class.java, ::HighlightLook) {
            field("Enabled", Codec.BOOLEAN, HighlightLook::enabled)
            choice("Style", HighlightLook::style)
            field("Color", Codec.STRING, HighlightLook::color)
            field("Brightness", Codec.FLOAT, HighlightLook::brightness)
            field("Thickness", Codec.FLOAT, HighlightLook::thickness)
            field("GlowMs", Codec.INTEGER, HighlightLook::glowMs)
            choice("BoxesOn", HighlightLook::boxesOn)
            field("BoxFill", Codec.BOOLEAN, HighlightLook::boxFill)
            field("BoxRange", Codec.INTEGER, HighlightLook::boxRange)
            field("MostBoxes", Codec.INTEGER, HighlightLook::mostBoxes)
            field("OwnBox", Codec.BOOLEAN, HighlightLook::ownBox)
        }
    }
}

class ReticleDesign() {
    var enabled = true
    var shape = ReticleShape.CROSS.name
    var color = "#f2e8d5"
    var opacity = 1f
    var size = 12
    var armLength = 9
    var gap = 5
    var thickness = 2
    var roundEnds = false
    var outline = 1
    var outlineColor = "#202832"
    var outlineOpacity = 0.85f
    var center = true
    var centerShape = CenterShape.DOT
    var centerColor = "#f2e8d5"
    var centerSize = 3
    var centerOpacity = 1f
    var rotation = 0
    var width = 100
    var height = 100
    var shiftRight = 0
    var shiftDown = 0

    constructor(shape: ReticleShape, size: Int) : this() {
        this.shape = shape.name
        this.size = size
    }

    fun clean() {
        shape = cleanId(shape, ReticleShape.CROSS.name)
        color = cleanColor(color, "#f2e8d5")
        outlineColor = cleanColor(outlineColor, "#202832")
        centerColor = cleanColor(centerColor, "#f2e8d5")
        opacity = opacity.finite(1f).coerceIn(0f, 1f)
        outlineOpacity = outlineOpacity.finite(0.85f).coerceIn(0f, 1f)
        centerOpacity = centerOpacity.finite(1f).coerceIn(0f, 1f)
        size = size.coerceIn(4, 40)
        armLength = armLength.coerceIn(2, 32)
        gap = gap.coerceIn(0, 24)
        thickness = thickness.coerceIn(1, 8)
        outline = outline.coerceIn(0, 4)
        centerSize = centerSize.coerceIn(1, 12)
        rotation = rotation.coerceIn(0, 359)
        width = width.coerceIn(50, 150)
        height = height.coerceIn(50, 150)
        shiftRight = shiftRight.coerceIn(-24, 24)
        shiftDown = shiftDown.coerceIn(-24, 24)
    }

    companion object {
        val CODEC: BuilderCodec<ReticleDesign> = codec(ReticleDesign::class.java, ::ReticleDesign) {
            field("Enabled", Codec.BOOLEAN, ReticleDesign::enabled)
            field("Shape", Codec.STRING, ReticleDesign::shape)
            field("Color", Codec.STRING, ReticleDesign::color)
            field("Opacity", Codec.FLOAT, ReticleDesign::opacity)
            field("Size", Codec.INTEGER, ReticleDesign::size)
            field("ArmLength", Codec.INTEGER, ReticleDesign::armLength)
            field("Gap", Codec.INTEGER, ReticleDesign::gap)
            field("Thickness", Codec.INTEGER, ReticleDesign::thickness)
            field("RoundEnds", Codec.BOOLEAN, ReticleDesign::roundEnds)
            field("Outline", Codec.INTEGER, ReticleDesign::outline)
            field("OutlineColor", Codec.STRING, ReticleDesign::outlineColor)
            field("OutlineOpacity", Codec.FLOAT, ReticleDesign::outlineOpacity)
            field("Center", Codec.BOOLEAN, ReticleDesign::center)
            choice("CenterShape", ReticleDesign::centerShape)
            field("CenterColor", Codec.STRING, ReticleDesign::centerColor)
            field("CenterSize", Codec.INTEGER, ReticleDesign::centerSize)
            field("CenterOpacity", Codec.FLOAT, ReticleDesign::centerOpacity)
            field("Rotation", Codec.INTEGER, ReticleDesign::rotation)
            field("Width", Codec.INTEGER, ReticleDesign::width)
            field("Height", Codec.INTEGER, ReticleDesign::height)
            field("ShiftRight", Codec.INTEGER, ReticleDesign::shiftRight)
            field("ShiftDown", Codec.INTEGER, ReticleDesign::shiftDown)
        }
    }
}

class ReticleLook {
    var enabled = false
    var pick = ReticlePick.BY_WEAPON
    var melee = ReticleDesign()
    var ranged = ReticleDesign(ReticleShape.RING, 10)
    var onTarget = OnTarget.HIGHLIGHT
    var targetColor = TARGET_COLOR
    var target = ReticleDesign().also {
        it.color = TARGET_COLOR
        it.centerColor = TARGET_COLOR
    }
    var reachByWeapon = true
    var meleeReach = 4
    var rangedReach = 32

    fun clean() {
        melee.clean()
        ranged.clean()
        target.clean()
        targetColor = cleanColor(targetColor, TARGET_COLOR)
        meleeReach = meleeReach.coerceIn(1, 16)
        rangedReach = rangedReach.coerceIn(4, 128)
    }

    fun design(rangedWeapon: Boolean) = if (usesRanged(rangedWeapon)) ranged else melee

    fun design(rangedWeapon: Boolean, aimed: Boolean): ReticleDesign {
        val base = design(rangedWeapon)
        return when {
            !aimed || onTarget == OnTarget.OFF -> base
            onTarget == OnTarget.OWN -> target
            else -> ReticleDesign.CODEC.duplicate(base).also {
                it.color = targetColor
                it.centerColor = targetColor
            }
        }
    }

    fun usesRanged(rangedWeapon: Boolean) = pick == ReticlePick.RANGED || pick == ReticlePick.BY_WEAPON && rangedWeapon

    fun reach(rangedWeapon: Boolean): Float = (if (usesRanged(rangedWeapon)) rangedReach else meleeReach).toFloat()

    companion object {
        val CODEC: BuilderCodec<ReticleLook> = codec(ReticleLook::class.java, ::ReticleLook) {
            field("Enabled", Codec.BOOLEAN, ReticleLook::enabled)
            choice("Pick", ReticleLook::pick)
            field("Melee", ReticleDesign.CODEC, ReticleLook::melee)
            field("Ranged", ReticleDesign.CODEC, ReticleLook::ranged)
            choice("OnTarget", ReticleLook::onTarget)
            field("TargetColor", Codec.STRING, ReticleLook::targetColor)
            field("Target", ReticleDesign.CODEC, ReticleLook::target)
            field("ReachByWeapon", Codec.BOOLEAN, ReticleLook::reachByWeapon)
            field("MeleeReach", Codec.INTEGER, ReticleLook::meleeReach)
            field("RangedReach", Codec.INTEGER, ReticleLook::rangedReach)
        }

        const val TARGET_COLOR = "#ff8a5c"
    }
}

class HealLook {
    var enabled = true
    var color = "#4cd964"
    var text = "+{amount}"
    var smallest = 1f
    var range = 32

    fun clean() {
        color = cleanColor(color, "#4cd964")
        text = cleanText(text, "+{amount}")
        smallest = smallest.finite(1f).roundToInt().coerceIn(1, 1000).toFloat()
        range = range.coerceIn(4, 128)
    }

    companion object {
        val CODEC: BuilderCodec<HealLook> = codec(HealLook::class.java, ::HealLook) {
            field("Enabled", Codec.BOOLEAN, HealLook::enabled)
            field("Color", Codec.STRING, HealLook::color)
            field("Text", Codec.STRING, HealLook::text)
            field("Smallest", Codec.FLOAT, HealLook::smallest)
            field("Range", Codec.INTEGER, HealLook::range)
        }
    }
}

class AimLook {
    var enabled = true
    var vertical = true
    var side = AimSide.RIGHT
    var horizontal = true
    var edge = AimEdge.BELOW
    var gap = 70
    var length = 160
    var zoneColor = "#4cd964"
    var arc = true
    var range = 64

    fun clean() {
        gap = gap.coerceIn(0, 600)
        length = length.coerceIn(80, 480)
        zoneColor = cleanColor(zoneColor, "#4cd964")
        range = range.coerceIn(8, 256)
    }

    fun sameAs(other: AimLook) = CODEC.document(this) == CODEC.document(other)

    companion object {
        val CODEC: BuilderCodec<AimLook> = codec(AimLook::class.java, ::AimLook) {
            field("Enabled", Codec.BOOLEAN, AimLook::enabled)
            field("Vertical", Codec.BOOLEAN, AimLook::vertical)
            choice("VerticalSide", AimLook::side)
            field("Horizontal", Codec.BOOLEAN, AimLook::horizontal)
            choice("HorizontalEdge", AimLook::edge)
            field("Gap", Codec.INTEGER, AimLook::gap)
            field("Length", Codec.INTEGER, AimLook::length)
            field("ZoneColor", Codec.STRING, AimLook::zoneColor)
            field("Arc", Codec.BOOLEAN, AimLook::arc)
            field("Range", Codec.INTEGER, AimLook::range)
        }
    }
}

class ZoomLook {
    var enabled = true
    var strength = 4f
    var onWheel = true
    var wheelAlways = false
    var onCrouch = false
    var tapMs = 350

    fun clean() {
        strength = strength.finite(4f).coerceIn(1.5f, 10f)
        tapMs = tapMs.coerceIn(150, 800)
    }

    companion object {
        val CODEC: BuilderCodec<ZoomLook> = codec(ZoomLook::class.java, ::ZoomLook) {
            field("Enabled", Codec.BOOLEAN, ZoomLook::enabled)
            field("Strength", Codec.FLOAT, ZoomLook::strength)
            field("OnWheel", Codec.BOOLEAN, ZoomLook::onWheel)
            field("WheelAlways", Codec.BOOLEAN, ZoomLook::wheelAlways)
            field("OnDoubleCrouch", Codec.BOOLEAN, ZoomLook::onCrouch)
            field("TapMs", Codec.INTEGER, ZoomLook::tapMs)
        }
    }
}

class Look {
    var damageNumbers = Show.CRITY
    var healthBar = Show.CRITY
    var damage = DamageLook()
    var health = HealthLook()
    var highlight = HighlightLook()
    var reticle = ReticleLook()
    var zoom = ZoomLook()
    var aim = AimLook()
    var heal = HealLook()
    var extra: Map<String, Map<String, String>> = emptyMap()

    fun clean(): Look {
        damage.clean()
        health.clean()
        highlight.clean()
        reticle.clean()
        zoom.clean()
        aim.clean()
        heal.clean()
        extra = extra.filterKeys { it.matches(ID) }.entries.take(MOST_ADDONS).associate { (addon, values) ->
            addon to values.filter { (key, value) -> key.matches(ID) && value.length <= LONGEST_VALUE }.entries.take(MOST_VALUES).associate { it.key to it.value }
        }
        return this
    }

    fun copy(): Look = CODEC.duplicate(this)

    fun sameAs(other: Look) = CODEC.document(this) == CODEC.document(other)

    companion object {
        val CODEC: BuilderCodec<Look> = codec(Look::class.java, ::Look) {
            choice("DamageNumbers", Look::damageNumbers)
            choice("HealthBar", Look::healthBar)
            field("Damage", DamageLook.CODEC, Look::damage)
            field("Health", HealthLook.CODEC, Look::health)
            field("Highlight", HighlightLook.CODEC, Look::highlight)
            field("Reticle", ReticleLook.CODEC, Look::reticle)
            field("Zoom", ZoomLook.CODEC, Look::zoom)
            field("Aim", AimLook.CODEC, Look::aim)
            field("Heal", HealLook.CODEC, Look::heal)
            field("Extra", MapCodec(MapCodec(Codec.STRING, ::HashMap), ::HashMap), Look::extra)
        }

        const val MOST_ADDONS = 64
        const val MOST_VALUES = 128
        const val LONGEST_VALUE = 256
    }
}

internal fun Float.finite(fallback: Float) = if (isFinite()) this else fallback
