"""The pictures behind the menus of the terminal in the shelter: what is left of a town of blocks above, under a sky
that never quite clears, and the passage below, where one lamp is still on.
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'redacted'))
from scenes import World, cast, hashed, march  # noqa: E402

W, H, FINE = 1280, 720, 2
SOIL, ROAD, PAINT, WALL, BRICK, STEEL, RUST, BARK, SLAB, LAMP, FIGURE, DARK, CRATE, GRATE, SCREEN = range(1, 16)
COLOURS = {SOIL: (104, 98, 60), ROAD: (62, 64, 54), PAINT: (140, 134, 88), WALL: (118, 120, 98), BRICK: (112, 84, 58), STEEL: (92, 104, 90), RUST: (120, 78, 46), BARK: (52, 46, 34), SLAB: (128, 130, 112),
           FIGURE: (18, 20, 14), DARK: (24, 26, 20), CRATE: (110, 96, 58), GRATE: (64, 72, 62)}
PHOSPHOR, AMBER = np.array((0.42, 1.0, 0.40)), np.array((1.0, 0.66, 0.22))


def waves(shape, scale, rng, octaves=4):
    h, w = shape; out = np.zeros(shape); size = 1.0
    for i in range(octaves):
        n = rng.random((max(2, int(h / scale * 2 ** i)) + 2, max(2, int(w / scale * 2 ** i)) + 2)); out += size * np.array(Image.fromarray((n * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255; size *= 0.5
    return out / (2 - 0.5 ** (octaves - 1))


def town():
    rng = np.random.default_rng(48); world = World(190, 120, 230); rough = waves((190, 230), 40, rng); fine = waves((190, 230), 9, rng, 2)
    street = lambda b: int(96 + 5 * np.sin(b / 40))
    for a in range(190):
        for b in range(230):
            off = abs(a - street(b)); flat = min(1.0, max(0, off - 7) / 34); height = int(6 + flat * (13 * rough[a, b] + 3 * fine[a, b]) + max(0, b - 150) * 0.10 * flat)
            world.box(a, 0, b, a, height, b, SOIL)
            if off <= 5 and fine[a, b] < 0.66: world.box(a, height, b, a, height, b, PAINT if a == street(b) and b % 9 < 4 else ROAD)
    ground = lambda a, b: int(np.nonzero(world.blocks[a, :, b])[0].max())
    def ruin(a, b, w, d, tall, kind, gone=0.5):
        """A house that has lost its roof, its windows, and whatever stood highest."""
        g = min(ground(a, b), ground(a + w, b + d)) - 1; top = waves((w + d + 2, 8), 7, rng, 2)[:, 0]
        for i in range(w + 1):
            for j in range(d + 1):
                if 0 < i < w and 0 < j < d: continue
                high = int(tall * (1 - gone * np.clip((top[(i + j) % (w + d + 2)] - 0.35) * 2.2, 0, 1))); run = i if j in (0, d) else j
                for y in range(high + 1):
                    if y % 5 in (2, 3) and run % 4 in (1, 2) and 0 < run < (w if j in (0, d) else d): continue
                    world.box(a + i, g + y, b + j, a + i, g + y, b + j, kind if rng.random() > 0.03 else DARK)
        for y in range(5, tall - 4, 5): world.box(a + 1, g + y, b + 1, a + int(w * rng.uniform(0.35, 0.9)), g + y, b + d - 1, SLAB)
        for _ in range(int(w * 1.6)): p, q = int(a + rng.integers(-3, w + 4)), int(b + rng.integers(-4, 2)); world.box(p, ground(p, q) + 1, q, p, ground(p, q) + 1, q, kind)
    for a, b, w, d, tall, kind, gone in ((112, 74, 14, 11, 21, WALL, 0.7), (130, 92, 12, 12, 31, BRICK, 0.55), (109, 118, 13, 13, 26, SLAB, 0.6), (70, 100, 14, 12, 17, BRICK, 0.8), (70, 128, 13, 12, 34, WALL, 0.5), (46, 116, 12, 12, 23, SLAB, 0.7), (126, 150, 16, 14, 45, WALL, 0.45), (86, 176, 9, 12, 36, SLAB, 0.4), (60, 165, 13, 13, 50, WALL, 0.4), (150, 120, 13, 13, 20, WALL, 0.8)): ruin(a, b, w, d, tall, kind, gone)
    # the water tower: four legs that are still good for it, a tank and a pointed lid
    a, b = 38, 80; g = ground(a, b) - 2
    for sa in (-5, 5):
        for sb in (-5, 5): world.box(a + sa, g, b + sb, a + sa, g + 30, b + sb, STEEL)
    for y in (g + 10, g + 20): world.box(a - 5, y, b - 5, a + 5, y, b - 5, STEEL); world.box(a - 5, y, b + 5, a + 5, y, b + 5, STEEL); world.box(a - 5, y, b - 5, a - 5, y, b + 5, STEEL); world.box(a + 5, y, b - 5, a + 5, y, b + 5, STEEL)
    for i in range(-8, 9):
        for j in range(-8, 9):
            r = np.hypot(i, j)
            if r < 8.3: world.box(a + i, g + 31, b + j, a + i, g + 43, b + j, RUST if hash((i, j)) % 7 == 0 else STEEL); world.box(a + i, g + 44, b + j, a + i, g + 44 + int((8.3 - r) * 0.7), b + j, RUST)
    # poles along the street, and the mast behind everything with its light
    poles = []
    for b in (34, 62, 90, 118, 146):
        a = street(b) + 10; g = ground(a, b); world.box(a, g, b, a, g + 19, b, BARK); world.box(a - 3, g + 17, b, a + 3, g + 17, b, BARK); poles.append((a, g + 18, b))
    a, b = 108, 205; g = ground(a, b); world.box(a, g, b, a, g + 74, b, STEEL)
    for y in range(g, g + 60, 4): s = 1 + (g + 60 - y) // 16; world.box(a - s, y, b, a + s, y, b, STEEL); world.box(a - s, y, b, a - s, y + 4, b, STEEL); world.box(a + s, y, b, a + s, y + 4, b, STEEL)
    world.box(a, g + 75, b, a, g + 76, b, LAMP)
    # a tree that nobody told
    a, b = 121, 30; g = ground(a, b); world.box(a, g, b, a + 1, g + 13, b + 1, BARK)
    for turn, low, long, up in ((0.3, 8, 11, 0.7), (2.7, 7, 12, 0.62), (1.5, 11, 8, 1.1), (4.0, 10, 9, 0.8), (3.4, 13, 7, 1.3), (5.8, 12, 8, 1.0)):
        for i in range(long):
            p, y, q = int(a + np.cos(turn) * i), int(g + low + i * up), int(b + np.sin(turn) * i * 0.6); world.box(p, y, q, p, y, q, BARK)
            if i == long // 2:
                for k in range(5): world.box(int(p + np.cos(turn + 0.9) * k), y + k, q, int(p + np.cos(turn + 0.9) * k), y + k, q, BARK)
    # the hatch: a ring of concrete in the ground, a steel lid thrown back, and light from below
    a, b = 78, 26; g = ground(a, b); world.box(a - 4, g, b - 4, a + 4, g + 2, b + 4, SLAB); world.box(a - 2, g + 1, b - 2, a + 2, g + 2, b + 2, 0); world.box(a - 2, g, b - 2, a + 2, g, b + 2, LAMP)
    for y in range(6): world.box(a - 3, g + 3 + y, b + 4 + y // 3, a + 3, g + 3 + y, b + 4 + y // 3, STEEL)
    world.box(a - 1, g + 5, b + 4, a + 1, g + 6, b + 4, RUST); hatch = (a + 0.5, g + 3.0, b + 0.5)
    a, b = 71, 30; g = ground(a, b); world.box(a, g + 1, b, a, g + 3, b, FIGURE)
    return world, ground, poles, hatch


def project(points, eye, forward, fov, w, h):
    """Where points of the world come to lie on the picture, as {@code cast} looks at it."""
    f = np.array(forward, float); f /= np.linalg.norm(f); r = np.cross(f, [0, 1, 0]); r /= np.linalg.norm(r); u = np.cross(r, f); d = np.asarray(points, float) - np.array(eye); z = d @ f; span = np.tan(np.radians(fov) / 2)
    return w / 2 + (d @ r) / z / span * h / 2, h / 2 - (d @ u) / z / span * h / 2, z


def glow(image, radius): return np.array(Image.fromarray(np.clip(image * 255, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(radius))) / 255


def normals(face):
    n = np.zeros((*face.shape, 3))
    for axis in range(3): n[..., axis] = np.where(face == axis * 2 + 1, 1, np.where(face == axis * 2, -1, 0))
    return n


def painted(kind, face, cell, where):
    """The colour of what was hit: every block a little different, and with a seam round it."""
    base = np.zeros((*kind.shape, 3))
    for number, colour in COLOURS.items(): base[kind == number] = np.array(colour) / 255
    part = where - np.floor(where); a = np.where(face // 2 == 0, part[..., 1], part[..., 0]); b = np.where(face // 2 == 2, part[..., 1], part[..., 2]); patch = np.floor(a * 4) * 7 + np.floor(b * 4) * 3
    speck = hashed(np.stack([cell[..., 0] * 4 + patch.astype(int), cell[..., 1] * 4 + patch.astype(int) * 5, cell[..., 2]], -1), 3)
    return base * (0.84 + 0.30 * hashed(cell, 5) + 0.14 * (speck - 0.5))[..., None]


def lamp_light(world, where, normal, kind, at, reach):
    """What a lamp without a shade gives to every point, nothing where something is in the way."""
    to = np.array(at, float) - where; far = np.linalg.norm(to, axis=-1); ray = to / np.maximum(far, 1e-6)[..., None]; facing = np.clip((ray * normal).sum(-1), 0, 1); some = (kind > 0) & (facing > 0) & (far < reach * 4); out = np.zeros(kind.shape)
    if some.any(): hit = march(world, where[some] + normal[some] * 0.02, ray[some], 120)[2]; out[some] = (facing[some] * 0.85 + 0.15) * (hit > far[some] - 1.2) / (1 + (far[some] / reach) ** 2)
    return out


def above(eye, forward, fov, sunny, seed):
    world, ground, poles, hatch = town(); w, h = W * FINE, H * FINE; eye = (eye[0], ground(int(eye[0]), int(eye[2])) + eye[1], eye[2])
    kind, face, far, where, cell = cast(world, eye, forward, fov, w, h, 360); ys, xs = np.mgrid[0:h, 0:w]; u, v = xs / w, ys / h; depth = np.where(np.isfinite(far), far, 500); normal = normals(face); rng = np.random.default_rng(seed)
    sun = np.array((-0.55, 0.42, 0.72)); sun /= np.linalg.norm(sun); open_sky = (kind > 0) & ((normal * sun).sum(-1) > 0); shone = np.zeros(kind.shape); shone[open_sky] = march(world, where[open_sky] + normal[open_sky] * 0.02, np.broadcast_to(sun, where[open_sky].shape), 110)[0] == 0
    light = np.where(face == 3, 0.50, np.where(face // 2 == 0, 0.32, 0.24)) + shone * np.clip((normal * sun).sum(-1), 0, 1) * 0.75
    sx, sy, _ = (float(q[0]) for q in project([np.array(eye) + sun * 1000], eye, forward, fov, w, h)); sx, sy = (sunny if sunny else (sx / w, sy / h)); near = np.exp(-(((u - sx) / 0.30) ** 2 + ((v - sy) / 0.34) ** 2))
    clouds = np.array(Image.fromarray((waves((h // 4, w // 4), 70, rng, 5) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255; streaks = np.array(Image.fromarray((waves((h // 4, w // 24), 24, rng, 4) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255
    low = np.clip((v - 0.02) / 0.56, 0, 1); veil = 0.55 * clouds + 0.45 * streaks
    sky = np.stack([0.10 + 0.52 * low ** 1.7 + 0.46 * near, 0.12 + 0.50 * low ** 1.6 + 0.44 * near, 0.055 + 0.15 * low ** 1.8 + 0.16 * near], -1) * (0.62 + 0.76 * veil)[..., None]
    haze = np.stack([0.54 + 0.28 * near, 0.54 + 0.27 * near, 0.19 + 0.10 * near], -1)
    out = painted(kind, face, cell, where) * light[..., None] * np.array((1.02, 1.0, 0.72)); out += painted(kind, face, cell, where) * (lamp_light(world, where, normal, kind, hatch, 5) * 2.6)[..., None] * PHOSPHOR
    mist = 1 - np.exp(-(depth / 165) ** 1.35); out = out * (1 - mist[..., None]) + haze * 0.92 * mist[..., None]; out[kind == 0] = sky[kind == 0]
    # wires, hanging as wires do
    page = Image.new('L', (w, h), 0); draw = ImageDraw.Draw(page)
    for (a0, y0, b0), (a1, y1, b1) in zip(poles, poles[1:]):
        for side in (-3, 0, 3):
            t = np.linspace(0, 1, 40); line = np.stack([a0 + side + 0.5 + (a1 - a0) * t, y0 + (y1 - y0) * t - 5 * 4 * t * (1 - t) * 0.6, b0 + 0.5 + (b1 - b0) * t], -1); x, y, z = project(line, eye, forward, fov, w, h)
            for i in range(39):
                if z[i] > 1 and z[i + 1] > 1 and (depth[min(h - 1, max(0, int(y[i]))), min(w - 1, max(0, int(x[i])))] > z[i]): draw.line((x[i], y[i], x[i + 1], y[i + 1]), fill=200, width=max(1, int(150 / z[i])))
    wire = np.array(page)[..., None] / 255; out = out * (1 - wire * 0.8) + np.array((0.05, 0.06, 0.035)) * wire * 0.8
    lamp = kind == LAMP; green, red = lamp & (depth < 90), lamp & (depth >= 90); out[green] = PHOSPHOR * 0.9 + 0.1; out[red] = AMBER
    shine = np.clip(green * 1.0, 0, 1); out += (glow(shine, 10 * FINE) * 0.9 + glow(shine, 42 * FINE) * 1.3)[..., None] * PHOSPHOR
    if red.any(): out += (glow(red * 1.0, 3 * FINE) * 3 + glow(red * 1.0, 9 * FINE) * 7)[..., None] * AMBER
    # a beam that stands over the hatch, because the air is full of dust
    hx, hy, hz = (float(q[0]) for q in project([hatch], eye, forward, fov, w, h)); tall = (hy - ys) / h; reach = 2.2 / hz * h / np.tan(np.radians(fov) / 2) / 2
    beam = np.exp(-((xs - hx) / (reach * (1 + 1.6 * np.clip(tall, 0, 1)))) ** 4) * (tall > 0) * np.exp(-tall * 4.2) * (0.75 + 0.5 * clouds); out += (beam * 0.34 * (depth > hz - 3))[..., None] * PHOSPHOR
    ash = np.zeros((h, w))
    for _ in range(170): px, py, r = rng.integers(0, w), rng.integers(0, h), rng.uniform(0.4, 1.3) * FINE; ash[max(0, int(py - r)):int(py + r) + 1, max(0, int(px - r)):int(px + r) + 1] += rng.uniform(0.05, 0.22)
    return np.clip(out + ash[..., None] * np.array((0.9, 1.0, 0.7)), 0, 1.4), u, v


def below():
    """The passage: ribs of concrete, pipes, crates, a grating, a ladder up to the hatch and a set that is still on."""
    world = World(31, 22, 90); world.box(0, 0, 0, 30, 21, 89, WALL); world.box(8, 4, 1, 22, 15, 80, 0)
    for b in range(4, 84, 8): world.box(8, 4, b, 9, 15, b + 1, SLAB); world.box(21, 4, b, 22, 15, b + 1, SLAB); world.box(8, 14, b, 22, 15, b + 1, SLAB)
    world.box(13, 3, 1, 17, 3, 80, GRATE); world.box(13, 1, 1, 17, 2, 80, 0)
    for b in range(1, 80, 3): world.box(13, 3, b, 17, 3, b, STEEL)
    world.box(10, 13, 1, 10, 13, 80, RUST); world.box(12, 13, 1, 12, 13, 80, STEEL); world.box(20, 12, 1, 20, 12, 80, STEEL)
    # the way up, in the middle of the passage
    world.box(13, 16, 46, 17, 21, 50, 0)
    for y in range(4, 21, 2): world.box(14, y, 51, 16, y, 51, STEEL)
    world.box(14, 4, 51, 14, 20, 51, STEEL); world.box(16, 4, 51, 16, 20, 51, STEEL)
    for a, y, b in ((20, 4, 17), (21, 4, 19), (20, 4, 20), (20, 5, 19), (21, 5, 17), (21, 6, 19), (21, 4, 29), (20, 4, 30), (9, 4, 34), (10, 4, 35), (9, 5, 35), (21, 4, 58), (9, 4, 60)): world.box(a, y, b, a + 1, y, b + 1, CRATE)
    world.box(9, 4, 20, 10, 6, 25, STEEL); world.box(9, 7, 20, 9, 10, 25, DARK); world.box(10, 7, 21, 10, 9, 22, SCREEN); world.box(10, 7, 24, 10, 8, 24, SCREEN)
    w, h = W * FINE, H * FINE; eye, forward, fov = (15.6, 9.2, 1.6), (-0.015, -0.02, 1), 66; kind, face, far, where, cell = cast(world, eye, forward, fov, w, h, 140); normal = normals(face); depth = np.where(np.isfinite(far), far, 200)
    colour = painted(kind, face, cell, where); sky, tube, lamp = lamp_light(world, where, normal, kind, (15.5, 20.4, 48.4), 17), lamp_light(world, where, normal, kind, (12.2, 8.6, 22.4), 5.6), lamp_light(world, where, normal, kind, (15.5, 13.4, 8.0), 6)
    out = colour * (0.09 + sky[..., None] * np.array((1.35, 1.5, 0.86)) + tube[..., None] * PHOSPHOR * 1.5 + lamp[..., None] * AMBER * 0.55)
    out[kind == SCREEN] = PHOSPHOR * (0.55 + 0.4 * ((where[kind == SCREEN][:, 1] * 6) % 1 > 0.45))[:, None]
    out[kind == 0] = np.array((0.60, 0.68, 0.40)); mist = 1 - np.exp(-(depth / 120) ** 1.4); out = out * (1 - mist[..., None]) + np.array((0.10, 0.14, 0.07)) * mist[..., None]
    ys, xs = np.mgrid[0:h, 0:w]; hx, hy, hz = project([(15.5, 15.8, 48.4), (15.5, 4.0, 48.4)], eye, forward, fov, w, h); across = 2.6 / hz[0] * h / np.tan(np.radians(fov) / 2) / 2
    shaft = np.exp(-((xs - hx[0]) / across) ** 4) * np.clip((ys - hy[0] + 8) / 24, 0, 1) * np.clip((hy[1] - ys) / 60, 0, 1) * (1 - 0.5 * np.clip((ys - hy[0]) / (hy[1] - hy[0]), 0, 1)); out += (shaft * 0.30)[..., None] * np.array((0.86, 1.0, 0.58))
    screens = (kind == SCREEN) * 1.0; out += (glow(screens, 9 * FINE) * 0.45 + glow(screens, 40 * FINE) * 0.35)[..., None] * PHOSPHOR
    return np.clip(out, 0, 1.4), xs / w, ys / h


def smooth(path):
    with open(path + '.mcmeta', 'w') as file: file.write('{"texture": {"blur": true, "clamp": true}}')


def graded(picture, green, dark=0.0):
    """Towards the one colour of the tube: {@code green} is how far, 0 to 1."""
    grey = (picture @ np.array((0.32, 0.56, 0.12)))[..., None]; return (picture * (1 - green) + grey * np.array((0.50, 1.16, 0.46)) * green) * (1 - dark)


def saved(picture, path, colours=192):
    image = Image.fromarray((np.clip(picture, 0, 1) * 255).astype(np.uint8)).resize((W, H), Image.LANCZOS); palette = image.quantize(colours, method=Image.Quantize.MEDIANCUT); image = image.quantize(palette=palette, dither=Image.Dither.FLOYDSTEINBERG)
    os.makedirs(os.path.dirname(path), exist_ok=True); image.save(path, optimize=True); smooth(path); print(path, os.path.getsize(path) // 1024, 'KiB')


def main(root):
    out = f'{root}/assets/agalarhack/textures/fallout'
    def tube(u, v, strength): return (1 - strength * np.clip(np.hypot((u - 0.5) * 1.12, (v - 0.5) * 1.04) - 0.26, 0, 1) / 0.5).clip(0, 1)[..., None]
    view, u, v = above((94, 9.0, 3), (-0.02, 0.10, 1), 62, None, 5); saved(graded(view, 0.16) * 1.12 * tube(u, v, 0.80) * (0.42 + 0.58 * np.clip((v - 0.10) / 0.34, 0, 1))[..., None], f'{out}/title.png', 224)
    view, u, v = above((100, 4.5, 58), (-0.10, 0.16, 1), 66, (0.30, 0.42), 8); saved(graded(view, 0.24, 0.30) * tube(u, v, 0.90), f'{out}/worlds.png')
    view, u, v = below(); saved(graded(view, 0.30) * 1.15 * tube(u, v, 0.70), f'{out}/settings.png')
    # over the world: dark green glass, darker towards the corners
    a, b = np.meshgrid(np.linspace(0, 1, W // 4), np.linspace(0, 1, H // 4)); far = np.clip(np.hypot((a - 0.5) * 1.15, (b - 0.5) * 1.05) - 0.18, 0, 1); veil = np.zeros((H // 4, W // 4, 4), np.uint8); veil[..., 0], veil[..., 1], veil[..., 2] = 7, (30 - 26 * far).clip(12, 30), 11; veil[..., 3] = np.clip(160 + 165 * far, 0, 242)
    path = f'{out}/paused.png'; Image.fromarray(veil, 'RGBA').save(path, optimize=True); smooth(path); print(path, os.path.getsize(path) // 1024, 'KiB')


if __name__ == '__main__': main(sys.argv[1])
