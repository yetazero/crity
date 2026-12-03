package com.yetazero.crity.panel

import com.hypixel.hytale.component.ArchetypeChunk
import com.hypixel.hytale.component.CommandBuffer
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.component.query.Query
import com.hypixel.hytale.component.system.tick.EntityTickingSystem
import com.hypixel.hytale.server.core.entity.entities.Player
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch

class PanelPreview : EntityTickingSystem<EntityStore>() {
    override fun getQuery(): Query<EntityStore> = Player.getComponentType()

    override fun isParallel(archetypeChunkSize: Int, taskCount: Int) = false

    override fun tick(dt: Float, index: Int, chunk: ArchetypeChunk<EntityStore>, store: Store<EntityStore>, buffer: CommandBuffer<EntityStore>) {
        Watch.guard(Module.PANEL) {
            val page = chunk.getComponent(index, Player.getComponentType())?.pageManager?.customPage as? SettingsPage ?: return
            page.tick((dt * 1000).toLong())
        }
    }
}
