package com.yetazero.crity.damage

import com.yetazero.crity.settings.Choices
import java.util.Locale

enum class Animation(val asset: String) {
    BURST("CrityCombat"), SMALL("CrityCombatSmall"), RISE("CrityCombatRise"), HUGE("CrityCombatHuge");

    companion object {
        fun of(asset: String) = entries.firstOrNull { it.asset == asset } ?: BURST
    }
}

object TextAnimations {
    val choices = Choices<Unit>(Animation.BURST.asset).also { choices ->
        for (animation in Animation.entries) choices.add(animation.asset, "server.crity.pick.animation.${animation.name.lowercase(Locale.ROOT)}", Unit)
    }
}
