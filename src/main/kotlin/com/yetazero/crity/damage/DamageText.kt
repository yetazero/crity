package com.yetazero.crity.damage

import com.yetazero.crity.settings.DamageLook
import kotlin.math.roundToLong
import kotlin.random.Random

data class Hit(val amount: Float, val ratio: Float, val cause: String = "", val weapon: String = "", val tags: Set<String> = emptySet())

data class Label(val text: String, val rgb: Int)

object DamageText {
    const val CRITICAL = "critical"
    const val LONGEST = 160

    fun label(hit: Hit, look: DamageLook): Label? {
        if (!hit.amount.isFinite() || hit.amount <= 0f) return null
        val ratio = if (hit.ratio.isFinite()) hit.ratio.coerceIn(0f, 1f) else 0f
        val rule = look.rules.firstOrNull { it.matches(ratio, hit.amount, hit.cause, hit.weapon, hit.tags) }
        val pattern = if (rule?.id == CRITICAL && !look.criticalLabel) "{amount}" else rule?.text ?: look.text
        val text = pattern.replace("{amount}", number(hit.amount)).replace("{cause}", hit.cause).take(LONGEST)
        return Label(text, EntityText.rgb(rule?.color ?: look.color))
    }

    fun total(amount: Float, strongest: Hit?, look: DamageLook): Label {
        val color = strongest?.takeIf { look.totalByRule }?.let { label(it, look)?.rgb } ?: EntityText.rgb(look.totalColor)
        return Label(look.totalText.replace("{amount}", number(amount)).take(LONGEST), color)
    }

    fun angle(hitAngle: Float, look: DamageLook, random: Random = Random.Default): Float = when {
        look.spread -> look.spreadFrom + random.nextFloat() * (look.spreadTo - look.spreadFrom)
        hitAngle.isFinite() -> hitAngle
        else -> 0f
    }

    private fun number(amount: Float): String = amount.roundToLong().toString()
}
