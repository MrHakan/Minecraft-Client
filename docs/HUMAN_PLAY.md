# How people play

The pathfinder and AutoGrind turn the view, walk and fell trees the way people do. This page says where that
comes from: what was measured, and which part of the code follows it.

## The source

Videos show what is on the screen, not where the mouse went. So the figures come from recordings that hold both:
the contractor data of OpenAI's [Video PreTraining](https://github.com/openai/Video-Pre-Training), in which people
played ordinary survival Minecraft while a recorder wrote down, twenty times a second, their view, their place, their
keys and buttons, and the game's own statistics. That tells to the tick when a log broke and where they looked.

114 clips of as many sessions, 590,054 ticks or a little over eight hours. They are the first clips of games begun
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
than 3.0 degrees, 90% by less than 12.5 and 99% by less than 34.1. 0.24% went beyond 50 degrees and 0.03% beyond 70. So 50 degrees is the
most `Gaze` turns in a tick, and 70 in an emergency.

`Gaze` is this and nothing else. The navigator, the harvester, AutoGrind and the errands ask for it through
`RotationService.turnTo`. When something is about to blow up or shoot, a turn takes half the time; people can do that too.
What `Gaze` adds from elsewhere is that a long stroke lands a little beside its mark and a short one corrects it.

## Walking

- Jump is held for half of the time people run (median 51%, the middle half 30 to 64%). `Navigator.hop` does it on flat
  ground with six blocks clear ahead and enough to eat, on about two stretches of three.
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

## What this is not

It is there so that the client is pleasant to watch and moves sensibly. It is not a way to get past an anti-cheat, does nothing
to the packets, and promises nothing about being noticed. Many servers forbid automation however it looks; on those, leave it off.
