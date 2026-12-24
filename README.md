<div align="center">

# Agalar Hack

**An anarchy utility mod for Minecraft 26.4.1 (Fabric).**

[![Downloads](https://img.shields.io/github/downloads/MrHakan/Minecraft-Client/total?style=for-the-badge&logo=github&color=e94b4b)](https://github.com/MrHakan/Minecraft-Client/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/MrHakan/Minecraft-Client/build.yml?style=for-the-badge&logo=gradle&label=build)](https://github.com/MrHakan/Minecraft-Client/actions/workflows/build.yml)
[![Minecraft](https://img.shields.io/badge/Minecraft-26.4.1-62b132?style=for-the-badge&logo=minecraft&logoColor=white)](https://fabricmc.net/use/)

</div>

> [!NOTE]
> The original 1.12.2 Forge client is retained on the [`og` branch](../../tree/og).

AI contributors: read [handover.md](handover.md) for current progress, architecture, remaining work and validation requirements.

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
3. Launch the Fabric profile. No other mod is needed. The HUD should report **Agalar Hack 2.2.00**.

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

Press **Right Shift** or use `.gui` / `.clickgui`. Pick the menu you like under **Layout**, or with
`.gui window`, `.gui panels` or `.gui split`:

| Layout | What it is |
| --- | --- |
| **Window** | One window: categories on a rail, module cards beside it |
| **Panels** | A panel per category that you drag where you want it and fold away |
| **Split** | A list of modules with the chosen one's settings next to it |

Left-click a module to switch it on, right-click for its settings. To bind a key, click the key in the
module's settings and press the new one: Escape cancels, Delete unbinds. Typing in any layout searches
names, descriptions and settings. Themes, HUD, profiles and the target policy are reached from the
menu too; a theme is seven colours, and everything on screen is derived from them.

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

Profiles store complete module state/settings/keybinds, Global Target Policy and HUD layout. They support save/load/delete, per-server binding, duplicate/rename and clipboard JSON import/export. Partial loads can select module/category settings, HUD, targets or the independent keybind slice; imported maps are sanitized before storage. Rename migrates server and dimension bindings.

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
| `.mine <block> [count]` / `.mine stop` | Finds, digs and picks up blocks, e.g. `.mine diamond 8` or `.mine log 32` |
| `.gui [window|panels|split]` | Opens the menu, or changes its layout |
| `.panic` | Stops AutoGrind, `.goto` and `.mine` where you are, and disables every module |

See [AutoGrind](docs/AUTOGRIND.md) for setup, progression, inventory-pressure recovery and limits. It is made to be left alone: it travels, gathers, defends itself, heals, and comes back for its things after a death. The menu has a screen for it under **AutoGrind**. Start in the Overworld; the first Netherite Upgrade template requires player looting, and enchantments use vanilla level-30 offers.

## Getting around

`.goto`, `.mine` and AutoGrind share one pathfinder, written for this client. It plans in ticks: every
move is priced by how long it takes with the tools and blocks you carry, so it digs through a wall when
that is quicker and walks round it when it is not. It looks at the world again before each move, and
plans anew when something has changed.

- It moves with your movement keys and turns your view to what it digs or places. Nothing is ever said
  in chat, so your coordinates stay with you.
- It never digs next to lava or water that would come in, never breaks chests and the like, and leaves
  anything that looks built alone unless **Pathfinder → breakBuildings** is on.
- It sees only what your client has loaded. A long journey is planned in stretches, the next one while
  you are still walking this one.
- Switch the **Pathfinder** module on to see the way drawn. Its settings count either way.

It cannot use boats, elytra, minecarts, trapdoors or pistons, and it does not fight; AutoGrind pauses
when you are hurt.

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
| World | **AutoFarm** | Harvests ripe crops around you and plants them again |
| World | **Nuker** | Mines the blocks around you, nearest first, leaving storage alone |
| Movement | **Pathfinder** | Draws the way `.goto`, `.mine` and AutoGrind take, and sets what they may do |
| Player | **ChestStealer** | Takes everything out of the chest you open |
| Player | **AutoGapple** | Golden apples when health runs low, from the hotbar or offhand |
| Player | **AutoLog** | Leaves the server when you are about to die |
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
| `config/agalarhack-menu.json` | Menu layout and where its panels are |
| `config/agalarhack-target-policy.json` | Shared target filter |
| `config/agalarhack-profiles/*.json` | Named complete snapshots |
| `config/agalarhack-server-profiles.json` | Server → profile bindings |

## Addons

This client can be extended by other Fabric mods: declare an `agalarhack` entrypoint and you get a
module and a command registered alongside the built-in ones. The published surface, the rules the
loader enforces and a complete minimal example are in [Writing an addon](docs/ADDONS.md). The API is
version 1 and still marked provisional.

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
