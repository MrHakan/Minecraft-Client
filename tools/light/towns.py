"""What stands on the horizon of the FALLOUT and the CYBERPUNK 2077 theme, all the way round. Made up for them; no building in it is to be found in either game.

    python3 towns.py ../../src/main/resources

Both pictures are data for a shader rather than pictures: see the comments in shaders/post/fallout_scene.fsh and cyberpunk_scene.fsh.
"""
import os, sys
import numpy as np
from PIL import Image

W = 4096


class Strip:
    """A strip whose two ends meet: whatever goes over one of them comes in at the other."""
    def __init__(self, h): self.h = h; self.px = np.zeros((h, W, 4), float)

    def box(self, x, y0, x1, y1, rgba):
        """Upwards from the ground, in points; y0 below y1."""
        a, b = int(round(x)), int(round(x1)); rows = slice(max(0, self.h - int(round(y1))), max(0, self.h - int(round(y0))))
        for i in range(a, b): self.px[rows, i % W] = rgba

    def dot(self, x, y, rgba, only=None):
        r, c = self.h - 1 - int(round(y)), int(round(x)) % W
        if 0 <= r < self.h and (only is None or only(self.px[r, c])): self.px[r, c] = rgba

    def line(self, x0, y0, x1, y1, rgba):
        n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
        for t in np.linspace(0, 1, n + 1): self.dot(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, rgba)

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True); Image.fromarray((np.clip(self.px, 0, 1) * 255).round().astype(np.uint8), 'RGBA').save(path, optimize=True); print(path, os.path.getsize(path) // 1024, 'KiB')


def ruins():
    rng = np.random.default_rng(77); s = Strip(256); NONE = (0, 0, 0, 0)
    for near, count, low, high, wide in ((0.10, 110, 34, 96, (22, 60)), (0.42, 62, 30, 130, (28, 78)), (0.85, 26, 22, 118, (36, 96))):
        wall = (near, 0, 0, 1)
        # In groups, with open country in between: it was a town, and not a wall round the world.
        middles = rng.uniform(0, W, 7)
        for _ in range(count):
            x = rng.choice(middles) + rng.normal(0, 210); w, tall = rng.uniform(*wide), rng.uniform(low, high) * (1.35 if rng.random() < 0.15 else 1); steps = max(3, int(w / 7)); drop = rng.uniform(0, 0.55); side = rng.choice((-1, 1))
            tops = [tall * (1 - drop * max(0, (i / steps if side > 0 else 1 - i / steps) - rng.uniform(0.15, 0.5)) * 1.6 - rng.uniform(0, 0.10)) for i in range(steps)]
            for i, top in enumerate(tops): s.box(x + w * i / steps, 0, x + w * (i + 1) / steps, max(8, top), wall)
            # Windows without glass, and floors that have come down.
            for wy in np.arange(12, tall - 6, 11):
                for wx in np.arange(x + 5, x + w - 6, 9):
                    if rng.random() < 0.52: s.box(wx, wy, wx + 4, wy + 5, NONE if near < 0.5 or rng.random() < 0.6 else (near * 0.6, 0, 0, 1))
            for _ in range(rng.integers(0, 4)): a = x + rng.uniform(0, w); t = max(8, tops[min(steps - 1, int((a - x) / w * steps))]); s.line(a, t, a + rng.uniform(-3, 3), t + rng.uniform(5, 18), wall)
        s.box(0, 0, W, 6 + 5 * near, wall)
    for x, tall in ((620, 205), (2710, 178)):  # masts, held by wires, with a lamp on top
        wall = (0.6, 0, 0, 1)
        for y in np.arange(0, tall, 1): d = 11 * (1 - y / tall) + 1.5; s.dot(x - d, y, wall); s.dot(x + d, y, wall)
        for y in np.arange(0, tall - 12, 12): d, e = 11 * (1 - y / tall) + 1.5, 11 * (1 - (y + 12) / tall) + 1.5; s.line(x - d, y, x + e, y + 12, wall); s.line(x + d, y, x - e, y + 12, wall)
        for a in (-1, 1): s.line(x, tall * 0.8, x + a * 74, 0, wall)
        s.box(x - 2, tall, x + 3, tall + 5, (0.6, 1, 0, 1))
    for x in (1480, 3320):  # tanks on legs
        wall = (0.9, 0, 0, 1)
        for a in (-20, -7, 7, 20): s.box(x + a - 1, 0, x + a + 1, 66, wall)
        for y in (20, 42): s.line(x - 20, y, x + 20, y + 16, wall); s.line(x + 20, y, x - 20, y + 16, wall)
        s.box(x - 27, 64, x + 27, 98, wall); [s.box(x - 27 + i * 3, 98 + i * 2, x + 27 - i * 3, 100 + i * 2, wall) for i in range(8)]
    poles = np.arange(150, 1250, 118)  # and a line that carries nothing any more
    for i, x in enumerate(poles):
        lean = rng.uniform(-7, 7); wall = (1, 0, 0, 1); s.line(x, 0, x + lean, 58, wall); s.line(x + 1, 0, x + lean + 1, 58, wall); s.box(x + lean - 11, 50, x + lean + 12, 52, wall)
        if i and rng.random() < 0.75:
            for t in np.linspace(0, 1, 140): s.dot(x - 118 + 118 * t, 51 - 60 * t * (1 - t), wall)
    return s


def city():
    rng = np.random.default_rng(2077); s = Strip(384); LIT = ((1.0, 0.74, 0.42), (1.0, 0.86, 0.62), (0.45, 0.88, 1.0), (1.0, 0.55, 0.32)); NEON = ((0.17, 0.94, 0.97), (1.0, 0.23, 0.30), (0.99, 0.88, 0.22), (0.95, 0.25, 0.78))
    wall_of = lambda near: (near, 0, 0, 0.5)
    for near, count, low, high, wide, share in ((0.12, 150, 60, 215, (20, 52), 0.20), (0.45, 92, 46, 250, (26, 66), 0.26), (0.90, 44, 30, 190, (40, 104), 0.30)):
        middles = rng.uniform(0, W, 5)
        for _ in range(count):
            x = (rng.choice(middles) + rng.normal(0, 330)) if rng.random() < 0.65 else rng.uniform(0, W); w, tall = rng.uniform(*wide), rng.uniform(low, high) * (1.3 if rng.random() < 0.12 else 1); wall = wall_of(near)
            s.box(x, 0, x + w, tall, wall)
            top = tall
            for _ in range(rng.integers(0, 3)):  # set back towards the top
                inset = w * rng.uniform(0.12, 0.26); up = rng.uniform(8, 34); s.box(x + inset, top, x + w - inset, top + up, wall); top += up
            kind, colour = rng.random(), LIT[rng.integers(0, 4)]; gap = 4 if near < 0.3 else 5 if near < 0.7 else 7; size = 1 if near < 0.3 else 2 if near < 0.7 else 3; dim = 0.55 + 0.45 * near
            for wy in np.arange(8, tall - 4, gap):
                row = rng.random() < 0.12  # a floor where everybody works late
                for wx in np.arange(x + 3, x + w - 3, gap):
                    if rng.random() < (0.85 if row else share): c = colour if rng.random() < 0.8 else LIT[rng.integers(0, 4)]; s.box(wx, wy, wx + size, wy + size, (*[v * dim * rng.uniform(0.45, 1) for v in c], 1))
            if kind < 0.30 and near > 0.3:  # an edge of light from top to bottom
                n = NEON[rng.integers(0, 4)]; e = x + (0 if rng.random() < 0.5 else w - 2); s.box(e, 4, e + 2, tall, (*n, 1))
            elif kind < 0.52 and near > 0.3:  # a sign, in letters nobody can read
                n = NEON[rng.integers(0, 4)]; sx, sw, sy = x + w * rng.uniform(0.1, 0.6), 9 + 6 * near, tall * rng.uniform(0.3, 0.6); sh = min(tall - sy - 4, rng.uniform(34, 80))
                s.box(sx, sy, sx + sw, sy + sh, wall)
                for t in np.arange(0, sw): s.dot(sx + t, sy, (*n, 1)); s.dot(sx + t, sy + sh, (*n, 1))
                for t in np.arange(0, sh): s.dot(sx, sy + t, (*n, 1)); s.dot(sx + sw, sy + t, (*n, 1))
                for ly in np.arange(sy + 4, sy + sh - 6, 9):
                    for gx in range(3):
                        for gy in range(3):
                            if rng.random() < 0.6: s.box(sx + 3 + gx * (sw - 6) / 3, ly + gy * 2, sx + 3 + (gx + 1) * (sw - 6) / 3, ly + gy * 2 + 2, (*n, 1))
            elif kind < 0.60: n = NEON[rng.integers(0, 4)]; [s.box(x, y, x + w, y + 2, (*n, 1)) for y in (tall - 5, tall - 12)]
            if rng.random() < 0.4: s.line(x + w / 2, top, x + w / 2, top + rng.uniform(8, 30), wall); s.dot(x + w / 2, top + 2, (1, 0.2, 0.2, 1))
        s.box(0, 0, W, 10 + 8 * near, wall_of(near))
    return s


# ---------------------------------------------------------------- what is in the sky

SIZE = 128
PHASES = {'full_moon': 0.0, 'waning_gibbous': 0.125, 'third_quarter': 0.25, 'waning_crescent': 0.375, 'new_moon': 0.5, 'waxing_crescent': 0.625, 'first_quarter': 0.75, 'waxing_gibbous': 0.875}


def soft(x, a, b): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)


