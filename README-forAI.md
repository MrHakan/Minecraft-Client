# Agalar Hack for AI agents

Facts, places, commands and rules for whoever works in this repository. What the program is like to use is in [README.md](README.md) and [docs/GUIDE.md](docs/GUIDE.md).
The history of decisions, release by release, is in [handover.md](handover.md): read its `CURRENT STATE` section before changing code, and search the rest by class name.

## Facts

| What | Value |
| --- | --- |
| Name, mod id | Agalar Hack, `agalarhack` |
| Kind | Client-side Fabric mod, `"environment": "client"`. Nothing runs on a server |
| Version | `mod_version` in `gradle.properties`, scheme `2.x.yy` |
| Minecraft, Fabric Loader, Fabric API, Loom | `gradle.properties` (26.4.1, 0.20.1, 0.170.1+26.4.1, 1.20.2). Mojang's names, no mappings dependency, no remapping |
| Java | 25, for building and running |
| Package | `me.mrhakan.agalarhack`; entrypoint `AgalarHackClient` |
| Main branch | `main`. `og` holds the 1.12.2 Forge client, a separate project |
| CI | `.github/workflows/build.yml`: on pull requests to `main` and pushes to `main` |
| Published file | `agalarhack-<version>.jar`, one per GitHub release `v<version>` |
| Licence | `All-Rights-Reserved` (`fabric.mod.json`). There is no LICENSE file |
| Languages | Code, comments, docs and commits are in English. The client speaks English and Turkish (`assets/agalarhack/lang`) |
| Commands in the game | Begin with `.` (`AgalarHackClient.prefix`) |

## Parts

All of it ships in the one jar. `J` is `src/main/java/me/mrhakan/agalarhack`.

