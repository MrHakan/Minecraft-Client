<div align="center">

# Agalar Hack

**An anarchy utility mod for Minecraft 26.4.1 (Fabric).**

[![Downloads](https://img.shields.io/github/downloads/MrHakan/Minecraft-Client/total?style=for-the-badge&logo=github&color=e94b4b)](https://github.com/MrHakan/Minecraft-Client/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/MrHakan/Minecraft-Client/build.yml?style=for-the-badge&logo=gradle&label=build)](https://github.com/MrHakan/Minecraft-Client/actions/workflows/build.yml)
[![Minecraft](https://img.shields.io/badge/Minecraft-26.4.1-62b132?style=for-the-badge&logo=minecraft&logoColor=white)](https://fabricmc.net/use/)

<img src="docs/showcase/themes.jpg" alt="Minecraft's title screen, turning from left to right into REDACTED, ELDEN RING, FALLOUT and CYBERPUNK 2077">

<sub>One title screen, four themes. Every picture on this page was taken in the game.</sub>

</div>

> [!NOTE]
> The original 1.12.2 Forge client is retained on the [`og` branch](../../tree/og).

AI contributors: read [handover.md](handover.md) for current progress, architecture, remaining work and validation requirements.

## A look at it

### Themes that dress the game as well

Pick one under **Theme**, press **Save**, and Minecraft wears it too: menus, containers, tooltips, font, and a HUD of
its own in place of hearts and hotbar. The same place at the same hour, four times:

![The HUD in the four themes](docs/showcase/themes-hud.jpg)

![The module menu in the four themes](docs/showcase/themes-menu.jpg)

And the world: every block, item and creature is repainted, with a light, sounds and music of its own in every theme. The same
places in ELDEN RING, FALLOUT, CYBERPUNK 2077 and REDACTED, by day, by night and in a ruin:

![The world in the four themes](docs/showcase/themes-world.jpg)

The game as it is on the left, ELDEN RING on the right:

![The world in the ELDEN RING theme](docs/showcase/elden-world.jpg)

### `.goto` finds the way

It climbs, swims, digs, bridges and opens doors. Switch **Pathfinder** on to see the way it takes.

![A player follows a drawn line over the hills, up to the snow](docs/showcase/goto.webp)

With an elytra and rockets in your pack, it flies what is too far to walk.

![Gliding above the clouds towards the evening sun](docs/showcase/flight.jpg)

### AutoGrind plays the early game for you

Type `.grind survival iron` and take your hands off the keyboard. It finds its own wood, food and ore, makes
everything from the first pickaxe to a full set of iron, and builds a house to come back to.

![Wood, stone tools, food, coal, a furnace, and iron from head to foot](docs/showcase/autogrind.jpg)

### It builds from schematics

Type `.build <file>`, look at the hologram, and let it work. It takes its own scaffolding down afterwards.

![A cottage by a lake goes up from its hologram](docs/showcase/builder.webp)

### A menu that gets out of the way

What is on is lit, what is off is a quiet word, and the line at the bottom says what the thing under the mouse is for.

| The modules | The settings of one, beside them | The same as columns |
| --- | --- | --- |
| ![Modules](docs/showcase/menu-modules.jpg) | ![Settings](docs/showcase/menu-settings.jpg) | ![Columns](docs/showcase/menu-columns.jpg) |

## Requirements

| Dependency | Version |
| --- | --- |
| Minecraft | **26.4.1** |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.170.1+26.4.1+ |
| Java | 25 |

## Installation

1. Install Fabric Loader for Minecraft 26.4.1.
2. Put Fabric API and `agalarhack-*.jar` in `.minecraft/mods/`.
3. Launch the Fabric profile. No other mod is needed. The HUD should report **Agalar Hack** and the number in the name of the file.

## Versioning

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

## HUD editor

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

## Profiles and per-server configs

Profiles store complete module state/settings/keybinds, Global Target Policy and HUD layout. One that is bound to a server or a dimension also keeps what you change while you are there. They support save/load/delete, per-server binding, duplicate/rename and clipboard JSON import/export. Partial loads can select module/category settings, HUD, targets or the independent keybind slice; imported maps are sanitized before storage. Rename migrates server and dimension bindings.

## Commands

| Command | Description |
| --- | --- |
| `.help` | Lists commands |
| `.modules [query]` | Lists/searches modules, descriptions and settings |
| `.settings <module>` | Shows typed setting values and constraints |
| `.toggle <module>` | Toggles a module |
| `.bind <module> <key|none>` | Changes a keybind |
| `.set <module> <setting> <value>` | Changes a typed setting |
| `.friend add|remove|list|clear [name]` | Manages friends |
| `.profile save|load|delete|list|bind|unbind [name] [parts]` | Core profile lifecycle; load parts can include module/category names, `hud`, `targets` or `keybinds` |
| `.profile duplicate|rename <source> <target>` | Copies/renames profiles |
| `.profile export|import <name>` | Clipboard profile JSON |
| `.grind <item> [count]` / `.grind plan <item> [count]` | Plans what it would take to obtain an item, counting what you already carry (planning only) |
| `.grind survival [tier]` | Runs live survival milestones: `iron`, `diamond`, or `max` (default), including food, equipment, a starter house, storage annex, Netherite and enchanting |
| `.grind run <item> [count]` | Executes a supported item goal with gathering, tool/station preparation, crafting, cooking or smithing |
| `.grind travel on` / `.grind travel off` | Lets AutoGrind walk, dig and gather by itself, or has it say where to go; survival campaigns switch it on |
| `.grind pause` / `.grind resume` / `.grind stop` / `.grind status` | Waits, goes on, gives up, or says what it is doing |
| `.goto <x> <z>` / `.goto <x> <y> <z>` / `.goto <waypoint>` / `.goto stop` | Walks you there: digging, bridging, climbing, swimming and opening doors on the way |
| `.fly <x> <z>` | The same on an elytra, whatever the distance. `.goto` flies by itself when it is far |
| `.mine <block> [count]` / `.mine stop` | Finds, digs and picks up blocks, e.g. `.mine diamond 8` or `.mine log 32` |
| `.follow <player> [distance]` / `.follow stop` | Walks after somebody and stays close |
| `.patrol <waypoint> <waypoint> ...` / `.patrol stop` | Walks from waypoint to waypoint, and round again |
| `.clear <width> <height> <length>` or two corners / `.tunnel <length> [width] [height]` | Digs out a box ahead of you, or a tunnel |
| `.search <radius> [spacing] [least]` / `.search stop` | Flies a pattern and saves places with many chests as waypoints |
| `.build list` / `.build <file> [x y z] [90|180|270]` | Loads a schematic from the `schematics` folder |
| `.build start` / `stop` / `status` / `materials` | Builds it, or says how far it is and what it takes |
| `.farm [radius]` / `.farm stop` | Works the field around you and fills the chests beside it |
| `.trade [radius]` / `.trade stop` | Calls on every villager around; AutoTrade does the trading |
| `.kit save|get|swap|show|delete <name>` / `.kit list` | Remembers what you carry and stocks up to it again |
| `.waypoint add <name> [x y z]` / `.waypoint list` / `remove` / `show` / `hide` / `beam` / `color` / `clear` | Saves places by name and shows them in the world |
| `.portal [here]` / `.portal <x> <z> [waypoint <name>]` | Works out where the portal on the other side belongs |
| `.look <yaw> <pitch>` / `.look <x> <y> <z>` / `.look cancel` | Turns your view to a heading or a place |
| `.macro add <key> chat|command|toggle <what>` / `remove <key>` / `list` | Puts a chat line, a command or a module on a key. A chat line that begins with `/` is a command of the server |
| `.alias add <name> <command>` / `remove <name>` / `list` | A short name for a longer command |
| `.addons` | Lists the add-ons that are loaded, and any that could not be |
| `.gui [window|columns]` | Opens the menu, or changes what it looks like |
| `.panic` | Stops AutoGrind, building and all travelling where you are, and disables every module |

See [AutoGrind](docs/AUTOGRIND.md) for setup, progression, inventory-pressure recovery and limits. It is made to be left alone: it travels, gathers, defends itself, heals, and comes back for its things after a death. The menu has a screen for it under **AutoGrind**. Start in the Overworld. After diamond it goes through a portal of its own, digs ancient debris, and looks for a bastion with an upgrade template in it; enchantments use vanilla level-30 offers.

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
- It moves the way people do, as measured in [recordings of people playing](docs/HUMAN_PLAY.md): the view turns in
  smooth strokes and rests in between, stairs are walked up, and a tree is felled from the bottom, crouching
  for the lowest log and then looking up from where the trunk was. **Pathfinder → natural** turns that off.
- It sees only what your client has loaded. A long journey is planned in stretches, the next one while
  you are still walking this one.
- It gets along with your other modules. With **Jesus** on it walks on water and with **Step** it walks up blocks; with **Freecam** on you can look around while it works. What would only get in
  the way, such as Scaffold, SafeWalk or Nuker, waits until it is done and then carries on. **Pathfinder → othersWait** turns that off.
- Switch the **Pathfinder** module on to see the way drawn. Its settings count either way.

It cannot use boats, minecarts, trapdoors or pistons, and it does not fight.

### Flying

With an elytra and rockets in your pack, a journey of more than `flyFrom` blocks is flown. The flight is
worked out beforehand with the game's own flying physics and again every tick on the way, so it turns
before a mountain rather than at it. It needs open sky within a few steps to take off, carries on to a
fresh elytra when the worn one is nearly done, and walks the last blocks. Without enough rockets or
durability it says so and walks.

### Building

Put a file into the `schematics` folder beside `saves`, stand where its lowest corner is to be, and type
`.build <name>`. Switch **Schematic** on to see it before you start. Its settings say whether to dig out what
is in the way, look into chests, and dig for materials. It cannot craft: planks for stairs, or glass, have to
be in your pack or in a chest nearby. Water, lava and blocks without an item are left out and named.

## Modules

The table shows the ones most people start with. [docs/MODULES.md](docs/MODULES.md) lists every module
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
| `config/agalarhack-kits.json` | Kits saved with `.kit` |
| `config/agalarhack-profiles/*.json` | Named complete snapshots |
| `config/agalarhack-server-profiles.json` | Server → profile bindings |

## Addons

This client can be extended by other Fabric mods: declare an `agalarhack` entrypoint and you can add
modules, commands and HUD widgets, listen to what happens in the game, and show notices. The published
surface, the rules the loader enforces and a complete minimal example are in
[Writing an addon](docs/ADDONS.md). The API is version 2.

## Inside

The services modules are built on, and what they do not cover, are described in
[Foundation services](docs/FOUNDATION_SERVICES.md). What the game tests do and how to run them is in
[Client game tests](docs/CLIENT_GAME_TESTS.md).

## Building

```sh
./gradlew build
```

The jar is written to `build/libs/agalarhack-<version>.jar`.

To cut a release, raise `mod_version` in `gradle.properties` (for example `2.1.00` → `2.1.01`), add
a `## [2.1.01] - <date>` section to [CHANGELOG.md](CHANGELOG.md) and merge to `main`. CI then
publishes release `v2.1.01` with that section as its notes. It publishes each version once: a push
that leaves `mod_version` alone publishes nothing, and a pull request whose version has no
changelog section fails. Do not push `v*` tags by hand; CI creates them.

`main` targets Minecraft 26.4.1 Fabric; `og` keeps the historical 1.12.2 Forge client.

_Use responsibly. Client-side mods can violate server rules and may result in bans where prohibited._
