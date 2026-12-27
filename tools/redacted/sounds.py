"""The sounds of the REDACTED theme: stamps, keys of a typewriter, a buzzer, heavy doors, and a small band that plays after lights out.

Nothing is recorded, the tunes are made up, and nothing comes from the game REDACTED or from Minecraft. See tools/sound/synth.py.
    python3 sounds.py ../../src/main/resources [name ...]
"""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'sound'))
from synth import *  # noqa: E402,F403


def key(rng, f=1300): t = time(0.06); return ring(t, [(f, 1, 0.010), (f * 2.3, 0.5, 0.006), (190, 1.1, 0.02)], rng) + shaped(noise(0.06, rng), high(1400, 1)) * np.exp(-t * 300) * 0.9
def stamp(rng, f=92): return together(0.30, (0, 1.0, thud(0.22, f, rng, 1.0)), (0.004, 0.55, key(rng, 700)), (0.0, 0.25, shaped(noise(0.12, rng), band(1500, 1100)) * np.exp(-time(0.12) * 40)))
def paper(seconds, rng): t = time(seconds); return shaped(noise(seconds, rng), high(2400, 1)) * np.sin(np.pi * t / seconds) ** 2 * (0.6 + 0.4 * np.clip(shaped(noise(seconds, rng), band(40, 25)) * 3, -1, 1))
def door(seconds, f, rng): t = time(seconds); return thud(seconds, f, rng, 1.2) + 0.5 * ring(t, [(f * 3.1, 1, seconds * 0.8), (f * 4.7, 0.7, seconds * 0.6), (f * 7.9, 0.5, seconds * 0.35), (f * 12.3, 0.3, seconds * 0.2)], rng)
def buzzer(seconds, f=112): return gate(shaped(pulse(f, seconds, 0.4, 5000) * (1 + 0.4 * np.sign(np.sin(2 * np.pi * 50 * time(seconds)))), band(700, 600)), 0.004, 0.03)


def horn(f, seconds, rng):
    """A trumpet with its hand over its mouth."""
    t = time(seconds); phase = 2 * np.pi * np.cumsum(f * (1 + 0.005 * np.sin(2 * np.pi * 5 * t) * np.clip((t - 0.25) / 0.4, 0, 1) - 0.02 * np.exp(-t * 30))) / RATE; out = sum(np.sin(n * phase) * np.exp(-((n * f - 1500) / 1100) ** 2) for n in range(1, int(5000 / f) + 1))
    return (out + 0.25 * np.sin(phase)) * swell(len(t), 0.03, 0.10)


def lights_out(rng):
    """The menu: a bass that walks, brushes, vibes, and a trumpet that says little. Eighty-four to the minute."""
    beat = 60 / 84; third = beat * 2 / 3
    walk = {'d': ('d2', 'f2', 'a2', 'c3'), 'g': ('g1', 'a#1', 'd2', 'f2'), 'e': ('e2', 'g2', 'a#2', 'd3'), 'a': ('a1', 'c#2', 'e2', 'g2'), 'b': ('a#1', 'd2', 'f2', 'a2')}; chords = {'d': ('f3', 'a3', 'c4', 'e4'), 'g': ('f3', 'a#3', 'd4', 'a4'), 'e': ('g3', 'a#3', 'd4', 'e4'), 'a': ('g3', 'c#4', 'f4', 'a#4'), 'b': ('a3', 'd4', 'f4', 'a4')}
    bars = ['d', 'd', 'g', 'd', 'b', 'a', 'd', 'a'] + ['d', 'd', 'g', 'd', 'b', 'a', 'd', 'a'] + ['g', 'g', 'd', 'd', 'e', 'a', 'd', 'a']; m = Mix(len(bars) * 4 * beat + 5)
    tune = [('a4', 32, 2.5), ('c5', 34.67, .33), ('d5', 35, 3), ('f5', 40, 1.6), ('e5', 41.67, .33), ('d5', 42, 2), ('a4', 45, 2.5), ('a#4', 48, 1.5), ('d5', 49.67, 1), ('c#5', 52, 2.5), ('a4', 54.67, .33), ('a4', 56, 3), None, ('d5', 64, 1.6), ('f5', 65.67, 2), ('g5', 68, 1), ('f5', 69, .67), ('d5', 69.67, 2), ('f5', 73, 1), ('e5', 74, .67), ('d5', 74.67, 1), ('a4', 76, 3), ('g4', 80, 1), ('a#4', 81, 1), ('d5', 82, 1.6), ('c#5', 84, 1), ('e5', 85, 2.4), ('d5', 88, 4)]
    for i, name in enumerate(bars):
        start = i * 4 * beat; order = (0, 1, 2, 3) if i % 2 == 0 else (0, 2, 3, 1)
        for b, k in enumerate(order): m.put(start + b * beat + rng.uniform(-0.006, 0.010), plucked(hz(walk[name][k]), 0.95, rng, 0.85), 0.95 if b % 2 == 0 else 0.85)
        for b in range(4): m.put(start + b * beat, brush(rng, 0.34), 0.13 if b % 2 == 0 else 0.24, 0.2)
        for b in range(4): m.put(start + b * beat, hat(rng, 0.07), 0.10, 0.35); b % 2 and m.put(start + b * beat + third, hat(rng, 0.05), 0.07, 0.35)
        if i >= 2:
            for k, n in enumerate(chords[name]): m.put(start + (beat + third if i % 2 else 0) + 0.012 * k, vibes(hz(n), 2.4, rng), 0.16, -0.5 + 0.25 * k, 0.4)
        if i % 8 == 7: m.put(start + 3 * beat, snare(rng, 0.25, 170, 0.6), 0.22, 0.1, 0.3)
    for part in filter(None, tune): m.put(part[1] * beat, horn(hz(part[0]), part[2] * beat, rng), 0.24, 0.12, 0.5)
    out = m.done(1.8, 2600); return out * swell(len(out), 0.2, 4)[:, None]


