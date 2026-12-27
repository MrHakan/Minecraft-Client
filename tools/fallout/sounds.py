"""The sounds of the FALLOUT theme: relays, a counter that ticks, pipes, bad concrete, and a radio that plays the tunes of a time before.

Nothing is recorded, the tunes are made up, and nothing comes from the game FALLOUT or from Minecraft. See tools/sound/synth.py.
    python3 sounds.py ../../src/main/resources [name ...]
"""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'sound'))
from synth import *  # noqa: E402,F403


def relay(rng, f=1900): t = time(0.05); return ring(t, [(f, 1, 0.012), (f * 1.7, 0.6, 0.008), (f * 0.31, 0.9, 0.02)], rng) + shaped(noise(0.05, rng), high(2000, 1)) * np.exp(-t * 500) * 0.8
def pipe(seconds, f, rng): t = time(seconds); return ring(t, [(f, 1, seconds), (f * 2.76, 0.7, seconds * 0.6), (f * 5.40, 0.4, seconds * 0.35), (f * 8.93, 0.2, seconds * 0.2)], rng) + shaped(noise(seconds, rng), high(1500, 1)) * np.exp(-t * 90) * 0.7
def sheet(seconds, f, rng): t = time(seconds); return sum(ring(t, [(f * r * rng.uniform(0.96, 1.04), g, seconds * l)], rng) for r, g, l in ((1, 1, 0.7), (1.41, 0.9, 0.6), (1.93, 0.8, 0.5), (2.6, 0.7, 0.4), (3.3, 0.5, 0.3), (4.7, 0.4, 0.2))) * (1 + 0.5 * np.sin(2 * np.pi * 17 * t) * np.exp(-t * 5)) * 0.5 + shaped(noise(seconds, rng), band(900, 700)) * np.exp(-t * 28)


def old_song(rng):
    """The menu: a small band on an old set, a hundred to the minute, swinging. Six, two, five, one, and round again."""
    beat = 0.60; third = beat * 2 / 3; bars = ['c', 'a', 'd', 'g', 'c', 'a', 'd', 'g', 'e', 'a', 'd', 'g', 'c', 'f', 'c', 'g'] * 2; tones = {'c': ('c2', 'g2', 'e3', 'a3', 'c4'), 'a': ('a1', 'e2', 'g3', 'c#4', 'e4'), 'd': ('d2', 'a2', 'f3', 'c4', 'd4'), 'g': ('g1', 'd2', 'f3', 'b3', 'd4'), 'e': ('e2', 'b2', 'g3', 'd4', 'e4'), 'f': ('f1', 'c2', 'e3', 'a3', 'c4')}
    m = Mix(len(bars) * 4 * beat + 4)
    tune = [('e4', 0, 1.5), ('g4', 1.67, 1), ('a4', 3, 1), ('e4', 4, 2.4), ('c#5', 6.67, 1.3), ('d5', 8, 1.5), ('c5', 9.67, .9), ('a4', 11, 1), ('b4', 12, 3), None, ('g4', 15.67, .33), ('c5', 16, 1.5), ('b4', 17.67, 1), ('a4', 19, 1), ('g4', 20, 1), ('a4', 21, 1), ('c#5', 22, 2), ('f5', 24, 1.6), ('d5', 25.67, 1), ('c5', 27, 1), ('b4', 28, 1.6), ('g4', 30, 1.6),
            ('g5', 32, 2), ('e5', 34, 1.5), ('d5', 35.67, .33), ('c#5', 36, 1), ('e5', 37, 1), ('a4', 38, 2), ('f4', 40, 1), ('a4', 41, 1), ('c5', 42, 1), ('d5', 43, 1), ('b4', 44, 2), ('d5', 46, 2), ('c5', 48, 3), ('a4', 51.67, .33), ('a4', 52, 1), ('c5', 53, 1), ('f5', 54, 1.5), ('e5', 55.67, .33), ('e5', 56, 3), ('d5', 60, 1), ('b4', 61, 1), ('g4', 62, 2)]
    for i, chord in enumerate(bars):
        c = tones[chord]; start = i * 4 * beat
        for b, n in enumerate((0, 1, 0, 1)): m.put(start + b * beat, plucked(hz(c[n]), 0.9, rng, 0.9), 0.95)
        for b in (1, 3): m.put(start + b * beat, brush(rng, 0.20), 0.28, 0.2); [m.put(start + b * beat + 0.006 * k, plucked(hz(n), 0.35, rng, 0.35), 0.30, -0.3) for k, n in enumerate(c[2:])]
        for b in range(4): m.put(start + b * beat, hat(rng, 0.06), 0.10, 0.3); m.put(start + b * beat + third, hat(rng, 0.05), 0.07 if b % 2 else 0.03, 0.3)
    for turn in (0, 1):
        for note in filter(None, tune): m.put((note[1] + turn * 64) * beat, reed(hz(note[0]) / (2 if turn else 1), note[2] * beat * 0.95, rng), 0.55 if turn else 0.42, 0.1, 0.25)
    out = m.done(1.2, 1800); side = [radio(out[:, k], np.random.default_rng(5), 0.018, 7) for k in range(2)]; return np.stack(side, 1) * swell(len(out), 0.4, 3)[:, None]


