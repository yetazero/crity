# Crity configuration

## Where settings live

- **Your look** is saved on your player, together with the rest of your player data. It follows you to every world of
  the server. Until you save anything you use the server defaults, so a new default reaches you automatically.
- **Server defaults and shared looks** are in the plugin config `mods/yetazero_Crity/Crity.json` (`Defaults` and
  `Shared`). An admin sets the defaults in game with `/crity defaults` or the Server section of the panel; editing the
  file by hand also works while the server is stopped. Values out of range are brought back into range when the file is read.
- **A new server** starts with the ready-made *Yeta* style as its defaults; *Defaults* while editing the server look goes
  back to it.
- **Shared looks are limited**: how many the whole server holds (default 50, up to 1000), how many one player may share
  (default 3; 0 leaves sharing to admins) and the seconds a player waits between two shares (default 30). Admins set
  them on the Styles tab under the shared looks, or as `MostShared`, `MostPerPlayer` and `ShareWaitSeconds` in the file.
  A lower limit only stops new shares; looks already shared stay. Admins are not limited, can remove any shared look
  with `/crity unshare <name>`, and can switch sharing off for everyone on the Server page.
- **Featured looks**: an admin marks a shared look with *Featured* on the Styles tab; featured looks are listed first
  and marked as featured. Pressing it again takes the mark off.
- **Crity 3** kept settings in `crity_players.json`. Crity 4 reads a player's old entry the first time that player joins
  and stores it on the player; the old file is never changed.

## Settings panel

`/crity` opens the panel. Sections are on the left, settings in the middle, a preview on the right. A setting appears
only where it means something (glow thickness only for the glow, segments only for the segmented bar, and so on). Changes
stay in the panel until **Save changes**; **Reload saved** drops them, **Defaults** fills in the server defaults.

The preview's training dummy takes three hits in a row: a plain one, a strong one and a critical one. It shows your
damage numbers and your health bar. The glow is not drawn there: it is a model effect the game animates on the
creature itself, so hit something to see it. The aim preview shows the tapes at their real size (smaller only when they
would not fit), your reticle and, with the shot arc on, the arc landing on the dummy.

## Damage numbers

- **Damage numbers:** Crity, the game's own, or hidden.
- **Animation:** Burst, Small burst, Rise or Huge.
- **Color** and **Text** are used when no color rule matches. Text understands `{amount}` and `{cause}`.
- **Random spread** throws numbers in random directions between *Spread from* and *Spread to* (degrees) instead of the
  direction of the hit.
- **Merge hits** adds quick hits on one target into a growing total (12, 47, 103) instead of a pile of small numbers.
  *Total only* shows just the total; *Hits and total* shows every hit and the total next to them. Hits closer together
  than *Merge window* go into the same total, and the total is sent at most once per window. The total takes the color
  rule of its strongest hit, or a fixed *Total color*; it has its own *Total text* (`{amount}`) and *Total position*: 0 is above the target, negative to the left, positive
  to the right. The game shows floating numbers of one entity with a single animation, so the total can move sideways
  but not up or down.

## Color rules

Rules are checked from the top; the first rule that matches decides the color and the text. A rule matches when the hit
is at least *From damage ratio* strong, its amount is between
*From damage* and *Up to damage* (empty means no limit), and, if set, the damage cause and the start of the weapon ID
match, and, if set, the hit is of the chosen *Hit kind*: a killing blow, a hit on a player, a projectile, or a kind
another mod adds. The four default rules are critical, high, medium and low. *Critical hit label* shows or hides the text of the
rule named `critical`.

The damage ratio says how strong a hit is among the hits of the same attack. The hits of the held weapon are read from
the weapon itself and split into groups: the auto-attack combo, the charged attacks, each signature ability and
projectile hits. A backstab counts with the attack it comes from. Within its group, the weakest hit is 0, the strongest
1 and the hits between are spaced evenly; a hit with a random spread also moves within its own place. Mithril daggers:
auto-attacks 12, 15, 25 get 0, 0.5, 1; the dash 61 from the front gets 0 and 92 from behind 1. A group with one fixed
hit gives 0.5. Armor and resistances of the target do not change the ratio.

The game rounds damage to whole numbers before it is dealt, so Crity shows every number whole: damage, heals and health.

## Health bar

Shows the health of what you hit last for *Visible for* milliseconds. **Place on screen** opens the bar at its real size
with arrows and offsets; offsets count from the chosen screen edge. The *Damage trail* is a second bar that follows the
health down after *Trail delay*.

