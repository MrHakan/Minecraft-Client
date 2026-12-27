"""The sounds of the ELDEN RING theme: metal, stone, bells, a choir and strings, worked out tone by tone.

Nothing is recorded and nothing comes from the game ELDEN RING or from Minecraft. Needs numpy, and ffmpeg for Ogg Vorbis.
    python3 sounds.py ../../src/main/resources [name ...]
"""
import os, subprocess, sys, tempfile, wave
import numpy as np

RATE = 44100
NOTE = {name: i for i, name in enumerate(('c', 'c#', 'd', 'd#', 'e', 'f', 'f#', 'g', 'g#', 'a', 'a#', 'b'))}
NOTE['bb'] = 10; NOTE['eb'] = 3


def hz(name): return 440 * 2 ** ((NOTE[name[:-1]] + 12 * (int(name[-1]) + 1) - 69) / 12)


def time(seconds): return np.arange(int(seconds * RATE)) / RATE


def noise(seconds, rng): return rng.standard_normal(int(seconds * RATE))


def shaped(sound, gain):
    """Sends a sound through a filter given as the gain at every frequency."""
    n = len(sound); size = 1 << int(np.ceil(np.log2(n + 2048))); f = np.fft.rfftfreq(size, 1 / RATE)
    return np.fft.irfft(np.fft.rfft(sound, size) * gain(f), size)[:n]


def low(cut, steep=2): return lambda f: 1 / (1 + (f / cut) ** (2 * steep))
def high(cut, steep=2): return lambda f: 1 - 1 / (1 + (f / cut) ** (2 * steep))
def band(middle, wide): return lambda f: np.exp(-((f - middle) / wide) ** 2)


def hall(sound, seconds=2.6, dark=2600, wet=0.35, seed=1, stereo=True):
    """A stone hall: what comes back from its walls, later and duller."""
    n = len(sound) + int(seconds * RATE); size = 1 << int(np.ceil(np.log2(n * 2))); out = []
    for side in range(2 if stereo else 1):
        rng = np.random.default_rng(seed + side); t = time(seconds); back = noise(seconds, rng) * np.exp(-t * 6.2 / seconds) * np.clip(t / 0.018, 0, 1); back = shaped(back, low(dark, 1)); back = shaped(back, high(130, 1)); back /= np.sqrt(np.sum(back ** 2))
        out.append(np.fft.irfft(np.fft.rfft(sound, size) * np.fft.rfft(back, size), size)[:n] * wet)
        out[-1][:len(sound)] += sound * (1 - wet * 0.5)
    return np.stack(out, 1) if stereo else out[0]


def ring(t, partials, rng=None):
    """Struck metal, stone or glass: tones of their own that die away each at its own speed. (frequency, strength, seconds)"""
    out = np.zeros(len(t))
    for f, strength, lasts in partials: out += strength * np.sin(2 * np.pi * f * t + (rng.uniform(0, 6.28) if rng else 0)) * np.exp(-t * 4.6 / lasts)
    return out


def at(where, what, second, gain=1.0):
    start = int(second * RATE); end = min(len(where), start + len(what)); where[start:end] += what[:end - start] * gain


def swell(n, rise, fall):
    env = np.ones(n); a, b = min(n, int(rise * RATE)), min(n, int(fall * RATE)); env[:a] = np.sin(np.linspace(0, np.pi / 2, a)) ** 2; env[n - b:] *= np.cos(np.linspace(0, np.pi / 2, b)) ** 2
    return env


# ---------------------------------------------------------------- those who sing and play

VOWELS = {'ah': ((680, 1.0, 130), (1120, 0.55, 150), (2800, 0.16, 260)), 'oh': ((460, 1.0, 110), (820, 0.50, 120), (2600, 0.10, 260)), 'oo': ((330, 1.0, 100), (680, 0.28, 110), (2400, 0.05, 260))}


