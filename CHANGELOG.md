# Changelog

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
