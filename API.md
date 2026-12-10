# Crity API

Other server mods can build on Crity: add reticle shapes, health bar styles, number animations, effect icons, ready-made
styles, hit kinds for color rules and `{placeholders}` for texts; put their own settings into the `/crity` panel; change
every text, bar, highlight and reticle before it shows; and read or change looks, server rules and limits. Everything
lives in the package `com.yetazero.crity.api`: `CrityApi` holds the calls, and the events go through the server's event bus.

Register your additions in your plugin's `setup()`. Ids are 1 to 64 letters, digits, `_`, `.`, `:` or `-`; prefix them
with your mod (`mymod:star`). Adding an id that is taken replaces it. A look keeps the id it was saved with, so a player
who picked your shape gets it back when your mod is installed again; while it is missing Crity draws its own default.
Labels are translation keys from your own language files.

## Setup

Add the Crity JAR to your build as a compile-only dependency and list Crity in your `manifest.json`:

```json
"Dependencies": { "yetazero:Crity": "*" }
```

Use `"OptionalDependencies"` instead if your mod should also run without Crity; then only touch Crity classes after checking
that the plugin is loaded.

Every call and every event runs on the world thread. Events are fired from inside the game's systems, so a listener may read
components through `viewer.getStore()` but must not add or remove entities or components directly.

## Events

Listen with your plugin's event registry. All events can be cancelled with `setCancelled(true)`.

```java
getEventRegistry().register(CrityTextEvent.class, event -> {
    if (event.getKind() == CrityTextEvent.Kind.HIT && event.getRatio() > 0.95f) event.setText("OVERKILL " + event.getText());
});
```

| Event | Fired | You can change | Cancelling |
| --- | --- | --- | --- |
| `CrityHitEvent` | When a player deals damage that Crity shows, before the color rule is picked. Carries the `Damage`, the amount, the hit strength and the hit kinds Crity found (`kill`, `player`, `projectile`). | `ratio`, `tags` (add your own kinds, such as `mymod:headshot`) | Shows nothing for this hit |
| `CrityTextEvent` | Before any floating text Crity shows: a hit (`HIT`), a merged total (`TOTAL`), a heal (`HEAL`) or the reason a hit did no damage (`REASON`). Carries the viewer, the target, the `Damage` (hits and reasons), the amount and the hit strength from 0 to 1 (hits and totals). | `text`, `rgb` (`0xRRGGBB`), `angle` | Shows nothing |
| `CrityRefusedHitEvent` | When a player's hit does no damage and the player shows reasons. `reason` is the translation key Crity found (creative, invulnerable, PvP off, blocked, no damage) or `null`. | `reason`: any translation key from your own language files, or `null` | Shows nothing |
| `CrityTargetBarEvent` | When a player's hit would show the target health bar. `name` is the name Crity found. | `name` | The bar ignores this hit; cancel it for a boss with its own bar |
| `CrityHighlightEvent` | When a player's hit would highlight the target. | | No glow or box for this hit |
| `CrityReticleEvent` | Every tick while a player uses Crity's reticle. `design` is a copy of what would be drawn; `aimed` says it is on a target, `ranged` that a ranged weapon is held. | `design` | The game's own reticle shows instead |

## Calls

All calls are `@JvmStatic` on `CrityApi`.

| Call | What it does |
| --- | --- |
| `look(store, player)` | A copy of the look the player sees, server rules applied |
| `savedLook(store, player)` | A copy of the look the player saved |
| `keepLook(store, player, look)` | Saves a look for the player (cleaned to valid values first) |
| `resetLook(store, player)` | Takes the player back to the server look |
| `serverLook()` | A copy of the server's default look |
| `parts()` / `part(key)` | Every part of Crity the server rules work on, addons included |
| `rule(part)` / `setRule(part, rule)` | Who decides a part of Crity: `PLAYERS`, `SERVER` or `OFF`. `setRule` returns `false` when the part cannot take that rule. `Feature` values are parts |
| `numberPaths()` | Every number setting by its path, such as `Health.Length` |
| `numberLimit(path)` / `limitNumber(path, min, max)` / `clearNumberLimit(path)` | The range players are held to for a number setting |
| `offerLook(name, look, featured)` | Adds a ready-made look to the server's shared looks. Players cannot take over the name; a name a player already uses is refused (`false`) |
| `withdrawLook(name)` | Removes a look your mod offered |
| `showText(store, viewer, target, text, rgb, angle)` | Shows your own floating text above `target`, to `viewer` only, in the viewer's damage number style. Returns `false` when the viewer hides damage numbers |
| `effectIcons()` | The icon ids Crity can show next to the health bar, yours included |
| `effectIcon(effectId, icon)` | Shows `icon` for an entity effect, or nothing when `icon` is `null` |
| `defaultEffectIcon(effectId)` | Goes back to Crity's own choice for that effect |
| `zoom(store, player, strength)` | Zooms the player's camera like a spyglass, from 1.5 to 10 times, until `stopZoom`. It takes over a zoom the player holds |
| `stopZoom(store, player)` / `zooming(store, player)` | Ends your zoom / says whether the player's camera is zoomed |
| `hitStrength(item, amount, initialAmount, attack)` | Crity's hit strength from 0 to 1 for damage dealt with `item` by the attack of that interaction type |
| `aimStatus(store, player)` / `aimTarget(store, player)` | What the aim panel sees for the player right now, or `null` when it is not running |

