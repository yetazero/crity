package com.yetazero.crity.watch

import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect
import com.hypixel.hytale.server.core.asset.type.modelvfx.config.ModelVFX
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems
import com.hypixel.hytale.server.core.modules.entityui.asset.EntityUIComponent
import com.hypixel.hytale.server.core.universe.Universe
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.aim.ShotTraces
import com.yetazero.crity.aim.WeaponProfile
import com.yetazero.crity.damage.EntityText
import com.yetazero.crity.damage.EntityTexts
import com.yetazero.crity.highlight.GlowEffects
import com.yetazero.crity.damage.TextAnimations
import com.yetazero.crity.settings.Crity
import java.util.concurrent.CompletableFuture

class Kept(val texts: Int, val glows: Int, val weapons: Int, val traces: Int, val waits: Int)

class Report(val troubles: Map<Module, Trouble>, val missing: List<String>, val gameNumbersBack: Boolean) {
    val healthy get() = troubles.isEmpty() && missing.isEmpty() && !gameNumbersBack
}

object Health {
    private val EFFECTS = listOf(GlowEffects.ASSET)
    private val texts get() = TextAnimations.choices.ids + EntityText.GAME_TEXT

    fun report() = Report(Watch.troubles(), missingAssets(), EntityStore.REGISTRY.hasSystemClass(DamageSystems.EntityUIEvents::class.java))

    fun kept(): CompletableFuture<Kept> {
        val worlds = Universe.get().worlds.values.map { world ->
            CompletableFuture.supplyAsync({
                val store = world.entityStore.store
                store.getResource(EntityTexts.TYPE).kept to store.getResource(GlowEffects.TYPE).kept
            }, world)
        }
        return CompletableFuture.allOf(*worlds.toTypedArray()).thenApply {
            val counts = worlds.map { it.join() }
            Kept(counts.sumOf { it.first }, counts.sumOf { it.second }, WeaponProfile.read, ShotTraces.kept, Crity.sharing.waiting)
        }
    }

    private fun missingAssets(): List<String> =
        EFFECTS.filter { EntityEffect.getAssetMap().getIndex(it) < 0 } +
            EFFECTS.filter { ModelVFX.getAssetMap().getIndex(it) < 0 } +
            texts.filter { EntityUIComponent.getAssetMap().getIndex(it) < 0 }
}
