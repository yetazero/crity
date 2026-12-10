package com.yetazero.crity.health

import com.yetazero.crity.settings.Choices

object EffectIcons {
    val choices = Choices<String>(TargetInfo.ICONS.first()).also { choices ->
        for (icon in TargetInfo.ICONS) choices.add(icon, "server.crity.field.effect$icon", "Crity/Effects/$icon.ui")
    }
}
