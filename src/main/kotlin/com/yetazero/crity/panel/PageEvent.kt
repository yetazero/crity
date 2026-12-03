package com.yetazero.crity.panel

import com.hypixel.hytale.codec.Codec
import com.hypixel.hytale.codec.KeyedCodec
import com.hypixel.hytale.codec.builder.BuilderCodec
import java.math.BigDecimal
import java.util.function.BiConsumer
import java.util.function.Function

class PageEvent {
    var action: String? = null
    var path: String? = null
    var epoch: String? = null
    var source: String? = null
    var choice: String? = null
    var text: String? = null
    var number: Double? = null
    var flag: Boolean? = null

    fun tooLong() = listOf(action, path, epoch, source, text, choice).any { (it?.length ?: 0) > LONGEST }

    fun value(): String = text ?: flag?.toString() ?: number?.takeIf { it.isFinite() }?.let { BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }
        ?: throw IllegalArgumentException("no value")

    companion object {
        private const val LONGEST = 256

        private fun <V> BuilderCodec.Builder<PageEvent>.with(key: String, codec: Codec<V>, set: (PageEvent, V) -> Unit, get: (PageEvent) -> V?) =
            append(KeyedCodec(key, codec), BiConsumer { event, value -> set(event, value) }, Function { get(it) }).add()

        val CODEC: BuilderCodec<PageEvent> = BuilderCodec.builder(PageEvent::class.java, ::PageEvent)
            .with("Action", Codec.STRING, { event, value -> event.action = value }, { it.action })
            .with("Path", Codec.STRING, { event, value -> event.path = value }, { it.path })
            .with("Epoch", Codec.STRING, { event, value -> event.epoch = value }, { it.epoch })
            .with("Source", Codec.STRING, { event, value -> event.source = value }, { it.source })
            .with("Choice", Codec.STRING, { event, value -> event.choice = value }, { it.choice })
            .with("@Text", Codec.STRING, { event, value -> event.text = value }, { it.text })
            .with("@Number", Codec.DOUBLE, { event, value -> event.number = value }, { it.number })
            .with("@Flag", Codec.BOOLEAN, { event, value -> event.flag = value }, { it.flag })
            .build()
    }
}
