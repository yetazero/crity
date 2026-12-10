package com.yetazero.crity.api

import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.settings.ReticleDesign
import java.awt.Shape

interface ReticlePen {
    fun stroke(shape: Shape)

    fun fill(shape: Shape)
}

fun interface ReticleShapeDrawer {
    fun draw(design: ReticleDesign, pen: ReticlePen)
}

enum class BarText { OVER, ABOVE, ONLY }

class BarSkin(
    val inset: Int? = null,
    val thickest: Int? = null,
    val text: BarText = BarText.ABOVE,
    val panel: Boolean = false,
    val frame: Boolean = false,
    val segmented: Boolean = false,
    val document: String? = null
)

class TextContext(
    val viewer: Ref<EntityStore>,
    val target: Ref<EntityStore>,
    val kind: CrityTextEvent.Kind,
    val damage: Damage?,
    val amount: Float,
    val language: String?
)

fun interface TextPlaceholder {
    fun value(context: TextContext): String?
}
