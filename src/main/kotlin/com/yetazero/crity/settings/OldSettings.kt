package com.yetazero.crity.settings

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

object OldSettings {
    private val FILE: Path = Path.of("crity_players.json")
    private val players: Map<String, JsonObject> by lazy(::load)

    fun of(player: UUID): Look? = players[player.toString()]?.let(::from)

    private fun load(): Map<String, JsonObject> = runCatching {
        if (!Files.exists(FILE)) return emptyMap()
        val root = Files.newBufferedReader(FILE).use { JsonParser.parseReader(it).asJsonObject }
        val entries = root.getAsJsonObject("players") ?: root
        entries.entrySet().filter { it.value.isJsonObject }.associate { it.key to it.value.asJsonObject }
    }.getOrDefault(emptyMap())

    internal fun from(entry: JsonObject): Look = look(entry).clean()

    private fun look(entry: JsonObject): Look {
        val look = Look()
        look.damageNumbers = show(entry.text("damage"), look.damageNumbers)
        look.healthBar = show(entry.text("health"), look.healthBar)
        val visual = entry.getAsJsonObject("visual") ?: return look
        visual.getAsJsonObject("damage")?.let { damage(it, look.damage) }
        visual.getAsJsonObject("hud")?.let { health(it, look.health) }
        visual.getAsJsonObject("hitboxes")?.let { highlight(it, look.highlight) }
        visual.getAsJsonObject("reticle")?.let { reticle(it, look.reticle) }
        return look
    }

    private fun show(value: String?, fallback: Show) = when (value) {
        "ON" -> Show.CRITY
        "DEFAULT" -> Show.GAME
        "OFF" -> Show.HIDDEN
        else -> fallback
    }

    private fun damage(json: JsonObject, to: DamageLook) {
        to.animation = json.text("template") ?: to.animation
        to.color = json.text("color") ?: to.color
        to.text = json.text("format") ?: to.text
        to.criticalLabel = json.flag("showCriticalLabel") ?: to.criticalLabel
        to.spread = json.flag("randomAngle") ?: to.spread
        to.spreadFrom = json.number("minAngle") ?: to.spreadFrom
        to.spreadTo = json.number("maxAngle") ?: to.spreadTo
        json.getAsJsonArray("rules")?.let { rules ->
            to.rules = rules.filter { it.isJsonObject }.map { it.asJsonObject }.map { rule ->
                ColorRule().apply {
                    id = rule.text("id") ?: id
                    enabled = rule.flag("enabled") ?: enabled
                    color = rule.text("color") ?: color
                    text = rule.text("format") ?: text
                    fromRatio = rule.number("minPercent") ?: fromRatio
                    fromAmount = rule.number("minAmount") ?: fromAmount
                    toAmount = rule.number("maxAmount") ?: toAmount
                    cause = rule.text("cause") ?: cause
                    weapon = rule.text("weaponPrefix") ?: weapon
                }
            }
        }
    }

    private fun health(json: JsonObject, to: HealthLook) {
        to.placement = json.text("position")?.let { runCatching { Placement.valueOf(it) }.getOrNull() } ?: to.placement
        to.x = json.whole("x") ?: to.x
        to.y = json.whole("y") ?: to.y
        to.style = json.text("style")?.let { runCatching { BarStyle.valueOf(it).name }.getOrNull() } ?: to.style
        to.orientation = json.text("orientation")?.let { runCatching { Orientation.valueOf(it) }.getOrNull() } ?: to.orientation
        to.reverse = json.flag("invert") ?: to.reverse
        to.length = json.whole("width") ?: to.length
        to.thickness = json.whole("barHeight") ?: to.thickness
        to.segments = json.whole("segments") ?: to.segments
        to.padding = json.whole("padding") ?: to.padding
        to.color = json.text("color") ?: to.color
        to.emptyColor = json.text("trackColor") ?: to.emptyColor
        to.panelColor = json.text("backgroundColor") ?: to.panelColor
        to.panelOpacity = json.number("opacity") ?: to.panelOpacity
        to.showText = json.flag("showText") ?: to.showText
        to.text = json.text("format") ?: to.text
        to.textSize = json.whole("fontSize") ?: to.textSize
        to.textColor = json.text("textColor") ?: to.textColor
        to.trail = json.flag("showTrail") ?: to.trail
        to.trailColor = json.text("trailColor") ?: to.trailColor
        to.trailDelayMs = json.whole("trailDelayMs") ?: to.trailDelayMs
        to.trailSpeed = json.number("trailSmoothing") ?: to.trailSpeed
        to.visibleMs = json.whole("durationMs") ?: to.visibleMs
    }

