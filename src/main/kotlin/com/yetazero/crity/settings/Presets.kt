package com.yetazero.crity.settings

enum class Preset {
    CLASSIC, MINIMAL, ARCADE, MMO, VIVID, NEON, YETA;

    fun look(): Look = Look().also {
        when (this) {
            CLASSIC -> {}
            MINIMAL -> minimal(it)
            ARCADE -> arcade(it)
            MMO -> mmo(it)
            VIVID -> vivid(it)
            NEON -> neon(it)
            YETA -> yeta(it)
        }
    }.clean()

    private fun minimal(look: Look) {
        look.damage.animation = "CrityCombatSmall"
        look.damage.color = "#e8e8e8"
        look.damage.spread = false
        look.damage.rules = listOf(ColorRule("critical", "#ff6b6b", 0.8f, "{amount}"))
        look.health.style = BarStyle.SLIM.name
        look.health.length = 260
        look.health.showText = false
        look.health.trail = false
        look.reticle.enabled = true
        look.reticle.melee = ReticleDesign(ReticleShape.DOT, 4).also { it.outline = 0 }
        look.reticle.ranged = ReticleDesign(ReticleShape.DOT, 4).also { it.outline = 0 }
    }

    private fun arcade(look: Look) {
        look.damage.animation = "CrityCombat"
        look.damage.rules = listOf(
            ColorRule("critical", "#ff2d55", 0.8f, "CRIT! {amount}"),
            ColorRule("high", "#ff9500", 0.55f, "{amount}!"),
            ColorRule("medium", "#ffcc00", 0.25f),
            ColorRule("low", "#5ac8fa")
        )
        look.health.style = BarStyle.SEGMENTED.name
        look.health.segments = 12
        look.health.color = "#34c759"
        look.highlight.enabled = true
        look.highlight.color = "#ffcc00"
        look.reticle.enabled = true
        look.reticle.melee = ReticleDesign(ReticleShape.PLUS, 12).also { it.color = "#ffcc00" }
    }

    private fun mmo(look: Look) {
        look.damage.animation = "CrityCombatRise"
        look.damage.spread = false
        look.damage.rules = listOf(
            ColorRule("critical", "#ffd60a", 0.8f, "{amount} CRIT"),
            ColorRule("low", "#ffffff")
        )
        look.health.style = BarStyle.BRACKET.name
        look.health.text = "{current} / {max} ({percent})"
        look.highlight.enabled = true
        look.highlight.color = "#ff453a"
    }

    private fun vivid(look: Look) {
        look.damage.animation = "CrityCombatHuge"
        look.damage.spreadFrom = -110f
        look.damage.spreadTo = 110f
        look.damage.rules = listOf(
            ColorRule("critical", "#ff1f4b", 0.85f, "CRIT! {amount}"),
            ColorRule("crushing", "#ff7a1a", 0.65f, "{amount}!"),
            ColorRule("high", "#ffd60a", 0.45f),
            ColorRule("medium", "#3ddc84", 0.25f),
            ColorRule("low", "#2ec4ff", 0.1f),
            ColorRule("graze", "#c77dff")
        )
        look.health.style = BarStyle.SEGMENTED.name
        look.health.segments = 10
        look.health.length = 560
        look.health.thickness = 28
        look.health.color = "#ff3b30"
        look.health.text = "{current} / {max}"
        look.health.textSize = 20
        look.highlight.enabled = true
        look.highlight.color = "#ffd60a"
        look.reticle.enabled = true
        look.reticle.melee = ReticleDesign(ReticleShape.RING_CROSS, 16).also { it.color = "#ffffff" }
        look.heal.color = "#3ddc84"
    }

    private fun neon(look: Look) {
        look.damage.animation = "CrityCombatHuge"
        look.damage.rules = listOf(
            ColorRule("critical", "#ff2bd6", 0.8f, "CRIT {amount}"),
            ColorRule("high", "#a35bff", 0.5f),
            ColorRule("medium", "#2ef2ff", 0.2f),
            ColorRule("low", "#8affc1")
        )
        look.health.style = BarStyle.BRACKET.name
        look.health.length = 380
        look.health.thickness = 18
        look.health.color = "#2ef2ff"
        look.health.panelColor = "#1a0b2e"
        look.health.textSize = 18
        look.health.textColor = "#2ef2ff"
        look.highlight.enabled = true
        look.highlight.color = "#ff2bd6"
        look.reticle.enabled = true
        look.reticle.melee = ReticleDesign(ReticleShape.STAR, 14).also { it.color = "#2ef2ff" }
        look.heal.color = "#8affc1"
    }

    private fun yeta(look: Look) {
        look.highlight.enabled = true
        look.highlight.color = "#ffffff"
        look.highlight.brightness = 0.5f
        look.highlight.thickness = 2f
        look.highlight.boxesOn = BoxesOn.NEARBY
        look.reticle.enabled = true
        look.reticle.targetColor = "#00d2d3"
        look.reticle.melee = yetaCross()
        look.reticle.ranged = yetaCross()
        look.aim.enabled = false
        look.aim.side = AimSide.LEFT
        look.aim.edge = AimEdge.ABOVE
        look.zoom.strength = 3f
    }

    private fun yetaCross() = ReticleDesign(ReticleShape.X_CROSS, 4).also {
        it.color = "#ff6600"
        it.armLength = 8
        it.gap = 0
        it.thickness = 1
        it.outline = 0
        it.outlineColor = "#ff6600"
        it.center = false
        it.centerColor = "#ff6600"
    }
}
