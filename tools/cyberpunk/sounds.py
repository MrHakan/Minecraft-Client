"""The sounds of the CYBERPUNK 2077 theme: blips, blades that glitch, a flat line, and synthesizers after dark.

Nothing is recorded, the tunes are made up, and nothing comes from the game CYBERPUNK 2077 or from Minecraft. See tools/sound/synth.py.
    python3 sounds.py ../../src/main/resources [name ...]
"""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'sound'))
from synth import *  # noqa: E402,F403


def blip(f, seconds=0.05, share=0.5): return gate(pulse(f, seconds, share), 0.001, seconds * 0.6)


def glitch(rng, seconds, low=300, high_f=4200, pieces=9):
    """Little pieces of tone and noise that have nothing to do with one another, as from a bad line."""
    out = np.zeros(int(seconds * RATE)); at = 0
    while at < len(out) - 200:
        n = min(len(out) - at, int(rng.uniform(0.4, 1.6) * len(out) / pieces)); kind = rng.random()
        if kind < 0.55: part = pulse(rng.uniform(low, high_f), n / RATE + 0.001, rng.choice((0.5, 0.25, 0.12)))[:n]
        elif kind < 0.85: part = crushed(rng.standard_normal(n), 4, rng.integers(3, 14)) * 0.5
        else: part = np.zeros(n)
        out[at:at + len(part)] += gate(part, 0.0008, min(0.004, n / RATE / 3)) * rng.uniform(0.4, 1); at += n
    return out


def sweep(start, end, seconds, share=0.5):
    f = start * (end / start) ** (time(seconds) / seconds); return pulse(f, seconds, share, 7000)


def metal(seconds, f, rng): t = time(seconds); return ring(t, [(f, 1, seconds), (f * 1.52, 0.7, seconds * 0.7), (f * 2.41, 0.6, seconds * 0.5), (f * 3.87, 0.5, seconds * 0.3), (f * 6.2, 0.3, seconds * 0.15)], rng)


def city_drive(rng):
    """The menu: a bass in eighths that never stops, a machine for drums, and a line over it that somebody plays by hand."""
    beat = 60 / 104; bars = [('a1', ('a3', 'c4', 'e4', 'g4')), ('a1', ('a3', 'c4', 'e4', 'g4')), ('f1', ('a3', 'c4', 'e4', 'f4')), ('g1', ('b3', 'd4', 'e4', 'g4'))] * 2 + [('d2', ('a3', 'd4', 'f4', 'a4')), ('a1', ('a3', 'c4', 'e4', 'g4')), ('f1', ('a3', 'c4', 'f4', 'g4')), ('e1', ('g#3', 'b3', 'e4', 'f4'))] * 2 + [('a1', ('a3', 'c4', 'e4', 'g4')), ('c2', ('g3', 'c4', 'e4', 'g4')), ('f1', ('a3', 'c4', 'e4', 'f4')), ('g1', ('b3', 'd4', 'e4', 'g4'))] * 3
    m = Mix(len(bars) * 4 * beat + 5); tune = [('e5', 32, 3), ('d5', 35, 1), ('c5', 36, 3), ('a4', 39, 1), ('a4', 40, 2), ('c5', 42, 2), ('b4', 44, 4), ('f5', 48, 3), ('e5', 51, 1), ('e5', 52, 2), ('c5', 54, 2), ('a4', 56, 3), ('c5', 59, 1), ('b4', 60, 4),
                                             ('a5', 64, 3), ('g5', 67, 1), ('g5', 68, 3), ('e5', 71, 1), ('f5', 72, 2), ('e5', 74, 2), ('d5', 76, 4), ('a5', 80, 3), ('c6', 83, 1), ('g5', 84, 3), ('e5', 87, 1), ('f5', 88, 4), ('d5', 92, 4)]
    kicks, snares, hats = [kick(np.random.default_rng(3)), snare(np.random.default_rng(4)), hat(np.random.default_rng(5))]; notes = {}
    note = lambda name, *how: notes.setdefault((name, how), synth(hz(name), *how, rng=np.random.default_rng(len(notes))))
    for i, (root, chord) in enumerate(bars):
        start = i * 4 * beat; full = 4 <= i < 24; end = i >= 24
        for b in range(8): octave = root[:-1] + str(int(root[-1]) + (b % 4 == 3)); m.put(start + b * beat / 2, gate(note(octave, beat / 2, 1500 if full else 700, 180, 0.10, 2, 0.008), 0.002, 0.03), 0.62)
        for k, n in enumerate(chord): m.put(start, note(n, 4 * beat + 0.8, 1100, 500, 1.4, 3, 0.011) * swell(int((4 * beat + 0.8) * RATE), 0.7, 0.9), 0.085, (-0.7, 0.7, -0.3, 0.3)[k], 0.35)
        for b in range(16):
            if i >= 2: n = chord[(b * 3 + i) % 4]; n = n[:-1] + str(int(n[-1]) + 1); m.put(start + b * beat / 4, gate(note(n, 0.22, 2600, 500, 0.05, 1, 0), 0.001, 0.08), 0.13 if not end else 0.10, 0.6 * np.sin(b * 0.8), 0.5)
        if full:
            for b in range(4): m.put(start + b * beat, kicks, 0.95)
            for b in (1, 3): m.put(start + b * beat, snares, 0.42, 0, 0.45)
            for b in range(8): m.put(start + (b + 0.5) * beat / 2, hats, 0.13 if b % 2 else 0.08, 0.25)
    for n, at, long in tune:
        f = hz(n); t = time(long * beat); bend = f * (1 + 0.006 * np.sin(2 * np.pi * 5.4 * t) * np.clip((t - 0.25) / 0.4, 0, 1)) * (1 - 0.03 * np.exp(-t * 28)); lead = shaped(pulse(bend, long * beat, 0.3, 6000), low(2600, 1)); m.put(at * beat, gate(lead, 0.01, 0.12), 0.20, 0.08, 0.55)
    out = m.done(2.2, 3400); return np.tanh(out * 0.9 / (np.abs(out).max() / 2.0)) * swell(len(out), 0.05, 4.5)[:, None]


