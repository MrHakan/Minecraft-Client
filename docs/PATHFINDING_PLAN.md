# Making the pathfinder a first-class one

What others do, how ours compares, and what to change in which order. Nothing here is built yet; it is there to be argued about.
Every figure says where it comes from:

- **[here]** measured in this repository, with the conditions next to it
- **[source]** read in source code, **[docs]** in a project's own documentation, **[paper]** in a publication
- **[hearsay]** said somewhere and not checked

**What is missing.** Baritone's repository could not be attached to the session this was written in, so neither its source nor its
issue tracker nor its forks were read. What is said about it comes from its published [settings
documentation](https://baritone.leijurv.com/baritone/api/Settings.html), which is of version 1.13.1 and old. Which forks are alive and what each of them
changed is therefore **not answered here**. In its place stands [azalea](https://docs.rs/crate/azalea/latest/source/src/pathfinder/mod.rs)
0.17.0 for 26.4, a pathfinder in Rust that is maintained and names Baritone as the basis of its costs and of its partial routes. Ideas are named by where they came from, and no code was copied.

## How others do it

| Question | Baritone [docs, 1.13.1] | azalea [source, 0.17.0+mc26.4] | Ours |
| --- | --- | --- | --- |
| Search | A* with an estimate of 3.563 ticks a block, which is never too high | A*, the same estimate | A* with the estimate times 1.4 |
| No way all the way | Stops after 50 looks beyond the known world, or after 500 ms, and takes the best partial route | Seven weights of cost against ground gained, 1.5 to 15 | The same idea with four, and at the edge of the loaded world at once |
| Next stretch | Planned from 150 ticks before the end, with 4 s for it, and joined on | From 50 steps before the end, 1 to 5 s, on another thread | From 24 blocks before the end, 3 ms a tick on the game's own thread |
| Ground seen before | Remembered at two bits a block, on disk as well, about 300 KB for 512 by 512 blocks | Not remembered | Not remembered |
| Going back the way one came | A coefficient of 0.5 for it, whose exact meaning is not documented | Nothing | Nothing |
| Is the next step still possible | Looks five steps ahead; gives up a step that got more than 10 ticks dearer, or that takes 100 ticks longer than planned | Looks at the whole route again every tick, for at most 10 ms, and repairs 20 steps of it | Looks at the step being made, thinks the keys through with `Body`, and plans anew |
| Short cuts | Not documented | Tries the body out in a straight line to the 20th, 15th, 10th ... step, running and hopping, and takes the fastest that works | Straight lines over up to twelve level steps; `Body` tries out single hops |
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

- **It can run to and fro for ever.** A bay of bedrock 160 deep and 120 wide, four chunks loaded, the goal behind it: after 7,000 ticks the client had turned round 20 times between the same two places and would have
  gone on. From the end of the bay the way out is chosen; from outside, the end is no longer loaded and straight in looks best again. In a bay 130 deep and 50 wide it turned round four times and arrived after 1,995 ticks, where about 1,030 would do.
- With digging allowed, 160,000 cells are not enough for 512 blocks of hills in 10 of 16 cases. That does no harm as long as the world ends sooner than that.

## What to change, in this order

### 1. Remember where it has been, and that it was a dead end

- **What.** Keep the `int` of every cell read on a journey, in the sections `LiveTerrain` already has, for chunks that are no longer loaded, marked as remembered. Then, where a stretch turned back, raise the estimate
  around the place it turned from, so the next one is not drawn in again: *depression avoidance* ([Hernández and Baier 2012](https://arxiv.org/abs/1401.5854) [paper]). Baritone remembers chunks as well, and its documentation says that without them it "backtracks far more often" [docs].
- **Gain.** The only outright failure found. In the model a bay 160 deep goes from never arriving to arriving in five stretches, at 1.67 times the best way [here].
- **Risk.** Old memories: a door shut since, a bridge gone. What is remembered may be planned over but never stepped on before it is loaded again. A cell is four bytes and a section 16 KB; 1,000 chunks with four sections each are 64 MB, so it needs a limit.
- **Proof.** The bay as a course in `NavigatorGameTest`, seen to fail first, and the same in a unit test with a world that forgets.

### 2. Walk the route faster, with the body tried out further ahead

- **What.** For the next stretch try `Body` out with a few sets of keys (run, hop, hop from here on) towards the furthest steps, and take the fastest that arrives unhurt and on the line, up and down hill too. azalea does it this way [source]. Today a hop needs six level blocks.
- **Gain.** Hopping takes 2.81 ticks a block against 3.56 running, 21% less; under a ceiling two high 3.07 [here, `Body`]. Over generated taiga the jump key is down 4% of the time, against 38% for people [here, `LikenessGameTest`]. Of 2,435 ticks over four legs there, 57% were level steps, so a journey can get **at most 12% shorter by
  hopping**, and less where trees hang low. Another 19% went into steps down, nearly half of that with the forward key up, braking in the air; `Body` says that running on would take 0.7 ticks more than a level step.
- **Risk.** Hunger: a running jump costs more of it than a running step. Time: a try is some twenty ticks of `Body`, so only when a new stretch begins. Farmland and edges, which `landsWell` already minds.
- **Proof.** Ticks per route against the cost it was planned with, over the legs of `JourneyGameTest` and `LikenessGameTest`, before and after; and HOP_SHARE and SPEED of the likeness measure must stay within people's.

### 3. Strokes as uneven as a hand's, and never the same way twice

- **What.** Draw when a stroke is fastest and how sharply from the recorded spread instead of giving each the average shape; and let the line through open ground wander by a few tenths of a block.
- **Gain.** The two habits in which it is like nobody recorded, STROKE_PEAK and STROKE_MIDDLE, and the 0.07 to 0.11 blocks between two rounds where people have 0.42 to 0.85; see [HUMAN_PLAY.md](HUMAN_PLAY.md#how-like-a-person).
- **Risk.** Wandering near an edge. `Body` has to agree to it, and where every step counts there is none.
- **Proof.** `LikenessTest` and `LikenessGameTest`: `LikenessTest` fails as soon as the strokes are right, so that its list of what is `FOUND` has to be shortened with them.

### 4. Mend the route instead of planning it anew

- **What.** Where a step has become impossible, search from the last good one to a step some twenty further on and join it up. azalea does that with a limit of 10,000 cells [source].
- **Gain.** No standing still to think over a shut door or a placed block; a swimmer who stops loses 20 ticks. Nothing for the length of the way.
- **Risk.** A mend that goes round in a circle where a new plan would have gone elsewhere. If it costs more than half as much again, plan anew.
- **Proof.** A unit test, and the courses of `NavigatorGameTest` where a wall turns up.

### 5. Search faster, then less greedily

- **What.** Find out first what the client spends its time on: the same search is 3 to 5 times slower there, and reading the ground is not it. `danger`, asked for every cell offered and looking at every threat, and the lookup of the section are the first to look at. Then put what is won into an estimate of 1.2.
- **Gain.** 1 to 2% shorter routes on average and none that are 10% longer. Not worth it before the search is faster, because it looks at three times as many cells.
- **Risk.** Small. Searching on another thread would be the bigger step, and needs a copy of the ground, because the game changes chunks while it is read.
- **Proof.** The table above made again, and cells a second in the client.

### 6. True prices for going downhill

- **What.** One step down costs 5 ticks more in `Costs`. `Body` says 0.7.
- **Gain.** Little, and less than it looks: 0.1 to 0.3% on average and at best 4% over 128 blocks of hills [here]. It is worth it because it is one line and makes the planned cost comparable with the time taken.
- **Risk.** A few percent more cells. **Proof.** The prices held against `Body` in a unit test.

### 7. Straight at any angle, on level ground only

Theta* inside stretches of level ground without extra cost. 1 to 4% there and nothing in hills. Last, because every other change touches the same code.

## What not to do

- **Hierarchical search (HPA\*).** It wins back what is lost by not seeing far, which is 2%, and has to be kept up to date with a world that is dug up. Dead ends need a memory, not a hierarchy.
- **Jump point search.** It prunes ways that are the same by symmetry, which takes moves that cost the same everywhere. Digging, building, water, danger and breath each break that.
- **D\* Lite and LPA\*.** They keep a search tree alive while a fixed graph changes a little. Here the blocks to spare, the breath and the danger are part of the state, the start moves on and most of the graph is not there yet. Number 4 gets most of it.
- **A learned walker.** [RoPlay](https://arxiv.org/abs/2612.29176) [paper] learned from 250,000 hours of play, and next to a person it was still taken for the human one only 28% of the time. It would also need a model in the jar, and could not say why it did something.
- **A simplified copy of the world on disk**, as Baritone has. A journey's memory solves what was seen to fail.
- **Tuning anything to what a server can detect.** Being like a person is about how it looks and feels; see [HUMAN_PLAY.md](HUMAN_PLAY.md).

## Least certain

- The hills are made up. The 2% for seeing only part of the way should be measured again on ground dumped from generated worlds.
- What the forks of Baritone added, and what its issue tracker says it is bad at.
- How much of the 12% of number 2 is left once ceilings, slopes and hunger have had their say.
- People in the recordings explore and gather, and the navigator goes to a known place. A part of the distance in WINDING, PITCH and ASIDE is that.