def sung(f, seconds, vowel, rng, voices=4, rise=0.9, fall=1.4):
    t = time(seconds); out = np.zeros(len(t)); throat = VOWELS[vowel]
    for _ in range(voices):
        wobble = 1 + rng.normal(0, 0.0028) + 0.0042 * np.sin(2 * np.pi * rng.uniform(4.6, 5.7) * t + rng.uniform(0, 6.28)) * np.clip(t / 1.2, 0, 1) + 0.0016 * np.sin(2 * np.pi * rng.uniform(0.3, 0.9) * t + rng.uniform(0, 6.28))
        phase = 2 * np.pi * np.cumsum(f * wobble) / RATE; late = rng.uniform(0, 0.12)
        for n in range(1, int(min(34, 4200 / f)) + 1):
            strength = sum(g * np.exp(-((n * f - m) / w) ** 2 / 2) for m, g, w in throat) + 0.05 / n
            if strength > 0.004: out += strength / n ** 0.55 * np.sin(n * phase + rng.uniform(0, 6.28))
    breath = shaped(noise(seconds, rng), lambda f: sum(g * np.exp(-((f - m) / (w * 2)) ** 2) for m, g, w in throat)) * 0.10
    return (out / voices + breath) * swell(len(t), rise, fall)


def bowed(f, seconds, rng, players=4, rise=0.7, fall=1.1, bright=1700, vibrato=0.0045):
    t = time(seconds); out = np.zeros(len(t))
    for _ in range(players):
        wobble = 1 + rng.normal(0, 0.0022) + vibrato * np.sin(2 * np.pi * rng.uniform(4.8, 6.0) * t + rng.uniform(0, 6.28)) * np.clip((t - 0.25) / 0.9, 0, 1)
        phase = 2 * np.pi * np.cumsum(f * wobble) / RATE
        for n in range(1, int(min(26, 6000 / f)) + 1): out += np.sin(n * phase + rng.uniform(0, 6.28)) / n ** 0.95 / (1 + (n * f / bright) ** 2) * (1 + 0.5 * np.exp(-((n * f - 480) / 160) ** 2))
    return (out / players + shaped(noise(seconds, rng), band(2200, 1200)) * 0.018) * swell(len(t), rise, fall)


def plucked(f, seconds, rng, soft=0.5):
    t = time(seconds); out = np.zeros(len(t))
    for n in range(1, int(min(18, 7000 / f)) + 1): out += np.sin(2 * np.pi * f * n * (1 + 0.00012 * n * n) * t) * abs(np.sin(n * np.pi * 0.21)) / n ** (1.1 + soft) * np.exp(-t * (1.1 + 0.55 * n) * (f / 220) ** 0.45)
    return out * np.clip(t / 0.003, 0, 1) + shaped(noise(seconds, rng), band(1800, 900)) * np.exp(-t * 90) * 0.12


def bell(f, seconds, rng):
    t = time(seconds)
    return ring(t, [(f * r, g, seconds * l) for r, g, l in ((0.5, 0.55, 1.0), (1.0, 1.0, 0.72), (1.19, 0.62, 0.62), (1.5, 0.42, 0.45), (2.0, 0.60, 0.40), (2.51, 0.28, 0.26), (2.66, 0.22, 0.22), (3.01, 0.20, 0.18), (4.1, 0.16, 0.10), (5.4, 0.10, 0.06))], rng) * (1 + 0.10 * np.sin(2 * np.pi * 0.9 * t)) + shaped(noise(seconds, rng), band(2400, 1500)) * np.exp(-t * 55) * 0.25


def drum(f, seconds, rng):
    t = time(seconds); return np.sin(2 * np.pi * np.cumsum(f * (1 + 0.9 * np.exp(-t * 26))) / RATE) * np.exp(-t * 3.6) + shaped(noise(seconds, rng), low(700, 1)) * np.exp(-t * 20) * 0.5


# ---------------------------------------------------------------- blows

def whoosh(seconds, middle, rng, peak=0.4):
    """A blade through the air: noise whose pitch goes up and down again."""
    t = time(seconds); env = np.exp(-((t - seconds * peak) / (seconds * 0.17)) ** 2); out = np.zeros(len(t)); raw = noise(seconds, rng)
    for i in range(5): out += shaped(raw, band(middle * (0.55 + 0.28 * i), middle * 0.22)) * np.exp(-((t - seconds * (peak - 0.16 + 0.08 * i)) / (seconds * 0.13)) ** 2)
    return out * (0.4 + 0.6 * env)


