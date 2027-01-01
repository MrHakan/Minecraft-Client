# Changelog

Releases are numbered **2.x.yy**: `x` is the major version and `yy` a two-digit minor update (see
[Version numbers](docs/GUIDE.md#version-numbers)). Every version needs a section here before it can be merged; CI
publishes the section as the GitHub release notes.

## [2.8.03] - 2027-01-01

- **It no longer stands still where the water gets deep.** To begin swimming one has to duck under, and on the edge of a shelf under the water the game holds back whoever ducks. It stood there for two to five seconds before it thought of another way.
  Now it steps off first. The same went for going down to the bottom from there: 245 ticks, and 74 now.
- **AutoGrind uses the table it has just put down.** At the bottom of a shaft it puts table and furnace into the wall, and there only their lower half is to be seen. It went by the middle, took them for out of sight, left them there and went to
  make others. Now whatever can be seen of a block will do.
- **It stands still while it digs in shallow water.** It kept jumping to stay afloat with the water up to its knees, and without ground under the feet one digs at a fifth of the speed. Out of a shaft with water running in it takes 280 to 350 ticks
  where it took 950 to 1,200.

## [2.8.02] - 2027-01-01

- **AutoGrind builds in the woods.** One tall tree nearby was enough for it to say that there is no clear, level spot, and to wait for you. How tall a tree is does not matter any more: it only cuts what stands where the building goes, and that has not changed.
  Hills are still not dug into further than eight blocks, and houses, lakes and cliffs still not at all.
- **It clears the whole place before it builds a portal or sets up the enchanting table**, as it does for a house. One block at a time, a tree in the frame of the portal made it stop with "Build plot occupied".
- **It takes its own cobblestone away again.** A step it had put down to climb on looked like somebody's wall to it when a building was to go there, and it waited for you to clear that. What others have built it still leaves alone.
- **It steps aside** when it stands with a shoulder in the place where a block is to go, instead of saying that it could not reach it.
- **No more wandering about on a way it knows.** Since 2.8.01 a journey that was interrupted once, as happens in the Nether, could go and look for its way in the caves below. The way back to the portal took up to seven times as long as before.
- **It does not brush the far bank when it swims round a corner.** The game lifts a swimmer out of the water there, and beginning to swim again takes most of a second.
- After `.grind resume` it tries again to clear a block that was in the way, and does not only look whether it is gone.

## [2.8.01] - 2026-12-31

- **AutoGrind uses the crafting table it makes.** Some way from its first table it used to make a second one, never put it down, carry it about and walk back to the first. Now it puts the new one down where it is.
  When there is not enough wood for another it goes back to the old one, up to 24 blocks, instead of looking for a tree. The same goes for furnaces.
- **AutoGrind digs no more than it needs.** With one block after the other in reach it never looked at what was lying there already: half of the time it dug 11 to 22 blocks of stone for six pieces. Now it is six, in 150 ticks on average where it took 240.
- AutoGrind no longer stops for a place to build at or a chest to open that it only sees from the top of a jump, and the status says how far the Nether portal is.
- **It knows how fast you are.** With **Speed** on, a potion, or too hungry to run, the pathfinder now plans for that: what a slow player digs through, a fast one walks round. Its runs over steps are thought out for that speed too,
  and it stops hopping along where running is faster.
- **It does not hop while it is shot at**, or while a skeleton takes aim. In the air it cannot step out of the way of an arrow.
- **It no longer takes the very same way twice.** Every journey has a line of its own: round the other side of a tree, a little to the left over a meadow. About one stretch in four now leads somewhere else altogether, and the others
  are 0.34 to 0.4 blocks apart where they were 0.13. The five people it was measured against are 0.42 to 0.85 apart. It costs 4 to 5% of the speed. **Pathfinder → natural** off goes without.

### Put right
- **AutoArmor leaves your elytra on.** It used to put a chestplate in its place, in the air as well. It also no longer puts on what is cursed to stay on.
- **AutoWeapon lets you eat.** It took the food, the potion or the bow out of your hand while you were using it. A cow, a villager or a friend only counts as something to fight once you hit it, so you can feed, shear and trade.
- **Tracers show with the setting they come with.** Lines from the middle of the screen began in the camera itself and were never to be seen, and the two other starting points looked the same. Now they begin at the crosshair, just under it, or at the bottom edge.
- **ESP shows through walls.** The boxes of ESP, StorageESP, BlockESP and ItemESP, tracers, waypoints and logout spots were hidden by any wall like everything else, and only the names came through. **throughWalls** in each of them turns it off.
  Lines are whole now, thicker on large screens, and the settings for how see-through they are do something.
- **Module keys work while you run with Ctrl or sneak with Shift.** Bound to R, a module now answers to Ctrl+R as well, unless another one is bound to exactly that.
- **A chat macro that begins with "/" is a command.** `/home` on a key was read out to everybody.
- **Importing a profile takes nothing but a profile.** A copied theme was taken in too, and emptied the profile of that name. An import no longer takes the place of a profile that is there.

### On the screen
- **The HUD keeps clear of the game's own.** The list of modules goes below the signs of your effects; info lines, keystrokes, radar and notices keep clear of the chat, the offhand slot, the bars of bosses and whatever a theme has in the corners. In a small window with a lot of chat, lists get shorter and the radar waits.
  A widget you have moved yourself stays where you put it.
- **It is not drawn over the debug screen (F3), open chests, the game's notices or the loading screen** any more, and stays hidden after F1.
- **Themes**: with Blindness or Darkness it is dark in them too. "Reduced motion" also stops the flicker, clouds and lamps in their light. Swamp grass takes their colours. At another HUD scale than 1 everything stays in its place, and in narrow windows the bars of bosses go below your own.
- Coordinates, durability and session time can be read in the **Light** theme, and so can the numbers in REDACTED's settings. A module that is switched off slides out of the list.

### Modules
- **AutoGapple** eats one apple where one is enough, ordinary ones first. **AutoEat** leaves rotten flesh, spider eyes, pufferfish, raw chicken, chorus fruit and suspicious stew alone.
- **AutoTool** counts Efficiency, and **Nuker** takes the best tool and gives back what was held.
- **BlockESP, HoleESP and SpawnESP** no longer blink while you walk. **SessionTimer, Breadcrumbs and LogoutSpots** go on after a death and in another dimension.
- **ChestStealer** leaves the menus of servers alone, and leaves a chest open that did not fit into your pack.
- **Nametags → hideVanillaTag** takes the game's own tag away from whoever has one of ours. **AntiAfk** only acts when nobody touches keys or mouse. **InventoryMove** leaves you standing while you type in the recipe book.
- **ChatMentions** no longer reports your own messages, and works where chat comes as system messages. **PlayerAlerts** tells of leaving without "enter" being on.
- **CrystalAura** breaks crystals with rotation on too. **Step** no longer lets you drop off edges with Shift or SafeWalk. **Flight** gives back the flying of the game mode you are in.
- Sprint's **omni** and FastClimb's **down** do something, and **CombatHistory** lists your last fights on the HUD. **Xray** says that it does nothing beside Sodium. Flight, AntiVoid and AutoLog say what they bring with them, and every text setting is explained.

### Settings and commands
- **Your files stay whole.** Settings, profiles, friends and targets are written beside the old file and only then put in its place. A broken one is kept as `<name>.broken-<time>`, and you are told at the title screen and in the first chat. A full disk no longer crashes the game or stops keys.
- **A profile that is bound to a server or dimension keeps what you change there.** It used to be gone the next time. Not after `.panic`. A profile also keeps its description and tags when it is saved again.
- Settings of an add-on that is missing for once are still there when it is back, and two games from one folder no longer write over each other's.
- **Names with spaces** work in `.goto`, `.fly`, `.patrol`, `.waypoint` and `.build`: `.goto Death 120 64 -300`. `.set` keeps all of a text, and "..." can be sent as a message.
- A preset theme leaves light, world and sounds off if you had switched them off. Macros and aliases say so when they could not be saved.

### On the way
- **It does not go back into a dead end it has got out of.** When something came in between on the way out, a monster or a step that did not work, it now and then forgot all about it and went in once more.
- **It does not turn back in the air.** When a jump did not go quite as it was thought out, it pulled back to a step it had passed already, and now and then came down on the pressure plate it was jumping over. It steers for the nearest harmless place now, does not land so close to a trap that it cannot stop any more, and brakes when it is not quite on its line past one.
- **It swims round the rocks in a lake** instead of climbing over each of them: coming into deep water costs most of a second every time, and it did not know that.
- **A journey no longer ends with "something went wrong"** when the player runs faster than the next stretch is thought out, which happened on slow computers.
- **It says when there is no way.** To the inside of a closed house, the numbers of a furnace or a place high up in the air, `.goto` built towers and dug about for ever. Now it knows at once when a place is shut in, and gives up when it gets no nearer.
- **`.fly` does not come down in lava or in the void.** It remembers the last place it could have landed, turns round before the rockets are too few to get back there, and stays inside the border of the world. A pause no longer counts as time in the air.
- **From the bottom of a mine** it goes up to take off, where it used to dig in any direction. Asked for something else in the air, it comes down first.
- **What others have built stays whole** also when it breaks at a touch: TNT, slime and honey, scaffolding, repeaters. Bamboo and chorus are no buildings, and are cut.
- It gets off a horse or out of a boat first, adds up what several falls will hurt, sees lava beside gravel that is about to come down, does not tunnel through ice that turns to water, does not step into cauldrons and hoppers, plans no long jumps with **sprint** off,
  and says why a journey is over when you die or go through a portal.

### AutoGrind in trouble
- **Badly hurt and hungry, it gets something to eat.** With three health or less and no food it used to stand still for ever. It hunts now when that is safe, and otherwise says so and goes on with the work. `.grind run` does the same.
- **It defends itself while it waits.** In a pause of its own, and after it has said that it needs you, it still fights, eats and gets out of lava. Not in the pause you asked for with `.grind pause`, which works while it waits by itself as well, and not while you are at the keys.
- **It gets out from under lava that falls into a narrow shaft**: a block over its head first, and then the way out, also when that is down or beside it.
- **Out of lava it climbs or flies.** Swimming takes more than a second for a block, and lava runs after you. It goes up an edge beside it, flies out, or puts a block down and climbs that, in this order. It flies only if it may: **Pathfinder → flight** says whether it may use Flight for that nowhere, in your own worlds (that is how it is set) or on servers too, where one may be kicked for flying. With Flight switched on by yourself it always
  may. It borrows it for that moment, high enough over a sea of lava not to be burnt, and gives it back on firm ground. **What it may do** in the AutoGrind window leads to these settings.
- **A campaign goes on from what has been achieved.** After a death, a failure or a new start it no longer begins with its first goal, does not dig up again what has gone into armour, tools or the portal, counts what lies in its chests, and goes home for what only the Overworld has instead of looking for trees in the Nether.
  It lights its portal again when something has put it out.
- **Houses stay whole.** Trees are not felled out of them, `.build` takes no stone or logs out of other people's walls, and cobbled yards and walls are neither a building plot nor in the way of one.
- **It eats** with a monster behind the wall, and golden carrots, stews, pies and other good food as well. After five tries that got nowhere it really does leave it to you.
- `.grind run` says at once when something is only found in another dimension, and takes blackstone for stone tools and furnaces. `.farm` and `.build` say so and wait when there is no more room.
- **It does not build on your roof.** A flat roof, a paved yard or a field was as good a building plot to it as a meadow. When there is no good place it waits for you to say so; it used to go on in the bad one after eight seconds.
- **It leaves a furnace with your things in it alone** and uses another one or makes its own. It used to give up.
- **`.grind run` says when the pack is full**, before it digs, and goes on by itself once there is room. It used to dig on for nothing.

## [2.8.00] - 2026-12-27

### It keeps running
- **Steps no longer stop it.** Up and down, over hills and down a slope, the pathfinder used to take every step by itself: run at it, jump, land, and brake in the air on the way
  down. Now it thinks the next second through before it moves, with the game's own physics, and takes the run that gets furthest and ends well: one jump for three blocks and the step
  behind them, and off a ledge at full speed. Hills take three quarters of the time they did, a step every third block about two thirds, and stairs down not much more than half.
- **It never runs for the sake of it.** A run that would hurt, trample a field, tread on a pressure plate or end beside the way is not taken, and where there is none it goes step by step as before.
- It jumps along more like a person does, and holds the key for it instead of tapping it.

### It gets out of dead ends
- **A bay longer than one can see is no trap any more.** It used to go in, find the end, come out, forget it and go in again, for ever. Now it remembers the ground it has passed and what led
  nowhere, comes out once and goes round.

### It gets along with your other modules
AutoGrind, `.goto`, `.mine` and the like know what else is on.

- **Jesus on? Then it walks on the water** and does not try to swim. It goes under only for something that is down there, and Jesus lets go of it for that long.
- **Step on? Then it walks up blocks** without jumping, and up walls two to four high when Step is set to that.
- **What would only get in the way waits and then carries on by itself**: AutoWalk, AutoSneak, AutoSwim, SafeWalk, Parkour, BunnyHop, LongJump, HighJump, Glide, Scaffold, Flight and AntiAfk while it walks, and Nuker, AutoMine,
  Surround, ChestStealer and InventoryCleaner too while it works. They stay switched on, and the module list says *(waits)* behind them. With Flight on it comes down to the ground first. **Pathfinder → othersWait** turns this off.
- **Freecam**: the camera is yours and AutoGrind goes on with the body. It used to stand still.
- Jesus no longer keeps you in the water when you swim against a bank.

### It looks about like a person
- **No two turns of the view are the same.** Some are quickest at the start, some near the end, some slow and some sharp, in the same measure as those of the people it was measured from. They used to
  have one shape. Over open ground it no longer takes the very same line twice either.
- It walks straight across a meadow instead of first aslant and then along.
- It no longer slips off a narrow wall because the view came round a moment later than it had thought. That was once in thirteen times over one wall in the tests, and none in 75 since.
- It no longer catches on the leaf of an open door, waits for ever to put a block of which hardly anything can be seen, or slips off a pillar while it is still turning round.

### Under the hood
- The search is up to half as fast again, and plans the next stretch more carefully while the one before it is being walked.
- A step that failed is held against the way it was tried from, and not against the place.
- What every kind of move takes is held against what the search takes it for, and the prices have been put right: a step down was priced at nearly twice what it takes.

## [2.7.00] - 2026-12-27

### The four game themes dress the whole world
They used to stop at menus, HUD and font. Now each of them goes for everything you see and hear.

- **ELDEN RING**: weathered stone, forged metal, olive grass and golden trees, under a golden mist with a tree of light on the horizon.
- **FALLOUT**: stained concrete, rust that runs down whatever is made of iron, dead straw and bare trees, water nobody should drink, dust that blows over the
  land, and all around it what is left of a city, with a mast whose lamp still blinks.
- **CYBERPUNK 2077**: black concrete and steel in panels with light in the joints, trees in cyan and magenta, a wet ground that mirrors what stands on
  it, and a skyline that goes all the way round and comes alive at night.
- **REDACTED**: a comic. Few colours laid on flat, ink around every edge, dots for shadow, white ground, purple trees, and a striped planet in the sky.
- **Every block, item and creature is repainted**, more than two and a half thousand pictures in each theme. Ores can still be told apart at a glance.
- **Sounds and music of their own**: menus, blades, shields, falling, dying, levelling up, breaking stone, bells and caves. ELDEN RING has a choir and strings,
  FALLOUT relays, a ticking counter and a small band on an old radio, CYBERPUNK 2077 synthesizers after dark, REDACTED typewriters, heavy doors and a trumpet after lights out.
  Whatever walks at night, doors and armour sound different too.
- **World**, **Light** and **Sounds** under **Theme** switch each of them off. High contrast leaves the game as it is.
- It works with Sodium and Iris installed, also with a shader pack on, and every change is now tested with both.
- All of it is drawn, painted and worked out for this client. Nothing is taken from the games the themes are named after, and the pictures are painted from your own copy of
  Minecraft while it loads. That takes a few seconds longer than before.

### A menu that gets out of the way
- **One window for everything.** Tabs along the top lead to Modules, AutoGrind, Targets, HUD, Profiles and Theme, and are in the same place on every screen.
- **Four times as many modules on a screen.** What is on is lit, what is off is a quiet word. What each one does is said in full at the foot of the window.
- **Settings open beside the list.** Switch, key, favorite and HUD take two lines. Settings that many modules share are folded away, and an arrow puts a changed one back.
- **The search looks everywhere**, and Enter switches the first thing it finds. **On**, **Favorites** and **With a key** are one click on the left.
- **Two menus instead of three.** Window does what Split did, and whoever had chosen Split gets it. The columns are one click away, fill the screen evenly, and show when a list goes on.
- **The HUD no longer writes over itself.** Radar, keys and coordinates make room for each other and for the hotbar until you move them. The list of modules leaves out what can be seen anyway;
  **Widgets** in ModuleList brings it back.

## [2.6.01] - 2026-12-27

### It swims
- **It swims flat out all the way**, as people do: lying in the water with the head out of it. Before, it kept its head under,
  ran out of air after forty blocks, and from then on stopped every eleven to breathe. It crosses 150 blocks of sea in about 800 ticks
  instead of 950, which is within a few percent of the fastest the game allows without potions or enchantments.
- It begins to swim in any water two deep that goes on for three blocks. It used to take six in a straight line. Once swimming it stays
  at it through shallows, round corners and right up to the bank, where it used to stop and tread water.
- It heads straight for the furthest point it can see across the water, up to 48 steps of the way ahead, instead of following the blocks.
- **From more than twelve blocks under water it no longer says that there is no way.** It goes by the air there really is, and
  when that does not last it comes up for breath first and carries on from there.
- It goes round lily pads instead of stopping at each one to dig it, and dives under something low only when it gets there.

## [2.6.00] - 2026-12-26

The pathfinder behind `.goto`, `.mine` and AutoGrind, rebuilt around two questions: is this going to hurt, and would a
person do it like that.

### It sees harm coming
- Before it uses a set of keys, it thinks them through to where they lead, with the game's own rules of movement. Keys that
  end in a fall, in lava, in fire, on a cactus or on hot ground are exchanged for ones that do not: slower, crouching, not
  at all, or back. In the tests its idea of where the player will be is never a ten-thousandth of a block off.
- It knows what a fall costs before it jumps: how far, onto what, in which boots, with which potions. Falls of up to three
  blocks and nine tenths are free, and it uses that. Hay, honey, slime and beds are there to be jumped on. With `maxDrop`
  raised, a fall is weighed against the way round, and it never spends so much that less than four hearts are left.
- Every block of the game that hurts is known to it, the ones new in 26.4 included: icicles, sulfur spikes, geysers, and ice
  that breaks under whoever stands on it. A test reads them out of the game itself, so a new one cannot be missed.
- It crosses magma crouching when there is no way round, and never digs away what a stalactite hangs from.
- Monsters are kept away from by what they can do and where they are going, not only by where they are, and it plans anew when
  one comes closer. The less health there is, the wider the berth.
- It runs from a creeper about to blow up and from lit TNT, steps aside for arrows and fireballs, and gets out of lava, while
  digging as well as on the way. On a journey it also puts itself out when there is water near.
- It goes round pressure plates, tripwires, sculk shriekers and turtle eggs.

### It moves like a person
- What is natural was measured, in eight hours of recordings of people playing: see [docs/HUMAN_PLAY.md](docs/HUMAN_PLAY.md).
- The view turns in smooth strokes that take as long as a hand takes for them, and rests in between. It no longer snaps to
  a block in one tick, and never turns faster than people do: 50 degrees a tick at the most, 70 when running from harm. AutoGrind looks at its tables, chests, animals and building blocks the same way.
- **Trees come down from the bottom.** It walks up to the trunk, crouches for the lowest log, takes the one above, steps into
  the gap, looks up and works its way to the top. What falls lands on it.
- It hops along while running straight on over open ground, which is also faster, and walks up stairs instead of jumping.
- Of the blocks within reach it takes the one next to where it is looking, rather than any.
- It turns round before it sets off, and looks at the ground some way ahead.

### New
- It leaps up a block across a gap of two, and down two blocks across any it can leap.
- It gets down from where it is too high to jump: it leans over the edge, puts a block against the wall two further down, drops onto
  that, and so on to the ground. Before, it stood on top of a wall or a roof of its own making and said there was no way.
- **Pathfinder** has three new settings: `natural`, `hop` and `crouch`. With `natural` off it turns and digs as fast as before.
- AutoGrind goes after an archer that shoots at it, also when the arrows miss.

### Fixes
- AutoGrind no longer builds the stone for its next tool or furnace into the column it climbs out of a hole on. It only kept
  what was in the recipe of the thing you asked for, dug the same stone again, and could give up over it.
- After breaking or placing something, AutoGrind no longer jerks the view back to where it was before. It leaves it there and lets go.

## [2.5.02] - 2026-12-25

### AutoGrind
- It goes on while another window is in front. Minecraft opens its pause menu when the game loses the focus, which
  stopped a singleplayer world and AutoGrind with it; that menu stays shut now for as long as something is at work.
- It goes on behind the chat, the client's own menus and any other screen, and so do `.goto`, `.mine`, building and the
  other journeys. Before, everything waited for the screen to close. A crafting table or furnace it opens in the
  meantime stays behind what you are looking at.
- Your inventory is still yours: while you have it or a chest open, nothing is moved about in it. The pause menu of a
  singleplayer world still stops everything, because it stops the world.
- It no longer uses a furnace while it swims. It took the nearest place the furnace could be reached from, which could be
  in the water, sank with the furnace open and began to drown. It goes ashore first now, and when it falls into the water
  at an open furnace it closes it, gets out and carries on.

## [2.5.01] - 2026-12-25

### AutoGrind
- Its house no longer stops halfway where grass grows. Grass on the plot hid whatever a block could be put against, and
  AutoGrind stood before it, tried a few times and asked for help. A block takes the place of the grass now.
- In a bastion it no longer asks for help when there is no room for the crafting table or the smithing table right beside
  it. It takes a block out of the wall, or goes to the nearest ground there is, as it already did for its other tables.

### Fixes
- In a small window, the number of modules that are on stood right against the longest category name in the menu, as in
  "Movement1". There is a space between the two now, with every theme.
- The hint "Search modules" was cut off in the smallest window with REDACTED and CYBERPUNK 2077. It is whole with every theme.
- The game no longer logs four errors about the licences of the fonts whenever it starts. The licences still come with the client.

## [2.5.00] - 2026-12-25

### The FALLOUT theme
- **FALLOUT** is a new theme under **Theme**, in the mood of the game of that name: one green on the dark glass of a
  terminal, buttons between square brackets, fine scan lines, and whatever you point at in inverse video. Once you save
  it, Minecraft wears it as well, with a ruined town of blocks behind the menus.
- Its HUD has health and food in cells in the lower corners, with armour and level under the food and a compass under
  the health. A heartbeat runs beside the number and quickens as health goes down, and low readings turn amber.

### The CYBERPUNK 2077 theme
- **CYBERPUNK 2077** is the other new one, in the style of the game of that name: thin red lines on maroon and navy,
  boxes with a cut corner, cyan for what is chosen, yellow for what matters, and a city at night in the rain behind the
  first menu.
- Its HUD has the health bar beside a badge with your level in the upper corner, hunger, armour and air under it, slots
  with a strip that tells how rare a thing is, and what you hold counted like ammunition: arrows for a bow, what is left
  of a tool, all you carry of everything else.
- A small map in the upper right turns with you and shows the surface, the time and the biome. It shows no players and no
  creatures, and makes room for effects, the module list and the scoreboard.

### Themes
- **Style** offers all five for any palette: **Tile**, **REDACTED**, **ELDEN RING**, **FALLOUT** and **CYBERPUNK 2077**.
- With another palette on REDACTED, quiet text under the mouse could be too faint to read. Every style now sees to it
  that it can be read with every palette.
- In a small window, long category names in the menu were cut off as soon as a number stood behind them.

## [2.4.00] - 2026-12-25

### The ELDEN RING theme
- **ELDEN RING** is a new theme under **Theme**, in the style of the game of that name: dark glass and olive mist,
  thin lines of old gold that fade out to both sides, letters with serifs, and a soft light on whatever you point at.
  Like REDACTED it covers the client and, once you save it, Minecraft: menus, containers, tooltips, toasts, boss bars and the font.
  A land of blocks under a tree of light lies behind the menus.
- The HUD is that game's as well. Health, hunger and armour are bars beside an emblem in the upper corner, and what you
  have just lost stays to be seen for a moment before it drains away. The slots are dark squares in thin frames with a
  glow on the chosen one, the level stands where runes are counted, and a compass runs along the top.
- **Style** offers all three, for any palette: **Tile**, **REDACTED** and **ELDEN RING**.

## [2.3.00] - 2026-12-25

### The REDACTED theme
- **REDACTED** is a new theme under **Theme**, in the style of the game of that name: torn black tape, sheets
  of paper on black card, red labels, ink, and nothing that lies quite straight. The menus, the settings
  and the client's HUD all wear it, and any other palette can be put on the style with **Style**.
- It dresses Minecraft too, once you save it: the title screen with a drawing behind it, every menu, button,
  slider and tab, containers in paper and ink, tooltips, toasts, boss bars and the font. Screens carry a label with
  their name and a barcode. **Minecraft too** in the theme switches that off and leaves the client dressed alone.
- Hearts, drumsticks and the hotbar are gone while it is on. In their place are numbers on strips of tape, a
  green cross with 13/20 and so on, for health, armour, hunger, air and the animal you ride, and a card of its own for
  every slot, the chosen one white and lifted. Health turns red and restless when it is low, and shows
  poison, withering and frost in their colours.
- Taking the theme off takes all of it off. It is not added to your resource packs, and those stay as they were.
- All of it is drawn for this client, by scripts that come with it, and nothing is taken from REDACTED. The pictures of containers
  are recoloured from your own copy of the game while it runs.

### The pathfinder in running water
- The pathfinder gets out at a doorway that water comes in at. It used to hang on the door jamb for ever, or
  try to swim up into the lintel. It swims into a current by as much as the current carries it aside, sprints
  against it where the water is deep enough, and goes another way when running water makes that the quicker one.

### AutoGrind
- When a creeper takes the furnace and the crafting table along in the middle of smelting, it makes new
  ones and goes on. It used to stand at the new crafting table for good, waiting for you to close a screen
  it had opened itself, and would then have left the new furnace without fuel.
- It goes all the way to what a hunted animal leaves. When a drop lay at the far edge of the next block it stood
  half a step too far away for two seconds, gave it up, and went looking for another animal.

## [2.2.00] - 2026-12-24

### Crystal PvP
- **CrystalAura** places and breaks end crystals where they hurt the target most and you least. What
  each would do is worked out beforehand with the game's own sums, armour, enchantments, difficulty and
  walls included; in a running game the prediction matches the health lost to a hundredth of a point.
  You set the least it has to do, the most it may cost you, and how much health is never touched.
- **AnchorAura** does the same with respawn anchors outside the Nether, and **BedAura** with beds in the
  Nether and the End. None of the three hurts a friend more than you allow.
- **Surround** walls your feet in with obsidian, also when you stand on the edge between two blocks.
  **AutoTrap** boxes a target in, and **HoleFiller** closes the safe holes near it.
- **AutoTotem** takes a totem as soon as a crystal nearby or a fall could kill you, whatever health is
  left, and can hold a golden apple, crystals or a shield in the offhand the rest of the time.
- **AutoGapple** eats golden apples when health runs low.

### Flying there
- `.goto` flies when the journey is long and you carry an elytra and rockets, and `.fly <x> <z>` always
  does. It walks out from under a roof, takes off, holds its height with four to six rockets per
  thousand blocks, goes round mountains and Nether pillars, puts on another elytra before the one you
  wear gives out, and comes down on solid ground without fall damage. Your chestplate goes back on
  afterwards.
- It flies in the Nether too, below the roof and clear of the lava.
- **Pathfinder** has `fly` and `flyFrom` for whether and from what distance.

### Finding bases
- **NewChunks** tells ground nobody has been to from ground that somebody has, by how water and lava
  have run.
- `.search <radius>` flies a widening square around you and saves every place with a lot of chests,
  shulker boxes and the like as a waypoint.
- **Xray** draws ores and what you put on its list, fully lit, and nothing else.

### More for the pathfinder to do
- `.follow <player> [distance]` stays close to somebody. `.patrol <waypoint> <waypoint> ...` does a round.
- `.clear` digs out a box and `.tunnel` a tunnel. Chests and the like stay where they are.
- A bridge started from the back edge of a block no longer stops there.
- Gathering no longer stands still for ever over a block that is just at the edge of reach.
- What has just been dug is given time to land. `.mine log 5` could come back with four, because the last
  one was written off while it was still falling.
- Something lying on the edge between higher and lower ground, such as grass beside farmland, is picked up.
  It used to walk off to the edge of the loaded world in search of a way to it.
- It walks round the water in a field instead of through it, since climbing out of there tramples the farmland.
- What failed once is not tried the same way again, whatever kind of move it was. It could share a hole with a
  piglin for ever, trying to put a block where the piglin stood, with a step out right beside it.
- A shut door is opened from behind as well. It used to stand in front of one for ever when the door
  lay along the far side of its block.

### Schematics
- `.build <file>` loads a `.schem`, `.litematic` or `.nbt` file from the `schematics` folder, where you
  stand or where you say, turned by 90, 180 or 270 degrees if you like. Files from older versions of the
  game are brought up to date.
- `.build start` builds it: digs out what is in the way, lays one layer after another with every stair,
  log, door and bed the right way round, climbs on scaffolding where it has to and takes that away again.
  What runs out it picks up around the site, fetches from chests nearby, or digs up when it can be dug up;
  for the rest it tells you what it needs and goes on once you have it.
- `.build materials` lists what is still needed, and **Schematic** shows what is missing or wrong.

### Supplies
- `.kit save <name>` remembers what you carry; `.kit get <name>` stocks up to it again from the chests
  around, or at your waypoint called `base`. `.kit swap <name>` puts everything else away first.
- `.farm` walks the field around you, harvests, plants again and puts the harvest into the chests beside it.
  AutoFarm now takes nether wart and sugar cane as well.
- **AutoTrade** sells and buys what is on its lists as soon as a villager is open, enchanted books by
  enchantment included. `.trade` calls on every villager around.
- **AutoFish** reels in once more when the bobber is still out a second after a bite. A click that came to
  nothing used to cost the fish.

### AutoGrind after diamond
- `.grind survival max` finds the netherite upgrade template by itself: it looks for a bastion, goes
  through its chests until one has it, and copies it. Before, it stopped and asked you to get one. A
  bastion stays the most dangerous place of all, and it may well die there more than once.
- It fights piglin brutes, hoglins, ravagers and vindicators from three blocks up, where they cannot reach
  it, leaves piglins alone that leave it alone, and gets out of lava before anything else.
- After dying in the Nether it goes back through its portal for what it dropped.
- A monster that sees it but cannot get to it, as from down a pit or over a gap, no longer keeps it from
  its work for ever. It waited for the monster to come, and the monster could not.
- It no longer digs away what holds lava back when the lava arrived after the way was planned, nor gravel
  with lava on top of it.
- It no longer digs up the last block it has just placed, clears the opening of its portal before
  lighting it, waits in the portal instead of asking for help, and never digs through a portal's frame.

### Addons: API 2
- Addons can listen to events, put widgets on the HUD that you can move in the editor, and show
  notices. One that fails is switched off by itself.
- An addon written for API 1 still works, but one that asks for exactly version 1 has to ask
  `AgalarHackApi.supports(1)` instead.

## [2.1.00] - 2026-12-24

### Minecraft 26.4.1
- The client now targets Minecraft 26.4.1, with Fabric Loader 0.20.1 and Fabric API 0.170.1+26.4.1.
  It does not start on 26.2; stay on 2.0.13 there.
- Your settings, profiles and macros carry over. Minecraft changed how it numbers keys and mouse
  buttons in 26.3, so key binds are now stored by name and the old numbers are converted the first
  time they are read. A file from a newer version is left alone rather than overwritten.
- Attacks made by modules count again: from 26.3 on the game sends the swing separately, and without
  it the server never restarts the attack charge.

### New interface
- Every screen is redrawn around one look taken from Iznik tiles: cobalt, ivory, turquoise and red,
  with an eight-pointed Seljuk star for a logo, a lamp and a switch. The seven colours of a theme
  still decide everything, so your own themes keep working.
- Three module menus to choose from, under **Layout** in the menu or with `.gui window|panels|split`:
  one window with a category rail, one panel per category that you can drag, or a list with the
  chosen module's settings beside it.
- Binding a key no longer opens another screen. Click the key in the module's own settings and press
  the new one; Escape cancels and Delete unbinds.
- Searching finds a module by its abbreviation inside a word, and no longer lists everything for some
  short searches.
- The update check compares version numbers and says whether you are behind, up to date or ahead, and
  which Minecraft version a release is for.

### Getting around: a pathfinder of our own
- `.goto <x> <z>`, `.goto <x> <y> <z>` and `.goto <waypoint>` walk you there without any other mod.
  The way is worked out by the client itself: it runs, jumps, swims, climbs ladders, opens doors and
  gates, leaps gaps of up to three blocks, sprint-swims through deep water, digs through stone,
  bridges gaps and lava, and pillars up out of holes. It keeps away from lava and monsters, dives no
  further than one breath lasts, never digs where a liquid would come in, and leaves chests, doors and
  anything somebody built standing unless you allow it.
- `.mine <block> [count]` finds, walks to, digs and picks up blocks: `.mine diamond 8`, `.mine log 32`.
  A big vein is worth a longer walk to it than a single block next door.
- `.panic` stops all travelling, mining and AutoGrind, besides disabling every module.
- Baritone is no longer needed and no longer used.
- The new **Pathfinder** module draws the way ahead and holds the settings: digging, building, leaping,
  sprinting, avoiding monsters, and the furthest fall.

### AutoGrind can be left alone
- It has a screen of its own in the menu: campaigns and every item it can get, what each would still
  take, and the plan with the step it is on while it works.
- It walks, digs and gathers for itself, wherever that takes it.
- It fights off what attacks it, runs archers down, steps back from a creeper about to blow, and once
  badly hurt gets away, eats and waits until it has healed.
- When it dies it gets up again, goes back for what it dropped, and carries on.
- A campaign no longer needs a level field. Without one it takes the spot with the least to dig away and
  clears it, trees included. It still never touches what somebody built.
- Each stage starts with one trip for everything raw it is going to need, instead of one for every item,
  and useful ore within reach is taken along the way.
- Wood is cut before going underground, a new crafting table is made rather than walking far back to
  the old one, and the stone a furnace or a house needs is not used up on bridges.
- It hunts whichever animal is nearest, makes doors of whichever wood there is, and throws away what a
  campaign has no use for when there is no chest yet, outdated tools included.
- A pause is tried again by itself, and only one that keeps coming back waits for you. New: `.grind pause`.
- `.grind travel off` makes it stay where it is and ask you to move.

### 37 new modules
- Combat: AutoClicker, BowRelease, Velocity.
- Movement: AirJump, AntiVoid, AutoSneak, AutoSwim, BunnyHop, FastClimb, Glide, HighJump,
  InventoryMove, LongJump, NoJumpDelay, Pathfinder, ReverseStep, Spider.
- Player: AntiAfk, AutoLog, AutoMine, ChestStealer, FastBreak, FastPlace, MiddleClickFriend.
- Render: EffectTimers, ItemCounter, Keystrokes, LogoutSpots, NoWeather, Radar, TntTimer, Zoom.
- World: AutoFarm, AutoTorch, Nuker, Scaffold. Misc: NameProtect.
- Each one is tried in a running game on every build, off and then on, and has to make a measurable
  difference. Servers with an anti-cheat may still refuse what the movement modules do.

### Fixed
- Blocks dug by AutoGrind reach the server as one uninterrupted dig. Until now vanilla called each one
  off a tick after it began, so the server was told start, stop and then finished.
- AutoEat and whatever else uses an item for you no longer opens the furnace, chest or door you happen
  to be looking at. It sneaks first.
- What modules take out of a crafting table or a furnace goes on top of more of the same. Thirty-two
  torches took eight slots.
- A stack that a slow server leaves on the cursor goes back into the inventory. Until now it stopped
  every module that moves items until you opened the inventory yourself.

### Internal
- Digging, bridging and travelling are covered by obstacle courses and by journeys across generated
  country in the client game tests; the route search has unit tests against drawn worlds.
- The headless game tests use EGL, because Minecraft's move from GLFW to SDL left Xvfb without a
  usable window.

## [2.0.13] - 2026-10-10

### Internal
- The dedicated-server game tests now run in CI on every pull request and `main` push; the
  repository owner accepted Minecraft's server EULA for this automation. They connect to a real
  dedicated server, watch the packet counters fire, equip armour across the socket, disconnect and
  reconnect. New: the same equip with every client packet held back 150 ms, so clicks are still in
  flight when the next is due. It finishes with one helmet equipped and nothing duplicated or lost
  (400 ms against 249 ms without the lag, 19 packets held back, locally).
- The first Netherite Upgrade template stays a documented limit of AutoGrind: looting a bastion
  cannot be proved by any deterministic test world, so it is left to the player on purpose.

## [2.0.12] - 2026-10-10

### Added
- A visual acceptance list, `docs/VISUAL_ACCEPTANCE.md`, and a game test that runs its automatic
  half on every pull request. The ClickGUI is shot under Default Dark, AMOLED, Light and high
  contrast at GUI scales 1 to 4 (in a window enlarged for it), and checked for widgets outside the window, the
  theme's accent actually on screen and the light theme being the brightest. ESP's box must sit
  where the target's bounding box projects through the camera (it does, within 1-3 px), ESP labels
  and Nametags above it and centred, and the TargetHUD face patch must hold a skin. CI uploads every
  frame as the `visual-acceptance` artifact for the checks only a person can make, which the list
  marks as human approval. Findings for review so far: the Light theme leaves the search box
  black, and at GUI scale 4 the ClickGUI's quick-action labels are cut and module rows overlap
  their on/off buttons.

## [2.0.11] - 2026-10-10

### Fixed
- On a crowded server ESP, Nametags and the other entity overlays show the entities nearest to you
  again. The shared entity walk inspects at most 4,096 entities a tick, and past that it used to
  read them in arrival order, so the nearest could be skipped entirely: with 5,000 entities and the
  nearest 500 arriving last, none of ESP's 256 targets was among the true nearest 256. Past the cap
  the walk now reads the nearest first (256 of 256 in the same test). Below the cap nothing changes.
  Ordering costs about 0.3 ms a tick with 5,000 entities.

## [2.0.10] - 2026-10-10

### Fixed
- Hunting no longer leaves meat lying on the ground. After a kill it walked to the block where the
  animal died and waited there, but death drops scatter and often land two or three blocks away,
  out of pickup range; the hunt then gave up on the drop and went looking for another animal. It
  now walks to the dropped item of the kind it is hunting, within six blocks of the kill. This made
  the real-Baritone hunting test fail about half the time.

### Internal
- Crowded-server budgets are measured. A new game test times a fresh BlockESP scan while ESP and
  Nametags walk a crowd every tick: 27 ticks alone, with 1,500 entities and with 5,000, because
  entities and blocks are separate allowances in the shared scan budget. The scanner's tick cost
  grows from 0.25 ms to 0.63 ms and 1.28 ms, and past the 4,096-entity observation cap a tick
  spends exactly the cap. The test also records the cap's known cost: the walk reads the render
  list in arrival order, so when the nearest 500 of 5,000 entities arrive last, none of ESP's 256
  targets is among the true nearest. That is the next item in the plan.
- Trajectories was measured and left as it is. In the same scene its path costs 20-50 us a frame
  for ordinary throws and 70-80 us at worst (straight up, 300 steps), about a quarter of ESP with
  256 targets in view, so the planned single-query rewrite would not pay for itself.
- The real-Baritone hunting scenario starts from a known player state (full health and food, an
  empty inventory) rather than whatever the earlier scenarios left. A failure now reports health,
  food, free slots and the pause reason, and the Baritone step prints the failing assertion instead
  of only Gradle's stack trace.

## [2.0.09] - 2026-10-10

### Changed
- ESP no longer builds labels or boxes for targets outside the view. With 256 targets in front of
  the player ESP costs 18% less a frame (354 to 290 us measured locally over five 120-frame windows,
  labels 201 to 161 us, boxes 152 to 129 us); with them behind the player, 86% less (361 to 52 us).
  Tracers are still drawn to every target, on screen or not. Labels read exactly as before: the
  distance and health are formatted without `String.format`, with a fallback wherever rounding
  could differ, and a label is only skipped when the space it could occupy is out of view.

### Fixed
- A Windows checkout no longer fails the build in `ModuleDocsTest`: `docs/MODULES.md` is checked
  out with LF line endings regardless of `core.autocrlf`.

### Internal
- The Module Timings store keeps each overlay's labels and lines apart as well
  (`OverlayTimings.slowestParts`), which is how the ESP cost above was split. The widget still shows
  the totals. The overlay frame cost scenario now faces the targets before measuring and logs both
  passes, and a new check confirms ESP draws no labels or boxes for targets behind the player while
  still drawing all 256 tracers.

## [2.0.08] - 2026-10-09

### Added
- Hunting looks for animals instead of pausing at once. With no suitable animal within 64 blocks
  and Baritone available, a food goal walks a fixed round of lookouts around where it started
  (eight on a ring 48 blocks out, eight at 96, clockwise from east) and hunts the first animal that
  comes into sight; a lookout Baritone cannot reach is skipped, and after the full round, about 160
  blocks out, it pauses with a clear message. Without Baritone nothing changes. The real-Baritone
  test fetches beef from a single cow 100 blocks away that the client had not even loaded.

## [2.0.07] - 2026-10-09

### Added
- The survival campaign picks its build plot. Starting on rough ground no longer means building
  into a hill or a tree and pausing at the first blocked placement: the campaign looks up to 16
  blocks around the start, once, for the nearest clear, level plot that fits every building of the
  chosen tier, and keeps the old spot two blocks east of the start whenever that already fits. When
  nothing fits it pauses straight away and says so; `.grind resume` builds at the old spot anyway.
  The search reads each column once from loaded chunks and took at most 10 ms in the game tests,
  where a test arena with a pillar on every third column is refused until a clean patch is opened.

## [2.0.06] - 2026-10-09

### Added
- The survival campaign takes stored supplies back. A goal that cannot be made from what is carried
  first visits base storage chests that hold part of its recipe chain (within 64 blocks with
  Baritone, within reach without it) and takes what it needs, preferring finished items such as
  ingots over smelting carried ore. Renamed, enchanted and nearly broken stacks are left alone, two
  inventory slots stay free, and a chest that cannot be reached is skipped rather than pausing the
  campaign. A game test has a goal make an iron pickaxe in an area with no ore, from ingots and sticks
  AutoGrind had deposited earlier, beside a renamed stack it must not touch.

### Internal
- AutoGrind's inventory helpers (counting by generic name, hotbar and tool preparation, crafting
  grid clicks) moved out of `GrindExecutor` into `GrindItems`, leaving the executor at about 340
  lines of lifecycle, planning and campaign state. Same compiler-guided move as 2.0.04 and 2.0.05:
  the 225 moved lines match the originals apart from the executor prefix. No behaviour change.

## [2.0.05] - 2026-10-08

### Added
- The Module Timings developer widget now also shows the costliest world overlays per frame
  (labels and lines together, over the last 120 frames), under the existing tick costs. Like the
  tick figures, it measures only while the widget is open; otherwise an overlay frame costs one
  extra call. A game test checks the five entity overlays are each measured with 300 entities in
  view.

### Internal
- AutoGrind's Baritone travel, its crafting table and furnace bookkeeping, and its reach, sight and
  aiming checks moved out of `GrindExecutor` into three collaborators (`GrindTravel`,
  `GrindStations`, `GrindReach`), taking the executor from 814 to about 590 lines. The move was
  compiler-guided like 2.0.04's: the 210 moved lines match the originals apart from the executor
  prefix, and callers changed only in which object they ask. No behaviour change.

## [2.0.04] - 2026-10-08

### Internal
- AutoGrind's six step types (gathering, moving an offhand ingredient, placing and opening a
  station, crafting, smelting) moved out of `GrindExecutor` into their own classes, so the executor
  drops from 1,650 to about 810 lines. The move was compiler-guided: the moved code reaches the
  executor's shared state only through an explicit reference, and apart from that prefix and
  constructor formatting it is line-for-line the code it was. No behaviour change.

