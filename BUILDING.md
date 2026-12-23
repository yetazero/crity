# Building Crity

## Requirements

- JDK 25 or newer (the Gradle wrapper downloads Gradle and Kotlin).
- Python 3 with NumPy and Pillow, only to re-render the preview target.

## Build and check

```bash
./gradlew --no-daemon clean check jar
```

The jar lands in `build/libs/Crity-<version>.jar`; the version comes from `src/main/resources/manifest.json`. The build
uses the Hytale server API from Hytale's Maven repository. To build against your own game instead:

```bash
./gradlew --no-daemon clean check jar serverCheckJar -PhytaleServerJar=/path/to/Server/HytaleServer.jar
```

`check` runs `src/test/kotlin/com/yetazero/crity/Checks.kt`: settings storage and cleaning, damage numbers and rules,
health bar layouts, all reticle shapes, the settings panel (every field, rule editing, the preview animation), reading
Crity 3 settings, the zoom curve, heal texts, the shared looks limits, the styles, translations (every key used in code and menus exists in all eight languages, with the same placeholders) and the menu documents
(balanced markup, existing pictures, no fields the game client cannot parse).

Then boot a real server with only the new jar:

```bash
python3 tools/server_check.py /path/to/Hytale/install/pre-release/package
```

It starts a server in a temporary folder with a new world, waits until Crity is enabled, and fails on any Crity error
in the log. It also installs `build/serverCheck/CrityServerCheck.jar` (from `src/serverCheck`, never released), whose
`crityshots` command fires the real projectile of every ranged weapon in the game, each in its own lane, once flat and
once lobbed high, follows it for 200 ticks, then flies the same shots with Crity's flight over the same ticks and
compares: every position of every projectile must lie within 0.01 blocks of Crity's path, and where it came to rest, of
Crity's landing. Legacy projectiles move by the real length of each server tick, so the check replays the tick lengths
it measured; a projectile that takes a random size at launch is flown with the size it got.

Its `crityaim` command then puts a sheep that stands still and takes no harm in front of every weapon's lane, a little
to the side, asks Crity for the zones of elevation and turn that land the shot on it, and fires real projectiles: into
the middle of every zone (they must hit) and just past its edges, by a degree or a third of a block, whichever is more
(they must miss). For a weapon with no zones it fires a sweep of elevations that must all miss. Weapons with a blast or
a random projectile size are left out. It passes with `AIM_OK`.

`crityguard` sends the admin commands as a player without permissions (nothing may change), then as an admin (they
must work), and checks that a locked part shows the server look: `GUARD_OK`. `crityleaks` spawns 200 pairs of
creatures, lights glows and shows numbers on them, removes them and checks that Crity lets go of everything:
`LEAKS_OK`. `critywheel` turns the mouse wheel for a creature with and without the zoom: the wheel must zoom, and
everything else must change the hotbar slot: `WHEEL_OK`. Last, `crity status` must report no failing module and no missing asset: `STATUS_OK`.

## Project layout

| Path | What |
| --- | --- |
| `settings/` | The look (all settings) with the game's codecs; `PlayerLook` stores it on the player, `ServerLooks` is the plugin config (defaults and shared looks); `OldSettings` reads Crity 3's file once per player |
| `damage/` | `DamageNumbers` takes the place of the game's damage-number system; `DamageText` picks the rule and text |
| `health/` | The target health bar HUD, its layout and the systems that show and fade it |
| `highlight/` | The glow on your target and the bounding boxes |
| `reticle/` | Reticle drawing and the system that shows it |
| `panel/` | The settings page, its fields, the draft being edited and the preview |
| `aim/` | Weapon reading, swing tests, projectile flights and the aim panel |
| `zoom/` | Double-crouch zoom |
| `heal/` | Heal numbers above every entity |
| `draw/` | Pictures turned into UI markup (reticles) |
| `command/` | `/crity` and its subcommands |
| `api/` | `CrityApi` and the events other mods use ([API](API.md)) |
| `watch/` | `Watch` keeps each module's failures apart, `Budget` limits how often a player may send page events, `Health` is the admin report |

## How Crity works with the engine

The source has no comments; what the code cannot say is written here.

**Damage numbers.** `DamageNumbers` takes the place of the engine's `DamageSystems.EntityUIEvents`: the number goes only
to the attacker, in their own look. The engine sends every viewer an entity's list of UI components whenever the list
changes or the entity comes into view, which would bring the game's combat text back. So numbers are only queued in
`EntityTexts`, and `SendEntityTexts` sends them after the engine's own update in the same tick, with the viewer's list
whenever the engine may have replaced it. Merged hits keep a running total per target and viewer, sent at most once per
merge window; the streak ends one window after the last hit.

**Hit strength.** The engine's damage breakdown (`WeaponDamageDataCollector`) sums the damage of a whole branch of the
chain, so a dagger combo shows as one range from its first stab to its whole combo. `HitRatio` walks the weapon's
chains itself and collects every `DamageEntityInteraction` (with its angled and targeted variants and the hit chains of
its projectiles) as single hits, grouped by the chain they come from (Primary, Secondary, each Ability, projectile hits) and whether a
charge with a hold time leads to them, as the engine's own breakdown labels charged attacks. A hit is looked up in the
groups of its `Damage.INTERACTION_TYPE`; `HitLadder` ranks its `initialAmount` (before armor) within that group.
`DamageSystems.ApplyDamage` rounds the amount before the inspect group runs, so damage is always whole.

**Heal numbers.** The engine records every stat change of the tick until `EntityStatsSystems.ClearChanges`, so
`HealNumbers` runs after the stat systems and before that clear. Small heals close together are added up.

