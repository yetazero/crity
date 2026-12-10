package com.yetazero.crity.settings

import com.yetazero.crity.api.CrityAddon

class AddonPart(private val addon: CrityAddon) : Part {
    override val key: String get() = addon.id
    override val label: String get() = addon.title
    override val section: Section get() = Section.ADDONS
    override val settings: List<String> get() = listOf("Extra.${addon.id}")
    override val switchable: Boolean get() = true

    override fun restrict(look: Look) {
        look.extra = look.extra - addon.id
    }
}

object Addons {
    @Volatile
    var all: List<CrityAddon> = emptyList()
        private set

    @Synchronized
    fun add(addon: CrityAddon) {
        require(Parts.of(addon.id) == null && addon.id != Parts.ALL) { "the addon id ${addon.id} is taken" }
        all = all + addon
    }

    fun find(id: String): CrityAddon? = all.firstOrNull { it.id == id }

    fun value(look: Look, addon: CrityAddon, key: String): String {
        val setting = requireNotNull(addon.setting(key)) { "the addon ${addon.id} has no setting $key" }
        return setting.clean(look.extra[addon.id]?.get(key))
    }

    fun put(look: Look, addon: CrityAddon, key: String, value: String) {
        val setting = requireNotNull(addon.setting(key)) { "the addon ${addon.id} has no setting $key" }
        look.extra = look.extra + (addon.id to (look.extra[addon.id].orEmpty() + (key to setting.clean(value))))
    }
}