def after_dark(rng):
    """Out there: a low hum the whole city makes, slow chords through rain, and signals from far off."""
    bars = [('a1', ('e3', 'g3', 'b3')), ('f1', ('e3', 'a3', 'c4')), ('c2', ('d3', 'g3', 'e4')), ('e1', ('d3', 'g3', 'b3')), ('a1', ('e3', 'g3', 'c4')), ('d2', ('f3', 'a3', 'c4')), ('f1', ('c3', 'g3', 'a3')), ('e1', ('d3', 'f#3', 'b3'))]; long = 10.0; m = Mix(len(bars) * long + 6); t = time(len(bars) * long + 6)
    for side in (-1, 1): r = np.random.default_rng(180 + side); m.put(0, shaped(noise(len(t) / RATE, r), band(2600, 1900)) * (0.8 + 0.2 * np.sin(2 * np.pi * t / 13 + side)) * swell(len(t), 5, 6), 0.045, side * 0.9)
    m.put(0, shaped(noise(len(t) / RATE, rng), band(62, 14)) * swell(len(t), 5, 6), 0.22)
    for i, (root, chord) in enumerate(bars):
        start = i * long; n = int((long + 3) * RATE); m.put(start, synth(hz(root), long + 3, 420, 190, 3, 3, 0.007, rng) * swell(n, 2.5, 3.5), 0.42)
        for k, name in enumerate(chord): m.put(start + 0.4 * k, synth(hz(name), long + 2.6, 900, 380, 3.5, 4, 0.010, rng, 5000) * swell(int((long + 2.6) * RATE), 3, 3.5), 0.12, (-0.7, 0, 0.7)[k], 0.5)
        when = start + rng.uniform(2, 3)
        for name in rng.choice(('e5', 'g5', 'a5', 'b5', 'd6'), 3, replace=False): m.put(when, sum(0.55 ** e * np.concatenate((np.zeros(int(e * 0.52 * RATE)), gate(synth(hz(name), 0.4, 2400, 600, 0.08, 2, 0.006, rng), 0.004, 0.2), np.zeros(int((3 - e) * 0.52 * RATE)))) for e in range(4)), 0.11, rng.uniform(-0.7, 0.7), 0.8); when += rng.choice((1.04, 1.56, 2.08))
        if i % 3 == 2: m.put(start + 5, tape(sweep(420, 380, 2.4, 0.2), 1, 0.8) * swell(int(2.4 * RATE / 0.9), 0.8, 1.0)[:len(tape(sweep(420, 380, 2.4, 0.2), 1, 0.8))], 0.022, 0.8, 1.0)
    return m.done(4.4, 2200)


