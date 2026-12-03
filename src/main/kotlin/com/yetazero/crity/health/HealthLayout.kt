package com.yetazero.crity.health

import com.yetazero.crity.settings.BarStyle
import com.yetazero.crity.settings.HealthLook
import com.yetazero.crity.settings.Orientation
import com.yetazero.crity.settings.Placement
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.ui.Anchor
import com.hypixel.hytale.server.core.ui.Value
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import java.util.Locale
import kotlin.math.ceil

class HealthLayout(private val look: HealthLook) {
    val vertical = look.orientation == Orientation.VERTICAL
    private val inset = when (look.style) {
        BarStyle.CLASSIC -> look.padding
        BarStyle.BRACKET -> 3
        else -> 0
    }
    val barLength = look.length - inset * 2
    val barThickness = if (look.style == BarStyle.SLIM) minOf(look.thickness, 8) else look.thickness
    private val textOverlay = if (look.style == BarStyle.CLASSIC && look.showText) look.textSize + 4 else 0
    private val textAbove = if (look.showText && (look.style in STACKED || (vertical && look.style != BarStyle.TEXT)))
        (if (vertical) (look.textSize + 4) * 2 + 8 else look.textSize + 8) else 0
    private val bracket = if (look.style == BarStyle.BRACKET) 6 else 0
    private val height = when (look.style) {
        BarStyle.CLASSIC -> maxOf(look.thickness, textOverlay) + inset * 2
        BarStyle.TEXT -> look.textSize + 8
        else -> barThickness + textAbove + bracket
    }
    val boxWidth = if (vertical) maxOf(barThickness + inset * 2, if (look.showText || look.style == BarStyle.TEXT) look.textSize * 8 else 0) else look.length
    val boxHeight = if (vertical) maxOf(barLength, textOverlay) + inset * 2 + textAbove + bracket else height
    private val barTop = if (textAbove > 0) textAbove else inset
    private val nameRow = if (look.showName) look.nameSize + 8 else 0
    val effectHeight = look.effectSize + if (look.effectTimers) TIMER_HEIGHT else 0
    private val effectsRow = if (look.showEffects) effectHeight + EFFECTS_GAP else 0
    val infoWidth = maxOf(boxWidth, if (look.showEffects) MIN_EFFECTS_WIDTH else 0)
    val infoHeight = nameRow + boxHeight + effectsRow

    fun text(current: Float, max: Float): String = look.text
        .replace("{current}", ceil(current.coerceIn(0f, max)).toLong().toString())
        .replace("{max}", ceil(max).toLong().toString())
        .replace("{percent}", if (max > 0f) "${(current / max * 100f).toInt().coerceIn(0, 100)}%" else "0%")

    fun markup(outlined: Boolean = false): String {
        val horizontal = when (look.placement) {
            Placement.TOP_LEFT, Placement.LEFT, Placement.BOTTOM_LEFT -> "Left: ${look.x}, Width: $infoWidth"
            Placement.TOP_RIGHT, Placement.RIGHT, Placement.BOTTOM_RIGHT -> "Right: ${look.x}, Width: $infoWidth"
            else -> "Left: ${look.x}, Right: ${-look.x}"
        }
        val verticalAnchor = when (look.placement) {
            Placement.TOP_LEFT, Placement.TOP, Placement.TOP_RIGHT -> "Top: ${look.y}, Height: $infoHeight"
            Placement.BOTTOM_LEFT, Placement.BOTTOM, Placement.BOTTOM_RIGHT -> "Bottom: ${look.y}, Height: $infoHeight"
            else -> "Top: ${look.y}, Bottom: ${-look.y}"
        }
        val panel = if (look.style == BarStyle.CLASSIC) "Background: ${look.panelColor}(${String.format(Locale.ROOT, "%.3f", look.panelOpacity)});" else ""
        val barWidth = if (vertical) barThickness else barLength
        val barHeight = if (vertical) barLength else barThickness
        val barLeft = if (vertical) (boxWidth - barWidth) / 2 else inset
        val barAnchor = "Left: $barLeft, Top: $barTop, Width: $barWidth, Height: $barHeight"
        val bar = if (look.style == BarStyle.SEGMENTED) segments(barAnchor) else track(barAnchor, barWidth, barHeight)
        return """
            Group {
              Anchor: ($horizontal, $verticalAnchor);
              LayoutMode: CenterMiddle;
              Group #TargetInfo {
                Anchor: (Width: $infoWidth, Height: $infoHeight);
                LayoutMode: Top;
                Label #TargetName {
                  Anchor: (Height: $nameRow);
                  Visible: ${look.showName};
                  Text: "";
                  Style: (FontSize: ${look.nameSize}, TextColor: ${look.nameColor}, Alignment: Center, RenderBold: true);
                }
                Group {
                  Anchor: (Height: $boxHeight);
                  LayoutMode: CenterMiddle;
                  Group #TargetHud {
                    Anchor: (Width: $boxWidth, Height: $boxHeight);
                    $panel
                    Group #Frame {
                      Anchor: (Left: ${barLeft - 2}, Top: ${barTop - 2}, Width: ${barWidth + 4}, Height: ${barHeight + 4});
                      Visible: ${look.style == BarStyle.BRACKET};
                      Background: ${look.color};
                    }
                    $bar
                    ${if (outlined) EDGES else ""}
                    Label #HealthText {
                      Anchor: (Left: 0, Right: 0, Top: 0, Height: ${if (textAbove > 0) textAbove - 2 else height});
                      Visible: ${look.showText || look.style == BarStyle.TEXT};
                      Text: "";
                      Style: (FontSize: ${look.textSize}, TextColor: ${look.textColor}, Alignment: Center, Wrap: true);
                    }
                  }
                }
                Group #TargetEffects { Anchor: (Height: $effectsRow, Top: $EFFECTS_GAP); LayoutMode: Center; Visible: ${look.showEffects}; }
              }
            }
        """.trimIndent()
    }

