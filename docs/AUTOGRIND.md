# AutoGrind

`.grind survival` starts the full survival campaign in the Overworld. Its buildings go on the
nearest clear, level plot: on open level ground that is the spot two blocks east of the start, as
before; otherwise the campaign searches up to 16 blocks around it once, in loaded chunks, for a plot
that fits every building the chosen tier will put up (the iron house, the diamond annex and walkway,
the max portal and enchanting area). A plot fits when nothing but grass-like blocks stands in the
build volume, the ground is solid rather than water, at most two blocks low anywhere, and level under
at least 80% of the floor. Ground is what the world is made of, two blocks thick at least: a roof, a paved
yard or a field is somebody's and no plot, however level it is, and so are cobblestone, mossy cobblestone and
dirt path with nothing on top of them. When nowhere is level it takes the plot
that needs the least digging, and cuts the hill, the trees and the grass out of it before building; it
never digs up anything that looks built. Only when everything around is water, cliffs or somebody's
house does it pause and say so: move and start again, or `.grind resume` to build at the default corner
anyway. It never does that by itself.
`.grind status` reports the current milestone or actionable pause, `.grind stop` cancels it, and
`.grind resume` continues the same task after a pause. A new campaign in the same loaded world
reuses its base location and works out from what is worn, carried, stored and built
[what is still to be done](#what-is-still-to-be-done); a base chosen for a lower tier is not re-checked for a higher
one. Disconnecting or loading an unrelated world clears the base.

The quickest way in is its screen: **AutoGrind** in the menu, or `.gui` and then AutoGrind. It lists the
campaigns and every item it can get, says what each would take on top of what you carry, and shows the
plan with the step it is on while it works.

![Six steps: wood, stone tools, food, coal, a furnace, and iron from head to foot](showcase/autogrind.jpg)

![The AutoGrind page of the menu, with the three campaigns and the items it can get](showcase/menu-autogrind.jpg)

| Command | Result |
| --- | --- |
| `.grind survival iron` | Bare hands → wood/stone tools → food → iron tools and full armor, shield, bucket, torches → 5×5 starter house and surplus chest. |
| `.grind survival diamond` | Iron campaign, then diamond tools/full armor, a larger food reserve, and a 7×7 storage annex with three categorized chests and a connecting walkway. |
| `.grind survival max` | Diamond campaign, then a Nether portal, ancient debris, upgrade-template duplication, full Netherite tools/armor, an enchanting area with 15 bookshelves, and level-30 vanilla enchanting offers. |
| `.grind survival` | Same as `max`. |
| `.grind run <item> [count]` | Execute one supported item goal, including its tools, stations, crafting, smelting or smithing prerequisites. It says so at once when part of that is only found in another dimension. |
| `.grind pause` / `.grind resume` / `.grind stop` / `.grind status` | Wait where it is, go on, give up, or say what it is doing. |
| `.grind <item> [count]` / `.grind plan <item> [count]` | Read-only inventory plan. |
| `.grind travel on` / `.grind travel off` | Let it walk, dig and gather by itself (the default), or stay put and say where to go. Campaigns switch it on. |

## Looking after itself

A run is meant to be left alone. What used to stop it is now dealt with:

- **Attacked.** `GrindGuard` drops the work and fights anything hostile that comes within reach, goes for
  an archer that has hit it, and steps back from a creeper that has started to blow. It leaves alone what
  is not hostile until it is, and does not go looking for fights.
- **Outmatched.** Piglin brutes, hoglins, ravagers and vindicators win against anybody who stands on the
  same floor. As soon as it sees one coming it puts three blocks under its feet, which none of them can
  reach up to, and fights from there. That takes three spare blocks and room overhead.
- **Hurt.** At seven health points or fewer it gets away from what is near, eats, and waits until it has
  fifteen again. It gets away only from what it can see: one behind a wall, or one that is after nobody, does not
  keep it from eating. It eats whatever feeds and does no harm, golden carrots, stews and pies included; golden apples
  it keeps. Without food it goes to find some first, since nothing heals without, however little health is
  left; `.grind run` does so as well, but looks no further than the first ring of lookouts.
  That badly hurt it hunts only by day, out in the open and where no monster looks on. When there is none to be found it says so, goes on with the work, and looks
  again after five minutes. A client is not told when a world has natural healing switched off. After twenty
  seconds on a full stomach without getting any better it says that nothing heals here, and goes on too.
- **Lag.** When dug blocks come back it waits longer between them, and what a late correction leaves on
  the cursor is put back into the pack.
- **While it waits.** In a pause of its own, and after it has said that it needs you, it still fights, eats, heals
  and gets out of lava. In the pause you asked for with `.grind pause` it does not, and as soon as you walk,
  jump, sneak, hit or use something it lets go of the controls. It goes back to fighting once you have left the keys alone for five
  seconds and have no screen open; out of lava and away from a creeper about to blow it gets as soon as you let go.
- **In lava.** It drops everything and makes for the nearest dry spot. When it comes down a narrow shaft from above,
  it puts a block over its head first, and with nowhere to go it closes the side it runs in from. Where
  that will not do and swimming would take too long it flies out, where Pathfinder's `flight` lets it: by
  default only in your own worlds, for a server may kick for flying. It never digs away what holds lava back,
  gravel with lava on top of it included, and looks again right before every dig.
- **In the water.** It dives no further than one breath lasts, comes up when it runs short, leaves ore
  at the bottom of deep water alone, and waits to heal on dry land. Tables, furnaces and chests are used from
  dry ground; when it falls into the water at an open one, it closes that, gets ashore and goes on.
- **Another window, another screen.** It goes on while the game is not the window in front, and behind the chat,
  the client's menus and any other screen; what it opens meanwhile stays behind yours. With your inventory or a
  chest open it goes on until it needs the pack, and waits for you there. A singleplayer world stands still behind
  its pause menu, so there everything waits.
- **Killed.** `GrindRevival` respawns, walks back, picks up what was dropped, and plans the rest again from
  what has been achieved by then. After a death in the Nether it goes back through its own portal: what is dropped
  keeps while nobody is near, and once that is picked up it goes on there. For what only the Overworld has, such as a
  new pickaxe, it goes home and then comes back. It leaves drops alone that are further than 900 blocks, and gives up after
  dying more than four times.
- **Hungry.** It eats before it gets slow, and hunts when the food is gone, whichever animal is nearest.
- **Full.** With a chest at home it takes the surplus there. Before there is one it throws away what a
  campaign never needs, such as andesite, seeds and rotten flesh. Food, ore, tools, named and enchanted
  things are never thrown away. `.grind run` throws nothing away at all: with no room for what it is to get it
  says so before it digs, waits, and goes on by itself as soon as there is room.
- **Somebody's furnace.** One with other things in it is left as it is, and another one used or made.
- **Stuck.** A pause is tried again after eight seconds, and soon after your inventory closes. Only one that
  comes back five times over with nothing got done in between is left for you, wherever it was each time.
  `.grind pause` is yours and stays until you resume.
- **The portal is out.** It lights it again with its flint and steel, on either side.

Each stage of a campaign starts with one trip for everything raw it is going to need (`GrindSupplies`
counts the whole stage as one recipe), and ore that is wanted later is taken when it can be touched from
where the player is standing anyway.

## What is still to be done

A plan is made anew after a death, after a failure and when a campaign is started again, and it does not begin at
the beginning (`SurvivalProgression.left`):

- Gear counts when it is worn or carried, and so does anything better.
- A house, the portal and the enchanting area count when they stand, or stood when they were last seen. A hole in
  one is mended.
- A pile of raw material is no goal in itself. Of the 49 diamonds, 18 obsidian, 32 debris, 32 gold and 8 templates only
  so much is still wanted as the pieces take that are not made yet, with scrap, ingots and the campaign's own chests
  counted in. When the last piece is made, nobody goes through the portal any more.
- Food that has been eaten and torches that have been used are not replaced, but with nothing left to eat there is
  another hunt.

What only one dimension has is fetched there: in a campaign every gathering task knows where it has to be, and goes
through the campaign's portal by itself in either direction.

## Progression and world interactions

`SurvivalProgression` defines milestones rather than one stale inventory estimate. Each item
milestone compiles a fresh `GrindExecutionPlan` from live inventory. Carried higher-tier equipment
satisfies earlier-tier campaign milestones, and equipment tasks wear stronger armor and equip the
shield through `InventoryService`. Tools and furnaces are made of cobblestone, cobbled deepslate or blackstone. Worn diamond armor is safely moved into inventory before smithing.
A resource goal can rebuild its prerequisites if its pickaxe breaks, with bounded retries.
Pickaxes with at most one durability point remaining do not satisfy gear goals or planning stock;
gathering also checks harvesting capability and Silk Touch before it starts.

Food tasks hunt loaded adult cows/pigs/sheep/chickens, excluding named animals. They use vanilla
attack cooldown, line of sight and `RotationService`, then walk to the real drops of the hunted
item within six blocks of the kill (death drops scatter) and wait for the pickup. Carried wheat can be
made into bread; meat is cooked in a furnace. Campaign upkeep eats ordinary food through the shared
inventory lease, excluding golden apples and poisonous foods. Smelting uses eight-item batches per coal and may retain surplus output.

Buildings use ordered, exact world placements: a raised floor, walls, roof, door, lighting and
fixtures. The annex contains three separated single chests for building materials, minerals and
other surplus. Sorting keeps equipment, templates, food and useful supplies carried and preserves
custom-named items. Doors are made of
whichever wood there is most of. Transfers use captured menu ownership, one click per tick and cursor
recovery; full chests pause, and so does a plot with something built on it. Gathering leaves everything the
campaign placed alone; cobblestone comes from natural stone, deepslate and blackstone and logs from trees, never
from a house. `HouseRules` tells them apart, for `.build` as well. Logs are a tree's when they carry leaves that have
grown there, touch nothing that people put up, and stand in no wall and round no room. Stone is ground when it is
more than one block thick and three blocks away from anything built. What is in doubt is left alone.
Portal/enchanting obsidian is collected together before building the portal. A build requests small batches of
materials rather than filling inventory with an entire house at once.

The max campaign gathers spare diamonds for copying templates before entering the Nether. The first
Netherite Upgrade template comes out of a bastion chest, and until 2.1.00 that was left to the player.
Now `GrindLootTask` looks for a bastion along a widening square, tells one by its bricks in the loaded
chunks, and goes through its chests, nearest first, until one has a template; chests among other blocks
are left alone. `NetherCampaignGameTest` puts a bastion near the portal and plays this through to a
netherite pickaxe, without monsters. With them a bastion stays the most dangerous part of a campaign:
there are brutes, crossbows and lava, and AutoGrind may well die there and stop after the fifth time. A natural one may be a long way off, and after 800 blocks in every direction it says
so and stops. The remaining templates are copied with the vanilla seven-diamond/netherrack recipe.
Smithing uses the real template/base/ingot menu slots. The Nether portal is built and lit with
vanilla interactions, and campaign-controlled dimension transitions preserve the runner. Other
world changes, death and disconnect cancel work.

Enchanting builds a table and 15 shelves with a clear one-block gap. Each unenchanted Netherite
piece uses the third vanilla offer after its advertised level/lapis requirements arrive. If XP is
insufficient, the campaign mines coal, up to two stacks at a time, and stops as soon as the level is reached. Eight pieces take some 3,540 points, one for each
piece of coal, so what does not fit into the chest at home is thrown away.
Enchantment rolls are vanilla RNG: this provides level-30 enchanted equipment, not a guarantee of
specific maximum-level enchantments, Mending, or a complete villager/anvil optimization pipeline.

## Travelling and gathering

AutoGrind goes where it needs to by itself, with the client's own pathfinder
(`services/nav`, described in [FOUNDATION_SERVICES.md](FOUNDATION_SERVICES.md#travelling)). Up to
2.0.13 this needed Baritone; it is no longer used, and installing it changes nothing.

Gathering a resource hands over to `Harvester`: it looks through the loaded chunks for the nearest
blocks of the kind, walks and digs to whichever is cheapest to reach, digs what it can touch from
there, and walks over the drops. When there are none left it heads for the direction with the most
country it has not looked at. What is carried decides when there is enough, so gravel is dug until
flint has actually dropped. It leaves blocks next to lava where they are. A tree is felled from the
bottom, crouching for the lowest log and then from where the trunk was, looking up; the view turns like
a person's throughout, and [HUMAN_PLAY.md](HUMAN_PLAY.md) says what that is taken from.

To use a station, a chest or a building cell, it goes to a place from which that block can be seen and
touched, worked out from the blocks around it. Chunks far away are not loaded yet; it heads for the
column first and looks again when they are. A journey is only ever stopped by whoever started it: if
you send yourself somewhere with `.goto` during a run, AutoGrind pauses and says so instead of taking
the wheel back. What a journey may do on the way, such as digging or bridging, is set in the
**Pathfinder** module, and a journey that cannot be finished pauses with the reason.
A crafting table or furnace within 8 blocks is used. One up to 24 blocks back is gone back to only when another would have to be gathered for (`GrindExecutionPlan.Near`); otherwise a new one
is made and put down where the work is. Whoever has one in the pack never walks back for another.
Lost portable crafting/furnace stations can be recreated near the player after a mining journey.

Other modules may be on. Those that would work against it wait while it runs and carry on afterwards (see `Company`), and
those that help are planned with: across water on foot with Jesus, up blocks without a jump with Step. Forty-three modules
at once were tried on sixteen scenes of `AutoGrindLifeGameTest`, and all sixteen passed. Modules that eat, wear armour,
swap tools or fight share the pack and the hands with it as they always did.

Campaign inventory pressure interrupts work when fewer than two slots remain. After base storage is
built, its chest locations are reused when restarting in the same loaded world. Overworld trips
sort surplus into those chests and resume the same milestone from live stock.
Reserves include the current recipe and unfinished campaign recipes, keeping earlier debris and
copying diamonds for later milestones. Compatible chest stacks are filled before new slots are used;
obsolete unenchanted gear can be stored once a usable stronger piece exists. Named and enchanted
gear is retained. Before storage exists, in the Nether, or when protected supplies/chest capacity leave
insufficient space, it throws away what the campaign has no use for, and pauses only when everything
carried is worth keeping.

Stored supplies come back when a goal needs them. Before a campaign goal gathers anything it cannot
make from what is carried, it visits base storage chests that hold part of its recipe chain, nearest
first: within 64 blocks with automatic travel on, within reach without it. For diamonds, debris, gold, obsidian and netherite it walks further, about 32 blocks for each. At each item of the chain carried
stock is spent first, then stored stock, and only the rest is crafted or gathered, so a stored ingot
is taken rather than smelting carried ore. What to take is recomputed from the chest's live contents
once it is open. Renamed, enchanted and nearly broken stacks are never taken, and a stack only goes
into an empty slot while two stay free. AutoGrind knows a chest's contents from the last time it had
it open, which covers everything it deposited; a registered chest it has not opened this session is
visited once, and items added by hand are noticed the next time it opens that chest. Withdrawal is a
shortcut, never a new pause: a chest that cannot be reached or opened is skipped and the goal
gathers as before. Mining coal for enchanting experience never takes coal from storage.

With `.grind travel off`, resource scans remain bounded to loaded chunks within 6 horizontal / 4
vertical blocks and use `ScannerService`'s shared budget. Direct interactions stay within vanilla
reach. Outside reach, occluded interactions, uncollected drops and absent local resources pause for
manual movement and `.grind resume`. Hunting chases adult animals within 64 blocks. With none in sight
it walks a fixed round of lookouts around where it started, eight on a ring 48 blocks out and eight at
96, clockwise from east, and hunts the first suitable animal that comes into sight; a lookout it cannot
get to is skipped, and after the full round, about 160 blocks out, it pauses. With travel off it pauses
as soon as no animal is in sight. Loot is never inferred.

## Validation and limits

Unit tests cover all campaign item prerequisite chains, gear tiers, crafting layouts, smithing
ordering, building/portal geometry, storage reserves and station slot arithmetic, and
route searches over drawn worlds. Real-client scenarios cover ordinary resource breaking and pickup, crafting,
station placement, cooking, diamond/iron equipment recipes, Netherite smithing, survival startup and
stop, exact building placements, build plot choice on rough ground, chest transfers, storage
withdrawal and automatic equipment.

`TravelCampaignGameTest` covers a 384-block journey, actual remote iron/diamond mining, mid-goal
pickaxe rebuilding, return to an unloaded base chunk, door/chest access without breaking the room,
deposit accounting, leaving somebody else's journey alone, and hunting beyond sight.
`NavigatorGameTest` runs obstacle courses for each kind of move, and `JourneyGameTest` crosses a
generated world and digs there for coal and iron. The regular client
suite also exercises pressure storage, full-chest stack merging and near-broken tool replacement. A complete randomly generated survival world from empty
inventory through the Nether and all enchants is not a deterministic integration-test fixture.
Terrain access, animal/resource availability and server interaction rules
can require manual intervention. Full chests, unrelated station contents, and server-rejected placements remain resumable
pauses or specific failures. Eight-item smelting batches can exceed the requested minimum.