def yard(rng):
    """Out there: a drone of machines behind a wall, blows at long intervals, vibes that lose their way, and a planet overhead."""
    long = 9.0; roots = ['d1', 'd1', 'a#1', 'a1', 'd1', 'f1', 'g1', 'a1']; m = Mix(len(roots) * long + 6); t = time(len(roots) * long + 6); m.put(0, shaped(noise(len(t) / RATE, rng), band(110, 40)) * swell(len(t), 4, 6), 0.30)
    for i, root in enumerate(roots):
        start = i * long; m.put(start, bowed(hz(root), long + 3, rng, 3, 2.5, 3.0, 380), 0.50); m.put(start + 0.5, bowed(hz(root) * 2.996, long + 2, rng, 3, 3, 3.4, 560), 0.16, -0.4 if i % 2 else 0.4, 0.4)
        m.put(start, drum(48, 2.4, rng), 0.50, 0, 0.5); i % 2 and m.put(start + 4.5, tape(door(2.0, 70, rng), 0.8, 0.7), 0.16, 0.6, 0.9); when = start + 1.5
        for name in rng.choice(('d4', 'f4', 'g#4', 'a4', 'c5', 'd5', 'f5'), 4, replace=False): m.put(when, vibes(hz(name), 3.4, rng), 0.24, rng.uniform(-0.6, 0.6), 0.7); when += rng.choice((0.75, 1.5, 2.25))
        if i % 4 == 3: [m.put(start + 6 + 0.13 * k, key(rng, rng.uniform(1100, 1500)), 0.05, -0.7, 0.6) for k in range(9) if rng.random() < 0.8]
    return m.done(4.2, 1900)


