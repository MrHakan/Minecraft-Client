"""What the sounds of the themes are made of: voices, strings, bells, blades, stone and machines, worked out tone by tone with numpy.

Nothing is recorded. The scripts in tools/<theme>/sounds.py put these together; ffmpeg writes Ogg Vorbis.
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


# ---------------------------------------------------------------- machines, radios and a band

def synth(f, seconds, open_at, close_at, falls=0.25, voices=3, spread=0.006, rng=None, limit=7000):
    """Saws a little out of tune behind a filter that opens to one frequency and closes to another."""
    t = time(seconds); cut = close_at + (open_at - close_at) * np.exp(-t / falls); out = np.zeros(len(t)); rng = rng or np.random.default_rng(1)
    for v in range(voices):
        phase = 2 * np.pi * f * (1 + spread * (v - (voices - 1) / 2)) * t + rng.uniform(0, 6.28)
        for n in range(1, int(min(40, limit / f)) + 1): out += np.sin(n * phase) / n / (1 + (n * f / cut) ** 4)
    return out / voices


def pulse(f, seconds, share=0.5, limit=9000):
    """What a cheap speaker makes: a square wave, or a narrower one."""
    t = time(seconds); out = np.zeros(len(t))
    for n in range(1, int(min(40, limit / np.max(f))) + 1): out += np.sin(np.pi * n * share) / n * np.cos(2 * np.pi * n * (f * t if np.isscalar(f) else np.cumsum(f) / RATE))
    return out


def gate(sound, attack=0.002, release=0.02):
    n, a, r = len(sound), int(attack * RATE), int(release * RATE); env = np.ones(n); env[:a] = np.linspace(0, 1, a); env[-r:] *= np.linspace(1, 0, r); return sound * env


def crushed(sound, steps=10, hold=5):
    """Too few steps and too few points, as a broken stream sounds."""
    top = np.abs(sound).max() + 1e-9; return np.round(np.repeat(sound[::hold], hold)[:len(sound)] / top * steps) / steps * top


def tape(sound, start, end):
    """Played ever faster or slower: from one speed to another."""
    n = len(sound); speed = np.linspace(start, end, int(2 * n / (start + end))); where = np.cumsum(speed); return np.interp(where, np.arange(n), sound, right=0)


def radio(sound, rng, hiss=0.02, crackle=9):
    """An old set: no lows, no highs, a little too loud, and dust on the record."""
    top = np.abs(sound).max() + 1e-9; out = np.tanh(shaped(sound / top, lambda f: high(260, 1)(f) * low(3300, 2)(f)) * 2.2) * 0.6; n = len(out)
    out += shaped(rng.standard_normal(n), band(2300, 1500)) * hiss
    for _ in range(int(crackle * n / RATE)): i = rng.integers(0, max(1, n - 60)); out[i:i + 40] += rng.uniform(-1, 1) * rng.uniform(0.03, 0.22) * np.exp(-np.arange(40) / rng.uniform(2, 9))
    return out * top


def ticks(seconds, rng, often):
    """A counter that hears something. @param often ticks a second, as a number or for every point in time"""
    n = int(seconds * RATE); out = np.zeros(n); hits = np.nonzero(rng.random(n) < np.broadcast_to(np.asarray(often, float), (n,)) / RATE)[0]; t = np.arange(260) / RATE; one = np.sin(2 * np.pi * 2900 * t) * np.exp(-t * 900) + np.sin(2 * np.pi * 980 * t) * np.exp(-t * 420) * 0.6
    for i in hits: out[i:i + 260] += one[:n - i] * rng.uniform(0.5, 1)
    return out


def kick(rng, f=46, seconds=0.42): t = time(seconds); return np.sin(2 * np.pi * np.cumsum(f * (1 + 3.4 * np.exp(-t * 42))) / RATE) * np.exp(-t * 9) + shaped(noise(seconds, rng), high(1800, 1)) * np.exp(-t * 320) * 0.25
def snare(rng, seconds=0.32, f=185, noisy=1.0): t = time(seconds); return (np.sin(2 * np.pi * f * t) * np.exp(-t * 26) + np.sin(2 * np.pi * f * 1.6 * t) * np.exp(-t * 34) * 0.5) * 0.7 + shaped(noise(seconds, rng), lambda q: high(900, 1)(q) * low(8000, 1)(q)) * np.exp(-t * 17) * noisy
def hat(rng, seconds=0.09): t = time(seconds); return shaped(noise(seconds, rng), high(6500, 2)) * np.exp(-t * 62)
def brush(rng, seconds=0.26): t = time(seconds); return shaped(noise(seconds, rng), band(3400, 2100)) * np.sin(np.pi * np.clip(t / seconds, 0, 1)) ** 1.5


def reed(f, seconds, rng, rise=0.05, fall=0.12):
    """A clarinet, more or less: the odd tones, and somebody breathing."""
    t = time(seconds); phase = 2 * np.pi * np.cumsum(f * (1 + 0.0038 * np.sin(2 * np.pi * 5.2 * t) * np.clip((t - 0.2) / 0.4, 0, 1))) / RATE; out = np.zeros(len(t))
    for n, g in ((1, 1.0), (2, 0.06), (3, 0.52), (4, 0.05), (5, 0.26), (7, 0.15), (9, 0.07)): out += g * np.sin(n * phase) / (1 + (n * f / 2600) ** 2)
    return (out + shaped(noise(seconds, rng), band(f * 3, 500)) * 0.03) * swell(len(t), rise, fall)


def vibes(f, seconds, rng):
    t = time(seconds); return ring(t, [(f, 1.0, seconds), (f * 4.0, 0.22, seconds * 0.28), (f * 10.1, 0.05, seconds * 0.08)], rng) * (1 + 0.30 * np.sin(2 * np.pi * 5.1 * t)) * np.clip(t / 0.002, 0, 1)


class Mix:
    """Two channels to put things into, and a room behind them."""
    def __init__(self, seconds): self.dry = np.zeros((int(seconds * RATE), 2)); self.wet = np.zeros_like(self.dry)

    def put(self, second, sound, gain=1.0, pan=0.0, room=0.0):
        start = max(0, int(second * RATE)); end = min(len(self.dry), start + len(sound))
        if end <= start: return self
        for side, share in ((0, np.sqrt(0.5 * (1 - pan))), (1, np.sqrt(0.5 * (1 + pan)))): self.dry[start:end, side] += sound[:end - start] * gain * share; self.wet[start:end, side] += sound[:end - start] * gain * share * room
        return self

    def done(self, seconds=2.6, dark=2600, seed=61):
        out = self.dry.copy()
        for side in range(2): out[:, side] += hall(self.wet[:, side], seconds, dark, 1.0, seed + side, False)[:len(out)] * 0.9
        return out


def written(sound, loud, path, music):
    sound = sound - sound.mean(0); edge = min(len(sound), int(0.02 * RATE)); fade = np.linspace(1, 0, edge); sound = sound.copy(); sound[-edge:] = (sound[-edge:].T * fade).T
    peak = np.abs(sound).max(); sound = np.tanh(sound / peak * 1.25) / np.tanh(1.25) * loud
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix='.wav') as file:
        with wave.open(file.name, 'wb') as out: out.setnchannels(sound.ndim); out.setsampwidth(2); out.setframerate(RATE); out.writeframes((sound * 32767).astype('<i2').tobytes())
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-i', file.name, '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', *(('-ar', '32000', '-q:a', '1') if music else ('-q:a', '2')), '-c:a', 'libvorbis', path], check=True)
    print(f'{os.path.basename(path)[:-4]:14} {len(sound) / RATE:6.1f} s  {os.path.getsize(path) / 1024:7.0f} KiB', flush=True)


def make(folder, first, sounds, root, only):
    """Writes all sounds of a theme, or those whose names begin with one of only. Every one has a seed of its own, so that one can be made anew alone."""
    for i, (name, loud, sound) in enumerate(sounds):
        if only and not any(name.startswith(o) for o in only): continue
        written(sound(np.random.default_rng(first + i)), loud, f'{root}/assets/agalarhack/sounds/{folder}/{name}.ogg', name.startswith('music'))
