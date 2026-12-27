"""The sounds of the ELDEN RING theme: metal, stone, bells, a choir and strings. See tools/sound/synth.py.

Nothing is recorded and nothing comes from the game ELDEN RING or from Minecraft. Needs numpy, and ffmpeg for Ogg Vorbis.
    python3 sounds.py ../../src/main/resources [name ...]
"""
import os, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'sound'))
from synth import *  # noqa: E402,F403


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


if __name__ == '__main__': make('elden', 900, effects(), sys.argv[1], sys.argv[2:])
