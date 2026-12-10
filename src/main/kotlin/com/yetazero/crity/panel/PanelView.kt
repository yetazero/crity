package com.yetazero.crity.panel

import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType
import com.hypixel.hytale.server.core.Message
import com.hypixel.hytale.server.core.ui.Anchor
import com.hypixel.hytale.server.core.ui.DropdownEntryInfo
import com.hypixel.hytale.server.core.ui.LocalizableString
import com.hypixel.hytale.server.core.ui.Value
import com.hypixel.hytale.server.core.ui.builder.EventData
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder
import com.yetazero.crity.damage.DamageText
import com.yetazero.crity.damage.Hit
import com.yetazero.crity.heal.HealNumbers
import com.yetazero.crity.health.HealthLayout
import com.yetazero.crity.health.ShownEffect
import com.yetazero.crity.reticle.ReticleDrawing
import com.yetazero.crity.settings.DamageLook
import com.yetazero.crity.settings.HealthLook
import com.yetazero.crity.zoom.Zooms
import com.yetazero.crity.settings.Addons
import com.yetazero.crity.settings.Crity
import com.yetazero.crity.settings.Feature
import com.yetazero.crity.settings.Look
import com.yetazero.crity.settings.OnTarget
import com.yetazero.crity.settings.Placement
import com.yetazero.crity.settings.Part
import com.yetazero.crity.settings.Parts
import com.yetazero.crity.settings.Rule
import com.yetazero.crity.settings.Section
import com.yetazero.crity.settings.SharedLook
import com.yetazero.crity.settings.Show
import com.yetazero.crity.settings.Styles
import com.yetazero.crity.settings.duplicate
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

object PanelView {
    fun bindPage(events: UIEventBuilder) {
        for (each in Tab.entries) action(events, "#${each.key}Tab", "tab", each.name)
        for (button in BUTTONS) action(events, "#$button", button)
        for (direction in listOf("Left", "Right", "Up", "Down")) action(events, "#Move$direction", "move", direction)
        for ((button, value) in TEXT_BUTTONS) {
            events.addEventBinding(CustomUIEventBindingType.Activating, "#$button", EventData.of("Action", button).append("@Text", "$value.Value"), false)
        }
        bind(events, "#RuleList", "selectRule", "", "@Text")
        bind(events, "#EditAnchor", "anchor", "", "@Text")
    }

