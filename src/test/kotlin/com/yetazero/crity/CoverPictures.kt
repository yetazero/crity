package com.yetazero.crity

import com.yetazero.crity.damage.Animation
import com.yetazero.crity.damage.DamageText
import com.yetazero.crity.damage.Hit
import com.yetazero.crity.heal.HealNumbers
import com.yetazero.crity.health.HealthLayout
import com.yetazero.crity.reticle.ReticleDrawing
import com.yetazero.crity.settings.BarStyle
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.Preset
import com.yetazero.crity.settings.Show
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.TextLayout
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.File
import java.util.Locale
import javax.imageio.ImageIO

fun main(args: Array<String>) {
    val fonts = File(args[0])
    val bold = Font.createFont(Font.TRUETYPE_FONT, fonts.resolve("NunitoSans-ExtraBold.ttf"))
    val out = File(args[1])
    out.deleteRecursively()
    val styles = Preset.entries.associate { it.name.lowercase(Locale.ROOT) to it.look() } + ("game" to Look().apply {
        damageNumbers = Show.GAME
        healthBar = Show.GAME
        reticle.enabled = false
        heal.enabled = false
    })
    for ((name, look) in styles) Cover(look, bold, out.resolve(name).also { it.mkdirs() }).draw()
    println("COVER_OK ${out.path}")
}

private class Cover(private val look: Look, private val font: Font, private val folder: File) {
    private val numbers = numberSamples()

    fun draw() {
        numbers.forEachIndexed { index, (name, text, color) -> save("damage_${index + 1}_$name", number(text, color, damageSize())) }
        if (look.heal.enabled) save("heal", number(HealNumbers.text(15f, look.heal), look.heal.color, HEAL_SIZE))
        if (look.healthBar == Show.CRITY) save("health_bar", healthBar())
        if (look.reticle.enabled) {
            save("reticle_melee", trim(ReticleDrawing.raster(look.reticle.melee)))
            save("reticle_ranged", trim(ReticleDrawing.raster(look.reticle.ranged)))
        }
        save("overlay_1920x1080", overlay())
    }

    private fun numberSamples(): List<Triple<String, String, String>> {
        if (look.damageNumbers == Show.HIDDEN) return emptyList()
        if (look.damageNumbers == Show.GAME) return SAMPLE_AMOUNTS.map { Triple("hit", it.toInt().toString(), "#ffffff") }
        val rules = look.damage.rules.filter { it.enabled }
        if (rules.isEmpty()) return listOf(Triple("hit", DamageText.label(Hit(27f, 0.5f), look.damage)!!.text, look.damage.color))
        return rules.mapIndexed { index, rule ->
            val amount = SAMPLE_AMOUNTS[(rules.size - 1 - index).coerceAtMost(SAMPLE_AMOUNTS.lastIndex)]
            val label = DamageText.label(Hit(amount, (rule.fromRatio + 0.02f).coerceAtMost(1f)), look.damage.onlyRule(rule))!!
            Triple(rule.id, label.text, String.format(Locale.ROOT, "#%06x", label.rgb))
        }
    }

    private fun damageSize() = if (look.damageNumbers == Show.GAME) GAME_SIZE else when (Animation.of(look.damage.animation)) {
        Animation.HUGE -> 96f
        Animation.SMALL -> 40f
        Animation.RISE -> 44f
        Animation.BURST -> 54f
    }

