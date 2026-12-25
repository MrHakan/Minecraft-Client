"""The pictures behind the menus of the CYBERPUNK 2077 style: a city of blocks at night, and a dark ground with fine red lines."""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'redacted'))
from scenes import World, cast, hashed  # noqa: E402

W, H, FINE = 1280, 720, 2
STREET, KERB, WALL, GLASS, STEEL, PIPE, FIGURE = range(1, 8)
# From here on a block is a light of its own, and says what colour it has.
CYAN, RED, PINK, YELLOW, GREEN, ORANGE, WARM, COLD, AMBER, WHITE = range(20, 30)
LIGHTS = {CYAN: (0.30, 0.95, 1.0), RED: (1.0, 0.20, 0.22), PINK: (1.0, 0.22, 0.66), YELLOW: (1.0, 0.86, 0.16), GREEN: (0.22, 1.0, 0.62), ORANGE: (1.0, 0.50, 0.14), WARM: (1.0, 0.72, 0.42), COLD: (0.52, 0.80, 1.0), AMBER: (1.0, 0.58, 0.24), WHITE: (0.94, 0.97, 1.0)}
LOUD = (CYAN, RED, PINK, YELLOW, GREEN, ORANGE, WHITE)

# Signs of nobody's: a pickaxe, a sword, a flask, an arrow, a heart, a wave, and letters of no alphabet.
SIGNS = {
    'pick': ('.#####..', '#....##.', '....###.', '...##.##', '..##...#', '.##....#', '##......'),
    'sword': ('......###', '.....###.', '....###..', '#..###...', '#####....', '.###.....', '.####....', '##..##...'),
    'flask': ('..####..', '...##...', '...##...', '..#..#..', '.######.', '.######.', '..####..'),
    'arrow': ('...#...', '..###..', '.#####.', '...#...', '...#...', '...#...'),
    'heart': ('.##.##.', '#######', '#######', '.#####.', '..###..', '...#...'),
    'wave': ('##...##.', '.##.##..', '..###...', '........', '##...##.', '.##.##..', '..###...'),
}
GLYPHS = (('###', '#..', '###', '..#', '###'), ('#.#', '###', '.#.', '###', '#.#'), ('###', '.#.', '###', '#.#', '#.#'), ('#..', '###', '#.#', '.##', '#..'), ('.#.', '###', '.#.', '#.#', '###'), ('##.', '.#.', '###', '#..', '###'), ('#.#', '#.#', '###', '.#.', '##.'))


