package com.yetazero.crity.aim

import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud
import com.hypixel.hytale.server.core.ui.Anchor
import com.hypixel.hytale.server.core.ui.Value
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.yetazero.crity.settings.AimEdge
import com.yetazero.crity.settings.AimLook
import com.yetazero.crity.settings.AimSide
import com.yetazero.crity.settings.duplicate
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

object AimPanel {
    private const val PIXELS_PER_DEGREE = 2.0
    private const val TICK_DEGREES = 5
    private const val LABEL_DEGREES = 15
    private const val ACROSS = 52
    private const val ALONG = 38
    private const val RIM = "#000000(0.6)"
    private const val INK = "#ffffff"
    private const val LINE = 4
    private const val MAJOR = 14
    private const val MINOR = 8
    private const val ZONE_DEPTH = 18
    private const val ZONE_EDGE = 2
    private const val ZONE_OPACITY = "0.4"
    private const val NOW_LENGTH = 22
    private const val NOW_WIDTH = 5
    private const val LABEL_INSET = 20
    private const val LABEL_HEIGHT = 16
    private const val LABEL_WIDTH = 44
    private const val ZONES = 2
    private const val TEXT = "Style: (FontSize: 12, TextColor: #ffffff, RenderBold: true, OutlineColor: #000000(0.95)"
    private const val COMPASS_DEGREES = 45
    private val COMPASS = listOf("n", "ne", "e", "se", "s", "sw", "w", "nw")

    private fun ticks(look: AimLook) = (look.length / (TICK_DEGREES * PIXELS_PER_DEGREE)).toInt() + 2

    private fun labels(look: AimLook) = (look.length / (LABEL_DEGREES * PIXELS_PER_DEGREE)).toInt() + 2

    fun fitted(look: AimLook, width: Int, height: Int): AimLook = AimLook.CODEC.duplicate(look).also {
        it.gap = minOf(look.gap, width / 2 - ACROSS, height / 2 - ALONG).coerceAtLeast(0)
        it.length = minOf(look.length, width, height)
    }

    fun markup(look: AimLook): String = """
        Group #AimRoot {
          HitTestVisible: false;
          Anchor: (Full: 0);
          ${if (look.vertical) vertical(look) else ""}
          ${if (look.horizontal) horizontal(look) else ""}
        }
    """.trimIndent()

    private class Across(private val depth: Int, private val mirrored: Boolean) {
        fun start(from: Int, size: Int) = if (mirrored) depth - from - size else from

        val align = if (mirrored) "End" else "Start"
    }

    private fun across(look: AimLook) = Across(ACROSS, look.side == AimSide.RIGHT)

    private fun along(look: AimLook) = Across(ALONG, look.edge == AimEdge.BELOW)

    private fun rimmed(id: String, anchor: String) =
        "Group $id { Anchor: ($anchor); Background: $RIM; HitTestVisible: false; Group { Anchor: (Full: 1); Background: $INK; HitTestVisible: false; } }"

    private fun zone(id: String, look: AimLook, edges: Pair<String, String>) = """
        Group $id { Visible: false; Anchor: (Left: 0, Top: 0, Width: 1, Height: 1); Background: ${look.zoneColor}($ZONE_OPACITY); HitTestVisible: false;
          Group { Anchor: (${edges.first}); Background: ${look.zoneColor}; HitTestVisible: false; }
          Group { Anchor: (${edges.second}); Background: ${look.zoneColor}; HitTestVisible: false; }
        }
    """.trimIndent()

    private fun vertical(look: AimLook): String {
        val width = 2 * (ACROSS + look.gap)
        val across = across(look)
        val place = if (look.side == AimSide.LEFT) "Left: 0" else "Right: 0"
        val zones = (0 until ZONES).joinToString("\n") {
            zone("#AimVZone$it", look, "Left: 0, Right: 0, Top: 0, Height: $ZONE_EDGE" to "Left: 0, Right: 0, Bottom: 0, Height: $ZONE_EDGE")
        }
        val ticks = (0 until ticks(look)).joinToString("\n") { rimmed("#AimVTick$it", "Left: ${across.start(0, MINOR)}, Width: $MINOR, Top: 0, Height: $LINE") }
        val labels = (0 until labels(look)).joinToString("\n") {
            "Label #AimVMark$it { Anchor: (Left: ${across.start(LABEL_INSET, ACROSS - LABEL_INSET)}, Width: ${ACROSS - LABEL_INSET}, Top: 0, Height: $LABEL_HEIGHT); Text: \"\"; " +
                "$TEXT, HorizontalAlignment: ${across.align}, VerticalAlignment: Center); HitTestVisible: false; }"
        }
        return """
            Group {
              Anchor: (Full: 0);
              LayoutMode: CenterMiddle;
              HitTestVisible: false;
              Group {
                Anchor: (Width: $width, Height: ${look.length});
                HitTestVisible: false;
                Group #AimVertical {
                  Anchor: ($place, Top: 0, Width: $ACROSS, Height: ${look.length});
                  HitTestVisible: false;
                  $zones
                  ${rimmed("#AimVSpine", "Left: ${across.start(0, LINE)}, Width: $LINE, Top: 0, Height: ${look.length}")}
                  $ticks
                  $labels
                  ${rimmed("#AimVNow", "Left: ${across.start(0, NOW_LENGTH)}, Width: $NOW_LENGTH, Top: ${look.length / 2 - NOW_WIDTH / 2}, Height: $NOW_WIDTH")}
                }
              }
            }
        """.trimIndent()
    }