    private fun track(barAnchor: String, width: Int, height: Int) = """
              Group #BarTrack {
                Anchor: ($barAnchor);
                Visible: ${look.style != BarStyle.TEXT};
                Background: ${look.emptyColor};
                Group #PhantomFill {
                  Anchor: (Left: 0, Top: 0, Width: $width, Height: $height);
                  Visible: ${look.trail};
                  Background: ${look.trailColor};
                }
                Group #HealFill {
                  Anchor: (Left: 0, Top: 0, Width: $width, Height: $height);
                  Visible: ${look.healShown};
                  Background: ${look.healColor};
                }
                Group #HealthFill {
                  Anchor: (Left: 0, Top: 0, Width: $width, Height: $height);
                  Background: ${look.color};
                }
              }
    """.trimIndent()

    private fun segments(barAnchor: String): String {
        val gap = if (vertical) "Top: $SEGMENT_GAP" else "Right: $SEGMENT_GAP"
        val cells = (0 until look.segments).joinToString("\n") { "      Group #Segment$it { FlexWeight: 1; Anchor: ($gap); Background: ${look.emptyColor}; }" }
        return """
              Group #SegmentTrack {
                Anchor: ($barAnchor);
                LayoutMode: ${if (vertical) "Bottom" else "Left"};
$cells
              }
        """.trimIndent()
    }

    fun name(builder: UICommandBuilder, prefix: String, name: Message?) {
        if (name == null) builder.set(at(prefix, "#TargetName.Text"), "") else builder.set(at(prefix, "#TargetName.Text"), name)
    }

    fun effects(builder: UICommandBuilder, prefix: String, effects: List<ShownEffect>, before: List<ShownEffect>?) {
        val rebuilt = before == null || before.map { it.icon } != effects.map { it.icon }
        if (rebuilt) {
            builder.clear(at(prefix, "#TargetEffects"))
            effects.forEachIndexed { index, effect ->
                builder.append(at(prefix, "#TargetEffects"), "Crity/Effects/${effect.icon}.ui")
                builder.setObject(at(prefix, "#TargetEffects[$index].Anchor"), Anchor().apply {
                    setWidth(Value.of(look.effectSize))
                    setHeight(Value.of(effectHeight))
                    setRight(Value.of(EFFECTS_GAP))
                })
                builder.setObject(at(prefix, "#TargetEffects[$index] #Icon.Anchor"), Anchor().apply {
                    setWidth(Value.of(look.effectSize))
                    setHeight(Value.of(look.effectSize))
                })
            }
        }
        effects.forEachIndexed { index, effect ->
            if (rebuilt || before.getOrNull(index)?.seconds != effect.seconds) {
                builder.set(at(prefix, "#TargetEffects[$index] #Time.Text"), effect.seconds?.takeIf { look.effectTimers }?.toString().orEmpty())
            }
        }
    }

    private fun at(prefix: String, id: String) = if (prefix.isEmpty()) id else "$prefix $id"

    fun fill(builder: UICommandBuilder, prefix: String, health: Float, trail: Float, healed: Float = health) {
        fun at(id: String) = at(prefix, id)
        if (look.style == BarStyle.SEGMENTED) {
            fun count(part: Float) = ceil(part * look.segments).toInt().coerceIn(0, look.segments)
            fun reaches(i: Int, part: Float) = if (look.reverse) i >= look.segments - count(part) else i < count(part)
            for (i in 0 until look.segments) {
                val color = when {
                    reaches(i, health) -> look.color
                    look.healShown && reaches(i, healed) -> look.healColor
                    look.trail && reaches(i, trail) -> look.trailColor
                    else -> look.emptyColor
                }
                builder.set(at("#Segment$i.Background"), color)
            }
        } else {
            builder.setObject(at("#HealthFill.Anchor"), fillAnchor(health))
            builder.setObject(at("#PhantomFill.Anchor"), fillAnchor(trail))
            builder.setObject(at("#HealFill.Anchor"), fillAnchor(healed))
        }
    }

    private fun fillAnchor(part: Float) = Anchor().apply {
        val length = (barLength * part).toInt().coerceIn(0, barLength)
        val start = if (look.reverse) barLength - length else 0
        val end = barLength - length
        if (vertical) {
            setWidth(Value.of(barThickness))
            setHeight(Value.of(length))
            setLeft(Value.of(0))
            setTop(Value.of(if (look.reverse) 0 else end))
        } else {
            setWidth(Value.of(length))
            setHeight(Value.of(barThickness))
            setTop(Value.of(0))
            setLeft(Value.of(start))
        }
    }

    companion object {
        private const val SEGMENT_GAP = 3
        private const val TIMER_HEIGHT = 14
        private const val EFFECTS_GAP = 4
        private const val MIN_EFFECTS_WIDTH = 240
        private const val EDGES = "Group { Anchor: (Left: 0, Top: 0, Right: 0, Height: 2); Background: #e9d8ab; } " +
            "Group { Anchor: (Left: 0, Bottom: 0, Right: 0, Height: 2); Background: #e9d8ab; } " +
            "Group { Anchor: (Left: 0, Top: 0, Bottom: 0, Width: 2); Background: #e9d8ab; } " +
            "Group { Anchor: (Right: 0, Top: 0, Bottom: 0, Width: 2); Background: #e9d8ab; }"
        private val STACKED = setOf(BarStyle.SLIM, BarStyle.BRACKET, BarStyle.SEGMENTED)
    }
}