    private val BUTTONS = listOf("Save", "Close", "Reset", "Reload", "EditHud", "EditorBack", "RuleUp", "RuleDown", "RuleDelete", "Step", "Dock",
        "ReticleMelee", "ReticleRanged", "ReticleTarget", "ServerLookOpen", "ServerLookClose")
    private val PAGE_TEXTS = listOf(
        "#SettingsLabel.Text" to "server.crity.ui.settings",
        "#DamageTab.Text" to "server.crity.tab.damage",
        "#RulesTab.Text" to "server.crity.tab.rules",
        "#HealTab.Text" to "server.crity.tab.heal",
        "#HealthTab.Text" to "server.crity.tab.health",
        "#HighlightTab.Text" to "server.crity.tab.highlight",
        "#ReticleTab.Text" to "server.crity.tab.reticle",
        "#AimTab.Text" to "server.crity.tab.aim",
        "#ZoomTab.Text" to "server.crity.tab.zoom",
        "#AddonsTab.Text" to "server.crity.tab.addons",
        "#StylesTab.Text" to "server.crity.tab.styles",
        "#ServerTab.Text" to "server.crity.tab.server",
        "#ServerTab.TooltipText" to "server.crity.ui.serverEntry",
        "#ProfileTitle.Text" to "server.crity.ui.profile",
        "#Reset.Text" to "server.crity.ui.defaults",
        "#Reset.TooltipText" to "server.crity.ui.defaults.hint",
        "#Reload.Text" to "server.crity.ui.reload",
        "#Reload.TooltipText" to "server.crity.ui.reload.hint",
        "#AdminEditingLabel.Text" to "server.crity.admin.editing",
        "#ServerLookClose.Text" to "server.crity.admin.backToMine",
        "#ServerOffLabel.Text" to "server.crity.ui.serverOff",
        "#ServerSetLabel.Text" to "server.crity.ui.serverSet",
        "#AdminServerLookLabel.Text" to "server.crity.admin.serverLook",
        "#AdminServerLookHintLabel.Text" to "server.crity.admin.serverLook.hint",
        "#ServerLookOpen.Text" to "server.crity.admin.editServerLook",
        "#AdminPartLabel.Text" to "server.crity.admin.part",
        "#AdminDecidesLabel.Text" to "server.crity.admin.decides",
        "#EditHud.Text" to "server.crity.ui.place",
        "#RuleUp.Text" to "server.crity.ui.up",
        "#RuleDown.Text" to "server.crity.ui.down",
        "#RuleDelete.Text" to "server.crity.ui.delete",
        "#NewRuleId.PlaceholderText" to "server.crity.ui.newRule",
        "#RuleAdd.Text" to "server.crity.ui.addRule",
        "#PresetsLabel.Text" to "server.crity.ui.presets",
        "#PresetApply.Text" to "server.crity.ui.apply",
        "#ShareLockedLabel.Text" to "server.crity.ui.shareLocked",
        "#SharedLooksLabel.Text" to "server.crity.ui.sharedLooks",
        "#SharedApply.Text" to "server.crity.ui.apply",
        "#SharedRemove.Text" to "server.crity.ui.remove",
        "#SharedFeature.Text" to "server.crity.ui.feature",
        "#SharedNone.Text" to "server.crity.ui.sharedNone",
        "#ShareYoursLabel.Text" to "server.crity.ui.shareYours",
        "#ShareName.PlaceholderText" to "server.crity.ui.shareName",
        "#ShareSave.Text" to "server.crity.ui.share",
        "#ReticleMelee.Text" to "server.crity.ui.meleeDesign",
        "#ReticleRanged.Text" to "server.crity.ui.rangedDesign",
        "#ReticleTarget.Text" to "server.crity.ui.targetDesign",
        "#PreviewLabel.Text" to "server.crity.ui.preview",
        "#MeleeLabel.Text" to "server.crity.ui.melee",
        "#RangedLabel.Text" to "server.crity.ui.ranged",
        "#OnTargetLabel.Text" to "server.crity.ui.onTarget",
        "#ZoomNormalLabel.Text" to "server.crity.ui.zoomNormal",
        "#ZoomFullLabel.Text" to "server.crity.ui.zoomFull",
        "#SamplesLabel.Text" to "server.crity.ui.samples",
        "#Save.Text" to "server.crity.ui.save",
        "#Close.Text" to "server.crity.ui.close",
        "#EditorTitle.Text" to "server.crity.editor.title",
        "#Step.TooltipText" to "server.crity.editor.step.hint",
        "#Dock.Text" to "server.crity.editor.dock",
        "#EditStatus.Text" to "server.crity.editor.note",
        "#MoveLeft.Text" to "server.crity.ui.left",
        "#MoveUp.Text" to "server.crity.ui.up",
        "#MoveDown.Text" to "server.crity.ui.down",
        "#MoveRight.Text" to "server.crity.ui.right",
        "#EditorBack.Text" to "server.crity.editor.back"
    )
    private val RULE_TEXTS = listOf(
        "#PlayersLabel.Text" to "server.crity.rule.players",
        "#Players.Text" to "server.crity.rule.players",
        "#ServerLabel.Text" to "server.crity.rule.server",
        "#Server.Text" to "server.crity.rule.server",
        "#OffLabel.Text" to "server.crity.rule.off",
        "#Off.Text" to "server.crity.rule.off"
    )

    fun texts(ui: UICommandBuilder, at: String = "", texts: List<Pair<String, String>> = PAGE_TEXTS) {
        for ((property, key) in texts) ui.set(if (at.isEmpty()) property else "$at $property", Message.translation(key))
    }

