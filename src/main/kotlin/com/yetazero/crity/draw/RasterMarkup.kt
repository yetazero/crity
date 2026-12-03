package com.yetazero.crity.draw

import java.awt.image.BufferedImage
import java.util.Locale
import kotlin.math.abs

object RasterMarkup {
    private const val ALPHA_LEVELS = 4

    private data class Run(val start: Int, val length: Int, val color: Int)
    private class Box(val left: Int, val top: Int, val width: Int, var height: Int, val color: Int)

    fun of(image: BufferedImage, colors: List<String>, opacities: List<Float>): String {
        val palette = colors.map { it.removePrefix("#").toInt(16) }.distinct()
        val alphas = (opacities.flatMap { opacity ->
            val alpha = (opacity * 255).toInt()
            (1..ALPHA_LEVELS).map { level -> alpha * level / ALPHA_LEVELS }
        } + 1).filter { it > 0 }.distinct()
        fun pixel(x: Int, y: Int): Int {
            val rgba = image.getRGB(x, y)
            val coverage = rgba ushr 24
            if (coverage == 0) return 0
            val rgb = rgba and 0xffffff
            val color = if (rgb in palette) rgb else palette.minBy { candidate ->
                listOf(0, 8, 16).sumOf { shift -> val delta = ((rgb shr shift) and 255) - ((candidate shr shift) and 255); delta * delta }
            }
            return color or (alphas.minBy { abs(it - coverage) } shl 24)
        }
        val snapped = IntArray(image.width * image.height) { pixel(it % image.width, it / image.width) }
        val rows = boxes(image.width, image.height) { along, across -> snapped[across * image.width + along] }
        val columns = boxes(image.height, image.width) { along, across -> snapped[along * image.width + across] }
            .map { Box(it.top, it.left, it.height, it.width, it.color) }
        return buildString {
            append("Group { Anchor: (Width: ${image.width}, Height: ${image.height}); HitTestVisible: false;\n")
            for (box in if (columns.size < rows.size) columns else rows) {
                val color = String.format(Locale.ROOT, "#%06x(%.3f)", box.color and 0xffffff, (box.color ushr 24) / 255.0)
                append("Group { Anchor: (Left: ${box.left}, Top: ${box.top}, Width: ${box.width}, Height: ${box.height}); Background: $color; HitTestVisible: false; }\n")
            }
            append('}')
        }
    }

    private fun boxes(length: Int, lines: Int, at: (Int, Int) -> Int): List<Box> {
        val boxes = mutableListOf<Box>()
        var previous = emptyMap<Run, Box>()
        for (line in 0 until lines) {
            val current = mutableMapOf<Run, Box>()
            var along = 0
            while (along < length) {
                val color = at(along, line)
                val start = along++
                while (along < length && at(along, line) == color) along++
                if (color == 0) continue
                val run = Run(start, along - start, color)
                current[run] = previous[run]?.also { it.height++ } ?: Box(start, line, along - start, 1, color).also { boxes.add(it) }
            }
            previous = current
        }
        return boxes
    }
}