def steel(seconds, f, rng, bright=1.0):
    t = time(seconds); parts = [(f * r * rng.uniform(0.985, 1.015), g * bright ** i, seconds * l) for i, (r, g, l) in enumerate(((1.0, 0.8, 1.0), (1.58, 0.9, 0.8), (2.24, 1.0, 0.66), (2.92, 0.75, 0.5), (3.74, 0.6, 0.42), (4.81, 0.5, 0.3), (6.27, 0.35, 0.22), (7.9, 0.25, 0.16)))]
    return ring(t, parts, rng) * 0.5 + shaped(noise(seconds, rng), high(2500, 1)) * np.exp(-t * 70) * 0.5


def thud(seconds, f, rng, crunch=0.5):
    t = time(seconds); return np.sin(2 * np.pi * np.cumsum(f * (1 + 1.4 * np.exp(-t * 40))) / RATE) * np.exp(-t * 15) + shaped(noise(seconds, rng), band(420, 330)) * np.exp(-t * 26) * crunch * 1.6 + shaped(noise(seconds, rng), band(1500, 800)) * np.exp(-t * 60) * crunch * 0.7


def rubble(seconds, rng, count=14, heavy=1.0):
    out = np.zeros(int(seconds * RATE))
    for i in range(count):
        t = time(0.16); f = rng.uniform(260, 1500) / heavy; piece = ring(t, [(f, 0.6, 0.05), (f * 1.7, 0.4, 0.035), (f * 2.6, 0.3, 0.025)], rng) + shaped(noise(0.16, rng), band(f * 1.6, f)) * np.exp(-t * 75) * 1.2
        at(out, piece, abs(rng.normal(0, seconds * 0.26)) if i > 2 else 0.004 * i, rng.uniform(0.25, 1.0) * (1.4 if i < 3 else 1))
    return out


def sparkle(seconds, rng, count, notes, spread=0.6):
    out = np.zeros(int(seconds * RATE))
    for i in range(count): f = hz(rng.choice(notes)) * rng.choice((1, 2)); t = time(0.9); at(out, ring(t, [(f, 1, 0.55), (f * 2.76, 0.3, 0.22), (f * 5.4, 0.12, 0.1)], rng) * np.clip(t / 0.002, 0, 1), spread * (i / count) ** 0.8 + rng.uniform(0, 0.05), rng.uniform(0.35, 1))
    return out


def together(seconds, *parts):
    out = np.zeros(int(seconds * RATE))
    for second, gain, sound in parts: at(out, sound, second, gain)
    return out


# ---------------------------------------------------------------- music

def piece(bars, length, tail, rng, voices):
    """@param bars chords as lists of notes from the bass up @param voices what plays one bar: (index, chord, second) -> [(second, gain, pan, sound)]"""
    total = len(bars) * length + tail; out = np.zeros((int(total * RATE), 2))
    for i, chord in enumerate(bars):
        for second, gain, pan, sound in voices(i, chord, i * length):
            start = int(second * RATE); end = min(len(out), start + len(sound))
            if end > start: out[start:end, 0] += sound[:end - start] * gain * np.sqrt(0.5 * (1 - pan)); out[start:end, 1] += sound[:end - start] * gain * np.sqrt(0.5 * (1 + pan))
    wet = [hall(out[:, side], 4.2, 2300, 0.5, 11 + side, False)[:len(out)] for side in range(2)]
    return np.stack(wet, 1)


