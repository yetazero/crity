package com.yetazero.crity.damage

import com.yetazero.crity.api.TextContext
import com.yetazero.crity.api.TextPlaceholder
import java.util.concurrent.ConcurrentHashMap

object Placeholders {
    private val NAME = Regex("[A-Za-z]{1,32}")
    private val USED = Regex("\\{([A-Za-z]{1,32})}")
    private val BUILT_IN = setOf("amount", "cause", "current", "max", "percent")
    private val known = ConcurrentHashMap<String, TextPlaceholder>()

    fun add(name: String, placeholder: TextPlaceholder) {
        require(name.matches(NAME) && name !in BUILT_IN) { "a placeholder name is 1 to 32 letters and not one of $BUILT_IN: $name" }
        known[name] = placeholder
    }

    fun fill(text: String, context: () -> TextContext): String {
        if (known.isEmpty() || '{' !in text) return text
        val about = context()
        return USED.replace(text) { match -> known[match.groupValues[1]]?.value(about) ?: match.value }
    }
}
