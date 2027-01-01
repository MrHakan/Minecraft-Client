# Guide

What the short [README](../README.md) leaves out. The other pages: [all commands](COMMANDS.md), [AutoGrind](AUTOGRIND.md),
[every module with its settings](MODULES.md), [writing an add-on](ADDONS.md).

- [What it needs](#what-it-needs) · [The menu](#the-menu) · [HUD editor](#hud-editor) · [Themes](#themes) · [Profiles](#profiles-and-per-server-configs)
- [Getting around](#getting-around) · [Flying](#flying) · [Building](#building)
- [Modules to start with](#modules-to-start-with) · [Files](#configuration) · [Version numbers](#version-numbers)

## What it needs

| Needs | Version |
| --- | --- |
| Minecraft | **26.4.1** |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.170.1+26.4.1 or newer |
| Java | 25, which the Minecraft launcher brings along |

No other mod is needed. The `mods` folder is in `%appdata%\.minecraft` on Windows, `~/Library/Application Support/minecraft` on a Mac and
`~/.minecraft` on Linux. In the game, the HUD shows **Agalar Hack** and the number in the name of the file.

## The menu

Press **Right Shift** or use `.gui` / `.clickgui`. The tabs along the top lead everywhere and are always in the same
place: **Modules**, **AutoGrind**, **Targets**, **HUD**, **Profiles** and **Theme**.

| To | Do this |
| --- | --- |
| Switch a module | Click it, or type part of its name and press Enter |
| Change its settings | Right-click it, or click the arrow at its end. Esc leads back |
| Give it a key | Middle-click it and press the key, or click the key in its settings. Backspace removes it, Esc leaves it |
| See what is on | **On**, on the left; **Favorites** and **With a key** are there too |
| Put a setting back | Click the arrow beside it, which is there once it has been changed |
| Have a column for every category | The icon beside the search, or `.gui columns`. Drag a column by its name; right-click the name to fold it up |

Typing searches names, descriptions and settings, wherever you are. The foot of the window explains whatever the mouse
or the keyboard is on. A theme is seven colours, and everything on screen is derived from them.

The HUD lists the modules that are on, but not those that can be seen anyway, such as Radar; **Widgets** in the settings of
ModuleList brings them back.

## HUD editor

![The HUD editor, with a frame around each part of the HUD](showcase/hud-editor.jpg)

Open **HUD** from the menu. Branding, Module List, Info, Target HUD, Radar, Keystrokes and the rest are
dragged independently, and the tool panel itself can be moved out of the way.

The editor provides:

- a visible 10 px placement grid;
- grid snapping plus sibling edge/center alignment snapping;
- direct drag-and-drop with one config write on release;
- nearest-corner anchoring after drop;
- live overlap detection with red conflict outlines;
- visibility, manual anchor and reset controls.

HUD layout is persisted in `config/agalarhack-hud.json`.

## Themes

Pick one under **Theme** and press **Save**. The themes named after games dress Minecraft as well: menus, containers, tooltips,
font, and a HUD of their own in place of hearts and hotbar. The same place at the same hour, four times:

![The HUD in the four themes](showcase/themes-hud.jpg)

![The module menu in the four themes](showcase/themes-menu.jpg)

**REDACTED** is more than colours: torn tape, paper and ink in the style of the game of that name, for the
client and, once the theme is saved, for Minecraft itself. Its menus, containers and font change, and hearts
and hotbar make way for numbers on strips of tape. **ELDEN RING** does the same in dark glass and old gold: bars
beside an emblem in the corner, a compass along the top, and a land under a tree of light behind the menus.
**FALLOUT** puts everything on the green tube of a terminal, with health and food in cells and a heartbeat that
quickens when health is low. **CYBERPUNK 2077** is red lines and cyan on maroon and navy, with cut corners and a city at night.
**Minecraft too** under **Theme** leaves the game as it is.

All four go further than the interface, and **World**, **Light** and **Sounds** switch each part of that off. The pictures are worked out from your own copy of the
game while it loads, which takes a few seconds longer. The light is a screen effect and runs with Sodium and Iris installed as well;
on a weak graphics card switch it off first.

The game as it is on the left, ELDEN RING on the right:

![The world in the ELDEN RING theme](showcase/elden-world.jpg)

## Profiles and per-server configs

Profiles store complete module state/settings/keybinds, Global Target Policy and HUD layout. One that is bound to a server or a dimension also keeps what you change while you are there. They support save/load/delete, per-server binding, duplicate/rename and clipboard JSON import/export. Partial loads can select module/category settings, HUD, targets or the independent keybind slice; imported maps are sanitized before storage. Rename migrates server and dimension bindings.

## Getting around

`.goto`, `.mine` and AutoGrind share one pathfinder, written for this client. It plans in ticks: every
move is priced by how long it takes with the tools and blocks you carry, so it digs through a wall when
that is quicker and walks round it when it is not. It looks at the world again before each move, and
plans anew when something has changed.

- It moves with your movement keys and turns your view to what it digs or places. Nothing is ever said
  in chat, so your coordinates stay with you.
- It never digs next to lava or water that would come in, never breaks chests and the like, and leaves
  anything that looks built alone unless **Pathfinder → breakBuildings** is on.
- It thinks every step through before it makes it, with the game's own rules of movement, and does not make one
  that ends in damage. It knows what a fall will cost, keeps away from everything that burns, pricks or
  explodes, builds itself ledges down a wall that is too high to jump from, gets out of the way of arrows and creepers, and looks for water when it is on fire. What it cannot
  see coming, such as another player or a server that moves you, can still hurt.
- It moves the way people do, as measured in [recordings of people playing](HUMAN_PLAY.md): the view turns in
  smooth strokes and rests in between, stairs are walked up, and a tree is felled from the bottom, crouching
  for the lowest log and then looking up from where the trunk was. **Pathfinder → natural** turns that off.
- It sees only what your client has loaded. A long journey is planned in stretches, the next one while
  you are still walking this one.
- It gets along with your other modules. With **Jesus** on it walks on water and with **Step** it walks up blocks; with **Freecam** on you can look around while it works. What would only get in
  the way, such as Scaffold, SafeWalk or Nuker, waits until it is done and then carries on. **Pathfinder → othersWait** turns that off.
- Switch the **Pathfinder** module on to see the way drawn. Its settings count either way.

It cannot use boats, minecarts, trapdoors or pistons, and it does not fight.

### Flying

![A player glides above the clouds towards the evening sun](showcase/flight.jpg)

With an elytra and rockets in your pack, a journey of more than `flyFrom` blocks is flown. The flight is
worked out beforehand with the game's own flying physics and again every tick on the way, so it turns
before a mountain rather than at it. It needs open sky within a few steps to take off, carries on to a
fresh elytra when the worn one is nearly done, and walks the last blocks. Without enough rockets or
durability it says so and walks.

## Building

Put a file into the `schematics` folder beside `saves`, stand where its lowest corner is to be, and type
`.build <name>`. Switch **Schematic** on to see it before you start. Its settings say whether to dig out what
is in the way, look into chests, and dig for materials. It cannot craft: planks for stairs, or glass, have to
be in your pack or in a chest nearby. Water, lava and blocks without an item are left out and named.

## Modules to start with

[The module reference](MODULES.md) lists every module
with all of its settings, generated from the code.

| Category | Module | Highlights |
| --- | --- | --- |
| Combat | **Aura** | Shared target policy, FOV/range/wall range, priority and vanilla/custom cooldown |
| Combat | **TriggerBot** | Crosshair-only attacks with friend/entity filters |
| Combat | **CrystalAura**, **AnchorAura**, **BedAura** | Explosions placed where they hurt the target most and you least |
| Combat | **Surround**, **AutoTrap**, **HoleFiller** | Obsidian around you, around a target, and into the holes it could hide in |
| Misc | **AutoEat** | Hunger-aware food choice with safe slot/use ownership |
| Misc | **AutoReconnect** | Bounded reconnect attempts from the vanilla disconnect screen |
| Movement | **Speed** | Ground speed multiplier with cap and movement conditions |
| Movement | **Flight** | Creative-style flight with exact ability restoration |
| Movement | **Jesus** | Surface-aware water correction and configurable lava lift |
| Movement | **Sprint** | Vanilla-eligibility-aware automatic sprint |
| Movement | **Step** | Configurable step height with exact restoration |
| Movement | **NoFall** | One grounded-status packet near landing; servers may still apply damage |
| Render | **Fullbright** | Client night vision with prior-effect preservation |
| Render | **Coordinates** | XYZ and facing HUD info |
| Render | **Durability** | Item durability HUD info |
| Render | **ESP** | Boxes/tracers/labels, friend color, scoreboard team color and distance fade |
| Render | **StorageESP** | Bounded loaded-chunk highlighting for chests, barrels, shulkers and utility storage |
| Render | **BlockESP** | Incremental budgeted scanning for ores, spawners, portals and beacons |
| Render | **Trajectories** | Vanilla-aware bow charge, charged crossbow, trident threshold, source motion and impact collision |
| Render | **TargetHUD** | Health bar, equipment and known effect icons |
| Render | **Freecam** | Detached camera with acceleration, deceleration, smoothing and body marker |
| World | **AutoTool** | Correct-tool selection with durability protection |
| World | **Scaffold** | Builds a floor under you as you walk |
| World | **AutoFarm** | Harvests what is ripe around you and plants it again |
| World | **Schematic** | Shows what is missing of a loaded build, and sets how it is built |
| World | **NewChunks** | Tells ground nobody has been to from ground somebody has |
| World | **Nuker** | Mines the blocks around you, nearest first, leaving storage alone |
| Movement | **Pathfinder** | Draws the way `.goto`, `.mine` and AutoGrind take, and sets what they may do |
| Player | **ChestStealer** | Takes everything out of the chest you open |
| Player | **AutoTrade** | Sells and buys what is on your lists when a villager is open |
| Player | **AutoGapple** | Golden apples when health runs low, from the hotbar or offhand |
| Player | **AutoLog** | Leaves the server when you are about to die |
| Render | **Xray** | Ores and what you choose, and nothing else |
| Render | **Radar** | A small map of the players and mobs around you |
| Render | **LogoutSpots** | Marks where players logged out near you |

### ESP behavior

Friend coloring takes priority over scoreboard-team coloring. Distance fading begins at the configured `fadeStart` and approaches `minimumAlpha` near the maximum ESP range. StorageESP scans only loaded chunks and caps results. BlockESP spreads its search budget across client ticks instead of scanning the entire volume during world rendering.

### Trajectory behavior

`physics=Vanilla` uses Minecraft-aware family behavior: the vanilla bow draw-power curve, a charged-projectile requirement for crossbows, the trident minimum use threshold, family launch speeds/gravity/drag and the same source-motion addition used by `shootFromRotation`. `physics=Custom` preserves manual gravity/drag tuning from earlier versions. Collision and landing markers remain available.

### TargetHUD effect note

Minecraft multiplayer does not always synchronize complete active-effect state for remote living entities. TargetHUD displays only effects actually known by the client and never invents missing effect data.

## Configuration

| Path | Purpose |
| --- | --- |
| `config/agalarhack.json` | Module state, keybinds and settings |
| `config/agalarhack-friends.json` | Friend list |
| `config/agalarhack-hud.json` | HUD layout |
| `config/agalarhack-menu.json` | Whether the menu is a window or columns, and where the columns are |
| `config/agalarhack-target-policy.json` | Shared target filter |
| `config/agalarhack-theme.json` | The theme and its colours |
| `config/agalarhack-waypoints.json` | Waypoints |
| `config/agalarhack-macros.json`, `config/agalarhack-aliases.json` | Macros and aliases |
| `config/agalarhack-kits.json` | Kits saved with `.kit` |
| `config/agalarhack-profiles/*.json` | Named complete snapshots |
| `config/agalarhack-server-profiles.json` | Server → profile bindings |
| `config/agalarhack-dimension-profiles.json` | Dimension → profile bindings |

## Version numbers

Releases are numbered **2.x.yy**:

| Part | Meaning |
| --- | --- |
| `2` | Fixed prefix for this Fabric client line |
| `x` | Major version, raised for a major update; `yy` returns to `00` |
| `yy` | Two-digit minor update, `00` to `99`, raised for each regular release |

Examples: `2.0.00` → `2.0.01` → … → `2.0.12` → `2.1.00`. The Minecraft version the client targets
(26.4.1) is independent of this number; 2.0.13 is the last release for 26.2. Releases up to 26.2.7 used the earlier Minecraft-derived
numbering; 2.0.00 is the first release under this scheme. The build fails if `mod_version` in
`gradle.properties` does not follow it.
