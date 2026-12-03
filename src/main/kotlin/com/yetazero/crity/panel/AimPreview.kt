package com.yetazero.crity.panel

import com.hypixel.hytale.server.core.ui.Anchor
import com.hypixel.hytale.server.core.ui.Value
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.yetazero.crity.aim.AimPanel
import com.yetazero.crity.aim.AimStatus
import com.yetazero.crity.aim.AimView
import com.yetazero.crity.reticle.ReticleDrawing
import com.yetazero.crity.settings.Look
import kotlin.math.abs
import kotlin.math.roundToInt

object AimPreview {
    private const val WIDTH = 306
    private const val HEIGHT = 260
    private const val ARC_STEPS = 120
    private const val ARC_WIDTH = 2
    private const val ARC_OPACITY = "0.55"
    private const val LANDING_MARK = 5
    private const val DUMMY_WIDTH = 22
    private const val DUMMY_HEIGHT = 52
    private const val TARGET_BELOW = 30
    private const val WEAPON_RIGHT = 24.0
    private const val WEAPON_BELOW = 62.0
    private const val ARC_PEAK = -18.0
    private const val SCENE = "#AimScene"
    private val SAMPLE = AimView(AimStatus.ON_TARGET, 9.0, 6.0, listOf(7.5 to 11.0, 50.0 to 53.5), listOf(4.0 to 9.0), 9.25, 6.5)

    fun show(ui: UICommandBuilder, look: Look) {
        val tapes = AimPanel.fitted(look.aim, WIDTH, HEIGHT)
        val showTapes = look.aim.enabled && (look.aim.vertical || look.aim.horizontal)
        val reticle = if (look.reticle.enabled) ReticleDrawing.markup(look.reticle.design(rangedWeapon = true, aimed = true))
            else "Group { Anchor: (Width: 4, Height: 4); Background: #ffffff; }"
        ui.setObject("#AimDummy.Anchor", Anchor().apply {
            setLeft(Value.of(WIDTH / 2 - DUMMY_WIDTH / 2))
            setTop(Value.of(HEIGHT / 2 + TARGET_BELOW - DUMMY_HEIGHT / 2))
            setWidth(Value.of(DUMMY_WIDTH))
            setHeight(Value.of(DUMMY_HEIGHT))
        })
        ui.clear(SCENE).appendInline(SCENE, """
            Group {
              Anchor: (Full: 0);
              HitTestVisible: false;
              ${if (look.aim.arc) arc(look.aim.zoneColor) else ""}
              Group { Anchor: (Full: 0); LayoutMode: CenterMiddle; HitTestVisible: false; $reticle }
              ${if (showTapes) AimPanel.markup(tapes) else ""}
            }
        """.trimIndent())
        if (showTapes) AimPanel.fill(ui, SCENE, SAMPLE, tapes)
    }

    private fun arc(color: String): String {
        val centreX = WIDTH / 2.0
        val centreY = HEIGHT / 2.0
        val from = centreX + WEAPON_RIGHT to centreY + WEAPON_BELOW
        val bend = centreX to centreY + ARC_PEAK
        val to = centreX to centreY + TARGET_BELOW
        val points = (0 until ARC_STEPS).map { i ->
            val t = i.toDouble() / ARC_STEPS
            val x = (1 - t) * (1 - t) * from.first + 2 * (1 - t) * t * bend.first + t * t * to.first
            val y = (1 - t) * (1 - t) * from.second + 2 * (1 - t) * t * bend.second + t * t * to.second
            (x - ARC_WIDTH / 2.0).roundToInt() to (y - ARC_WIDTH / 2.0).roundToInt()
        }.fold(listOf<Pair<Int, Int>>()) { kept, point ->
            val last = kept.lastOrNull()
            if (last != null && maxOf(abs(point.first - last.first), abs(point.second - last.second)) < ARC_WIDTH) kept else kept + point
        }
        val dots = points.joinToString("\n") { (left, top) ->
            "Group { Anchor: (Left: $left, Top: $top, Width: $ARC_WIDTH, Height: $ARC_WIDTH); Background: $color($ARC_OPACITY); HitTestVisible: false; }"
        }
        val mark = "Group { Anchor: (Left: ${(to.first - LANDING_MARK / 2.0).roundToInt()}, Top: ${(to.second - LANDING_MARK / 2.0).roundToInt()}, " +
            "Width: $LANDING_MARK, Height: $LANDING_MARK); Background: $color; HitTestVisible: false; }"
        return "$dots\n$mark"
    }
}
