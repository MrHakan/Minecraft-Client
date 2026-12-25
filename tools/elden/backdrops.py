"""The pictures behind the menus of the ELDEN RING style: a land of blocks in golden mist, under a tree of light."""
import os, sys
import numpy as np
from PIL import Image, ImageFilter
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'redacted'))
from scenes import World, cast, hashed  # noqa: E402

W, H, FINE = 1280, 720, 2
SOIL, WALL, ROOF, BARK, LEAF, FIGURE = range(1, 7)


def waves(shape, scale, rng, octaves=4):
    h, w = shape; out = np.zeros(shape); size = 1.0
    for i in range(octaves):
        n = rng.random((max(2, int(h / scale * 2 ** i)) + 2, max(2, int(w / scale * 2 ** i)) + 2)); out += size * np.array(Image.fromarray((n * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255; size *= 0.5
    return out / (2 - 0.5 ** (octaves - 1))


def land():
    rng = np.random.default_rng(21); world = World(170, 110, 200); rough = waves((170, 200), 46, rng); fine = waves((170, 200), 13, rng, 2)
    for a in range(170):
        for b in range(200):
            valley = min(1.0, abs(a - 84 + 14 * np.sin(b / 31)) / 60) ** 1.6; height = int(6 + 44 * valley * rough[a, b] * min(1, 0.35 + b / 130) + (2 if b < 60 else 5) * fine[a, b])
            if b > 84 and a < 62: height += 9
            world.box(a, 0, b, a, max(2, height), b, SOIL)
    ground = lambda a, b: int(np.nonzero(world.blocks[a, :, b])[0].max())
    def tower(a, b, w, tall, top=ROOF):
        g = ground(a, b) - 3; world.box(a, g, b, a + w, g + tall, b + w, WALL); world.box(a - 1, g + tall + 1, b - 1, a + w + 1, g + tall + 2, b + w + 1, WALL)
        for i in range(0, w + 3, 2): world.box(a - 1 + i, g + tall + 3, b - 1, a - 1 + i, g + tall + 3, b - 1, WALL); world.box(a - 1 + i, g + tall + 3, b + w + 1, a - 1 + i, g + tall + 3, b + w + 1, WALL)
        if top:
            for i in range((w + 3) // 2 + 1): world.box(a - 1 + i, g + tall + 4 + i * 2, b - 1 + i, a + w + 1 - i, g + tall + 5 + i * 2, b + w + 1 - i, top)
    for a, b, w, tall, top in ((34, 98, 7, 26, ROOF), (48, 94, 5, 17, None), (22, 104, 9, 21, None), (42, 112, 6, 36, ROOF), (57, 101, 4, 13, None)): tower(a, b, w, tall, top)
    g = ground(40, 98) - 2; world.box(24, g, 100, 60, g + 11, 103, WALL)
    for a in range(24, 61, 2): world.box(a, g + 12, 100, a, g + 12, 100, WALL)
    # an arch of an aqueduct that leads nowhere any more
    for i, a in enumerate((104, 116, 128, 140)):
        g = ground(a, 70) - 4; world.box(a, g, 70, a + 3, 40, 73, WALL)
        if i < 3: world.box(a, 38, 70, a + 14 if i < 2 else a + 8, 42, 73, WALL); world.box(a + 4, 36, 70, a + 5, 37, 73, WALL); world.box(a + 10, 36, 70, a + 11, 37, 73, WALL)
    # the tree, far behind all of it
    x, z = 92, 176; world.box(x - 3, 0, z - 3, x + 3, 62, z + 3, BARK)
    for turn, long, low in ((0.4, 22, 44), (1.7, 20, 50), (2.9, 25, 46), (4.1, 18, 52), (5.3, 23, 48)):
        for i in range(long): p, q, y = int(x + np.cos(turn) * i), int(z + np.sin(turn) * i * 0.5), int(low + i * 0.7); world.box(p - 1, y, q - 1, p + 1, y + 1, q + 1, BARK)
    for _ in range(120):
        t, r = rng.random() * 2 * np.pi, 31 * np.sqrt(rng.random()); a, b, y = int(x + np.cos(t) * r), int(np.clip(z + np.sin(t) * r * 0.5, 2, 196)), int(66 + 14 * (1 - (r / 31) ** 2) + rng.normal(0, 4)); s = rng.integers(2, 6)
        world.box(a - s, y, b - s, a + s, min(108, y + s // 2 + 1), b + s, LEAF)
    # somebody on the near hill, looking at it
    g = ground(70, 14); world.box(70, g + 1, 14, 70, g + 1, 14, FIGURE)
    return world, ground


def glow(image, radius): return np.array(Image.fromarray(np.clip(image * 255, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(radius))) / 255


def render():
    world, ground = land(); w, h = W * FINE, H * FINE
    eye = (74.5, ground(74, 4) + 13.0, 3.0)
    kind, face, far, where, cell = cast(world, eye, (0.05, 0.03, 1), 58, w, h, 330)
    ys, xs = np.mgrid[0:h, 0:w]; u, v = xs / w, ys / h; depth = np.where(np.isfinite(far), far, 400)
    leaf = kind == LEAF; cy, cx = (np.average(v[leaf]), np.average(u[leaf])) if leaf.any() else (0.3, 0.55); print('tree at', round(cx, 2), round(cy, 2), 'kinds', np.bincount(kind.ravel()))
    near = np.exp(-(((u - cx) / 0.42) ** 2 + ((v - cy) / 0.5) ** 2))
    sky = np.stack([26 + 40 * v + 120 * near, 28 + 40 * v + 104 * near, 22 + 24 * v + 56 * near], -1) / 255
    fog = np.stack([64 + 118 * near, 64 + 100 * near, 44 + 52 * near], -1) / 255
    base = np.zeros((h, w, 3)); shade = np.where(face == 3, 1.0, np.where(face // 2 == 0, 0.55, 0.36))[..., None] * (0.82 + 0.36 * hashed(cell, 5))[..., None]
    for number, colour in ((SOIL, (58, 60, 38)), (WALL, (88, 84, 70)), (ROOF, (50, 50, 56)), (BARK, (170, 130, 62)), (FIGURE, (10, 10, 8))): base[kind == number] = np.array(colour) / 255
    lit = base * shade * (0.55 + 0.9 * near[..., None])
    mist = 1 - np.exp(-(depth / 150) ** 1.6) * np.exp(-0.25 * np.clip((44 - where[..., 1]) / 44, 0, 1) * (depth > 30))
    out = lit * (1 - mist[..., None]) + fog * mist[..., None]; out[kind == 0] = sky[kind == 0]
    shine = np.zeros((h, w)); shine[leaf] = (0.62 + 0.5 * hashed(cell, 9))[leaf]; shine[kind == BARK] = 0.34
    gold = np.array((1.0, 0.80, 0.38)); out[leaf] = (shine[..., None] * gold)[leaf]
    out += (glow(shine, 14 * FINE) * 0.55 + glow(shine, 52 * FINE) * 0.8)[..., None] * gold
    angle = np.arctan2(v - cy, (u - cx) * W / H); rng = np.random.default_rng(5); spokes = np.interp((angle + np.pi) / (2 * np.pi) * 240, np.arange(241), np.append(n := np.convolve(rng.random(240), [0.25, 0.5, 0.25], 'same'), n[0]))
    out += (np.clip(spokes - 0.52, 0, 1) * 0.55 * np.exp(-np.hypot((u - cx) * 1.5, v - cy) * 2.6) * (0.35 + 0.65 * (kind == 0)))[..., None] * gold
    clouds = waves((h // 4, w // 4), 60, rng); clouds = np.array(Image.fromarray((clouds * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255
    out *= (0.80 + 0.40 * clouds)[..., None]
    for _ in range(170):
        px, py, r = rng.integers(0, w), rng.integers(int(h * 0.12), h), rng.uniform(0.6, 2.2) * FINE; y0, y1, x0, x1 = max(0, int(py - r)), int(py + r) + 1, max(0, int(px - r)), int(px + r) + 1; out[y0:y1, x0:x1] += gold * rng.uniform(0.15, 0.6)
    return np.clip(out, 0, 1.4), u, v


def smooth(path):
    with open(path + '.mcmeta', 'w') as file: file.write('{"texture": {"blur": true, "clamp": true}}')


def saved(picture, path, colours=160):
    image = Image.fromarray((np.clip(picture, 0, 1) ** 0.96 * 255).astype(np.uint8)).resize((W, H), Image.LANCZOS)
    palette = image.quantize(colours, method=Image.Quantize.MEDIANCUT); image = image.quantize(palette=palette, dither=Image.Dither.FLOYDSTEINBERG)
    os.makedirs(os.path.dirname(path), exist_ok=True); image.save(path, optimize=True); smooth(path); print(path, os.path.getsize(path) // 1024, 'KiB')


def main(root):
    out = f'{root}/assets/agalarhack/textures/elden'; view, u, v = render(); rng = np.random.default_rng(9)
    edge = 1 - 0.55 * np.clip(np.hypot((u - 0.5) * 1.25, (v - 0.5) * 1.1) - 0.32, 0, 1) / 0.6
    saved(view * edge[..., None] * 0.80, f'{out}/worlds.png')
    # the first screen: the same land by night, hardly there, so that the name stands on black
    grey = view.mean(-1, keepdims=True); night = (view * 0.55 + grey * 0.45) * np.clip((v - 0.30) / 0.62, 0, 1)[..., None] ** 1.5 * 0.34
    saved(night * edge[..., None] + np.array((5, 5, 4)) / 255, f'{out}/title.png', 96)
    # the menus: olive mist that is lighter at the foot of the page
    h, w = u.shape; mist = np.array(Image.fromarray((waves((h // 4, w // 4), 110, rng) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255
    low = np.exp(-((v - 0.96) / 0.30) ** 2) * (0.55 + 0.45 * np.exp(-((u - 0.5) / 0.38) ** 2)); page = np.stack([20 + 82 * low, 20 + 80 * low, 15 + 50 * low], -1) / 255 * (0.70 + 0.55 * mist)[..., None]
    saved(page * edge[..., None] + view * 0.05 * (1 - v)[..., None], f'{out}/settings.png', 96)
    veil = np.zeros((H, W, 4), np.uint8); uu, vv = np.meshgrid(np.linspace(0, 1, W), np.linspace(0, 1, H)); foot = np.exp(-((vv - 1.0) / 0.30) ** 2); rim = np.clip(np.hypot((uu - 0.5) * 1.2, (vv - 0.5) * 1.1) - 0.22, 0, 1)
    veil[..., 0], veil[..., 1], veil[..., 2] = 12 + 54 * foot, 12 + 52 * foot, 9 + 30 * foot; veil[..., 3] = np.clip(150 + 120 * rim, 0, 238)
    path = f'{out}/paused.png'; Image.fromarray(veil, 'RGBA').resize((W // 4, H // 4), Image.LANCZOS).save(path, optimize=True); smooth(path); print(path, os.path.getsize(path) // 1024, 'KiB')


if __name__ == '__main__': main(sys.argv[1])
