package com.yetazero.crity.api

import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.event.ICancellable
import com.hypixel.hytale.event.IEvent
import com.hypixel.hytale.server.core.HytaleServer
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.modules.entity.damage.Damage
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.settings.ReticleDesign

abstract class CrityEvent : IEvent<Void>, ICancellable {
    private var cancelled = false

    override fun isCancelled() = cancelled

    override fun setCancelled(cancelled: Boolean) {
        this.cancelled = cancelled
    }

    internal companion object {
        inline fun <reified E : CrityEvent> fire(make: () -> E): E? {
            val dispatcher = HytaleServer.get().eventBus.dispatchFor<Void, E>(E::class.java)
            return if (dispatcher.hasListener()) dispatcher.dispatch(make()) else null
        }
    }
}

class CrityHitEvent(
    val viewer: Ref<EntityStore>,
    val target: Ref<EntityStore>,
    val damage: Damage,
    val amount: Float,
    var ratio: Float,
    val tags: MutableSet<String>
) : CrityEvent()

class CrityTextEvent(
    val viewer: Ref<EntityStore>,
    val target: Ref<EntityStore>,
    val kind: Kind,
    val damage: Damage?,
    val amount: Float,
    val ratio: Float,
    var text: String,
    var rgb: Int,
    var angle: Float
) : CrityEvent() {
    enum class Kind { HIT, TOTAL, HEAL, REASON }
}

class CrityRefusedHitEvent(
    val attacker: Ref<EntityStore>,
    val target: Ref<EntityStore>,
    val damage: Damage,
    var reason: String?
) : CrityEvent()

class CrityTargetBarEvent(
    val viewer: Ref<EntityStore>,
    val target: Ref<EntityStore>,
    var name: Message?
) : CrityEvent()

class CrityHighlightEvent(
    val viewer: Ref<EntityStore>,
    val target: Ref<EntityStore>
) : CrityEvent()

class CrityReticleEvent(
    val viewer: Ref<EntityStore>,
    val aimed: Boolean,
    val ranged: Boolean,
    var design: ReticleDesign
) : CrityEvent()
