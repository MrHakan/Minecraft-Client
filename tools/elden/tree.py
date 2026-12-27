"""The tree of light that stands on the horizon of the ELDEN RING theme.

Light on black: the game adds it to its sky. Grown from the foot up, every branch thinner than the one it comes from, with
leaves as points of light around the ends. Nothing in it comes from the game ELDEN RING.
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

SIZE, FINE = 768, 3
GOLD, WHITE, EMBER = np.array((1.0, 0.74, 0.30)), np.array((1.0, 0.95, 0.74)), np.array((0.95, 0.50, 0.14))


def grow(rng):
    """Every limb as (x0, y0, x1, y1, width, depth), with the foot at (0, 0) and the top near (0, 1)."""
    limbs, ends = [], []

    def limb(x, y, angle, length, width, depth):
        steps = 7
        for _ in range(steps):
            angle += rng.normal(0, 0.07) - 0.035 * np.sin(angle) * (1 if depth < 2 else -1.4)
            nx, ny = x + np.sin(angle) * length / steps, y + np.cos(angle) * length / steps
            limbs.append((x, y, nx, ny, width, depth)); x, y = nx, ny; width *= 0.93
            if depth >= 2 and rng.random() < 0.45: ends.append((x, y))
        if depth == 6 or width < 0.0011: ends.append((x, y)); return
        for turn in ((-0.42, 0.42) if rng.random() < 0.45 else (-0.62, 0.03, 0.60)):
            limb(x, y, angle + turn * rng.uniform(0.7, 1.25), length * rng.uniform(0.62, 0.80), width * rng.uniform(0.55, 0.72), depth + 1)

    for sway in (-0.010, 0.004, 0.014): limb(sway * 1.5, 0, sway * 4, 0.42, 0.034, 0)
    for turn in (-1.05, -0.62, 0.66, 1.08): limb(0, 0.40 + 0.02 * abs(turn), turn, 0.20, 0.013, 1)
    for turn in np.linspace(-1.52, 1.52, 9):  # the roots, along the ground
        x, y, angle, width = 0.02 * turn, 0.035, turn, 0.012
        for _ in range(9): nx, ny = x + np.sin(angle) * 0.021, max(-0.02, y + np.cos(angle) * 0.008 - 0.006); limbs.append((x, y, nx, ny, width, 1)); x, y = nx, ny; width *= 0.80
    return limbs, ends


def main(root):
    rng = np.random.default_rng(12); limbs, ends = grow(rng); big = SIZE * FINE
    xs = [l[2] for l in limbs]; ys = [l[3] for l in limbs]; scale = 0.86 * big / max(max(xs) - min(xs), max(ys)); print(len(limbs), 'limbs', len(ends), 'ends', round(max(ys), 2), round(max(xs) - min(xs), 2))
    at = lambda x, y: (big / 2 + x * scale, big * 0.955 - y * scale)
    wood, veins, leaves = (Image.new('L', (big, big), 0) for _ in range(3)); d, v, l = ImageDraw.Draw(wood), ImageDraw.Draw(veins), ImageDraw.Draw(leaves)
    for x0, y0, x1, y1, width, depth in sorted(limbs, key=lambda limb: limb[4]):
        w = max(1, width * scale); a, b = at(x0, y0), at(x1, y1); d.line([a, b], fill=int(np.clip(150 + depth * 16, 0, 255)), width=int(round(w))); d.ellipse([b[0] - w / 2, b[1] - w / 2, b[0] + w / 2, b[1] + w / 2], fill=int(np.clip(150 + depth * 16, 0, 255)))
        for _ in range(1 + int(w / 9)): o = rng.uniform(-0.4, 0.4) * w; v.line([(a[0] + o, a[1]), (b[0] + o, b[1])], fill=200, width=max(1, int(w * 0.07)))
    for x, y in ends:
        for _ in range(46):
            r, t = abs(rng.normal(0, 0.030)), rng.uniform(0, 2 * np.pi); px, py = at(x + np.cos(t) * r * 1.35, y + np.sin(t) * r * 0.75 + 0.006); s = rng.uniform(0.5, 2.0) * FINE * 0.62; l.ellipse([px - s, py - s * 0.8, px + s, py + s * 0.8], fill=int(rng.integers(70, 256)))
    small = lambda im: np.asarray(im.resize((SIZE, SIZE), Image.LANCZOS), float) / 255
    blurred = lambda im, r: np.asarray(im.resize((SIZE, SIZE), Image.LANCZOS).filter(ImageFilter.GaussianBlur(r)), float) / 255
    out = small(wood)[..., None] * EMBER * 0.42 + small(veins)[..., None] * GOLD * 0.55 + small(leaves)[..., None] * (GOLD * 0.62 + WHITE * 0.38) * 0.95
    out += blurred(leaves, 5)[..., None] * GOLD * 0.75 + blurred(leaves, 22)[..., None] * GOLD * 0.95 + blurred(wood, 7)[..., None] * EMBER * 0.45 + blurred(wood, 30)[..., None] * GOLD * 0.35
    yy, xx = np.mgrid[0:SIZE, 0:SIZE] / SIZE; edge = np.clip(np.minimum(np.minimum(xx, 1 - xx), yy) / 0.10, 0, 1); edge = edge * edge * (3 - 2 * edge)  # nothing may show where the picture ends
    foot = np.clip((1 - yy) / 0.05, 0, 1)
    out = 1 - np.exp(-out * 1.25); out *= (edge * foot)[..., None]
    path = f'{root}/assets/agalarhack/textures/effect/elden_tree.png'; os.makedirs(os.path.dirname(path), exist_ok=True); Image.fromarray((np.clip(out, 0, 1) * 255).round().astype(np.uint8)).save(path, optimize=True); print(path, os.path.getsize(path) // 1024, 'KiB')


if __name__ == '__main__': main(sys.argv[1])
