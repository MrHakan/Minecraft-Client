# Commands

Type them into the chat. They begin with a dot and are never sent to the server. `.help` lists them in the game.

Words in `<>` have to be there, words in `[]` may be left out, and `a|b` means one of the two.

## Going places

| Command | Description |
| --- | --- |
| `.goto <x> <z>` / `.goto <x> <y> <z>` / `.goto <waypoint>` / `.goto stop` | Walks you there: digging, bridging, climbing, swimming and opening doors on the way. Flies when it is far and you have an elytra and rockets |
| `.fly <x> <z>` / `.fly <x> <y> <z>` / `.fly <waypoint>` / `.fly stop` | The same on an elytra, whatever the distance |
| `.follow <player> [distance]` / `.follow stop` | Walks after somebody and stays close |
| `.patrol <waypoint> <waypoint> ...` / `.patrol stop` | Walks from waypoint to waypoint, and round again |
| `.waypoint add <name> [x y z]` / `remove <name>` / `list` / `clear` | Saves places by name and shows them in the world |
| `.waypoint show <name>` / `hide <name>` / `beam <name>` / `color <name> <rrggbb>` | What one of them looks like |
| `.portal [here]` / `.portal <x> <z> [waypoint <name>]` | Works out where the portal on the other side belongs |
| `.search <radius> [spacing] [least]` / `.search status` / `.search stop` | Flies a pattern and saves places with many chests as waypoints |

## Getting and building things

| Command | Description |
| --- | --- |
| `.grind survival [iron\|diamond\|max]` | Plays the early game for you, up to the tier you name (`max` without one): tools, food, armour, a house, storage, Netherite and enchanting |
| `.grind run <item> [count]` | Gets one thing, with everything it takes: gathering, tools, crafting, smelting, smithing |
| `.grind <item> [count]` / `.grind plan <item> [count]` | Only says what it would take, counting what you carry |
| `.grind pause` / `resume` / `stop` / `status` | Waits, goes on, gives up, or says what it is doing |
| `.grind travel on` / `.grind travel off` | Lets it walk, dig and gather by itself, or has it say where to go. `survival` switches it on |
| `.mine <block> [count]` / `.mine stop` | Finds, digs and picks up blocks, such as `.mine diamond 8` or `.mine log 32` |
| `.clear <width> <height> <length>` / `.clear <x> <y> <z> <x> <y> <z>` / `.clear stop` | Digs out a box ahead of you, or between two corners. Chests and the like stay |
| `.tunnel <length> [width] [height]` / `.tunnel stop` | Digs a tunnel straight ahead |
| `.build list` / `.build <file> [x y z] [90\|180\|270]` | Loads a schematic (`.schem`, `.litematic` or `.nbt`) from the `schematics` folder |
| `.build start` / `stop` / `status` / `materials` / `unload` | Builds it, says how far it is and what it takes, or puts it away |
| `.farm [radius]` / `.farm stop` | Works the field around you and fills the chests beside it |
| `.trade [radius]` / `.trade stop` | Calls on every villager around. Switch **AutoTrade** on, which does the trading |
| `.kit save\|get\|swap\|show\|delete <name>` / `.kit list` / `.kit stop` | Remembers what you carry and stocks up to it again from the chests around, or at a waypoint called `base` |

More about `.grind` is in [AutoGrind](AUTOGRIND.md), and about `.goto` and `.build` in the [guide](GUIDE.md#getting-around).

## Modules and settings

| Command | Description |
| --- | --- |
| `.gui [window\|columns]` | Opens the menu, or changes what it looks like. So does **Right Shift** |
| `.modules [query]` | Lists modules, or searches names, descriptions and settings |
| `.toggle <module>` | Switches a module on or off |
| `.settings <module>` | Shows its settings, what they are set to and what they may be |
| `.set <module> <setting> <value>` | Changes one of them |
| `.bind <module> <key\|none>` | Gives it a key, or takes it away |
| `.panic` | Stops AutoGrind, building and all travelling where you are, and switches every module off |

## Profiles

| Command | Description |
| --- | --- |
| `.profile save\|load\|delete <name>` / `.profile list` | Saves, loads or deletes everything you have set |
| `.profile load <name> <parts>` | Loads only some of it: names of modules or categories, `modules`, `hud`, `targets` or `keybinds` |
| `.profile bind <name>` / `.profile unbind` | Has the server you are on load it by itself |
| `.profile bind-dim <name>` / `.profile unbind-dim` | The same for the dimension you are in |
| `.profile duplicate\|rename <from> <to>` | Copies or renames one |
| `.profile export\|import <name>` | Copies one to the clipboard, or makes one from it |
| `.profile diff <name> [other]` | What is different from another one, or from what is set now |
| `.profile describe <name> <text> [#tag]` / `.profile search [query]` | Writes a line about one, and finds it again |

## Everything else

| Command | Description |
| --- | --- |
| `.help` | Lists the commands |
| `.friend add\|remove <name>` / `.friend list` / `.friend clear` | Players your modules leave alone |
| `.look <yaw> <pitch>` / `.look <x> <y> <z>` / `.look cancel` | Turns your view to a heading or a place |
| `.macro add <key> chat\|command\|toggle <what>` / `remove <key>` / `list` | Puts a chat line, a command or a module on a key. A chat line that begins with `/` is a command of the server |
| `.alias add <name> <command>` / `remove <name>` / `list` | A short name for a longer command |
| `.addons` | Lists the add-ons that are loaded, and any that could not be |
