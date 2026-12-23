# Changelog

## 4.3.0

Hytale 0.9.0-PRE2 and 0.8.3

### Added

- **Zoom with the mouse wheel:** crouch and turn the wheel to zoom in, step by step up to your zoom strength. While
  zoomed in, the wheel works standing too; turn it all the way back and it changes hotbar slots again. On by default.
  With a block in hand the wheel stays the game's own.
- **Wheel without crouching:** a switch that lets the wheel always zoom first. Off by default, because the game sends
  the wheel and the number key of the next slot as the same action.

### Changed

- Zoom on a double crouch is now off by default, for saved looks too. Switch it back on in the Zoom tab.

## 4.2.4

Hytale 0.9.0-PRE2 and 0.8.3

### Changed

- Built against Hytale 0.9.0-pre.2. The same JAR runs on the 0.8.3 release.

## 4.2.3

Hytale 0.9.0-PRE1.1 and 0.8.1

### Changed

- Built against Hytale 0.9.0-pre.1.1. The same JAR runs on the 0.8.1 release.

## 4.2.2

Hytale 0.9.0-PRE1 and 0.8.0

### Changed

- Built against Hytale 0.9.0-pre.1. The same JAR runs on the 0.8.0 release.
- The previews no longer carry the "Previews use your unsaved changes." line, so the side panel fits without scrolling.

## 4.2.1

### Added

- **Zoom on a key only:** a new switch turns the double crouch off, so the zoom works only with the key bound in the
  game's controls (*Crity zoom*). The double crouch window is hidden while it is off.

## 4.2.0 — Extensions

Hytale 0.8.0-PRE8

### Added

- **Mods can add looks:** reticle shapes, health bar styles, floating number animations, effect icons and ready-made
  styles, listed in the panel next to Crity's own.
- **Mods can add logic:** hit kinds for color rules (Crity's own: killing blow, hit on a player, projectile) and
  `{placeholders}` for every text; an event before each hit can change its strength and kinds.
- **Addons tab:** mods put their own settings into `/crity`; they are saved in the look, shared with styles and follow the
  server rules like any part of Crity.
- **Limits:** admins keep any number setting of every player between two values, with `/crity limit`.
- **Tuning:** the numbers Crity works with (heal gathering, aim refresh, panel event budget, refusal color, glow strength,
  wall slack, most effect icons) are in `Crity.json`.

See [API](API.md) and [configuration](CONFIGURATION.md).

## 4.1.0 — API

Hytale 0.8.0-PRE8

### Added

- **Zoom key:** *Crity zoom* in the game's controls, not bound by default. Hold it to zoom; the double crouch still works.
- **Why no damage:** a hit that does no damage says why above the target: creative, invulnerable, PvP off, blocked or no
  damage. On by default; *Explain refused hits* on the damage tab turns it off.
- **API for other mods:** events before every floating text, refused hit, health bar, highlight and reticle, and calls to
  show texts, add effect icons, zoom, offer looks and read or change looks and server rules. See [API](API.md).

### Fixed

- A weapon whose item or interactions are reloaded is read again instead of keeping its old reach and hit scale.
- The health bar, aim panel and reticle no longer re-encode the player's settings every tick when nothing changed.

## 4.0.0 — Rewrite

Hytale 0.8.0-PRE7 · [Download](https://github.com/yetazero/crity/releases/tag/Crity0.8.0-PRE7)

Crity is rewritten from the ground up on the server's own mechanisms: settings are saved with each player and in the
server's config, every part runs on game ticks instead of its own timers, and every text is translated.

### Added

- **Eight languages:** English, Español, Français, Português (Brasil), Русский, Türkçe, Українська and 中文, following each player's game language.
- **Aim panel** for bows and other ranged weapons: distance, charge, the angle that hits and which way to turn, worked out from the game's own projectile physics, with a dotted arc of the shot and the blast reach of bombs. It mirrors to any side of the screen.
- **Zoom:** crouch twice quickly and hold to zoom in smoothly; let go to come back.
- **Heal numbers:** "+N" above every player and creature that heals.
- **Server rules:** for each of some thirty parts, admins choose who decides it: the players, the server look, or nobody as it is off. A Server page only admins see, and `/crity feature`.
- **Styles:** ready-made styles, including **Yeta**, the default look on a new server. Admins pin featured looks to the top and limit how many looks are shared, how many per player and how often.
- **Colour pickers** next to every colour field.
- **`/crity status`** checks that every part of Crity works; a failing part switches itself off and the rest keeps working.

### Changed

- Hit strength is measured within each attack of a weapon: quick swings, charged swings and abilities each have their own scale, so a weak and a strong hit of the same attack look different.
- Damage and heal numbers are whole numbers, as the game deals them.
- The settings panel follows the game's own menus and shows a live preview on every tab.

### Updating

Stop your world or server and replace the old Crity JAR with `Crity-4.0.0.jar`. Crity 3 settings are picked up the first
time each player joins. Servers keep their own default look; press **Reset** on the Server page to take Yeta.

## 3.4.3 — Hytale 0.8.0-PRE5 compatibility

Hytale 0.8.0-PRE5 · [Download](https://github.com/yetazero/crity/releases/tag/Crity0.8.0-PRE5)

### Fixed

- The target health bar no longer stays on screen and stops updating on Hytale 0.8.0-PRE5. The game removed `World.scheduleAfter`, which the health bar, the target highlight and the settings preview used for their timers; the module switched itself off after the first hit and left the last bar behind.
- The target highlight packet works with the new `UpdateModelvfxs` constructor.

### Improved

- Timers use the server's own scheduler when `World.scheduleAfter` is not available, and the old call when it is, so one JAR works on both.

## 3.4.2 — Custom reticles

Hytale 0.7.0-PRE1 · [Download](https://github.com/yetazero/crity/releases/tag/Crity0.7.0-PRE1-v3)

### Added

- Independent melee and ranged reticle profiles with 16 continuous shapes.
- Separate colors, outlines, center markers, opacity, size, rotation, proportions and offsets for each profile.
- Automatic weapon-based profile selection and manual melee/ranged selection.
- Dedicated melee and ranged previews in the native settings panel.
- Reticle preferences in per-player saves and shared appearance exports.
- Separate compatibility checks for reticle rendering and weapon selection, with diagnostics reporting.

### Improved

- Reticle previews appear as soon as the Reticle tab opens.
- Chevron tips stay at the aim point across size and rotation changes.
- Very low reticle opacity remains visible.
- HUD placement controls appear in the Health HUD tab.
- Static reticle geometry is cached and only sent again when the active design changes.

### Updating

Stop your world or server and replace the previous Crity JAR with `Crity-3.4.2.jar`.
Damage, HUD and highlight preferences are preserved. Open `/crity` → **Reticle**
to enable and customize the new reticles, then select **Save changes**.

## 3.2.4 — Combat appearance settings

Hytale 0.7.0-PRE1 · [Release notes](https://github.com/yetazero/crity/releases/tag/Crity0.7.0-PRE1-v2)

- Native settings panel with previews and HUD placement controls.
- Custom damage rules, labels, colors, conditions and priorities.
- Five HUD styles, nine screen anchors, vertical layouts and inverted fill direction.
- Target glow, diagnostic bounds, appearance sharing and feature diagnostics.