def city(rng):
    """A street that runs away between towers. Across is x, up is y, and z leads into the picture."""
    world = World(190, 190, 300); b = world.blocks; middle = 95
    world.box(0, 0, 0, 189, 3, 299, STREET)
    for side in (-1, 1): world.box(middle + side * 17, 4, 0, middle + side * 24, 4, 299, KERB)
    for z in range(0, 300, 14): world.box(middle, 3, z, middle, 3, z + 6, AMBER)

    def tower(x0, x1, z0, z1, tall, skin):
        """@param skin how its windows lie: in rows, in columns, or as bands of light"""
        world.box(x0, 4, z0, x1, tall, z1, WALL if rng.random() < 0.6 else STEEL)
        light = WARM if rng.random() < 0.5 else COLD if rng.random() < 0.6 else AMBER; share = rng.uniform(0.14, 0.36)
        for y in range(8, tall - 2):
            floor = rng.random() < 0.1
            for side in ('near', 'left', 'right'):
                wide = range(x0 + 1, x1) if side == 'near' else range(z0 + 1, z1)
                for a in wide:
                    if skin == 0 and (y % 4 in (0, 1) or a % 3 == 0): continue
                    if skin == 1 and (a % 4 < 2 or y % 7 == 0): continue
                    if skin == 2 and y % 6 > 1: continue
                    on = (floor and skin != 1) or rng.random() < share * (1.7 if skin == 2 else 1); kind = light if on else GLASS
                    if side == 'near': b[a, y, z0] = kind
                    elif side == 'left' and x0 > middle: b[x0, y, a] = kind
                    elif side == 'right' and x1 < middle: b[x1, y, a] = kind
        # what stands about on a roof
        for _ in range(4): px, pz, s = rng.integers(x0, max(x0 + 1, x1 - 4)), rng.integers(z0, max(z0 + 1, z1 - 4)), rng.integers(2, 5); world.box(px, tall + 1, pz, px + s, tall + s, pz + s, STEEL)
        if rng.random() < 0.6: px, pz, up = (x0 + x1) // 2, (z0 + z1) // 2, rng.integers(8, 22); world.box(px, tall, pz, px, min(188, tall + up), pz, STEEL); b[px, min(188, tall + up), pz] = RED
        # an edge of light round the top of some of them
        if rng.random() < 0.35: colour = rng.choice([CYAN, PINK, RED]); world.box(x0, tall, z0, x1, tall, z0, colour); world.box(x0 if x0 > middle else x1, tall, z0, x0 if x0 > middle else x1, tall, z1, colour)

    # near the front both sides are low, so that there is something to be seen over them
    for side in (-1, 1):
        world.box(middle + side * 25, 4, 22, middle + side * 70, 21 if side < 0 else 31, 50, WALL); near = middle + side * 25
        for y in range(8, 18, 5):
            for z in range(24, 49):
                if z % 5 > 1: world.box(near, y, z, near, y + 2, z, (WARM if side < 0 else COLD) if rng.random() < 0.55 else GLASS)
    tower(24, 70, 56, 84, 96, 0); tower(120, 166, 56, 82, 104, 1)
    for side in (-1, 1):
        z = 88
        while z < 290:
            deep, wide = rng.integers(16, 30), rng.integers(20, 34); near = middle + side * (25 + rng.integers(0, 4)); far = near + side * wide
            tall = int(np.clip(rng.normal(62 + z * 0.26, 20), 40, 160)); tower(min(near, far), max(near, far), z, min(299, z + deep), tall, int(rng.integers(0, 3))); z += deep + rng.integers(1, 7)
        z = 92
        while z < 290: x = middle + side * rng.integers(62, 84); s = rng.integers(14, 26); tower(max(0, x - s // 2), min(189, x + s // 2), z, min(299, z + s), int(np.clip(rng.normal(104 + z * 0.2, 26), 60, 182)), int(rng.integers(0, 3))); z += s + rng.integers(3, 12)
    # one that is taller than all others at the end of the street
    tower(82, 108, 262, 290, 176, 2); world.box(94, 176, 270, 96, 188, 272, STEEL)

    def sign(rows, x, y, z, colour, scale=1):
        for j, row in enumerate(rows):
            for i, spot in enumerate(row):
                if spot == '#': world.box(x + i * scale, y + (len(rows) - 1 - j) * scale, z, x + (i + 1) * scale - 1, y + (len(rows) - j) * scale - 1, z, colour)

    def board(x, y, z, wide, tall, rim):
        """A dark board with a tube of light round it, or without."""
        world.box(x, y, z, x + wide - 1, y + tall - 1, z + 1, STEEL)
        if rim: world.box(x, y, z, x + wide - 1, y, z, rim); world.box(x, y + tall - 1, z, x + wide - 1, y + tall - 1, z, rim); world.box(x, y, z, x, y + tall - 1, z, rim); world.box(x + wide - 1, y, z, x + wide - 1, y + tall - 1, z, rim)

    def upright(x, y, z, colour, count, rim=None, scale=1):
        """A sign that hangs out over the pavement, to be read from the top down."""
        board(x, y, z, 7 * scale, (count * 6 + 3) * scale, rim)
        for n, g in enumerate(rng.permutation(len(GLYPHS))[:count]): sign(GLYPHS[g], x + 2 * scale, y + (count * 6 + 3 - 2 - (n + 1) * 6 + 1) * scale, z, colour, scale)

    left, right = middle - 24, middle + 24
    board(47, 29, 54, 22, 20, CYAN); sign(SIGNS['pick'], 50, 32, 54, YELLOW, 2)
    board(122, 48, 54, 24, 22, RED); sign(SIGNS['sword'], 125, 51, 54, CYAN, 2)
    upright(152, 40, 54, YELLOW, 3)
    upright(left + 1, 46, 88, RED, 4, YELLOW); upright(right - 7, 40, 92, CYAN, 5, RED); upright(left, 20, 104, YELLOW, 3); upright(right - 7, 16, 112, RED, 3); upright(left, 44, 138, CYAN, 5, RED); upright(right - 7, 52, 146, ORANGE, 4, CYAN); upright(left + 1, 18, 160, PINK, 3)
    board(left - 22, 100, 104, 16, 16, None); sign(SIGNS['heart'], left - 21, 102, 104, PINK, 2)
    # screens along the house fronts, lamps, and bridges from one side to the other
    for side, z, y, wide, tall, colour in ((-1, 60, 40, 18, 12, CYAN), (1, 60, 44, 18, 12, ORANGE), (-1, 118, 46, 20, 12, RED), (1, 128, 34, 18, 9, YELLOW)):
        x = middle + side * 24
        for i in range(wide):
            for j in range(tall): b[x, y + j, z + i] = colour if (i * 7 + j * j * 3 + i // 4) % 5 < 3 else STEEL
    for z in range(34, 290, 26):
        for side in (-1, 1): x = middle + side * 18; world.box(x, 5, z, x, 19, z, STEEL); world.box(x, 20, z, x - side * 4, 20, z, STEEL); world.box(x - side, 19, z, x - side * 4, 19, z, AMBER if z % 52 else COLD)
    for z, y in ((112, 40), (186, 58)): world.box(middle - 26, y, z, middle + 26, y + 5, z + 6, STEEL); world.box(middle - 26, y + 2, z - 1, middle + 26, y + 3, z - 1, COLD); world.box(middle - 26, y, z - 1, middle + 26, y, z - 1, RED)
    for y, z in ((38, 58), (31, 84), (47, 90)): world.box(middle - 26, y, z, middle + 26, y, z, PIPE)
    # what drives and what flies
    for x, z, toward in ((86, 40, 0), (87, 70, 0), (85, 118, 0), (102, 56, 1), (103, 98, 1), (101, 150, 1)):
        world.box(x, 4, z, x + 5, 6, z + 9, STEEL); world.box(x + 1, 7, z + 2, x + 4, 8, z + 6, GLASS)
        for i in (0, 5): b[x + i, 5, z] = RED if toward else WHITE
    for x, y, z, colour in ((60, 92, 120, RED), (124, 116, 150, CYAN), (84, 128, 200, WHITE), (134, 88, 92, RED), (48, 112, 96, CYAN)): world.box(x, y, z, x + 7, y + 2, z + 4, STEEL); world.box(x, y, z - 1, x + 1, y, z - 1, colour); world.box(x + 6, y, z - 1, x + 7, y, z - 1, colour)
    # the edges of the two roofs, and somebody on one of them who looks at all this
    for x0, x1, y in ((24, 70, 22), (120, 166, 32)): world.box(x0, y, 22, x1, y, 22, STEEL); world.box(x0, y, 50, x1, y + 1, 50, STEEL); world.box(x1 if x1 < 95 else x0, y, 22, x1 if x1 < 95 else x0, y + 1, 50, STEEL)
    figure(world, 124, 32, 40)
    for x, z, s in ((50, 44, 4), (140, 40, 5), (134, 30, 3)): world.box(x, 20, z, x + s, (21 if x < 95 else 31) + s, z + s, STEEL)
    return world


def figure(world, x, y, z):
    """Somebody of blocks, seen from behind: boots, legs, a coat with a light down its back, a head."""
    for leg in (0, 2): world.box(x + leg, y, z, x + leg, y + 3, z, FIGURE)
    world.box(x, y + 4, z, x + 2, y + 8, z, FIGURE); world.box(x - 1, y + 4, z, x - 1, y + 8, z, FIGURE); world.box(x + 3, y + 4, z, x + 3, y + 8, z, FIGURE); world.box(x, y + 9, z, x + 2, y + 11, z, FIGURE)
    world.box(x + 1, y + 5, z - 1, x + 1, y + 7, z - 1, CYAN)


def glow(image, radius):
    small = Image.fromarray(np.clip(image * 255, 0, 255).astype(np.uint8)); w, h = small.size; k = max(1, int(radius // 4))
    return np.array(small.resize((w // k, h // k), Image.BOX).filter(ImageFilter.GaussianBlur(radius / k)).resize((w, h), Image.BICUBIC)) / 255


def waves(shape, scale, rng, octaves=4):
    h, w = shape; out = np.zeros(shape); size = 1.0
    for i in range(octaves):
        n = rng.random((max(2, int(h / scale * 2 ** i)) + 2, max(2, int(w / scale * 2 ** i)) + 2)); out += size * np.array(Image.fromarray((n * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255; size *= 0.5
    return out / (2 - 0.5 ** (octaves - 1))


def render():
    rng = np.random.default_rng(77); world = city(rng); w, h = W * FINE, H * FINE; eye = (95.5, 42.0, 4.0)
    kind, face, far, where, cell = cast(world, eye, (0.0, 0.10, 1), 58, w, h, 420)
    ys, xs = np.mgrid[0:h, 0:w]; u, v = xs / w, ys / h; depth = np.where(np.isfinite(far), far, 420); high = where[..., 1]
    # haze: the red of the lamps where the street is, teal higher up, hardly any at the top
    low = np.clip(1 - v / 0.62, 0, 1); haze = np.stack([0.34 - 0.30 * low, 0.13 + 0.06 * low, 0.15 + 0.06 * low], -1) * (0.62 + 0.55 * np.exp(-((u - 0.5) / 0.22) ** 2))[..., None]
    base = np.zeros((h, w, 3)); shade = np.where(face == 3, 1.0, np.where(face // 2 == 0, 0.72, 0.52))[..., None] * (0.74 + 0.5 * hashed(cell, 5))[..., None]
    for number, colour in ((STREET, (26, 22, 34)), (KERB, (44, 38, 52)), (WALL, (38, 34, 50)), (GLASS, (18, 26, 40)), (STEEL, (24, 23, 34)), (PIPE, (10, 9, 14)), (FIGURE, (5, 5, 9))): base[kind == number] = np.array(colour) / 255
    # the colours of the street lie on the walls beside it
    near = np.exp(-np.clip(high - 4, 0, 200) / 34); swing = np.sin(where[..., 2] / 19); wash = np.stack([0.95 - 0.35 * swing, 0.48 + 0.16 * swing, 0.46 + 0.36 * swing], -1)
    lit = base * shade * (0.62 + 2.3 * near[..., None] * wash)
    shine = np.zeros((h, w, 3)); part = where - np.floor(where); vary = (0.55 + 0.6 * hashed(cell, 9))[..., None]
    for number, colour in LIGHTS.items():
        spot = kind == number; loud = number in LOUD; shine[spot] = np.array(colour) * (vary[spot] * 0.62 if not loud else 0.84 + 0.10 * vary[spot])
    blocks = (np.minimum(part[..., 0], 1 - part[..., 0]) < 0.06) | (np.minimum(part[..., 1], 1 - part[..., 1]) < 0.06); shine[blocks & (depth < 60)] *= 0.72; lit[blocks & (depth < 60)] *= 0.86
    mist = (1 - np.exp(-(depth / 185) ** 1.7)) * np.exp(-np.clip(high - 60, 0, 200) / 170); mist = np.where(kind == 0, 1, mist)[..., None]
    sky = np.stack([0.022 + 0.24 * np.exp(-low * 4.5), 0.034 + 0.12 * np.exp(-low * 3.2), 0.066 + 0.13 * np.exp(-low * 2.8)], -1)
    clouds = waves((h // 4, w // 4), 70, rng); clouds = np.array(Image.fromarray((clouds * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255; sky = sky * (0.62 + 0.8 * clouds)[..., None]
    haze = np.where((kind == 0)[..., None], sky, haze); out = lit * (1 - mist) + haze * mist + shine * (1 - mist * 0.72)
    bright = shine * (1 - mist * 0.6); out += glow(bright, 4 * FINE) * 0.34 + glow(bright, 16 * FINE) * 0.50 + glow(bright, 60 * FINE) * 0.80
    # rain has fallen: the street gives back what is over it, drawn out and broken up
    wet = kind == STREET; edge = np.where(wet.any(0), wet.argmax(0), h); mirror = np.clip(2 * int(np.median(edge[int(w * .42):int(w * .58)])) - ys, 0, h - 1); drawn = np.array(Image.fromarray((np.clip(out, 0, 1) * 255).astype(np.uint8)).resize((w, h // 10), Image.BOX).resize((w, h), Image.BICUBIC)) / 255
    ripple = waves((h, w // 8), 26, rng, 3); ripple = np.array(Image.fromarray((ripple * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255
    out[wet] = (out + drawn[mirror, xs] * (0.25 + 1.0 * np.clip(ripple - 0.3, 0, 1))[..., None])[wet]
    # rain, and a few sparks of light in it
    drops = np.random.default_rng(4); streak = Image.new('L', (w, h), 0); pen = ImageDraw.Draw(streak)
    for _ in range(900): x, y, long = drops.integers(0, w), drops.integers(0, h), drops.uniform(10, 46) * FINE / 2; pen.line((x, y, x - long * 0.12, y + long), fill=int(drops.uniform(18, 70)), width=1)
    out += np.array(streak)[..., None] / 255 * np.array((0.55, 0.62, 0.8))
    # what is too bright keeps its colour and only goes a little towards white
    most = np.maximum(out.max(-1, keepdims=True), 1e-6); full = 1 - np.exp(-most * 1.5); white = np.clip(most - 1.05, 0, 0.5) * 0.5
    return (out / most * (1 - white) + white) * full * 1.12, u, v


def ground(u, v):
    """Dark maroon above, dark navy below, as every menu of that game has it."""
    stops = np.array([0, 0.10, 0.26, 0.50, 0.75, 1.0]); red, green, blue = (np.interp(v, stops, c) for c in ((58, 54, 32, 12, 7, 8), (20, 20, 13, 10, 11, 13), (29, 28, 24, 18, 19, 26)))
    side = 1 - 0.34 * np.clip(np.abs(u - 0.5) * 2 - 0.45, 0, 1); return np.stack([red, green, blue], -1) / 255 * side[..., None]


def marks(rng, w, h, strong=1.0):
    """Fine red lines, rows of dashes and bars along the edges: what a machine would write there for itself."""
    k = 2; page = Image.new('L', (w * k, h * k), 0); d = ImageDraw.Draw(page)
    def tone(a): return int(255 * a * strong)
    def rule(x0, y0, x1, y1, a, t=1): d.line((x0 * k, y0 * k, x1 * k, y1 * k), fill=tone(a), width=int(t * k))
    def dashes(x, y, rows, long, a, pitch=5):
        for i in range(rows):
            at = x; end = x + long * rng.uniform(0.35, 1)
            while at < end: s = rng.uniform(2, 11); d.rectangle((at * k, (y + i * pitch) * k, min(at + s, end) * k, (y + i * pitch + 1.6) * k), fill=tone(a * rng.uniform(0.6, 1))); at += s + rng.choice([2, 2, 6])
    def bars(x, y, long, tall, a):
        at = x
        while at < x + long: s = rng.uniform(1, 5); d.rectangle((at * k, y * k, (at + s) * k, (y + tall) * k), fill=tone(a)); at += s + rng.uniform(1.5, 4)
    rule(38, 46, w - 38, 46, 0.42); rule(38, 46, 38, 60, 0.42); rule(w - 38, 46, w - 38, 60, 0.42); rule(w / 2 - 70, 47.5, w / 2 + 70, 47.5, 0.6, 3)
    dashes(48, 18, 3, 74, 0.42); d.rectangle((150 * k, 20 * k, 224 * k, 25 * k), fill=tone(0.5)); dashes(w - 170, 18, 3, 120, 0.32)
    rule(38, h - 44, w * 0.30, h - 44, 0.34); rule(w * 0.70, h - 44, w - 38, h - 44, 0.34); bars(48, h - 34, 62, 11, 0.40); dashes(120, h - 34, 3, 90, 0.34); dashes(w - 250, h - 34, 3, 84, 0.30); d.rectangle(((w - 150) * k, (h - 36) * k, (w - 48) * k, (h - 22) * k), outline=tone(0.36), width=k); dashes(w - 144, h - 31, 1, 84, 0.42)
    for x in (16, w - 16):
        rule(x, 90, x, h - 90, 0.20)
        for y in range(90, h - 88, 18): rule(x - (5 if x < w / 2 else -5), y, x, y, 0.34 if (y - 90) % 90 == 0 else 0.18)
    for y in (150, 330, 520): dashes(24, y, 4, 26, 0.22, 4); dashes(w - 52, y + 40, 4, 26, 0.22, 4)
    return np.array(page.resize((w, h), Image.BOX)) / 255


def circuit(rng, w, h):
    """Lines that run straight, bend by half a right angle and end in a dot."""
    page = Image.new('L', (w, h), 0); d = ImageDraw.Draw(page)
    for _ in range(46):
        x, y = rng.integers(0, w // 16) * 16, rng.integers(0, h // 16) * 16; heading = rng.integers(0, 4) * 2; d.ellipse((x - 3, y - 3, x + 3, y + 3), outline=150)
        for _ in range(rng.integers(2, 5)): long = rng.integers(2, 9) * 16; a = heading * np.pi / 4; nx, ny = x + np.cos(a) * long, y + np.sin(a) * long; d.line((x, y, nx, ny), fill=110, width=1); x, y = nx, ny; heading += rng.choice([-1, 1])
        d.rectangle((x - 2, y - 2, x + 2, y + 2), fill=170)
    return np.array(page) / 255


def skyline(rng, w, h, foot, tallest, least):
    """The outline of a town, each house as high as it likes to be, and the windows that are lit in it."""
    line = np.zeros(w); windows = np.zeros((h, w)); x = 0
    while x < w:
        wide = int(rng.integers(3, 10)) * 8; tall = int(rng.uniform(least, tallest) * (0.45 + 0.75 * abs(x / w - 0.5) * 2)) // 8 * 8; line[x:x + wide] = tall
        if rng.random() < 0.4: s = wide // 3 // 8 * 8; line[x + s:x + s + 8] += 24
        for a in range(x + 4, min(w - 4, x + wide - 4), 8):
            for c in range(8, tall - 4, 12):
                if rng.random() < 0.13: windows[h - foot - tall + c:h - foot - tall + c + 4, a:a + 4] = rng.uniform(0.4, 1)
        x += wide
    ys = np.mgrid[0:h, 0:w][0]; inside = ys > h - foot - line[None, :]
    rim = inside & ~(np.roll(inside, 1, 0) & np.roll(inside, 1, 1) & np.roll(inside, -1, 1)); return inside, rim, windows * inside


def smooth(path):
    with open(path + '.mcmeta', 'w') as file: file.write('{"texture": {"blur": true, "clamp": true}}')


def saved(picture, path):
    """In full colour, with a fine pattern in place of the steps that a dark gradient would show."""
    tile = (np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) + 0.5) / 16 - 0.5; h, w = picture.shape[:2]
    image = Image.fromarray(np.clip(np.clip(picture, 0, 1) * 255 + np.tile(tile, (h // 4 + 1, w // 4 + 1))[:h, :w, None], 0, 255).round().astype(np.uint8))
    if image.size != (W, H): image = image.resize((W, H), Image.LANCZOS)
    os.makedirs(os.path.dirname(path), exist_ok=True); image.save(path, optimize=True); smooth(path); print(path, os.path.getsize(path) // 1024, 'KiB')


def main(root, only=''):
    out = f'{root}/assets/agalarhack/textures/cyberpunk'; ys, xs = np.mgrid[0:H, 0:W]; u, v = xs / W, ys / H; red = np.array((1.0, 0.36, 0.34)); cyan = np.array((0.36, 0.96, 1.0))
    if only in ('', 'title'):
        view, fu, fv = render(); corner = 1 - 0.36 * np.clip(np.hypot((fu - 0.5) * 1.15, (fv - 0.5) * 1.0) - 0.40, 0, 1) / 0.5
        saved(view * corner[..., None], f'{out}/title.png')
    if only in ('', 'menus'):
        rng = np.random.default_rng(12); page = ground(u, v); lines = marks(rng, W, H); inside, rim, windows = skyline(rng, W, H, 0, 330, 70); back, backrim, _ = skyline(rng, W, H, 30, 430, 150)
        foot = np.clip((v - 0.30) / 0.7, 0, 1)
        town = page + (back * 0.030 + backrim * 0.11)[..., None] * red * foot[..., None]; town = np.where(inside[..., None], town * 0.70 + np.array((9, 7, 14)) / 255 * 0.3, town) + rim[..., None] * red * 0.30 * foot[..., None] + windows[..., None] * cyan * 0.24 * foot[..., None]
        saved(town + lines[..., None] * red * 0.62, f'{out}/worlds.png')
        traces = circuit(np.random.default_rng(31), W, H) * (0.25 + 0.75 * np.clip(np.abs(u - 0.5) * 2.4 - 0.2, 0, 1)); saved(page + lines[..., None] * red * 0.62 + traces[..., None] * red * 0.16, f'{out}/settings.png')
        # over the world: the same ground, thinner in the middle, and nothing written so large that it would lie over a slot
        w, h = W // 2, H // 2; yy, xx = np.mgrid[0:h, 0:w]; uu, vv = xx / w, yy / h; shade = ground(uu, vv); rim = np.clip(np.hypot((uu - 0.5) * 1.2, (vv - 0.5) * 1.1) - 0.20, 0, 1); fine = np.array(Image.fromarray((marks(np.random.default_rng(12), W, H) * 255).astype(np.uint8)).resize((w, h), Image.BOX)) / 255
        veil = np.zeros((h, w, 4)); veil[..., :3] = shade * (1 - fine[..., None]) + fine[..., None] * (red * 0.8 + 0.0); veil[..., 3] = np.maximum(np.clip(0.82 + 0.26 * rim, 0, 0.96), fine); path = f'{out}/paused.png'; Image.fromarray((veil * 255).round().clip(0, 255).astype(np.uint8), 'RGBA').save(path, optimize=True); smooth(path); print(path, os.path.getsize(path) // 1024, 'KiB')


if __name__ == '__main__': main(*sys.argv[1:])
