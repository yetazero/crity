package com.yetazero.crity.settings

import com.hypixel.hytale.codec.Codec
import com.hypixel.hytale.codec.KeyedCodec
import com.hypixel.hytale.codec.builder.BuilderCodec
import com.hypixel.hytale.codec.codecs.map.MapCodec
import java.util.function.BiConsumer
import java.util.function.Consumer
import java.util.function.Function

class SharedLook(var owner: String = "", var look: Look = Look(), var featured: Boolean = false) {
    companion object {
        val CODEC: BuilderCodec<SharedLook> = codec(SharedLook::class.java, ::SharedLook) {
            field("Owner", Codec.STRING, SharedLook::owner)
            field("Look", Look.CODEC, SharedLook::look)
            field("Featured", Codec.BOOLEAN, SharedLook::featured)
        }
    }
}

class SharingLimits(var most: Int, var perPlayer: Int, var waitSeconds: Int) {
    companion object {
        const val MOST = 1000
        const val MOST_PER_PLAYER = 100
        const val LONGEST_WAIT = 3600
    }
}

class ServerLooks {
    var defaults = firstDefaults()
    var shared: MutableMap<String, SharedLook> = LinkedHashMap()
    var mostShared = 50
    var mostPerPlayer = 3
    var shareWaitSeconds = 30
    var disabled: Set<String> = emptySet()
    var locked: Set<String> = emptySet()
    var tuning = Tuning()
    var numberLimits: MutableMap<String, Limit> = LinkedHashMap()

    var limits: SharingLimits
        get() = SharingLimits(mostShared, mostPerPlayer, shareWaitSeconds)
        set(value) {
            mostShared = value.most.coerceIn(0, SharingLimits.MOST)
            mostPerPlayer = value.perPlayer.coerceIn(0, SharingLimits.MOST_PER_PLAYER)
            shareWaitSeconds = value.waitSeconds.coerceIn(0, SharingLimits.LONGEST_WAIT)
        }

    fun clean() {
        limits = limits
        disabled = disabled.filterTo(LinkedHashSet()) { Feature.of(it)?.switchable ?: true }
        locked = locked.filterTo(LinkedHashSet()) { (Feature.of(it)?.lockable ?: true) && it !in disabled }
        tuning.clean()
        numberLimits = numberLimits.filter { it.key.matches(Limits.PATH) && it.value.clean() != null }.toMutableMap()
        shared = LinkedHashMap(shared.filterKeys { it.matches(NAME) }.entries.take(SharingLimits.MOST).associate { it.key to it.value.also { shared -> shared.look.clean() } })
    }

    companion object {
        val NAME = Regex("[A-Za-z0-9_-]{1,32}")

        fun firstDefaults(): Look = Preset.YETA.look()

        val CODEC: BuilderCodec<ServerLooks> = BuilderCodec.builder(ServerLooks::class.java, ::ServerLooks)
            .append(KeyedCodec("Defaults", Look.CODEC), BiConsumer { target, value -> target.defaults = value.clean() }, Function { it.defaults }).add()
            .append(KeyedCodec("Shared", MapCodec(SharedLook.CODEC, ::LinkedHashMap)), BiConsumer { target, value -> target.shared = LinkedHashMap(value) },
                Function { it.shared }).add()
            .append(KeyedCodec("DisabledFeatures", Codec.STRING), BiConsumer { target, value -> target.disabled = Parts.parse(value) },
                Function { Parts.write(it.disabled) }).add()
            .append(KeyedCodec("LockedFeatures", Codec.STRING), BiConsumer { target, value -> target.locked = Parts.parse(value) },
                Function { Parts.write(it.locked) }).add()
            .append(KeyedCodec("MostShared", Codec.INTEGER), BiConsumer { target, value -> target.mostShared = value }, Function { it.mostShared }).add()
            .append(KeyedCodec("MostPerPlayer", Codec.INTEGER), BiConsumer { target, value -> target.mostPerPlayer = value }, Function { it.mostPerPlayer }).add()
            .append(KeyedCodec("ShareWaitSeconds", Codec.INTEGER), BiConsumer { target, value -> target.shareWaitSeconds = value }, Function { it.shareWaitSeconds }).add()
            .append(KeyedCodec("Tuning", Tuning.CODEC), BiConsumer { target, value -> target.tuning = value }, Function { it.tuning }).add()
            .append(KeyedCodec("NumberLimits", MapCodec(Limit.CODEC, ::LinkedHashMap)), BiConsumer { target, value -> target.numberLimits = LinkedHashMap(value) },
                Function { it.numberLimits }).add()
            .afterDecode(Consumer { looks -> looks.clean() })
            .build()
    }
}