def heaven(folder, sun, halo, moon, moon_size, inked):
    """Light on black: the game adds both to its sky."""
    os.makedirs(folder + '/moon', exist_ok=True); y, x = (np.mgrid[0:SIZE, 0:SIZE] + 0.5) / SIZE * 2 - 1; far = np.hypot(x, y); none = 1 - soft(far, 0.70, 0.98); rng = np.random.default_rng(4)
    save = lambda light, name: Image.fromarray((np.clip(light, 0, 1) * 255).round().astype(np.uint8)).save(f'{folder}/{name}.png', optimize=True)
    disc = 1 - soft(far, 0.215, 0.235); around = np.exp(-np.maximum(0, far - 0.2) * (6.0 if not inked else 40)) * none
    save(disc[..., None] * np.array(sun) + (around * (1 - disc))[..., None] * np.array(halo), 'sun')
    r = moon_size; mx, my = x / r, y / r; inside = 1 - soft(far, r - 0.012, r + 0.012); height = np.sqrt(np.clip(1 - mx ** 2 - my ** 2, 0, 1)); dark = np.zeros_like(x)
    for _ in range(40):
        a, q = rng.uniform(0, 2 * np.pi), np.sqrt(rng.random()) * 0.95; size = rng.uniform(0.04, 0.30) * (1 if rng.random() < 0.35 else 0.4); d = np.hypot(mx - np.cos(a) * q, my - np.sin(a) * q) / size; dark += (0.18 if inked else 0.13) * (1 - soft(d, 0.8 if inked else 0.55, 1.0)) - 0.06 * np.exp(-((d - 1.0) / 0.16) ** 2)
    for name, phase in PHASES.items():
        turn = phase * 2 * np.pi; lit = soft(np.sin(turn) * -mx + np.cos(turn) * height, *((0.0, 0.03) if inked else (-0.04, 0.16))); face = np.clip(0.9 - dark, 0.2, 1); face = np.floor(face * 4) / 4 + 0.1 if inked else face * (0.72 + 0.28 * height)
        save((inside * face * (0.05 + 0.95 * lit))[..., None] * np.array(moon) + (np.exp(-np.maximum(0, far - r) * 9) * none * (1 - inside) * 0.2 * (0.5 + 0.5 * np.cos(turn)) * (not inked))[..., None] * np.array(moon) * 0.8, 'moon/' + name)


def main(root):
    effects = f'{root}/assets/agalarhack/textures/effect'; ruins().save(effects + '/fallout_town.png'); city().save(effects + '/cyberpunk_town.png')
    sky = lambda theme: f'{root}/skins/{theme}/assets/minecraft/textures/environment/celestial'
    heaven(sky('fallout'), (0.95, 0.92, 0.70), (0.72, 0.70, 0.36), (0.72, 0.80, 0.56), 0.30, False)
    heaven(sky('cyberpunk'), (1.0, 0.80, 0.62), (1.0, 0.40, 0.34), (0.86, 0.80, 1.0), 0.38, False)
    heaven(sky('redacted'), (1.0, 0.97, 0.86), (0.30, 0.28, 0.26), (0.96, 0.95, 0.90), 0.34, True)


if __name__ == '__main__': main(sys.argv[1])