**Glow.** The glow is an entity effect sent to one viewer as its own packet, never through the engine's effect sync,
and without an end: it stays until taken off. A creature shows one effect look at a time, so whenever the engine sends
the viewer the creature's own effect changes (hit flash, burn), the glow is taken off right after them and put back a
tick later: the client does not redraw an effect taken off and put on in the same update.

**Boxes.** The client draws the wire of a debug shape in a colour of its own, so a box is twelve thin solid bars (plus a
see-through body with the fill on), thicker with distance. Debug shapes cannot be moved, only cleared all at once: a
changed shot arc clears and redraws in the same tick, and systems that draw shapes every tick run after it. An arc that
did not change is redrawn only when it is about to fade.

**Weapons.** `WeaponProfile` reads the primary attack from the item's interaction chain the way the engine reads it for
tooltips, so modded weapons work. Shots that need the same charge on the same branch leave together as one volley; a
failure branch or a further combo step is another branch. A condition that spends a signature charge splits the special
attack from the ordinary one; a weapon with only the special attack has it as its ordinary one. A carried block (a
barrel) attacks through its carry interactions; a thrown item (bomb, potion) through its secondary attack when the
primary fires nothing. Profiles are read once per item.

**Flight.** Shots are flown with the engine's own physics of their kind: a standard projectile by its physics provider
the way the standard projectile system steps it (forces, entities, block cast with sliding, water, bounces, rest, body
turn), a legacy projectile by the legacy physics against real blocks with the shooter as creator. A standard projectile
always moves by 1/tps per tick, a legacy one by the real length of the tick. A projectile with a random model scale is
taken at the middle of its range. Blasts take whoever lies within the radius; an explosion only those a ray to the
middle of their box reaches past blocks that stop it.

**Hits are the client's.** A player's projectile is predicted by the client, which also decides what it hits.
`/crity aim trace` writes each launch and hit beside Crity's own flight so the two can be compared.

**Charge time.** Taken from the engine's own charge-start stamp, counted tick by tick when the stamp is missing.

**Zoom.** The game's spyglass zoom interaction, started on the player and cancelled when crouch is released, so the
player keeps every control and the camera stays the game's. The *Crity zoom* key is a server input action
(`Server/InputActions/Crity_Zoom.json`) with no default key; the client sends its press and release. Holding the key, a
double crouch and a zoom another mod asked for each start the zoom; the one asked for by a mod wins, then the key.

**Events for other mods.** Crity's events are fired on the server's event bus only when something listens, so they cost
nothing otherwise. They run inside the game's systems; the API guide tells listeners what they may do there.

**Weapon caches.** Weapon profiles and hit ladders are read once per item and forgotten whenever items or interactions
are loaded again, so a reloaded or modded weapon is read afresh.

**Zoom assets.** Effect values cannot change at runtime, so every zoom strength the panel offers is its own interaction
asset (`tools/zoom_assets.py`), eased in and out by the client through `InLerp` and `OutLerp`.

**Icon documents.** Custom UI resolves a texture path from the document that names it, so each effect icon has its own
tiny `.ui` document (`tools/effect_icons.py`).

**Texts in UI documents.** A `%server.*` text written into a `.ui` file shows in English for a player whose language
is another: the document is read before the server sends that player's translations. Every text of Crity's pages is
set from code with `Message.translation` (`PanelView.texts`), and the checks refuse `%server.` in Crity's `.ui` files.

**Pictures in UI.** Custom UI cannot show a picture made at runtime, so reticles travel as coloured groups: runs of equal
pixels merged into rectangles, colours snapped to a palette and alpha to a few levels.

**Effect icons.** Control effects the game draws no icon for (stun, root, freeze, slow) get Crity's own; any other
effect with a game icon gets a generic buff or debuff icon; internal effects show nothing.

**Server rules.** Every stored setting belongs to exactly one `Feature`, named by its BSON path; the unit checks verify it
and that each panel field changes only its own part's settings. A locked part copies its paths from the server look into
a copy of the player's look; an off part is turned off by its `off` action. The player's saved look never changes.

**Safety.** Every system body runs inside `Watch.guard(module)`: a failure is counted, logged the first time and then
every 1000th, and the other modules go on. Page events pass a token bucket (60, refilled 30 per second) and are refused
when a field is longer than 256 characters. Who is an admin is asked of the permissions on every event, never taken
from the page. Nearby boxes are capped at 64 boxes within 64 blocks.

## Texts

All player-facing text lives in `src/main/resources/Server/Languages/<language>/server.lang`, one file per language the
game supports: en-US, es-ES, fr-FR, pt-BR, ru-RU, tr-TR, uk-UA and zh-CN. English is the reference. The checks fail when a
language misses a key, has an extra one, leaves a text empty or changes its placeholders (`{name}`, `{amount}`, ...).

## Preview target

`src/main/resources/Common/UI/Custom/Crity/Preview/` holds the animated training dummy of the settings preview (30
frames), the standing dummy of the aim preview and the zoom views. They are rendered from the game's own model and hurt
animations:

```bash
python3 tools/render_preview.py /path/to/Hytale/Assets.zip
```

The zoom strengths are interaction assets built the same way as the game's spyglass zoom; after changing the strengths
(`STRENGTHS` in `zoom/Zoom.kt` and in the tool) regenerate them with:

```bash
python3 tools/zoom_assets.py
```

The effect icons next to the target's health bar and their small menu documents are drawn by:

```bash
python3 tools/effect_icons.py
```

## Cover pictures

Transparent PNGs of every ready-made style (damage numbers per color rule, heal number, health bar, reticles and
a 1920x1080 overlay) for editing a cover or screenshots, drawn by the mod's own code:

```bash
./gradlew cover -PhytaleFonts=/path/to/Hytale/install/pre-release/package/game/latest/Client/Data/Shared/UI/Fonts
```

They land in `build/cover/<style>/`.
