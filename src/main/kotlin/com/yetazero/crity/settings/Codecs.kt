package com.yetazero.crity.settings

import com.hypixel.hytale.codec.Codec
import com.hypixel.hytale.codec.ExtraInfo
import com.hypixel.hytale.codec.KeyedCodec
import com.hypixel.hytale.codec.builder.BuilderCodec
import com.hypixel.hytale.codec.codecs.EnumCodec
import com.hypixel.hytale.codec.codecs.array.ArrayCodec
import org.bson.BsonDocument
import java.util.function.BiConsumer
import java.util.function.Function
import kotlin.reflect.KMutableProperty1

internal class Fields<T>(private var builder: BuilderCodec.Builder<T>) {
    fun <V> field(key: String, codec: Codec<V>, property: KMutableProperty1<T, V>) {
        builder = builder.append(KeyedCodec(key, codec), BiConsumer { target, value -> property.set(target, value) }, Function { property.get(it) }).add()
    }

    inline fun <reified E : Enum<E>> choice(key: String, property: KMutableProperty1<T, E>) = field(key, EnumCodec(E::class.java), property)

    inline fun <reified V : Any> list(key: String, element: BuilderCodec<V>, property: KMutableProperty1<T, List<V>>) {
        val array = ArrayCodec.ofBuilderCodec(element) { size -> arrayOfNulls<V>(size) }
        builder = builder.append(KeyedCodec(key, array),
            BiConsumer { target, value -> property.set(target, value.filterNotNull()) },
            Function { property.get(it).toTypedArray() }).add()
    }

    fun build(): BuilderCodec<T> = builder.build()
}

internal fun <T> codec(type: Class<T>, make: () -> T, fields: Fields<T>.() -> Unit): BuilderCodec<T> =
    Fields(BuilderCodec.builder(type) { make() }).apply(fields).build()

internal fun <T> BuilderCodec<T>.document(value: T): BsonDocument = encode(value, ExtraInfo.THREAD_LOCAL.get()).asDocument()

internal fun <T> BuilderCodec<T>.read(document: BsonDocument): T = checkNotNull(decode(document, ExtraInfo.THREAD_LOCAL.get()))

internal fun <T> BuilderCodec<T>.duplicate(value: T): T = read(document(value))
