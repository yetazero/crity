package com.yetazero.crity

import com.hypixel.hytale.assetstore.event.LoadedAssetsEvent
import com.hypixel.hytale.server.core.asset.type.item.config.Item
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent
import com.hypixel.hytale.server.core.event.events.player.PlayerInputActionEvent
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.plugin.JavaPlugin
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.aim.AimState
import com.yetazero.crity.aim.Aims
import com.yetazero.crity.aim.ShotTraces
import com.yetazero.crity.aim.TraceFlights
import com.yetazero.crity.aim.TraceHits
import com.yetazero.crity.aim.TraceLaunches
import com.yetazero.crity.aim.WeaponProfile
import com.yetazero.crity.command.CrityCommand
import com.yetazero.crity.damage.DamageNumbers
import com.yetazero.crity.damage.EntityTexts
import com.yetazero.crity.damage.HitRatio
import com.yetazero.crity.damage.SendEntityTexts
import com.yetazero.crity.heal.HealNumbers
import com.yetazero.crity.heal.HealPending
import com.yetazero.crity.health.FadeBars
import com.yetazero.crity.health.HitBars
import com.yetazero.crity.health.ShownBar
import com.yetazero.crity.highlight.Boxes
import com.yetazero.crity.highlight.GlowEffects
import com.yetazero.crity.highlight.HighlightFade
import com.yetazero.crity.highlight.HighlightHits
import com.yetazero.crity.highlight.Highlighted
import com.yetazero.crity.highlight.NoteGlowRenewals
import com.yetazero.crity.highlight.SendGlowEffects
import com.yetazero.crity.panel.PanelPreview
import com.yetazero.crity.reticle.Reticles
import com.yetazero.crity.reticle.ShownReticle
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.OldSettings
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.ServerLooks
import com.yetazero.crity.zoom.Wheel
import com.yetazero.crity.zoom.WheelInteraction
import com.yetazero.crity.zoom.ZoomState
import com.yetazero.crity.zoom.Zooms

class CrityPlugin(init: JavaPluginInit) : JavaPlugin(init) {
    private val looks = withConfig("Crity", ServerLooks.CODEC)

    override fun setup() {
        Crity.use(looks)
        val entities = entityStoreRegistry
        PlayerLook.TYPE = entities.registerComponent(PlayerLook::class.java, "Crity", PlayerLook.CODEC)
        ShownBar.TYPE = entities.registerComponent(ShownBar::class.java) { ShownBar() }
        Highlighted.TYPE = entities.registerComponent(Highlighted::class.java) { Highlighted() }
        GlowEffects.TYPE = entities.registerResource(GlowEffects::class.java) { GlowEffects() }
        ShownReticle.TYPE = entities.registerComponent(ShownReticle::class.java) { ShownReticle() }
        ZoomState.TYPE = entities.registerComponent(ZoomState::class.java) { ZoomState() }
        AimState.TYPE = entities.registerComponent(AimState::class.java) { AimState() }
        HealPending.TYPE = entities.registerComponent(HealPending::class.java) { HealPending() }
        EntityTexts.TYPE = entities.registerResource(EntityTexts::class.java) { EntityTexts() }
        if (EntityStore.REGISTRY.hasSystemClass(DamageSystems.EntityUIEvents::class.java)) EntityStore.REGISTRY.unregisterSystem(DamageSystems.EntityUIEvents::class.java)
        entities.registerSystem(DamageNumbers())
        entities.registerSystem(SendEntityTexts())
        entities.registerSystem(HitBars())
        entities.registerSystem(FadeBars())
        entities.registerSystem(HighlightHits())
        entities.registerSystem(HighlightFade())
        entities.registerSystem(NoteGlowRenewals())
        entities.registerSystem(SendGlowEffects())
        entities.registerSystem(Aims())
        entities.registerSystem(TraceLaunches())
        entities.registerSystem(TraceFlights())
        entities.registerSystem(TraceHits())
        entities.registerSystem(Boxes())
        entities.registerSystem(Reticles())
        entities.registerSystem(PanelPreview())
        entities.registerSystem(Zooms())
        entities.registerSystem(HealNumbers())
        commandRegistry.registerCommand(CrityCommand())
        getCodecRegistry(Interaction.CODEC).register(WheelInteraction.ID, WheelInteraction::class.java, WheelInteraction.CODEC)
        registerInputAction(PlayerInputActionEvent.Started::class.java, Zooms.ACTION) { Zooms.hold(it, true) }
        registerInputAction(PlayerInputActionEvent.Completed::class.java, Zooms.ACTION) { Zooms.hold(it, false) }
        registerInputAction(PlayerInputActionEvent.Canceled::class.java, Zooms.ACTION) { Zooms.hold(it, false) }
        for (assets in listOf(Item::class.java, RootInteraction::class.java, Interaction::class.java)) {
            eventRegistry.register(LoadedAssetsEvent::class.java, assets) { forgetWeapons() }
        }
        eventRegistry.registerGlobal(PlayerReadyEvent::class.java, ::keepOldLook)
        eventRegistry.registerGlobal(PlayerDisconnectEvent::class.java) { event ->
            Crity.sharing.forget(event.playerRef.uuid)
            ShotTraces.forget(event.playerRef.uuid)
        }
    }

    override fun start() {
        Wheel.attach()
        Crity.save()
    }

    override fun shutdown() {
        val registry = EntityStore.REGISTRY
        if (registry.isShutdown) return
        Wheel.detach()
        if (!registry.hasSystemClass(DamageSystems.EntityUIEvents::class.java)) registry.registerSystem(DamageSystems.EntityUIEvents())
    }

    private fun forgetWeapons() {
        WeaponProfile.forget()
        HitRatio.forget()
    }

    private fun keepOldLook(event: PlayerReadyEvent) {
        val ref = event.playerRef
        ref.store.externalData.world.execute {
            if (!ref.isValid || ref.store.getComponent(ref, PlayerLook.TYPE) != null) return@execute
            val player = ref.store.getComponent(ref, PlayerRef.getComponentType()) ?: return@execute
            OldSettings.of(player.uuid)?.let { PlayerLook.keep(ref.store, ref, it) }
        }
    }
}
