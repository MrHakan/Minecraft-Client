<div align="center">

<img src="src/main/resources/assets/agalarhack/icon.png" width="140" alt="The icon of Agalar Hack">

# Agalar Hack

**A Minecraft mod that walks, gathers, builds and fights for you.**<br>
104 modules, one tidy menu and themes that dress the whole game. For Minecraft 26.4.1.

[![Download](https://img.shields.io/github/v/release/MrHakan/Minecraft-Client?style=for-the-badge&label=Download&logo=github&color=2ea44f)](https://github.com/MrHakan/Minecraft-Client/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/MrHakan/Minecraft-Client/total?style=for-the-badge&logo=github&color=e94b4b)](https://github.com/MrHakan/Minecraft-Client/releases)

<img src="docs/showcase/themes-hud.jpg" alt="The same cherry grove four times, with the HUD of REDACTED, ELDEN RING, FALLOUT and CYBERPUNK 2077">

<sub>One place, four themes. Every picture and recording on this page was taken in the game.</sub>

</div>

## Install it

1. **Get Fabric.** Download the [Fabric installer](https://fabricmc.net/use/installer/), open it, pick Minecraft **26.4.1** and
   press **Install**. Your Minecraft launcher now has a new profile with Fabric in its name.
2. **Put two files into your `mods` folder:** `agalarhack-….jar` from the
   [latest release](https://github.com/MrHakan/Minecraft-Client/releases/latest) and
   [Fabric API for 26.4.1](https://modrinth.com/mod/fabric-api/versions?g=26.4.1).
   On Windows, press <kbd>Win</kbd> + <kbd>R</kbd>, type `%appdata%\.minecraft` and press Enter. If there is no `mods` folder
   in there, make one.
3. **Start the Fabric profile** and join a world. Press <kbd>Right Shift</kbd>, and the menu opens.

> [!WARNING]
> Many servers forbid mods like this one and ban for them. Play where it is allowed, or in your own worlds.

> [!TIP]
> When you update, delete the old `agalarhack` file from the `mods` folder. The game tells you when there is a new version.

## The menu

Click a module to switch it on, right-click it for its settings. Whatever is under the mouse is explained at the bottom.

| The modules | The settings of one | All of it in columns |
| --- | --- | --- |
| ![A list of modules, with the ones that are on lit up](docs/showcase/menu-modules.jpg) | ![Sliders and switches for the module Aura, beside the list](docs/showcase/menu-settings.jpg) | ![One column of modules for each category](docs/showcase/menu-columns.jpg) |

[More about the menu](docs/GUIDE.md#the-menu) · [Every module](docs/MODULES.md)

## It walks there for you

Type `.goto 1200 -340` into the chat. It climbs, swims, digs, bridges and opens doors on the way.

![A player follows a drawn line over the hills, up to the snow](docs/showcase/goto.webp)

With an elytra and rockets in your pack, it flies when it is far.

![A player takes off from a meadow, glides over the hills and lands on a cherry tree](docs/showcase/flight.webp)

Water does not stop it. And if it falls into lava, it flies out before it burns.

| Across a lake | Out of the lava |
| --- | --- |
| ![A player swims across a lake and walks ashore on the far side](docs/showcase/swim.webp) | ![A bridge in the Nether breaks, the player falls into the lava and flies to the nearest rock](docs/showcase/lava.webp) |

<sub>Flying out of lava works in your own worlds. On servers it stays off until you allow it, because they may kick for flying.</sub>

[More about getting around](docs/GUIDE.md#getting-around)

## It plays the early game for you

Type `.grind survival iron` and take your hands off the keyboard. **AutoGrind** finds wood, food and ore, makes everything up
to a full set of iron, and builds a house. It can go on to diamond and Netherite. This is how it begins, at four times the speed:

![AutoGrind fells a tree, makes its first tools, digs for stone, hunts and finds coal](docs/showcase/autogrind.webp)

[More about AutoGrind](docs/AUTOGRIND.md)

## It builds from a file

Put a schematic into the `schematics` folder, type `.build` and its name, and then `.build start`.

![A cottage by a lake goes up inside its hologram](docs/showcase/builder.webp)

[More about building](docs/GUIDE.md#building)

## It looks after your field

Type `.farm`. It harvests, plants again and puts what it gets into the chest beside the field.

![A player harvests and replants a whole field, and then opens the chest beside it](docs/showcase/farm.webp)

It also trades with villagers and fills your pack from your chests. [All commands](docs/COMMANDS.md)

## It shows you what is hidden

Players, monsters, chests and ores, through walls if you like. Waypoints mark the places you want to find again.

![Boxes and names around monsters and animals, and around chests under the ground](docs/showcase/esp.jpg)

[More about these modules](docs/GUIDE.md#modules-to-start-with)

## Your screen, your way

Open **HUD** in the menu and drag everything to where you want it.

![The HUD editor, with a frame around each part of the HUD](docs/showcase/hud-editor.jpg)

[More about the HUD](docs/GUIDE.md#hud-editor)

## Themes that dress the game

Pick one under **Theme** and press **Save**. REDACTED, ELDEN RING, FALLOUT and CYBERPUNK 2077 change Minecraft as well: blocks,
creatures, light, sounds and menus. You can switch off each part of that.

![Minecraft's title screen, turning from left to right into the four themes](docs/showcase/themes.jpg)

![Land by day, land by night and a ruin, in each of the four themes](docs/showcase/themes-world.jpg)

[More about the themes](docs/GUIDE.md#themes)

## Help and more

- **Something does not work?** [Tell us about it](https://github.com/MrHakan/Minecraft-Client/issues), with your version and what you did.
- **What is new:** [changelog](CHANGELOG.md)
- **Everything in detail:** [guide](docs/GUIDE.md), [commands](docs/COMMANDS.md), [modules](docs/MODULES.md)
- **Make your own add-on:** [writing an add-on](docs/ADDONS.md)
- **Work on the code,** yourself or with an AI: [README-forAI.md](README-forAI.md)
- **Minecraft 1.12.2:** the old client is on the [`og` branch](https://github.com/MrHakan/Minecraft-Client/tree/og)

Thanks to [Fabric](https://fabricmc.net), to the makers of the fonts Chakra Petch, EB Garamond, Cinzel, Iosevka, VT323 and Rajdhani, and
to the players in OpenAI's [Video PreTraining](https://github.com/openai/Video-Pre-Training) recordings, from whom the pathfinder learned to walk.

<sub>A fan project. It does not belong to Mojang, Microsoft or the makers of the games the themes are named after.</sub>