    private val TEXT_BUTTONS = listOf("RuleAdd" to "#NewRuleId", "PresetApply" to "#PresetList", "SharedApply" to "#SharedList",
        "SharedRemove" to "#SharedList", "SharedFeature" to "#SharedList", "ShareSave" to "#ShareName")

    fun action(events: UIEventBuilder, selector: String, action: String, path: String = "") {
        events.addEventBinding(CustomUIEventBindingType.Activating, selector, EventData.of("Action", action).append("Path", path), false)
    }

    fun bind(events: UIEventBuilder, selector: String, action: String, path: String, key: String, epoch: Int? = null, property: String = "Value") {
        val data = EventData.of("Action", action).append("Path", path).append(key, "$selector.$property").append("Source", selector)
        if (epoch != null) data.append("Epoch", epoch.toString())
        events.addEventBinding(CustomUIEventBindingType.ValueChanged, selector, data, false)
    }

    fun section(ui: UICommandBuilder, tab: Tab, slot: ReticleSlot, look: Look, shared: List<Pair<String, SharedLook>>, admin: Boolean, free: Boolean) {
        val editing = slot.shown(look)
        for (each in Tab.entries) {
            ui.set("#${each.key}On.Visible", each == tab)
            ui.set("#${each.key}Lock.Visible", !free && (Fields.off(each, free) || Fields.locked(each, free)))
        }
        ui.set("#ServerEntry.Visible", admin)
        ui.set("#AddonsEntry.Visible", Addons.all.isNotEmpty())
        ui.set("#EditingServer.Visible", free)
        ui.set("#ProfileTitle.Text", Message.translation(if (free) "server.crity.ui.serverProfile" else "server.crity.ui.profile"))
        ui.set("#ServerLookOpen.Text", Message.translation(if (free) "server.crity.admin.backToMine" else "server.crity.admin.editServerLook"))
        ui.set("#ServerOff.Visible", Fields.off(tab, free))
        ui.set("#ServerSet.Visible", !Fields.off(tab, free) && Fields.locked(tab, free))
        ui.set("#ServerTools.Visible", tab == Tab.SERVER)
        ui.set("#SectionTitle.Text", Message.translation("server.crity.tab.${tab.key.lowercase(Locale.ROOT)}"))
        val hint = if (tab == Tab.RETICLE) "server.crity.tab.reticle.${editing.name.lowercase(Locale.ROOT)}" else "server.crity.tab.${tab.key.lowercase(Locale.ROOT)}.hint"
        ui.set("#SectionHint.Text", Message.translation(hint))
        ui.set("#RuleTools.Visible", tab == Tab.RULES && !Fields.off(tab, free) && Fields.open(Feature.COLOR_RULES, free))
        ui.set("#HudTools.Visible", tab == Tab.HEALTH && look.healthBar == Show.CRITY && !Fields.off(tab, free) && Fields.open(Feature.BAR_PLACEMENT, free))
        ui.set("#ReticleProfileTools.Visible", tab == Tab.RETICLE && look.reticle.enabled && !Fields.off(tab, free))
        ui.set("#ReticleMelee.Disabled", editing == ReticleSlot.MELEE)
        ui.set("#ReticleRanged.Disabled", editing == ReticleSlot.RANGED)
        ui.set("#ReticleTarget.Disabled", editing == ReticleSlot.TARGET)
        ui.set("#ReticleRanged.Visible", Fields.open(Feature.RANGED_RETICLE, free))
        ui.set("#ReticleTarget.Visible", look.reticle.onTarget == OnTarget.OWN && Fields.open(Feature.TARGET_RETICLE, free))
        ui.set("#ReticlePreviewPanel.Visible", tab == Tab.RETICLE)
        ui.set("#ZoomPreview.Visible", tab == Tab.ZOOM)
        ui.set("#AimPreview.Visible", tab == Tab.AIM)
        ui.set("#CombatPreview.Visible", tab !in setOf(Tab.RETICLE, Tab.ZOOM, Tab.AIM))
        ui.set("#DamageExtras.Visible", tab == Tab.DAMAGE || tab == Tab.RULES)
        ui.set("#StyleTools.Visible", tab == Tab.STYLES)
        if (tab == Tab.STYLES) styles(ui, shared, admin, free)
    }