    private fun horizontal(look: AimLook): String {
        val height = 2 * (ALONG + look.gap)
        val along = along(look)
        val place = if (look.edge == AimEdge.ABOVE) "Top: 0" else "Bottom: 0"
        val zones = (0 until ZONES).joinToString("\n") {
            zone("#AimHZone$it", look, "Top: 0, Bottom: 0, Left: 0, Width: $ZONE_EDGE" to "Top: 0, Bottom: 0, Right: 0, Width: $ZONE_EDGE")
        }
        val ticks = (0 until ticks(look)).joinToString("\n") { rimmed("#AimHTick$it", "Left: 0, Width: $LINE, Top: ${along.start(0, MINOR)}, Height: $MINOR") }
        val labels = (0 until labels(look)).joinToString("\n") {
            "Label #AimHMark$it { Anchor: (Left: 0, Width: $LABEL_WIDTH, Top: ${along.start(LABEL_INSET, LABEL_HEIGHT)}, Height: $LABEL_HEIGHT); Text: \"\"; $TEXT, Alignment: Center); HitTestVisible: false; }"
        }
        return """
            Group {
              Anchor: (Full: 0);
              LayoutMode: CenterMiddle;
              HitTestVisible: false;
              Group {
                Anchor: (Width: ${look.length}, Height: $height);
                HitTestVisible: false;
                Group #AimHorizontal {
                  Anchor: (Left: 0, $place, Width: ${look.length}, Height: $ALONG);
                  HitTestVisible: false;
                  $zones
                  ${rimmed("#AimHSpine", "Left: 0, Width: ${look.length}, Top: ${along.start(0, LINE)}, Height: $LINE")}
                  $ticks
                  $labels
                  ${rimmed("#AimHNow", "Left: ${look.length / 2 - NOW_WIDTH / 2}, Width: $NOW_WIDTH, Top: ${along.start(0, NOW_LENGTH)}, Height: $NOW_LENGTH")}
                }
              }
            }
        """.trimIndent()
    }

