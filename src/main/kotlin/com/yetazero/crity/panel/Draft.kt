package com.yetazero.crity.panel

import com.yetazero.crity.settings.ColorRule
import com.yetazero.crity.settings.DamageLook
import com.yetazero.crity.settings.Look

class Draft(saved: Look) {
    var saved: Look = saved.copy()
        private set
    var current: Look = saved.copy()
        private set
    val dirty get() = !current.sameAs(saved)

    fun edit(field: Field<Look>, input: String) {
        field.set(current, input)
        current.clean()
    }

    fun rule(id: String): ColorRule = current.damage.rules.first { it.id == id }

    fun editRule(id: String, field: Field<ColorRule>, input: String) {
        field.set(rule(id), input)
        current.clean()
    }

    fun addRule(asked: String): String {
        val taken = current.damage.rules.map { it.id }.toSet()
        require(current.damage.rules.size < DamageLook.MAX_RULES)
        val id = asked.lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(32)
            .ifEmpty { (1..DamageLook.MAX_RULES).map { "custom_$it" }.first { it !in taken } }
        require(id !in taken)
        current.damage.rules = listOf(ColorRule(id, current.damage.color)) + current.damage.rules
        return id
    }

    fun removeRule(id: String) {
        current.damage.rules = current.damage.rules.filterNot { it.id == id }
    }

    fun moveRule(id: String, by: Int) {
        val rules = current.damage.rules.toMutableList()
        val from = rules.indexOfFirst { it.id == id }
        val rule = rules.removeAt(from)
        rules.add((from + by).coerceIn(0, rules.size), rule)
        current.damage.rules = rules
    }

    fun replace(look: Look) {
        current = look.copy()
    }

    fun keep(look: Look = current) {
        saved = look.copy()
        current = look.copy()
    }
}