def under_the_tree(rng):
    """The menu. A low choir and strings, slow, and one voice above them."""
    bars = [['d2', 'a2', 'f3', 'a3'], ['bb1', 'f2', 'd3', 'bb3'], ['g1', 'd2', 'bb2', 'g3'], ['a1', 'e2', 'c#3', 'a3'], ['d2', 'a2', 'f3', 'd4'], ['f1', 'c2', 'a2', 'f3'], ['g1', 'd2', 'bb2', 'd4'], ['a1', 'e2', 'a2', 'e3'], ['bb1', 'f2', 'd3', 'f3'], ['c2', 'g2', 'e3', 'g3'], ['a1', 'e2', 'c3', 'a3'], ['d2', 'a2', 'd3', 'f3'], ['g1', 'd2', 'bb2', 'g3'], ['a1', 'e2', 'c#3', 'e3'], ['d2', 'a2', 'd3', 'a3']]
    tune = [('a4', 0, 3.4), ('f4', 3.0, 3), ('d5', 6, 4.2), ('c5', 9.6, 1.6), ('bb4', 12, 4), ('g4', 15.4, 2.4), ('a4', 18, 5.6), None, ('d5', 24, 3), ('e5', 27, 1.8), ('f5', 28.6, 3.6), ('e5', 32, 2), ('c5', 34, 2.4), ('d5', 36, 4), ('bb4', 40, 2.4), ('a4', 42, 5.4), ('f4', 48, 3), ('g4', 51, 3), ('g4', 54, 3), ('e5', 57, 3), ('c5', 60, 5), ('d5', 66, 5.4), ('bb4', 72, 3), ('d5', 75, 3), ('c#5', 78, 5), ('d5', 84, 7)]

    def voices(i, chord, second):
        out = [(second, 0.55, 0, bowed(hz(chord[0]), 7.6, rng, 3, 1.1, 1.6, 700)), (second, 0.30, -0.3, bowed(hz(chord[1]), 7.4, rng, 3, 1.0, 1.5, 1100))]
        for k, note in enumerate(chord[1:]): out.append((second + 0.05 * k, 0.34 if i > 1 else 0.24, (-0.5, 0.1, 0.55)[k], sung(hz(note), 7.6, 'oo' if i < 4 else 'oh' if i < 8 else 'ah', rng, 3, 1.3, 1.7)))
        if i % 4 == 0: out.append((second, 0.9, 0, drum(46, 2.6, rng)))
        if i % 2 == 0: out.append((second, 0.16, 0.35, bell(hz(chord[0]) * 4, 6, rng)))
        if i >= 4:
            for k, note in enumerate((chord[1], chord[2], chord[3], chord[2])): out.append((second + 0.75 + k * 1.5, 0.20, -0.45, plucked(hz(note) * 2, 3, rng)))
        return out
    out = piece(bars, 6.0, 10.0, rng, voices); line = np.zeros(len(out))
    for note in filter(None, tune): at(line, bowed(hz(note[0]), note[2] + 0.5, rng, 2, 0.30, 0.6, 2300, 0.006), note[1] + 6, 0.30)
    wet = hall(line, 3.6, 3000, 0.5, 31)[:len(out)]; out += wet[:len(out)] * 0.9
    return out


def mist(rng, root, bars, notes):
    """Out in the world. Hardly there: a low string, a few plucked notes, somebody singing far away."""
    def voices(i, chord, second):
        out = [(second, 0.42, 0, bowed(hz(chord[0]), 10.5, rng, 3, 2.6, 3.4, 620)), (second + 0.6, 0.20, 0.3, bowed(hz(chord[1]), 9.6, rng, 3, 2.6, 3.0, 900))]
        if i % 2 == 1:
            for k, note in enumerate(chord[1:]): out.append((second + 0.3 * k, 0.17, (-0.6, 0, 0.6)[k % 3], sung(hz(note) * 2, 8.6, 'oo', rng, 3, 2.4, 3.2)))
        when = 0.8
        while when < 7.6:
            out.append((second + when, rng.uniform(0.16, 0.34), rng.uniform(-0.7, 0.7), plucked(hz(rng.choice(notes)), 4.2, rng))); when += rng.choice((0.8, 1.6, 1.6, 2.4))
        if i % 3 == 2: out.append((second + 3, 0.10, -0.5, bell(hz(root) * 2, 7, rng)))
        return out
    return piece(bars, 8.0, 6.0, rng, voices)


# ---------------------------------------------------------------- everything by its name

