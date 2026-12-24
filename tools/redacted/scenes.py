"""Draws the backdrops of the REDACTED style: small worlds of blocks, inked like a comic.

Everything here is made up on the spot from boxes. Rays are walked through a grid of blocks, every
block face gets one flat tone, and lines go wherever two faces meet.
"""
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

AIR = 0


class World:
    def __init__(self, x, y, z):
        self.size = np.array([x, y, z])
        self.blocks = np.zeros((x, y, z), np.uint8)

    def box(self, x0, y0, z0, x1, y1, z1, kind):
        x0, x1 = sorted((x0, x1)); y0, y1 = sorted((y0, y1)); z0, z1 = sorted((z0, z1))
        self.blocks[max(0, x0):x1 + 1, max(0, y0):y1 + 1, max(0, z0):z1 + 1] = kind
        return self


def cast(world, origin, forward, fov, width, height, reach=160):
    """For every pixel: the block hit, the face of it, how far away, and where on that face."""
    forward = np.array(forward, float); forward /= np.linalg.norm(forward)
    right = np.cross(forward, [0, 1, 0]); right /= np.linalg.norm(right)
    up = np.cross(right, forward)
    span = np.tan(np.radians(fov) / 2)
    ys, xs = np.mgrid[0:height, 0:width]
    u = (xs + 0.5 - width / 2) / (height / 2) * span
    v = -(ys + 0.5 - height / 2) / (height / 2) * span
    ray = forward + u[..., None] * right + v[..., None] * up
    ray /= np.linalg.norm(ray, axis=-1, keepdims=True)
    return march(world, np.broadcast_to(np.array(origin, float), ray.shape), ray.reshape(height, width, 3), reach)


def march(world, start, ray, reach):
    shape = ray.shape[:-1]
    start = start.reshape(-1, 3).copy(); ray = ray.reshape(-1, 3).copy()
    ray[np.abs(ray) < 1e-9] = 1e-9
    cell = np.floor(start).astype(int); step = np.sign(ray).astype(int)
    delta = np.abs(1 / ray)
    edge = np.where(step > 0, cell + 1 - start, start - cell) * delta
    n = len(ray)
    kind = np.zeros(n, np.uint8); face = np.full(n, -1, np.int8); far = np.full(n, np.inf)
    alive = np.arange(n)
    for _ in range(reach):
        if not len(alive): break
        axis = np.argmin(edge[alive], axis=1)
        t = edge[alive, axis]
        cell[alive, axis] += step[alive, axis]
        edge[alive, axis] += delta[alive, axis]
        c = cell[alive]
        inside = np.all((c >= 0) & (c < world.size), axis=1)
        leaving = np.any(((c < 0) & (step[alive] < 0)) | ((c >= world.size) & (step[alive] > 0)), axis=1)
        found = np.zeros(len(alive), np.uint8)
        found[inside] = world.blocks[c[inside, 0], c[inside, 1], c[inside, 2]]
        hit = found > 0
        who = alive[hit]
        kind[who] = found[hit]; far[who] = t[hit]
        face[who] = axis[hit] * 2 + (step[who, axis[hit]] < 0)
        alive = alive[~hit & ~leaving]
    where = start + ray * np.where(np.isfinite(far), far, 0)[:, None]
    return (kind.reshape(shape), face.reshape(shape), far.reshape(shape), where.reshape(*shape, 3), cell.reshape(*shape, 3))


def lit(world, where, face, kind, sun):
    """Whether the sun reaches what was hit."""
    normal = np.zeros(where.shape)
    for axis in range(3):
        normal[..., axis] = np.where(face == axis * 2 + 1, 1, np.where(face == axis * 2, -1, 0))
    sun = np.array(sun, float); sun /= np.linalg.norm(sun)
    ray = np.broadcast_to(sun, where.shape)
    blocked = march(world, where + normal * 0.01, ray, 90)[0] > 0
    towards = (normal * sun).sum(-1) > 0
    return ~blocked & towards & (kind > 0)


def hashed(cell, salt):
    c = cell.astype(np.int64)
    h = (c[..., 0] * 73856093) ^ (c[..., 1] * 19349663) ^ (c[..., 2] * 83492791) ^ salt * 2654435761
    h = (h ^ (h >> 13)) * 1274126177
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535


