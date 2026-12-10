package com.yetazero.crity.api

import com.yetazero.crity.settings.AddonPart
import java.math.BigDecimal

class CrityAddon(val id: String, val title: String) {
    enum class Kind { TOGGLE, NUMBER, COLOR, CHOICE, TEXT }

    class Setting internal constructor(
        val key: String,
        val label: String,
        val kind: Kind,
        val default: String,
        val min: Double = 0.0,
        val max: Double = 0.0,
        val step: Double = 1.0,
        val options: List<Pair<String, String>> = emptyList()
    ) {
        fun clean(value: String?): String {
            if (value == null) return default
            return when (kind) {
                Kind.TOGGLE -> value.toBooleanStrictOrNull()?.toString() ?: default
                Kind.NUMBER -> value.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(min, max)?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }
                    ?: default
                Kind.COLOR -> value.trim().lowercase().takeIf { it.matches(COLOR) } ?: default
                Kind.CHOICE -> value.takeIf { pick -> options.any { it.first == pick } } ?: default
                Kind.TEXT -> value.takeIf { it.length <= LONGEST_TEXT && it.none(Char::isISOControl) } ?: default
            }
        }
    }

    private val known = LinkedHashMap<String, Setting>()

    internal val part = AddonPart(this)

    val settings: Collection<Setting> get() = known.values

    init {
        require(id.matches(ID)) { "an addon id is a lowercase letter followed by up to 31 lowercase letters or digits: $id" }
    }

    fun setting(key: String): Setting? = known[key]

    fun toggle(key: String, label: String, default: Boolean) = add(Setting(key, label, Kind.TOGGLE, default.toString()))

    fun number(key: String, label: String, min: Double, max: Double, step: Double, default: Double): CrityAddon {
        require(min < max && step > 0 && default in min..max) { "addon number $key needs min < max, a step above 0 and a default between them" }
        return add(Setting(key, label, Kind.NUMBER, BigDecimal.valueOf(default).stripTrailingZeros().toPlainString(), min, max, step))
    }

    fun color(key: String, label: String, default: String): CrityAddon {
        require(default.lowercase().matches(COLOR)) { "addon color $key needs a default like #rrggbb" }
        return add(Setting(key, label, Kind.COLOR, default.lowercase()))
    }

    fun choice(key: String, label: String, options: Map<String, String>, default: String): CrityAddon {
        require(default in options) { "addon choice $key needs its default among its options" }
        return add(Setting(key, label, Kind.CHOICE, default, options = options.toList()))
    }

    fun text(key: String, label: String, default: String) = add(Setting(key, label, Kind.TEXT, default.take(LONGEST_TEXT)))

    private fun add(setting: Setting): CrityAddon {
        require(setting.key.matches(KEY) && setting.key !in known) { "addon setting keys are unique letters and digits: ${setting.key}" }
        known[setting.key] = setting
        return this
    }

    private companion object {
        val ID = Regex("[a-z][a-z0-9]{0,31}")
        val KEY = Regex("[A-Za-z][A-Za-z0-9]{0,31}")
        val COLOR = Regex("#[0-9a-f]{6}")
        const val LONGEST_TEXT = 96
    }
}