def effects():
    """Name, how loud its loudest point is, and what makes it."""
    gold = ('d5', 'f5', 'a5', 'd6', 'e6', 'a6')
    chord = lambda rng, notes, seconds, vowel, rise: sum(sung(hz(n), seconds, vowel, rng, 3, rise, seconds * 0.55) for n in notes)
    yield 'click', 0.50, lambda r: hall(together(0.30, (0, 0.8, thud(0.12, 150, r, 0.25)), (0.004, 0.22, ring(time(0.25), [(1170, 1, 0.16), (1760, 0.6, 0.12), (2637, 0.4, 0.08)], r))), 0.5, 2200, 0.25, 3)
    yield 'toast_in', 0.35, lambda r: hall(together(0.9, (0, 0.5, whoosh(0.7, 900, r, 0.5)), (0.25, 0.25, sparkle(0.6, r, 4, gold, 0.2))), 1.2, 3000, 0.35, 4)
    yield 'toast_out', 0.25, lambda r: hall(whoosh(0.6, 620, r, 0.4), 0.9, 2400, 0.3, 5)
    yield 'triumph', 0.80, lambda r: hall(together(4.2, (0, 0.9, drum(48, 2.4, r)), (0, 0.5, chord(r, ('d3', 'a3', 'd4', 'f#4', 'a4'), 4.0, 'ah', 0.5)), (0, 0.35, bell(hz('d4'), 4, r)), (0.15, 0.22, sparkle(1.8, r, 16, ('d5', 'f#5', 'a5', 'd6'), 1.1))), 3.2, 3000, 0.45, 6)
    yield 'grace', 0.70, lambda r: hall(together(3.0, (0, 0.42, chord(r, ('d4', 'a4', 'd5'), 2.8, 'ah', 0.35)), (0, 0.30, sparkle(1.7, r, 18, gold, 1.0)), (0.02, 0.35, bell(hz('d5'), 2.6, r)), (0, 0.4, whoosh(1.0, 1500, r, 0.35))), 2.4, 3600, 0.42, 7)
    for i in range(3): yield f'rune{i + 1}', 0.30, lambda r, i=i: hall(sparkle(0.45, r, 3, (gold[i], gold[i + 2]), 0.09), 0.7, 4200, 0.3, 8 + i, False)
    for i in range(3): yield f'hurt{i + 1}', 0.72, lambda r, i=i: hall(together(0.5, (0, 1.0, thud(0.4, 82 - 7 * i, r, 0.8)), (0.008, 0.20, steel(0.4, 420 + 70 * i, r, 0.8))), 0.6, 1800, 0.2, 11 + i, False)
    yield 'death', 0.85, lambda r: hall(together(6.0, (0, 1.1, drum(38, 3.5, r)), (0, 0.55, bell(hz('d2'), 6, r)), (0.1, 0.55, chord(r, ('d2', 'a2', 'eb3', 'g3'), 5.6, 'oh', 1.1)), (0, 0.35, bowed(hz('d2'), 5.6, r, 4, 0.8, 3.5, 600))), 4.0, 1800, 0.5, 15, False)
    for i in range(4): yield f'slash{i + 1}', 0.62, lambda r, i=i: hall(together(0.6, (0, 0.8, whoosh(0.26, 1300 + 180 * i, r, 0.4)), (0.07, 0.75, thud(0.3, 105 + 8 * i, r, 0.95)), (0.075, 0.20, steel(0.45, 760 + 90 * i, r, 0.85))), 0.6, 2600, 0.2, 20 + i, False)
    for i in range(3): yield f'sweep{i + 1}', 0.52, lambda r, i=i: hall(together(0.7, (0, 1.0, whoosh(0.46, 1000 + 150 * i, r, 0.42)), (0.10, 0.16, steel(0.5, 980 + 120 * i, r, 0.9))), 0.7, 3000, 0.25, 25 + i, False)
    for i in range(3): yield f'critical{i + 1}', 0.78, lambda r, i=i: hall(together(0.9, (0, 0.7, whoosh(0.22, 1700, r, 0.4)), (0.06, 1.1, thud(0.4, 74 + 6 * i, r, 1.0)), (0.06, 0.42, steel(0.8, 610 + 60 * i, r, 0.95)), (0.08, 0.7, drum(58, 0.7, r))), 1.0, 2600, 0.3, 30 + i, False)
    for i in range(3): yield f'miss{i + 1}', 0.34, lambda r, i=i: whoosh(0.32, 1150 + 200 * i, r, 0.42)
    for i in range(4): yield f'shield{i + 1}', 0.74, lambda r, i=i: hall(together(0.9, (0, 0.9, thud(0.25, 130, r, 0.6)), (0, 0.75, steel(0.8, 330 + 45 * i, r, 0.92))), 0.9, 3200, 0.28, 35 + i, False)
    yield 'shatter', 0.80, lambda r: hall(together(1.4, (0, 0.8, steel(1.1, 260, r, 0.95)), (0, 0.9, thud(0.3, 95, r, 1.0)), (0.03, 0.5, rubble(1.0, r, 22, 0.6))), 1.1, 3000, 0.3, 40, False)
    yield 'rebirth', 0.85, lambda r: hall(together(3.6, (0, 0.8, drum(44, 2.5, r)), (0, 0.55, chord(r, ('d3', 'a3', 'd4', 'a4', 'd5'), 3.4, 'ah', 0.25)), (0, 0.5, whoosh(1.4, 1400, r, 0.3)), (0.1, 0.32, sparkle(2.0, r, 26, gold, 1.3))), 3.0, 3400, 0.45, 41, False)
    for i in range(4): yield f'stone_break{i + 1}', 0.70, lambda r, i=i: together(0.6, (0, 0.8, thud(0.2, 150 - 10 * i, r, 0.9)), (0, 1.0, rubble(0.5, r, 16, 1.15)))
    for i in range(4): yield f'stone_hit{i + 1}', 0.42, lambda r, i=i: together(0.22, (0, 0.5, thud(0.12, 190 + 12 * i, r, 0.7)), (0, 0.8, rubble(0.14, r, 5, 0.9)))
    for i in range(4): yield f'cave{i + 1}', 0.55, lambda r, i=i: hall(together(9.0, (0, 0.5, bowed(hz(('d1', 'c2', 'f1', 'bb1')[i]), 8.5, r, 5, 3.0, 4.0, 420)), (1.2, 0.30, sung(hz(('eb3', 'd3', 'g3', 'e3')[i]), 6.0, 'oo', r, 5, 2.4, 3.0)), (2.4 + i * 0.5, 0.22, bell(hz(('d3', 'c3', 'f3', 'bb2')[i]), 5, r)), (0, 0.4, shaped(noise(8.5, r), band(260 + 60 * i, 110)) * swell(int(8.5 * RATE), 3, 4)), (4.5, 0.10, rubble(1.2, r, 9, 1.2))), 4.5, 1500, 0.6, 45 + i)
    for i in range(2): yield f'bell{i + 1}', 0.85, lambda r, i=i: hall(bell(hz('d3') * (1 - 0.012 * i), 5.5, r), 3.0, 2600, 0.35, 50 + i, False)
    yield 'music_menu', 0.60, under_the_tree
    yield 'music_plain', 0.42, lambda r: mist(r, 'd3', [['d2', 'a2', 'd3'], ['bb1', 'f2', 'd3'], ['f1', 'c3', 'a3'], ['c2', 'g2', 'e3'], ['d2', 'a2', 'f3'], ['g1', 'd3', 'bb3'], ['a1', 'e3', 'a3'], ['d2', 'a2', 'd3'], ['bb1', 'f3', 'bb3'], ['d2', 'a2', 'd3']], ('d4', 'f4', 'g4', 'a4', 'c5', 'd5', 'f5'))
    yield 'music_ruin', 0.42, lambda r: mist(r, 'a2', [['a1', 'e2', 'c3'], ['f1', 'c2', 'a2'], ['d2', 'a2', 'f3'], ['e2', 'b2', 'e3'], ['a1', 'e2', 'a2'], ['c2', 'g2', 'e3'], ['bb1', 'f2', 'd3'], ['e2', 'b2', 'e3'], ['a1', 'e2', 'c3'], ['a1', 'e2', 'a2']], ('a3', 'c4', 'd4', 'e4', 'g4', 'a4', 'c5'))