*Target name* shows the name of the creature or player above the bar. *Effects on the target* shows icons below it for
what is on the target: burning, poison, bleeding, stun, root, freeze, slow, vulnerable, immune, regeneration, stamina,
mana, and a generic buff or debuff icon for other effects the game shows an icon for. *Seconds left* puts the remaining
time under each icon, and each kind of effect can be hidden on its own. The game's internal effects (hit reactions,
dodges) stay hidden.

## Target highlight

- **Glow on your target:** your last target glows in your color for *Highlight time*, the way the game makes a charged
  bow glow. Only you see it. The glow stays on through the creature's own effects (the red flash of each hit, a burn).
- **Bounding boxes:** a box around your last target for *Highlight time*, or around every entity near you (within *Box
  distance*, at most *Most boxes*). *Filled boxes* fills them with the color as well. The boxes show the game's broad
  bounds, not a promise that an attack will land.

## Reticle

*Replace the game's reticle* turns Crity's reticle on. *Design in game* picks the melee design, the ranged design, or
chooses by weapon (bows and guns use the ranged design). Each design can be switched off on its own, which brings back
the game's reticle for that kind of weapon.

*When aiming at a target* changes the reticle while it points at anything with health within reach: creatures, players
or things from other mods, as long as no block is in the way. *Light up in a color* keeps the design and paints it in
*Target color*; *Own design* switches to a separate design, edited with the **On target** button. With *Reach from the
weapon* a melee weapon lights the reticle exactly when the first swing of its primary attack would hit the target:
Crity runs the weapon's own hit area the way the game does when you swing. Otherwise, and for weapons without one, a
straight line of *Melee reach* is used. *Ranged reach* is used for bows and other ranged weapons.
Only solid blocks count as being in the way.

## Aim

For bows and other ranged weapons Crity shows two angle tapes beside the reticle, with no background so they keep the
screen clear: a vertical one for the elevation (left or right of the reticle) and a horizontal compass (above or below
it) marked with the directions. Each can be switched on its own, and their length and distance from the reticle are yours.
Crity reads every weapon from its own attack, the way the game does, so modded weapons built from the game's
interactions work as well. A weapon's special attack that spends built-up signature charges is left out, since the
plain attack is what fires until the charges are full; `/crity weapons` (admins) lists in the server log how each weapon is read.

Crity flies the projectile the weapon would fire with the game's own physics (the same spawn offset and angle, gravity,
air drag, and in the world the game's own collisions with blocks, water and creatures, bounces and rolling) at the
charge you hold now, or at full charge before you draw. For the target closest to the way you
face (only the direction counts, so it stays picked while you raise the bow high), each tape fills the zones of angles
that land the shot on it in the *Zone color*: on the vertical tape the flat and the lobbed shot (aimed at the middle of
the target, or at the part of it the shot can reach), on the compass the headings that land it at the elevation you aim
at now. A path that meets a solid block first does not count. Each tape is a ruler drawn in white on a dark rim, so it
stays sharp over snow and night alike; a zone has solid edges, and the bold marker on each tape is where you aim now:
while there is a zone, the scale holds still and the marker moves as you aim; inside the zones on both tapes, the
shot lands. With no target the marker stays in the middle and the scale moves under it. The shot as it would fly now is also tested
against every creature and player in front of you, and the Crity reticle lights up whenever it would land on one.

*Shot arc* is a separate option, on its own or with the tapes: it draws in the world, for you only, a thin see-through
line of the shot at the current charge from the weapon to where it lands (in the zone color when it lands on a creature
or player), with a small mark there and, for bombs and other projectiles that hit an area, a sphere showing how far
it reaches, read from the projectile itself (a creature counts when it stands inside it, and for an explosion, when
no wall is in between). `/crity aim` (admins) writes to the server log what the aim sees for
you, zones included.

## Server rules

Admins (`crity.admin`; server operators have it) decide, for each part of Crity, who sets it:

- **Players**: every player sets it in their own look (the default).
- **Server**: every player sees it as the server look (the defaults) has it, whatever they saved, shared or typed. The
  rule is applied each time Crity reads a player's look, so no command or panel event gets around it; the panel shows
  the part as one row, "set by the server".
- **Off**: it behaves as if every player had turned it off; damage numbers and the health bar fall back to the game's
  own. A tab whose main part is off shows a lock and a note instead of its settings.