    private fun styles(ui: UICommandBuilder, shared: List<Pair<String, SharedLook>>, admin: Boolean, free: Boolean) {
        ui.set("#PresetList.Entries", Styles.choices.all.map { DropdownEntryInfo(LocalizableString.fromMessageId(it.label), it.id) })
        ui.set("#PresetList.Value", Styles.FIRST)
        ui.set("#SharedList.Entries", shared.map { (name, look) ->
            val text = if (look.featured) LocalizableString.fromMessageId("server.crity.ui.featuredEntry", mapOf("name" to name)) else LocalizableString.fromString(name)
            DropdownEntryInfo(text, name)
        })
        shared.firstOrNull()?.let { ui.set("#SharedList.Value", it.first) }
        ui.set("#SharedFeature.Visible", admin)
        val sharing = free || Crity.enabled(Feature.SHARING)
        ui.set("#PresetParts.Visible", free || Crity.enabled(Feature.PRESETS))
        ui.set("#ShareParts.Visible", sharing)
        ui.set("#ShareLocked.Visible", !sharing)
        ui.set("#SharedRow.Visible", shared.isNotEmpty())
        ui.set("#SharedNone.Visible", shared.isEmpty())
    }

    fun limits(ui: UICommandBuilder, events: UIEventBuilder, epoch: Int) {
        ui.appendInline("#Fields", "Label { Anchor: (Height: 30, Top: 4); Text: %server.crity.admin.shareLimits; Style: (FontSize: 13, TextColor: #8fa3b8, RenderBold: true, RenderUppercase: true, VerticalAlignment: Center); }")
        val limits = Crity.limits
        Fields.limits.forEachIndexed { index, field -> row(ui, events, "#Fields", index + 1, field, field.value(limits), "limit", field.key, epoch) }
    }

    fun rules(ui: UICommandBuilder, events: UIEventBuilder, draft: Draft, selected: String?, epoch: Int) {
        val rules = draft.current.damage.rules
        ui.set("#RuleList.Entries", rules.mapIndexed { index, rule ->
            DropdownEntryInfo(LocalizableString.fromString("${index + 1}. ${rule.id}"), rule.id)
        })
        ui.set("#RuleDelete.Disabled", selected == null)
        ui.set("#RuleUp.Disabled", selected == null || rules.firstOrNull()?.id == selected)
        ui.set("#RuleDown.Disabled", selected == null || rules.lastOrNull()?.id == selected)
        if (selected == null) return
        ui.set("#RuleList.Value", selected)
        val rule = draft.rule(selected)
        Fields.rule.forEachIndexed { index, field -> row(ui, events, "#Fields", index, field, field.value(rule), "rule", field.key, epoch) }
    }

