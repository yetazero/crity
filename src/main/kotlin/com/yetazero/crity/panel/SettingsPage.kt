package com.yetazero.crity.panel

import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage
import com.hypixel.hytale.server.core.ui.Anchor
import com.hypixel.hytale.server.core.ui.DropdownEntryInfo
import com.hypixel.hytale.server.core.ui.LocalizableString
import com.hypixel.hytale.server.core.ui.Value
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import com.yetazero.crity.command.isAdmin
import com.yetazero.crity.health.HealthLayout
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.Feature
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.Parts
import com.yetazero.crity.settings.Placement
import com.yetazero.crity.settings.PlayerLook
import com.yetazero.crity.settings.Rule
import com.yetazero.crity.settings.ServerLooks
import com.yetazero.crity.settings.Styles
import com.yetazero.crity.watch.Budget
import com.yetazero.crity.watch.Health
import com.yetazero.crity.watch.Module
import com.yetazero.crity.watch.Watch
import java.util.Locale

class SettingsPage(player: PlayerRef, saved: Look) : InteractiveCustomUIPage<PageEvent>(player, CustomPageLifetime.CanDismiss, PageEvent.CODEC) {
    private val mine = Draft(saved)
    private var serverLook: Draft? = null
    private val draft get() = serverLook ?: mine
    private var tab = Tab.DAMAGE
    private var slot = ReticleSlot.MELEE
    private var rule: String? = draft.current.damage.rules.firstOrNull()?.id
    private var epoch = 0
    private var placing = false
    private var dockTop = false
    private var moveStep = 8
    private var elapsedMs = 0L
    private var shownFrame = 0
    private var lastStep = -1L
    private val budget = Budget(Crity.tuning.panelEventsAtOnce, Crity.tuning.panelEventsPerSecond)

    override fun build(ref: Ref<EntityStore>, ui: UICommandBuilder, events: UIEventBuilder, store: Store<EntityStore>) {
        ui.append("Crity/Settings.ui")
        PanelView.texts(ui)
        PanelView.bindPage(events)
        ui.set("#EditAnchor.Entries", Placement.entries.map { DropdownEntryInfo(LocalizableString.fromMessageId("server.crity.pick.placement.${it.name.lowercase(Locale.ROOT)}"), it.name) })
        ui.set("#Step.Text", Message.translation("server.crity.editor.step").param("step", moveStep))
        fields(ui, events)
        editorFields(ui, events)
        PanelView.preview(ui, draft.current, tab)
        footer(ui)
    }

