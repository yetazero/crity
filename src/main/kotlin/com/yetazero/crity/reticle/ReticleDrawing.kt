package com.yetazero.crity.reticle

import com.yetazero.crity.draw.RasterMarkup
import com.yetazero.crity.settings.CenterShape
import com.yetazero.crity.settings.ReticleDesign
import com.yetazero.crity.settings.ReticleShape
import com.yetazero.crity.settings.document
import org.bson.BsonDocument
import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.geom.AffineTransform
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object ReticleDrawing {
    const val SIZE = 256
    private const val CACHED = 32
    private val cache = object : LinkedHashMap<BsonDocument, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<BsonDocument, String>) = size > CACHED
    }

    @Synchronized
    fun markup(design: ReticleDesign): String = cache.getOrPut(ReticleDesign.CODEC.document(design)) { markup(raster(design), design) }

    fun raster(p: ReticleDesign): BufferedImage {
        val body = Area()
        val pen = BasicStroke(p.thickness.toFloat(), if (p.roundEnds) BasicStroke.CAP_ROUND else BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND)
        fun add(shape: Shape) { body.add(Area(pen.createStrokedShape(shape))) }
        fun line(x1: Double, y1: Double, x2: Double, y2: Double) = add(Path2D.Double().apply { moveTo(x1, y1); lineTo(x2, y2) })
        fun ring(radius: Double) = add(Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2))
        fun polygon(count: Int, radius: Double, angle: Double = -PI / 2, inner: Double? = null) {
            add(Path2D.Double().apply {
                for (i in 0 until count) {
                    val a = angle + 2 * PI * i / count
                    val r = if (inner != null && i % 2 == 1) inner else radius
                    if (i == 0) moveTo(cos(a) * r, sin(a) * r) else lineTo(cos(a) * r, sin(a) * r)
                }
                closePath()
            })
        }
        val r = p.size.toDouble()
        fun cross(diagonal: Boolean = false, top: Boolean = true, joined: Boolean = false) {
            for (i in 0..3) {
                if (!top && i == 3) continue
                val angle = i * PI / 2 + if (diagonal) PI / 4 else 0.0
                val start = if (joined) 0.0 else p.gap.toDouble()
                val end = p.gap + p.armLength.toDouble()
                line(cos(angle) * start, sin(angle) * start, cos(angle) * end, sin(angle) * end)
            }
        }
        when (p.shape) {
            ReticleShape.DOT -> body.add(Area(Ellipse2D.Double(-r / 2, -r / 2, r, r)))
            ReticleShape.CROSS -> cross()
            ReticleShape.PLUS -> cross(joined = true)
            ReticleShape.T_CROSS -> cross(top = false)
            ReticleShape.X_CROSS -> cross(diagonal = true)
            ReticleShape.RING -> ring(r)
            ReticleShape.DOUBLE_RING -> { ring(r); ring(maxOf(2.0, r - p.gap - p.thickness)) }
            ReticleShape.RING_CROSS -> { ring(r); cross() }
            ReticleShape.DIAMOND -> polygon(4, r)
            ReticleShape.DIAMOND_CROSS -> { polygon(4, r); cross() }
            ReticleShape.SQUARE -> add(Rectangle2D.Double(-r, -r, r * 2, r * 2))
            ReticleShape.BRACKETS -> for (x in listOf(-1, 1)) for (y in listOf(-1, 1)) {
                val length = minOf(p.armLength.toDouble(), r)
                add(Path2D.Double().apply {
                    moveTo(x * (r - length), y * r); lineTo(x * r, y * r); lineTo(x * r, y * (r - length))
                })
            }
            ReticleShape.CHEVRON -> add(Path2D.Double().apply { moveTo(-r, r); lineTo(0.0, 0.0); lineTo(r, r) })
            ReticleShape.TRIANGLE -> polygon(3, r)
            ReticleShape.HEXAGON -> polygon(6, r, 0.0)
            ReticleShape.STAR -> polygon(10, r, inner = r * 0.45)
        }
        val transform = AffineTransform().apply {
            translate(SIZE / 2.0 + p.shiftRight, SIZE / 2.0 + p.shiftDown)
            scale(p.width / 100.0, p.height / 100.0)
            rotate(Math.toRadians(p.rotation.toDouble()))
        }
        val main = body.createTransformedArea(transform)
        val image = BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            fun draw(shape: Shape, color: String, opacity: Float) {
                g.color = Color((color.removePrefix("#").toInt(16) and 0xffffff) or ((opacity * 255).toInt().coerceIn(0, 255) shl 24), true)
                g.fill(shape)
            }
            fun outlined(shape: Shape, color: String, opacity: Float, occupied: Shape? = null) {
                if (p.outline > 0 && p.outlineOpacity > 0) {
                    val outline = Area(BasicStroke(p.outline * 2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(shape))
                    outline.subtract(Area(shape))
                    if (occupied != null) outline.subtract(Area(occupied))
                    draw(outline, p.outlineColor, p.outlineOpacity * opacity)
                }
                draw(shape, color, opacity)
            }
            outlined(main, p.color, p.opacity)
            if (p.center) {
                val size = p.centerSize.toDouble()
                val center: Shape = when (p.centerShape) {
                    CenterShape.DOT -> Ellipse2D.Double(-size / 2, -size / 2, size, size)
                    CenterShape.SQUARE -> Rectangle2D.Double(-size / 2, -size / 2, size, size)
                    CenterShape.DIAMOND -> Path2D.Double().apply { moveTo(0.0, -size / 2); lineTo(size / 2, 0.0); lineTo(0.0, size / 2); lineTo(-size / 2, 0.0); closePath() }
                    CenterShape.RING -> BasicStroke(1f).createStrokedShape(Ellipse2D.Double(-size / 2, -size / 2, size, size))
                }
                val atCenter = AffineTransform.getTranslateInstance(SIZE / 2.0 + p.shiftRight, SIZE / 2.0 + p.shiftDown).createTransformedShape(center)
                outlined(atCenter, p.centerColor, p.centerOpacity, main)
            }
        } finally { g.dispose() }
        return image
    }

    private fun markup(image: BufferedImage, design: ReticleDesign) = RasterMarkup.of(image,
        listOf(design.color, design.outlineColor, design.centerColor),
        listOf(design.opacity, design.centerOpacity, design.opacity * design.outlineOpacity, design.centerOpacity * design.outlineOpacity))
}