def effects():
    one = lambda sound, seconds=0.8, dark=2500, wet=0.22, seed=3: hall(sound, seconds, dark, wet, seed, False)
    yield 'click', 0.50, lambda r: together(0.12, (0, 1.0, key(r)), (0.038, 0.35, key(r, 1900)))
    yield 'toast_in', 0.36, lambda r: together(0.72, (0, 0.7, paper(0.22, r)), *[(0.16 + 0.055 * i, r.uniform(0.6, 1), key(r, r.uniform(1100, 1500))) for i in range(6)], (0.52, 0.45, ring(time(0.2), [(2350, 1, 0.2), (4720, 0.4, 0.1)], r)))
    yield 'toast_out', 0.28, lambda r: together(0.36, (0, 1.0, paper(0.30, r)), (0.24, 0.5, key(r, 900)))
    yield 'triumph', 0.76, lambda r: one(together(3.6, (0, 1.0, stamp(r)), (0.24, 1.0, stamp(r)), (0.48, 1.2, stamp(r, 70)), *[(0.48 + 0.006 * i, 0.32, horn(hz(n), 1.5, r)) for i, n in enumerate(('d4', 'f4', 'a4', 'c5', 'e5'))], *[(0.62 + 0.10 * i, 0.4, vibes(hz(n), 2.2, r)) for i, n in enumerate(('a4', 'c5', 'e5', 'a5'))], (0.48, 0.5, snare(r))), 1.4, 2800, 0.28, 6)
    yield 'grace', 0.62, lambda r: one(together(2.0, (0, 0.7, stamp(r)), *[(0.12 + 0.09 * i, 0.7, vibes(hz(n), 1.6, r)) for i, n in enumerate(('d5', 'f5', 'a5', 'e6'))]), 1.1, 3000, 0.3, 7)
    for i in range(3): yield f'rune{i + 1}', 0.30, lambda r, i=i: together(0.16, (0, 0.8, key(r, 1500 + 160 * i)), (0.02, 0.5, ring(time(0.13), [(2637 * 2 ** (i / 6), 1, 0.12), (6900, 0.3, 0.04)], r)))
    for i in range(3): yield f'hurt{i + 1}', 0.74, lambda r, i=i: one(together(0.5, (0, 1.1, thud(0.4, 82 - 6 * i, r, 1.1)), (0.0, 0.5, snare(r, 0.2, 150, 1.0)), (0.01, 0.2, paper(0.25, r))), 0.5, 1900, 0.16, 11 + i)
    yield 'death', 0.84, lambda r: one(together(6.4, (0, 0.55, buzzer(0.85)), (0.95, 1.3, door(2.4, 46, r)), (1.0, 0.7, drum(38, 3.4, r)), (1.9, 0.6, stamp(r, 64)), *[(2.4 + 0.42 * i, 0.38, horn(hz(n), 0.40 if i < 3 else 2.2, r)) for i, n in enumerate(('a4', 'g#4', 'g4', 'd4'))], (3.6, 0.35, bowed(hz('d1'), 2.7, r, 3, 0.8, 1.6, 420))), 2.4, 1800, 0.34, 15)
    for i in range(4): yield f'slash{i + 1}', 0.64, lambda r, i=i: one(together(0.5, (0, 0.6, whoosh(0.20, 1150 + 130 * i, r, 0.4)), (0.06, 0.9, thud(0.22, 112 + 6 * i, r, 1.0)), (0.062, 0.5, snare(r, 0.18, 210, 1.1)), (0.065, 0.35, paper(0.14, r))), 0.4, 2600, 0.14, 20 + i)
    for i in range(3): yield f'sweep{i + 1}', 0.50, lambda r, i=i: one(together(0.6, (0, 1.0, whoosh(0.40, 900 + 120 * i, r, 0.42)), (0.10, 0.5, paper(0.34, r))), 0.4, 2600, 0.16, 25 + i)
    for i in range(3): yield f'critical{i + 1}', 0.82, lambda r, i=i: one(together(0.9, (0, 0.5, whoosh(0.16, 1300, r, 0.4)), (0.05, 1.2, stamp(r, 60 + 5 * i)), (0.05, 0.8, snare(r, 0.3, 160, 1.2)), (0.06, 0.30, horn(hz(('d4', 'f4', 'g#4')[i]), 0.35, r)), (0.06, 0.4, door(0.7, 74, r))), 0.8, 2500, 0.22, 30 + i)
    for i in range(3): yield f'miss{i + 1}', 0.34, lambda r, i=i: together(0.34, (0, 0.8, whoosh(0.32, 1000 + 150 * i, r, 0.42)), (0.05, 0.4, paper(0.22, r)))
    for i in range(4): yield f'shield{i + 1}', 0.76, lambda r, i=i: one(door(0.7, 104 + 9 * i, r), 0.7, 2500, 0.22, 35 + i)
    yield 'shatter', 0.78, lambda r: one(together(1.3, (0, 1.0, door(0.9, 84, r)), (0.01, 0.6, sparkle(0.8, r, 16, ('c7', 'd#7', 'g7', 'a7'), 0.35)), (0.02, 0.6, snare(r, 0.4, 140, 1.4)), (0.08, 0.5, rubble(0.9, r, 18, 0.9))), 0.9, 2800, 0.24, 40)
    yield 'rebirth', 0.80, lambda r: one(together(3.2, (0, 0.40, buzzer(0.42, 128)), (0.50, 0.40, buzzer(0.42, 128)), (1.0, 1.1, door(1.6, 58, r)), *[(1.15 + 0.10 * i, 0.5, vibes(hz(n), 1.9, r)) for i, n in enumerate(('d4', 'a4', 'd5', 'f5'))]), 1.8, 2300, 0.3, 41)
    for i in range(4): yield f'stone_break{i + 1}', 0.70, lambda r, i=i: together(0.6, (0, 0.8, thud(0.18, 126 - 8 * i, r, 1.0)), (0, 1.0, rubble(0.5, r, 18, 1.4)), (0, 0.35, snare(r, 0.2, 180, 1.2)))
    for i in range(4): yield f'stone_hit{i + 1}', 0.42, lambda r, i=i: together(0.2, (0, 0.6, thud(0.1, 165 + 10 * i, r, 0.8)), (0, 0.7, rubble(0.14, r, 6, 1.3)), (0, 0.18, key(r, 800 + 60 * i)))
    for i in range(4): yield f'cave{i + 1}', 0.52, lambda r, i=i: one(together(9.0, (0, 0.6, bowed(hz(('d1', 'c1', 'd#1', 'f1')[i]), 8.4, r, 3, 4, 3, 360)), (1.0, 0.5, tape(door(2.4, 54 + 5 * i, r), 0.9, 0.7)), (3.0 + 0.4 * i, 0.22, buzzer(0.5, 96 + 8 * i)), *[(4.6 + 0.62 * k, 0.24, key(r, 420)) for k in range(5)], (6.2 - 0.4 * i, 0.28, vibes(hz(('g#4', 'd#4', 'b3', 'f#4')[i]), 2.6, r))), 3.8, 1500, 0.55, 45 + i)
    for i in range(2): yield f'bell{i + 1}', 0.82, lambda r, i=i: one(door(3.2, hz('d2') * (1 - 0.02 * i), r) + 0.6 * vibes(hz('d3'), 3.2, r), 2.0, 2300, 0.3, 50 + i)
    yield 'music_menu', 0.54, lights_out
    yield 'music_world', 0.42, yard


if __name__ == '__main__': make('redacted', 3900, effects(), sys.argv[1], sys.argv[2:])