def ink(kind, face, far, where, cell, scale):
    """Lines where faces meet, thinner further off, and hatching across some of the faces."""
    lines = np.zeros(kind.shape, bool)
    def differs(a, dy, dx):
        b = np.roll(np.roll(a, dy, 0), dx, 1)
        return a != b
    rim = np.zeros(kind.shape, bool); inner = np.zeros(kind.shape, bool)
    depth = np.where(np.isfinite(far), far, 400)
    for dy, dx in ((1, 0), (0, 1)):
        near = np.roll(np.roll(depth, dy, 0), dx, 1)
        rim |= np.abs(near - depth) > 1.2 + 0.05 * np.minimum(near, depth)
        rim |= differs(face, dy, dx)
        inner |= differs(kind, dy, dx)
    thick = rim.copy()
    for r in range(1, max(2, int(round(scale * 2)))):
        thick |= (np.roll(rim, r, 0) | np.roll(rim, -r, 0) | np.roll(rim, r, 1) | np.roll(rim, -r, 1)) & (depth < 26 / r)
    # cracks between blocks, on some of them only
    part = where - np.floor(where)
    a = np.where(face // 2 == 0, part[..., 1], np.where(face // 2 == 1, part[..., 0], part[..., 0]))
    b = np.where(face // 2 == 0, part[..., 2], np.where(face // 2 == 1, part[..., 2], part[..., 1]))
    width = np.clip(0.0016 * depth / scale, 0.018, 0.09)
    seam = (np.minimum(a, 1 - a) < width) | (np.minimum(b, 1 - b) < width)
    chance = hashed(cell, 5)
    seam &= (chance < 0.42) & (depth < 60)
    hatch = (np.mod((a + b) * 7, 1) < 0.16) & (hashed(cell, 9) < 0.10) & (depth < 40)
    notch = (np.abs(a - 0.5) < 0.24) & (np.abs(b - 0.5) < 0.02 + width / 2) & (hashed(cell, 11) < 0.13) & (depth < 40)
    return thick | inner | ((seam | hatch | notch) & (kind > 0))


def halftone(tone, pitch, angle=45):
    """Black dots, the bigger the darker: ``tone`` is 0 for none and 1 for solid."""
    h, w = tone.shape
    ys, xs = np.mgrid[0:h, 0:w]
    r = np.radians(angle)
    u = (xs * np.cos(r) + ys * np.sin(r)) / pitch; v = (-xs * np.sin(r) + ys * np.cos(r)) / pitch
    d = np.hypot(u - np.round(u), v - np.round(v))
    return d < np.sqrt(np.clip(tone, 0, 1)) * 0.72


def splatter(size, seeds, rng, colour=255):
    """Ink flung at paper: blots with droplets around them, as a mask."""
    w, h = size
    mask = Image.new('L', (w, h), 0); draw = ImageDraw.Draw(mask)
    for x, y, r in seeds:
        points = []
        for i in range(26):
            a = i / 26 * 2 * np.pi; rr = r * (0.72 + 0.5 * rng.random())
            points.append((x + np.cos(a) * rr, y + np.sin(a) * rr))
        draw.polygon(points, fill=colour)
        for _ in range(int(60 + r * 2.2)):
            a = rng.random() * 2 * np.pi; far = r * (0.9 + rng.exponential(0.55)); s = max(0.5, rng.exponential(r * 0.022))
            cx, cy = x + np.cos(a) * far, y + np.sin(a) * far
            draw.ellipse((cx - s, cy - s, cx + s, cy + s), fill=colour)
    return np.array(mask) > 100


def drips(size, rng, count, longest, top=True):
    """What runs down from an edge that was painted too wet."""
    w, h = size
    mask = Image.new('L', (w, h), 0); draw = ImageDraw.Draw(mask)
    x = 0
    while x < w:
        step = rng.integers(8, 40); depth = int(3 + rng.exponential(h * 0.012))
        draw.rectangle((x, 0, x + step, depth), fill=255); x += step
    for _ in range(count):
        x = rng.integers(0, w); length = rng.exponential(longest); r = 1 + rng.random() * 3.2
        draw.rectangle((x - r, 0, x + r, length), fill=255); draw.ellipse((x - r * 1.5, length - r * 2, x + r * 1.5, length + r * 2), fill=255)
    out = np.array(mask) > 100
    return out if top else out[::-1]


def scratches(size, rng, count, area):
    """Tallies, crosses and scrawls, as somebody with a nail and a lot of time leaves them."""
    w, h = size; x0, y0, x1, y1 = area
    mask = Image.new('L', (w, h), 0); draw = ImageDraw.Draw(mask)
    for _ in range(count):
        x, y = rng.uniform(x0, x1), rng.uniform(y0, y1); s = rng.uniform(8, 22) * h / 720; what = rng.integers(0, 3); t = int(max(1, h / 420))
        if what == 0:
            for i in range(4): draw.line((x + i * s * 0.4, y + rng.uniform(-2, 2), x + i * s * 0.4 + rng.uniform(-3, 3), y + s), fill=255, width=t)
            draw.line((x - s * 0.3, y + s * 0.8, x + s * 1.6, y + s * 0.2), fill=255, width=t)
        elif what == 1:
            draw.line((x, y, x + s, y + s), fill=255, width=t); draw.line((x + s, y - 2, x, y + s), fill=255, width=t)
        else:
            px, py = x, y
            for _ in range(7):
                nx, ny = px + rng.uniform(2, s * 0.6), y + rng.uniform(-s * 0.6, s * 0.6); draw.line((px, py, nx, ny), fill=255, width=t); px, py = nx, ny
    return np.array(mask) > 100
