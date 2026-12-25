"""The full pictures behind the menus, and what lies over the world while the game is paused."""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scenes import World, cast, lit, ink, hashed, halftone, splatter, drips, scratches

STONE, DARK, FLOOR, LIT, BARS, WOOD, PALE, RAIL, DOOR, WATER, CLOTH = range(1, 12)
W, H = 1280, 720


def rgb(code): return np.array([code >> 16 & 255, code >> 8 & 255, code & 255], np.uint8)


def paint(world, camera, forward, fov, sun, colours, sky, scale=2, glow=(), fog=70):
    """One flat colour per kind and face, dark where the sun does not get to, and ink on top."""
    w, h = W * scale, H * scale
    kind, face, far, where, cell = cast(world, camera, forward, fov, w, h)
    light = lit(world, where, face, kind, sun)
    out = np.zeros((h, w, 3), np.uint8)
    ys = np.linspace(0, 1, h)[:, None]
    out[:] = (rgb(sky[0]) * (1 - ys[..., None]) + rgb(sky[1]) * ys[..., None]).astype(np.uint8)
    top = face == 3; side = face // 2 == 0
    for number, tones in colours.items():
        here = kind == number
        bright, middle, dim = (rgb(t) for t in tones)
        tone = np.where((top | light)[..., None], np.where((light & ~side)[..., None], bright, middle), dim)
        out[here] = tone[here]
    rough = hashed(cell, 3)
    speck = (kind > 0) & (rough < 0.12) & ~np.isin(kind, glow)
    out[speck] = (out[speck] * 0.78).astype(np.uint8)
    part = where - np.floor(where)
    along = np.where(face // 2 == 0, part[..., 2], part[..., 0])
    bars = (kind == BARS) & (face // 2 != 1)
    rods = bars & ((np.mod(along * 4, 1) < 0.34) | (part[..., 1] < 0.08))
    out[rods] = rgb(0x0B0B0C)
    dark = (kind > 0) & ~light & ~np.isin(kind, glow)
    dots = halftone(np.where(dark, np.clip(0.10 + np.where(np.isfinite(far), far, 0) / 260, 0, 0.36), 0), 5.2 * scale)
    out[dots & dark] = (out[dots & dark] * 0.45).astype(np.uint8)
    lines = ink(kind, face, far, where, cell, scale)
    out[lines] = rgb(0x08080A)
    return out, kind, far


def frame(picture, rng, scale, colour=0x050506, bottom=True):
    """Ink running in from the edges, as if the page had been handled before it was dry."""
    h, w = picture.shape[:2]
    mask = drips((w, h), rng, 46, h * 0.07)
    if bottom: mask |= drips((w, h), rng, 14, h * 0.02, top=False)
    mask |= splatter((w, h), [(w * 0.02, h * 1.02, h * 0.13), (w * 0.99, h * 0.99, h * 0.10), (w * 1.0, h * 0.02, h * 0.06)], rng)
    mask |= scratches((w, h), rng, 9, (w * 0.30, h * 0.90, w * 0.72, h * 0.97))
    picture[mask] = rgb(colour)
    return picture


def hall():
    """Two rows of cells with the light on inside, gangways over them, and rails down the middle."""
    world = World(44, 26, 90)
    world.box(0, 0, 0, 43, 0, 89, FLOOR)
    for side in (0, 1):
        def x(v): return v if side == 0 else 43 - v
        world.box(x(0), 1, 0, x(9), 25, 89, STONE)
        for z in range(2, 88, 7):
            world.box(x(4), 1, z, x(9), 5, z + 4, AIR_)
            world.box(x(3), 1, z, x(3), 5, z + 4, LIT)
            world.box(x(9), 1, z, x(9), 5, z + 4, BARS)
            world.box(x(4), 9, z, x(9), 13, z + 4, AIR_)
            world.box(x(3), 9, z, x(3), 13, z + 4, LIT)
            world.box(x(9), 9, z + (0 if z % 2 else 2), x(9), 13, z + 4, BARS)
            world.box(x(10), 1, z + 5, x(10), 25, z + 5, DARK)
        world.box(x(10), 7, 0, x(13), 7, 89, DARK)
        for z in range(0, 90, 2): world.box(x(13), 8, z, x(13), 8, z, RAIL)
        world.box(x(13), 9, 0, x(13), 9, 89, RAIL)
        world.box(x(11), 18, 0, x(12), 19, 89, WOOD)
    for z in range(6, 90, 12): world.box(10, 21, z, 33, 23, z + 1, DARK)
    world.box(20, 1, 0, 20, 1, 89, RAIL); world.box(23, 1, 0, 23, 1, 89, RAIL)
    for z in range(0, 90, 3): world.box(19, 0, z, 24, 0, z, WOOD)
    world.box(15, 1, 30, 17, 3, 32, WOOD); world.box(16, 4, 30, 17, 5, 31, WOOD); world.box(28, 1, 22, 30, 2, 24, WOOD)
    world.box(12, 0, 88, 31, 17, 89, PALE)
    return world


AIR_ = 0


def village():
    """Roofs and a tower against the evening."""
    rng = np.random.default_rng(4)
    world = World(96, 40, 90)
    heights = (3 + 2.2 * np.sin(np.arange(96) / 11)[:, None] + 1.8 * np.cos(np.arange(90) / 9)[None, :]).astype(int)
    for a in range(96):
        for b in range(90): world.box(a, 0, b, a, max(1, heights[a, b]), b, FLOOR)
    def house(x, z, w, d, h, roof):
        g = max(1, heights[min(95, x + w // 2), min(89, z + d // 2)])
        world.box(x, g, z, x + w, g + h, z + d, STONE)
        for corner in ((x, z), (x + w, z), (x, z + d), (x + w, z + d)): world.box(corner[0], g, corner[1], corner[0], g + h, corner[1], DARK)
        world.box(x + w // 2 - 1, g + 2, z, x + w // 2 + 1, g + 3, z, LIT)
        world.box(x, g + 2, z + d // 2 - 1, x, g + 3, z + d // 2, LIT)
        for i in range(roof): world.box(x - 1 + i, g + h + 1 + i, z - 1, x + w + 1 - i, g + h + 1 + i, z + d + 1, DOOR)
    house(20, 34, 9, 9, 5, 5); house(52, 30, 11, 8, 6, 6); house(36, 52, 8, 10, 5, 5); house(70, 46, 10, 10, 7, 6); house(8, 58, 9, 8, 5, 5)
    g = heights[46, 44]
    world.box(43, g, 42, 48, g + 20, 47, STONE); world.box(42, g + 21, 41, 49, g + 22, 48, DARK)
    for i in range(0, 8, 2): world.box(42 + i, g + 23, 41, 42 + i, g + 23, 41, DARK); world.box(42 + i, g + 23, 48, 42 + i, g + 23, 48, DARK)
    world.box(45, g + 14, 42, 46, g + 17, 42, LIT)
    for _ in range(26):
        a, b = rng.integers(3, 92), rng.integers(20, 86); g = heights[a, b]
        if world.blocks[a, g + 1, b]: continue
        t = rng.integers(3, 6); world.box(a, g, b, a, g + t, b, DARK); world.box(a - 2, g + t, b - 2, a + 2, g + t + 1, b + 2, WOOD); world.box(a - 1, g + t + 2, b - 1, a + 1, g + t + 2, b + 1, WOOD)
    return world


def fortress():
    """A bridge over a great deal of nothing, with something hot at the bottom of it."""
    world = World(80, 60, 100)
    world.box(0, 0, 0, 79, 3, 99, LIT)
    rng = np.random.default_rng(12)
    for _ in range(26):
        a, b, r = rng.integers(0, 79), rng.integers(10, 99), rng.integers(2, 7)
        world.box(a - r, 0, b - r, a + r, rng.integers(3, 7), b + r, FLOOR)
    for z in range(10, 100, 18):
        world.box(36, 0, z, 43, 30, z + 5, STONE)
        world.box(37, 0, z - 2, 42, 24, z + 7, DARK)
    world.box(35, 31, 0, 44, 32, 99, STONE); world.box(35, 33, 0, 35, 33, 99, DARK); world.box(44, 33, 0, 44, 33, 99, DARK)
    for z in range(0, 100, 4): world.box(35, 34, z, 35, 34, z + 1, RAIL); world.box(44, 34, z, 44, 34, z + 1, RAIL)
    world.box(8, 0, 60, 24, 44, 78, STONE); world.box(6, 45, 58, 26, 46, 80, DARK)
    for y in range(12, 42, 8):
        for z in range(62, 78, 5): world.box(24, y, z, 24, y + 3, z + 1, LIT)
        for x in range(10, 24, 5): world.box(x, y, 60, x + 1, y + 3, 60, LIT)
    world.box(25, 31, 66, 35, 32, 72, STONE)
    for a in range(0, 80, 5):
        for b in range(0, 100, 6):
            if rng.random() < 0.4: world.box(a, 59 - rng.integers(1, 9), b, a + 2, 59, b + 2, FLOOR)
    return world


def person(kind=CLOTH, tool=True):
    """Somebody made of boxes, one little cube to the pixel of a skin."""
    world = World(44, 48, 30)
    c = kind
    world.box(14, 0, 12, 17, 11, 15, c); world.box(18, 0, 12, 21, 11, 15, c)
    world.box(14, 0, 10, 17, 2, 15, DARK); world.box(18, 0, 10, 21, 2, 15, DARK)
    world.box(14, 12, 12, 21, 23, 15, c); world.box(13, 13, 11, 22, 21, 16, c); world.box(13, 12, 11, 22, 12, 16, DARK)
    world.box(14, 24, 10, 21, 31, 17, c); world.box(13, 26, 9, 22, 32, 18, c); world.box(14, 26, 8, 21, 28, 9, DARK)
    world.box(23, 13, 12, 26, 23, 15, c); world.box(23, 13, 6, 26, 16, 12, c)
    world.box(9, 18, 5, 12, 23, 15, c); world.box(9, 18, 4, 12, 21, 6, c)
    if tool:
        for i in range(24): world.box(10 + i // 2, 13 + i, 4, 11 + i // 2, 14 + i, 4, WOOD)
        for i in range(-8, 9): world.box(20 + i, 37 - abs(i) // 2 - (i > 0) * i // 3 + (i < 0) * (-i) // 5, 3, 21 + i, 39 - abs(i) // 2, 5, PALE)
    return world


def cutout(world, camera, forward, fov, colours, size, border, scale=2):
    """A figure cut out of another picture, with the white of the paper still round it."""
    w, h = size[0] * scale, size[1] * scale
    kind, face, far, where, cell = cast(world, camera, forward, fov, w, h)
    light = lit(world, where, face, kind, (-0.5, 0.8, -0.65))
    out = np.zeros((h, w, 4), np.uint8)
    for number, tones in colours.items():
        here = kind == number
        bright, middle, dim = (rgb(t) for t in tones)
        tone = np.where(light[..., None], np.where((face // 2 == 2)[..., None], bright, middle), dim)
        out[here, :3] = tone[here]
    out[kind > 0, 3] = 255
    lines = ink(np.where(kind > 0, 1, 0).astype(np.uint8), face, far * 0.25, where * 0, cell, scale)
    rim = np.zeros(kind.shape, bool)
    for dy, dx in ((1, 0), (0, 1)): rim |= (np.roll(np.roll(face, dy, 0), dx, 1) != face) | (np.abs(np.roll(np.roll(np.where(np.isfinite(far), far, 999), dy, 0), dx, 1) - np.where(np.isfinite(far), far, 999)) > 1.3) | (np.roll(np.roll(kind, dy, 0), dx, 1) != kind)
    fat = rim.copy()
    for r in range(1, scale + 1): fat |= np.roll(rim, r, 0) | np.roll(rim, -r, 0) | np.roll(rim, r, 1) | np.roll(rim, -r, 1)
    out[fat & (kind > 0), :3] = rgb(0x08080A)
    shade = halftone(np.where((kind > 0) & ~light, 0.30, 0), 5 * scale) & (kind > 0) & ~light
    out[shade, :3] = rgb(0x08080A)
    figure = Image.fromarray(out)
    body = figure.getchannel('A')
    for _ in range(border): body = body.filter(ImageFilter.MaxFilter(3))
    page = Image.new('RGBA', figure.size, (246, 246, 242, 0)); page.putalpha(body)
    page.alpha_composite(figure)
    return page


def smooth(path):
    """These are never shown at their own size, so they are to be blended and not picked from."""
    with open(path + '.mcmeta', 'w') as file: file.write('{"texture": {"blur": true, "clamp": true}}')


def saved(picture, path, colours=64):
    image = picture if isinstance(picture, Image.Image) else Image.fromarray(picture)
    image = image.resize((W, H), Image.LANCZOS) if image.size != (W, H) else image
    if image.mode == 'RGB': image = image.quantize(colours, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path, optimize=True); smooth(path)
    print(path, image.size, os.path.getsize(path) // 1024, 'KiB')


def main(root):
    out = f'{root}/assets/agalarhack/textures/redacted'
    rng = np.random.default_rng(1988)
    greys = {STONE: (0x8C8C8C, 0x6A6A6C, 0x3E3E42), DARK: (0x3A3A3E, 0x2A2A2E, 0x161618), FLOOR: (0x77777A, 0x5A5A5E, 0x343438), WOOD: (0x9A9A98, 0x747474, 0x424246), PALE: (0xA6A6A2, 0x8A8A88, 0x6C6C6C), RAIL: (0xB4B4B0, 0x838383, 0x4A4A4E)}
    glow = {LIT: (0xFFDE2E, 0xF6CC18, 0xE9BC10), BARS: (0xFFDE2E, 0xF6CC18, 0xE9BC10)}
    picture, _, _ = paint(hall(), (19.5, 6.4, 1.5), (0.13, -0.02, 1), 74, (0.35, 1, -0.55), greys | glow, (0x9A9A98, 0x77777A), glow=(LIT, BARS))
    guard = cutout(person(), (-17, 27, -34), (0.80, -0.05, 1), 40, {CLOTH: (0x27B7D8, 0x1590B0, 0x0D5E78), DARK: (0x1B3A46, 0x122A33, 0x0A171C), WOOD: (0xE8E6DC, 0xB8B6AC, 0x6A6962), PALE: (0xF4F2E8, 0xCFCDC4, 0x85847C)}, (560, 720), 9)
    page = Image.fromarray(frame(picture, rng, 2)).convert('RGBA')
    page.alpha_composite(guard, (-40, 60))
    saved(page.convert('RGB'), f'{out}/title.png')

    violet = {STONE: (0xD9D6CF, 0x8E7A9A, 0x3A2350), DARK: (0x4A3358, 0x2D1B3C, 0x170C22), FLOOR: (0xC9C8B8, 0xA9A894, 0x54406A), WOOD: (0x7D6B8C, 0x59436C, 0x2B1A3B), DOOR: (0xB5494E, 0x8C343C, 0x4C1C2C), LIT: (0xF4F3EC, 0xF4F3EC, 0xE9E8DE)}
    picture, _, _ = paint(village(), (48, 17, 1), (-0.05, -0.16, 1), 66, (-0.75, 0.62, -0.5), violet, (0x7E7E72, 0xA3A294), glow=(LIT,))
    saved(frame(picture, rng, 2), f'{out}/settings.png')

    red = {STONE: (0x7E6A66, 0x57403F, 0x2B1A1B), DARK: (0x3C2526, 0x281617, 0x140A0B), FLOOR: (0x8A4A40, 0x5E2D29, 0x2F1516), RAIL: (0x9B8B84, 0x6E5B57, 0x382625), LIT: (0xE2474B, 0xC4363C, 0xA82A32)}
    picture, _, _ = paint(fortress(), (39.6, 37.2, 1), (-0.22, -0.20, 1), 72, (0.6, 0.9, -0.45), red, (0x2A1214, 0x5A1C20), glow=(LIT,))
    saved(frame(picture, rng, 2), f'{out}/worlds.png')

    # Over the world: grey, dots that thicken towards the edges, and the same wet edges. All of it can be seen through.
    h, w = H * 2, W * 2
    ys, xs = np.mgrid[0:h, 0:w]
    rim = np.clip(np.hypot((xs - w / 2) / (w / 2), (ys - h / 2) / (h / 2)) - 0.30, 0, 1.2) / 1.2
    veil = np.zeros((h, w, 4), np.uint8)
    veil[..., :3] = rgb(0x2E2E2C); veil[..., 3] = (96 + 90 * rim).astype(np.uint8)
    dots = halftone(np.clip(rim * 0.62, 0, 0.6), 11)
    veil[dots] = (10, 10, 10, 170)
    wet = drips((w, h), rng, 50, h * 0.06) | drips((w, h), rng, 10, h * 0.015, top=False) | splatter((w, h), [(w * 0.07, h * 1.0, h * 0.17), (w * 0.97, h * 0.97, h * 0.15), (w * 0.02, h * 0.02, h * 0.07)], rng) | scratches((w, h), rng, 12, (w * 0.36, h * 0.89, w * 0.74, h * 0.96))
    veil[wet] = (8, 8, 9, 245)
    image = Image.fromarray(veil).resize((W, H), Image.LANCZOS).quantize(96, method=Image.Quantize.FASTOCTREE)
    os.makedirs(out, exist_ok=True); image.save(f'{out}/paused.png', optimize=True); smooth(f'{out}/paused.png'); print('paused', os.path.getsize(f'{out}/paused.png') // 1024, 'KiB')


if __name__ == '__main__': main(sys.argv[1])