def wasteland(rng):
    """Out there: wind, a string somewhere, and an old guitar that remembers four notes at a time."""
    bars = [('e2', 'b2'), ('c2', 'g2'), ('a1', 'e2'), ('b1', 'f#2'), ('e2', 'g2'), ('d2', 'a2'), ('a1', 'e2'), ('e2', 'b2')]; m = Mix(len(bars) * 9.5 + 6); t = time(len(bars) * 9.5 + 6)
    for side in (-1, 1): r = np.random.default_rng(80 + side); m.put(0, shaped(noise(len(t) / RATE, r), band(340, 170)) * (0.5 + 0.5 * np.sin(2 * np.pi * t / 17 + side) * np.sin(2 * np.pi * t / 7.3)) * swell(len(t), 4, 6), 0.20, side * 0.8)
    for i, (low_note, high_note) in enumerate(bars):
        start = i * 9.5; m.put(start, bowed(hz(low_note), 11, rng, 3, 3, 3.8, 520), 0.42, -0.2, 0.3); m.put(start + 0.8, bowed(hz(high_note), 9.5, rng, 2, 3, 3.5, 700), 0.20, 0.3, 0.3); when = start + 1.2
        for note in rng.choice(('e3', 'g3', 'a3', 'b3', 'd4', 'e4', 'g4'), rng.integers(3, 5), replace=False):
            f = hz(note); string = plucked(f, 4.5, rng, 0.25); m.put(when, string * (1 + 0.35 * np.sin(2 * np.pi * 5.6 * time(4.5))), 0.42, rng.uniform(-0.4, 0.4), 0.55); when += rng.choice((0.7, 1.05, 1.4))
        if i % 3 == 1: m.put(start + 6.5, tape(sheet(3.0, 96, rng), 0.7, 0.5), 0.10, 0.6, 0.9)
    return m.done(4.0, 1700)


