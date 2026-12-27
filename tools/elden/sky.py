"""The sun and the moon of the ELDEN RING theme, light on black: the game adds both to its sky."""
import os, sys
import numpy as np
from PIL import Image

SIZE = 128
PHASES = {'full_moon': 0.0, 'waning_gibbous': 0.125, 'third_quarter': 0.25, 'waning_crescent': 0.375, 'new_moon': 0.5, 'waxing_crescent': 0.625, 'first_quarter': 0.75, 'waxing_gibbous': 0.875}


def soft(x, a, b): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)


def spots(x, y, rng):
    """Seas and craters, as how dark it is."""
    dark = np.zeros_like(x)
    for _ in range(46):
        a, r = rng.uniform(0, 2 * np.pi), np.sqrt(rng.random()) * 0.95; size = rng.uniform(0.03, 0.30) * (1 if rng.random() < 0.35 else 0.4); d = np.hypot(x - np.cos(a) * r, y - np.sin(a) * r) / size
        dark += (0.16 if size > 0.10 else 0.10) * (1 - soft(d, 0.55, 1.05)) - 0.07 * np.exp(-((d - 1.0) / 0.16) ** 2)
    return dark


def main(root):
    out = f'{root}/skins/elden/assets/minecraft/textures/environment/celestial'; os.makedirs(out + '/moon', exist_ok=True)
    y, x = (np.mgrid[0:SIZE, 0:SIZE] + 0.5) / SIZE * 2 - 1; far = np.hypot(x, y); none = 1 - soft(far, 0.70, 0.98)  # nothing may show where the picture ends
    save = lambda light, name: Image.fromarray((np.clip(light, 0, 1) * 255).round().astype(np.uint8)).save(f'{out}/{name}.png', optimize=True)
    disc = 1 - soft(far, 0.200, 0.225); halo = np.exp(-np.maximum(0, far - 0.2) * 7.5) * none; ring = np.exp(-((far - 0.40) / 0.020) ** 2) * 0.10
    save(disc[..., None] * np.array((1.0, 0.95, 0.80)) + ((halo * 0.62 + ring) * (1 - disc))[..., None] * np.array((1.0, 0.76, 0.38)), 'sun')
    # A larger moon than the game's, and a paler one.
    r = 0.47; mx, my = x / r, y / r; inside = 1 - soft(far, r - 0.012, r + 0.012); dark = spots(mx, my, np.random.default_rng(4)); height = np.sqrt(np.clip(1 - mx ** 2 - my ** 2, 0, 1))
    for name, phase in PHASES.items():
        turn = phase * 2 * np.pi; lit = soft(np.sin(turn) * -mx * 1.0 + np.cos(turn) * height, -0.04, 0.16); full = 0.5 + 0.5 * np.cos(turn)
        face = np.clip(0.86 - dark, 0.2, 1) * (0.72 + 0.28 * height); light = inside * face * (0.05 + 0.95 * lit)
        glow = np.exp(-np.maximum(0, far - r) * 9) * none * (1 - inside) * 0.22 * full
        save(light[..., None] * np.array((0.86, 0.90, 0.98)) + glow[..., None] * np.array((0.62, 0.74, 0.95)), 'moon/' + name)


if __name__ == '__main__': main(sys.argv[1])
