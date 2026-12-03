package com.yetazero.crity.damage

import com.yetazero.crity.settings.DamageLook

import kotlin.math.roundToLong
import kotlin.random.Random

data class Hit(val amount: Float, val ratio: Float, val cause: String = "", val weapon: String = "")

data class Label(val text: String, val rgb: Int)

object DamageText {
    fun label(hit: Hit, look: DamageLook): Label? {
        if (!hit.amount.isFinite() || hit.amount <= 0f) return null
        val ratio = if (hit.ratio.isFinite()) hit.ratio.coerceIn(0f, 1f) else 0f
        val rule = look.rules.firstOrNull { it.matches(ratio, hit.amount, hit.cause, hit.weapon) }
        val number = number(hit.amount)
        val pattern = if (rule?.id == CRITICAL && !look.criticalLabel) "{amount}" else rule?.text ?: look.text
        val text = pattern.replace("{amount}", number).replace("{cause}", hit.cause).take(160)
        return Label(text, (rule?.color ?: look.color).removePrefix("#").toInt(16))
    }

    fun total(amount: Float, strongest: Hit?, look: DamageLook): Label {
        val color = strongest?.takeIf { look.totalByRule }?.let { label(it, look)?.rgb } ?: look.totalColor.removePrefix("#").toInt(16)
        return Label(look.totalText.replace("{amount}", number(amount)).take(160), color)
    }

    private fun number(amount: Float): String = amount.roundToLong().toString()

    fun angle(hitAngle: Float, look: DamageLook, random: Random = Random.Default): Float = when {
        look.spread -> look.spreadFrom + random.nextFloat() * (look.spreadTo - look.spreadFrom)
        hitAngle.isFinite() -> hitAngle
        else -> 0f
    }

    const val CRITICAL = "critical"
}