    private fun highlight(json: JsonObject, to: HighlightLook) {
        to.enabled = json.flag("enabled") ?: to.enabled
        to.style = json.text("mode")?.let { runCatching { HighlightStyle.valueOf(it) }.getOrNull() } ?: to.style
        to.color = json.text("color") ?: to.color
        to.brightness = json.number("opacity") ?: to.brightness
        to.thickness = json.number("thickness") ?: to.thickness
        to.glowMs = json.whole("durationMs") ?: to.glowMs
        to.boxRange = json.whole("range") ?: to.boxRange
        to.mostBoxes = json.whole("maxEntities") ?: to.mostBoxes
        to.ownBox = json.flag("showSelf") ?: to.ownBox
    }

    private fun reticle(json: JsonObject, to: ReticleLook) {
        to.enabled = json.flag("enabled") ?: to.enabled
        to.pick = when (json.text("mode")) {
            "MELEE" -> ReticlePick.MELEE
            "RANGED" -> ReticlePick.RANGED
            else -> ReticlePick.BY_WEAPON
        }
        json.getAsJsonObject("melee")?.let { design(it, to.melee) }
        json.getAsJsonObject("ranged")?.let { design(it, to.ranged) }
    }

    private fun design(json: JsonObject, to: ReticleDesign) {
        to.enabled = json.flag("enabled") ?: to.enabled
        to.shape = json.text("shape")?.let { runCatching { ReticleShape.valueOf(it).name }.getOrNull() } ?: to.shape
        to.color = json.text("color") ?: to.color
        to.opacity = json.number("opacity") ?: to.opacity
        to.size = json.whole("size") ?: to.size
        to.armLength = json.whole("armLength") ?: to.armLength
        to.gap = json.whole("gap") ?: to.gap
        to.thickness = json.whole("thickness") ?: to.thickness
        to.roundEnds = json.flag("roundEnds") ?: to.roundEnds
        to.outline = json.whole("outlineWidth") ?: to.outline
        to.outlineColor = json.text("outlineColor") ?: to.outlineColor
        to.outlineOpacity = json.number("outlineOpacity") ?: to.outlineOpacity
        to.center = json.flag("showCenter") ?: to.center
        to.centerShape = json.text("centerShape")?.let { runCatching { CenterShape.valueOf(it) }.getOrNull() } ?: to.centerShape
        to.centerColor = json.text("centerColor") ?: to.centerColor
        to.centerSize = json.whole("centerSize") ?: to.centerSize
        to.centerOpacity = json.number("centerOpacity") ?: to.centerOpacity
        to.rotation = json.whole("rotation") ?: to.rotation
        to.width = json.whole("stretchX") ?: to.width
        to.height = json.whole("stretchY") ?: to.height
        to.shiftRight = json.whole("offsetX") ?: to.shiftRight
        to.shiftDown = json.whole("offsetY") ?: to.shiftDown
    }

    private fun JsonObject.text(key: String) = get(key)?.takeIf { it.isJsonPrimitive }?.asString
    private fun JsonObject.number(key: String) = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asFloat
    private fun JsonObject.whole(key: String) = number(key)?.toInt()
    private fun JsonObject.flag(key: String) = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean
}
