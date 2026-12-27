# How people play

The pathfinder and AutoGrind turn the view, walk and fell trees the way people do. This page says where that
comes from: what was measured, and which part of the code follows it.

## The source

Videos show what is on the screen, not where the mouse went. So the figures come from recordings that hold both:
the contractor data of OpenAI's [Video PreTraining](https://github.com/openai/Video-Pre-Training), in which people
played ordinary survival Minecraft while a recorder wrote down, twenty times a second, their view, their place, their
keys and buttons, and the game's own statistics. That tells to the tick when a log broke and where they looked.

114 clips of as many sessions, 590,054 ticks or a little over eight hours. **They are not of as many people**: the three words
a file begins with name who played ([paper](https://arxiv.org/abs/2206.11795), appendix B.2), and 42 of the clips are by one of them. What is said
"per person" on this page is per session, except under [How like a person](#how-like-a-person). They are the first clips of games begun
with nothing, so there are 157 trees in them. The recordings are not part of this repository. To measure again:

```bash
python3 tools/human-play/measure.py fetch vpt 150
```

```bash
python3 tools/human-play/measure.py report vpt
```

## Turning the view

| Turn | Ticks, median | Middle 80% | Fastest tick, median | Fastest tick, 90% stay below |
| --- | --- | --- | --- | --- |
| 6 to 12° | 4 | 2 to 6 | 4° | 6° |
| 12 to 25° | 5 | 3 to 8 | 6° | 10° |
| 25 to 50° | 6 | 4 to 11 | 11° | 18° |
| 50 to 90° | 8 | 5 to 15 | 18° | 30° |
| 90 to 180° | 10 | 5 to 19 | 30° | 51° |

- The time grows with the logarithm of the angle: `ticks = -1.20 + 1.67 · log2(degrees)`.
- A turn gathers speed and slows down again, evenly. After each tenth of its time so much of it is done: 4, 11, 22, 37,
  52, 67, 79, 90, 96 and 100%. That is nearly the movement with the least jerk, which is how a hand gets from one place to another.
- In between, the view rests: 46% of the ticks while walking, 71% while digging. It is put right in separate
  strokes, not all the time.

In a single tick the view hardly ever moves far. Of the 207,767 ticks in which it moved at all, with no menu open, half moved it by less
than 3.0 degrees, 90% by less than 12.5 and 99% by less than 34.1. 0.24% went beyond 50 degrees and 0.03% beyond 70. So 40 degrees, which one tick in 250 goes beyond, is the
most `Gaze` turns in a tick, and 70 in an emergency.

`Gaze` is this and nothing else. The navigator, the harvester, AutoGrind and the errands ask for it through
`RotationService.turnTo`. When something is about to blow up or shoot, a turn takes half the time; people can do that too.
What `Gaze` adds from elsewhere is that a long stroke lands a little beside its mark and a short one corrects it.

## Walking

- Jump is held for half of the time people run (median 51%, the middle half 30 to 64%). `Navigator.hop` does it on flat
  ground with six blocks clear ahead and enough to eat, on about two stretches of three, and `Stride` over steps up and down. The key is held on the way up, as people hold it.
- The view points at the ground some five or six blocks ahead: 16° down in the middle. `Navigator.downTheRoad` looks there,
  uphill and downhill as well.
- Those who set off have mostly turned already. More than 100° off, the navigator turns first and then goes.

## Trees

| Log | View, median | Middle half |
| --- | --- | --- |
| First | 11° down | 0° to 22° down |
| Second | 30° down | 17° up to 39° down |
| Third | 72° up | 54° to 84° up |
| Fourth and on | 80 to 82° up | 72° to 88° up |

- They stand a block and a half from the trunk for the first log (the middle half 1.0 to 1.8).
- Eye height, then the one at the feet, then up is the most common order (45%). Going up from the first log on is 16%.
- After two logs they step into the gap where the trunk was, look nearly straight up, and take the rest from there. The
  button stays down in between, and the view moves on within a tick or two of a log breaking.
- **Few of them crouch**: at 9% of the trees. The client does it because its owner asked for it, along with beginning at the
  very bottom, and **Pathfinder → crouch** turns it off. Everything else in `Felling` is as measured.

## How like a person

Medians say what is usual. They do not say how far from it one may be and still be somebody. `src/likeness` measures that, with the same code for the
recordings, for a unit test and for a client game test.

- **Who.** Up to 14 sessions of each of the 24 contractors whose files bear a name: 270 clips, about 198,000 ticks in which they did nothing but walk (`Walk.stretches`: forward held, no
  button, no screen, dry, three seconds at least). 21 of them walked enough to be counted, and each counts the same.
- **What.** Fourteen habits (`Habit`): how fast the view turns, how long and how often it rests, how long a turn takes, how sharp it is and when it is fastest, where the view points, how far that is
  from the way gone, speed and its changes, how much longer than the straight line the way is, how wide corners are, and the share of hopping and of running.
- **How far.** The first Wasserstein distance between two distributions: how much one has to be shifted, on average, to become the other, in the unit of the habit.
- **How far is too far.** Everybody recorded was held against all the others the same way, 20 times with 2,400 ticks each. The limit is what 95 in 100 of those stay within. By the same count one in twenty people is over the limit in
  three habits at once, so that is how many may be missed before somebody is unlike people altogether.

| Habit | People: 10% | Half | 90% | Limit |
| --- | --- | --- | --- | --- |
| VIEW_SPEED, degrees a tick when it turns | 0.42 | 2.01 | 8.95 | 1.57 |
| REST, ticks at a stretch | 1 | 3 | 13 | 3.48 |
| REST_SHARE | 0.39 | 0.49 | 0.62 | 0.19 |
| STROKE_TIME, against the usual one | 0.57 | 0.94 | 1.59 | 0.25 |
| STROKE_PEAK, fastest tick against the mean | 1.40 | 1.78 | 2.43 | 0.15 |
| STROKE_MIDDLE, when that comes, 0 to 1 | 0.23 | 0.50 | 0.75 | 0.05 |
| PITCH, degrees down | 3.6 | 14.3 | 28.7 | 8.0 |
| ASIDE, degrees between view and way | 0.1 | 2.9 | 38 | 6.1 |
| SPEED, blocks a tick | 0.15 | 0.28 | 0.33 | 0.06 |
| SPEED_CHANGE | 0.000 | 0.004 | 0.087 | 0.018 |
| WINDING, over two seconds | 0.3% | 4.6% | 27% | 9.4% |
| CORNER, blocks | 0.5 | 2.4 | 4.5 | 0.70 |
| HOP_SHARE | 0.08 | 0.38 | 0.58 | 0.37 |
| RUN_SHARE, faster than 0.25 blocks a tick | 0.45 | 0.65 | 0.79 | 0.62 |

**The navigator on 2026-12-27**, in two runs of `LikenessGameTest` over generated taiga, 2,447 and 2,494 ticks of walking. Within the limit in 11 of 14, and three over it at once is as many as a person may be:

| Habit | People, half | Navigator, half | Off by | Limit | Further than so many people |
| --- | --- | --- | --- | --- | --- |
| STROKE_PEAK | 1.78 | 1.52, 1.53 | 0.32, 0.31 | 0.14 | all |
| STROKE_MIDDLE | 0.50 | 0.50, 0.50 | 0.070, 0.095 | 0.050 | all |
| VIEW_SPEED | 2.0 | 3.8, 4.1 | 1.58, 1.73 | 1.54 | 95%, 98% |
| CORNER | 2.4 | 1.7, 1.1 | 0.50, 0.67 | 0.69 | 80%, 94% |
| STROKE_TIME | 0.93 | 0.82, 0.82 | 0.22, 0.23 | 0.25 | 89%, 92% |
| WINDING | 4.6% | 3%, 4% | 7.8%, 7.3% | 9.4% | 91%, 89% |
| HOP_SHARE | 38% | 4%, 4% | 32%, 32% | 37% | 89%, 90% |
| The other seven | | | | | 18 to 82% |

- **Its strokes are too even.** `Gaze` gives every stroke the shape that the median of many has. Single ones of people are uneven, and fastest anywhere from a quarter to three quarters of the way; laid over each other that evens out.
  The hand alone is like that as well, whatever the size of the turn and however long it takes (`LikenessTest`).
  What is missing is the spread: the middle of STROKE_PEAK alone would be put right by making fewer strokes of exactly four ticks, and the hand would be no nearer to people for it.
- **It hardly hopped**, 4%. Since `Stride` the key is down for 28% of the walking: see number 3 in [PATHFINDING_PLAN.md](PATHFINDING_PLAN.md).
- **It goes the same way twice.** The second time round it was 0.11 and 0.07 blocks beside the first, over 21 and 23 stretches; people are 0.42 to 0.85.

A limit is never moved to let the navigator pass. With fourteen habits it is nothing unusual to miss one, for people as well. So `LikenessGameTest` fails when a habit is further off than that of anybody recorded, or when
more than three besides the known ones are over their limits at once. What is known to be unlike anybody is named in `FOUND` there and in `LikenessTest`, and the latter also fails once it is put right. Those lists may only ever get shorter. Three machine-like hands, one that snaps, one at a steady speed and one that slows down evenly, are told from people, which is tested as well.

**With everybody weighing the same**, the figures further up hold for the view: 4.0 ticks for a turn of 9 degrees and 8.7 for one of 70 (`Gaze` 4.1 and 9.0), and 16° down while walking. The one that moves is hopping: the middle
person holds jump for 37% of the time they run, the middle half 25 to 46%, and not 51%.

**What it cannot say.**

- Reaction time. In 331 cases of somebody being hurt, neither keys nor view show any change afterwards that can be told from what they do anyway, so the recordings give no figure.
- Going the same way twice. Five people came past the same places often enough, 49 stretches of twelve blocks in all, and were 0.42 to 0.85 blocks beside their first way. That is too few for a limit and is only reported.
- People there explore and gather. The navigator knows where it is going, and a part of the distance in WINDING, PITCH and ASIDE is that.
- Whether anybody watching would notice. [Milani and others](https://arxiv.org/abs/2303.02160) found that judges go by the smoothness of the movement in 40 to 49% of the reasons they give, which is what the strokes and rests are about.

To make the reference again, which gives the same file to the last byte:

```bash
python3 tools/human-play/measure.py people walks
```

```bash
./gradlew testClasses && java -cp build/classes/java/test me.mrhakan.agalarhack.likeness.CrowdMaker walks src/likeness/resources/human-play/crowd.txt
```

### Other recordings there are

Looked for, and not used, apart from the first. Only what was published for research.

| What | Sample | Of use here |
| --- | --- | --- |
| [VPT](https://arxiv.org/abs/2206.11795) contractors | about 4,500 hours; 24 names in the public lists | Used. Place, view and keys for every tick |
| [BEDD](https://arxiv.org/abs/2312.02405), MineRL BASALT | 361 hours, 13,928 videos, of it 91 hours looking for a cave | View and keys for every tick. The next one to add: walking with a purpose |
| [MineRL-v0](https://arxiv.org/abs/1904.10079) | over 60 million pairs of state and action | Older, and given a task each time |
| [PLAICraft](https://arxiv.org/abs/2505.12707) | 5,525 hours, over 232 people, by its abstract | The mouse 100 times a second, but no place of the player |
| [Minecraft Memory and Navigation](https://doi.org/10.1073/pnas.2202394119) | 86 and 29 people | The one with people sent to a known place, on level ground |
| [Aim Lab](https://doi.org/10.3389/fnhum.2022.979293) | 32 professionals, 120 times a second | Turning the view as fast as it goes, in another game |
| [Counter-Strike movement](https://arxiv.org/abs/2408.13934) | 123 hours of professional matches | Another game with other physics |

No published set of speedrun or PvP movement in Minecraft was found.

## What this is not

It is there so that the client is pleasant to watch and moves sensibly. It is not a way to get past an anti-cheat, does nothing
to the packets, and promises nothing about being noticed. Many servers forbid automation however it looks; on those, leave it off.