    fun server(ui: UICommandBuilder, events: UIEventBuilder, epoch: Int) {
        var index = 0
        fun line(target: String, label: String, features: List<Part>, part: Boolean) {
            ui.append("#Fields", "Crity/ServerRule.ui")
            val at = "#Fields[${index++}]"
            texts(ui, at, RULE_TEXTS)
            ui.set("$at #Indent.Visible", part)
            ui.set("$at #Label.Visible", part)
            ui.set("$at #Heading.Visible", !part)
            ui.set("$at ${if (part) "#Label" else "#Heading"}.Text", Message.translation(label))
            val rules = features.map(Crity::rule).toSet()
            for (rule in Rule.entries) {
                val choice = rule.name.lowercase(Locale.ROOT).replaceFirstChar { it.uppercaseChar() }
                val allowed = features.any { it.allows(rule) }
                val chosen = allowed && rules == setOf(rule)
                ui.set("$at #${choice}Chosen.Visible", chosen)
                ui.set("$at #$choice.Visible", allowed && !chosen)
                if (allowed && !chosen) events.addEventBinding(CustomUIEventBindingType.Activating, "$at #$choice",
                    EventData.of("Action", "ServerRule").append("Path", target).append("Choice", rule.name).append("Epoch", epoch.toString()), false)
            }
        }
        line(Parts.ALL, "server.crity.section.all", Parts.entries, part = false)
        for (section in Section.entries) {
            val parts = section.features
            if (parts.isEmpty()) continue
            line("${Parts.SECTION}${section.key}", "server.crity.section.${section.key}", parts, part = false)
            for (part in parts) line(part.key, part.label, listOf(part), part = true)
        }
    }

    fun <T> row(ui: UICommandBuilder, events: UIEventBuilder, parent: String, index: Int, field: Field<T>, value: String, action: String, path: String,
                epoch: Int? = null) {
        ui.append(parent, "Crity/Field${field.kind.name.lowercase(Locale.ROOT).replaceFirstChar { it.uppercaseChar() }}.ui")
        val at = "$parent[$index]"
        ui.set("$at #Label.Text", Message.translation(field.label))
        if (field.hint) ui.set("$at #Label.TooltipText", Message.translation(field.hintKey))
        when (field.kind) {
            Kind.NUMBER -> {
                val number = value.toDouble().coerceIn(field.min, field.max)
                ui.set("$at #Slider.Min", field.min)
                ui.set("$at #Slider.Max", field.max)
                ui.set("$at #Slider.Step", field.step)
                ui.set("$at #Slider.Value", number)
                ui.set("$at #Input.Format.MinValue", field.min)
                ui.set("$at #Input.Format.MaxValue", field.max)
                ui.set("$at #Input.Format.Step", field.step)
                ui.set("$at #Input.Format.MaxDecimalPlaces", if (field.step >= 1.0) 0 else 2)
                ui.set("$at #Input.Value", number)
                bind(events, "$at #Slider", action, path, "@Number", epoch)
                bind(events, "$at #Input", action, path, "@Number", epoch)
            }
            Kind.TOGGLE -> {
                ui.set("$at #Input.Value", value.toBoolean())
                bind(events, "$at #Input", action, path, "@Flag", epoch)
            }
            Kind.COLOR -> {
                ui.set("$at #Input.Value", value)
                ui.set("$at #Picker.Color", value)
                bind(events, "$at #Input", action, path, "@Text", epoch)
                bind(events, "$at #Picker", action, path, "@Text", epoch, "Color")
            }
            Kind.PICK -> {
                ui.set("$at #Input.Entries", field.picks.map { DropdownEntryInfo(LocalizableString.fromMessageId(field.pickLabel(it)), it) })
                ui.set("$at #Input.Value", value)
                bind(events, "$at #Input", action, path, "@Text", epoch)
            }
            Kind.TEXT -> {
                ui.set("$at #Input.Value", value)
                bind(events, "$at #Input", action, path, "@Text", epoch)
            }
            Kind.HEADING -> {}
            Kind.OFF -> ui.set("$at #SwitchedOffLabel.Text", Message.translation("server.crity.ui.switchedOff"))
            Kind.LOCKED -> ui.set("$at #LockedByServerLabel.Text", Message.translation("server.crity.ui.lockedByServer"))
        }
    }

    fun <T> sync(ui: UICommandBuilder, at: String, field: Field<T>, value: String, source: String?) {
        when (field.kind) {
            Kind.NUMBER -> {
                val number = value.toDouble().coerceIn(field.min, field.max)
                if (source != "$at #Slider") ui.set("$at #Slider.Value", number)
                if (source != "$at #Input") ui.set("$at #Input.Value", number)
            }
            Kind.COLOR -> {
                if (source != "$at #Input") ui.set("$at #Input.Value", value)
                if (source != "$at #Picker") ui.set("$at #Picker.Color", value)
            }
            else -> {}
        }
    }

    fun preview(ui: UICommandBuilder, look: Look, tab: Tab) {
        if (tab == Tab.AIM) return AimPreview.show(ui, look)
        if (tab == Tab.ZOOM) {
            val shown = Zooms.STRENGTHS.indexOf(Zooms.nearest(look.zoom.strength)) + 1
            for (step in 1..Zooms.STRENGTHS.size) ui.set("#Z$step.Visible", step == shown)
            return
        }
        if (tab == Tab.RETICLE) {
            ui.clear("#MeleeReticlePreview").appendInline("#MeleeReticlePreview", ReticleDrawing.markup(look.reticle.melee))
            ui.clear("#RangedReticlePreview").appendInline("#RangedReticlePreview", ReticleDrawing.markup(look.reticle.ranged))
            ui.clear("#TargetReticlePreview").appendInline("#TargetReticlePreview", ReticleDrawing.markup(look.reticle.design(rangedWeapon = false, aimed = true)))
            ui.set("#ReticlePreviewNote.Text", Message.translation(if (look.reticle.enabled) "server.crity.preview.reticle" else "server.crity.preview.reticleOff"))
            return
        }
        ui.clear("#MiniHud")
        if (look.healthBar == Show.CRITY) {
            val small = look.health.copyForPreview()
            val layout = HealthLayout(small)
            ui.setObject("#MiniHud.Anchor", Anchor().apply {
                setHeight(Value.of(maxOf(70, layout.infoHeight + 12)))
                setBottom(Value.of(4))
            })
            ui.appendInline("#MiniHud", layout.markup())
            layout.dress(ui, "#MiniHud")
            layout.fill(ui, "#MiniHud", 1f, 1f)
            sampleInfo(ui, layout, "#MiniHud")
        }
        ui.clear("#Palette")
        look.damage.rules.forEachIndexed { index, rule ->
            ui.append("#Palette", "Crity/PaletteRow.ui")
            val example = DamageText.label(Hit(maxOf(SAMPLE.amount, rule.fromAmount).coerceAtMost(rule.toAmount), maxOf(SAMPLE.ratio, rule.fromRatio),
                rule.cause, rule.weapon), look.damage.onlyRule(rule))
            ui.set("#Palette[$index] #Name.Text", rule.id)
            ui.set("#Palette[$index] #Swatch.Background", rule.color)
            ui.set("#Palette[$index] #Sample.Text", if (rule.enabled) example?.text ?: "0" else "-")
            ui.set("#Palette[$index] #Sample.Style.TextColor", rule.color)
        }
    }

    private val SAMPLE = Hit(42f, 0.9f)
    private val HITS = listOf(Hit(12f, 0.3f), Hit(27f, 0.6f), Hit(42f, 0.95f))
    private val HEALS = listOf(10f, 15f, 20f)
    private const val SAMPLE_HEALTH = 100f

    fun frame(ui: UICommandBuilder, look: Look, tab: Tab, elapsedMs: Long, shown: Int): Int = when (tab) {
        Tab.HEAL -> heals(ui, look, elapsedMs, shown)
        else -> hits(ui, look, elapsedMs, shown)
    }

    private fun showFrame(ui: UICommandBuilder, frame: Int, shown: Int) {
        if (frame == shown) return
        ui.set("#T$shown.Visible", false)
        ui.set("#T$frame.Visible", true)
    }

    private fun hits(ui: UICommandBuilder, look: Look, elapsedMs: Long, shown: Int): Int {
        val loop = elapsedMs % (PreviewTarget.BEAT_MS * HITS.size)
        val hit = (loop / PreviewTarget.BEAT_MS).toInt()
        val local = (loop % PreviewTarget.BEAT_MS) / 1000f
        val frame = PreviewTarget.frame(elapsedMs)
        showFrame(ui, frame, shown)
        val struck = HITS[hit]
        val label = when (look.damageNumbers) {
            Show.HIDDEN -> null
            Show.CRITY -> DamageText.label(struck, look.damage)
            Show.GAME -> DamageText.label(struck, PLAIN)
        }
        val color = label?.let { if (look.damageNumbers == Show.GAME) "#ffffff" else String.format(Locale.ROOT, "#%06x", it.rgb) }
        float(ui, label?.text, color, look.damage.animation, look.damage.spread, look.damage.spreadFrom, look.damage.spreadTo, hit, local)
        if (look.healthBar == Show.CRITY) {
            val before = 1f - HITS.take(hit).sumOf { it.amount.toDouble() }.toFloat() / SAMPLE_HEALTH
            val after = before - struck.amount / SAMPLE_HEALTH
            val now = before + (after - before) * (local / 0.25f).coerceAtMost(1f)
            val trail = before + (after - before) * ((local - 0.35f) / 0.4f).coerceIn(0f, 1f)
            bar(ui, look, now, trail, now)
        }
        return frame
    }

    private fun heals(ui: UICommandBuilder, look: Look, elapsedMs: Long, shown: Int): Int {
        val loop = elapsedMs % (PreviewTarget.BEAT_MS * HEALS.size)
        val step = (loop / PreviewTarget.BEAT_MS).toInt()
        val local = (loop % PreviewTarget.BEAT_MS) / 1000f
        showFrame(ui, PreviewTarget.IDLE_FRAME, shown)
        val amount = HEALS[step]
        val text = if (look.heal.enabled) HealNumbers.text(amount, look.heal) else null
        float(ui, text, look.heal.color, look.damage.animation, false, 0f, 0f, step, local)
        if (look.healthBar == Show.CRITY) {
            val from = 1f - HEALS.drop(step).sum() / SAMPLE_HEALTH
            val goal = from + amount / SAMPLE_HEALTH
            val now = from + (goal - from) * (local / 0.6f).coerceAtMost(1f)
            bar(ui, look, now, now, goal)
        }
        return PreviewTarget.IDLE_FRAME
    }

    private fun float(ui: UICommandBuilder, text: String?, color: String?, animation: String, spread: Boolean, from: Float, to: Float, beat: Int, local: Float) {
        val motion = PreviewTarget.motion(animation)
        val visible = text != null && color != null && local < motion.seconds
        ui.set("#SampleDamage.Visible", visible)
        if (!visible) return
        val progress = local / motion.seconds
        val shrink = (progress / 0.3f).coerceAtMost(1f)
        val rise = ((progress - 0.1f) / 0.9f).coerceIn(0f, 1f)
        val side = if (spread) sin(Math.toRadians((from + (to - from) * ((beat * 0.37f + 0.21f) % 1f)).toDouble())).toFloat() else 0f
        ui.set("#SampleDamage.Text", text)
        ui.set("#SampleDamage.Style.TextColor", color)
        ui.set("#SampleDamage.Style.FontSize", (motion.fontSize * (1f - 0.45f * shrink)).roundToInt())
        ui.setObject("#SampleDamage.Anchor", Anchor().apply {
            setLeft(Value.of((8 + side * motion.spread).roundToInt()))
            setRight(Value.of((8 - side * motion.spread).roundToInt()))
            setTop(Value.of((PreviewTarget.HEAD_TOP - motion.rise * rise).roundToInt()))
            setHeight(Value.of(42))
        })
    }

    fun sampleInfo(ui: UICommandBuilder, layout: HealthLayout, prefix: String) {
        layout.name(ui, prefix, Message.translation("server.crity.preview.targetName"))
        layout.effects(ui, prefix, SAMPLE_EFFECTS, null)
    }

    private val SAMPLE_EFFECTS = listOf(ShownEffect("Burn", 3), ShownEffect("Stun", 2), ShownEffect("Slow", 7))

    private fun bar(ui: UICommandBuilder, look: Look, health: Float, trail: Float, healed: Float) {
        val layout = HealthLayout(look.health.copyForPreview())
        ui.set("#MiniHud #HealthText.Text", layout.text(health * 100f, 100f))
        layout.fill(ui, "#MiniHud", health, trail, healed)
    }

    private const val PREVIEW_BAR = 270

    private val PLAIN = DamageLook().apply {
        color = "#ffffff"
        rules = emptyList()
    }

    private fun HealthLook.copyForPreview() =
        HealthLook.CODEC.duplicate(this).also {
            it.placement = Placement.CENTER
            it.x = 0
            it.y = 0
            it.length = minOf(PREVIEW_BAR, it.length)
        }
}
