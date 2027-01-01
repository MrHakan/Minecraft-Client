# Agalar Hack — AI agent handover

## CURRENT STATE — 2.8.03 (2027-01-01)

Three things that came to light when `.goto` and AutoGrind were filmed for the README, on top of 2.8.02:

- **Never hold `SNEAK` on the ground in water** (`ply`, `swim`). `Player.maybeBackOffFromEdge` knows nothing of water, so whoever ducks on an edge below it stays there until `Navigator` gives the step up. The courses with a shelf in `SwimGameTest`
  have it; all the others began with a bank, from where one jumps in.
- **In sight is what shows any point of itself** (`GrindReach.pointOn`, out of `Navigator.visible`). From one block away the middle of a block in a niche one high is hidden by 0.06, depending on where in the cell one stands. That was why a table was
  left standing "now and then". `hitTarget`, `aimAt` and `aimedAt` go by the same point.
- **`Navigator.clear` only keeps afloat where it is `deep()`**. In water one deep it jumped while digging, at a fifth of the speed.
- **Film it.** A camera that follows the player shows at once what no test had asked for. How is in README-forAI.md, under documentation style.

## 2.8.02 (2027-01-01)

On top of 2.8.01, which the next section describes:

- **Plots in a wood**: `GrindPlot.Terrain.hill` is the ground without the trees on it. `MAX_CUT` holds for that alone, and in `work` a tree counts for no more than a building is high, for `LevelTask` only clears the volume of the building.
- **`PortalTask` and `ENCHANT` have a `LevelTask` of their own** now. `PlaceTask` clears its one cell and gives that up after three tries, which is not enough where something hides that cell.
- **`GrindExecutor.steps`**: what the navigator puts down on AutoGrind's journeys. `Buildings.mayGo` lets that go although it is cobbled. `Navigator.placed` takes any number of listeners now, the builder being one.
- **Lessons from complete ways are kept apart** (`Lessons.kept`) and only reckoned with by a search that has run out of cells (`recall`, `RouteSearch.again`). 2.8.01 used them at once, and as they came. A greedy search finds ways up to
  1.4 times too long, so learned again with every interruption they grew (65% longer ways through caves when interrupted every few steps); now they are divided by `greed`. And they only say of what has been looked at how far it
  is: the next search runs into the rock beside the way, out of cells, and takes half a way that ends in a cave below. Journeys home from the bastion of 1,100 to 1,800 ticks took 2,650 to 9,100.
  Neither shows in `LessonsTest` alone: play `NetherCampaignGameTest` with `-Dagalarhack.nether=bastion` and count the ticks of "return to Overworld".
- **`awayFromBanks`**: a horizontal collision in water lifts the player by 0.3, which ends swimming. 7 of 42 trips round the canal had one or two of those at the corners, 1 of 26 now.
- **`GrindTravel.stepOutOf`**, and not `moveNear`, for whoever stands in the way of a block: near it they are already.
- `AutoGrindLifeGameTest.reset` empties the place twice. After a scene in which the player dies its monsters are gone with their chunk at first, and back once the player is: a husk hit the next scene's player now and then.
- Scenes that build something begin and end with `grind.reset()`, or the next one in the same place finds protected cells.
- **The same seed is not the same world.** The game grows trees a little differently every time: the spruce by the start of `NetherCampaignGameTest` is a block taller in one world of five. A test in generated country may not depend on a single tree.
- **Trees in tests** need leaves with their `DISTANCE` set, or `RANDOM_TICK_SPEED` 0. With the default of 7 they wither at the first random tick, and `HouseRules` takes a trunk without a leaf on top for somebody's post.
- To try something like that again and again, use a new client or world each time: `Buildings.grown` remembers what was a tree once.

## 2.8.01 (2026-12-31)

On top of 2.8.00, which the next section describes:

