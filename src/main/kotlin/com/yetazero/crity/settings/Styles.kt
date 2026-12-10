package com.yetazero.crity.settings

import java.util.Locale

object Styles {
    val FIRST = Preset.CLASSIC.name

    val choices = Choices<() -> Look>(FIRST).also { choices ->
        for (preset in Preset.entries) choices.add(preset.name, "server.crity.preset.${preset.name.lowercase(Locale.ROOT)}", preset::look)
    }

    fun look(id: String): Look = choices[id].value().copy().clean()
}