The rules are kept in `Crity.json` (`DisabledFeatures` and `LockedFeatures`, comma-separated lists). In game they are
set on the **Server** page of the panel, behind a button above "Your look" that only admins see: a list of every part
under its section, each with *Players*, *Server* and *Off*; the row of a section, or of all of Crity, sets every part
under it, and shows a choice only when they all agree. The same page edits the **server look**: the panel then shows
and saves the server look instead of your own, free of the rules, and DEFAULTS loads Crity's own look. The page asks the
permissions again on every event, so a player who sends the admin events by hand changes nothing.

By command: `/crity features` lists the rules, `/crity feature <name> <players|server|off>` sets one, where the name is
a part, a section as `section.<name>`, or `all`. Parts that are only looks (where the bar sits, the aim zone color and
range) cannot be switched off, and parts without settings (styles, sharing) cannot be set by the server.

| Section | Parts |
|---|---|
| `damage` | `damagenumbers`, `explain`, `criticallabel`, `damagespread`, `mergehits`, `colorrules` |
| `heal` | `healnumbers` |
| `health` | `healthbar`, `barplacement`, `bartext`, `damagetrail`, `barheal`, `targetname`, `targeteffects`, `effecttimers` |
| `highlight` | `highlight`, `glow`, `boxes`, `nearbyboxes`, `ownbox` |
| `reticle` | `reticle`, `rangedreticle`, `targetreticle` |
| `aim` | `aim` (the angle tapes), `aimvertical`, `aimhorizontal`, `shotarc`, `aimzone` |
| `zoom` | `zoom` |
| `addons` | one part per mod that adds its own settings (its id) |
| `styles` | `presets`, `sharing` |

Rules for an addon are kept even while that mod is not installed, so removing and adding it back keeps them.

## Limits on players' numbers

Admins can keep any number setting of every player between two values, for example a health bar no longer than 400:
`/crity limit set Health.Length 100 400`. The panel's slider then only goes that far, and a saved, shared or typed value
outside is brought into range each time Crity reads the look. `/crity limit` lists the limits, `/crity limit clear <path>`
removes one, `/crity limit paths` lists every number setting by its path (`Health.Thickness`, `Reticle.Melee.Size`,
`Highlight.BoxRange`, ...). In `Crity.json` they are `NumberLimits`: `{"Health.Length": {"Min": 100, "Max": 400}}`.

## Tuning

The `Tuning` section of `Crity.json` holds the numbers Crity itself works with. They are read when the server starts;
values out of range are brought back into range.

| Key | Default | Range | What it does |
|---|---|---|---|
| `HealGatherMs` | 500 | 50–5000 | Heals within this time add up into one "+N" |
| `AimSolveMs` | 66 | 16–1000 | How often the aim panel works out the shot again |
| `ArcRedrawSeconds` | 2 | 0.5–3.5 | How often the shot arc is drawn again while nothing changes |
| `PanelEventsAtOnce` | 60 | 10–600 | Settings page events a player may send in a burst |
| `PanelEventsPerSecond` | 30 | 5–300 | Settings page events a player may send each second |
| `ReasonColor` | `#a8b2bd` | color | Color of the text that says why a hit did no damage |
| `GlowPostColor` | 0.3 | 0–1 | How strongly the glow tints the target |
| `GlowThicknessScale` | 2.5 | 0.1–10 | Glow thickness for each step of the player's *Glow thickness* |
| `WallSlack` | 1 | 0–4 | Blocks a target may be behind a wall edge and still count as aimed at |
| `MostEffects` | 8 | 1–16 | Effect icons shown under the health bar at most |

## Status and safety

`/crity status` (admins) tells whether every part of Crity works: each module with its error count and the last error,
game assets Crity needs that are missing, whether the game's own damage numbers came back, and how much Crity keeps in
memory. `/crity status clear` resets the error counts. The Server page shows the same summary.

A part that fails is counted and logged (the first time, then every 1000th) and the rest of Crity keeps working. A player
can send the settings page at most about 30 events a second (`Tuning`), and texts longer than 256 characters are refused. Nearby
bounding boxes are capped at 64 boxes within 64 blocks.

## Compatibility

Crity takes the place of the game's damage-number system (`DamageSystems.EntityUIEvents`) and gives it back when the
plugin stops. If another mod already removed that system, Crity leaves it alone; `/crity status` says when the game's
numbers came back. Another mod that replaces the same system will conflict with Crity.