| Part | Code | Guide |
| --- | --- | --- |
| Modules (104, in 6 categories) | `J/module/<category>/` | [docs/MODULES.md](docs/MODULES.md), generated |
| Chat commands | `J/commands/impl/` | [docs/COMMANDS.md](docs/COMMANDS.md) |
| Pathfinder (`.goto`, `.mine`, `.fly`, `.follow`) | `J/services/nav/` | [docs/GUIDE.md](docs/GUIDE.md#getting-around), [docs/PATHFINDING_PLAN.md](docs/PATHFINDING_PLAN.md), [docs/HUMAN_PLAY.md](docs/HUMAN_PLAY.md) |
| AutoGrind (`.grind`) | `J/services/Grind*.java`, `Survival*.java`, `TaskRunner.java`, `Buildings.java`, `HouseRules.java` | [docs/AUTOGRIND.md](docs/AUTOGRIND.md) |
| Builder (`.build`) | `J/services/builder/` | [docs/GUIDE.md](docs/GUIDE.md#building) |
| Farm, trade, kits, chests | `J/services/Errands.java`, `Fieldwork.java`, `KitService.java`, `ChestRun.java` | [docs/COMMANDS.md](docs/COMMANDS.md) |
| Menu | `J/ui/`, `J/ui/components/`, `J/ui/state/` | [docs/GUIDE.md](docs/GUIDE.md#the-menu) |
| HUD | `J/ui/hud/`, `J/managers/HudLayoutManager.java` | [docs/GUIDE.md](docs/GUIDE.md#hud-editor) |
| Lines and boxes in the world | `J/ui/overlay/`, `J/services/scanning/` | [docs/FOUNDATION_SERVICES.md](docs/FOUNDATION_SERVICES.md) |
| Themes that dress the game | `J/skin/`, `src/main/resources/skins/<theme>/`, `assets/agalarhack/shaders` | `tools/<theme>/README.md`, `tools/light/README.md` |
| Add-on API, version 2 | `J/api/`, `J/services/AddonLoader.java` | [docs/ADDONS.md](docs/ADDONS.md) |
| Files in `config/` | `J/config/`, `J/managers/*Manager.java` | [docs/GUIDE.md](docs/GUIDE.md#configuration) |

Not shipped: `src/test` (unit tests), `src/gametest` (tests in a real client), `src/likeness` (how like a person the walking is, shared by both), `fixtures/` (add-ons for tests), `tools/`.

Old plans and audits, kept as records and not true of the code of today: `ACIKLAMA.md`, `docs/GELISTIRME_PLANI.md`, `docs/MAJOR_GELISTIRME_PLANI.md`, `docs/RELEASE_PLAN.md`, `docs/COMPETITOR_AUDIT.md`.

## Where to change what

| To | Go to |
| --- | --- |
| Add a module | New class in `J/module/<category>/`, `register(new ...)` in `J/managers/ModuleManager.java`, its Turkish description in `src/main/resources/assets/agalarhack/lang/tr_tr.json`; then run the unit tests, which rewrite `docs/MODULES.md` |
| Add a command | New class in `J/commands/impl/`, `add(new ...)` in `J/managers/CommandManager.java`; a line in `docs/COMMANDS.md` |
| Change the price of a move | `J/services/nav/Costs.java`. Compare with `MoveTimes` first |
| Change which way is taken | `RouteSearch.java` (the search), `Terrain.java` and `LiveTerrain.java` (what a block is), `Lessons.java` and `Remembered.java` (what is known of earlier) |
| Change how a way is walked | `Navigator.java`, `Stride.java` (runs and jumps), `Gaze.java` in `J/services/` (the view), `Hands.java` (digging and placing) |
| Say which modules wait while the player is walked | The table in `J/services/Company.java` |
| Teach AutoGrind an item | `J/services/GrindBook.java`; a campaign's goals are in `SurvivalProgression.java`, its tasks in `SurvivalTasks.java`, its buildings in `SurvivalBlueprint.java` |
| Change what AutoGrind does when it is attacked, hurt or killed | `GrindGuard.java`, `GrindRevival.java` |
| Change what counts as somebody's house | `HouseRules.java` (pure), `Buildings.java` |
| Add a page to the menu | A constant of `MenuTools.Place`; the window is `MenuFrame.java` |
| Add a HUD widget | `HudRegistry`; if it has to make room for others, a line in `HudRoom.ORDER` |
| Change a theme's colours or look | `J/services/ThemeService.java`, `J/ui/*Style.java`, `J/ui/*Look.java`; in the game `J/skin/*Skin.java`, `*Hud.java`, `*World.java` |
| Hook into Minecraft | `J/mixin/`, listed in `src/main/resources/agalarhack.mixins.json` |
| Add a client game test | `src/gametest/java`, its name in `src/gametest/resources/fabric.mod.json` **and** in one group of `gameTestGroups` in `build.gradle` |
| Change what CI runs | `.github/workflows/build.yml`, `tools/smoke-client.sh` |

## Generated files

Do not edit these by hand.

| File | Made by |
| --- | --- |
| `docs/MODULES.md` | `./gradlew test --tests '*ModuleDocsTest'`. The test fails once and rewrites the file as it fails; commit the result and run it again |
| `src/likeness/resources/human-play/crowd.txt` | `CrowdMaker`, out of recordings fetched with `tools/human-play/measure.py` |
| `src/main/resources/skins/*/assets/**/post_effect/end_of_frame.json` | `tools/light/chains.py` |
| Skylines, sun and moon of the themes | `tools/light/towns.py`, `tools/elden/sky.py`, `tools/elden/tree.py` |
| Pictures of the themes' menus and HUDs | `tools/<theme>/sprites.py`, `tools/<theme>/backdrops.py` |
| Sounds of the themes | `tools/<theme>/sounds.py`, with `tools/sound/synth.py`. Needs `ffmpeg` |

The commands with their arguments are in the `README.md` beside each tool. They need `pillow` and `numpy`.

## Commands

| Command | What it does |
| --- | --- |
| `./gradlew build` | Compiles everything, runs the unit tests, writes `build/libs/agalarhack-<version>.jar`. Needs `JAVA_HOME` on a JDK 25 |
| `./gradlew test` | Unit tests only |
| `./gradlew test --tests '*RouteSearch*'` | Some of them |
| `python3 tools/summarize-tests.py` | How many ran, passed and failed, from the last run |
| `./gradlew runClient` | The game with the mod in it |
| `./tools/smoke-client.sh` | All client game tests, headless, and a check that every mixin was applied. Needs `xvfb`, EGL and Mesa |
| `SMOKE_GROUP=travel ./tools/smoke-client.sh` | One group: `client`, `modules`, `travel`, `far`, `grind`, `life`, `work` or `world` |
| `SMOKE_GROUP=SkinGameTest,PaceGameTest ./tools/smoke-client.sh` | Single tests |
| `SMOKE_GROUP=world SMOKE_RENDER_MODS=sodium,iris ./tools/smoke-client.sh` | With other people's renderers beside it |
| `./gradlew productionAddonInstallationTest` | Installs, restarts and removes an add-on in the built client |
| `bash tools/inventory-regression-control.sh` | Breaks the inventory code on purpose and expects four tests to notice; puts it back |
| `python3 tools/release_notes.py <version>` | Prints the release notes of a version, or fails when `CHANGELOG.md` has none |

What the game tests cover, and what they do not, is in [docs/CLIENT_GAME_TESTS.md](docs/CLIENT_GAME_TESTS.md).

Parts of a long game test are chosen with system properties, put into `JAVA_TOOL_OPTIONS`:

| Property | Test |
| --- | --- |
| `-Dagalarhack.life=archer+lava` | `AutoGrindLifeGameTest`, `AutoGrindWorkGameTest`: scenes whose name contains one of these |
| `-Dagalarhack.nether=bastion` | `NetherCampaignGameTest` with the ancient debris in the pack already, so that it goes straight for the bastion |
| `-Dagalarhack.courses=...` | `NavigatorGameTest`, `ForesightGameTest`, `SwimGameTest`, `PaceGameTest`: some of their courses |
| `-Dagalarhack.builds=...` | `BuilderGameTest` |
| `-Dagalarhack.modules=mended,typed` | `NewModulesGameTest` |
| `-Dagalarhack.tour=ELDEN_RING`, `-Dagalarhack.tour.screens=hud` | `InterfaceTourGameTest`: one theme, some screens |
| `-Dagalarhack.tour.country=true` | The same test in real country: the pictures of the menu and the HUD in `docs/showcase` |

## Rules the code depends on

| Rule | Why |
| --- | --- |
| Every client game test is in exactly one group of `build.gradle` | The build stops otherwise, and CI would not run it |
| A group takes well under 45 minutes | `tools/smoke-client.sh` ends it there |
| Every `mod_version` has a `## [version] - date` section in `CHANGELOG.md` | The `build` job fails without it |
| The release is named `v<version>+<commit>` and its notes begin with the line `release_notes.py` writes | `GitHubUpdateChecker` in players' clients reads both |
| Modules, `.goto` and AutoGrind turn the view and use the inventory through `RotationService`, `InventoryService` and the leases | Two of them at once would fight over the same hand |
| Whatever a module changes it puts back when it is switched off, on death, disconnect and a change of world | An old player's state must not end up in a new one |
| Nothing looks through the world in a render callback. Searches have a budget for each tick | The frame rate |
| Files are written with `SafeFile.write` or `BoundedJsonFile` | A full disk or a crash must not leave half a file; unreadable files are put aside, not overwritten |
| Settings keep their names, or are migrated | They are in people's config files and profiles |
| Nothing the pathfinder or AutoGrind does is said in the chat of the server | It would give away coordinates |
| No presets named after an anti-cheat, no packet floods, crashes or dupes | Scope of the project |
| Nothing taken from Baritone or its forks but ideas | They are LGPL |
| Pictures, sounds and fonts of the themes are made here or under the OFL. Nothing comes from the games they are named after, or from Minecraft | Copyright. Textures are recoloured from the player's own game while it loads |
| `acceptServerEula` is never set on a local machine without the owner's word | It accepts Minecraft's server EULA. The owner has done so for CI only |

## Releases

1. Raise `mod_version` in `gradle.properties`: `yy` for a regular release, `x` for a major one, which puts `yy` back to `00`.
2. Add `## [<version>] - <YYYY-MM-DD>` with what has changed to the top of `CHANGELOG.md`, and bring `CURRENT STATE` in `handover.md` up to date.
3. Merge to `main` through a pull request with every check green.
4. CI runs everything again on `main`, 35 to 40 minutes, and then publishes `v<version>` with the jar it has tested. Do not push `v*` tags by hand.

A version is published once. A merge that leaves `mod_version` alone publishes nothing. When one job on `main` fails, no release comes out; find the cause before running that job again.

## Traps

- **The same seed is not the same world.** Trees grow a little differently every time. A test in generated country must not depend on one tree.
- **One pass proves little** where the pathfinder, the view or a fight is concerned. Repeat the scene 20 to 60 times in a scratch copy before believing a figure.
- **Time limits in scenes**: a scene that usually needs most of its limit fails on a slower runner. Measure it, and shorten the work rather than lengthen the limit.
- **The CI log of a failed game test** is in the artifact `smoke-client-log-<group>`; the log of the job only has its end.
- **Headless clients** need `SDL_VIDEO_FORCE_EGL=1`, `MESA_GL_VERSION_OVERRIDE=4.5` and `MESA_GLSL_VERSION_OVERRIDE=450`. `tools/smoke-client.sh` sets them.
- **A mixin target that does not exist compiles.** `MixinTargetsTest` and `tools/smoke-client.sh` find it.
- **Trees in tests** need leaves with their `DISTANCE` set, or they wither, and `HouseRules` takes the trunk for somebody's post.
- **Xray does nothing with Sodium**, which builds its meshes without `SectionCompiler`.
- **Names of resources** may only hold `a-z0-9/._-`, for every file under `assets/`.
- **`.gitattributes`** keeps `docs/MODULES.md` at LF, because it is compared byte for byte.
- **Tables in Markdown**: GitHub ends a cell at every `|`, inside code as well. Write `\|` there.

More of them, with their stories, are in `handover.md`.

## Documentation style

| File | For | What belongs there |
| --- | --- | --- |
| `README.md` | Players | Short sentences, a picture for every part, three steps to install. No code, no building |
| `docs/GUIDE.md`, `docs/COMMANDS.md`, `docs/AUTOGRIND.md` | Players who want to know more | Whatever is too long for the README, and the versions of Minecraft, Fabric and Java it needs |
| `README-forAI.md` | Agents | Facts, paths, commands, rules. No advertising, no pictures |
| `handover.md` | Agents | What was learned in which release, newest first |
| `CHANGELOG.md` | Players | What has changed for them; it becomes the release notes |

- Pictures are in `docs/showcase/`, taken in the running game, each with an alternative text in the README. Never pass a drawing or a mock-up off as a screenshot.
- The recordings (`.webp`) are single screenshots, one every few ticks, out of a client game test in a scratch copy with a mixin on `Camera.alignWithEntity` that follows the player. The speed written in the corner has to be the true one. Keep each below 4 MB.
- Take the pictures of the menu and the HUD again when they change: `InterfaceTourGameTest` with `-Dagalarhack.tour.country=true`. They show the version number.
- When a command, a file in `config/` or a requirement changes, `docs/COMMANDS.md`, `docs/GUIDE.md` and the README change in the same pull request.
