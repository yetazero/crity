package com.yetazero.crity.damage

import com.hypixel.hytale.protocol.Color
import com.hypixel.hytale.server.core.modules.entityui.asset.CombatTextUIComponent
import com.hypixel.hytale.server.core.modules.entityui.asset.EntityUIComponent
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.Show

object EntityText {
    const val GAME_TEXT = "CombatText"
    const val GAME_BAR = "Healthbar"

    fun template(vararg wanted: String): Int? {
        val map = EntityUIComponent.getAssetMap()
        return wanted.map(map::getIndex).firstOrNull { it >= 0 && map.getAsset(it) is CombatTextUIComponent }
    }

    const val CRITY_TEXT = "CrityCombat"

    fun template(look: Look): Int? =
        if (look.damageNumbers == Show.GAME) template(GAME_TEXT) else template(look.damage.animation, CRITY_TEXT, GAME_TEXT)

    fun components(shown: IntArray, text: Int?, healthBar: Show): IntArray {
        val map = EntityUIComponent.getAssetMap()
        val bar = map.getIndex(GAME_BAR)
        val result = shown.filterNot { map.getAsset(it) is CombatTextUIComponent }.toMutableSet()
        if (bar >= 0) if (healthBar == Show.GAME) result.add(bar) else result.remove(bar)
        text?.let(result::add)
        return result.toIntArray()
    }

    fun color(rgb: Int) = Color((rgb shr 16).toByte(), (rgb shr 8).toByte(), rgb.toByte())
}
