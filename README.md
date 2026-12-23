# Crity

Customizable damage numbers, a target health bar, target highlights and custom reticles for Hytale.
Every player picks their own look in a settings panel, in any of the game's eight languages.

[Download](https://github.com/yetazero/crity/releases/latest) · [Configuration guide](CONFIGURATION.md) · [Report an issue](https://github.com/yetazero/crity/issues)

## Features

- **Damage numbers:** colors, text, four animations, a random spread and merging quick hits into a growing total. Or keep the game's numbers, or hide them.
- **Color rules:** recolor and relabel hits by strength, amount, damage cause or weapon. The first matching rule wins.
- **Target health bar:** five styles, nine screen anchors, exact placement on screen, colors, text, a damage trail, the target's name and its effects with timers.
- **Target highlight:** a glow on your last target in your color, or bounding boxes around everything near you.
- **Reticles:** separate melee and ranged designs, 16 shapes, a center mark, outlines, rotation and proportions; lights up or changes when aimed at a target.
- **Aim panel:** for bows and other ranged weapons, the distance, charge, the angle that hits and which way to turn, from the game's own projectile physics; works for lobbed shots too, and a dotted arc of the shot in the world with the explosion reach of bombs.
- **Server rules:** for each of some thirty parts, admins choose who decides it: the players, the server look, or nobody as it is off, on a Server page only they see or by command; the same page edits the server look.
- **Zoom:** crouch and turn the mouse wheel to zoom in smoothly, like a spyglass; turn it back to zoom out. Or bind *Crity zoom* to a key in the game's controls, or switch on the double crouch. The wheel can also zoom without crouching.
- **Why no damage:** a hit that does nothing says why above the target: creative, invulnerable, PvP off or blocked.
- **Heal numbers:** "+N" above every player and creature that heals.
- **Settings panel:** in the style of the game's own menus, with an animated target that shows your numbers, bar and glow.
- **Styles:** ready-made styles in one click (Yeta is the default on a new server), looks shared on the server, and sharing your own. Admins pin featured looks to the top and limit how many looks are shared.

## Installation

Crity 4 supports **Hytale 0.9.0-pre.2** and the **0.8.3** release.

1. Download the Crity JAR from [Releases](https://github.com/yetazero/crity/releases/latest).
2. Stop your world or server and put the JAR in its `Mods` folder, replacing any older Crity JAR.
3. Start the world and enter `/crity`.

Coming from Crity 3? Your old settings are picked up the first time you join; nothing needs to be done.

## Commands

| Command | Action |
| --- | --- |
| `/crity` | Open the settings panel |
| `/crity damage crity\|game\|hidden` | Crity's damage numbers, the game's, or none |
| `/crity health crity\|game\|hidden` | Crity's health bar, the game's, or none |
| `/crity highlight glow\|bounds\|off` | Glow on your target, bounding boxes, or no highlight |
| `/crity reticle on\|off` | Crity's reticle or the game's |
| `/crity share <name>` | Share your look under a name |
| `/crity use <name>` | Use a shared look |
| `/crity shared` | List shared looks |
| `/crity unshare <name>` | Remove a look you shared (admins: any) |
| `/crity features` | List who decides each part of Crity (admins) |
| `/crity feature <name> <players\|server\|off>` | Choose who decides a part, a section (`section.<name>`) or `all` (admins) |
| `/crity status` | Check that every part of Crity works; `clear` resets the error counts (admins) |
| `/crity weapons` | Log how Crity reads every weapon (admins) |
| `/crity aim` | Log what the aim panel sees for you right now (admins) |
| `/crity reset` | Go back to the server defaults |
| `/crity defaults` | Make your look the server default (permission `crity.admin`) |

## Support

[Report an issue](https://github.com/yetazero/crity/issues) with your Crity and Hytale versions, the steps that lead to the
problem and a screenshot or the relevant part of the server log.

## Development

See [Building Crity](BUILDING.md). Other mods can add reticle shapes, bar styles, animations, effect icons, styles, hit
kinds and placeholders, put their own settings into the panel, and change every text, bar and reticle through the
[Crity API](API.md).