## [2.0.03] - 2026-10-08

### Internal
- The world overlay renderer is split by overlay family. Each module's overlay is one small class
  in `ui/overlay` (entity, block and path families), drawing primitives live in one helper, and a
  single ordered list drives labels and lines. Method bodies were moved unchanged, the draw order
  and per-module failure isolation are the same, and a unit test pins the order. No visible change.

## [2.0.02] - 2026-10-08

### Verified
- PlayerAlerts and SessionTimer are no longer marked UNTESTED. Each now has a real-client game test:
  PlayerAlerts sees a second player the client receives over the connection come into view and
  leave it, and SessionTimer is checked against measured time, resets when it is switched back on
  and honours `showSeconds`.

### Performance
- A module's keybind is parsed once per change instead of twice per tick for every module.

## [2.0.01] - 2026-10-08

### Release process
- A version is released once. CI publishes a release only when no `v<version>` tag exists, so a push
  that does not raise `mod_version` (documentation, tests) no longer produces a duplicate release.
  A pull request that would not publish one says so in a CI warning.
- Release tags are now `v2.x.yy` instead of the CI run number, and the release notes come from this
  file. CI fails a pull request whose `mod_version` has no section here.
- One release path: the separate tag-triggered `release.yml` workflow is removed. Raising
  `mod_version` and adding notes here, then merging to `main`, is how a release is cut.

## [2.0.00] - 2026-10-08

First release under the 2.x.yy scheme; the previous release was 26.2.7.

### Fixed
- The HUD branding, Control Center and update checker showed version 26.2.5 on 26.2.7. The version
  now comes from the mod's own metadata.
- The HUD editor outlined, snapped and overlap-checked Info, Target HUD and Movement Stats at fixed
  sizes rather than the size they draw.

### Performance
- Removed per-frame allocation from HUD layout lookups, HUD draw order, service lookups and the
  Module List rainbow.
- Friend lookups are constant-time instead of lower-casing the whole list per call.
- Block and item id strings are cached for the session in BlockESP, StorageESP, ItemESP and
  InventoryCleaner.
- ESP colour and fade settings are read once per pass instead of once per target.
- ESP, Tracers, Nametags, ItemESP and ProjectileESP share one entity walk per tick: an entity costs
  one scan budget unit however many of them look at it, so busy servers no longer make them
  truncate each other.

### Versioning
- Releases are numbered 2.x.yy; the build rejects any other `mod_version`.
