package com.yetazero.crity.reticle

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.protocol.BlockMaterial
import com.hypixel.hytale.protocol.InteractionType
import com.hypixel.hytale.protocol.packets.interface_.HudComponent
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType
import com.hypixel.hytale.server.core.asset.type.item.config.Item
import com.hypixel.hytale.server.core.entity.entities.Player
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud
import com.hypixel.hytale.server.core.inventory.InventoryComponent
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.hypixel.hytale.server.core.util.TargetUtil
import com.yetazero.crity.aim.AimState
import com.yetazero.crity.aim.Aiming
import com.yetazero.crity.aim.WeaponProfile
import com.yetazero.crity.api.CrityEvent
import com.yetazero.crity.api.CrityReticleEvent
import com.yetazero.crity.panel.SettingsPage
import com.yetazero.crity.settings.OnTarget
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.ReticleDesign
import com.yetazero.crity.settings.ReticleLook
import com.yetazero.crity.settings.document
import com.yetazero.crity.settings.duplicate
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch
import org.bson.BsonDocument
import java.util.function.IntPredicate
import com.yetazero.crity.settings.Crity

class ReticleHud(player: PlayerRef) : CustomUIHud(player, KEY) {
    private var shownDesign: ReticleDesign? = null
    private var shown: BsonDocument? = null

    override fun build(builder: UICommandBuilder) {
        builder.appendInline(null, "Group #ReticleRoot { HitTestVisible: false; LayoutMode: CenterMiddle; }")
    }

    fun show(next: ReticleDesign) {
        if (next === shownDesign) return
        shownDesign = next
        val document = ReticleDesign.CODEC.document(next)
        if (document == shown) return
        shown = document
        update(false, UICommandBuilder().clear("#ReticleRoot").appendInline("#ReticleRoot", ReticleDrawing.markup(next)))
    }

    companion object {
        const val KEY = "CrityReticle"
    }
}

class ShownReticle(var hud: ReticleHud? = null) : Component<EntityStore> {
    override fun clone(): Component<EntityStore> = ShownReticle(hud)

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, ShownReticle>
    }
}

class Reticles : EntityTickingSystem<EntityStore>() {
    private val query = Query.and(PlayerRef.getComponentType(), Player.getComponentType())

    override fun getQuery(): Query<EntityStore> = query

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.RETICLE) {
            val ref = chunk.getReferenceTo(index)
            val playerRef = chunk.getComponent(index, PlayerRef.getComponentType()) ?: return
            val player = chunk.getComponent(index, Player.getComponentType()) ?: return
            val shown = chunk.getComponent(index, ShownReticle.TYPE)?.hud
            val look = PlayerLook.of(buffer, ref).reticle
            val item = InventoryComponent.getItemInHand(buffer, ref)?.item
            val rangedWeapon = item != null && ranged(item)
            val aimed = look.enabled && look.onTarget != OnTarget.OFF && aimed(buffer, ref, look, rangedWeapon, item)
            val own = look.design(rangedWeapon, aimed)
            val event = if (look.enabled) CrityEvent.fire { CrityReticleEvent(ref, aimed, rangedWeapon, ReticleDesign.CODEC.duplicate(own)) } else null
            val design = event?.design?.also(ReticleDesign::clean) ?: own
            val wanted = look.enabled && event?.isCancelled != true && design.enabled && player.pageManager.customPage !is SettingsPage
            val hud = player.hudManager
            if (!wanted) {
                if (shown == null) return
                if (hud.getCustomHud(ReticleHud.KEY) === shown) hud.removeCustomHud(playerRef, ReticleHud.KEY)
                hud.showHudComponents(playerRef, HudComponent.Reticle)
                buffer.removeComponent(ref, ShownReticle.TYPE)
                return
            }
            val current = shown?.takeIf { hud.getCustomHud(ReticleHud.KEY) === it } ?: ReticleHud(playerRef).also {
                hud.addCustomHud(playerRef, it)
                buffer.putComponent(ref, ShownReticle.TYPE, ShownReticle(it))
            }
            current.show(design)
            if (HudComponent.Reticle in hud.visibleHudComponents) hud.hideHudComponents(playerRef, HudComponent.Reticle)
        }
    }

    private fun aimed(buffer: CommandBuffer<EntityStore>, ref: Ref<EntityStore>, look: ReticleLook, rangedWeapon: Boolean, item: Item?): Boolean {
        if (look.reachByWeapon && item != null && WeaponProfile.of(item) != null) return buffer.getComponent(ref, AimState.TYPE)?.lit == true
        val reach = look.reach(rangedWeapon)
        val target = TargetUtil.getTargetEntity(ref, reach, buffer)?.takeIf { Aiming.alive(buffer, it) } ?: return false
        val eye = TargetUtil.getLook(ref, buffer).position
        val at = buffer.getComponent(target, TransformComponent.getComponentType())?.position ?: return false
        val wall = TargetUtil.getTargetLocation(ref, IntPredicate(::solid), reach.toDouble(), buffer) ?: return true
        return eye.distance(wall) + Crity.tuning.wallSlack >= eye.distance(at)
    }

    private fun solid(block: Int): Boolean = BlockType.getAssetMap().getAsset(block)?.material == BlockMaterial.Solid

    private fun ranged(item: Item): Boolean {
        val root = item.interactions?.get(InteractionType.Primary)?.let { RootInteraction.getAssetMap().getAsset(it) } ?: return false
        return root.data?.rawTags?.get("Attack")?.contains("Ranged") == true
    }
}
