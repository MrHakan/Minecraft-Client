# Making the pathfinder a first-class one

What others do, how ours compares, and what to change in which order. The first four steps are built, the rest is there to be argued about.
Every figure says where it comes from:

- **[here]** measured in this repository, with the conditions next to it
- **[source]** read in source code, **[docs]** in a project's own documentation, **[paper]** in a publication
- **[relayed]** read in the source of a fork of Baritone by another working session and reported to this one, which has not seen the code
- **[hearsay]** said somewhere and not checked

**What was read.** Baritone's search, its execution of a path, its moves and its memory of chunks, in the source of 2026-12-24 (`1119b73`); [azalea](https://docs.rs/crate/azalea/latest/source/src/pathfinder/mod.rs) 0.17.0 for 26.4, a pathfinder in Rust
that names Baritone as its basis, in source as well. The forks soprano (by far the most changed), dekrom and Meteor were read by another session; that is marked [relayed]. Not read by anybody: the issue trackers, soprano's networks, how Meteor flies. Baritone
is LGPL-3.0: ideas are named by where they came from, and no code was copied.

## How others do it

| Question | Baritone [source] | azalea [source, 0.17.0+mc26.4] | Ours |
| --- | --- | --- | --- |
| Search | A* with an estimate of 3.563 ticks a block, which is never too high, on a thread of its own | A*, the same estimate | A* with the estimate times 1.4 |
| No way all the way | Stops after 50 looks beyond the known world, or after 500 ms, and takes the best partial route by seven weights of cost against ground gained, 1.5 to 10 | Seven weights of cost against ground gained, 1.5 to 15 | The same idea with four, and at the edge of the loaded world at once |
| Next stretch | Planned from 150 ticks before the end, with 4 s for it, and joined on | From 50 steps before the end, 1 to 5 s, on another thread | From 24 blocks before the end, 3 ms a tick on the game's own thread |
| Ground seen before | Remembered at two bits a block, on disk as well, about 300 KB for 512 by 512 blocks | Not remembered | Not remembered |
| Going back the way one came | Cells of the route being walked cost half, whichever way one comes into them (`Favoring`); and it stands still while the best guess of the running search leads back | Nothing | Nothing |
| Is the next step still possible | Looks whether one of the next four has become impossible. Gives up the present one when it takes 100 ticks longer than planned, or is over 10 dearer than thought and was priced from memory | Looks at the whole route again every tick, for at most 10 ms, and repairs 20 steps of it | Looks at the step being made, thinks the keys through with `Body`, and plans anew |
| Short cuts | None over level ground. Runs on through a step down when the next one goes the same way. Since lately `SprintJump` tries single hops out in thought, up steps and down as well; off unless asked for | Tries the body out in a straight line to the 20th, 15th, 10th ... step, running and hopping, and takes the fastest that works | Straight lines over up to twelve level steps; `Body` tries out single hops |
| Leaps | Off unless asked for; "very unreliable", in its own words | Gaps of one to three | Gaps of one to three, up one, down two, each tried out in a test |
| Elytra | A separate native library, A* over an octree, with the terrain of the Nether worked out from the seed ([overview](https://deepwiki.com/babbaj/nether-pathfinder), not source) | None seen | `AirSearch` over cubes of four, and `Pilot` |

[BlockStep](https://theses.liacs.nl/pdf/2021-2022-BraamI.pdf) (Braam, Leiden 2022) [paper, a bachelor's thesis] is the one published comparison with Baritone found.
It takes whole running jumps, in 420 directions, for its moves, and was faster in 85% of the runs it could compare: 6.6 s against 8.4 over 28 blocks, 16.2 against 18.8 over 71. Over 141
blocks it ran out of memory and only the runs that both finished were counted. It knew the whole map, and by its author's account so did Baritone.

## How ours compares

**Better.** It knows what will hurt before it does it (`Harm`, `Body`, exact to 0.0000 blocks), prices dangers that move, swims at full speed, and tells before a leap
whether it lands. None of these was found in azalea's source or in Baritone's documentation, which is not the same as knowing that they are not there.

**What is planned is what happens** [here]. Four legs over generated taiga, 537 blocks: planned at 2,344 ticks and walked in 2,435, 4% more. So there is little to win by walking the same plan more exactly, and
something by moving in a faster way.

Move by move over the same four legs [here]. Steps passed in one tick share it, so single figures are rough:

| Move | Times | Ticks each | Planned |
| --- | --- | --- | --- |
| Level | 379 | 3.7 | 4.0 |
| Up one | 45 | 9.6 | 6.5 |
| Down one, priced under 10 | 34 | 9.7 | 8.5 |
| Down one, priced 10 to 14 | 7 | 9.7 | 10.4 |

Up one takes 139 ticks more than planned, all told, the largest difference there is. Down one is dear in truth, though `Body` says it need not be: the navigator steers for the middle of the cell it lands in and brakes in the air. Without a route, and so standing
still to think, were 14 of 2,435 ticks.

**Speed of the search** [here]

| | Cells a second |
| --- | --- |
| Alone, ground in arrays, small to large searches | 1.2 million falling to 0.3 million |
| In the client on generated country, eight chunks loaded | 170,000 to 200,000, and hardly more with the ground already read |

At 12 ms a tick that is about 2,200 cells a tick standing still, and 550 while walking. A hundred blocks over that country took 325 to 8,500 cells, 2 to 50 ms.

**What a greedy estimate costs** [here: made-up hills, digging and building allowed, 6 to 12 routes a row, against the best route]

| Distance | 1.1 | 1.2 | 1.4 (ours) | Cells at 1.4 and at 1.0 |
| --- | --- | --- | --- | --- |
| 64 | +0.0 to 0.1% | +0.3 to 0.6% | +0.6 to 0.9%, at worst 8% | 1k and 7k |
| 128 | +0.0% | +0.0 to 0.6% | +0.7 to 1.8%, at worst 10% | 7k and 50k |
| 256 | +0.0 to 0.2% | +0.0 to 0.8% | +1.3 to 1.8%, at worst 6% | 45k and 300k |
| 512, gentle hills only | +0.2% | +1.8% | +3.9%, at worst 8% | 90k and 770k |

The "at most 3%" that `RouteSearch` and FOUNDATION_SERVICES.md gave held for the average and not for the worst case.

**Seeing only part of the way** [here]. 512 blocks with 128 loaded, against knowing all of it: 0 to 11% dearer, 2% on average over 16 journeys. In open country there is next to nothing to gain by planning further than one can see.

**Any angle** [here: level ground with things standing about]. After the straightening the navigator does, the way is 2.7 to 4.5% longer than the best there is. Theta* with an estimate of 1.4 would leave 0 to 3.8%.

**Where it fails** [here]

- **It could run to and fro for ever**, until number 1 below. A bay of bedrock 160 deep and 120 wide, four chunks loaded, the goal behind it: after 7,000 ticks the client had turned round 20 times between the same two places and would have
  gone on. From the end of the bay the way out is chosen; from outside, the end is no longer loaded and straight in looks best again. In a bay 130 deep and 50 wide it turned round four times and arrived after 1,995 ticks, where about 1,030 would do.
- With digging allowed, 160,000 cells are not enough for 512 blocks of hills in 10 of 16 cases. That does no harm as long as the world ends sooner than that.

## What to change, in this order

### 1. Get out of dead ends: done

- **What.** `Remembered` keeps the blocks of chunks that go out of sight while somebody travels, packed as the game itself has them. That is about 25 KB a chunk, as much as Baritone's two bits a block, with every trait there and nothing to be packed when a row of
  chunks goes at once. Only plans see it; the navigator waits when the server has not sent the ground again.
- **That was not enough** [here]. It got out of bays 160 deep, and not out of deeper or wider ones: searching all of what is remembered runs into the limit of 160,000 cells, and then the end of the bay is the nearest place to the goal again. So `Lessons` keeps for each cell searched in vain how far it has turned out to be, which is
  Real-Time Adaptive A* (Koenig and Likhachev 2006), named from memory and not looked up again, and a search that runs into the limit goes on from its rim and not from the inside.
- **Gain** [here]. The bay in the client, 160 deep: 1,952 ticks and two turns, where it had not arrived after 7,000 and 20. In the model every bay tried up to 300 deep and 220 wide, seeing 64 to 128 blocks, and every maze of long walls that has a way through.
- **Cutting loops** when the next stretch is joined on, as soprano does [relayed], was tried alone before: ten turns in 3,300 ticks.
- **What is left.** Lessons hold what was dangerous at the time against a place for the rest of the journey. A remembered way that has changed is found out on getting there.
- **Proof.** `LessonsTest` and `DeadEndGameTest`.

### 2. Compare every move with its price, always: done (`MoveTimes`)

- **What.** The navigator knows both what a step was priced at and how long it took, and never holds one against the other. Add them up by kind of move, as soprano does [relayed]. The table above was made by hand from a trace.
- **Gain.** None by itself. It says where the time goes and settles arguments, two of them in this plan already. **Risk.** None.

### 3. Steps up and down without losing the run: done, together with number 4

What came of it is `Stride`: runs thought through with `Body` for 26 ticks, from landing to landing, jumping in different ticks and cutting corners more or less. Lanes in the client, in ticks [here, `PaceGameTest`]:

| Lane | Step by step | `Stride` |
| --- | --- | --- |
| Up every block, 24 of 40 | 277 | 270 |
| Up every third block, 56 long | 276 | 170 |
| Down every block, 24 of 40 | 278 | 154 |
| Down every third block, 56 long | 276 | 190 |
| Down two every fifth block, 56 long | 264 | 175 |
| Hills, 80 long | 474 | 348 |
| Up and down again every third block, 60 long | 308 | 205 |

Over generated country, the four walks of `JourneyGameTest` added up [here]: 3,987 ticks on average before, over seven runs from 3,837 to 4,137, and 3,492 and 3,648 after. That is about a tenth, less than the lanes make one hope: much of the way there is level, or through trees that have to be cut.

Stairs with a step to every block stay as slow as they were: nine ticks from jump to landing is what the game takes. The prices are now what the moves take, to about a tick: a step down 2 more than a block, two down 3.5, a jump 4. As was foreseen that makes no better routes, and putting right only the steps down made worse
ones. The jump key is down for 28% of the walking, where it was 4 to 5%, and people's 38%.

What had been planned:

- **What.** Do not brake for the middle of the landing cell when the way goes on in much the same direction and what comes after is safe; let `Body` say so. Choose the tick of the jump up a step the same way. **The prices change with the legs and not before**: 5 ticks for a step down is what it takes today.
- **Gain.** If a step down took the 4.3 ticks `Body` gives and one up the 6.5 it is priced at, those legs would be about 350 ticks of 2,435 shorter, 14%. That is the most there can be, and not a forecast.
- **What it does not bring.** Better routes. With true prices for going down the search finds ways that are 0.1 to 0.3% quicker [here].
- **Others.** Baritone runs on when the step after goes the same way, and stops running otherwise. Its price is in series as ours is, 3.7 + 5.6 [source], so there is no better one to take over.
- **Risk.** Overshooting a ledge; farmland. **Proof.** Number 2, before and after, and `ForesightGameTest` without a scratch.

### 4. Hop more, but not in the search: done, see number 3

- **What.** Hop where `Body` says that it is quicker and safe, on slopes as well, instead of over six level blocks only. azalea tries its body out towards the 20th, 15th, 10th ... step and takes the fastest [source].
  Baritone tries each hop with 85, 100 and 115% of the speed there is and jumps only if all three land well [source], which is worth doing here too: a server may see a little less or more speed than we do.
- **Gain.** 2.81 ticks a block against 3.56, on the 57% of the ticks that are level steps: at most 12%. The jump key is down 4% of the time over generated taiga, against 38% for people [here].
- **Why not a gait of its own in the search.** Tried [here, 128 blocks of made-up hills, 15 routes a row]: routes chosen with hopping in the price are 0.1 to 1.5% quicker, 2.2% if it always hopped, for 3.5 to 5 times the cells, because the estimate has to come down with it.
- **Under a ceiling** two high it takes 3.07 with the key held, and 2.06 pressed anew at every landing [relayed, and confirmed here with `Body`]. The comment in `Navigator.hop` that it only makes one slower there is wrong. It looks hectic, so it would be a choice and not the default.
- **Risk.** Hunger. **Proof.** Number 2, and HOP_SHARE and SPEED within people's.

### 5. Strokes that differ from each other as people's do: done

- **What.** When a stroke begins, `Gaze` draws when it is in the greatest hurry and how great that is, and how long it takes. Within that it is as smooth as before; there is no noise on it. The figures were fitted to people's strokes [here], to marks that keep still and
  to those of a recorded walk of the navigator, played back. Either alone comes out wrong for the other: a fit to the first was like nobody in 33 of 40 playbacks of the second.
- **And.** A stroke no longer does all that is left in its last tick when the mark has moved meanwhile. Over open ground the navigator makes for a point up to a block and a half beside the way.
- **Gain** [here, `LikenessGameTest`]. In ten rounds of the client no habit was like nobody's, and in nine of them none was over its limit. STROKE_PEAK is 0.03 to 0.16 off where it was 0.31 and 0.32 (limit 0.14), STROKE_MIDDLE 0.02 to 0.05 where it was 0.07 and 0.10 (limit 0.05).
  Going the same way twice was still far from people then: 0.13 to 0.18 blocks apart, and people 0.42 to 0.85. Since 2.8.01 each journey pays a toll of its own, up to 1.4 ticks a cell, and strays up to 1.2 blocks from the way, over level ground and up the hillside beside it (`Whim`).
  Four rounds each, 330 blocks a round, the stretches with both ends in common of about 165 [here, `-Dagalarhack.likeness=twice`]:

  | | In common | Blocks apart | Ticks a round |
  | --- | --- | --- | --- |
  | Without, twice | 153 and 157 | 0.13 and 0.13 | 1,731 and 1,671 |
  | Toll 1.4, straying up to 1.2 blocks, a third of it more a step, every stretch run by `Stride`, up a step beside the way as well: **what there is**, twice | 120 and 138 | 0.34 and 0.40 | 1,804 and 1,744 |
  | The same, in the mood for hopping 42 times in 100 instead of 50 | 117 | 0.34 | 1,799 |
  | The same, 65 times in 100, twice: over the limit of SPEED_CHANGE in 2 of 8 measurements of this and the next four rows | 134 and 126 | 0.40 and 0.38 | 1,740 and 1,715 |
  | 65, down a step beside the way as well | 109 | 0.43 | 1,796 |
  | 65, half of it more a step and wider bends | 114 | 0.42 | 1,800 |
  | 65, half of it more a step, up to 1.4 blocks | 122 | 0.40 | 1,852 |
  | 65, on the level only | 139 | 0.32 | 1,707 |
  | Level stretches left to `onward`, straying up to two blocks, a fifth of it more a step | 128 | 0.21 | 1,752 |
  | The same without a toll | 159 | 0.20 | 1,722 |
  | Toll 1.4, straying wherever there is room at once | 111 | 0.32 | 1,789 |
  | Toll 2, the same | 86 | 0.43 | 1,916 |
  | Less far and for longer: up to 1.2, turning every 18 blocks | 149 | 0.19 | 1,741 |

  From the row that begins with "Level stretches" down, those were left to `onward`, which walks straight at a point up to twelve blocks ahead and so cuts the bends off again: that is where the whims were lost, and giving level ground to `Stride` as well brought more than any of the figures.
  So this is where it stays: 0.34 to 0.40 blocks for 4 to 5% of the time. Counted in the client the line gets 0.69 of the whim, and where it gets none there is a step down beside the way two times out of three. Straying down it as well was left out: it is 4% slower again and comes off the way three times as often in the simulation.
  A run by `Stride` takes every chance to hop, so in the same mood it spent 79% of a level stretch in the air, and SPEED_CHANGE was 0.013 to 0.020 off where it had been 0.006 (limit 0.018). That made it look cheaper than it is. The ticks of one measurement are good to about 50.
- **What it brought to light.** With turns that take as long as people's, three places failed now and then that had relied on the view being quick or dead straight: the leaf of an open door, a jump beside a drop before the view had turned, and a block of which less could be seen than the hand is exact. All three are put right.

### 6. Hold failures against the step: done

`Faults` makes the way from one cell to the next 120 ticks dearer when it fails, and the cell itself only 15, until it fails from somewhere else as well. Forgetting after a while, as soprano does [relayed], was left out: a journey gives up after eight failures in one place, and what is forgotten could be run into for ever.
Proof: `RouteSearchTest`. How often it matters on a journey is not known. What is held against a step takes no time, so it must not go into the breath: at first it did, and a dive that had failed once was forbidden.

### 7. Search faster, then less greedily: done

- **Faster.** What it costs to be in a cell is worked out once and not for each of the dozen moves that lead there; the sections and chunks looked at lately are kept at hand; the heap has its scores beside it. In the client: 180,000 to 330,000 cells a second where it was 180,000 to 230,000, and 166,000 against 108,000
  on a search as large as they get [here, two runs from places a few blocks apart].
- **Less greedily, where there is time.** The next stretch is planned with an estimate of 1.2 while the one before it is being walked, and falls back to 1.4 when the end of that is twelve blocks away. The first one, for which the player stands and waits, stays at 1.4: 1% off the way is less than the ticks it would take to find it.

### 8. Mend the route instead of planning it anew: not built

Measured first, as the plan asked. Standing still to think took 14 of 2,435 ticks, and later 1 to 7 of each 400 to 850 [here]. There is nothing to be had.

### 9. Straight over level ground: done, without another search

`Straight` lays level stretches of a finished route along the straight line, all of it or each half. It costs no more by cells, and what is walked goes from 4.5% longer than the best to none on open ground, and from 3.9 to 2.4% with things standing on a fiftieth of it [here, model]. Theta* would bring no more there and would have to know
every price the search knows.

## What not to do

- **Hierarchical search (HPA\*).** It wins back what is lost by not seeing far, which is 2%, and has to be kept up to date with a world that is dug up. Dead ends need a memory, not a hierarchy.
- **Jump point search.** It prunes ways that are the same by symmetry, which takes moves that cost the same everywhere. Digging, building, water, danger and breath each break that.
- **D\* Lite and LPA\*.** They keep a search tree alive while a fixed graph changes a little. Here the blocks to spare, the breath and the danger are part of the state, the start moves on and most of the graph is not there yet. Number 8 gets most of it.
- **A learned walker.** [RoPlay](https://arxiv.org/abs/2612.29176) [paper] learned from 250,000 hours of play, and next to a person it was still taken for the human one only 28% of the time. It would also need a model in the jar, and could not say why it did something.
- **A copy of the world on disk**, as Baritone has. A journey's memory solves what was seen to fail.
- **True prices for going down before the legs keep them.** The search would choose more of what the navigator is slow at.
- **Tuning anything to what a server can detect.** Being like a person is about how it looks and feels; see [HUMAN_PLAY.md](HUMAN_PLAY.md).

## Least certain

- The hills are made up. The 2% for seeing only part of the way should be measured again on ground dumped from generated worlds.
- What Baritone's issue tracker says it is bad at.
- How much of the 14% of number 3 and the 12% of number 4 is left once edges, ceilings and hunger have had their say. They come from four legs of 537 blocks in one kind of country.
- People in the recordings explore and gather, and the navigator goes to a known place. A part of the distance in WINDING, PITCH and ASIDE is that.
