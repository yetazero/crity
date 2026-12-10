package com.yetazero.crity.damage

import com.hypixel.hytale.protocol.Color
import com.hypixel.hytale.server.core.modules.entityui.asset.CombatTextUIComponent
import com.hypixel.hytale.server.core.modules.entityui.asset.EntityUIComponent
import com.hypixel.hytale.server.core.modules.i18n.I18nModule
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.Show

data class TextStyle(val template: Int?, val healthBar: Show) {
    companion object {
        fun of(look: Look) = TextStyle(EntityText.template(look), look.healthBar)
    }
}

object EntityText {
    const val GAME_TEXT = "CombatText"
    const val GAME_BAR = "Healthbar"
    const val CRITY_TEXT = "CrityCombat"

    fun template(vararg wanted: String): Int? {
        val map = EntityUIComponent.getAssetMap()
        return wanted.map(map::getIndex).firstOrNull { it >= 0 && map.getAsset(it) is CombatTextUIComponent }
    }

    fun template(look: Look): Int? =
        if (look.damageNumbers == Show.GAME) template(GAME_TEXT) else template(look.damage.animation, CRITY_TEXT, GAME_TEXT)

    fun components(shown: IntArray, style: TextStyle): IntArray {
        val map = EntityUIComponent.getAssetMap()
        val bar = map.getIndex(GAME_BAR)
        val result = shown.filterNot { map.getAsset(it) is CombatTextUIComponent }.toMutableSet()
        if (bar >= 0) if (style.healthBar == Show.GAME) result.add(bar) else result.remove(bar)
        style.template?.let(result::add)
        return result.toIntArray()
    }

    fun color(rgb: Int) = Color((rgb shr 16).toByte(), (rgb shr 8).toByte(), rgb.toByte())

    fun rgb(color: String) = color.removePrefix("#").toInt(16)

    fun rgb(color: Color) = (color.red.toInt() and 255 shl 16) or (color.green.toInt() and 255 shl 8) or (color.blue.toInt() and 255)

    fun translated(language: String?, key: String): String {
        val i18n = I18nModule.get()
        return i18n.getMessage(language ?: I18nModule.DEFAULT_LANGUAGE, key) ?: i18n.getMessage(I18nModule.DEFAULT_LANGUAGE, key) ?: key
    }
}