def effects():
    one = lambda sound, seconds=0.7, dark=3200, wet=0.2, seed=3: hall(sound, seconds, dark, wet, seed, False)
    yield 'click', 0.42, lambda r: together(0.12, (0, 0.8, blip(2093, 0.022, 0.25)), (0.024, 1.0, blip(3136, 0.045, 0.25)), (0, 0.35, shaped(noise(0.03, r), high(4000, 1)) * np.exp(-time(0.03) * 220)))
    yield 'toast_in', 0.32, lambda r: together(0.50, (0, 0.5, glitch(r, 0.12)), (0.12, 0.8, blip(hz('e6'), 0.07, 0.25)), (0.20, 0.8, blip(hz('a6'), 0.07, 0.25)), (0.28, 0.9, blip(hz('b6'), 0.16, 0.25)))
    yield 'toast_out', 0.25, lambda r: together(0.34, (0, 0.8, blip(hz('b6'), 0.06, 0.25)), (0.07, 0.7, blip(hz('e6'), 0.09, 0.25)), (0.14, 0.3, glitch(r, 0.10)))
    yield 'triumph', 0.78, lambda r: one(together(4.2, (0, 0.9, kick(r)), (0, 0.25, glitch(r, 0.2)), *[(0.10 * i, 0.30, gate(synth(hz(n), 0.5, 5200, 900, 0.12, 2, 0.006, r), 0.002, 0.2)) for i, n in enumerate(('a4', 'c5', 'e5', 'a5', 'c6', 'e6'))], (0.62, 1.0, kick(r)), (0.62, 0.35, snare(r)), *[(0.62, 0.34, synth(hz(n), 3.2, 4200, 500, 0.7, 4, 0.011, r) * swell(int(3.2 * RATE), 0.004, 2.2)) for n in ('a2', 'e3', 'a3', 'c#4', 'e4', 'b4')]), 1.8, 3600, 0.3, 6)
    yield 'grace', 0.62, lambda r: one(together(2.0, (0, 0.5, sweep(220, 1760, 0.32, 0.3) * np.linspace(0.2, 1, int(0.32 * RATE))), *[(0.30 + 0.07 * i, 0.5, gate(synth(hz(n), 0.9, 5200, 900, 0.15, 2, 0.006, r), 0.002, 0.6)) for i, n in enumerate(('a4', 'e5', 'a5', 'b5'))], (0.30, 0.5, kick(r, 55))), 1.2, 3800, 0.28, 7)
    for i in range(3): yield f'rune{i + 1}', 0.28, lambda r, i=i: together(0.13, (0, 0.9, blip(1568 * 2 ** (i / 6), 0.028, 0.25)), (0.032, 0.9, blip(2349 * 2 ** (i / 6), 0.06, 0.25)))
    for i in range(3): yield f'hurt{i + 1}', 0.72, lambda r, i=i: one(together(0.5, (0, 1.0, thud(0.35, 74 - 5 * i, r, 0.9)), (0.005, 0.42, glitch(r, 0.20, 160, 1600, 7)), (0.03, 0.22, sweep(900 + 120 * i, 120, 0.28, 0.3))), 0.4, 2400, 0.14, 11 + i)
    yield 'death', 0.80, lambda r: one(together(6.6, (0, 1.0, drum(38, 3, r)), (0, 0.45, glitch(r, 0.7, 100, 2600, 22)), (0.25, 0.42, tape(synth(hz('a2'), 2.2, 2600, 300, 0.8, 4, 0.012, r), 1.0, 0.18)[:int(3.6 * RATE)]), *[(0.95 + 0.42 * i, 0.22, blip(988, 0.10)) for i in range(3)], (2.30, 0.17, gate(np.sin(2 * np.pi * 988 * time(3.0)) + 0.2 * np.sin(2 * np.pi * 1976 * time(3.0)), 0.004, 1.2)), (2.3, 0.6, drum(34, 3.6, r))), 2.6, 1900, 0.32, 15)
    for i in range(4): yield f'slash{i + 1}', 0.62, lambda r, i=i: one(together(0.55, (0, 0.65, whoosh(0.22, 1900 + 200 * i, r, 0.4)), (0.05, 0.42, metal(0.4, 940 + 120 * i, r)), (0.055, 0.7, thud(0.2, 105, r, 0.8)), (0.09, 0.20, glitch(r, 0.10, 900, 5200, 6))), 0.5, 3800, 0.16, 20 + i)
    for i in range(3): yield f'sweep{i + 1}', 0.50, lambda r, i=i: one(together(0.6, (0, 1.0, whoosh(0.40, 1300 + 180 * i, r, 0.42)), (0.05, 0.16, sweep(2600 + 300 * i, 420, 0.34, 0.2) * swell(int(0.34 * RATE), 0.08, 0.2)), (0.24, 0.16, glitch(r, 0.14, 800, 4600, 6))), 0.5, 3600, 0.18, 25 + i)
    for i in range(3): yield f'critical{i + 1}', 0.80, lambda r, i=i: one(together(0.9, (0, 0.5, whoosh(0.16, 2000, r, 0.4)), (0.05, 1.1, kick(r, 50 + 4 * i)), (0.05, 0.6, metal(0.7, 620 + 90 * i, r)), (0.06, 0.40, glitch(r, 0.26, 200, 5200, 14)), (0.10, 0.22, sweep(3400, 160, 0.5, 0.3))), 0.8, 3400, 0.22, 30 + i)
    for i in range(3): yield f'miss{i + 1}', 0.34, lambda r, i=i: together(0.32, (0, 1, whoosh(0.30, 1500 + 220 * i, r, 0.42)), (0.12, 0.08, glitch(r, 0.08, 1200, 5000, 5)))
    for i in range(4): yield f'shield{i + 1}', 0.72, lambda r, i=i: one(together(0.8, (0, 0.8, thud(0.2, 118, r, 0.6)), (0, 0.5, metal(0.7, 410 + 50 * i, r)), (0, 0.26, sweep(180 + 20 * i, 95, 0.5, 0.35) * np.exp(-time(0.5) * 6)), (0.02, 0.22, shaped(noise(0.4, r), high(3800, 1)) * np.exp(-time(0.4) * 14))), 0.7, 3400, 0.22, 35 + i)
    yield 'shatter', 0.78, lambda r: one(together(1.4, (0, 0.8, metal(0.8, 380, r)), (0, 0.9, kick(r, 52)), (0.02, 0.5, glitch(r, 0.5, 200, 6000, 24)), (0.05, 0.5, sparkle(0.9, r, 18, ('c7', 'e7', 'g7', 'b7'), 0.3)), (0.08, 0.3, sweep(2400, 60, 1.0, 0.3))), 0.9, 3800, 0.24, 40)
    yield 'rebirth', 0.80, lambda r: one(together(3.4, (0, 0.35, glitch(r, 0.35, 200, 4000, 14)), (0.2, 0.45, sweep(55, 880, 1.0, 0.3) * np.linspace(0.1, 1, int(1.0 * RATE)) ** 1.5), (1.2, 1.0, kick(r, 44, 0.6)), (1.2, 0.5, snare(r)), *[(1.2, 0.32, synth(hz(n), 2.1, 4600, 420, 0.6, 4, 0.012, r) * swell(int(2.1 * RATE), 0.004, 1.5)) for n in ('a2', 'e3', 'a3', 'e4')], *[(1.28 + 0.08 * i, 0.4, blip(hz(n), 0.09, 0.25)) for i, n in enumerate(('a5', 'e6', 'a6'))]), 1.8, 3200, 0.3, 41)
    for i in range(4): yield f'stone_break{i + 1}', 0.68, lambda r, i=i: together(0.6, (0, 0.8, thud(0.18, 122 - 8 * i, r, 0.9)), (0, 0.9, rubble(0.5, r, 16, 1.2)), (0.01, 0.13, metal(0.25, 700 + 90 * i, r)), (0.03, 0.12, glitch(r, 0.08, 400, 3000, 4)))
    for i in range(4): yield f'stone_hit{i + 1}', 0.40, lambda r, i=i: together(0.2, (0, 0.6, thud(0.1, 170 + 12 * i, r, 0.7)), (0, 0.6, rubble(0.14, r, 6, 1.1)), (0, 0.10, metal(0.12, 1100 + 80 * i, r)))
    for i in range(4): yield f'cave{i + 1}', 0.52, lambda r, i=i: one(together(9.0, (0, 0.7, synth(hz(('a1', 'g1', 'f1', 'e1')[i]), 8.6, 260, 120, 3, 3, 0.012, r) * swell(int(8.6 * RATE), 3, 4)), (0, 0.10, shaped(noise(8.6, r), band(120 * (i + 2), 30)) * swell(int(8.6 * RATE), 3, 4)), (1.6 + 0.5 * i, 0.10, glitch(r, 0.5, 200, 3000, 12)), (3.2, 0.18, tape(metal(2.6, 230 + 40 * i, r), 0.8, 0.5)), (5.4 - 0.3 * i, 0.07, glitch(r, 0.3, 600, 5000, 8)), (6.0, 0.10, sweep(520 + 60 * i, 130, 1.8, 0.2) * swell(int(1.8 * RATE), 0.5, 0.9))), 4.0, 1900, 0.55, 45 + i)
    for i in range(2): yield f'bell{i + 1}', 0.80, lambda r, i=i: one(together(3.4, (0, 0.8, metal(3.2, hz('e3') * (1 - 0.02 * i), r)), (0, 0.4, synth(hz('e2'), 2.4, 2600, 240, 0.4, 4, 0.012, r) * swell(int(2.4 * RATE), 0.003, 1.8)), (0, 0.7, kick(r, 48))), 2.2, 2600, 0.3, 50 + i)
    yield 'music_menu', 0.54, city_drive
    yield 'music_world', 0.42, after_dark


if __name__ == '__main__': make('cyberpunk', 2900, effects(), sys.argv[1], sys.argv[2:])