def written(sound, loud, path, music):
    sound = sound - sound.mean(0); edge = min(len(sound), int(0.02 * RATE)); fade = np.linspace(1, 0, edge); sound = sound.copy(); sound[-edge:] = (sound[-edge:].T * fade).T
    peak = np.abs(sound).max(); sound = np.tanh(sound / peak * 1.25) / np.tanh(1.25) * loud
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix='.wav') as file:
        with wave.open(file.name, 'wb') as out: out.setnchannels(sound.ndim); out.setsampwidth(2); out.setframerate(RATE); out.writeframes((sound * 32767).astype('<i2').tobytes())
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-i', file.name, '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', *(('-ar', '32000', '-q:a', '1') if music else ('-q:a', '2')), '-c:a', 'libvorbis', path], check=True)
    print(f'{os.path.basename(path)[:-4]:14} {len(sound) / RATE:6.1f} s  {os.path.getsize(path) / 1024:7.0f} KiB', flush=True)


def main(root, only):
    for i, (name, loud, make) in enumerate(effects()):
        if only and not any(name.startswith(o) for o in only): continue
        written(make(np.random.default_rng(900 + i)), loud, f'{root}/assets/agalarhack/sounds/elden/{name}.ogg', name.startswith('music'))


if __name__ == '__main__': main(sys.argv[1], sys.argv[2:])
