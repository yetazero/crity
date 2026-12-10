package com.yetazero.crity.settings

import com.hypixel.hytale.codec.Codec
import com.hypixel.hytale.codec.builder.BuilderCodec
import org.bson.BsonDocument
import org.bson.BsonDouble
import org.bson.BsonInt32
import org.bson.BsonInt64

class Tuning {
    var healGatherMs = 500
    var aimSolveMs = 66
    var arcRedrawSeconds = 2f
    var panelEventsAtOnce = 60
    var panelEventsPerSecond = 30
    var reasonColor = "#a8b2bd"
    var glowPostColor = 0.3f
    var glowThicknessScale = 2.5f
    var wallSlack = 1f
    var mostEffects = 8

    fun clean(): Tuning {
        healGatherMs = healGatherMs.coerceIn(50, 5000)
        aimSolveMs = aimSolveMs.coerceIn(16, 1000)
        arcRedrawSeconds = arcRedrawSeconds.finite(2f).coerceIn(0.5f, 3.5f)
        panelEventsAtOnce = panelEventsAtOnce.coerceIn(10, 600)
        panelEventsPerSecond = panelEventsPerSecond.coerceIn(5, 300)
        reasonColor = cleanColor(reasonColor, "#a8b2bd")
        glowPostColor = glowPostColor.finite(0.3f).coerceIn(0f, 1f)
        glowThicknessScale = glowThicknessScale.finite(2.5f).coerceIn(0.1f, 10f)
        wallSlack = wallSlack.finite(1f).coerceIn(0f, 4f)
        mostEffects = mostEffects.coerceIn(1, 16)
        return this
    }

    companion object {
        val CODEC: BuilderCodec<Tuning> = codec(Tuning::class.java, ::Tuning) {
            field("HealGatherMs", Codec.INTEGER, Tuning::healGatherMs)
            field("AimSolveMs", Codec.INTEGER, Tuning::aimSolveMs)
            field("ArcRedrawSeconds", Codec.FLOAT, Tuning::arcRedrawSeconds)
            field("PanelEventsAtOnce", Codec.INTEGER, Tuning::panelEventsAtOnce)
            field("PanelEventsPerSecond", Codec.INTEGER, Tuning::panelEventsPerSecond)
            field("ReasonColor", Codec.STRING, Tuning::reasonColor)
            field("GlowPostColor", Codec.FLOAT, Tuning::glowPostColor)
            field("GlowThicknessScale", Codec.FLOAT, Tuning::glowThicknessScale)
            field("WallSlack", Codec.FLOAT, Tuning::wallSlack)
            field("MostEffects", Codec.INTEGER, Tuning::mostEffects)
        }
    }
}

class Limit(var min: Double = 0.0, var max: Double = 0.0) {
    fun clean(): Limit? = takeIf { min.isFinite() && max.isFinite() && min <= max }

    companion object {
        val CODEC: BuilderCodec<Limit> = codec(Limit::class.java, ::Limit) {
            field("Min", Codec.DOUBLE, Limit::min)
            field("Max", Codec.DOUBLE, Limit::max)
        }
    }
}

object Limits {
    val PATH = Regex("[A-Za-z]{1,32}(\\.[A-Za-z]{1,32}){0,3}")

    fun clamp(look: BsonDocument, limits: Map<String, Limit>) {
        for ((path, limit) in limits) clamp(look, path.split('.'), limit)
    }

    fun changed(before: BsonDocument, after: BsonDocument, at: String = ""): List<String> = (before.keys + after.keys).flatMap { name ->
        val old = before[name]
        val new = after[name]
        val path = if (at.isEmpty()) name else "$at.$name"
        when {
            old == new -> emptyList()
            old != null && new != null && old.isDocument && new.isDocument -> changed(old.asDocument(), new.asDocument(), path)
            else -> listOf(path)
        }
    }

    private fun clamp(document: BsonDocument, path: List<String>, limit: Limit) {
        val value = document[path.first()] ?: return
        if (path.size > 1) {
            if (value.isDocument) clamp(value.asDocument(), path.drop(1), limit)
            return
        }
        document[path.first()] = when {
            value.isInt32 -> BsonInt32(value.asInt32().value.toDouble().coerceIn(limit.min, limit.max).toInt())
            value.isInt64 -> BsonInt64(value.asInt64().value.toDouble().coerceIn(limit.min, limit.max).toLong())
            value.isDouble -> BsonDouble(value.asDouble().value.coerceIn(limit.min, limit.max))
            else -> value
        }
    }
}