    override fun handleDataEvent(ref: Ref<EntityStore>, store: Store<EntityStore>, event: PageEvent) {
        if (!budget.take(System.currentTimeMillis()) || event.tooLong()) return
        if (event.epoch != null && event.epoch != epoch.toString()) return
        if (serverLook != null && !admin()) serverLook = null
        try {
            when (event.action) {
                "field" -> edit(event)
                "rule" -> {
                    check(Fields.open(Feature.COLOR_RULES, free()))
                    val id = rule ?: return
                    val field = Fields.rule.first { it.key == event.path }
                    draft.editRule(id, field, event.value())
                    val ui = UICommandBuilder()
                    PanelView.sync(ui, "#Fields[${Fields.rule.indexOf(field)}]", field, field.value(draft.rule(id)), event.source)
                    changed(ui)
                }
                "tab" -> {
                    tab = Tab.valueOf(checkNotNull(event.path)).also { check(it != Tab.SERVER || admin()) }
                    refresh()
                }
                "ServerRule" -> {
                    check(admin())
                    Crity.setRule(checkNotNull(Parts.named(checkNotNull(event.path))), Rule.valueOf(checkNotNull(event.choice)))
                    refresh()
                }
                "ServerLookOpen", "ServerLookClose" -> {
                    check(admin())
                    serverLook = if (serverLook == null) Draft(Crity.defaults) else null
                    rule = draft.current.damage.rules.firstOrNull()?.id
                    refresh()
                }
                "selectRule" -> {
                    rule = event.text?.takeIf { id -> draft.current.damage.rules.any { it.id == id } }
                    refresh()
                }
                "RuleAdd" -> {
                    rule = draft.addRule(event.text.orEmpty().trim())
                    refresh()
                }
                "RuleDelete" -> {
                    rule?.let(draft::removeRule)
                    rule = draft.current.damage.rules.firstOrNull()?.id
                    refresh()
                }
                "RuleUp", "RuleDown" -> {
                    rule?.let { draft.moveRule(it, if (event.action == "RuleUp") -1 else 1) }
                    refresh()
                }
                "Reset" -> {
                    draft.replace(if (free()) ServerLooks.firstDefaults() else Crity.defaults)
                    rule = draft.current.damage.rules.firstOrNull()?.id
                    refresh()
                }
                "Reload" -> {
                    draft.replace(draft.saved)
                    rule = draft.current.damage.rules.firstOrNull()?.id
                    refresh()
                }
                "Save" -> {
                    if (free()) Crity.makeDefault(draft.current) else PlayerLook.keep(store, ref, draft.current)
                    draft.keep()
                    refresh(Message.translation(if (free()) "server.crity.status.serverSaved" else "server.crity.status.saved"))
                }
                "PresetApply" -> {
                    check(Fields.open(Feature.PRESETS, free()))
                    draft.replace(Styles.look(event.value().also { check(it in Styles.choices.ids) }))
                    rule = draft.current.damage.rules.firstOrNull()?.id
                    refresh()
                }
                "SharedApply" -> {
                    check(Fields.open(Feature.SHARING, free()))
                    val shared = Crity.shared[event.value()] ?: return refresh(Message.translation("server.crity.use.missing").param("name", event.value()))
                    draft.replace(shared.look)
                    rule = draft.current.damage.rules.firstOrNull()?.id
                    refresh()
                }
                "ShareSave" -> refresh(Crity.sharing.share(event.value().trim(), draft.current, playerRef.uuid, isAdmin(playerRef)).message)
                "SharedRemove" -> refresh(Crity.sharing.remove(event.value(), playerRef.uuid, isAdmin(playerRef)).message)
                "SharedFeature" -> {
                    check(admin())
                    refresh(Crity.sharing.toggleFeatured(event.value()).message)
                }
                "limit" -> {
                    check(admin())
                    val field = Fields.limits.first { it.key == event.path }
                    val limits = Crity.limits.also { field.set(it, event.value()) }
                    Crity.limitSharing(limits)
                    val ui = UICommandBuilder()
                    PanelView.sync(ui, "#Fields[${Fields.limits.indexOf(field) + 1}]", field, field.value(Crity.limits), event.source)
                    sendUpdate(ui)
                }
                "ReticleMelee", "ReticleRanged", "ReticleTarget" -> {
                    slot = ReticleSlot.valueOf(checkNotNull(event.action).removePrefix("Reticle").uppercase(Locale.ROOT))
                    refresh()
                }
                "Close" -> close()
                "EditHud" -> place(true)
                "EditorBack" -> place(false)
                "anchor" -> {
                    val placement = Placement.valueOf(event.value())
                    draft.current.health.placement = placement
                    draft.current.health.x = if (placement.name.endsWith("LEFT") || placement.name.endsWith("RIGHT")) EDGE else 0
                    draft.current.health.y = if (placement.name.startsWith("TOP") || placement.name.startsWith("BOTTOM")) EDGE else 0
                    placed()
                }
                "move" -> move(checkNotNull(event.path))
                "editorField" -> {
                    draft.edit(Fields.placement.first { it.key == event.path }, event.value())
                    placed()
                }
                "Step" -> {
                    moveStep = when (moveStep) { 1 -> 8; 8 -> 32; else -> 1 }
                    sendUpdate(UICommandBuilder().set("#Step.Text", Message.translation("server.crity.editor.step").param("step", moveStep)))
                }
                "Dock" -> {
                    dockTop = !dockTop
                    sendUpdate(UICommandBuilder().setObject("#MovePanel.Anchor", Anchor().also {
                        it.setWidth(Value.of(PANEL_WIDTH))
                        it.setHeight(Value.of(PANEL_HEIGHT))
                        if (dockTop) it.setTop(Value.of(PANEL_MARGIN)) else it.setBottom(Value.of(PANEL_MARGIN))
                    }))
                }
            }
        } catch (_: IllegalArgumentException) {
            status("server.crity.status.invalid")
        } catch (_: IllegalStateException) {
            status("server.crity.status.invalid")
        } catch (_: NoSuchElementException) {
            status("server.crity.status.invalid")
        } catch (failure: Exception) {
            Watch.failed(Module.PANEL, failure, event.action.orEmpty())
            status("server.crity.status.invalid")
        }
    }

    fun tick(deltaMs: Long) {
        elapsedMs += deltaMs
        val step = elapsedMs / PreviewTarget.FRAME_MS
        if (step == lastStep || tab in STILL_TABS || placing) return
        lastStep = step
        val ui = UICommandBuilder()
        shownFrame = PanelView.frame(ui, draft.current, tab, elapsedMs, shownFrame)
        sendUpdate(ui)
    }

    private fun admin() = isAdmin(playerRef)

    private fun free() = serverLook != null

    private fun edit(event: PageEvent) {
        val before = shown()
        val field = Fields.of(tab, slot, draft.current, free()).first { it.key == event.path }
        draft.edit(field, event.value())
        if (shown() != before) return refresh()
        val index = Fields.of(tab, slot, draft.current, free()).indexOfFirst { it.key == field.key }
        val ui = UICommandBuilder()
        if (index >= 0) PanelView.sync(ui, "#Fields[$index]", field, field.value(draft.current), event.source)
        PanelView.preview(ui, draft.current, tab)
        footer(ui)
        sendUpdate(ui)
    }