    fun fill(ui: UICommandBuilder, prefix: String, view: AimView, look: AimLook) {
        fun at(id: String) = if (prefix.isEmpty()) id else "$prefix $id"
        val half = look.length / 2 / PIXELS_PER_DEGREE
        if (look.vertical) {
            val across = across(look)
            val middle = view.steadyElevation ?: view.elevation
            fun y(angle: Double) = (look.length / 2 - (angle - middle) * PIXELS_PER_DEGREE).roundToInt()
            val firstTick = floor((middle + half) / TICK_DEGREES) * TICK_DEGREES
            for (i in 0 until ticks(look)) {
                val angle = firstTick - i * TICK_DEGREES
                val y = y(angle)
                ui.set(at("#AimVTick$i.Visible"), y in 0..look.length)
                ui.setObject(at("#AimVTick$i.Anchor"), box(across.start(0, length(angle)), y - LINE / 2, length(angle), LINE))
            }
            val firstLabel = floor((middle + half) / LABEL_DEGREES) * LABEL_DEGREES
            for (i in 0 until labels(look)) {
                val angle = firstLabel - i * LABEL_DEGREES
                val top = y(angle) - LABEL_HEIGHT / 2
                ui.set(at("#AimVMark$i.Visible"), top in 0..look.length - LABEL_HEIGHT)
                ui.set(at("#AimVMark$i.Text"), "${angle.roundToInt()}°")
                ui.setObject(at("#AimVMark$i.Anchor"), box(across.start(LABEL_INSET, ACROSS - LABEL_INSET), top, ACROSS - LABEL_INSET, LABEL_HEIGHT))
            }
            for (i in 0 until ZONES) {
                val zone = view.vertical.getOrNull(i)?.let { (low, high) -> clip(y(high), y(low), look.length) }
                ui.set(at("#AimVZone$i.Visible"), zone != null)
                if (zone != null) ui.setObject(at("#AimVZone$i.Anchor"), box(across.start(0, ZONE_DEPTH), zone.first, ZONE_DEPTH, zone.second - zone.first))
            }
            ui.setObject(at("#AimVNow.Anchor"), box(across.start(0, NOW_LENGTH), (y(view.elevation) - NOW_WIDTH / 2).coerceIn(0, look.length - NOW_WIDTH), NOW_LENGTH, NOW_WIDTH))
        }
        if (look.horizontal) {
            val along = along(look)
            val middle = view.steadyHeading ?: view.heading
            fun x(heading: Double) = (look.length / 2 + Math.IEEEremainder(heading - middle, 360.0) * PIXELS_PER_DEGREE).roundToInt()
            val firstTick = ceil((middle - half) / TICK_DEGREES) * TICK_DEGREES
            for (i in 0 until ticks(look)) {
                val heading = firstTick + i * TICK_DEGREES
                val x = x(heading)
                ui.set(at("#AimHTick$i.Visible"), x in 0..look.length)
                ui.setObject(at("#AimHTick$i.Anchor"), box(x - LINE / 2, along.start(0, length(heading)), LINE, length(heading)))
            }
            val firstLabel = ceil((middle - half) / LABEL_DEGREES) * LABEL_DEGREES
            for (i in 0 until labels(look)) {
                val heading = Math.floorMod((firstLabel + i * LABEL_DEGREES).roundToInt(), 360)
                val left = x(heading.toDouble()) - LABEL_WIDTH / 2
                ui.set(at("#AimHMark$i.Visible"), left in 0..look.length - LABEL_WIDTH)
                if (heading % COMPASS_DEGREES == 0) ui.set(at("#AimHMark$i.Text"), Message.translation("server.crity.aim.compass.${COMPASS[heading / COMPASS_DEGREES]}"))
                else ui.set(at("#AimHMark$i.Text"), "$heading°")
                ui.setObject(at("#AimHMark$i.Anchor"), box(left, along.start(LABEL_INSET, LABEL_HEIGHT), LABEL_WIDTH, LABEL_HEIGHT))
            }
            for (i in 0 until ZONES) {
                val zone = view.horizontal.getOrNull(i)?.let { (low, high) -> x(low).let { start -> clip(start, start + ((high - low) * PIXELS_PER_DEGREE).roundToInt(), look.length) } }
                ui.set(at("#AimHZone$i.Visible"), zone != null)
                if (zone != null) ui.setObject(at("#AimHZone$i.Anchor"), box(zone.first, along.start(0, ZONE_DEPTH), zone.second - zone.first, ZONE_DEPTH))
            }
            ui.setObject(at("#AimHNow.Anchor"), box((x(view.heading) - NOW_WIDTH / 2).coerceIn(0, look.length - NOW_WIDTH), along.start(0, NOW_LENGTH), NOW_WIDTH, NOW_LENGTH))
        }
    }

    private fun length(angle: Double) = if (Math.floorMod(angle.roundToInt(), LABEL_DEGREES) == 0) MAJOR else MINOR

    private fun clip(from: Int, to: Int, length: Int): Pair<Int, Int>? {
        val start = from.coerceIn(0, length)
        val end = to.coerceIn(0, length)
        return if (end - start >= 1) start to end else null
    }

    private fun box(left: Int, top: Int, width: Int, height: Int) = Anchor().apply {
        setLeft(Value.of(left))
        setTop(Value.of(top))
        setWidth(Value.of(width))
        setHeight(Value.of(height))
    }
}

class AimHud(player: PlayerRef, private var look: AimLook) : CustomUIHud(player, KEY) {
    private var shown: AimView? = null

    override fun build(builder: UICommandBuilder) {
        builder.appendInline(null, AimPanel.markup(look))
    }

    fun show(next: AimLook, view: AimView) {
        if (next.sameAs(look)) {
            if (view == shown) return
        } else {
            look = next
            update(true, UICommandBuilder().also(::build))
        }
        shown = view
        val builder = UICommandBuilder()
        AimPanel.fill(builder, "", view, look)
        update(false, builder)
    }

    companion object {
        const val KEY = "CrityAim"
    }
}