`Part`, `Feature`, `Rule`, `Limit`, `Look` and `ReticleDesign` are Crity's own settings classes in `com.yetazero.crity.settings`; their fields
match the keys in [the configuration guide](CONFIGURATION.md).

## Your own looks

| Call | Adds |
| --- | --- |
| `addReticleShape(id, label, drawer)` | A reticle shape. `drawer.draw(design, pen)` draws with Java2D shapes around the centre (0, 0), `design.size` being the radius; `pen.stroke` outlines a shape with the player's line thickness, `pen.fill` fills it. Crity adds the outline, colors, rotation and stretch |
| `addBarStyle(id, label, skin)` | A health bar style. `BarSkin` sets the inset, the thickest bar, where the text goes (`OVER`, `ABOVE`, `ONLY`), a panel behind, a frame, segments, and optionally a `.ui` document from your pack added behind the bar |
| `addTextAnimation(asset, label)` | A floating number animation: the id of a combat text asset in your pack (copy `CrityCombat` from Crity's pack to start) |
| `addEffectIcon(id, label, document)` | An effect icon: a `.ui` document in your pack, about 24×24. Players can hide it like Crity's own; use `effectIcon(effectId, id)` to show it for your effects |
| `addStyle(id, label, look)` | A ready-made style in the Styles tab; `look` makes a fresh `Look` each time |

```java
CrityApi.addReticleShape("mymod:star", "server.mymod.reticle.star", (design, pen) -> {
    double r = design.getSize();
    pen.stroke(new Ellipse2D.Double(-r, -r, r * 2, r * 2));
    pen.fill(new Rectangle2D.Double(-1, -r, 2, r * 2));
});
```

## Your own logic

| Call | Adds |
| --- | --- |
| `addHitTag(id, label)` | A hit kind players can pick in a color rule. Put it on hits in `CrityHitEvent.getTags()` |
| `addPlaceholder(name, placeholder)` | A `{name}` players can write in any damage, total, heal or rule text. `placeholder.value(context)` gets the viewer, target, kind, `Damage`, amount and the viewer's language, and returns the text, or `null` to leave `{name}` as it is. `amount`, `cause`, `current`, `max` and `percent` are Crity's own |

```java
CrityApi.addHitTag("mymod:headshot", "server.mymod.tag.headshot");
CrityApi.addPlaceholder("target", context -> MyNames.of(context.getTarget()));
getEventRegistry().register(CrityHitEvent.class, event -> {
    if (Headshots.was(event.getDamage())) event.getTags().add("mymod:headshot");
});
```

Weapons need no API: Crity reads every weapon, modded ones included, from the game's item and interaction assets, and reads
them again when they reload. `hitStrength` gives the same hit strength Crity uses.

## Addons in the panel

An addon puts its own settings into the `/crity` panel, on an **Addons** tab that appears once any addon is registered.
They are saved in each player's look, so they come with styles, sharing, the server look, the server rules (each addon is
a part under the `addons` section: players decide, server look, or off) and the Defaults button.

```java
CrityAddon addon = new CrityAddon("mymod", "server.mymod.title")
    .toggle("glow", "server.mymod.glow", true)
    .number("size", "server.mymod.size", 0.5, 3, 0.5, 1)
    .color("tint", "server.mymod.tint", "#ff4040")
    .choice("mode", "server.mymod.mode", Map.of("calm", "server.mymod.mode.calm", "wild", "server.mymod.mode.wild"), "calm")
    .text("prefix", "server.mymod.prefix", "");
CrityApi.addAddon(addon);

double size = CrityApi.numberSetting(store, player, "mymod", "size");
boolean on = CrityApi.addonOn("mymod") && CrityApi.toggleSetting(store, player, "mymod", "glow");
```

Addon ids are a lowercase letter followed by up to 31 lowercase letters or digits; setting keys are letters and digits.
`setting(store, player, addon, key)` returns any setting as text, always valid (out-of-range or unknown values give the
default). When the server switches an addon off, every player reads its defaults; `addonOn` tells you to stop altogether.

## Example: a boss with its own bar

```java
getEventRegistry().register(CrityTargetBarEvent.class, event -> {
    Store<EntityStore> store = event.getTarget().getStore();
    if (store.getComponent(event.getTarget(), BossBar.TYPE) != null) event.setCancelled(true);
});
getEventRegistry().register(CrityRefusedHitEvent.class, event -> {
    Store<EntityStore> store = event.getTarget().getStore();
    if (store.getComponent(event.getTarget(), Shielded.TYPE) != null) event.setReason("server.mymod.hit.shielded");
});
```