    private fun shown() = Fields.of(tab, slot, draft.current, free()).map { it.key }

    private fun changed(ui: UICommandBuilder = UICommandBuilder()) {
        PanelView.preview(ui, draft.current, tab)
        footer(ui)
        sendUpdate(ui)
    }

    private fun fields(ui: UICommandBuilder, events: UIEventBuilder) {
        epoch++
        val admin = admin()
        if (!admin) {
            serverLook = null
            if (tab == Tab.SERVER) tab = Tab.DAMAGE
        }
        val free = free()
        ui.clear("#Fields")
        PanelView.section(ui, tab, slot, draft.current, Crity.sharing.listed(), admin, free)
        when {
            tab == Tab.SERVER -> {
                PanelView.server(ui, events, epoch)
                ui.set("#ServerHealth.Text", Message.translation(if (Health.report().healthy) "server.crity.health.works" else "server.crity.health.trouble"))
            }
            tab == Tab.RULES && !Fields.off(tab, free) && Fields.open(Feature.COLOR_RULES, free) -> PanelView.rules(ui, events, draft, rule, epoch)
            tab == Tab.STYLES && admin -> PanelView.limits(ui, events, epoch)
            else -> Fields.of(tab, slot, draft.current, free).forEachIndexed { index, field ->
                PanelView.row(ui, events, "#Fields", index, field, field.value(draft.current), "field", field.key, epoch)
            }
        }
    }

    private fun editorFields(ui: UICommandBuilder, events: UIEventBuilder) {
        ui.clear("#EditFields")
        ui.set("#EditAnchor.Value", draft.current.health.placement.name)
        Fields.placement.forEachIndexed { index, field -> PanelView.row(ui, events, "#EditFields", index, field, field.value(draft.current), "editorField", field.key) }
    }

    private fun refresh(message: Message? = null) {
        val ui = UICommandBuilder()
        val events = UIEventBuilder()
        fields(ui, events)
        PanelView.preview(ui, draft.current, tab)
        footer(ui, message)
        sendUpdate(ui, events, false)
    }

    private fun footer(ui: UICommandBuilder, message: Message? = null) {
        ui.set("#Save.Disabled", !draft.dirty)
        ui.set("#Status.Text", message ?: Message.translation(if (draft.dirty) "server.crity.status.unsaved" else "server.crity.status.saved"))
    }

    private fun status(key: String) {
        sendUpdate(UICommandBuilder().set("#Status.Text", Message.translation(key)).set("#EditStatus.Text", Message.translation(key)))
    }

    private fun place(show: Boolean) {
        placing = show
        val ui = UICommandBuilder().set("#Window.Visible", !show).set("#Overlay.Visible", !show).set("#Editor.Visible", show)
        sendUpdate(ui)
        if (show) placed() else refresh()
    }

    private fun placed() {
        val ui = UICommandBuilder()
        ui.set("#EditAnchor.Value", draft.current.health.placement.name)
        Fields.placement.forEachIndexed { index, field ->
            ui.set("#EditFields[$index] #Input.Value", field.number(draft.current))
            ui.set("#EditFields[$index] #Slider.Value", field.number(draft.current))
        }
        val layout = HealthLayout(draft.current.health)
        ui.clear("#FullHud").appendInline("#FullHud", layout.markup(outlined = true))
        layout.dress(ui, "#FullHud")
        ui.set("#FullHud #HealthText.Text", layout.text(65f, 100f))
        layout.fill(ui, "#FullHud", 0.65f, 0.9f)
        PanelView.sampleInfo(ui, layout, "#FullHud")
        footer(ui)
        sendUpdate(ui)
    }

    private fun move(direction: String) {
        val health = draft.current.health
        val right = health.placement.name.endsWith("RIGHT")
        val bottom = health.placement.name.startsWith("BOTTOM")
        when (direction) {
            "Left", "Right" -> health.x = (health.x + moveStep * (if (direction == "Right") 1 else -1) * (if (right) -1 else 1)).coerceIn(-4096, 4096)
            "Up", "Down" -> health.y = (health.y + moveStep * (if (direction == "Down") 1 else -1) * (if (bottom) -1 else 1)).coerceIn(-4096, 4096)
        }
        placed()
    }

    companion object {
        private val STILL_TABS = setOf(Tab.RETICLE, Tab.ZOOM, Tab.AIM)
        private const val EDGE = 24
        private const val PANEL_WIDTH = 710
        private const val PANEL_HEIGHT = 310
        private const val PANEL_MARGIN = 35
    }
}