- **Stations**: ask `GrindStations.near`, `atHand` and `known`, never `stationPosition` alone. That remembers the last table wherever it is, and a task that was to put one down took it for its own (`GrindPlaceStationTask.placed`).
- **Nothing is in reach that is only in reach from the top of a jump.** A task that stops walking because it sees its place calls `GrindTravel.stopHere`, not `cancelMovement`. Otherwise it stops in the air, comes down, sees nothing, and sets off again for ever; 3 of 22 Nether portals ended that way once journeys took ways of their own.
- `Harvester.dig` goes from one block to the next within a tick, so `tick()` hardly ever sees `target == null` where there is much to dig. Whatever has to be asked between two blocks belongs where a block is finished.
- **Speed**: `Navigator.takePace` lets a `Body` run and hop on level ground, and the search counts in that (`Rules.run`). Anything new that makes the player faster belongs into `Body.Build`, or runs come down beside where they were thought to.
- **Lines from the camera**: a line that begins in the camera is seen end on, as nothing. `OverlayDraw.Screen` gives the place that is seen at a point of the screen; it needs the projection with the bobbing in it, which `SceneLight.drawnWith` keeps. Draw them with `OverlayDraw.tracer`: the line shader works out thickness and direction at each end by itself, and at the far end of a line that begins beside the camera there is nothing left to work it out from.
- **Through walls**: overlays whose module has `throughWalls` on go to the game as gizmos that are always on top (`OnTop`), all others into the depth tested `RenderTypes.linesTranslucent()`. Gizmos have to be handed in before the list is closed, so the bridge listens to BEFORE_GIZMOS, and into the frame's own list, because a game test takes its pictures in the middle of a tick.
- **When there is no way**: a journey in stretches never finds that out by itself, for whoever digs and builds has always somewhere left to go. `Walled` asks once from the goal's side (a flood through all that a body could be in; it knows only goals that have `places()`), and `Headway` gives up after twenty stretches that got no nearer. The hardest mazes and bays in `LessonsTest` need seven, and the test fails above ten.
- **Bits of `Terrain`**: all 32 are taken now (30 is `MELTS`, 31 is `LiveTerrain.READ`). `BlockTraits.known` marks what it has not looked at with -1.
- **Flyer**: `haven` is the last place to land that was seen, looked for every second. Over lava or nothing it turns back while rockets and height still get it there. The game keeps `isFallFlying` true in water, so "in the air" is that and neither `isInWater` nor `onGround`.
- **Jerks of the view**: `Gaze` leaves the shape of a stroke to chance, and in one of a hundred that was the whole turn in a tick, which is what "never snaps its view" kept failing over now and then, in 2.8.00 too. A tick can be no more than 22 degrees faster than the one before (`SUDDEN`), except when it is urgent.
- **Before `strides()`**: whatever has to be noticed on the way belongs above that call in `Navigator.follow`, for a run that goes well returns from there. The look-out for monsters stood below it, and once level ground was run by `Stride` too, nobody looked out any more: a zombie got as near as 2.4 blocks instead of 4.8. A course now measures that distance, since being hit is mostly luck.
- **Flight as a way out**: `Navigator.fliesOut` asks `Company.mayFly` (Pathfinder's `flight`, or Flight switched on) and borrows the module with `Company.fly` tick by tick. It is the last resort in lava: no block to shut it off with, and no way that is swum quickly. Three things about it: the jump key pressed twice within seven ticks ends a flight, so it is held or left alone; one press lifts by more than a third of a block; and the server, which is never told of the flight, lets the player "fall" faster and faster, sends that speed along with every burn (`Velocity.afterPush` drops it while Flight is lent) and burns them for lava that fall would have reached, so a sea of lava is crossed five blocks up.
- **Keys**: `KeyChord.answers` decides, and not whether the modifiers are exactly the same. Ctrl and Shift are down half of the time for running and sneaking.
- **AutoWeapon** goes by whether something is there to be fought: monsters, whatever is after somebody, players who are no friends. Everything else needs the attack key. It never changes the slot while an item is being used.
- **AutoGrind's guard** runs in AutoGrind's own pauses too (`GrindExecutor.guardsPause`), with nobody at the keys for five seconds; out of lava and away from a creeper at once (`GrindGuard.tick(true)`). `room` and `survival && provisionalBase` are the two pauses that are never tried again by themselves.
- **Level ground beside a drop** is not run by `Stride` (`Navigator.abyss`): one fall in sixty walks over the beam of `ForesightGameTest`, none in sixty before. One pass of that course says nothing; loop it when anything about runs, hops or whims changes.
- **There is no stepping aside in the air.** `sidestep` only works with the feet on the ground, so whoever is shot at does not hop (`Navigator.hops`). Before that a run that began with a hop met the arrow in the air, 2 times out of 8.
- **`Whim`**: how far apart two journeys are, and what that costs, is measured with `-Dagalarhack.likeness=twice` on `LikenessGameTest`: four rounds against each other, 13 minutes. Two rounds, or the ticks of one leg, say nothing; three times that led to a wrong conclusion. The table is in the plan. On the level `Navigator.stretch` hands over to `Stride` only for whoever has whims; with **natural** off `onward` does it as before. Such a run hops wherever it may, which is why the mood for it is rarer there (`LIVELY_ON_ITS_LINE`): look at SPEED_CHANGE as well as HOP_SHARE after changing either. The less greedy the search the more the toll does, and the more cells it looks at; `RECKONED` is that balance. Prices that differ a little from cell to cell also make a greedy search find finished cells cheaper again and again: `RouteSearch.AGAIN` stops that. Without it a dead end took three times the cells and a third longer (`LessonsTest.whimsCostNothingInABay`).

### Dead ends and the end of a run (2.8.01)

- `RouteSearch.teach` runs for complete ways as well as for partial ones. A complete way that was interrupted used to leave no `Lessons`, so a search from the mouth of a bay had to fill it again, ran out of cells and
  chose the far end of it (`LessonsTest.aCompleteWayIsALessonToo`). About 1 journey in 30 with interruptions, and `DeadEndGameTest` with four turns instead of two.
- `strides()` may move `index` past the last step of an unfinished route. `follow()` has to look at it again before it reads the step.
- `airway` counts a cell of lava as eight of air. Without that the way out led straight through the pool with the lava running along underneath: 25 to 46 ticks in it, now 5 or 6, and 20 at the most.
- A run is let go of in mid-air when the body is not where it was thought out to be, in about one crossing of the trap course in four. `onward` then steered for the next step, which may be behind. `comesDown` tries
  the nine ways to hold the keys and takes the one that lands nearest to where the run was to land, on ground that is not `touchy`.
- `Stride.stopsClear`: a landing only counts when one can come to a stop from it without a foot on anything `touchy`. `Navigator.keepOff` does the same for every tick on the ground, unless the way itself leads over it.
  The trap course trod on something in 2 to 3 of 200 walks before that.
- `Costs.PLUNGE`: from dry feet into deep water until one swims flat out, 14 ticks, read off the trail of `SwimGameTest`.
- `outOfLava()` may not ask `fliesOut` again in the tick in which it has landed: that began a new flight, and the player stood there "flying" and on fire.

### The HUD (2.8.01)

- **Who is where on the HUD** is worked out anew in every frame. `GameHud.taken` lists what is not the client's (chat, effects, bosses, hotbar with offhand and attack indicator, the middle of the screen, and what the theme's HUD said to `HudDrawing.occupy` while it drew itself). `HudRoom` finds the places: `HUD_LAYOUT.place` for a widget (null: no room, do not draw it), `placeAnyway` for one that is worth more than what it covers, `placeList` for a list, which comes back shorter. `giveWay`, `offsetY`, `HudParts.lowerLeft` and `HudParts.bossesDown` are gone. All of that counts only for a widget at its default place (`moved`).
- A new widget that is to make room gets a line in `HudRoom.ORDER` (the older right first) and calls `place`. A theme part in a corner calls `occupy` where it draws, in pixels of the screen. Nothing else has to know.
- `HudParts.chatUp` lifts the chat over what a theme has higher than the game its hearts (REDACTED's strips, FALLOUT's readings, CYBERPUNK's level in a window below 580). The game's own chat runs over its armour bar, so nobody had noticed.
- Notices come right after the name in `ORDER`: whoever is in their way moves for the four seconds. Changing the corner of the notices in the module's settings counts as having moved them by hand, as before.
- The scoreboard on the right is not in `taken` (only the map of CYBERPUNK 2077 looks at it, as before): the list of modules and the radar can still lie on it.
- `HudRoom` works in the HUD's scale, themes in pixels of the screen: `HUD_LAYOUT.logical` and `onScreen` go from one to the other.
- The HUD hangs behind `PLAYER_LIST`. Fabric's `addLast` is behind the subtitles, which the game draws after screens, toasts and the debug overlay, and also while the HUD is hidden.
- `HudView` (game tests) draws the HUD once more into a list and says what lies on what, with the texts in it. `InterfaceTourGameTest.crowd` asks it at every window size in every theme: in a fight, with chat, with notices, in creative, at two HUD scales. `-Dagalarhack.tour.screens=hud` leaves out the menus while working on it, `-Dagalarhack.tour=ELDEN_RING` all other themes.
- `SkinWorldGameTest` has a view `blind` (`-Dagalarhack.views=blind`): somebody blind must see black in every theme. In the shaders `Place.w` is 1 under water and for the blind. The same test asks for the grass of a swamp, `SkinGameTest` whether a world that was left is forgotten.

### AutoGrind, `.farm`, `.build` (2.8.01)

- **What is left of a campaign** is `SurvivalProgression.left(goals, progress)`, pure and tested. It goes from the end of the list to the beginning: a pile of material is only wanted as long as a later goal still takes it. A new goal that is there for the sake of a later one needs a line in `item(...)`, or it counts as done for good once it was reached. `SurvivalTasks.tasks()` keeps a `Needless` in the place of a goal with nothing left, so indexes, the progress shown and `furthest` stay as they were.
- `GrindExecutor.reached` remembers the goals done at this base, for as long as the base itself (`reset()` forgets both). A building that can be seen is looked at, block by block; one that cannot, as from the Nether, is taken from there.
- **Dimensions**: `GrindBook.whereFor` says where a raw thing is to be had. In a campaign a task that is in the wrong one calls `GrindExecutor.sendTo`, and `SurvivalTasks.maintain` takes the player through the portal while the task waits; `ItemGoalTask` plans anew on the other side, where there are other chests and tables. Whatever is done at the base is wrapped in `atHome`.
- **Lighting a portal** is `LightTask`. `DimensionTask` looks whether the portal is lit when it gets near, and finds the frame on the other side with the game's own `PortalShape`.
- **`GrindPatience`** counts tries by the reason with its numbers taken out, and starts anew when a count like 3/8 in the name of the task has changed. So a task that gets on ought to show it in its name that way, and a reason ought not to differ in words from place to place.
- **`HouseRules`** (pure, `HouseRulesTest`) tells houses from trees and rock, `Buildings` asks it about the world. AutoGrind and `.build` both go by it, through `Harvester.leave`; `.mine` does not, for whoever says `.mine oak_log` has said what they want. Logs in a test need leaves that have grown (`tree(...)` in `AutoGrindLifeGameTest` and `BuilderGameTest`), or they are somebody's post.
- `Buildings.mayGo` is what may be dug out of a building plot. Cobblestone counts as somebody's there when nothing natural lies on top of it. `BlockTraits` was left as it is.
- `GrindStoragePolicy.worthWalking`: for how many blocks something in a far chest is worth going back.

### Modules, files, commands (2.8.01)

- **Files**: write with `SafeFile.write` (beside, forced, moved), or a `BoundedJsonFile`, which does. Encode to bytes first: Gson writing into a `Writer` throws `JsonIOException`, no `IOException`, on a full disk (tried on a full tmpfs). `BoundedJsonFile.loadOrPutAside` for stores that begin anew; plain `load` for those that stop saving.
- **`ConfigMerge`**: the main config gets only what is different from the last write, laid over the file as it is. Nothing removes a module from the file any more. `SettingsManager.updateSettings` never throws.
- **`FileNotices.tell`**, not a notification, for anything about files: notifications are not drawn outside a world and are gone after 4 s.
- **Profiles**: `ProfileManager.kept` is the profile in use because of a binding. Its changes are saved on leaving, before another is loaded. Whoever changes settings in a way that is not to stay calls `letGo()` (`.panic` does). `PROFILES.onDisconnect` runs before the modules'.
- **Scanners**: `KeptResults` keeps what was found when the box moves. A block update restarts a sweep only when the first one is through.
- **World changes**: `ClientEvents.WorldChanged` comes on deaths too. State that belongs to the server is tied to `mc.getConnection()`, which is another object after a proxy has handed the player on.
- **Edges**: `Player.maybeBackOffFromEdge` goes by `maxUpStep`. `Step.ledge` puts that right, and `Body.Build` has `ledge` beside `step` so that the navigator thinks the same.
- **Sprint/FastClimb** need `SprintMixin` and `ClimbMixin`: the game undoes both in the next tick. Neither acts while somebody walks the player.
- **`@Redirect` is out**: use `@WrapOperation` / `@ModifyExpressionValue` (MixinExtras comes with the loader).
- `FramerateLimitTracker.latestInputTime` is when a key or the mouse was last touched.
- `CommandManager.isCommand`: only a word after the dot makes a command.
- New scenes: `NewModulesGameTest` with `-Dagalarhack.modules=mended,typed`; `ProfileBindingGameTest`, `ClientScreensGameTest`.

## Not tried
- C12: the kick itself (rule read in the game's code). C9, D13: on a real server; D13 was tried with a bound dimension and by leaving a world. D14: with two real games; tried by writing into the file from outside. D15: beside another mod. C3: on a network of servers.

## 2.8.00 (2026-12-27)

All of `docs/PATHFINDING_PLAN.md`, on top of 2.7.00, which the next section describes:

- **`Stride`** runs over whatever is not level. It lets `Body` run on along the route for 26 ticks, jumping in different ticks and aiming at different distances, thinks in jumps from landing to landing, and
  returns the best run tick by tick; `Navigator.strides` follows it, thinks again at every landing and whenever the player is not where the plan has them. It is pure: try a change in `StrideTest`, which takes half a second, and only then in `PaceGameTest`.
- **A run is only taken if it also ends well with the view late, early or ten degrees to one side** (`Stride.forgives`). A margin at the landing did not help, trying it out did. And `Navigator.foresee` knows the run: braking in the air for fear of
  an edge the run was going to clear is what made it miss that edge.
- **`Company`**: which module waits for what is a table there with the reason beside it. Before adding one, run `CompanyGameTest` with `-Dagalarhack.company=Name` and see whether it gets in the way at all; most do not. Jesus is up to 0.28 below the
  surface and out of the water half of the time, so `isInWater()` says nothing with it on; ask `Navigator.afloat()`.
- It only gets steps that need nothing done to them (`Navigator.bare`). Everything else, and whatever it finds no run for, is made one step at a time as before. Both have to go on working.
- **A run has to get somewhere.** Against a wall every run is as good as the next, and once the player ran at one for ever: runs that get less done than `SLOWEST` are none, and after `LONGEST_STEP` ticks on one step the old way takes over.
- What holds a body up near an edge is not the block under its middle (`Body.footX`). Going by the middle, no way down any stairs was found.
- **Prices go with the legs, all of them or none.** With steps down at their true price and steps up still too cheap, routes went over more hills and journeys got slower. `MoveTimes` prints both side by side; look there first.
- `Remembered` keeps the blocks of chunks that unload while somebody travels, packed as the game has them. Only plans see it (`Navigator.map`, not `survey`). `Lessons` keeps how far it has turned out to be from cells that led nowhere, for one goal.
- `Navigator.holdOn` holds the jump key on the way up, because people do. Let go before landing: held, the game jumps by itself, and only ten ticks after the last time.
- A dirt path is as high as farmland. Ask `LiveTerrain.field`, not the height.
- **`Gaze` gives every stroke a shape of its own.** The hand's own time runs faster where it hurries (`haste`), and in that the stroke is as smooth as ever. The figures are fitted to `measure.py people` with marks that keep still and with
  the marks of a walk recorded in the client, at once. Fitted to either alone they are wrong for the other. One run of `LikenessGameTest` says little: the same figures were under every limit in one and like nobody in the next. Record `Want`s and play them back, or run it five times.
- **Turns take as long as people's now, so nothing may count on the view being there.** Keys go by eighths of a turn. Whoever sets off beside a drop faces the way first (`Navigator.brink`), before `Stride` as well: it thinks with an even turn. A place that relies on a quick
  view fails one time in thirty; run the course sixty times before believing it (a loop in a scratch checkout).
- An open door leaves 0.81 of a block, and somebody in the middle has 0.0125 to spare. `squeezesPast` goes by what is free, from the shapes. `Hands.place` leans further out when the hand rests and the crosshair is still beside it.
- `RouteSearch.extra` holds `danger` and `blame` of a cell for the whole search. What depends on where one comes from has to go through `Terrain.blame(from, to)` (`Faults`), not in there. Neither may go into `cost`, which is also the time without breath.
- `takeTime`/`hurry`: the next stretch is planned at 1.2 while walking, and at 1.4 from twelve blocks before the end. `Straight` lays level stretches along the line after a search and must never change what they cost.

## 2.7.00 (2026-12-27)

A style can dress the world as well as the interface, and all four game styles do, each with a `WorldPaint` (`skin/*World.java`), a light and sounds of its own:

- **Pictures** (`Part.WORLD`): `SkinPack.paintWorld` hands every picture under `textures/` of the player's own game to `Skin.world()`. `Matter` says by the name what a thing is made of, for
  all styles alike; the first that fits counts, so ores come before stone. A `WorldPaint` says for each matter in what colours it comes: `Tone` changes them and `Relief` redraws at up to four
  times the size, with light and grain. Its `Finish` goes over the result last, one frame at a time: rust, lit joints, ink. It must leave alpha alone and has to go on over the edge of a block.
  Never paint `trims/` and `palettes/`: the game looks their colours up by the exact number. ImageIO brightens grey PNGs, `NativeImage` does not, so previews made outside the game mislead.
- **Colours without a picture** (`WorldTint`): biomes with a colour of their own, water, and birch and spruce leaves, whose green is a constant. Sodium takes both of these up.
- **Light** (`Part.LIGHT`): the game asks for the post effect `minecraft:end_of_frame` in every frame and has none, so a skin's pack brings one. While any effect runs, the game keeps the depth of world and hand
  for it. `SceneLight` swaps the uniform block `Scene` for the numbers of the frame and puts the old one back right after, because the game closes it on a reload. Block and include have to agree; a test checks.
  Depth is 0 far away, and black in `environment/celestial` has to stay black, or the quad of the sun shows.
  Which passes a style has is written by `tools/light/chains.py`; change them there. The skylines are data, not pictures: `towns.py` says what their channels mean. Land at the edge of what is loaded
  has to fade into the very same thing that the sky shows behind it (`town(way, above(...))`), or hills stand there as bright cut-outs. Ink goes on what lies behind an edge, never on the thing itself: grass is one pixel wide.
- **Sounds** (`Part.SOUNDS`): `skins/<folder>/sounds.json` says which event plays what, `SoundMood` lowers the pitch of others by a line in the game's own list. Positional sounds have to be mono.
  `tools/sound/synth.py` has the instruments, `tools/<style>/sounds.py` what is played on them.
- `-PrenderMods=sodium,iris` puts both beside the client for a test run. CI does so for the group `world`. All modules of `ModuleBehaviourGameTest` and `NewModulesGameTest` work
  there but one: **Xray does nothing with Sodium installed**, because Sodium builds its meshes without `SectionCompiler`. That was so before.

### The interface, rebuilt in the same release

`docs/showcase/menu-before-after.jpg` shows both. The menu was crowded: five modules to a screen, boxes in boxes, everything as loud as everything else. What it is now, and what to keep to:

- **`MenuFrame`** is the window of every place of the menu: the tabs of `MenuTools.Place` along the top, always the same size, and a foot. A `WindowScreen` made with a
  `Place` gets it; one made with a title is a dialog, as small as what is in it. A new place is a constant of `MenuTools.Place`, and nothing else has to know.
- **The foot explains** (`HelpLine`, `Explained`). A widget that has more to say than fits on it implements `Explained`; whatever the mouse or the keyboard is on is said there in full, and read out.
  So a list is a list of names, and nothing is cut off with dots to fit beside one. The one tooltip left is the list of what a `UiChoice` can be. The foot has as many lines as the longest description takes.
- **A line has no box.** `ClientUiTheme.row` draws only what is pointed at, on or chosen, through `Look.row`. Ink comes from `rowText`/`rowAside`, for a line, and `HEADING`/`ASIDE` on the window.
  Off is quiet, on is lit in the accent, and that is the only thing that is. The colours of the categories are signs beside a name and nothing larger.
- **`ClickGuiScreen`** has three widths: rail, list and settings side by side from 560 pixels of room, list and settings from 400, one at a time below. `ModuleBrowse` decides what is listed, without Minecraft, and
  a search ignores the rail. Split is gone as a menu of its own; `Layout.parse("split")` is the window, so older files go on working.
- **`SettingsPane`** and `ModuleRows.parts`: what many modules share and nobody touches is folded shut under a heading. Another such group is a constant of `ModuleRows.Group`.
- **`ColumnPlan`** stacks the panels nobody has moved. `PANELS` keeps its name in the file; the menu says columns.
- **HUD**: `Module.showsItself()` keeps widgets out of the list of modules. `HudLayoutManager.giveWay` lets a widget move out of another's way until a player has placed it; a skin that
  has something in the lower left corner says so with `HudParts.lowerLeft()`.
- The pictures of the menu and the HUD in docs/showcase come from `InterfaceTourGameTest` with `-Dagalarhack.tour.country=true`. Look at them again with every release that changes either: they show the version number.
- `-PgameTests=` and `SMOKE_GROUP` take names of single tests as well as groups.

## 2.6.01 (2026-12-27)

Swimming, rewritten (`Navigator.flatOut` and what follows it; `SwimGameTest` measures it in basins and over a real sea):

- The game lets one **begin** to swim only while sprinting with the eyes under water, which takes sneaking down in water two deep. It
  goes on for as long as the player sprints and is in any water at all, the head may be out. So swim at `level()`, eyes just out, and air never matters.
- Swimming ends in the tick in which the key for forward is up, unless the one for sneaking is down (`kick`). It ends when a bank is
  brushed as well: `jumpOutOfFluid` throws a swimmer up 0.3 a tick on any collision to the side. That is what `ROOM` is for, and it is how one gets out at the shore.
- Beginning again costs about 20 ticks. Whatever stops a swimmer, such as digging or planning anew, has to be worth that (`Costs.STOP_SWIMMING`, `think`).
- Flat out is 0.196 blocks a tick, treading 0.098. In water one deep there is no beginning to swim, so 0.1 is all there is.
- `RouteSearch.airFor` tells a search that begins under water how long the air lasts. `Rules.breath` is for dives from the surface.

## 2.6.00 (2026-12-26)

The pathfinder sees harm coming and moves like a person, on top of 2.5.02, which the next section describes:

- **Physics**: `Body` is exact (0.0000 blocks off over every course of `ForesightGameTest`), so ask it instead of guessing.
  `walksUp`, `landsWell`, the leaps in `BodyTest` and `foresee` all do. The game counts every block a step brushes, along one axis
  and then the other, so `touch` looks at all there is in between and not only at where the step ends. A body that starts out standing has a speed of -0.0784 downwards;
  with 0 it takes off for a tick. What holds one up is remembered from before the step (`foothold`), as the game does.
- **Beds** halve the distance of a fall in 26.4 and not its damage, and damage is rounded down. `Harm.fall` has the formulas.
- `HarmAuditTest` fails after an update that brings a block which hurts. Teach `BlockTraits` or `LiveTerrain.danger` about it, give
  it a course, and only then name it in the test.
- All 32 bits of a `Terrain` cell are taken. The next trait has to go into `LiveTerrain.danger` or a second array.
- **The view takes time now.** Whatever clicks after `RotationService.turnTo` has to wait until `RotationMath.apart` is small. Raw
  yaws are wrong for it: looking down at one's feet they are far apart when the views are not, and AutoGrind stood there
  for ever over the floor of its house. Never click on a fixed tick after asking either.
- `Gaze` measures by two things on purpose: whether it has arrived by the true angle, as the callers do, and how long it takes by the way of
  the hand, which is raw yaw. Its misses are part of the stroke, so a rule that lengthens a stroke must go by where it lands. Going by the
  mark, a view once stood eleven degrees beside a furnace for 3000 ticks. `alwaysArrivesHoweverOftenItWasInterrupted` is for that.
- `Gaze` has a top speed for every pace (`Pace.most`). A stroke is planned for the mark it set out for; when the mark jumped away in the last
  tick of it, all of the new way used to be done in that one tick: up to 238 degrees in a simulation. It showed in CI as one tree in many turning 67 degrees at
  once. `isNeverFasterThanAHand` has the mark jump about at random for that.
- **Never wait for more than was asked for.** The view rests as soon as it is within its slack. If the click waits for something stricter, such
  as the crosshair on a sliver or on the edge of a body, both wait for ever, and only now and then: a block left standing and a fight of 3000
  ticks came of it. Ask for less slack than the wait allows, or accept what was asked for.
- When a run stands still, attach to the client: an agent of forty lines that prints the fields of `GrindExecutor.runner` and
  `RotationService` found that in a minute (`VirtualMachine.loadAgent`), and no log would have.
- The navigator presses keys for the way the player will face when they are used (`RotationService.facing`), not for now.
- `Move.LEDGE` is the way down a wall. It came out of `BuilderGameTest`: the builder can close the roof of its house over the only way down, and
  stood on it for good. The code before 2.6.00 could as well, but walked the same way to the block every time and never got there. Whatever
  passes only because every run is the same is not proven; repeat a build a few times before believing it.
- A leap or a bridge over a drop that hurts costs extra (`RouteSearch.harmless`), also when one would live. Without that the player strolls along
  the tops of walls.
- A leap two down may end at the bottom of what was to be got across, so the search has to look on past it.
- A dodge has to be carried through (`dodge`). As soon as an arrow is going to miss, it is no danger any more, and without that the
  navigator stepped back into its way.
- `Harvester.dig` leaves the choice to `fell` while there is a `tree`. A state in which `fell` neither names a log nor leaves the tree
  stands still for ever.
- The measurements are in docs/HUMAN_PLAY.md, and `tools/human-play/measure.py` makes them again. The owner asked for crouching at trees;
  the recordings do not bear it out, and the page says so.
- The schematic builder still turns at once, because there speed is the point.
- In a game test, a player who died stays on the death screen and every later course "passes" without anybody moving. `ForesightGameTest.reset`
  respawns, and its dangers are first tried on somebody who stands still.

## 2.5.02 (2026-12-25)

AutoGrind goes on behind screens and in a window without the focus, on top of 2.5.01, which the next section describes:

- `OpenScreens` says what an open screen means, and is the only place that does. Whatever works by itself (`WORKERS`, by the
  owner name it asks with) must never look at `gui.screen()` itself: `paused` is for everything, `stops` for walking,
  digging and using, `packTaken` for clicks in the pack. Modules still leave the game alone while any screen is open.
- A station's screen that a worker opens is held back by `GuiMixin` while the player has another one in front: the menu is
  there, its screen waits in `OpenScreens.behind`. So go by `player.containerMenu`, never by the screen, to see whether a
  table is open.
- With a screen open Minecraft does not look at the use key, so `InventoryService.select` starts eating itself then.
- `GrindGuard.swims`, `ashoreFirst` and `GrindTravel.moveToUse` keep stations out of the water. `Navigator.within` counts a
  cell full of water as a place to stand, which is right for a journey and wrong for standing at a furnace.

## 2.5.01 (2026-12-25)

Repairs on top of 2.5.00, which the next section describes:

- `SurvivalTasks.PlaceTask` put a block against something it could see, and grass in the cell itself stands before all of
  that. It clicks the grass then, which the block replaces. `LevelTask` leaves grass where it is on purpose.
- `StationSpots` knows where a table goes when there is no room beside the player. Everything that looks for one goes
  through it: `GrindPlaceStationTask`, and `StandTask` for templates and smithing. Do not write another search for a free cell.
- A pause of AutoGrind is tried again five times, 160 ticks apart (`GrindExecutor.retries()`), so whoever watches a campaign
  has to wait for that to be over before calling it stuck. The same reason at the same place five times is a bug, not bad luck.

- The game takes only `a-z0-9/._-` in the names of resources, for every file under `assets/`, also one it has no use for. The
  licences of the fonts are `font/<style>-ofl.txt` for that reason. They have to stay in the jar. `SkinFilesTest` checks the names.
- `ClickGuiScreen` below 440 GUI pixels is full to the last pixels: at 1280x960 and scale 4 the hint of the search has one to
  spare with CYBERPUNK 2077 and two with REDACTED, and "Recent" fills its chip exactly. Whatever gets wider there has to take the room from
  something else. A preview shows a style in the font that is on; only a saved theme brings its own, so look at
  `skin-<theme>-clickgui-small` as well as `visual-clickgui-<theme>-x4`.

## 2.5.00 (2026-12-25)

Two more styles on top of 2.4.00, FALLOUT and CYBERPUNK 2077, built as the next section describes. What is new about them:

- `Recolour.PHOSPHOR` and `Recolour.coloured` are two more ways to repaint containers: edges as lit lines, and a scale from
  grey to any colour, for panels and slots of different hues.
- `CyberpunkMap` looks at a few rows of the ground every twentieth of a second and uploads the picture when it has all of
  them. It must stay a map of the surface: no players, no creatures, nothing under the ground.
- `FalloutHud` puts the glass under all its readings in `armor`, because the game asks for that one first.
- `SkinGameTest`, `VisualAcceptanceGameTest`, `LookTest` and `SkinFilesTest` go through `Style.values()`, so a new style is
  tested without being named. Only the place and colour of its health bar have to be told, in `SkinGameTest.BARS`.

## 2.4.00 (2026-12-25)

One thing on top of 2.3.00, which the next section describes: a second style, ELDEN RING, and with it a place for more.

- A **style** is a constant of `ThemeService.Style`, a `Look` for the client (`ui/`), and a `Skin` for the game (`skin/`): its folder of
  pictures under `skins/`, a `Recolour` for containers, and its own `HudParts`. The rest of the code asks `ClientUiTheme.look()` and
  `GameSkin` and does not know which one it is. Three switches name the styles, and the compiler complains about a missing one.
- `GuiGraphicsMixin` turns the grey that containers write their titles in into a colour that can be read on dark panels. Every text
  of the interface goes through it, so `Skin.ink` has to stay as cheap as it is.
- `tools/elden` draws gradients, so its pictures are kept in full colour; cut down to a palette they show rings.

## 2.3.00 (2026-12-25)

On top of 2.2.00, which has a section of its own below: the REDACTED theme for the client and for Minecraft
itself, the pathfinder in running water, and AutoGrind getting over a lost furnace.

- **Styles**: `Theme.style` says what shapes are made of, `ClientUiTheme` draws them, `RedactedStyle` holds the
  pieces. Text needs the colour for where it stands: `TEXT` on a card, `HEADING`/`ASIDE`/`MARKING` on the window itself,
  `text(hot)`/`muted(hot)`/`accent(hot)` on what can be pointed at. With one of the usual themes they are all the
  same and a mistake does not show; with REDACTED the window is pale and the cards are black.
- **The skin of the game** is `skin/`: `GameSkin` decides, `SkinPack` is a resource pack that exists only while it is
  worn, `GameDress` answers the mixins, `GameHud` stands in for hearts and hotbar through Fabric's `HudElementRegistry`.
  It goes on in `ThemeService.save`, not in `preview`, because the game loads its pictures anew for it.
- Pictures come out of `tools/redacted`; do not edit them by hand. `SkinFilesTest` notices when Minecraft renames one.
- **Running water** pushes a player by 0.014 blocks a tick against 0.0196 of their own, and what is left under
  0.003 is rounded to nothing: head on that is 0.02 to 0.03 blocks a tick, at an angle nothing at all.
  `Navigator.heading` turns every stroke into the current, `shoulders` lines up before a door jamb, and `dash`
  sprints where the eyes are under water. With the head out, bobbing on top avoids most of the push.
- `Terrain.FLOWS` and the three bits of `COURSE` tell `RouteSearch` which way water runs; `Costs.upstream` prices
  swimming against it. Going with it is not counted as a gain. In a `Sketch`, `>` and `<` are running water.
- A course with real currents has to place its water with `setBlockAndUpdate` and wait for it to run; see `sea`
  in `NavigatorGameTest`.
- **Tasks within tasks and screens**: `GrindSmeltTask` and `GrindCraftTask` get a lost station back through a
  nested `reopen` task, which may open screens of its own, such as the table a new furnace is made at. While
  there is one, the outer task must not call `closeOwnedStationMenu()`: it closed the table as soon as it was open.
  And once the menu is open, `reopen.satisfied()` has to be asked again, because that is what records the
  screen as AutoGrind's. Left out, nobody closes it, and the next task waits for the player to.
- Coal spent in a furnace that is gone is not in the new one. `GrindSmeltTask` looks at whether the furnace is lit.

## 2.2.00 (2026-12-24)

Seven things the owner asked for in one go, on top of 2.1.00: crystal PvP, elytra travel, base hunting,
schematics, more pathfinder commands, AutoGrind past diamond, and Addon API 2.

- **Explosions** (`services/combat`): `BlastMath` is pure and unit tested, `Blasts` reads the world.
  Difficulty scaling applies to players only and always. `NewModulesGameTest` compares it with real damage.
- **Flight** (`services/nav`): `Glider`, `Pilot`, `AirSearch`, `SearchPattern` are pure; change them with
  `PilotTest`, then `FlightGameTest`. Climbing on a swing costs no rocket; that is why one lasts so long.
- **Errands** is the place for a new long job of the navigator. One at a time, and it yields to anybody
  else who starts to travel. `ChestRun` is how anything takes from or puts into chests.
- **Builder** (`services/builder`): never teach it about a kind of block. `Placing` asks the item. A click
  once chosen is kept: sneaking lowers the eyes, and choosing anew every tick went back and forth for ever.
  The package is not called `build` because `.gitignore` leaves out every folder of that name.
- **Block states in files**: 26.4 writes `id`/`properties`, everything before `Name`/`Properties`. `Site.state`
  gives the data fixer both.
- **Xray** hooks `Block.shouldRenderFace` and `BlockModelLighter$Cache`, because Fabric's renderer replaces
  `ModelBlockRenderer` and a mixin there compiles, applies and does nothing.
- **Hands.visible** goes by a block's shape. By its cell, a shut door is invisible from behind.
- **Addons**: `AddonLoader.Registrar` is the whole surface. Extend `FixtureAddon` along with it;
  `ExternalAddonGameTest` can only read what the fixture says out loud.
- `NetherCampaignGameTest` starts at diamond and runs the portal, debris, bastion and smithing, without
  monsters: 10,076 ticks, no deaths. `-Dagalarhack.nether=normal` adds them and is a gamble; `bastion` skips
  the debris. `survival diamond` from iron gear was run once by hand, with monsters: 17,602 ticks, no deaths.
- **GrindGuard** fights from a column of three blocks whatever wins on the ground. Up there the enemy below is
  out of sight and must still count, and no column goes up over a cliff while something shoots.
- When a run stands still and the log says nothing, look into the client: `jcmd <pid> GC.heap_dump`, and read
  the fields of the task. Two standstills were found that way, and neither would have been by reading.
- Between scenarios in one client, settings and kept chunks survive. Wait for what a scenario needs, and set
  every setting it depends on; a count of ticks fails as soon as the machine is busy.
  So does what a scenario did to the ground around it: grass a bed had set on fire gave light for minutes and
  kept AutoTorch from placing anything. Put what was seen into the failure message before guessing.
- `EntityTypes.X.spawn` rolls dice: one zombie or husk in twenty is a baby. Where size matters, `setBaby(false)`.
- Farmland is 15/16 high. Whoever stands on it counts as one cell down, and what lies on its rim one cell up:
  go for things with `Goal.lying`. Water beside farmland is expensive for routes, because climbing out tramples it.

**Not covered by a test**: binds and click counters on real mouse buttons, third-party servers and their
anti-cheats, and a whole `survival max` from bare hands, which takes hours. Of it, the full set of netherite
armour and the enchanting at the end have only been tested piece by piece.

## 2.1.00 (2026-12-24)

Minecraft 26.4.1, a new interface, 37 modules and our own pathfinder, in one release at the owner's
request. Sections below this one describe 26.2 and Baritone where they mention them; this one wins.

**Porting traps from 26.2 to 26.4 that compile and are wrong**
- 26.3 replaced GLFW with SDL. Keys are scancodes, mouse buttons are left 1, middle 2, right 3, and
  modifier bits differ. `input/LegacyKeys` is the conversion table; binds are stored by name
  (`KeyChord`), and a bare number in a file is an old GLFW code. Never pass scancodes 1-3 to
  `InputConstants.Type.KEYBOARD.getOrCreate`: it takes over the name of the real 1 key.
- `LocalPlayer.swing` no longer tells the server. `MeleeSwing` sends `ServerboundPunchPacket` too.
- `blocksMotion()` is a tag now (`BlockPresence`), and overlays take `LevelSubmitContext`.
- Headless runs need `SDL_VIDEO_FORCE_EGL=1` and EGL; Vulkan is tried first and OpenGL is the fallback.

**Interface** (`ui/`)
- `ClientUiTheme` derives every colour from a theme's seven. `PixelShapes`, `Box` and
  `ui/components` draw everything; no screen uses a vanilla widget texture.
- Two menus over the same `ModuleRows`: `ClickGuiScreen` (window) and `PanelsGuiScreen` (columns). A third, Split, went in
  2.7.00. `MenuService` remembers which, in `agalarhack-menu.json`.
- `KeyCapture` is the one place a key is captured, inline; every screen offers it input first.

**Travelling** (`services/nav`, described in docs/FOUNDATION_SERVICES.md)
- Baritone and its bridge are gone. `Navigator` (one owner at a time) and `Harvester` replace it;
  `GrindTravel` is the adapter AutoGrind tasks see and `g.autoTravel` the switch (`.grind travel`).
- `RouteSearch` is pure: write a `Sketch` in a unit test before touching a move. Then give it a course in
  `NavigatorGameTest`, and run `JourneyGameTest` for anything that changes costs.
- Everything that digs from a tick handler goes through `BlockDigging`, or vanilla aborts the dig on the
  server every tick.

**AutoGrind** (docs/AUTOGRIND.md)
- `GrindExecutor.tick` asks in this order: `GrindRevival` (dead or fetching), `GrindGuard` (threat or low
  health), `SurvivalTasks.maintain` (hunger, room), and only then the task runner. Each says what it is
  doing through `currentTask()`.
- A paused run is retried from `tryAgain()`; `hold()` is the player's own pause and is not.
- After a death `planAgain()` builds the whole plan anew. Tasks must therefore judge what is done from the
  world and the inventory, never from what they remember having done.
- `WildCampaignGameTest` starts bare-handed in a generated world and touches nothing. Run a whole
  campaign with `-Dagalarhack.campaign=survival+iron -Dagalarhack.campaignTicks=60000`; it shows what no
  built scene does.

**Modules**
- A new module needs: registration in `ModuleManager`, a Turkish description in `tr_tr.json`, a scenario
  in `NewModulesGameTest` (or `markExperimental()`), and a rerun of `ModuleDocsTest`, which rewrites
  docs/MODULES.md. The tests say which one is missing.
- A module that watches a key from its tick sees a press after the game has acted on it. AirJump spent its
  extra jump on take-off that way.

**Not covered by a test**: binds and click counters on real mouse buttons (the harness cannot press
them through SDL), and what third-party servers and anti-cheats make of any of this.


## Earlier — optimization batch (2026-10-07)

- Branch `ccr-5681ba59-e5pne2` extends main `4da9bb5` (26.2.7). PR #13 (optional AutoGrind HUD) was
  closed at the owner's request; its branch is kept. The phased plan is in
  [docs/GELISTIRME_PLANI.md](docs/GELISTIRME_PLANI.md) (Turkish).
- Correctness: `AgalarHackClient.VERSION` was a literal still reading 26.2.5; it now comes from mod
  metadata. Info, Target HUD and Movement Stats report their drawn size to the HUD editor instead of
  fixed guesses, so outlines, snapping and overlap warnings match what is drawn.
- Per-frame allocation removed: `HudLayoutManager.get` no longer copies every default per call,
  `HudRegistry.ids` caches draw order (rebuilt when any z-order differs), `ServiceRegistry.require`
  is a plain lookup, the Module List rainbow allocates nothing, ESP style is resolved once per pass,
  and StorageESP/BlockESP overlay loops read their settings once.
- `FriendManager` is keyed by trimmed lower-case name; `StableIds` caches block and item id strings
  for the scanners, overlays, ItemESP and InventoryCleaner.
- `SharedEntityWalk`: EntityESP, Tracers, Nametags, ItemESP and ProjectileESP now subscribe to one
  entity walk per tick through `ScannerService`, so an entity costs one budget unit however many
  overlays look at it. Ranges, caps, filters, world-replacement emptying and the 4096 cap are
  unchanged; a throwing filter or sink disables only its own module. `ModuleBehaviourGameTest`
  `sharedEntityWalk` checks the scanner counter over 300 entities with all five overlays on.
- `HudLayoutManager(Path)` and `FriendManager(Path)` constructors exist for tests; production uses the
  Fabric config directory as before.
- Versioning is now **2.x.yy** (x = major, yy = two-digit minor update, 00-99); this batch is
  `2.0.00`, the first release under it. `build.gradle` rejects any other `mod_version`.
  `fabric.mod.json` carries the raw string in `agalarhack:version`, because Fabric's parsed version
  drops the leading zero (2.0.01 -> 2.0.1); `ModuleLifecycleGameTest` checks the displayed value.
  The Minecraft target (26.2) is independent of this number.
- Not done (see the plan): Trajectories per-step entity queries (measure first), splitting
  `GrindExecutor` and `WorldOverlayRenderer`, import clean-up.
- 2.0.01 (release process): CI reads the version, prints its CHANGELOG.md section with
  `tools/release_notes.py` (failing when it is missing) and checks for a `v<version>` tag before the
  build. `main` publishes only an unreleased version, tagged `v2.x.yy` on the built commit with the
  changelog as notes; `release.yml` is gone. The release name keeps `Agalar Hack v<version>+<sha>`
  because `GitHubUpdateChecker` parses it.
- 2.0.02: PlayerAlerts and SessionTimer are verified in game, leaving no UNTESTED modules.
  `ModuleBehaviourGameTest.playerAlerts` spawns a Fabric `FakePlayer`: tab-list info is broadcast
  first, then it is added to the server level, so the client receives a real player; the entity
  goes before the tab-list entry on the way out. `sessionTimer` compares the clock with measured
  time. `Module.getChord` caches the parsed chord until the keybind or modifier setting changes.
- 2.0.03: `ui/WorldOverlayRenderer` is gone. Overlays live in `ui/overlay`: `WorldOverlay<M>` (one
  per module: `active`, `submitLabels`, `drawLines`), the `EntityOverlays`/`BlockOverlays`/
  `PathOverlays` families, `OverlayDraw` primitives and the `WorldOverlays` dispatcher whose list
  order is the draw order (pinned by `WorldOverlaysTest`). `ViewCullingTest` scans the whole
  package. Bodies were moved verbatim.
- 2.0.04: AutoGrind's step classes are top-level in `services`: `GrindGatherTask`,
  `GrindOffhandTask`, `GrindPlaceStationTask`, `GrindOpenStationTask`, `GrindCraftTask` and
  `GrindSmeltTask`. Each holds `GrindExecutor g` and reaches shared state as `g.x`, the pattern
  `SurvivalTasks` already used; the members they need are package-private. `GrindExecutor` keeps
  planning, travel, stations, aiming and inventory helpers.
- 2.0.05: the executor's travel, station and reach helpers are collaborators held in final fields:
  `g.travel` (`GrindTravel`: Baritone goals, owned mining, stall detection, `movementProblem`),
  `g.stations` (`GrindStations`: table/furnace positions and the station menu AutoGrind opened) and
  `g.reach` (`GrindReach`: reach, line of sight, aiming, nearby-block lookup). `GrindExecutor` keeps
  lifecycle, plan building, campaign state and the inventory helpers.
- 2.0.06: the inventory helpers are `g.items` (`GrindItems`: `count`, `carried`,
  `planningInventory`, hotbar/tool preparation, crafting-grid clicks); the static stack tests
  (`countStack`, `usable`, `validTool`) are `GrindItems.x`. `GrindExecutor` keeps lifecycle, plan
  building and campaign state.
- 2.0.06 (D2): `g.storage` (`GrindStorage`) holds the campaign's storage chests (was the executor's
  `survivalStorage` and `SurvivalTasks.storageChests`) and a ledger of what AutoGrind last saw in each
  (`observe`, called whenever `StorageTask` or `WithdrawTask` has one open; named, enchanted and
  unusable stacks are left out). `ItemGoalTask` asks `worthVisiting` before each fresh plan: only
  when `CraftingPlan` has a GATHER step, only chests in range, unknown chests once. `WithdrawTask`
  recomputes `GrindWithdrawal.plan` (pure, top-down: carried, then stored, then ingredients) from
  live contents after opening, skips unreachable chests, and has its own 2,400-tick budget because
  its goal ticks it directly. `EnchantTask`'s XP coal sets `useStorage = false`.
- 2.0.07 (D3): `startSurvival` in a new world (or after a no-plot pause that was not resumed) calls
  `GrindPlot.choose` (pure) over `SurvivalBlueprint.footprint(tier)` with a cached `LoadedTerrain`
  that reads each column's top non-replaceable block in feet-10..feet+8 once. The default corner is
  tried first. No plot: the base is the default corner, `provisionalBase` is set, and the runner is
  paused with a "No clear, level spot" reason; `resume()` clears the flag, a restart searches again.
  Structure offsets (`PORTAL_X`, `ENCHANTING_X/Z`) and the enchanting layout now live in
  `SurvivalBlueprint` so the footprint and the tasks cannot drift apart.
- 2.0.08 (D4): `HuntTask.search()` runs when no matching animal is within `SIGHT` (64). With
  Baritone it walks `LOOKOUTS` (16 points on rings of 48 and 96 around `searchOrigin`) through the new
  `GrindTravel.moveToColumn` (a GoalXZ with the same ownership, cancellation and stall rules as
  `moveNear`); arrival is within 3 blocks, an unreachable lookout is skipped and logged, and after the
  last one it pauses and forgets the origin so a resume starts a new round. Without Baritone the old
  pause text is unchanged. `BaritoneCampaignGameTest.huntBeyondSight` covers it.
- 2.0.09: `OverlayTimings.Frame` takes `addLabels`/`addLines` instead of `add`; the store records
  the total as before and each pass as "`<overlay> labels`"/"`<overlay> lines`" in a second
  `ModuleTimings` read by `slowestParts`. ESP's label and box passes take the frame's `ViewCulling`:
  a label is skipped when its target's box grown by `LABEL_SPREAD` (2) sideways and `LABEL_REACH`
  (1) up is out of view, a box when its own inflated box is; tracers are never culled. Counts of the
  last frame are in `EntityOverlays.esp*Drawn` and public through `WorldOverlays.lastEspDrawn()`.
  `OverlayDraw.appendTenths` replaces `%.1f` and defers to `String.format` near a tie, for negative
  values (sign bit, so `-0.0` too), above 1e6 and for non-finite values. Keep `Entity.distanceTo`:
  it computes in float, so `sqrt(distanceToSqr)` is not the same number. A box writer computing
  normals once per axis was measured and dropped (no gain; the cost is the vertex writes).
- Measuring overlays locally: the suite reaches the overlay scenario after about eight minutes.
  For a quicker A/B, a throwaway game test entrypoint that builds the same 300-stand scene and logs
  `slowest`/`slowestParts` over several full 120-frame windows, swapped in through an init script
  that rewrites `fabric-client-gametest` in `processGametestResources` (as the Baritone property
  does), runs in about a minute. Single 20-frame readings in the suite vary by about 20% run to run.
- 2.0.10: `ModuleBehaviourGameTest.crowdBudgets` runs after `sharedEntityWalk` at `sceneBase + (0, 0, 520)`:
  twelve diamond ores west of the player, `blockScanWhile` restarts BlockESP and samples
  `ScannerService.lastUsage()`/`lastElapsedNanos()` every tick until all are found. Stands come from
  `spawnStands(corner, count, width, height)`; they are stacked because the client does not track
  armor stands ~90 blocks out, and spread over 5,000 positions about 800 never arrived. The
  "true nearest" count past the cap is logged, not asserted (0 of 256 with the nearest arriving
  last). `SharedEntityWalk` walks `entitiesForRendering()`, which is arrival order.
- 2.0.10: `HuntTask`'s drop phase walks to the nearest `ItemEntity` of the hunted item within
  `LOOT_RADIUS` (6) of the death spot, falling back to the spot once none is left. Before, it stood
  on the spot for 40 ticks and dropped the phase; scattered drops two or three blocks away were left
  behind and `huntBeyondSight` failed about half the time (diagnosed with a per-100-tick state log in
  the test loop: the cow died at t~450, the hunt resumed its lookouts with 0 beef). The scenario also
  heals, feeds and empties the inventory first, because `SurvivalTasks.maintain()`, which gates every
  hunt tick there, pauses on health <= 6, hunger without food or fewer than two free slots.
- 2.0.11 (E5): `ScannerService.offerEntityWalk` passes `NearestFirstOrder.of(...)` instead of the
  render-list iterator when `level.getEntityCount()` exceeds `SharedEntityWalk.maximumObservations()`.
  The order is a counting sort over 256 equal bands of the squared range, using the furthest
  subscriber's range (`SharedEntityWalk.maximumRange()`); entities beyond it are dropped before the
  walk. `crowdBudgets` now asserts 256 of the true nearest 256 past the cap.
- 2.0.13 (E3, D5): CI sets `AGALARHACK_ACCEPT_SERVER_EULA=true` on the `Client game tests` step
  (owner accepted the EULA on 2026-10-10). `DedicatedServerGameTest.equipsOverALaggyConnection`
  adds an outbound-delay Netty handler at the head of the client channel (reached by reflection on
  `Connection.channel`, fine on named mappings); its held-packet count is the control. Locally the
  dedicated server starts in about 30 s with `-PacceptServerEula=true`. D5 is closed as a limit.
- 2.0.12 (E2): `VisualAcceptanceGameTest` (own world, entrypoint before `DedicatedServerGameTest`).
  Themes are applied with `ThemeService.preview` and GUI scales with `options.guiScale().set` plus
  `resizeGui()`; both are restored. The ESP projection uses `gameRenderer.mainCamera()` position and
  `getFov()`, facing yaw 0 (screen right = world -x). F1 in 26.2 is `gui.hud.toggle()`/`isHidden()`,
  not an `Options` field. `Hud.lastFaceBounds()` reports the face patch in HUD coordinates (times
  `HUD_LAYOUT.scale()` and the window GUI scale for pixels). Screenshots are named
  `NNNN_visual-*.png` by Fabric's counter. To run only this test locally, rewrite the
  `fabric-client-gametest` entrypoint in `processGametestResources` with an init script.
- 2.0.10 (C3 closed): Trajectories measured with the throwaway bench (snowball, 300-stand scene):
  ~45 us open field, 20-28 us into the crowd, 70-80 us straight up with 300 steps. No rewrite.
- Windows: `docs/MODULES.md` is pinned to LF in `.gitattributes`. The production addon test hardcodes
  `useXVFB = true`; locally, an init script setting it to false on the `productionAddon*` tasks runs
  it in a real window. Baritone in `build/run/clientGameTest/mods` breaks the regular suite, which
  asserts Baritone is absent; the acceptance run supplies its own pinned jar.
- 2.0.05: `OverlayTimings` is the frame-based counterpart of `ModuleTimings` (a `ModuleTimings` with
  a 120-frame window and 180-frame expiry). `WorldOverlays.collect` opens a frame each time it runs,
  which also closes the previous one; an overlay's labels and deferred lines add into one slot, so
  each drawn overlay is one sample per frame, committed a frame late. `ModuleTimingsHud` shows the top
  three under the module rows. `ModuleBehaviourGameTest.overlayFrameCost` runs inside the shared
  entity walk scenario.
- The 2.1.00 major plan is in [docs/MAJOR_GELISTIRME_PLANI.md](docs/MAJOR_GELISTIRME_PLANI.md)
  (Turkish): release-process fixes first (main currently publishes a release on every push, so an
  unbumped version repeats), then Addon API 2, the render and GrindExecutor splits, AutoGrind
  storage withdrawal and plot finding, and clearing the two UNTESTED badges.
- Local validation used Java 25 (Temurin) and the system Xvfb; consult CI for commit-specific results.

## PREVIOUS CHECKPOINT — AutoGrind continuation (2026-09-30)

- Base main was `468fa2ec1b63569f2a9ec793e4300cb36bfdd902` (26.2.6), with green full
  [CI 36654528751](https://github.com/MrHakan/Minecraft-Client/actions/runs/36654528751)
  and its matching stable release. The survival campaign implementation is retained.
- PR #9's shared services remain the architecture. Main is the authorized publication branch;
  PR #13 (optional AutoGrind HUD) is still separate and has not been merged or modified here.
- Version 26.2.7 adds unloaded-base approach/refinement, bounded stalled-travel pauses,
  replacement custom-goal ownership, installed-Baritone tool checks and consistent near-broken
  equipment counting. Resource plans can rebuild tools instead of treating a one-use tool as stock.
- Campaign inventory pressure uses the existing `TaskRunner` and `InventoryService` to visit
  already-built Overworld storage (retained across same-world restarts), preserve current and unfinished campaign ingredients, merge
  chest stacks and store obsolete unenchanted gear. Named/enchanted gear stays carried. Before
  storage exists, in the Nether, or if protected supplies/capacity prevent freeing two slots,
  the campaign pauses for manual inventory intervention. Stored supplies are not withdrawn.
- `tools/test-baritone.sh` installs only into the test runtime: upstream Fabric Baritone 1.19.0
  explicitly targets Minecraft 26.2, and its jar is SHA-256 pinned. Its separate entrypoint tests
  384-block travel, actual remote iron/diamond mining, mid-goal pickaxe rebuilding,
  an unloaded-base return, intact-room door/chest
  access, inventory accounting and preservation of a player replacement goal. Default client
  tests still check Baritone absence. Upstream non-daemon cache workers trigger the 26.2 shutdown
  watchdog; the fixture closes its pinned executor after world close. That cleanup is test-only
  and does not certify normal installed-Baritone shutdown. CI requires both before its stable-release step.
- Unit build, full regular client suite, focused survival recheck, production addon
  install/restart/removal, checksum-pinned real-Baritone gameplay plus clean fixture exit, and four inventory
  old-behaviour regression controls passed locally. The expanded
  unit suite contains 871 tests. Consult live main CI and release metadata for commit-specific
  publication results rather than treating this note as an exact-commit CI certificate.
- These fixtures do not prove a random empty-inventory survival world through Netherite and
  enchanting without intervention. The first upgrade template still needs player looting;
  vanilla enchant RNG, loaded-animal hunting, clear building plots, full/unreachable chests and
  server interaction rules retain the documented limits. Dedicated-server EULA tests stay opt-in.
- This worker uses Java 25, a local unpacked Xvfb, proxy/CA settings and a workspace-only Maven
  mirror init script because Maven Central returned 429. Those setup files are not repository changes.

## PREVIOUS CHECKPOINT — superseded by live source (2026-09-23)

Authority order: live source > live tests > latest main-branch CI > generated docs > this checkpoint >
historical records. The chronological record below is retained for context and is not a current TODO
list. Repository `main` is the active branch. PR #9 has merged; older open/draft statements in the
historical record are superseded.

- **Latest green code-bearing run:** [35861603084](https://github.com/MrHakan/Minecraft-Client/actions/runs/35861603084) on `ff226f84650b47bf910a268feabdd22e64d2d4bd`. Java 25 build, **826 unit tests with 0 failures/errors/skips**, all client game tests, runtime mixin verification, inventory regression controls, rolled-log scan and artifacts passed. The production addon install/restart/removal test also passed all three marker checks. This documentation-only reconciliation receives a separate full main-branch CI run.
- **Pull request history:** [PR #9](https://github.com/MrHakan/Minecraft-Client/pull/9) is merged. It is not the current working branch or an open review request.
- **Versions:** Minecraft 26.2, Fabric Loader 0.19.3, Fabric API 0.157.0+26.2, Java 25.
- **Modules:** `docs/MODULES.md` reports 56 built-in modules across six categories, with two `UNTESTED` badges. It is generated from source. Client game tests also load two separate addon fixtures; those do not count as built-in modules.
- **AutoGrind:** planning remains separate from `GrindExecutor`. `.grind <item> [count]` reports the plan; `.grind run log N` executes bounded nearby log gathering. It uses the shared ScannerService budget, RotationService, vanilla game-mode block breaking and inventory-confirmed drop completion. Out-of-reach targets and uncollected drops pause as `NEEDS_MOVEMENT` with coordinates and an honest movement-unavailable message. Stopping and starting again replans against live inventory.
- **AutoGrind evidence:** the full 26.2 client game-test suite passed in run 35861603084. `ModuleBehaviourGameTest.grindExecutesNearbyLogs` covers aiming from a wrong initial view, real block breaking and drop pickup, manual movement/resume, stopping and restarting after a partial amount, and inventory-confirmed completion. A distant-target test verifies the movement-unavailable pause and manual-resume path. Crafting, smelting, other resource executors and AutoGrind pathfinding remain unsupported; no compatible installed Baritone JAR is claimed.
- **NoFall and Jesus:** NoFall waits for predicted collision with a real support surface and sends at most one grounded-status packet per fall; its description states that servers may still apply damage. Jesus derives its water target from the live fluid surface and keeps the separate lava lift. `RemainingSafetyGameTest` measures integrated-server fall damage against a normal-fall control and checks shallow/deep water surface behavior. These tests passed in run 35861603084; this does not establish broad multiplayer or anti-cheat acceptance.
- **Production-like addon test:** run 35861603084 launched the built client `jar` with a separately packaged addon fixture in an isolated mods directory, saved addon and NoFall settings, restarted with the addon still installed, then removed it and verified the base config still loaded. All three marker checks passed. The fixture observes Fabric's client-started event before the first tick, avoiding the slow title-screen blur render on software OpenGL. Missing-dependency loader messaging remains manual.
- **Other release evidence:** CI runs four inventory regression controls, Java 25 build and unit tests, generated documentation, runtime mixin verification, full client game tests, production addon install/restart/removal, and a rolled-log failure scan. Dedicated-server tests remain opt-in behind the EULA flag and are not coverage unless explicitly run.
- **Remaining manual acceptance:** visual checks at GUI scales/themes, natural fishing, latency/contention in multiplayer, dedicated-server behavior, missing-addon-dependency messaging, and Baritone behavior only if a verified compatible 26.2 JAR is available. Packet flooding, hidden rotation and server-authoritative claims remain excluded.
- **Local toolchain:** this workspace has Java 17 and cannot reach the Gradle distribution download, so Java 25 validation relies on GitHub Actions.

### Current release-validation focus

1. Confirm the full CI run for this documentation-only reconciliation is green; then resume the existing six-hour maintenance automation without changing its schedule.
2. If a compatible Baritone 26.2 JAR is installed, test `.goto`, `.goto stop`, `.grind run` completion/cancellation and zero public-chat leakage.
3. Exercise natural fishing and inventory automation with latency/full-inventory contention.
4. Manually inspect TargetHUD face/hat compositing, ESP/nametag geometry, waypoint beams, trajectories, rainbow phase, HUD scale and light/AMOLED/high-contrast themes. Keep dedicated-server tests opt-in; do not accept the EULA on the owner's behalf.

### Historical development record

The chronological records below are retained for future agents. They may contain superseded counts,
recommendations and missing-feature statements; consult live source and tests before acting.


### Previous checkpoint context — superseded on 2026-09-14

Claude's PR reports **42 defects closed** in the preceding adversarial review. That is the prior
review's classification, not 42 newly reproduced failures in this continuation. The delta includes
inventory scoring and per-plan pacing; in-flight automation state; target switching; reachable
warning hysteresis; scanner ceilings and chunk reuse; Unicode matching; scoped waypoint lookup and
explicit all-dimension deletion; Flight player replacement; Freecam direction/interpolation; movement
interactions; BaseFinder clustering and reporting. Preserve those implementations.

`ProfileBindingGameTest` now exercises real Overworld → Nether → Overworld → Nether changes and
profile rename/delete maintenance. It does **not** establish dedicated-server binding precedence or
partial-profile isolation. `InventoryContentionGameTest` verifies conservation and empty cursors after
an external mid-plan inventory edit, with a no-transfer accounting control; it does **not** promise
an exact placement after arbitrary peer edits. Player-face tests pin vanilla UV constants and source
geometry, not the rendered appearance.

The swallowed-error scan includes current-run rolled/gzip logs and requires the known broken-addon
failure to be found. Never go back to scanning only `latest.log`, or accepting an empty scan.

### AutoGrind status — plan only

Read `docs/AUTOGRIND.md`. `TaskRunner`, `CraftingPlan`, `GrindBook` and `.grind <item> [count]` exist.
The command plans against the real inventory; it does not walk, mine, craft or pathfind. Keep already-
satisfied task skipping, task budgets, deterministic ingredient order, aggregate quantities, leftovers,
item-count output and furnace-load fuel accounting. No compatible Baritone 26.2 jar was inspected in
this continuation; no bridge extension or installed-success claim is made.

The delta sanity check reproduced an ordering defect with held stock. In
[CI 219](https://github.com/MrHakan/Minecraft-Client/actions/runs/34752359986), production source was
still identical to `dc24bfa`: 774 unit tests ran, only the two new executable-plan tests failed.
The archived XML reports eight planks requiring two logs when only one exists at that step, and a
shared-parent craft requiring two ore when only one exists. The build failed on those assertions;
client game tests did not run in that red control run.

The correction keeps the quantity tally and emits the completed graph in dependency order. No
append-and-merge algorithm, changed recipes, executor or Minecraft API was introduced. Each planned
node is emitted once; sets bound repeat visits to the finite plan, and cycles are refused. Four
inventory regression controls and all existing game scenarios remain unchanged. Full corrected CI
220 passed, including both new tests; its archived XML was independently parsed. The local worker
has no JDK 25, so these are Actions observations, not claimed local runs. The documentation-only
follow-up receives its own full PR CI; the live PR records that result without another self-referential
documentation commit. CI 218 on the inherited `dc24bfa` baseline also passed (772 tests).

Continuation commits: `bf30949` reconciles the stale checkpoint; `08fe7c4` adds the two failing
regressions; `c75c59b` corrects dependency ordering; this final evidence commit records the red/green
results. No gameplay module, schema, settings, rendering API or ownership policy changed.

### Previous remaining scope and explicit decisions — historical

- **Waypoint persistence feedback:** mutation methods intentionally report an in-memory change;
  their `save()` result is ignored by per-operation success text. A failed save can still be labelled
  "Saved". Preserve corrupt files and avoid retrying a destructive operation to fix its message.
- **AutoAccept:** current code has no save transaction or retained confirmation token. Its local
  reply/cooldown is not a server acknowledgement; do not invent a failed-save state machine here.
- **NoFall:** literal once-per-fall ground report versus the name's broader promise remains a product
  decision; no packet spam. **Jesus:** water-surface-relative behaviour remains a design task.
- **Parkour:** fence/wall collision geometry still needs a real scenario before redesigning the probe.
- **BlockESP:** cap recovery needs bounded invalidation, not continuous rescanning. Keep shared budgets.
- **Notifications:** HUD placement owns the edited position; do not force the default corner over it.
- **Baritone:** modifier/accessibility suspicion needs an actual compatible jar, not guessed reflection.
- **Manual acceptance stays with the owner:** rendered face/skin overlay, ESP/nametag alignment,
  beams, frustum edges, trajectory/potion/XP landing, themes and GUI/HUD scales; production remapped
  addon installation, mods-folder discovery, restart/keybind persistence/removal/missing dependency;
  natural fishing bites, installed Baritone and latency/peer traffic.
- Dedicated-server harness exists and remains **opt-in**. Do not accept its EULA or count its three
  skipped checks without explicit owner authorization. Turkish setting-description work remains
  cancelled; retain the 53 translated module descriptions.

Keep PlayerInputOverrides/KeyboardInput TAIL, physical-use preservation, per-tick click budget,
carried-stack recovery, total HUD placement, `.look` cleanup, client-thread service access, narrow
26.2 mixins and Fabric-entrypoint addon loading. This pass reviews the new delta, not the full 32k-line
PR from scratch. Subsequent findings and CI evidence belong above this divider.

## Historical development record


### Checkpoint recorded 2026-09-12 — superseded

Read this section first. Everything under **Historical development record** is chronological history:
its percentages, TODOs, UNTESTED lists and claims about absent runtime tests are NOT current instructions.
Authority: current source > current tests > live PR description > latest handover notes > generated docs.

- **PR:** [#9](https://github.com/MrHakan/Minecraft-Client/pull/9), open/draft; continue
  `codex/foundation-services-26.2`. Do not merge, force-push or open a duplicate PR.
- **Verified implementation head:** `86c76269ce40f7693166b23d1c72b180f41d4a7b` on 2026-09-12.
  This evidence-only documentation commit follows it; fetch PR #9 for the live head and its CI.
  Both Astra's `5b69fc2` and the subsequent nine-commit continuation are ancestors.
  **Main:** `19f83ab888a55d9b459f84fbae27dffe39036f71`. Only #9 was open at every check.
  205 commits against main at the verified implementation head (206 with this evidence checkpoint). Re-fetch before publishing: two sessions have pushed to this branch,
  so never assume the head in a handover note is current.
- **Version:** Minecraft 26.2, Loader 0.19.3, Fabric API 0.157.0+26.2, Java 25.
- **Modules:** 53 built-ins, 0 UNTESTED; 22 baseline exemptions plus 31 behaviour-mapped modules.
  The runtime lifecycle log says **55**: two test addons each register one module - the in-tree
  game-test addon and the external packaging fixture - and neither ships. It said 54 before the
  external fixture existed. A zero badge count does not prove every baseline module has a dedicated
  behaviour scenario.
- **Unit suite:** **711 executed**, 0 failures, 0 errors, 0 skipped, read from the JUnit XML by
  `tools/summarize-tests.py` rather than counted from source. CI reports the same totals.
- **Behaviour suite:** **41 grouped scenario checks across eight game-test entrypoints**: 37
  direct scenario calls in `ModuleBehaviourGameTest` (excluding the two `quietFrames` setup calls), Astra's three
  acceptance scenarios (inventory interruption, real Nether transition, disconnect), and external
  addon packaging, plus this continuation's mid-plan inventory contention and profile dimension
  bindings: **43 grouped checks across ten entrypoints**. This groups SafeWalk/Parkour and
  Tracers/Nametags; it is not a count of individual assertions or log lines. **Three further dedicated-server checks are NOT in that count** because they are
  off by default - see below. No existing scenario or experimental-flag mapping has been removed or
  renamed by either continuation.
- **Observed CI:** run **205** ([34708097645](https://github.com/MrHakan/Minecraft-Client/actions/runs/34708097645))
  **succeeded on `86c7626`**, the latest implementation commit. Archived JUnit XML re-counted:
  709 tests, 0 failures/errors/skips across 98 suites; 27 tests in the container controller suite.
  All four old-behaviour control assertions failed as required before restoring source; then the
  full build, generated docs, 171 screens, 55-module lifecycle, grouped behaviour/acceptance checks,
  external fixture jars, six mixin target checks and artifact creation passed. The three gated
  dedicated-server checks explicitly skipped; no deprecated-API note appeared.
  Baseline run **204** ([34707128634](https://github.com/MrHakan/Minecraft-Client/actions/runs/34707128634))
  succeeded on the initially inspected `e380412` head. Its archived 98 JUnit XML files were downloaded and
  re-counted: 705 tests, zero failures/errors/skips. Run 203 was superseded, not failed. Run **202** ([34706598196](https://github.com/MrHakan/Minecraft-Client/actions/runs/34706598196))
  succeeded on `8a27ed4`, the previous continuation's last code commit. Run **201** on
  `d47d690` **failed** - see the AutoFish note below - and runs 199 and 200 succeeded on `d86db4c`
  and `1e0c00f`; Astra's run **198** succeeded on `5b69fc2`. These ran the inventory
  regression control, the JDK 25 build, the unit suite with XML totals, the headless client game
  tests, the runtime mixin check and artifact creation. Default CI is **client plus
  integrated-server** evidence; the dedicated-server scenarios are opt-in and were **not** part of
  these default runs. Re-read CI for the current head before quoting a result.
- **Roadmap estimate:** roughly **80–85% of the useful original feature scope**, based on re-reading
  implementation and remaining requested depth across the 87 items. This is a qualitative estimate,
  not measured effort, an average of old percentages, or a release-readiness score. Some whole systems
  are implemented with deliberately narrower interfaces/presentation. Acceptance is tracked separately.

### What is now established

Shared event/service architecture, inventory scoring/leases/container transfers, target/rotation
arbitration, input overrides, bounded scanners/chunk cache, projectile simulator, most utility/world/
combat/social modules, profile selections/diffs/bindings, themes/HUD history/scale/accessibility,
Fabric-entrypoint addons, optional reflective Baritone, and English/Turkish localization infrastructure
exist in current code. Do not recreate them. `docs/MODULES.md` is generated; do not hand-edit it.

Preserve the KeyboardInput TAIL override, per-tick use pulses with physical-input preservation,
total/default-safe HUD placement, `.look` transition cleanup, and narrow client mixins. Netty hooks
must not access client registries/world state. Addon API v1 is provisional and intentionally small;
never replace Fabric entrypoints with a folder scanner/class loader.

### Acceptance and remaining scope

1. External addon packaging: **partly closed.** Two genuinely separate jars are now built by
   `addonFixtureJar`/`brokenAddonFixtureJar` and installed in the game-test client, and
   `ExternalAddonGameTest` asserts jar-origin loading, registration, settings application, module and
   command collision refusal, and containment of a throwing addon. **Still manual:** intermediary
   remapping of a production jar, discovery from a `mods/` folder, persistence across a restart, and
   the loader-level failure when Agalar Hack is absent - one client launch cannot show the last two.
2. Real dimension/player/reconnect transitions; adversarial container cursor/full-inventory/screen
   interruption and ownership. This continuation prioritizes a concrete release/recovery defect
   found during independent review, with real client scenarios rather than synthetic event posts.
3. Dedicated server: **available but off by default.** `DedicatedServerGameTest` starts a real
   server and connects to it, and passes locally with `-PacceptServerEula=true`; it is skipped in CI
   because accepting Minecraft's EULA in automation is the owner's decision. Network *latency*,
   contention and peer traffic are not covered by it at all. Real fishing bites, AutoAccept
   trust/cooldown and an installed Baritone success path remain untested.
4. Visual correctness: TargetHUD face, depth-tested ESP placement/colours, nametags, frustum edges,
   waypoint beams, trajectory landing and potion/XP arcs, HUD/GUI scales and theme contrast.
   Changed pixels prove rendering activity, not correct appearance.
5. Remaining worthwhile depth: optional ESP presentations, legacy HUD bounds, additional suffixes
   and cache consumers where measured value warrants them. **Turkish setting-description work was
   cancelled by the owner; do not restart it.** Keep the 53 translated module descriptions.
   Cosmetic modes rank below correctness.

Deliberate omissions: flooding/crashes/malformed packets/dupes/bypass presets, hidden rotation,
server-hidden chunk classification, redundant AutoJump/use variants, cloud-required translation.
No claim that every original sub-bullet is implemented. A separate addon template repository is still
pending; earlier environment access claims are historical, so check actual capabilities when needed.

### The dedicated-server scenarios are opt-in, and a skip is not a pass

A dedicated server will not start until Minecraft's server EULA is accepted, and the harness
recreates its run directory every run, so an accepted `eula.txt` cannot be committed - it has to be
written by automation as the test runs. Agreeing to <https://aka.ms/MinecraftEULA> is the repository
owner's decision rather than a test's, so `DedicatedServerGameTest` does nothing unless
`-PacceptServerEula=true` is passed (or `AGALARHACK_ACCEPT_SERVER_EULA=true`, which
`tools/smoke-client.sh` converts into that flag). Without it the scenario logs a warning naming what
it skipped and asserts nothing.

**Do not describe those three checks as coverage unless the flag was set in the run being
described.** Turning it on in `.github/workflows/build.yml` is one line and is the owner's to make.
Verified locally with the flag on: a real dedicated server, a real connection, `Packets 68 in / 69
out per s` - the first time the two `Connection` netty mixins have been observed *counting* rather
than merely verified as applied - AutoArmor equipping with the server's own copy of the player
agreeing, counters reset on disconnect, and a working reconnect. One player on loopback is not a
busy public server: latency, contention and peer traffic remain manual.

Next: profile dimension bindings on the real transition fixture and concrete inventory contention
regressions (peer edits, physical input, pending-action cancellation). Manual visual/release acceptance
belongs to the owner, who plans it in about three weeks; do not displace automated hardening with it.
Dedicated-server CI remains opt-in, without EULA acceptance enabled by this continuation. Keep the
mature behaviour suite intact; splitting its large file must not displace release evidence.

### Current continuation: one container click across competing owners

A focused source review found that atomic SWAP/THROW calls completed their owner immediately,
allowing the same owner or a higher-priority caller to issue a second click in the same tick.
PICKUP deposits and recovery could similarly be followed by an atomic click after release.
This violated the documented one-click-per-tick contract even though each individual plan tick
performed only one click.

- `ContainerTransferController` now keeps a per-tick click budget separate from ownership. Plan,
  recovery, SWAP and THROW consume it; normal release/finish does not replenish it. The inventory
  service's existing tick (before modules) and unconditional world teardown reset it.
- Pending-plan priority preemption, cursor recovery, physical input leases and the underlying
  utility arbiter are preserved. A consumed click cannot be undone by a later urgent request; that
  request retries next tick. No Minecraft API, rendering, game-test scenario or addon API changed.
- Four unit tests cover repeated/priority-preempting atomics, deposit plus release, recovery plus
  teardown, and rejected requests leaving the budget available. CI 205 executed all 709 unit tests
  successfully; the archived XML was downloaded and counted independently.
- The existing regression control now restores both old defects and requires all four named
  assertions (one recovery, three budget regressions) to fail. Fresh-report deletion, the missing
  report guard and exact source restoration remain mandatory. Full build/game tests follow it.
- Local worker has Java 17 runtime only, no `/opt/jdk25`; no local Java 25 or game-run result is
  claimed. Validation came from CI 205 on the exact implementation head; the final documentation
  commit's own CI status is maintained in PR #9. CI 204 remains baseline evidence only.

The review is scoped to inventory sequencing and its composition order, plus reconciliation of
current tests/docs; it is not a new exhaustive audit of all 342 changed files. Peer edits, dedicated
latency, restart persistence and visual correctness remain outside this batch. Roadmap scope estimate
stays 80–85%; fixing a correctness defect is not a new feature-count milestone.

### Earlier hardening continuation: independent audit and acceptance regressions

- Fixed a concrete `ContainerTransferController.release` defect: disabling the owner while a screen
  blocked clicks discarded responsibility for its carried item. Release now drops the remaining plan
  but retains recovery until normal play resumes. `clear()` remains unconditional for world/player teardown.
- Reject invalid PICKUP-plan/SWAP slot IDs before ownership/clicks, including vanilla's negative outside
  window drop sentinel. InventoryService also requires the player's active menu to be its own inventory.
- Three new unit regressions: open-screen release/recovery, teardown cancelling recovery, and bad final
  slot rejection. Source total is now **703**. CI temporarily restores the original release predicate and
  requires the precise regression assertion to fail, restores the source, then runs the full fixed suite.
- `InventoryRecoveryGameTest`: AutoArmor really picks up a diamond helmet, its settings screen opens,
  the module is disabled, recovery waits, screen closes, both server/client cursors empty and exactly one
  helmet remains unequipped. This tests cancellation, not just a successful idle equip.
- `WorldTransitionGameTest`: server command moves the real player to the Nether, then the actual
  connection closes. Before/after observers prove a held look was active immediately before cleanup,
  preventing ordinary arrival/timeout from masquerading as cancellation. Freecam must detach in the
  first world, rebuild in the new one and restore the replacement player. No synthetic WorldChanged or
  Disconnected event is posted. The command's test-only slow aim/budget prevents generation timing noise.
- CI now reports JUnit XML totals and archives them, and clears old transformed-class exports before
  runtime mixin inspection. Existing 36 scenarios, generated-module checks and flag mappings stay intact.
- Full head-matched result is maintained in PR #9. The baseline run above is retained as evidence of
  what was already true before this continuation; it is not used to certify the new scenarios.

Review limits: this was a focused independent review of composition/lifecycle order, inventory transfers,
input/rotation ownership, thread boundaries, registries, bounded discovery, config/docs and existing
coverage. It is not exhaustive proof of 28k added lines. Potential further work: actual one-click-per-tick
coordination across priority-preempting atomic callers, peer inventory changes during transfers, packet
counter scoping across integrated-server connections, broader profile-transition and external addon tests.
Do not claim these follow-ups fixed or dedicated multiplayer tested in this batch.

### Earlier hardening continuation: packaging, a real connection and two deprecations

Built on Astra's `5b69fc2`; nothing of theirs was reverted, and their authority order and
current-state format are kept.

- **Standalone addon packaging** (`b725a9f`). Two fixture addons are compiled against the published
  API and packaged into their own jars, in packages outside `me.mrhakan.agalarhack`, then installed
  in the game-test client. `ExternalAddonGameTest` works entirely from the client's own state.
  Two silent-pass modes are closed: the "loaded from a jar" check first applies the same predicate to
  the client itself, which a dev launch loads from classpath directories, and fails if that also
  looks like a jar; and the swallowed-failure scan exempts the deliberately broken fixture **by mod
  id** while asserting the exemption was used, so a fixture that stopped failing cannot leave the
  containment checks testing nothing. Watched failing with the wiring removed.
- **Dedicated server** (`d86db4c`), opt-in as described above. First observation of the two
  `Connection` netty mixins counting: `Packets 68 in / 69 out per s`.
- **Damage families** (`a4b7809`). `familyOf` decides Smite/Bane weighting from entity-type tags,
  which are server-sent data bound onto registry holders; if that binding were missing the rule would
  answer GENERIC for everything with no exception and no log line, and nothing tested it because
  AutoWeapon's scenario aims at an armour stand. The new `weaponFamilies` scenario classifies a real
  zombie, spider and pig: it passes, so this is new coverage rather than a bug report. With a test
  under it, `EntityType.builtInRegistryHolder()` was replaced by the supported registry call.
- **`BlockPresence`** (`1e0c00f`). Five copies of `BlockState.blocksMotion()` across SpawnESP,
  HoleESP and Parkour now ask through one place. Deliberately **not** migrated: nothing has the same
  meaning (`isCollisionShapeFullBlock` is false for a slab or fence, an empty collision shape misses
  the cobweb and bamboo-sapling exclusions made by name, and vanilla still calls it in its own
  `isSuffocating` predicate), so the deprecation is acknowledged once with the reasoning beside it.
  Behaviour unchanged, evidenced by identical scenario numbers: HoleESP 1.335, SpawnESP 5110,
  Parkour 1.25 blocks. Together with the registry change, `./gradlew build` no longer reports any
  deprecated API use.

- **A local pass is not a CI pass, and this batch proved it.** Run 201 failed on the AutoFish
  scenario after three consecutive local passes of the same code. The cause was real rather than a
  flake: the scenario pushed the bobber down on the server exactly **once**, and the client's own
  hook physics then damp that with water drag and buoyancy, so the module only reels if it samples a
  tick still descending faster than its 0.08 threshold. The run logs the steepest descent the client
  actually saw as **-0.27 b/t**, already well damped from the -0.4 the server set, and a slower
  runner can sample after it decays further. The cue is now applied repeatedly until the module
  reacts - a real bite is a plunge lasting several ticks, which is why the detector suppresses
  repeats at all - and nothing asserted was relaxed. The second half matters more: two different
  failures used to produce the same message, so a run that never delivered a cue read as a module
  bug. The scenario now names which side failed and prints the figure, watched both ways.
  **Lesson for the next agent: do not publish a CI claim from local runs.**

Evidence discipline for this batch: unit tested = 705 executed from JUnit XML; integrated-server
tested = the eight-entrypoint client suite in CI; dedicated-server tested = local only, opt-in,
never in CI; externally packaged = jar-origin loading in the client suite, not a mods/ folder or a
remapped production jar; visually inspected = nothing. Pixel-difference scenarios prove rendering
activity, not appearance.

### Current continuation: bindings, contention and the face

Built on `cb4631c`; nothing from either earlier agent was reverted or rewritten.

- **A real defect in profile bindings** (`8a37964`). Server bindings are rewritten on rename and
  removed on delete; dimension bindings arrived later and were left out of both. Renaming a profile
  left its dimension binding naming a profile that no longer existed, and since an auto-load skips a
  missing profile, the binding silently stopped firing - no error, no log line. Deleting one left the
  same dangling entry, ready to revive if a later profile reused the name. Both are maintained now.
  Watched failing first. `ProfileBindingGameTest` drives real teleports (never a posted
  `WorldChanged`): the first arrival in the Nether is the control, because nothing can be bound there
  until the player has been there, and then each later arrival loads its own bound profile, tracked
  through three distinct marker values so a profile that failed to load cannot look like one that
  loaded and agreed. **Not covered:** server bindings and their precedence, which need
  `mc.getCurrentServer()` and therefore the gated dedicated-server harness.
- **Mid-plan inventory contention** (`763c2a2`). A plan is computed once and executed one click per
  tick; the controller never re-reads the slots it will click. A server-side change landing between
  clicks is now shown to **fail safe**: nothing created, nothing destroyed, both cursors empty, the
  channel handed back. The control - the identical change with nothing running - is what makes that
  verdict mean anything, and it caught three mistakes in the scenario itself before they could be
  published as a dupe-and-destroy bug: `@s` resolves to nothing from the server console, `/item
  replace` destroys whatever occupied the slot, and `Inventory.getContainerSize()` already includes
  the equipment slots so counting those separately double-counts everything worn.
- **The player face** (`d27256d`). `PlayerFace`'s copy of the skin layout was only ever checked
  against itself; it is now tied to 26.2's own `PlayerFaceExtractor` constants, so a release that
  moved the face or hat fails the build. Watched failing with the hat U set to 32, which every
  pre-existing assertion accepts. The blit argument order was verified by reading the 26.2 signature:
  `blit(pipeline, texture, x, y, u, v, width, height, srcWidth, srcHeight, texWidth, texHeight,
  colour)`, and the renderer pairs them correctly - 8x8 sampled, 16x16 drawn.

Evidence discipline: unit tested = 711 executed from JUnit XML; integrated-server tested = the
ten-entrypoint client suite; dedicated-server tested = nothing in this batch, the gate stayed off;
externally packaged = unchanged from the previous continuation; visually inspected = nothing. The
face work narrows manual item 5 to appearance only - position on the card, hat transparency and the
slim model still need eyes on a screen.

## Historical development record

> All sections below predate the authoritative checkpoint above. Earlier estimates and recommended
> batches are preserved for provenance, not instructions to reimplement completed features.

## HISTORICAL — goal and earlier checkpoint

Repository: `MrHakan/Minecraft-Client`. Build a polished, maintainable Minecraft **26.2**
Fabric utility/anarchy client with deep useful modules, predictable restoration, bounded
scanners, strong configuration and an eventual addon API. Module count is not a success metric.

Work continues on **`codex/foundation-services-26.2`**, draft **[PR #9](https://github.com/MrHakan/Minecraft-Client/pull/9)**.
Keep using that branch and that PR; do not open a second PR for the same line of work.
`claude/main-goal-mvph38` is a mirror of the same commits, kept only because the session was told to
push there, and it carries nothing #9 does not.
Last inspected `main`: **`19f83ab888a55d9b459f84fbae27dffe39036f71`** (26.2.5, merged PR #8).
At the 2026-09-11 re-inspection, #9 was still the only open PR, at head `f3eb4ff`. Always inspect current main and all
open PRs again: this document is a checkpoint, not a substitute for live repository state.
**Nothing in this work has been automatically merged into main.**

Approximate progress against the complete requested roadmap: **70–75% implemented;
25–30% remains**. This is a qualitative scope estimate, not measured work hours, a count
of commits, or a release-readiness percentage. Earlier estimate was about 20%; this batch
mainly deepens existing foundations. Do not extrapolate remaining duration from these numbers.
No entire phase is accepted as complete; Minecraft in-game smoke testing remains outstanding.

| Phase | Approximate implementation | Main remaining work |
| --- | --- | --- |
| A: foundation | 90–95% | Rotation adoption beyond Aura, shared selector adoption by visuals, integration tests |
| B: UI/HUD | 62–67% | Full widget/animation/accessibility coverage, Module List transitions, player faces, remaining legacy bounds |
| C: rendering | 75–80% | More ESP render modes, per-block BlockESP colours |
| D: player utility | 55–60% | AutoFish, AutoWalk, AutoAccept, FastPlace, inventory HUD depth |
| E: movement/world | 70–75% | NewChunks |
| F: information/social | 100% | Complete: BetterChat renders timestamps, the mention marker and inline highlighting |
| G: ecosystem | 15–20% | Stable external addon API/template, optional Baritone; localization coverage beyond the ClickGUI |
| H: hardening | 60–65% | In-game lifecycle testing, complete profiling/config migration audit |

The pre-existing client was substantial. Many baseline features below existed before PR #9;
do not delete/reimplement them just because their requested expansion is incomplete.

## Non-negotiable development rules

- Minecraft 26.2, Java 25. Current pins: Loader 0.19.3, Fabric API 0.157.0+26.2, Loom 1.17.19.
  `mod_version` remains 26.2.5; no new release/version was invented for this unfinished PR.
- Inspect each existing system before changing it. Reuse working typed settings, profiles,
  target policy, utility arbitration, HUD registry and Minecraft submit-node rendering.
- Fabric callbacks feed the internal event bus. Modules should use services/internal events,
  not register independent permanent Fabric callbacks.
- No placeholders, duplicate mode inflation, named anti-cheat bypass presets, packet flooding,
  malformed packets, crash/dupe exploits or intentionally destructive server features.
- Never claim server-hidden facts. Any TPS/threat/projectile/network inference must be labelled.
- Bound scanning and caches; no full-world discovery in render callbacks. Respect loaded chunks.
- Restore owned state on disable, disconnect, world unload, death, player replacement and dimension change.
  Never restore an old player's state into the replacement player.
- Preserve saved settings and keys or explicitly migrate. Reject future/unreadable files without overwriting.
- Make topic-level commits. Normally accumulate **5–6 meaningful commits**, update the branch once,
  run `./gradlew build --stacktrace` in GitHub Actions, inspect actual logs if it fails, then publish a small fix batch.
  A prior one-commit exception was explicitly requested because the user's quota was nearly exhausted.
- Update PR feature/architecture/compatibility/performance/CI/manual-test notes. Leave it for review; do not merge.
- Do not mark phases complete without reviewing duplication, stale settings, null/world lifetimes,
  allocations/caches, render-thread discovery, ownership conflicts, duplicate binds and config recovery.
- Turkish progress messages suit this user; source/docs/commit descriptions are currently English.
  Keep progress factual and avoid repeatedly asking permission for already authorized work.

## What exists and how it works

### Baseline preserved from main

Typed bounded settings and metadata; categories and keybinds; friends/global target policy;
profiles and server bindings, rename/duplicate/clipboard; HUD positions/editor snapping and
overlap checks; TargetTracker/TargetHUD; Aura, TriggerBot, AutoEat, AutoTool, AutoReconnect;
Speed, Flight, Sprint, Step, Jesus, NoFall, Freecam; EntityESP, StorageESP, BlockESP,
Trajectories, Coordinates, Durability, Fullbright; config recovery, utility arbitration,
module isolation and Java 25 CI/JUnit. Inspect concrete implementations before expanding.

### PR foundation and reliability

- `events/EventBus`: synchronous typed events, ordered listeners, closeable subscriptions,
  copy-on-change dispatch lists, failing-listener isolation and central logging.
- `events/FabricEventBridge`: one bridge for tick/world tick, connect/disconnect, entity and chunk
  load/unload, HUD extraction, submit-node collection and per-screen keyboard/mouse input.
- `services/ServerContextService`: identity-based world/player/alive transitions and observed screen changes.
  `InputStateService` polls bounded physical keys/buttons each tick; gameplay input is **not lossless**.
- `ServiceRegistry`/`ClientServices`: typed lookup; existing manager instances are registered too.
  Modules have `service(Class<T>)`. Public composition-root manager fields remain for compatibility.
- `InventoryService`, `InventoryLeaseController`, `UtilityActionManager`: bounded queries, atomic
  slot/use claims, persistent ownership, priority preemption, physical input preservation and manual-slot backoff.
  AutoEat/AutoTool use these. Main inventory indices are **not container-menu slot IDs**.
- `TargetService`/`TargetSelection`: Aura/TriggerBot share policy, filtering and geometry/priority logic.
  At most 4096 observed entities and 32 retained combat candidates per selection. NPC-like filtering is a heuristic.
- `RotationService`/`RotationMath`: None/Client/Smooth request arbitration, bounded yaw/pitch movement
  and conditional restoration. Aura has optional aiming; default remains None. **No silent mode adapter**.
- `NotificationService`: bounded monotonic-clock queue, types, duplicate suppression, duration/maximum,
  module/profile/friend/reconnect/recovery/error producers. Notifications module and draggable HUD component.
- Flight/Sprint/Freecam/Fullbright restoration and profile settings application were audited/refined;
  default world-scoped cleanup and module/render/scanner error isolation retain client operation.
  These are code changes plus pure tests, **not proof of in-game restoration**.
- `ConfigCodec`: legacy module-map v0 -> `{schemaVersion:1, modules:{...}}`; future/unreadable/oversized
  config protection and backup-before-recovery. Profiles still use their existing module snapshots.
- `BoundedJsonFile`: bounded UTF-8 reads and temporary-file replacement for HUD files; invalid reads
  disable writes until a successful reload. HUD layout remains a bounded legacy map; editor schema is 1.

### PR UI/HUD work

- `KeyChord` and `KeybindCaptureScreen`: keyboard/mouse/modifier capture, readable names, duplicate
  warnings, ESC clears. Legacy numeric bindings survive; mouse codes -100..-107; separate modifier mask.
  A captured key is checked against the **configured** ClickGUI binding, not a hardcoded Right Shift.
- Browser: favorites, recency, enabled/bound filters, metadata/settings fuzzy search, sorting and context actions.
- Reusable toggle, bounded slider/exact number entry, choice modal and RGB/HSV/alpha/hex color editor.
  Numeric RGBA storage stays compatible. Full widget catalogue/rainbow picker is not finished.
- `ThemeService`/`ThemeScreen`: six palettes (Dark, AMOLED, Light, Ocean, Crimson, Purple), separate
  persistence/import/export, opacity/radius/shadows and animation controls. Latest continuation adds guarded theme files,
  paginated editing, high contrast and reduced motion. No font-scale/blur implementation yet.
- `UiSession`/`ClientScreen`: parent ancestry preserves nested edit sessions and reverts abandoned theme previews.
  Choice callbacks run **before** parent rebuilding; theme color opening is deferred to the next tick.
- `ModuleSettingsClipboard`: bounded payload, canonical names, protected-key checks regardless of casing,
  duplicate-alias rejection and validate-before-apply. Active modules release old state before reset/paste.
- `HudRegistry`: dynamic stable IDs. Existing four components plus notifications, FPS/memory/server/speed/
  direction/inventory and the new scanner diagnostics. Editor has multi-selection, group drag, locks,
  z-order, grid/magnet/margins, snapping, guides and overlap warnings. Some legacy bounds are approximate.

### Shared discovery and previous continuation batch

- `ScanScheduler`: weighted NEAR/FOCUSED/BACKGROUND turns, rotating equal-priority order, per-tick
  expiring requests, atomic budget costs and bounded task execution. One failure disables its scanner owner.
- `ScannerService`: per tick caps **12000 block probes / 64 explicit chunk lookups / 4096 entity checks /
  16384 task steps**. Missing chunks are never loaded. Chunk reference cache lives only during scheduler execution.
- BlockESP: tested chunk-local nearest-chunk cursor, mutable probe reuse, skip absent chunks,
  bounded result snapshots and chunk-unload marker cleanup. Still periodically rescans static blocks.
- StorageESP: incremental block-entity iteration across ticks, completed-pass snapshots, per-chunk visit/retry
  cap 4096, unload cleanup. `scanInterval` now delays between completed passes. Undyed shulkers are included.
- **Previous batch, commit topic 1:** `SlotSnapshots` now tracks 36 inventory slots and six equipment slots
  (head/chest/legs/feet/mainhand/offhand). `EquipmentUpdated` is separate from `InventoryUpdated`;
  copied payloads and player-replacement reset are tested. Added defensive read snapshots and full-inventory food lookup.
- **Previous batch, topic 2:** notification render/editor bounds share `NotificationLayout`, fitting row counts
  and widths to the viewport. Animation direction follows the actual HUD anchor. Disabling clears/suppresses
  queued notices; startup recovery messages are preserved when notifications start enabled.
- **Previous batch, topic 3:** EntityESP discovery moved out of render collection into scheduler work at NEAR
  priority. `NearestCandidates` retains nearest observed entities (default 256, cap 512) from at most 4096
  observations; global budget sharing may yield fewer. `labelRange` is separate. Despawn/world/player checks
  prevent stale snapshots and deferred geometry from referencing a replacement world.
- **Previous batch, topic 4:** hidden-by-default `scanner_debug` HUD displays budget counters, cached marker
  counts and measured discovery elapsed time. Enable in HUD editor via Select -> scanner_debug -> Visible.
  It initiates no world scan; it is a developer diagnostic, not a gameplay module or full profiler.
- **Previous batch, topic 5:** this handover plus updates to foundation docs. No empty modules were added.

### Latest continuation: theme safety, accessibility and module-list HUD

This batch adds four implementation topics plus this updated handover. Main and every open PR were
re-inspected first; main remained `19f83ab`, with only draft PR #9 open at head `e9bcd1b`.

1. `ThemeCodec` validates object/field types, integral colors/schema, finite values and a **16 KiB UTF-8**
   limit before import. Existing schema 1 and missing-field defaults remain supported; new accessibility
   booleans default false. Unknown fields are rejected to avoid silently discarding unsupported data.
   `ThemeService` now reuses `BoundedJsonFile`; failed reads block writes, and a successful reload restores
   write access. Tests cover preservation, repair/reload, defaults, type coercions and multibyte limits.
2. Themes expose `highContrast` and `reducedMotion`, with paginated keyboard-accessible controls that
   adapt the number of rows to GUI height. High contrast overrides the shared palette with opaque black,
   white text and yellow/blue accents without destroying chosen colors. `motionEnabled()` combines the
   existing animation switch with reduced motion; notification sliding and HUD rainbow stop when disabled.
   Palette selection keeps accessibility choices; import intentionally replaces the full theme. Not every
   legacy hardcoded HUD/editor color has been migrated, and no UI scale/large text/blur control exists yet.
3. `ModuleList` is a real Render settings module controlling the existing `modules` HUD ID (default enabled,
   hidden from its own list). `ModuleListHud` replaces the old inline renderer. Controls: left/right/anchor
   alignment, width/name/category sorting, normal/upper/lower case, module display/name/category text,
   rainbow/accent/category color, panel background, edge strip, text shadow and maximum rows (1–64,
   default 32; further capped by viewport). Existing modules gain `showInHud=true`; hiding leaves automation
   behavior intact. Display mode uses existing module-provided suffixes, not invented server information.
   `ModuleListModel` tests stable ties, formatting, Turkish-system-locale behavior, bounds and ordering.
   Row animations and new per-module suffix producers remain pending. UI settings participate in existing
   module config/profile snapshots; existing HUD positions and visibility are preserved.
4. `HudRegistry` validates registrations and caps at 256. Renderer/measurement failures suspend only that
   component, log and notify once, without modifying saved visibility. HUD editor shows `[ERROR]` and has
   a **Retry** action. `HudMeasurement` bounds provider sizes to viewport/4096 and rejects negative sizes;
   failures reach the registry boundary. The editor no longer expands small components to 70x30, which
   previously shifted right/bottom anchors. Tiny labels are clipped to their actual rectangle. Dynamic
   Module List/notification bounds use their latest rendered measurement; legacy Info/Target dimensions
   are still approximate. Pure dimension tests do not substitute for runtime failure-injection testing.

No scanners, inventory ownership or world render pipeline were rewritten in this UI/HUD batch.
Overall scope remains roughly **20–25% implemented / 75–80% remaining**. The modest Phase B estimate
increase reflects deeper existing controls, not completion of the whole phase.

## Roadmap coverage by original requirement number

“Implemented” below means the stated code exists, not that every in-game acceptance check passed.
“Partial” explicitly means more of the original requirement remains. Baseline functionality counts as existing.

| # | Requirement | Current status / next work |
| --- | --- | --- |
| 1 | Internal events | Substantially implemented: tick/render/connection/entities/chunks/block entities/equipment/screens/input plus verified block-update and packet-count producers |
| 2 | Service registry | Partial: real shared managers/services; waypoint/addon contracts pending |
| 3 | Target selector | Partial: combat filters/priorities implemented; visuals share EntityDiscovery but not the combat selector |
| 4 | Inventory service | Partial: bounded lookup, copies, equipment events, hotbar/use ownership, armour/weapon scoring and preemptible container transfers; multi-container transfers still out of scope |
| 5 | Rotations | Implemented: None/Client/Smooth with per-tick yaw/pitch step limits and one-winner-per-tick arbitration, now driven by two consumers - Aura and the `.look` command, via `LookController`, which holds a one-shot caller's aim open across ticks and lets go on arrival or a budget. No further module consumer is planned: every remaining candidate would be aim assistance, and TriggerBot by definition fires at what is already under the crosshair rather than turning to it. The **silent** half stays deliberately unimplemented: hiding rotation from the player's own view while sending it to the server exists to defeat server-side checks |
| 6 | Notifications | Substantially implemented: queue, producers, HUD, settings and optional sound; more producers may still be added |
| 7 | UI components | Partial: toggle/slider/choice/text/bind/color plus a `ConfirmScreen` modal now used for destructive actions. Panel/card/range/multiselect still pending |
| 8 | Animations | Implemented: global controls, notification motion, the target HUD's eased bar, module list row slide/fade, and the ClickGUI's category stripe plus a content veil that covers opening, changing category and paging - the screen is rebuilt for all three. Only decoration animates: every row and category is a vanilla widget that hit-tests against its own bounds, so nothing clickable is ever drawn away from where it answers clicks. `ScreenTransition` is pure and unit tested, and the theme's reduced-motion switch is the same path with a duration of zero rather than a branch |
| 9 | Module browser | Substantially implemented: filters/favorites/recency/search/sort/actions; visual/manual QA remains |
| 10 | Bind capture | Implemented keyboard/mouse/modifiers/ESC and conflict warnings; in-game duplicate/reserved-key tests remain |
| 11 | Color picker | Implemented: RGB/HSV/alpha/hex/recent/copy-paste plus `RainbowColors`, a per-module cycling flag on all seven overlays with colour sliders. Saturation and brightness come from the module's own colour, and phase offsets spread a trail or a screen of tracers along the cycle |
| 12 | Themes | Implemented: eight presets, guarded import/export, high contrast/reduced motion, a WCAG contrast guard and a HUD scale. A separate *screen* scale is **deliberately not added**: Minecraft's own GUI scale already scales the mod's screens, so a second control beside it would be a switch that forwards to a vanilla switch - the AutoJump case. The HUD is the mod's own drawing and is the half vanilla does not cover |
| 13 | Dynamic HUD | Substantially implemented: registry plus branding, module list, info, target, FPS, memory, server, speed, movement stats, waypoint, TPS estimate, ping graph, direction, inventory, packet rate, overworld clock, biome and light level. Remaining catalogue entries are cosmetic rather than missing capability |
| 14 | HUD editor | Implemented: groups/locks/z-order/grid/guides/snapping, plus undo/redo over bounded whole-layout snapshots (`LayoutHistory`) and Ctrl+D to match placement across a selection. Legacy Info/Target bounds still pending |
| 15 | Module List HUD | Implemented: alignment/sorting/style/case/display/row cap/per-module hiding plus slide-and-fade row animations (`RowAnimations`) that never change the measured rectangle. Additional suffix producers are still open |
| 16 | EntityESP | Partial: boxes/tracers/labels/colors/fade; now bounded tick discovery, caps and label distance; expanded modes pending |
| 17 | Nametags | Implemented: single-line opt-in fields, friend marker, bounded discovery; no per-field styling yet |
| 18 | StorageESP | Implemented: per-type toggles and per-type colours were already there; tracers in each container's own colour are new and exempt from culling. Filled boxes remain the only cosmetic gap |
| 19 | BlockESP search | Implemented: category filters, user block ids, eight mergeable presets and per-block colours in three tiers (explicit `id=RRGGBB` override, built-in colour, module sliders) |
| 20 | Waypoints | Implemented: persistence, .waypoint commands, beams, labels, HUD arrow and an opt-in death waypoint with a capped, oldest-first prune that never touches hand-made entries |
| 21 | Breadcrumbs | Implemented: distance-based sampling, bounded store, optional age limit, fade, cleared on dimension change |
| 22 | Generalized tracers | Implemented as its own module with per-group filters, colours and origin; ESP keeps its own tracer toggle |
| 23 | ItemESP | Implemented: bounded discovery, whitelist/blacklist, rarity colouring, count/distance labels |
| 24 | ProjectileESP | Implemented: bounded discovery, boxes and heading lines; TNT optional |
| 25 | Projectile warning | Implemented: closest-approach estimate through the shared simulator, labelled as an estimate, informational only |
| 26 | Freecam expansion | Implemented: camera/body/motion settings, a body marker, restoration of the previous camera entity, and a distance limit (`CameraLeash`, pure and unit tested) that keeps the camera a camera rather than a scouting tool - 24 blocks by default, 0 to remove it. A behaviour scenario flies it with the real movement keys and asserts all three promises separately: the camera detaches and moves, the body stays where it was, and the camera is handed back on disable. Camera block collision is **not** implemented and is not planned: passing through terrain is what the module is for |
| 27 | Fullbright modes | Implemented: `nightVision` (brighter, but adds an effect the server never granted) and `gamma` (only moves the brightness slider, inside vanilla's own range, restored on disable and disconnect). The gamma mode is new and has not been used in game |
| 28 | Camera tweaks | Implemented: no hurt shake (third mixin), bobbing, FOV override, steady FOV, all with guarded restoration |
| 29 | Trajectory simulator | Implemented: ProjectilePhysics/ProjectileSimulator extracted and consumed by the renderer and the warning module |
| 30 | Trajectory accuracy | Audited against 26.2 and every constant was already correct. Gravity and drag are now re-checked on every build by reading the game's own bytecode, so a version bump that changes one fails the build. Flight-time markers still pending |
| 31 | TargetHUD | Implemented: three layouts, absorption, ping, friend marker, hurt tint, eased bar and the target player's face (both skin layers). A mob card is byte-identical to before, which a test pins |
| 32 | Combat history | Implemented: bounded recent-target log with engagement counts; deliberately reports no damage figure |
| 33 | AutoArmor | Implemented via scoring plus the container channel; in-game swap/cursor testing outstanding |
| 34 | AutoTotem | Implemented with hysteresis-guarded offhand restore and totem counting; explosion/falling triggers and in-game testing outstanding |
| 35 | AutoRefill | Implemented: threshold refills that prefer the smallest source stack |
| 36 | InventoryCleaner | Implemented whitelist-driven with enchanted/named/hotbar protection |
| 37 | AutoFish | Implemented over `BobberBite`, which infers a bite from the bobber's **visible downward motion** - the nibble counter is server-side and private. Use is pulsed for one tick through the hotbar lease, and a pending action is cancelled when the world stops agreeing with it |
| 38 | AutoWalk | Implemented over a shared input-override helper: adds a key press without ever taking one away, pauses on a screen and stands itself down after sustained collision |
| 39 | AutoRespawn | Implemented with a configurable delay. The death waypoint deliberately lives on the Waypoints module instead, since it is useful whether or not you respawn automatically |
| 40 | AutoAccept | Implemented over `RequestMatcher`, built to be hard to abuse: **every** configured phrase must appear (one phrase is a trap), the requester must be a listed name matched whole-word, the reply must be a command the player typed, a crafted name cannot turn one reply into two, and everything is empty by default |
| 41 | Use tweaks | **Deliberately skipped.** The additive half - hold use for a chosen item category - is what holding the key already does and duplicates AutoEat, which is the meaningless-variant case the brief rules out. The valuable half - release at full bow charge, stop eating at full hunger - requires taking a key away from the player, which this client has an explicit rule against (see `PlayerInputOverrides`); AutoEat's own `fillToFull` already covers the eating case from inside its lease. Revisit only with a tweak that is additive and not already covered |
| 42 | Inventory HUD | Implemented: worn equipment row plus the 27 storage slots, with vanilla's own `itemDecorations` so counts, durability bars and cooldowns match the real screen. The hotbar stays absent because vanilla already draws it |
| 43 | SafeWalk | Implemented by reusing vanilla's sneak-edge check through a client-only mixin |
| 44 | Parkour | Implemented conservatively; stands down while SafeWalk is on |
| 45 | AutoJump | **Deliberately skipped**: Minecraft already has `Options.autoJump()`, so a module would only forward to a vanilla switch — the brief rules that out |
| 46 | Elytra utility | Implemented as ElytraInfo: durability and firework warnings plus glide speed, informational only; auto-equip/replace still pending |
| 47 | Movement stats | Implemented: `MovementStats` measures from position deltas rather than the motion vector (which a collision zeroes), giving horizontal and vertical speed, windowed average and peak, peak fall speed, acceleration and a history buffer. Teleports clear the window instead of entering it |
| 48 | Aura improvements | Implemented: `TargetRotation` holds a chosen target through a configurable switch delay so nearly equal targets stop flipping and discarding attack charge, switches immediately when the target is genuinely lost, and spreads attacks round-robin across N targets advancing on landed hits |
| 49 | TriggerBot improvements | Implemented: weapon requirement by item tag, an optional critical-hit wait using 26.2's own rule (`CriticalHits`), and a deterministic reaction delay (`DwellGate`) so sweeping the crosshair past something does not attack it |
| 50 | AutoWeapon | Implemented on the hotbar lease above AutoTool, using scoring and the damage-family tags |
| 51 | Critical information | Implemented as `CritInfo`: attack charge and crit readiness from the client's own player state, reusing `CriticalHits`. Informational only - it changes nothing, sends nothing and touches no input |
| 52 | Totem tracker | Implemented from observed EntityEvent.PROTECTED_FROM_DEATH; resets on death/timeout, labelled "(seen)" |
| 53 | BaseFinder | Implemented over StorageESP's existing results with single-link clustering; opens no scan of its own and says "likely" |
| 54 | NewChunks | **Deliberately not implemented.** The usual detection infers server-side chunk generation from packet artefacts, which is exactly the server-hidden inference this client refuses elsewhere (TPS, totems, BaseFinder). No honest client-side signal was found that is also version-safe, and none could be verified without running the game. Revisit only with a signal that can be stated truthfully |
| 55 | Light/spawn visualization | Implemented as SpawnESP over light levels only; deliberately does not model biome/mob/cap rules and says so |
| 56 | HoleESP | Implemented: safe vs unsafe by real explosion resistance, bounded shared-cursor scan, block-update invalidation |
| 57 | Portal/gateway finder | Implemented: BlockESP still highlights portal blocks, and `.portal` answers the part highlighting cannot - where to build on the other side so a pair links, with the linking search radius and an optional waypoint placed in the target dimension |
| 58 | BetterChat | Implemented: local timestamps, a mention marker, repeat hiding through the existing veto, and **inline word highlighting**. That last one was previously refused here on the grounds that rebuilding the component tree strips the server's own colours and breaks click events on links - a real risk, and the reason it is done through `Component.visit`, which hands over each run with its style already resolved. Each run is re-emitted with that same style and only the matched words get a colour laid over them, so server colours, click and hover events all survive. Known limit: a keyword split across two differently styled runs is not matched, because each run is segmented on its own |
| 59 | Chat mentions | Implemented: whole-word own-name/friend/keyword matching with notification and optional sound |
| 60 | Translator architecture | Optional, not started; core operation must not depend on cloud API |
| 61 | Macros | Implemented: key to chat/command/toggle, persistent, revalidated on load; timed sequences deliberately excluded |
| 62 | Command aliases | Implemented: persistent, single-pass expansion, cannot shadow real commands or self-reference |
| 63 | Server info HUD | Implemented: address/dimension, ping history, a labelled tick estimate, and **counted** packets per second in and out via a fourth mixin on `Connection`. The packet figure is the only network number here that is not an estimate |
| 64 | Ping graph | Implemented as a hidden-by-default HUD component over a bounded rolling window |
| 65 | TPS monitor | Implemented as an estimate from world-time update spacing, labelled "(est)" everywhere and capped at 20 |
| 66 | Lag detector | Implemented: tick drop, ping spike against a median baseline, and server silence, all on the shared `LatchingThreshold`. Silence is reported as silence, since a stalled server, a dropped connection and a suspended laptop are indistinguishable from the client |
| 67 | Profile manager 2 | Implemented: optional descriptions and tags (`ProfileMetadata`), `.profile search` across name/description/tags, and per-dimension bindings that take precedence over server bindings. Metadata is an optional field, so no migration was needed |
| 68 | Partial profiles | Implemented: `.profile load <name> [selection]` narrows to named modules, categories, `hud` or `targets`; an unknown token or a selection that would change nothing is refused rather than applied |
| 69 | Profile diff | Implemented: `.profile diff <a> [b]` against another profile or the live config, with numeric-tolerant comparison so a Gson round trip is not reported as a change |
| 70 | Config schemas | Implemented: `SchemaVersions` states the policy once (missing means current, future is refused rather than overwritten, older is returned so a migration can read it) and the alias, macro and waypoint codecs share it. Profiles gained the version marker they lacked |
| 71 | Addon API | Implemented: `api.AgalarHackApi` / `AgalarHackAddon` / `AddonContext`, loaded by `AddonLoader` through a Fabric `agalarhack` entrypoint. **No jar loading and no addon folder** - discovery is the loader's job, so dependency versions, load order and metadata are handled by something that already does them properly. An addon gets its own identity, an attributable logger, `addModule` and `addCommand`, and nothing else: the event bus, service registry, scan scheduler and codecs stay private because publishing them would freeze them. Each addon is called inside its own guard, so a broken one loses its own registrations and takes nothing else down. `AgalarHackApi.version()` is a **method, not a constant** - a `public static final int` is inlined by javac, which would make every addon's own version check compare a literal against itself and always pass; `AgalarHackApiTest` guards against that being tidied back. Load order is load-bearing and documented at the call site: after `CommandManager.init()` (whose `clear()` would wipe an earlier command) and before `loadModules()` (which is what applies saved settings) |
| 72 | Addon metadata | Implemented: read from the addon's own `fabric.mod.json` rather than invented - `EntrypointContainer.getProvider().getMetadata()` supplies id, name and version, and each addon is told only about itself. `AddonLoader.Loaded` records what each one registered plus the failure text if it threw, and `.addons` reports it. Verified end-to-end: the game test mod declares its own `agalarhack` entrypoint and the `addonLoaded` scenario asserts the record names the **addon's** mod id, not this client's |
| 73 | Addon template repo | **Cannot be done from this session**: GitHub access here is scoped to `MrHakan/minecraft-client` only, so a second repository cannot be created. What a template needs is written instead: `docs/ADDONS.md` carries the complete `fabric.mod.json`, the shortest working addon, the Gradle dependency line, the mappings/Java requirements and the version-check idiom. Create `MrHakan/AgalarHack-Addon-Template` from that document when the API settles - it is still version 1 and marked provisional |
| 74 | Baritone | Implemented as `BaritoneBridge` plus `.goto`. **The earlier deferral was wrong on its facts**: 26.2 Baritone builds do exist for Fabric (loader 0.19.3, Java 25, Mojang mappings - the same as this project), so the bridge is buildable after all. The second objection stood and shaped the design: **nothing here ever sends chat**, because `#goto 100 64 -200` as a chat message broadcasts a player's base the moment Baritone is missing or its prefix is off. Every call is a reflective Java call against the documented `baritone.api` surface, so Baritone stays an optional dependency with no compile-time link, and a moved API produces one log line rather than a crash. Presence is decided by whether the API class loads rather than by a mod id, since Baritone ships under several |
| 75 | Localization | Partial: `Translations` with English fallback, `en_us`/`tr_tr`, ClickGUI labels and **all 52 module descriptions** translated, guarded by three key tests. Module **names** stay untranslated deliberately - they are the identifiers commands and configs use. Setting descriptions and command output remain English |
| 76 | Accessibility | Implemented: keyboard controls, paginated themes, high contrast/reduced motion, two colourblind presets, a WCAG contrast guard that raises text a picked or imported theme made unreadable, and a HUD scale from half size to double for readers who need the overlay larger. Screen scale is vanilla's GUI scale, deliberately not duplicated (see 12) |
| 77 | Unified scheduler | Implemented: all nine scanning modules go through it, and the shared per-tick ceiling is now tunable through `ScanBudgets` and the Performance module. Balanced reproduces the previous constants exactly |
| 78 | Chunk result cache | Implemented for BlockESP: bounded LRU clean-chunk cache with block-update, unload, anchor and filter invalidation. Other scanners still sweep |
| 79 | Render culling | Implemented: box overlays test the frustum the game already built, in world space. Tracers and breadcrumbs are deliberately exempt and a test enforces that. Safe because it is view-volume, not occlusion, culling - the overlays draw through walls on purpose |
| 80 | Performance HUD | Implemented: `ModuleTimings` ranks per-module tick cost over a rolling window, in a hidden-by-default widget. Measurement is self-expiring rather than a setting, and a module that stops ticking is dropped rather than frozen on screen |
| 81 | Unit tests | 631 tests; adds block-update batching, chunk cache eviction, cursor completion, id-list parsing, notification sinks, waypoint normalisation/persistence and compass bearings; trajectory and fade coverage pending |
| 82 | Integration smoke tests | Implemented as `tools/smoke-client.sh`, **run by CI on every pull request**: it drives Fabric's client game tests, which open all 165 mod screens, create a world and enable/tick/disable all 53 modules in it, assert thirty-six behaviour scenarios - per-module ones plus the `.look`, `.goto` and `.addons` command paths and the addon entrypoint - and scan the run's log for failures the mod swallowed; the script then fails if any mixin in the config was not applied to the running bytecode. It reads the mixin config rather than a hand-kept list, so a new mixin is covered automatically. See [docs/CLIENT_GAME_TESTS.md](docs/CLIENT_GAME_TESTS.md) |
| 83 | Lifecycle audit | Partial code audit/restoration; all listed state-changing modules need in-game transition checks |
| 84 | Error reporting | Reviewed. Module tick, render, scanner, command, macro and HUD boundaries were already guarded. The one real gap was the shared chat callback: the bus detaches a listener that throws, so one chat module's bug disabled all three for the session. `ModuleGuard` now contains each module separately and reports once per failure episode, and ChatFilter fails open so a broken filter cannot hide chat |
| 85 | Structured logging | Implemented SLF4J replacement for raw stderr. One `System.out.println` survived in the profile auto-load path and has now been replaced; the rest of the audit remains |
| 86 | Module documentation | Implemented: `docs/MODULES.md` is generated from the live settings registry and a test fails when it and the code disagree, rewriting the file as it fails |
| 87 | Experimental flags | Implemented: `markExperimental()` plus an UNTESTED badge in the ClickGUI, surfaced in the generated module reference. none of the original 31 remain; a source-level test stops a new module shipping unmarked **and** refuses a cleared flag that does not name a game test scenario that still exists |

## HISTORICAL — recommended next development batch

1. Verify a **real 26.2 block-update producer** against current sources. Do not invent an event without a producer
   or paste an old-version mixin. Preserve Fabric hooks; add a narrowly scoped mixin only if necessary and verified.
2. Use block/chunk lifecycle signals for a bounded chunk-result cache, with world/config invalidation and budgeted rebuilds.
3. Continue Phase D on the now-available inventory foundation: AutoRefill, InventoryCleaner (conservative
   whitelist defaults), AutoRespawn and AutoFish. They should consume `ContainerTransferController` and the
   hotbar lease rather than adding new slot handling.
4. Complete notification sound and menu rendering/lifecycle behavior, then close remaining Phase A integration gaps.
5. Continue Phase B quality work (exact HUD measurements, Module List transitions/TargetHUD, accessibility) before aggressively
   adding the Phase C–F module catalogue. Addon template and Baritone belong after stable internal contracts.

Choose 5–6 meaningful topic commits, not arbitrary tiny edits just to reach a count. If the user changes scope,
follow their latest instruction. Keep this file updated whenever a system's status materially changes.

## Latest continuation: inventory scoring, container transfers and Phase D automation

Six topic commits. `ItemScoring` plus `InventoryService` adapters; `InventoryTransfers` and
`ContainerTransferController`; `AutoArmor` with a new `PLAYER` category and a bounded ClickGUI sidebar;
`AutoTotem` with hysteresis-guarded offhand restore; `AutoWeapon` with `AutoEat` regrouped; and a review
fix making container priority actually preempt instead of depending on registration order.

**26.2 renamed the inventory click call**: it is
`MultiPlayerGameMode.handleContainerInput(containerId, slotId, button, ContainerInput, player)`.
`handleInventoryMouseClick`/`ClickType` no longer exist.

## Latest continuation: block updates, chunk caching and more Phase D

Six further topic commits.

1. **Block-update producer.** Fabric API 26.2 has no client block-update event, so
   `ClientPacketListenerMixin` injects at TAIL on `handleBlockUpdate` and `handleChunkBlocksUpdate`.
   This is the mod's **first mixin**; `agalarhack.mixins.json` is client-only and its
   `compatibilityLevel` must stay **JAVA_25**, because the mod compiles to class version 69 and a lower
   level is rejected at load time — something a passing build does not catch. Section packets report
   individually up to `BlockUpdateBatch` cap 512, then post one `ChunkBlocksInvalidated` instead.
2. **Chunk-result cache.** `ChunkScanCache` is a bounded LRU of fully scanned, untouched chunks;
   BlockESP skips them entirely and applies single block changes to its markers directly. Cleanliness is
   recorded only on genuine chunk exhaustion, and never while the result set is at its cap.
3. **AutoRefill, AutoRespawn, InventoryCleaner.** AutoRespawn must set `runsWithoutWorld()` because the
   module manager stops ticking once the player is not alive. InventoryCleaner is whitelist-driven and
   protects enchanted/named items and the hotbar by default; `ItemIdList` bounds and validates the
   user-entered list.
4. **Notification sound.** `NotificationService` gained a sink so it stays free of Minecraft types;
   `NotificationSounds` holds the only Minecraft call. `SoundEvents.NOTE_BLOCK_PLING` is a `Holder` in
   26.2 and must be unwrapped with `.value()` for the volume overload.
5. **StorageESP live tracking** through Fabric's `ClientBlockEntityEvents`; a completed pass stays
   authoritative so missed events self-heal.
6. This handover and the foundation document.

Not done here: no rotation adoption beyond Aura, visuals still do not consume the shared combat target
selector, AutoFish/AutoWalk/AutoAccept/FastPlace remain, and **nothing has been run inside Minecraft**.
The mixin in particular is verified only by signature and by a passing build — its injection has never
been observed to apply at runtime.

## Latest continuation: waypoints and visual modules

Five topic commits.

1. **Waypoints.** `Waypoint` normalises in its constructor so a stored waypoint is always renderable;
   identity is name-within-dimension, case-insensitively. `WaypointCodec` is strict about the envelope
   and forgiving about entries (one bad waypoint is skipped, a future schema version is refused so the
   file is preserved). `WaypointService` uses `BoundedJsonFile` with the usual preserve-on-failure rule
   and **its own SLF4J logger**: `AgalarHackClient.LOGGER` drags in a static initialiser that needs a
   Fabric runtime, which made the failure paths untestable. `.waypoint add|remove|list|clear|beam|
   show|hide|color`; rendering reuses the existing line geometry and label path.
   **26.2: a dimension id is `ResourceKey.identifier()`, not `location()`.**
2. **ItemESP** with a whitelist/blacklist over `ItemIdList` and vanilla rarity colours.
   **26.2 does not expose `ChatFormatting.getColor()`** — use `TextColor.fromLegacyFormat(...).getValue()`.
3. **Waypoint HUD arrow** backed by `WaypointCompass`. Yaw convention is pinned by tests: yaw 0 faces
   +Z, yaw increases turning left, a target to the player's right has a positive bearing. Registers hidden.
4. **Nametags**, plus `EntityDiscovery` extracted first so the tick-scheduled nearest-first pattern is
   not copied a third time; EntityESP and ItemESP were refactored onto it.
5. This handover and the foundation document.

## Latest continuation: breadcrumbs, tracers and user block sets

Three more topic commits on top of the waypoint batch.

1. **Breadcrumbs.** `BreadcrumbTrail` samples by distance, not by tick, so standing still records
   nothing. Bounded store with optional age expiry; cleared on disable, disconnect and dimension
   change, and whenever the level instance changes underneath it.
2. **Tracers** as its own module rather than widening ESP's filter, since tracers and boxes are
   usually wanted for different sets. Uses `EntityDiscovery`, so no new sweep.
3. **BlockESP user block ids** through `ItemIdList`, plus eight presets that merge into the editable
   list and then reset the selector. The custom list is part of the scan signature, so editing it
   invalidates the chunk cache.

## Latest continuation: projectile simulator, projectile modules and SafeWalk

Three more topic commits.

1. **`ProjectilePhysics`/`ProjectileSimulator`** extracted from the trajectory renderer. Collision stays
   in the renderer because it needs the world; keeping it out is what makes the physics testable.
   **The drag/gravity order differs by family** — arrow-like moves then decays, throwable-like decays
   then moves — and a test asserts the two orders diverge. Constants are carried over unchanged, so
   this was a refactor, not a retune.
2. **ProjectileESP** (heading lines deliberately ignore gravity: a direction, not a predicted path) and
   **ProjectileWarning**, which extrapolates an observed velocity with an *estimated* motion model and
   says so in the text. It reuses ProjectileESP's discovery rather than opening a second sweep.
3. **SafeWalk** through a second mixin, `PlayerEdgeMixin`. It forces vanilla's own
   `isStayingOnGroundSurface` gate rather than reimplementing edge detection. `Player` is common code,
   so the injection is restricted to the client's own player.

There are now **two mixin classes** listed in `agalarhack.mixins.json` under `client`.
There are now **three mixin classes**. `ClientPacketListenerMixin` carries four TAIL injections
(block update, section blocks update, entity event, set time) through `PacketHooks`;
`PlayerEdgeMixin` backs SafeWalk; `GameRendererMixin` cancels the private `bobHurt` for CameraTweaks.
Each injected method is a single predicate or hook call, with the decision left in module code. Entity events feed **TotemTracker** (`EntityEvent.PROTECTED_FROM_DEATH`), which counts
only activations the client observed and says "(seen)" rather than implying a server-side tally.

## Latest continuation: server information and command aliases

Two more topic commits.

1. **ServerInfo**, `ServerTickEstimate` and `RollingSamples`. The tick figure is an **estimate** from
   the spacing of world-time updates and is labelled as one in the module suffix, the HUD line and the
   warning. Implausible intervals (non-positive, multi-minute, or implying above 20 tps) are discarded
   rather than reported as lag, and samples reset on world change. Ping graph and TPS HUD both register
   hidden. This added the fourth packet injection, on `handleSetTime`.
2. **Command aliases**, persistent and single-pass. An alias cannot loop, cannot name itself, and
   cannot shadow a real command; loading re-validates hand-edited entries through the same rules.

## Latest continuation: TargetHUD depth

`TargetHudModel` holds the layout rules and the bar easing, free of Minecraft types, so the renderer
is placement only. Minimal/Compact/Detailed; absorption counts toward the same bar rather than
overflowing it and is called out in the text; ping is omitted when unknown instead of shown as -1;
the eased bar resets on target change so it never slides between two players, and snaps once the gap
is invisible. **Reduced motion and the theme animation switch both override the module's own
animation toggle** — accessibility wins over a per-module preference.

## Latest continuation: chat observation

`ChatMatcher` holds whole-word, case-insensitive, regex-free matching, bounded in pattern count and
length. **ChatMentions** notifies on own-name, friend or keyword; own messages are not mentions.
**ChatFilter** hides lines locally only, with an empty default list so enabling it hides nothing.

**Fabric 26.2 has `ALLOW_CHAT`/`CHAT` but no `MODIFY_CHAT`**, so chat timestamps, inline highlighting
and duplicate compaction need a mixin into chat rendering. `ChatComponentMixin` is that mixin, on the
private `addMessage` every added line reaches, and all three are implemented on top of it. The
internal `ChatReceived` event stays vetoable but not rewritable, matching what the API supports;
rewriting is the mixin's job.

The terms the highlighting colours are asked of ChatMentions rather than re-derived, so the coloured
word and the notification can never disagree about what counts as a mention - two implementations of
"is this about me" would drift the moment either changed.

Also fixed: local Gradle runs write to `logs/`, which was missing from `.gitignore`, so `git add -A`
had swept eight log files into the branch. They are untracked now and `logs/` is ignored; the pushed
history was left alone rather than rewritten over 40 KB of noise. **Prefer explicit paths over
`git add -A` in this repo.**

## Latest continuation: holes and camera

**HoleESP** classifies by the block's own `getExplosionResistance()` rather than a hardcoded list, so
modded blast-resistant blocks work without maintenance. `HoleDetector` holds the rules free of
Minecraft types. Each candidate costs five probes and reserves five, so the scheduler is not
under-charged; a nearby block update invalidates the anchor.

**CameraTweaks** borrows `bobView`, `fov` and `fovEffectScale` and restores each **only when the
current value is still the one it applied** — a manual change by the player wins. It ticks without a
world because those options are client-wide. No hurt shake needed the third mixin, since vanilla has
no option and the shake lives in a private renderer method.

## Latest continuation: movement, elytra and combat history

**Parkour** stands down entirely while SafeWalk is on — one module holding you at an edge and
another jumping off it would make both useless. **ElytraInfo** warns and counts but never touches
movement; warnings fire once per episode and re-arm only after a real recovery.
**CombatHistory** records what this client observed and **deliberately reports no damage figure**:
the client is not told damage dealt, and deriving it from health differences would be quietly wrong
whenever a server heals, absorbs or cancels a hit.

**AutoJump was skipped on purpose** — see requirement 45 above. Do not add it later without checking
that reasoning.

## Mixin targets are now verified in CI

`MixinTargetsTest` checks all six injection targets against the real 26.2 classes, loading them with
initialisation disabled so no Minecraft bootstrap is needed. This matters because `required: true`
with `defaultRequire: 1` turns a missing target into a **failure to start**, and a normal build
cannot catch it — the target is named in an annotation string, so the mixin compiles either way.
The guard was verified by deliberately breaking a target name and confirming the test went red.

**When you add or change a mixin, add its target to that list.** A test asserts one target owner per
mixin class so a new mixin cannot slip past unnoticed.

It proves the targets exist. It does **not** prove the injection points inside those methods resolve,
or that anything works in game — that is still the first manual check.

## Mixins verified applied at runtime

`MixinTargetsTest` only proves the target methods exist in the jar; it cannot prove Mixin applies the
injections. That second check was done by running the client headless with `-Dmixin.debug.export=true`
and reading the transformed bytecode back with `javap`. All three target classes were transformed and
all six injections were present **and invoked from the correct target method** on real 26.2, with zero
mixin failures and `Compatibility level set to JAVA_25` accepted.

`ClientPacketListener` is loaded during startup rather than on connect, so its four handlers were
verified as applied without a server — but they were never observed firing. That still needs a
connection.

This changes nothing about the `UNTESTED` badge: it tracks in-game testing, not bytecode presence.
Nobody walked off a ledge or took damage during this run.

Exact procedure, environment variables and the result table: [docs/RUNTIME_MIXIN_VERIFICATION.md](docs/RUNTIME_MIXIN_VERIFICATION.md).

## Lifecycle audit result

Requirement 83 was carried out by hand and found nothing wrong. Recorded so it is not redone blindly:
Flight and Step capture and restore with player-replacement handling; Freecam mutates only the camera
entity it creates, never the real player; Speed, Jesus and Parkour touch per-tick velocity and input,
which physics recomputes, so they need no restoration; every subscriber closes and every inventory
owner releases. `ModuleLifecycleTest` now enforces those three properties plus a non-vacuity check.
Source-level and coarse: it cannot prove release on every path. **In-game transition testing is still
outstanding.**

## Untested badge

**No module shows UNTESTED any more.** All 53 are either modules that shipped before this work or
modules with a behaviour scenario asserting the effect a player would notice: 31 cleared badges, 22
pre-existing, and `ExperimentalFlagTest` fails the build if either set stops adding up.

What the badge meant changed once CI started running every module in a real world: it stopped saying
"never been run in Minecraft", because all of them are on every pull request, and became **nobody has
checked this module does its job**. That gap is now closed.

Clearing one is a two-part commit: a scenario in `ModuleBehaviourGameTest` asserting the effect a
player would notice, and the module's name added to `VERIFIED_IN_GAME` in `ExperimentalFlagTest`
pointing at that scenario. The test fails if the scenario does not exist, so a flag cannot be cleared
by editing a list — which is the only thing that makes the badge worth anything.

Cleared: AutoTotem, AutoArmor, AutoWalk, SafeWalk, Parkour, CameraTweaks, AutoRefill,
InventoryCleaner, AutoWeapon, BetterChat, ChatFilter, ChatMentions, AutoAccept, HoleESP, Tracers,
Nametags, ItemESP, Breadcrumbs, Waypoints, SpawnESP, ProjectileESP, ProjectileWarning, Performance,
ServerInfo, CritInfo, ElytraInfo, TotemTracker, CombatHistory, BaseFinder, AutoRespawn, AutoFish.

**AutoFish did not work, and the scenario is what found it.** Its bobber never left the player: the
hook's entity id changed five times in forty ticks while its x never moved off 0.8. The cause was in
shared code rather than in the module - `InventoryLeaseController.select` did `this.use |= use` and
only ever called `controls.use(true)`, so the use key went down on the tick a pulse was asked for and
nothing lowered it until the lease was released. A single-tick pulse was therefore a held
right-click, and the game re-used the rod every few ticks: cast, retrieve, cast. The key now follows
each tick's request, and still never lowers a key the player is physically holding. Three unit tests
cover it, and the pulse one was watched failing against the old behaviour.

Two scenario lessons from the same batch, both worth keeping:

- **A mob never targets a creative player** (`EntitySelector.NO_CREATIVE_OR_SPECTATOR`), so a zombie
  spawned for something to fight does not walk towards the player - it wanders, and about one run in
  five it wandered out of Aura's four-block reach. Give anything that must stay put `setNoAi(true)`.
- **SafeWalk cannot hold an airborne player, and that is vanilla's rule.**
  `Player.maybeBackOffFromEdge` tests `isAboveGround(maxUpStep)` as well as the sneak gate the mixin
  forces, so a player who left the ground before the edge is never clamped. A walk that rose 0.60 -
  exactly `maxUpStep` - before falling is that case; the scenario retakes such a walk rather than
  reporting it either way. Seen locally on a machine running four Gradle daemons while the same
  commit was green on CI.

Write the control half of every scenario first. Each one asserts the effect is *absent* before the
module is switched on; without that, an assertion that passes because the game does it anyway looks
exactly like one the module earned.

**Localisation uses a fallback at every call site.** `Translations.text(key, english)` renders the
English text when a key is missing, so partial coverage never shows raw keys. **Do not translate the
ClickGUI filter/sort lists**: the chosen string is also the stored value the switches compare
against, so translating it silently breaks filtering. That needs a display/value split in
`ChoiceScreen` first — there is a comment at the call site saying so.

**Two modules deliberately consume another module's results instead of opening a second sweep**:
ProjectileWarning reads ProjectileESP, BaseFinder reads StorageESP. Both state the dependency in
their description and show it in the module list when the source module is off, so neither looks
broken. Keep that pattern rather than adding parallel scanners.

**Macros hold one action each, on purpose.** Timed multi-action sequences were left out: a macro
firing several actions over time is indistinguishable from unattended automation, and the brief only
asks for local sequences, which aliases already cover. Dispatch reuses the module keybind edge
detection rather than adding a second input path.

**SpawnESP is light-only by design.** Block light zero, with sky light deciding night-only versus
always. Biome rules, mob-specific placement, spawn caps and difficulty are **not** modelled, and the
module says "light permits" rather than "mobs will spawn" in its description, its documentation and
its colour split. If someone later widens it, the claim in the UI has to widen with it — overclaiming
here is the same failure as reporting a server's TPS as fact.

Still missing in Phase B: full widget/animation coverage, Module List row transitions, player faces
on the target card, UI scale and blur controls, and the remaining legacy Info bounds.
Still missing in Phase C: camera tweaks, per-block BlockESP colours and richer ESP render modes.
Still missing in Phase F: BetterChat, chat mentions, macros and combat history.

## Latest continuation: colours, deaths, walking, profiles and generated docs

Six topic commits after the runtime mixin verification.

**Per-block BlockESP colours.** `BlockColorRules` resolves in three tiers: an explicit `id=RRGGBB`
override, a built-in colour for blocks worth telling apart, then the module's existing sliders.
Turning `perBlockColors` off restores the previous single-colour behaviour exactly. Three-digit hex
shorthand is rejected on purpose, since `f00` is far more likely to be a truncated paste. The parsed
map is cached on the module, so this costs nothing per block per frame.

**Death waypoints.** On the Waypoints module rather than AutoRespawn, because it is useful whether or
not you respawn automatically. Names carry the coordinates, so dying twice in one spot replaces an
entry rather than accumulating one, and dying somewhere new never overwrites the marker you are
walking towards. Recognition is name-based rather than a stored flag, which avoided a config
migration and means renaming a death waypoint protects it from pruning. Pruning is oldest-first
across all dimensions and never touches hand-made waypoints. `WaypointService.apply` writes the file
once per death instead of once per add/remove.

**AutoWalk plus `PlayerInputOverrides`.** `Input` is an all-or-nothing record, so holding one key
means rebuilding it and copying six booleans back. Parkour was the only caller; a second one made
that a helper. It is also what makes the record safe to share: each edit preserves the other fields,
so tick order between AutoWalk and Parkour does not matter, and a test asserts both orders agree.
Nothing here ever releases a key the player is holding.

**Profile diff and partial loads.** `ProfileDiff` compares numerically across types, because
snapshots go through Gson (everything becomes `Double`) while live settings hold whatever the module
assigned. `ProfileSelection` does not know module or category names, so it matches tokens against
both and reports the unrecognised ones - a partial load that silently does nothing looks exactly like
one that worked. `applyPartialSettings` deliberately does not route through `applyValues`, which
resets every module to defaults first; a partial load makes the opposite promise. A partial load also
does not claim the profile as active, since afterwards the live config matches no stored profile.

**Generated module reference.** `docs/MODULES.md` comes from the live settings registry, guarded by a
test that rewrites the file as it fails. The generator lives in the test source set because nothing
in the client reads it.

Useful finding: **constructing a Module in a test works.** `ExperimentalFlagTest` assumes otherwise
and reads source text; `Minecraft.getInstance()` returns null and no module touches it during
construction, so future guards can use the real settings registry instead of grepping sources.

## Latest continuation: performance, lag signals and culling

Five topic commits.

**Module timings.** Per-module tick cost over a forty-tick window, ranked. Measurement is
self-expiring - a consumer asks each time it wants figures and recording stops three seconds later -
so the `nanoTime` pairs stay off the normal path without a setting anyone can leave on. A module that
did not tick last tick is dropped entirely, because leaving its last average on screen would name an
innocent module as the expensive one.

**Movement stats.** Measured from position deltas, not `getDeltaMovement`: the motion vector is what
the client intends, and a collision zeroes it the moment you scrape a wall, so the old readout
flickered exactly when someone was watching it. Teleports (over twenty blocks in a tick) clear the
window rather than entering it.

**Lag signals on a shared latch.** `LatchingThreshold` is the hysteresis ServerInfo had hand-rolled,
written once and reused by three detectors. The release margin is the point: without it a value
drifting either side of the line by a rounding error produces a wall of warnings. Ping spikes compare
against the *median* of previous samples, and compare before the sample joins them, so a spike cannot
raise its own threshold. Silence is reported as silence, never as a frozen server.

**Fullbright gamma mode.** Raises the brightness slider inside vanilla's own range instead of granting
an effect the server never gave. Dimmer, but it adds nothing to the player. Restores on disable and on
disconnect, and only undoes a change still recognisable as ours. Untested in game - it is on the
manual checklist rather than badged, because the module itself is not new.

**Frustum culling.** Box overlays use the frustum the game already prepared, tested in world space.
Safe because it is view-volume rather than occlusion culling: the overlays draw through walls on
purpose, and anything outside the view volume was never visible. Tracers and breadcrumbs are exempt -
their far ends are meant to be off screen - and a source-level test enforces that, verified by adding
the call and watching it go red.

## Latest continuation: combat depth, scan budgets and rainbows

Four topic commits.

**Aura target holding.** `TargetRotation`. Priority ordering alone flips between two nearly equal
targets as they circle, and every flip discards the attack charge that was building. A switch delay
makes a better target prove itself first; losing a target is deliberately exempt, since there is
nothing left to hold. Multi-target spreads attacks round-robin, advancing on landed hits rather than
on ticks so the rotation cannot run ahead of the attack timing.

**TriggerBot gates.** `CriticalHits` mirrors `Player.canCriticalAttack` in **26.2**, read from the
deobfuscated jar — worth knowing that 26.2 has **no blindness term** and `fallDistance` is a
`double`, so an older version's crit check would wait for a crit that never comes. Everything it
reads is public, so no mixin. `DwellGate` requires the crosshair to rest on a target first; the count
is deterministic rather than randomised, because randomising it would only serve to imitate human
jitter, which is a different goal.

**Configurable scan budgets.** `ScanBudgets` with low/balanced/high, owned by a new `Performance`
module in the shape Notifications already set. New budgets apply from the next tick, never mid-tick.
The scanner diagnostics HUD now prints the live ceiling instead of the old constants. Correcting a
stale note: **all nine scanning modules already went through the scheduler**, so only the budget half
of requirement 77 was outstanding.

**Rainbow colours.** `RainbowColors` on the seven overlays with colour sliders. A flag rather than
something packed into the colour integer, so turning it off restores exactly the previous colour.
Saturation and brightness come from the module's own colour; grey and black are the exception since
they have no hue to preserve. Phase offsets spread a breadcrumb trail and a screen of tracers along
the cycle, which is the difference between a gradient and a flashing line.

## Latest continuation: fishing, faces, inventory and profile metadata

Five topic commits.

**AutoFish.** `BobberBite` infers a bite from the bobber's **visible downward motion**, because
`FishingHook`'s nibble counter and state machine are server-side and private and the client's copy of
the entity carries neither. A bobber still falling through the air is excluded: gravity is not a fish.
One plunge lasts several ticks, so a minimum gap stops a single bite being recognised repeatedly.
Use is pulsed for one tick through the existing hotbar lease; at most one action is pending, and the
world disagreeing cancels it — a hook appearing cancels a pending cast, a hook vanishing cancels a
pending reel. The first draft of that state machine had two real bugs (a reel scheduled and never
pulsed, and two casts for one bite on a slow server); both are why the cancellation exists.

**TargetHUD faces.** Both skin layers, since skipping the hat leaves a bald head for most skins. Mob
cards keep their exact previous layout — the indent is zero, pinned by a test. The `blit` parameter
order is taken from vanilla's own call and has **not been seen on screen**; it is on the checklist.

**Inventory widget.** Worn equipment row plus storage, using vanilla's `itemDecorations` so
durability bars and counts match the real screen rather than being approximated. It also now checks
for a player before dereferencing one.

**Profile metadata, search and dimension bindings.** Metadata is an optional field, so no migration:
old profiles load without it, new ones load in a client that does not know about it. Dimension
bindings are checked after server bindings so the more specific one wins. Two fixes found on the way:
a `System.out.println` in the auto-load path, and an auto-load failure that could propagate out of
`tick()` and break joining a world.

## Latest continuation: crits, portals, requests and contrast

Five topic commits.

**CritInfo** (51). Attack charge and crit readiness from the client's own player state, reusing
`CriticalHits` rather than restating the rule — one place that has to stay correct against the game,
not two. Informational only: no input, no packets.

**`.portal`** (57). BlockESP already highlighted portal blocks; this answers the question
highlighting cannot. Division rounds toward zero because that is what the game does, and being one
block off near an axis is worse than saying nothing. The end returns nothing rather than a 1:1 ratio,
because end portals do not pair by coordinate and a ratio would imply they do.

**AutoAccept** (40). Built to be hard to abuse rather than convenient, because an automatic reply is
a decision taken from text an arbitrary player can influence. Every phrase must match, not any;
friends only by default; replies must be commands; a newline in a crafted name cannot turn one
command into two; everything empty by default.

**Contrast guard** (76). `ContrastRules` with the WCAG formula. Body text to AA, accent and status
colours to the large-text ratio so themes keep their identity. Default on, including for older theme
files, because the only themes it changes are ones that were already too faint.

**Use tweaks (41) deliberately skipped**, with the reasoning recorded in the roadmap table: the
additive half duplicates AutoEat and the valuable half requires taking a key away from the player,
which `PlayerInputOverrides` establishes as something this client does not do.

## Latest continuation: HUD history, error boundaries and Turkish descriptions

Three topic commits.

**HUD undo/redo** (14). Whole-layout snapshots rather than per-widget deltas — a drag moves one
widget, a snap moves it and changes its anchor, and expressing that as reversible operations is a lot
of machinery for a map of small records. Deep copies, because widget states are mutable and live
references would make every snapshot equal the current state. One drag is one step, recorded *before*
the first pixel moves. Ctrl+D copies placement across a selection rather than cloning a widget: HUD
widgets are a fixed registry, so a duplicated id would be a widget nothing knows how to draw.

**Error boundary review** (84). Module tick, render, scanner, command, macro and HUD boundaries were
already guarded. The one real gap: the event bus detaches a listener that throws, which is right for
a single-purpose listener and wrong for the chat callback, where three modules share one listener —
a bug in any of them silently disabled chat handling for all three for the session. `ModuleGuard`
applies the tick loop's policy (contain, report once, disable that module) to shared callbacks.
ChatFilter additionally fails **open**: a filter that throws must not hide chat. `RenderService`
keeps its own guard deliberately, because it defers the disable to the client thread.

**Turkish module descriptions** (75). All 52, keyed by module name. Module **names** stay English on
purpose — they are identifiers used by `.toggle`, the keybind file and every profile, so translating
the displayed name would either break those or make the thing on screen differ from the thing you
type. Same trap as the ClickGUI filter list, same answer. The generated docs read a new
`rawDescription()`, or regenerating on a Turkish client would produce a half-translated page that
fails its own guard.

## Latest continuation: schema policy, confirmations and the trajectory audit

Three topic commits.

**`SchemaVersions`** (70). Three codecs had grown their own version check and had already drifted:
two used `getAsInt`, which truncates `1.9` to version 1 and accepts values outside the int range,
while the third used `intValueExact` and rejected both. Now one reading, with the policy written
where it can be argued with. **Profiles** were the only store with no version marker at all — a
profile from a later client would have been loaded as current and re-saved in today's shape.

**Confirmations** (7). `ConfirmScreen`, used for deleting a profile; `.waypoint clear all` requires
the word `confirm`. Cancel is the default in all three senses (focused, Escape, left-hand button) and
the destructive button names what it destroys, because "Are you sure?" trains people to click yes.
Clearing one dimension's waypoints stays unconfirmed deliberately — asking every time trains the same
reflex.

**Trajectory audit** (30). Every constant checked against 26.2 and every one was already right.
Gravity and drag are now re-checked on every build: `ProjectilePhysicsAuditTest` reads them out of the
game's bytecode with ASM (already on the test classpath), verified by changing one and watching it go
red. Launch speeds are checked by reading rather than by test, because they sit among other constants
in long methods and automatic extraction would be guesswork dressed as verification.

**Worth knowing for the next version bump:** 26.2 moved the projectile classes into subpackages —
`projectile.arrow` and `projectile.throwableitemprojectile` — so looking them up by their old paths
finds nothing and invites the assumption they were removed.

## Latest continuation: counted packet rates and a fourth mixin

**`PacketRates`** (63). Fabric 26.2 reports nothing about packet volume, so this needs a fourth mixin,
on `Connection`: HEAD injections on `channelRead0` and the **three-argument** `send`, which is where
both other `send` overloads end up in 26.2 — counting on the one-argument version would miss
everything routed through the others, and counting on two would double it.

Both injections run on the **netty thread**, which shapes the whole service: `LongAdder` counts,
sampling as a separate client-thread step, and no reach back into the service registry. Anything that
touched client state from there would be a race. `channelRead0` runs for every packet received, so the
cost while nobody is watching is two volatile reads — counting is self-expiring like module timing.

Rates divide by real elapsed time rather than assuming a second has passed, so a stalled client tick
reports what arrived instead of a figure several times too high.

**Verified applied at runtime**, by the procedure in `docs/RUNTIME_MIXIN_VERIFICATION.md`: four target
classes transformed, eight injections invoked from the correct methods, zero mixin failures. Like
`ClientPacketListener`, `Connection` is loaded during startup rather than on connect, so its handlers
are verified applied but have not been observed *firing*.

`MixinTargetsTest`'s coverage guard now reads the mixin config and each mixin's own `@Mixin`
annotation rather than a hand-kept count of three — which is exactly the number that would have gone
stale here.

## Latest continuation: clock, biome and light widgets

`WorldClock` plus three HUD components (13). Light level is the one you want while spawn-proofing and
vanilla offers no way to see it outside F3. The clock is the **overworld's** even in another
dimension, because the local sky in the nether says nothing while "is it night back home" is what
decides when to walk through the portal.

**26.2 has no `getDayTime()`** — it is `getOverworldClockTime()` and `getDefaultClockTime()`. That is
easy to misread as the method having been removed rather than renamed.

The conversion is its own tested class because **tick 0 is 06:00, not midnight**: every naive
conversion is six hours out, which is exactly the gap between "safe" and "everything is about to
spawn". Light is shown as block and sky separately, since block light is the half a torch changes and
showing it alone would let an open-air reading pass for a lit room.

Requirement 5's remaining half is recorded as **deliberately not implemented**: a *silent* rotation
adapter hides rotation from the player's own view while sending it to the server, which exists to
defeat server-side checks. The *validated* half — per-tick yaw and pitch step limits — is already
there.

## Latest continuation: storage tracers and module list motion

**Storage tracers** (18). Per-type toggles and colours were already implemented — only tracers were
missing, which is the half that matters when you are *looking for* a stash rather than looking at
one. Each line takes its container's colour, and they are exempt from frustum culling for the same
reason the other tracers are; the guard test now names them.

**Module list row animations** (15, part of 8). The constraint that shaped this: `ModuleListHud`
promises the HUD editor the same rectangle it draws in, so the **measured rectangle does not
animate** — a box changing size mid-animation would make the editor anchor jitter, which is worse
than the jump being fixed. The box stays the settled size and only rows move inside it.

A first appearance starts at its own position rather than sliding down from where the list used to
end, because that reads as the wrong row moving. Reordering moves rows rather than fading them out
and back, so changing the sort does not look like everything was re-enabled. Reduced motion and the
theme switch both make appearance and removal instant.

## Latest continuation: chat rewriting, and a startup crash I caused

**Chat timestamps and repeat hiding** (58). The deferral reason was that Fabric 26.2 can veto or
observe a chat line but not rewrite one, and doing it fragilely was worse than not doing it. What
changed is that this branch now verifies mixins at runtime, so "fragile" no longer applies.
Timestamps use a `ModifyVariable` on `ChatComponent.addMessage`'s `Component` parameter — the private
choke point all three public `add*` methods delegate to, and a change that depends on the signature
rather than on anything inside the method. Repeat hiding needed **no mixin at all**: vetoing the
duplicate through the existing `ALLOW_CHAT` path stops the spam without rewriting chat history.

**A startup crash, mine.** `Hud.register` copied whatever `HUD_LAYOUT.get(id)` returned, and that was
null for an id with no declared default — during client initialisation, before any screen exists to
report it. **The client had not started since the movement stats widget landed.** `get()` is total
now; `defaultFor` already existed and already handled unknown ids, it simply was not being used.

The reason it went unnoticed for several commits is worth more than the fix: **a complete
`.mixin.out` does not mean the client started.** Transformation happens at class load, long before
most startup work, so the export is written in full even by a run that crashes later. I checked the
exports and the mixin failure count and never checked that the run itself succeeded. The procedure
doc now says to grep for `Game crashed` and for texture stitching, and notes that `ChatComponent`
only loads once the GUI is built — so its presence in the export doubles as a health signal.

## Continuation: the startup check became CI's job

`tools/smoke-client.sh`, wired into CI on every pull request. Superseded by the game tests below, but
the reasoning is why the script exists at all.

`./gradlew build` passes whether or not the client can start. A mixin target is named in an annotation
string, so a missing one compiles cleanly and fails at launch; and a null dereference during client
initialisation is a crash no unit test reaches. This branch shipped exactly that for several commits,
and the reason it survived is that I was checking the mixin export by hand and never the run itself.

The script checks four things, in the order they can fail:

1. no crash report;
2. startup reached texture atlas stitching — the check whose absence hid the crash, since
   transformation happens at class load and a complete `.mixin.out` is written even by a run that dies
   later;
3. no mixin reported a failure to apply;
4. **every** mixin in `agalarhack.mixins.json` produced a transformed class carrying an `agalarhack`
   injection. It resolves targets from the config and each mixin's own `@Mixin` annotation, so a new
   mixin is covered without anyone remembering to add it here.

The manual procedure in `docs/RUNTIME_MIXIN_VERIFICATION.md` is still the way to inspect *which*
injection landed where; the script is the pass/fail gate.

**Confirmed working on a real GitHub runner**: the smoke step took **7m11s** (whole job 7m52s),
including installing xvfb and downloading Minecraft's assets. Each gate was also proven to fail — a
doctored crash line, a log with the stitching line removed, and a deleted export all turned it red.

One interaction to know about: the workflow uses `cancel-in-progress`, so pushing again while the
smoke job is running **cancels it**. A run whose conclusion is `cancelled` was superseded, not broken.
Wait for it if you actually want to see the result.

## Latest continuation: the client drives itself

`tools/smoke-client.sh` now runs `runClientGameTest` instead of `runClient`. Same launch, far more
checked, and **faster**: **2m41s** on a GitHub runner against the old 7m11s (whole job 3m21s against
7m52s), because the client shuts itself down when the tests finish rather than being killed by a
timeout. A slow exit is now a real failure. Confirmed on run 162, the first pull-request run to carry
the game tests.

Four entry points in `src/gametest`, in order: screens, module lifecycle, module behaviour, log scan.
Full description in [docs/CLIENT_GAME_TESTS.md](docs/CLIENT_GAME_TESTS.md). Three things about it are
worth carrying forward.

**Failures are read off the mod's own behaviour, not caught.** The mod already catches them:
`ModuleManager.tick` force-disables a module whose tick throws, `Module.setToggled` reverts one whose
`onEnable` throws. So a module still enabled after twenty ticks is one that ticked twenty times
without throwing. A module whose `onDisable` throws is invisible to that — `setToggled` swallows it —
which is why `SwallowedFailureGameTest` greps the run's log for every `LOGGER.error` that sits inside
a catch block. By literal prefix, not by level: the game logs errors this run has no opinion about.

**Both arms were watched failing before being trusted.** A throw injected into `Fullbright.onUpdate`
fails the lifecycle check by name; the same throw moved to `onDisable` slips past it and is caught by
the log scan. Do this for any new gate here. A check nobody has seen fail is a check nobody should
trust, and this branch already lost several commits to exactly that.

**A scenario that passes is not a scenario that works.** The bottomless SafeWalk pit passed four
local runs and one CI run before failing one, and SafeWalk itself failed roughly one local run in
eight for reasons unrelated to that. Both were found by running the thing repeatedly, not by reading
it. When a scenario is new, run it half a dozen times before trusting it, and remember that six
passes against a one-in-eight flake is roughly a coin toss - the argument has to come from the
mechanism, with the runs as corroboration.

Every walk in the ledge scenarios logs its start height, drop, rise and ground state for this reason:
the next failure should arrive with its numbers attached rather than needing eight runs to reproduce.

**A scenario whose result depends on machine speed has no result.** The SafeWalk pit was first dug
straight through a superflat world into the void; it passed locally four times and failed on a slower
CI runner where the player fell forty blocks and died, reporting it as a SafeWalk failure. The pit has
a floor now, the fall is exactly three blocks anywhere, and the control walk is checked for falling
too far as well as far enough so a broken scene says it is a broken scene. Bound what the player is
doing rather than widening a tolerance until CI goes quiet.

**An empty world is a weak test.** `TestScene` places a chest, trapped chest, ender chest, barrel,
shulker box, diamond ore, a two-deep obsidian hole, a zombie, a dropped item and a full inventory,
because a scanner that throws the moment it finds a chest passes happily in a world with no chests.
Build it with the game's own types, not chat commands: `runCommand` logs a parse error and returns,
so the first draft ran a full minute against a world where none of its setup had applied. That is
also how the 26.2 gamerule rename surfaced — `setUseConsistentSettings(true)` already freezes time,
weather and mob spawning, so no gamerule commands are needed at all.

### What it found immediately: AutoWalk and Parkour never worked

Both wrote `player.input.keyPresses` from `onUpdate`, which runs at `END_CLIENT_TICK`. Vanilla
rebuilds that field from the keyboard in `KeyboardInput.tick` during `aiStep` on the next tick, and
reads it for movement a few lines later, so every override was overwritten before it was read.
Neither module had ever moved a player. They ticked without throwing, passed their unit tests, and
the lifecycle check was perfectly happy with them; the behaviour scenario asking *did the player
move* failed on its first run.

Modules now call `PlayerInputOverrides.request(...)` and `KeyboardInputMixin` applies it at `TAIL` of
`KeyboardInput.tick`. The movement vector has to be rebuilt too, since it was derived from the keys a
moment earlier — done through vanilla's own `calculateImpulse` via an `@Invoker`, matching how
`PlayerEdgeMixin` reuses vanilla's edge check rather than reimplementing it. Requests merge and are
consumed once per input tick, and are cleared on world change and disconnect. The four `with*`
helpers this replaced had no callers left and are gone.

**If you add a module that holds a key, request it — do not write `keyPresses`.** There is now a
mixin whose whole job is that field, and writing it from a module tick is writing to a field vanilla
overwrites before reading.

### HISTORICAL — where to go next

No badges remain. Chat, render and state modules all have scenarios. `ChatView` in the game test source set
reads `ChatComponent.allMessages` by reflection - the field is private with no accessor, and the
helper throws rather than returning an empty list if it ever moves, so a rename cannot quietly turn
every chat scenario into one that checks nothing. Three rules the chat scenarios had to learn, each of them the module being
right and the test being wrong: the client offers ChatMentions *player* chat only, so a server
broadcast is correctly ignored; a player's own line arrives as `<Player0> ...` and the module refuses
to call that a mention of you; and the client rejects chat from a sender id it does not know, so a
line from "somebody else" needs the real player's UUID with another name bound via `ChatType.bind`.

Also worth knowing, found while diagnosing those: `Notifications.onDisable` switches the whole
notification service off, and the lifecycle test toggles that module off earlier in the run, so every
`publish` after it is dropped. Any scenario asserting on a notification must enable that module first.

What is left is the pure render modules, and the technique for them now exists and is proven on a
runner as well as here: `Frames.difference` compares screenshots the test took itself, needing screenshot twice with the module off to measure how much two consecutive frames
differ by themselves, then once with it on, and require the on/off difference to clearly exceed that
noise. The noise measurement is the control - if two off-frames differ as much as on-vs-off, the
scenario proves nothing and says so - and because all three frames come from one run on one machine,
it does not care which Mesa version drew them. It needs a still scene: the zombie `TestScene` spawns
would move the picture on its own, so `stillSceneWithHole` discards every non-player entity. Note the
honest limit before clearing anything on this basis - it shows a module *draws something*, not that it
draws the right thing.

**Build scenery only after the player is standing there and the chunks have loaded.** Writing blocks
or spawning entities into a chunk the server has not loaded does nothing at all, silently, and the
scenario then measures an empty field and blames the module. This was made four separate times: the
SafeWalk pit (which is what turned CI red twice), the tracer target, the hole, and AutoWeapon's
armour stand. Teleport, `waitForChunksRender()`, wait ~40 ticks, *then* build. It is worth a helper.

### Tracers and Nametags: solved, and what it took

Both pass now - Tracers at 119 changed pixels and Nametags at 675, each against a noise floor of
exactly zero, identical across three local runs and CI run 179. Neither module was ever at fault. Six
separate wrong turns, all of them the scenario:

* An **armour stand does qualify** as a Tracers target - `group()` files any `LivingEntity` that is
  not a player or item as `PASSIVE`. My first reading said otherwise and was wrong.
* An **invisible entity is never offered** to these overlays, so `setInvisible(true)` to stop a
  model animating takes the target count to zero instead.
* A pig with `setNoAi(true)` still animates, and close up that animation is the largest thing in the
  frame - noise floor 0.34 on one run and 1.10 on the next. At 30 blocks it is a few pixels and the
  floor is 0.000, which is the framing to use.
* Tracers' `origin` defaults to **center**. Aim at the target with that default and the line runs
  from the middle of the screen to the middle of the screen: no length, no signal. Set `origin` to
  `bottom`.
* `lookAt(pos.above())` on an armour stand sends the ray **over its head** - it is just under two
  blocks tall - and the hit comes back a miss, which reads like a module ignoring the target.

* A **pig is about nine tenths of a block tall**. Aiming two blocks above it, as for something
  person-sized, puts the crosshair above the nametag entirely. Entity height decides aim geometry.

Two measurement changes came out of it, and both generalise:

**Count changed pixels, do not average them.** A mean over the frame reports a one-pixel line as 0.10
and a small label as 0.013, while both are plainly drawings. The alternative on the table was picking
a mean threshold low enough to clear 27, which is choosing a bar to fit the answer.

**Measure the band where the module draws.** A nametag sits above the entity, so measuring that strip
excludes the animating body underneath rather than letting the body's noise decide. Knowing where an
overlay draws is what lets noise be excluded instead of tolerated.

Three rules the HoleESP scenario paid for, all of them ways to read a number that means nothing:

* **Measure noise and signal over the same number of ticks.** Anything drifting with time scales with
  the window. Ten ticks of noise against sixty of signal read six times the cloud drift as a healthy
  13.8 from a module that was drawing nothing whatsoever.
* **Turn clouds off and hide the HUD** (F1). Clouds alone put the noise floor at 1.77; with them off
  it is 0.000. Hiding the HUD matters for correctness, not quiet: the enabled-module list changes on
  every toggle and would pass any render scenario with nothing drawn in the world.
* **Put the camera where the marker is not occluded.** These overlays are depth tested. Seen from
  outside the hole, HoleESP's marker sits behind the near rim and the frame does not change by a
  single pixel - indistinguishable from a module that draws nothing. I had `results=1`, a correct
  dispatch, no swallowed exception and BlockESP drawing 2.598 in the same frame, and was one step from
  filing HoleESP as broken. From inside the hole it draws 1.335. Work out the sight line first.

**The PR description is wrong about this and needs fixing:** it says these overlays draw through walls
on purpose and rests the frustum-culling safety argument on that. They do not. The conclusion holds
anyway, because frustum culling is about the view volume rather than occlusion, but the reason given
is false.

Superseded note, kept because it explains the helper: chat modules needed a way to read
back what `ChatComponent` stored, which has no public accessor — reflection against the dev jar is
the likely route. Pure render modules (ESPs, nametags, tracers) have no observable state at all;
`assertScreenshotEquals` exists in the game test API and is the only honest option there.

## Validation and source references

Canonical command: **`./gradlew build --stacktrace` with JDK 25**.
**Local builds work in this environment**, contrary to the earlier note below: Gradle resolves through the
agent proxy, and a JDK 25 tarball from Adoptium passed via `-Dorg.gradle.java.home` satisfies
`options.release = 25` (the system JDK is 21 and cannot). `./gradlew genSources` also succeeds, and
`javap -constants -cp ~/.gradle/caches/fabric-loom/minecraftMaven/.../minecraft-merged-deobf-26.2.jar`
is the fastest way to confirm a 26.2 signature before coding against it — that is how the
`handleContainerInput` rename was caught. Local success is still not a substitute for the branch-head CI run.
Workflow: `.github/workflows/build.yml` (`CI`), PR events on main. Latest branch-head CI and manual checklist
are maintained in [PR #9](https://github.com/MrHakan/Minecraft-Client/pull/9); inspect the exact head SHA/run,
not a previous green run. Historical baseline before this UI/HUD continuation: head `e9bcd1b` passed
[34551618912](https://github.com/MrHakan/Minecraft-Client/actions/runs/34551618912), job `103115542075`,
`BUILD SUCCESSFUL in 23s`; compileJava/JUnit/build logs were inspected.
For the current continuation, consult the head-matched run and result recorded in PR #9; never reuse the
baseline green check as evidence for new code. The PR CI section is updated after publishing this batch.

Pure tests cover dispatch, registry, leases/arbitration, selection/geometry, rotations, notifications,
config migrations/file preservation, key chords, UI sessions/search/colors/layout, scan budgets/cursors/order,
copied slot snapshots, notification layout, nearest-candidate retention, theme preservation/accessibility,
module-list ordering/formatting and HUD measurement bounds.
**No Minecraft in-game run, screenshot validation or measured gameplay performance has been performed here.**
The local `./gradlew build` result covers compilation and JUnit only.
The scanner HUD exposes timing for future real measurements; its presence is not a performance benchmark.

Primary API sources inspected: [Fabric API 26.2](https://github.com/FabricMC/fabric-api/tree/26.2), especially
client lifecycle, screen, keymapping and render APIs. Known version differences:
`GuiGraphicsExtractor`/`extractRenderState`, `Identifier`, current key/mouse event records,
`KeyMappingHelper`, `LevelRenderEvents.COLLECT_SUBMITS`, `submitNodeCollector`, `ChunkPos.x()/z()` and `pack()`.
One earlier CI failure was direct access to private ChunkPos fields; corrected using accessors verified in
Fabric's 26.2 `ClientChunkCacheMixin`. Do not reintroduce 1.20/1.21 examples blindly.

### Required manual acceptance checks

- Flight/Step/Sprint/Fullbright/Freecam: enable/disable, death/respawn, dimension switch, disconnect/rejoin,
  player replacement and profile reload. Verify only owned state is restored; pre-existing effects survive.
- AutoEat/AutoTool: simultaneous activation, priority preemption, manual slot selection, screen opening,
  keyboard/mouse use-button holds, profile switching and old-player cleanup.
- Equipment events: damage an equipped item, change armor/offhand/mainhand, respawn; no stale previous-player values.
- UI: small/large GUI scales, keyboard navigation, modifier/mouse/Right Shift capture, duplicate conflicts,
  exact numeric entry, mixed-case/protected clipboard keys and invalid final values (no partial application).
- Themes: edit nested presets/colors, apply/cancel, GUI shortcut close, external screen replacement and disconnect.
  Test page navigation at GUI scales, high contrast on/off with custom colors, reduced-motion precedence,
  preset changes preserving accessibility and theme export/import. Preserve a deliberately unreadable theme file.
- Baritone: with a 26.2 Baritone actually installed, confirm `.goto <x> <z>`, `.goto <x> <y> <z>`,
  `.goto <waypoint>` and `.goto stop` each drive it, and that the client still starts and behaves with
  Baritone absent. The unit tests run the bridge's reflection against a stub carrying the documented
  API names and shapes, and the game test covers the absent case on a real client; **neither has ever
  called the real Baritone**, and only this check can.
- HUD scale: drag a widget in the HUD editor at 0.5, 1.0 and 2.0 and confirm it lands where the editor
  drew it, that a right- or bottom-anchored widget still reaches its edge, and that snapping and the
  safe margin still behave. The game test proves the HUD draws at a different size and that the theme
  value reaches the layout; it clicks nothing in the editor.
- Module List: old layout/config upgrade, disabling the controller, per-module hiding, each sort/alignment/case/color,
  background/strip changes, tiny viewport clipping and profile switches. Check editor bounds at each anchor.
- Inject a failing HUD renderer or width supplier: peers continue, one error is logged/notified, visibility preference
  survives and Retry reactivates a repaired component. Tiny component labels must stay inside selection bounds.
- HUD: notification bounds and animation after anchor changes, crowded/small screens, groups/locks/z-order,
  hidden components and overlap warnings. Enable scanner_debug only when diagnosing.
- All three scanners together at maximum settings: verify budgets, dense areas, chunks unloading/reloading,
  block/entity removal, changing filters/ranges and world replacement. Visual latency/partial observations are expected
  under limits, not a promise that every entity in a dense world is considered.
- Render isolation: failed overlay must not suppress peers; queued geometry from an old world must be skipped.
- **Mixin**: confirm the client actually starts with the mixin applied and that both injections fire.
  `required: true` with `defaultRequire: 1` means a failed injection is a hard crash at load, so this is
  the first thing to check in-game. Place and break blocks, trigger a piston or explosion for the
  section path, and watch BlockESP markers update without a rescan.
- TargetHUD: switch between all three layouts while a target is live; check absorption on a target
  with golden apples; confirm the bar does not slide when the target changes; confirm reduced motion
  disables the easing; confirm ping disappears for mobs and for players whose latency is unknown.
- After any module is verified in game, clear its `markExperimental()` call in the same commit that
  records what was tested. The badge is only useful while it is accurate.
- Localization: run the client in Turkish and in a language with no file at all; confirm the ClickGUI
  reads correctly in Turkish and falls back to English elsewhere, with no raw `agalarhack.*` keys
  anywhere. Confirm filtering and sorting still work in Turkish.
- BaseFinder: confirm it reports nothing with StorageESP off and says so in the module list; check a
  village and a real base both cluster sensibly; confirm a stable base does not re-notify each
  interval; confirm optional waypoint creation lands at the cluster centre.
- Macros: bind each of the three kinds, confirm a held key fires once, confirm nothing fires while a
  screen is open, confirm a macro targeting a missing module reports instead of failing silently, and
  restart to confirm persistence.
- SpawnESP: compare marks against a torch-lit area and an enclosed cave; confirm placing a torch
  clears the neighbourhood rather than leaving stale marks, and that "always" versus "night" matches
  whether the spot sees sky.
- Parkour with SafeWalk both on: confirm Parkour stands down rather than fighting the edge hold.
  Test at speed, while sprinting, in water and on stairs/slabs.
- ElytraInfo: confirm warnings fire once rather than repeatedly at the threshold, and that firework
  warnings stay quiet on the ground.
- ServerInfo: compare the estimate against a server whose real tick rate you know, confirm it never
  reads above 20, that it resets on dimension change, and that the lag warning fires once rather than
  repeatedly while the rate hovers at the threshold.
- Aliases: define, use with and without extra arguments, restart the client to confirm persistence,
  try to shadow a real command and to define a self-referencing alias, and hand-edit the file with
  nonsense to confirm only valid entries load.
- SafeWalk: walk off ledges with each mode, in singleplayer as well as multiplayer, and confirm the
  integrated server's own players are unaffected. Check it does not fight with Sprint or Speed.
- Projectile modules: have someone shoot at you and confirm the warning fires once, reads as an
  estimate, and does not fire for your own shots. Compare the trajectory overlay against where arrows
  actually land, since the simulator refactor must not have changed the path.
- Waypoints: add/remove/list from both dimensions, restart the client and confirm they persist, corrupt
  the file deliberately and confirm it is preserved with saving disabled, check the HUD arrow points the
  right way while turning, and confirm beams and labels respect render distance.
- ItemESP/Nametags: verify the caps hold in a dense area, that filters behave as whitelist and blacklist,
  and that labels stay readable rather than becoming a wall of text.
- BlockESP chunk cache: mine a tracked ore inside a scanned chunk and confirm the marker disappears
  immediately; reload the chunk, move the anchor and change filters and confirm rescans still happen.
- StorageESP: place a chest just after a sweep completes and confirm it appears before the next sweep;
  break it and confirm the marker goes.
- AutoRefill/InventoryCleaner/AutoRespawn: refill with a full inventory and with partial stacks;
  confirm InventoryCleaner drops nothing with an empty or garbage junk list, never drops enchanted or
  renamed items, and leaves the hotbar alone by default; confirm AutoRespawn does not fire on other screens.
- AutoArmor/AutoTotem/AutoWeapon/AutoRefill: swap with a full inventory, with a stack already on the cursor, while opening
  and closing the inventory mid-swap, during death/respawn and dimension changes, and while AutoEat/AutoTool are
  also active. Confirm no item is ever left on the cursor, that AutoTotem preempts AutoArmor, that a popped totem
  cancels the pending restore, and that a renamed armour piece is never auto-equipped by default.

### Manual acceptance for chat

- BetterChat: confirm timestamps appear on player chat, server messages and the client's own
  notifications, that seconds can be turned on, and that turning the module off removes them cleanly.
- ChatFilter repeats: have someone send the same line twice and confirm the second is hidden; have two
  people alternate the same two lines and confirm the window catches it; change one character and
  confirm it is shown. Reconnect and confirm the first line of the new session is never hidden.
- **Startup**: this is the batch that fixed a crash-on-launch, so simply confirm the client reaches
  the main menu and that the HUD editor shows the Movement Stats widget hidden rather than stacked on
  the branding line.

### Manual acceptance for tracers and row motion

- Storage tracers: turn them on near several container types and confirm each line takes its own
  colour, that lines still reach containers behind you, and that the frame cost is acceptable in a
  base with many chests.
- Module list motion: toggle modules on and off quickly and confirm rows slide rather than jump, that
  the HUD editor's box for the module list does not resize or jitter during the animation, and that
  changing the sort moves rows rather than flashing them all. Then turn reduced motion on in the theme
  and confirm both appearance and removal become instant.

### Manual acceptance for packet rates

- Turn on ServerInfo's `packetRates` and place the Packet Rate widget. Confirm the figure is plausible
  (tens per second while walking around, far more while loading chunks), that it reads "Packets off"
  with the setting disabled, and that it resets on reconnect rather than carrying the old server's
  rate across.
- Watch the frame time with the widget hidden versus shown; the counting path should be invisible
  either way, and this is the one change on a genuinely hot code path.

### Manual acceptance for the schema, confirmation and audit batch

- Confirmations: click Delete in the profile screen and confirm the dialog lists what is lost, that
  Escape and Enter both cancel, and that confirming actually deletes. Run `.waypoint clear all`
  without `confirm` and check nothing is removed.
- Schema versions: hand-edit a waypoint or alias file to `"schemaVersion": 99` and confirm the file is
  preserved with saving disabled rather than overwritten. Do the same to a profile.
- Trajectories: compare the overlay against where arrows, potions and experience bottles actually
  land, especially the potion families with their -20 degree offset. The constants are verified; the
  rendering of the arc is not.

### Manual acceptance for the HUD history and localization batch

- HUD editor: drag a widget, press Ctrl+Z and confirm it returns exactly where it was; Ctrl+Shift+Z
  to go forward again; make a new change after an undo and confirm redo is gone. Select several
  widgets and press Ctrl+D. Confirm the shortcut hints show the current depth.
- Error boundary: hard to trigger deliberately — if a chat module ever errors, confirm only that
  module is disabled and that the notification appears once rather than every message.
- Turkish: run the client in Turkish and confirm module descriptions read correctly in the ClickGUI
  and in `.modulesettings`, that module **names** are still English, and that search still finds
  modules by their Turkish description.

### Manual acceptance for the crit, portal, request and contrast batch

- CritInfo: jump and confirm it reads CRIT only while falling and not sprinting; confirm the charge
  percentage tracks the vanilla crosshair indicator.
- `.portal`: stand in the overworld and check the nether figure against actually building there;
  repeat from the nether. Confirm the waypoint lands in the other dimension and is visible on arrival.
- AutoAccept: configure phrases and a reply, have a friend send a request and confirm one command is
  sent; have a non-friend send the same line and confirm nothing happens; say the phrase yourself and
  confirm nothing happens; repeat quickly and confirm the cooldown holds.
- Contrast guard: pick a deliberately bad theme (dark grey text on a dark panel) and confirm the text
  becomes readable without losing the theme's colour; turn the guard off and confirm the original
  returns. Check both colourblind presets for on/off states being distinguishable.

### Manual acceptance for the fishing, face and profile batch

- **TargetHUD face** (unverified rendering): confirm the face draws at the right size and is not
  stretched, garbled or offset — the blit argument order is inferred from vanilla's own call, not
  observed. Confirm a skin with a hood or hair shows it, and that a mob card looks exactly as before.
- AutoFish: confirm one bite produces one reel and one recast, not two; confirm it does nothing while
  a screen is open or with no rod in the hotbar; confirm a missed bite does not leave it stuck. Try a
  laggy server, which is where the pending-action cancellation matters.
- Inventory widget: confirm durability bars and stack counts match the real inventory screen, that
  armour and the offhand appear above the rule, and that empty slots still outline.
- Profiles: describe one with a description and `#tags`, search for each, confirm an empty search
  lists everything, and confirm an old profile without metadata still loads. Bind a profile to the
  nether, confirm it applies on arrival and that the server binding does not reapply over it.

### Manual acceptance for the combat and colour batch

- Aura switch delay: fight two mobs at almost the same distance and confirm it stays on one rather
  than alternating; kill the held one and confirm it moves on immediately rather than after the delay.
  Set maxTargets above 1 and confirm each target gets a real hit rather than a spray.
- TriggerBot: with requireCritical on, confirm it holds until you are falling and not sprinting, and
  that it never waits forever on the ground. With reactionTicks set, sweep the crosshair across a
  passive mob and confirm nothing happens, then rest on it and confirm it fires. Confirm the weapon
  requirement blocks an empty hand.
- Performance: switch scanBudget to low in a dense area and confirm markers fill in more slowly but
  frames improve; confirm the scanner diagnostics HUD shows the new ceiling, not the old one.
- Rainbow: turn it on for Breadcrumbs and confirm the trail reads as a moving gradient rather than
  flashing in unison; turn it off and confirm the exact previous colour returns. Try it with a muted
  colour and confirm it stays muted, and with grey and confirm it is visible rather than staying grey.

### Manual acceptance for render culling

- Frustum culling: with BlockESP and StorageESP running in a dense area, turn on the spot and confirm
  markers appear and disappear at the screen edge without popping inside the view, and that nothing
  vanishes while still visible. Check a waypoint beam whose base is below the horizon still draws.
  Confirm tracers and breadcrumbs still reach targets behind you - they are exempt on purpose.
- Compare frame time in that dense area before and after; this is the change that should show up.

### Manual acceptance for the performance and lag batch

- Module timings: open the widget and confirm it fills in within a couple of seconds, that switching a
  module off removes it from the list rather than freezing its last figure, and that closing the widget
  stops measurement (the figures should restart from "sampling..." when reopened).
- Movement stats: compare the speed reading against walking, sprinting, sprint-jumping and elytra; walk
  into a wall and confirm the reading does not flicker to zero the way the old one did; take a portal
  and confirm the window clears instead of showing a teleport as speed.
- Ping spike and silence warnings: confirm each fires once rather than repeatedly, that the spike
  warning stays quiet for the first few samples after joining, and that turning a warning off and on
  again does not immediately re-fire for a condition that was already true.
- **Fullbright gamma mode** (new, untested): switch to `gamma`, confirm the brightness rises without a
  night vision effect appearing in the inventory, move the vanilla brightness slider yourself and
  confirm the module puts it back, then disable the module and confirm your original brightness
  returns. Disconnect while enabled and confirm the slider is restored there too. Note that a crash
  while enabled can leave the raised value in options.txt.

### Manual acceptance checks added by this batch

- BlockESP colours: turn on several categories at once and confirm ores, spawners and containers are
  distinguishable at a glance; set a custom `blockColors` entry and confirm it beats the built-in
  colour; turn `perBlockColors` off and confirm the sliders take over again.
- Death waypoints: die with the setting on and confirm the marker lands where you died with a beam;
  die again in the same spot and confirm one entry, not two; die three more times and confirm the
  oldest death waypoint goes and hand-made ones do not; rename a death waypoint and confirm it then
  survives pruning; die in the nether and confirm the cap still counts it.
- AutoWalk: confirm steering still works while it runs, that pressing the opposite key stops you
  without the module fighting back, that opening chat pauses it, and that walking into a wall turns it
  off with a notification after the configured time. Run it with Parkour on and confirm both act.
- Profiles: `.profile diff` two profiles you know differ, then diff one against the live config after
  changing a single setting. `.profile load <name> hud`, then a category, then a module name, and
  confirm nothing outside the selection changed - including which modules are enabled. Confirm a
  typo is refused by name rather than applied.

## Review of the addon and UI batch

Done against the checklist in the development rules (duplicated logic, stale settings, state
restoration, lifecycle, allocations, unbounded caches, render-thread scanning, input ownership,
duplicate keybinds, config corruption). Four things came out of it; everything else held.

- **The duplicate-command check only guarded addons.** `CommandManager.init()` still called
  `commands.add` directly, so a collision between two built-ins stayed as invisible as it had always
  been - both in the list, registration order deciding which answered. Built-ins now go through the
  same check, logged rather than thrown (crashing a player's client over a duplicate alias is the
  wrong trade) with the message in the swallowed-failure list so CI fails on the pull request that
  introduces one. There are no collisions today.
- **`CommandManager` cannot be unit tested at all.** Its static initialiser opens the alias and macro
  files through `FabricLoader.getConfigDir()`, so merely referencing the class throws
  `ExceptionInInitializerError` off-client. The check moved into `CommandNames` as pure logic, with
  nine cases. Worth remembering before writing any other test against that class.
- **A held `.look` aim survived a dimension change.** Coordinates are resolved to angles when the
  command runs, so carrying the aim across a transition points the player at a number that means
  nothing there - and it would take rotation control straight back off the `rotations.clear()` the
  world-change handler does. Now cancelled on `WorldChanged` and `Disconnected`. The 60-tick budget
  would have expired it in three seconds, which is three seconds too long. **Not covered by a
  scenario**: a dimension transition in the game test needs a reconnect.
- **A javadoc claim that the code does not make.** `AddonLoader` said a failing addon "loses its own
  registrations". It does not: what it registered before it threw stays registered and working, and
  the recorded counts already report how far it got. The javadoc says that now.

Checked and correct without changes: HUD scale stores offsets in logical space and resolves them the
same way, so a scale change moves nothing and writes nothing (anchors keep widgets on their edge and
the clamp is non-destructive, so lowering the scale back restores the position); Freecam's disable
path restores the previous camera entity only when it is still alive and in the same level, else the
player; `ChatMentions.keywords()` caches its parse against the raw setting string; `.look` at
priority 70 over Aura's 50 is deliberate and documented; no new keybinds and no new scanners.

### Manual acceptance for addons

The entrypoint path is verified by the game test; **the packaging is not**. Nobody has built a
genuinely separate addon jar and dropped it into a mods folder, so:

- Build a minimal addon from `docs/ADDONS.md` as its own mod jar, put it in `mods/` alongside this
  client, and confirm the module appears in the ClickGUI and the module list and its command runs.
- Restart with the addon still installed and confirm the module kept its settings and its keybind -
  that is the ordering claim (addons load before `loadModules`) being true in a real profile.
- Remove the addon jar and confirm the client starts clean with the orphaned settings ignored rather
  than refused.
- Install an addon that throws inside `onAgalarHackReady` and confirm the client still starts, the
  log names the addon's id, and `.addons` shows it as failed.
- Install two addons that register the same module name and confirm the second is refused by name
  with the client intact.
- Confirm `depends` does its job: launch the addon **without** this client installed and confirm the
  loader refuses to start with a readable message rather than crashing later.

## Environment and publishing notes for the next agent

Previous local work directory: `/workspace/scratch/ca15ca290945/Minecraft-Client` (transient; may disappear).
No AGENTS.md was present at inspection; check again in a fresh environment. Use the remote branch to recover.
This is an externally Git-backed project; do not duplicate the repository into a separate artifact store.

An earlier environment had no Gradle download and no `javac`; that is no longer true here. Verify in your own
environment before assuming either way, and never claim a build result you did not observe.
Direct git push lacked HTTPS credentials; the connected GitHub tools published Git trees/commits and advanced
one branch ref per batch. Every created tree was verified against the corresponding local commit tree.
Consequently **local and remote commit SHAs differ even when source trees match**. Prefer checking out the
remote branch fresh. If reusing the old worktree, compare trees and history before synchronizing; never force-push
or reset away another agent's/user's commits. Use non-force ref updates and recheck the live head before publishing.

Further architectural details: [docs/FOUNDATION_SERVICES.md](docs/FOUNDATION_SERVICES.md).
