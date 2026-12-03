package com.yetazero.crity.aim

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.server.core.entity.entities.Player
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.hypixel.hytale.server.core.util.TargetUtil
import com.yetazero.crity.panel.SettingsPage
import com.yetazero.crity.settings.AimLook
import com.yetazero.crity.settings.OnTarget
import com.yetazero.crity.settings.PlayerLook
import kotlin.math.roundToLong
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class AimState : Component<EntityStore> {
    var heldSeconds: Float? = null
    var view = AimView(AimStatus.NO_TARGET)
    var target: Ref<EntityStore>? = null
    var hud: AimHud? = null
    var sinceSolveMs = Long.MAX_VALUE / 2
    var arc: List<ShotPath>? = null
    var sinceArcMs = 0L

    val lit get() = view.status == AimStatus.ON_TARGET || view.status == AimStatus.IN_REACH

    override fun clone(): Component<EntityStore> = AimState().also {
        it.heldSeconds = heldSeconds
        it.view = view
        it.target = target
        it.hud = hud
        it.sinceSolveMs = sinceSolveMs
        it.arc = arc
        it.sinceArcMs = sinceArcMs
    }

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, AimState>
    }
}

class Aims : EntityTickingSystem<EntityStore>() {
    private val query = Query.and(PlayerRef.getComponentType(), Player.getComponentType(), InteractionModule.get().interactionManagerComponent)

    override fun getQuery(): Query<EntityStore> = query

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.AIM) {
            val ref = chunk.getReferenceTo(index)
            val playerRef = chunk.getComponent(index, PlayerRef.getComponentType()) ?: return
            val player = chunk.getComponent(index, Player.getComponentType()) ?: return
            val look = PlayerLook.of(buffer, ref)
            val profile = WeaponProfile.inHands(ref, buffer)
            val wanted = profile != null && ((look.aim.enabled || look.aim.arc) && profile.ranged ||
                look.reticle.enabled && look.reticle.onTarget != OnTarget.OFF)
            val state = chunk.getComponent(index, AimState.TYPE)
            if (!wanted) {
                if (state != null) {
                    hide(player, playerRef, state)
                    clearArc(playerRef, state)
                    buffer.removeComponent(ref, AimState.TYPE)
                }
                return
            }
            val aim = state ?: AimState().also { buffer.putComponent(ref, AimState.TYPE, it) }
            val manager = chunk.getComponent(index, InteractionModule.get().interactionManagerComponent) ?: return
            aim.heldSeconds = Aiming.heldSeconds(manager, aim.heldSeconds, dt)
            val stepMs = (dt * 1000).roundToLong()
            aim.sinceSolveMs += stepMs
            if (aim.sinceSolveMs >= SOLVE_MS) {
                aim.sinceSolveMs = 0
                solve(buffer, store, ref, profile, look.aim.range.toDouble(), aim)
            }
            val settingsOpen = player.pageManager.customPage is SettingsPage
            if (look.aim.arc && profile.ranged && !settingsOpen) arc(buffer, store, ref, playerRef, profile, look.aim, aim, stepMs) else clearArc(playerRef, aim)
            val showPanel = look.aim.enabled && (look.aim.vertical || look.aim.horizontal) && profile.ranged && !settingsOpen
            if (!showPanel) return hide(player, playerRef, aim)
            val hudManager = player.hudManager
            val hud = aim.hud?.takeIf { hudManager.getCustomHud(AimHud.KEY) === it } ?: AimHud(playerRef, look.aim).also {
                hudManager.addCustomHud(playerRef, it)
                aim.hud = it
            }
            hud.show(look.aim, aim.view.aimedAlong(TargetUtil.getLook(ref, buffer).direction).rounded())
        }
    }

    private fun solve(buffer: CommandBuffer<EntityStore>, store: Store<EntityStore>, ref: Ref<EntityStore>, profile: WeaponProfile, range: Double, aim: AimState) {
        val eyeLook = TargetUtil.getLook(ref, buffer)
        val eye = eyeLook.position
        if (!profile.ranged) {
            aim.view = Aiming.melee(buffer, ref, profile.swingsAt(aim.heldSeconds ?: 0f)).rounded()
            aim.target = null
            return
        }
        val volley = profile.volleyAt(aim.heldSeconds ?: profile.fullCharge).ifEmpty { return }
        val (view, target) = Aiming.ranged(buffer, store.externalData.world, ref, volley, eye, eyeLook.direction, range, aim.target)
        aim.view = view
        aim.target = target
    }

    private fun arc(buffer: CommandBuffer<EntityStore>, store: Store<EntityStore>, ref: Ref<EntityStore>, playerRef: PlayerRef, profile: WeaponProfile,
                    look: AimLook, aim: AimState, stepMs: Long) {
        val volley = profile.volleyAt(aim.heldSeconds ?: profile.fullCharge).ifEmpty { return clearArc(playerRef, aim) }
        val eyeLook = TargetUtil.getLook(ref, buffer)
        val paths = volley.map { Aiming.path(buffer, store.externalData.world, ref, it, eyeLook.position, eyeLook.direction, look.range.toDouble()) }
        aim.sinceArcMs += stepMs
        if (!ShotArcs.changed(aim.arc, paths) && aim.sinceArcMs < ShotArcs.REDRAW_SECONDS * 1000) return
        ShotArcs.draw(playerRef, eyeLook.position, paths, volley.first().blast?.radius, look.zoneColor)
        aim.arc = paths
        aim.sinceArcMs = 0
    }

    private fun clearArc(playerRef: PlayerRef, aim: AimState) {
        if (aim.arc == null) return
        ShotArcs.clear(playerRef)
        aim.arc = null
    }

    private fun hide(player: Player, playerRef: PlayerRef, state: AimState) {
        val hud = state.hud ?: return
        if (player.hudManager.getCustomHud(AimHud.KEY) === hud) player.hudManager.removeCustomHud(playerRef, AimHud.KEY)
        state.hud = null
    }

    private fun AimView.rounded() = copy(
        elevation = tenth(elevation),
        heading = tenth(heading),
        vertical = vertical.map { (low, high) -> tenth(low) to tenth(high) },
        horizontal = horizontal.map { (low, high) -> tenth(low) to tenth(high) },
        steadyElevation = steadyElevation?.let(::tenth),
        steadyHeading = steadyHeading?.let(::tenth)
    )

    private fun tenth(degrees: Double) = Math.round(degrees * 10) / 10.0

    private companion object {
        const val SOLVE_MS = 66L
    }
}