def effects():
    one = lambda sound, seconds=0.8, dark=2200, wet=0.22, seed=3: hall(sound, seconds, dark, wet, seed, False)
    yield 'click', 0.50, lambda r: together(0.16, (0, 1.0, relay(r)), (0.045, 0.6, relay(r, 2400)), (0.004, 0.10, gate(pulse(620, 0.06, 0.3))))
    yield 'toast_in', 0.34, lambda r: together(0.62, *[(0.06 * i, r.uniform(0.6, 1), relay(r, r.uniform(1500, 2500))) for i in range(6)], (0.40, 0.35, gate(pulse(880, 0.09, 0.4))), (0.50, 0.35, gate(pulse(1175, 0.10, 0.4))))
    yield 'toast_out', 0.26, lambda r: together(0.34, *[(0.07 * i, 0.9 - 0.2 * i, relay(r, 1800 - 200 * i)) for i in range(4)])
    yield 'triumph', 0.74, lambda r: radio(hall(together(3.4, *[(when, 0.5, sum(reed(hz(n), long, r, 0.02, 0.10) + 0.4 * synth(hz(n), long, 3200, 1500, 0.3, 2, 0.004, r) for n in chord)) for when, long, chord in ((0, 0.22, ('g3', 'c4', 'e4')), (0.26, 0.22, ('g3', 'c4', 'e4')), (0.52, 0.40, ('a3', 'c4', 'f4')), (0.98, 1.7, ('g3', 'c4', 'e4', 'g4', 'c5')))], (0, 0.5, snare(r)), (0.98, 0.9, kick(r))), 1.4, 2400, 0.3, 6, False), r, 0.02, 10)
    yield 'grace', 0.62, lambda r: one(together(1.9, *[(0.11 * i, 0.8, vibes(hz(n), 1.4, r)) for i, n in enumerate(('c5', 'e5', 'g5', 'a5', 'c6'))], (0.62, 0.5, vibes(hz('e6'), 1.2, r)), (0, 0.4, relay(r))), 1.0, 3200, 0.3, 7)
    for i in range(3): yield f'rune{i + 1}', 0.30, lambda r, i=i: together(0.14, (0, 0.9, ticks(0.10, r, 60)), (0.0, 0.5, gate(pulse(740 + 130 * i, 0.05, 0.3))), (0.05, 0.4, gate(pulse(990 + 130 * i, 0.06, 0.3))))
    for i in range(3): yield f'hurt{i + 1}', 0.72, lambda r, i=i: one(together(0.5, (0, 1.0, thud(0.4, 78 - 6 * i, r, 1.0)), (0.01, 0.16, sheet(0.35, 210 + 40 * i, r)), (0.03, 0.35, ticks(0.4, r, 40))), 0.5, 1700, 0.18, 11 + i)
    yield 'death', 0.84, lambda r: one(together(6.4, (0, 0.6, radio(tape(together(3.0, (0, 1, sum(reed(hz(n), 3.0, r, 0.01, 0.3) for n in ('c4', 'e4', 'g4')))), 1.0, 0.12), r, 0.03, 14)), (0, 0.9, drum(40, 3, r)), (0.4, 0.5, bowed(hz('e1'), 5.6, r, 4, 1.4, 3.0, 420)), (0.2, 0.55, ticks(5.2, r, np.linspace(70, 1, int(5.2 * RATE))))), 2.8, 1500, 0.35, 15)
    for i in range(4): yield f'slash{i + 1}', 0.62, lambda r, i=i: one(together(0.6, (0, 0.6, whoosh(0.24, 800 + 90 * i, r, 0.4)), (0.07, 0.85, thud(0.3, 96 + 6 * i, r, 1.0)), (0.072, 0.34, pipe(0.5, 330 + 46 * i, r))), 0.5, 2200, 0.18, 20 + i)
    for i in range(3): yield f'sweep{i + 1}', 0.50, lambda r, i=i: one(together(0.6, (0, 1.0, whoosh(0.42, 640 + 90 * i, r, 0.42)), (0.12, 0.12, pipe(0.4, 520 + 60 * i, r))), 0.5, 2400, 0.2, 25 + i)
    for i in range(3): yield f'critical{i + 1}', 0.80, lambda r, i=i: one(together(0.9, (0, 0.6, whoosh(0.20, 900, r, 0.4)), (0.06, 1.1, thud(0.4, 66 + 5 * i, r, 1.2)), (0.06, 0.55, pipe(0.9, 214 + 22 * i, r)), (0.08, 0.5, rubble(0.5, r, 10, 1.3))), 0.9, 2200, 0.25, 30 + i)
    for i in range(3): yield f'miss{i + 1}', 0.34, lambda r, i=i: whoosh(0.34, 720 + 120 * i, r, 0.42)
    for i in range(4): yield f'shield{i + 1}', 0.76, lambda r, i=i: one(together(0.9, (0, 0.9, thud(0.25, 110, r, 0.7)), (0, 0.75, sheet(0.8, 150 + 24 * i, r))), 0.8, 2400, 0.25, 35 + i)
    yield 'shatter', 0.78, lambda r: one(together(1.3, (0, 0.7, sheet(1.0, 190, r)), (0, 0.9, thud(0.3, 88, r, 1.1)), (0.02, 0.6, sparkle(0.8, r, 16, ('c7', 'd7', 'g7', 'a7'), 0.35)), (0.04, 0.5, rubble(0.9, r, 20, 0.7))), 0.9, 2800, 0.25, 40)
    yield 'rebirth', 0.80, lambda r: one(together(3.2, (0, 0.9, relay(r, 900)), (0.05, 0.8, tape(synth(hz('a1'), 1.1, 900, 900, 1, 3, 0.01, r), 0.25, 1.8)), (1.05, 0.7, drum(50, 1.6, r)), (1.05, 0.6, synth(hz('a2'), 1.9, 2400, 500, 0.5, 4, 0.008, r) * swell(int(1.9 * RATE), 0.01, 1.2)), (1.1, 0.4, vibes(hz('e5'), 1.6, r)), (1.25, 0.4, vibes(hz('a5'), 1.6, r))), 1.6, 2600, 0.3, 41)
    for i in range(4): yield f'stone_break{i + 1}', 0.70, lambda r, i=i: together(0.7, (0, 0.8, thud(0.2, 128 - 9 * i, r, 1.0)), (0, 1.0, rubble(0.6, r, 22, 1.5)), (0.02, 0.35, shaped(noise(0.5, r), band(700, 500)) * np.exp(-time(0.5) * 9)))
    for i in range(4): yield f'stone_hit{i + 1}', 0.42, lambda r, i=i: together(0.24, (0, 0.5, thud(0.12, 160 + 10 * i, r, 0.8)), (0, 0.8, rubble(0.16, r, 7, 1.3)))
    for i in range(4): yield f'cave{i + 1}', 0.52, lambda r, i=i: one(together(9.0, (0, 0.6, shaped(noise(8.6, r), band(190 + 40 * i, 80)) * swell(int(8.6 * RATE), 3, 4)), (1.0 + i * 0.6, 0.35, tape(sheet(3.4, 74 + 9 * i, r), 0.75, 0.45)), (3.4, 0.30, ticks(4.5, r, 5 + 4 * i)), (5.6 - i * 0.4, 0.28, pipe(2.6, 140 + 30 * i, r))), 3.8, 1300, 0.55, 45 + i)
    for i in range(2): yield f'bell{i + 1}', 0.82, lambda r, i=i: one(sheet(3.6, hz('a2') * (1 - 0.015 * i), r) * 0.4 + pipe(3.6, hz('a3'), r), 2.0, 2200, 0.3, 50 + i)
    yield 'music_menu', 0.52, old_song
    yield 'music_world', 0.42, wasteland


if __name__ == '__main__': make('fallout', 1900, effects(), sys.argv[1], sys.argv[2:])
