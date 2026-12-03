package com.yetazero.crity.settings

import com.hypixel.hytale.codec.builder.BuilderCodec
import com.hypixel.hytale.component.Component
import com.hypixel.hytale.component.ComponentAccessor
import com.hypixel.hytale.component.ComponentType
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore

class PlayerLook() : Component<EntityStore> {
    var look = Look()

    constructor(look: Look) : this() {
        this.look = look
    }

    override fun clone(): Component<EntityStore> = PlayerLook(look.copy())

    companion object {
        lateinit var TYPE: ComponentType<EntityStore, PlayerLook>

        val CODEC: BuilderCodec<PlayerLook> = codec(PlayerLook::class.java, ::PlayerLook) {
            field("Look", Look.CODEC, PlayerLook::look)
        }

        fun of(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>): Look =
            Crity.allowed(saved(store, player))

        fun saved(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>): Look =
            store.getComponent(player, TYPE)?.look ?: Crity.defaults

        fun keep(store: ComponentAccessor<EntityStore>, player: Ref<EntityStore>, look: Look) {
            store.putComponent(player, TYPE, PlayerLook(look.copy().clean()))
        }
    }
}
