package com.yetazero.crity.panel

import com.yetazero.crity.settings.Feature
import java.math.BigDecimal
import java.util.Locale

enum class Kind { TEXT, NUMBER, COLOR, TOGGLE, PICK, OFF, LOCKED }

class Field<T>(
    val key: String,
    val kind: Kind,
    private val read: (T) -> String,
    private val write: (T, String) -> Unit,
    val min: Double = 0.0,
    val max: Double = 1.0,
    val step: Double = 1.0,
    val picks: List<String> = emptyList(),
    val pickKey: String = "",
    val hint: Boolean = false,
    val shown: (T) -> Boolean = { true },
    private val labelKey: String? = null,
    val feature: Feature? = null
) {
    val label get() = labelKey ?: "server.crity.field.$key"
    val hintKey get() = "server.crity.field.$key.hint"

    fun pickLabel(pick: String) = "server.crity.pick.$pickKey.${pick.lowercase(Locale.ROOT)}"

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

    fun whenShown(test: (T) -> Boolean) = Field(key, kind, read, write, min, max, step, picks, pickKey, hint, { test(it) && shown(it) }, labelKey, feature)

    fun hinted() = Field(key, kind, read, write, min, max, step, picks, pickKey, true, shown, labelKey, feature)

    fun under(part: Feature) = Field(key, kind, read, write, min, max, step, picks, pickKey, hint, shown, labelKey, part)

    companion object {
        fun <T> off(part: Feature) = Field<T>("off.${part.key}", Kind.OFF, { "" }, { _, _ -> }, labelKey = "server.crity.feature.${part.key}", feature = part)

        fun <T> locked(part: Feature) = Field<T>("locked.${part.key}", Kind.LOCKED, { "" }, { _, _ -> }, labelKey = "server.crity.feature.${part.key}", feature = part)

        fun <T> text(key: String, get: (T) -> String, put: (T, String) -> Unit) = Field(key, Kind.TEXT, get, put)

        fun <T> color(key: String, get: (T) -> String, put: (T, String) -> Unit) = Field(key, Kind.COLOR, get, put)

        fun <T> toggle(key: String, get: (T) -> Boolean, put: (T, Boolean) -> Unit) =
            Field<T>(key, Kind.TOGGLE, { get(it).toString() }, { target, value -> put(target, value.toBoolean()) })

        fun <T> whole(key: String, min: Int, max: Int, get: (T) -> Int, put: (T, Int) -> Unit) =
            Field<T>(key, Kind.NUMBER, { get(it).toString() }, { target, value -> put(target, value.toDouble().toInt()) }, min.toDouble(), max.toDouble(), 1.0)

        fun <T> decimal(key: String, min: Double, max: Double, step: Double, get: (T) -> Float, put: (T, Float) -> Unit) =
            Field<T>(key, Kind.NUMBER, { get(it).toString() }, { target, value -> put(target, value.toFloat()) }, min, max, step)

        inline fun <T, reified E : Enum<E>> pick(key: String, crossinline get: (T) -> E, crossinline put: (T, E) -> Unit) = Field<T>(
            key, Kind.PICK, { get(it).name }, { target, value -> put(target, enumValueOf<E>(value)) },
            picks = enumValues<E>().map { it.name }, pickKey = E::class.java.simpleName.lowercase(Locale.ROOT))
    }
}
