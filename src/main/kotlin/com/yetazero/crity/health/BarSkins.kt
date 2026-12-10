package com.yetazero.crity.health

import com.yetazero.crity.api.BarSkin
import com.yetazero.crity.api.BarText
import com.yetazero.crity.settings.BarStyle
import com.yetazero.crity.settings.Choices
import java.util.Locale

object BarSkins {
    val choices = Choices<BarSkin>(BarStyle.CLASSIC.name).also { choices ->
        for (style in BarStyle.entries) choices.add(style.name, "server.crity.pick.barstyle.${style.name.lowercase(Locale.ROOT)}", skin(style))
    }

    private fun skin(style: BarStyle) = when (style) {
        BarStyle.CLASSIC -> BarSkin(text = BarText.OVER, panel = true)
        BarStyle.SLIM -> BarSkin(inset = 0, thickest = 8)
        BarStyle.TEXT -> BarSkin(inset = 0, text = BarText.ONLY)
        BarStyle.BRACKET -> BarSkin(inset = 3, frame = true)
        BarStyle.SEGMENTED -> BarSkin(inset = 0, segmented = true)
    }
}
