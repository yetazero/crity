package com.yetazero.crity.panel

import com.yetazero.crity.settings.Choices
import com.yetazero.crity.settings.Part
import java.math.BigDecimal
import java.util.Locale

enum class Kind { TEXT, NUMBER, COLOR, TOGGLE, PICK, HEADING, OFF, LOCKED }

class Field<T>(
    val key: String,
    val kind: Kind,
    private val read: (T) -> String,
    private val write: (T, String) -> Unit,
    val min: Double = 0.0,
    val max: Double = 1.0,
    val step: Double = 1.0,
    private val pickIds: () -> List<String> = { emptyList() },
    private val pickLabels: (String) -> String = { it },
    val hint: Boolean = false,
    val shown: (T) -> Boolean = { true },
    private val labelKey: String? = null,
    val feature: Part? = null
) {
    val label get() = labelKey ?: "server.crity.field.$key"
    val hintKey get() = "server.crity.field.$key.hint"
    val picks: List<String> get() = pickIds()

    fun pickLabel(pick: String) = pickLabels(pick)

    fun value(target: T): String = read(target)

    fun number(target: T): Double = read(target).toDouble().coerceIn(min, max)

    fun set(target: T, input: String) {
        val value = when (kind) {
            Kind.NUMBER -> BigDecimal.valueOf(input.toDouble().coerceIn(min, max)).stripTrailingZeros().toPlainString()
            Kind.TOGGLE -> input.toBooleanStrict().toString()
            Kind.PICK -> input.also { require(it in picks) }
            else -> input
        }
        write(target, value)
    }

    private fun copy(hint: Boolean = this.hint, shown: (T) -> Boolean = this.shown, feature: Part? = this.feature) =
        Field(key, kind, read, write, min, max, step, pickIds, pickLabels, hint, shown, labelKey, feature)

    fun whenShown(test: (T) -> Boolean) = copy(shown = { test(it) && shown(it) })

    fun hinted() = copy(hint = true)

    fun under(part: Part) = copy(feature = part)

    fun within(lowest: Double, highest: Double): Field<T> {
        val from = lowest.coerceIn(min, max)
        val to = highest.coerceIn(from, max)
        return Field(key, kind, read, write, from, to, step, pickIds, pickLabels, hint, shown, labelKey, feature)
    }

    companion object {
        fun <T> off(part: Part) = Field<T>("off.${part.key}", Kind.OFF, { "" }, { _, _ -> }, labelKey = part.label, feature = part)

        fun <T> locked(part: Part) = Field<T>("locked.${part.key}", Kind.LOCKED, { "" }, { _, _ -> }, labelKey = part.label, feature = part)

        fun <T> heading(key: String, label: String) = Field<T>(key, Kind.HEADING, { "" }, { _, _ -> }, labelKey = label)

        fun <T> text(key: String, get: (T) -> String, put: (T, String) -> Unit) = Field(key, Kind.TEXT, get, put)

        fun <T> color(key: String, get: (T) -> String, put: (T, String) -> Unit) = Field(key, Kind.COLOR, get, put)

        fun <T> toggle(key: String, get: (T) -> Boolean, put: (T, Boolean) -> Unit) =
            Field<T>(key, Kind.TOGGLE, { get(it).toString() }, { target, value -> put(target, value.toBoolean()) })

        fun <T> whole(key: String, min: Int, max: Int, get: (T) -> Int, put: (T, Int) -> Unit) =
            Field<T>(key, Kind.NUMBER, { get(it).toString() }, { target, value -> put(target, value.toDouble().toInt()) }, min.toDouble(), max.toDouble(), 1.0)

        fun <T> decimal(key: String, min: Double, max: Double, step: Double, get: (T) -> Float, put: (T, Float) -> Unit) =
            Field<T>(key, Kind.NUMBER, { get(it).toString() }, { target, value -> put(target, value.toFloat()) }, min, max, step)

        fun <T> number(key: String, min: Double, max: Double, step: Double, get: (T) -> String, put: (T, String) -> Unit) =
            Field(key, Kind.NUMBER, get, put, min, max, step)

        inline fun <T, reified E : Enum<E>> pick(key: String, crossinline get: (T) -> E, crossinline put: (T, E) -> Unit): Field<T> {
            val group = E::class.java.simpleName.lowercase(Locale.ROOT)
            return Field(key, Kind.PICK, { get(it).name }, { target, value -> put(target, enumValueOf<E>(value)) },
                pickIds = { enumValues<E>().map { it.name } }, pickLabels = { "server.crity.pick.$group.${it.lowercase(Locale.ROOT)}" })
        }

        fun <T> chosen(key: String, choices: Choices<*>, get: (T) -> String, put: (T, String) -> Unit) =
            listed(key, { choices.ids }, { choices.find(it)?.label ?: it }, get, put)

        fun <T> listed(key: String, picks: () -> List<String>, label: (String) -> String, get: (T) -> String, put: (T, String) -> Unit) =
            Field(key, Kind.PICK, get, put, pickIds = picks, pickLabels = label)
    }
}
