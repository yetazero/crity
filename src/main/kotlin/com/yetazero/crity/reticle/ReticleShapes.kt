package com.yetazero.crity.reticle

import com.yetazero.crity.api.ReticlePen
import com.yetazero.crity.api.ReticleShapeDrawer
import com.yetazero.crity.settings.Choices
import com.yetazero.crity.settings.ReticleDesign
import com.yetazero.crity.settings.ReticleShape
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object ReticleShapes {
    val choices = Choices<ReticleShapeDrawer>(ReticleShape.CROSS.name).also { choices ->
        for (shape in ReticleShape.entries) {
            choices.add(shape.name, "server.crity.pick.reticleshape.${shape.name.lowercase(Locale.ROOT)}", ReticleShapeDrawer { design, pen -> draw(shape, design, pen) })
        }
    }

    private fun draw(shape: ReticleShape, p: ReticleDesign, pen: ReticlePen) {
        val r = p.size.toDouble()
        fun line(x1: Double, y1: Double, x2: Double, y2: Double) = pen.stroke(Path2D.Double().apply { moveTo(x1, y1); lineTo(x2, y2) })
        fun ring(radius: Double) = pen.stroke(Ellipse2D.Double(-radius, -radius, radius * 2, radius * 2))
        fun polygon(count: Int, radius: Double, angle: Double = -PI / 2, inner: Double? = null) {
            pen.stroke(Path2D.Double().apply {
                for (i in 0 until count) {
                    val a = angle + 2 * PI * i / count
                    val reach = if (inner != null && i % 2 == 1) inner else radius
                    if (i == 0) moveTo(cos(a) * reach, sin(a) * reach) else lineTo(cos(a) * reach, sin(a) * reach)
                }
                closePath()
            })
        }
        fun cross(diagonal: Boolean = false, top: Boolean = true, joined: Boolean = false) {
            for (i in 0..3) {
                if (!top && i == 3) continue
                val angle = i * PI / 2 + if (diagonal) PI / 4 else 0.0
                val start = if (joined) 0.0 else p.gap.toDouble()
                val end = p.gap + p.armLength.toDouble()
                line(cos(angle) * start, sin(angle) * start, cos(angle) * end, sin(angle) * end)
            }
        }
        when (shape) {
            ReticleShape.DOT -> pen.fill(Ellipse2D.Double(-r / 2, -r / 2, r, r))
            ReticleShape.CROSS -> cross()
            ReticleShape.PLUS -> cross(joined = true)
            ReticleShape.T_CROSS -> cross(top = false)
            ReticleShape.X_CROSS -> cross(diagonal = true)
            ReticleShape.RING -> ring(r)
            ReticleShape.DOUBLE_RING -> { ring(r); ring(maxOf(2.0, r - p.gap - p.thickness)) }
            ReticleShape.RING_CROSS -> { ring(r); cross() }
            ReticleShape.DIAMOND -> polygon(4, r)
            ReticleShape.DIAMOND_CROSS -> { polygon(4, r); cross() }
            ReticleShape.SQUARE -> pen.stroke(Rectangle2D.Double(-r, -r, r * 2, r * 2))
            ReticleShape.BRACKETS -> for (x in listOf(-1, 1)) for (y in listOf(-1, 1)) {
                val length = minOf(p.armLength.toDouble(), r)
                pen.stroke(Path2D.Double().apply {
                    moveTo(x * (r - length), y * r); lineTo(x * r, y * r); lineTo(x * r, y * (r - length))
                })
            }
            ReticleShape.CHEVRON -> pen.stroke(Path2D.Double().apply { moveTo(-r, r); lineTo(0.0, 0.0); lineTo(r, r) })
            ReticleShape.TRIANGLE -> polygon(3, r)
            ReticleShape.HEXAGON -> polygon(6, r, 0.0)
            ReticleShape.STAR -> polygon(10, r, inner = r * 0.45)
        }
    }
}