    private fun number(text: String, color: String, size: Float): BufferedImage {
        val sized = font.deriveFont(size * SCALE)
        val probe = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics()
        val layout = TextLayout(text, sized, probe.fontRenderContext)
        probe.dispose()
        val outline = size * SCALE * 0.09f
        val pad = (outline * 2).toInt() + 8
        val bounds = layout.bounds
        val image = BufferedImage(bounds.width.toInt() + pad * 2, bounds.height.toInt() + pad * 2, BufferedImage.TYPE_INT_ARGB)
        paint(image) { pen ->
            val shape = layout.getOutline(AffineTransform.getTranslateInstance(pad - bounds.x, pad - bounds.y))
            pen.color = Color(0, 0, 0, 200)
            pen.stroke = BasicStroke(outline * 2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            pen.draw(shape)
            pen.color = color(color)
            pen.fill(shape)
        }
        return image
    }

    private fun healthBar(): BufferedImage {
        val health = look.health
        val layout = HealthLayout(health)
        val image = BufferedImage(layout.boxWidth * SCALE.toInt(), layout.boxHeight * SCALE.toInt(), BufferedImage.TYPE_INT_ARGB)
        paint(image) { pen ->
            pen.scale(SCALE.toDouble(), SCALE.toDouble())
            val geometry = BarGeometry(health, layout)
            if (health.style == BarStyle.CLASSIC.name) rect(pen, 0, 0, layout.boxWidth, layout.boxHeight, health.panelColor, health.panelOpacity)
            if (health.style == BarStyle.BRACKET.name) rect(pen, geometry.left - 2, geometry.top - 2, geometry.width + 4, geometry.height + 4, health.color)
            if (health.style == BarStyle.SEGMENTED.name) {
                val cell = (geometry.width - BarGeometry.GAP * (health.segments - 1)).toFloat() / health.segments
                for (i in 0 until health.segments) {
                    val color = when {
                        i < (health.segments * HEALTH).toInt() -> health.color
                        health.trail && i < (health.segments * TRAIL).toInt() -> health.trailColor
                        else -> health.emptyColor
                    }
                    rect(pen, geometry.left + (i * (cell + BarGeometry.GAP)).toInt(), geometry.top, cell.toInt(), geometry.height, color)
                }
            } else if (health.style != BarStyle.TEXT.name) {
                rect(pen, geometry.left, geometry.top, geometry.width, geometry.height, health.emptyColor)
                if (health.trail) rect(pen, geometry.left, geometry.top, (geometry.width * TRAIL).toInt(), geometry.height, health.trailColor)
                rect(pen, geometry.left, geometry.top, (geometry.width * HEALTH).toInt(), geometry.height, health.color)
            }
            if (health.showText || health.style == BarStyle.TEXT.name) {
                val text = layout.text(HEALTH * 100f, 100f)
                pen.font = font.deriveFont(health.textSize.toFloat())
                val width = pen.fontMetrics.stringWidth(text)
                val lineTop = if (geometry.textAbove > 0) 0 else 0
                val lineHeight = if (geometry.textAbove > 0) geometry.textAbove - 2 else layout.boxHeight
                val baseline = lineTop + (lineHeight + pen.fontMetrics.ascent - pen.fontMetrics.descent) / 2f
                pen.color = Color(0, 0, 0, 170)
                pen.drawString(text, (layout.boxWidth - width) / 2f + 1, baseline + 1)
                pen.color = color(health.textColor)
                pen.drawString(text, (layout.boxWidth - width) / 2f, baseline)
            }
        }
        return image
    }

    private fun overlay(): BufferedImage {
        val image = BufferedImage(SCREEN_W, SCREEN_H, BufferedImage.TYPE_INT_ARGB)
        paint(image) { pen ->
            val centreX = SCREEN_W / 2
            val centreY = SCREEN_H / 2
            if (look.reticle.enabled) {
                val reticle = ReticleDrawing.raster(look.reticle.melee)
                pen.drawImage(reticle, centreX - reticle.width / 2, centreY - reticle.height / 2, null)
            }
            if (look.healthBar == Show.CRITY) {
                val bar = healthBar()
                val width = bar.width / SCALE.toInt()
                val height = bar.height / SCALE.toInt()
                pen.drawImage(bar, centreX - width / 2 + look.health.x, look.health.y, width, height, null)
            }
            numbers.forEachIndexed { index, (_, text, color) ->
                val picture = number(text, color, damageSize())
                val (x, y) = NUMBER_SPOTS[index % NUMBER_SPOTS.size]
                pen.drawImage(picture, centreX + x, centreY + y, picture.width / SCALE.toInt(), picture.height / SCALE.toInt(), null)
            }
            if (look.heal.enabled) {
                val heal = number(HealNumbers.text(15f, look.heal), look.heal.color, HEAL_SIZE)
                pen.drawImage(heal, centreX - 420, centreY + 40, heal.width / SCALE.toInt(), heal.height / SCALE.toInt(), null)
            }
        }
        return image
    }

    private class BarGeometry(health: com.yetazero.crity.settings.HealthLook, layout: HealthLayout) {
        val inset = when (health.style) {
            BarStyle.CLASSIC.name -> health.padding
            BarStyle.BRACKET.name -> 3
            else -> 0
        }
        val textAbove = if (health.showText && health.style in setOf(BarStyle.SLIM.name, BarStyle.BRACKET.name, BarStyle.SEGMENTED.name)) health.textSize + 8 else 0
        val left = inset
        val top = if (textAbove > 0) textAbove else inset
        val width = layout.barLength
        val height = layout.barThickness

        companion object {
            const val GAP = 3
        }
    }

    private fun rect(pen: Graphics2D, x: Int, y: Int, width: Int, height: Int, color: String, alpha: Float = 1f) {
        pen.color = color(color, alpha)
        pen.fillRect(x, y, width, height)
    }

    private fun color(hex: String, alpha: Float = 1f): Color {
        val rgb = hex.removePrefix("#").toInt(16)
        return Color((rgb shr 16) and 255, (rgb shr 8) and 255, rgb and 255, (alpha.coerceIn(0f, 1f) * 255).toInt())
    }

    private fun paint(image: BufferedImage, draw: (Graphics2D) -> Unit) {
        val pen = image.createGraphics()
        try {
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            pen.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            pen.composite = AlphaComposite.SrcOver
            draw(pen)
        } finally {
            pen.dispose()
        }
    }

    private fun trim(image: BufferedImage): BufferedImage {
        var minX = image.width; var minY = image.height; var maxX = -1; var maxY = -1
        for (y in 0 until image.height) for (x in 0 until image.width) if (image.getRGB(x, y) ushr 24 != 0) {
            minX = minOf(minX, x); minY = minOf(minY, y); maxX = maxOf(maxX, x); maxY = maxOf(maxY, y)
        }
        if (maxX < 0) return image
        return upscale(image.getSubimage(maxOf(0, minX - 4), maxOf(0, minY - 4), minOf(image.width, maxX + 5) - maxOf(0, minX - 4), minOf(image.height, maxY + 5) - maxOf(0, minY - 4)))
    }

    private fun upscale(image: BufferedImage): BufferedImage {
        val scale = SCALE.toInt()
        val big = BufferedImage(image.width * scale, image.height * scale, BufferedImage.TYPE_INT_ARGB)
        val pen = big.createGraphics()
        pen.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
        pen.drawImage(image, 0, 0, big.width, big.height, null)
        pen.dispose()
        return big
    }

    private fun save(name: String, image: BufferedImage) {
        ImageIO.write(image, "png", folder.resolve("$name.png"))
    }

    companion object {
        const val SCALE = 2f
        const val HEALTH = 0.65f
        const val TRAIL = 0.8f
        const val HEAL_SIZE = 64f
        const val GAME_SIZE = 48f
        const val SCREEN_W = 1920
        const val SCREEN_H = 1080
        val SAMPLE_AMOUNTS = listOf(8f, 19f, 34f, 52f, 87f, 124f)
        val NUMBER_SPOTS = listOf(-40 to -330, 330 to -250, 140 to -110, -620 to -250, 520 to 30, -560 to 60)
    }
}
