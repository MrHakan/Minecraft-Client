"""Cuts the pieces of the REDACTED style: tape, paper, boards, bars, and the small signs of the HUD.

Sizes are those the game asks for, times four. Everything is drawn four times as large again and
scaled down, so that a torn edge is torn and not a staircase.
"""
import json, os, sys, zlib
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

UP, OVER = 4, 4
INK, NIGHT, PAPER, SHADE, WHITE, RED, YELLOW, GREY, CYAN, GREEN, ORANGE = (
    (10, 10, 11), (24, 24, 25), (185, 187, 172), (150, 152, 138), (244, 243, 236), (224, 66, 72), (248, 211, 26), (92, 92, 94), (52, 190, 222), (92, 214, 62), (222, 142, 58))


def seeded(name): return np.random.default_rng(zlib.crc32(name.encode()))


class Sheet:
    """One sprite, in the game's own pixels."""
    def __init__(self, name, w, h):
        self.name, self.w, self.h, self.rng = name, w, h, seeded(name)
        self.f = UP * OVER
        self.image = Image.new('RGBA', (w * self.f, h * self.f), (0, 0, 0, 0))

    def layer(self): return Image.new('RGBA', self.image.size, (0, 0, 0, 0))

    def poly(self, points, colour, alpha=255):
        layer = self.layer(); ImageDraw.Draw(layer).polygon([(x * self.f, y * self.f) for x, y in points], fill=(*colour, alpha)); self.image.alpha_composite(layer); return self

    def rough(self, x0, y0, x1, y1, slant=(0, 0), wobble=0.35, step=5):
        """The outline of a strip somebody tore off: straight on the whole, and never quite."""
        r = self.rng; points = []
        def edge(ax, ay, bx, by, out):
            n = max(2, int(max(abs(bx - ax), abs(by - ay)) / step)); walk = 0
            for i in range(n):
                t = i / n; walk = walk * 0.6 + r.normal(0, wobble * 0.6)
                points.append((ax + (bx - ax) * t + out[0] * walk, ay + (by - ay) * t + out[1] * walk))
        edge(x0 + max(0, slant[0]), y0, x1 - max(0, -slant[1]), y0, (0, 1)); edge(x1 - max(0, -slant[1]), y0, x1 - max(0, slant[1]), y1, (0.7, 0))
        edge(x1 - max(0, slant[1]), y1, x0 + max(0, -slant[0]), y1, (0, 1)); edge(x0 + max(0, -slant[0]), y1, x0 + max(0, slant[0]), y0, (0.7, 0))
        return points

    def streaks(self, count, colour, alpha, area=None, thick=0.35):
        """Creases and brush marks, only where something has been painted already."""
        r = self.rng; x0, y0, x1, y1 = area or (0, 0, self.w, self.h); layer = self.layer(); draw = ImageDraw.Draw(layer)
        for _ in range(count):
            x, y = r.uniform(x0, x1), r.uniform(y0, y1); length = r.exponential((x1 - x0) * 0.18) + 2; drop = r.normal(0, 0.35)
            draw.line((x * self.f, y * self.f, (x + length) * self.f, (y + drop) * self.f), fill=(*colour, int(alpha * r.uniform(0.3, 1))), width=max(1, int(self.f * thick * r.uniform(0.3, 1.2))))
        body = np.array(self.image.getchannel('A')); marks = np.array(layer); marks[..., 3] = np.minimum(marks[..., 3], body)
        self.image.alpha_composite(Image.fromarray(marks)); return self

    def grain(self, amount, dots=0.0):
        """Paper is not one colour."""
        a = np.array(self.image).astype(float); h, w = a.shape[:2]
        coarse = np.array(Image.fromarray((self.rng.random((max(2, h // 40), max(2, w // 40))) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)) / 255 - 0.5
        fine = np.repeat(np.repeat(self.rng.random((h // OVER + 1, w // OVER + 1)), OVER, 0), OVER, 1)[:h, :w] - 0.5
        a[..., :3] += (coarse * 1.5 + fine)[..., None] * amount
        self.image = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)); return self

    def done(self): return self.image.resize((self.w * UP, self.h * UP), Image.LANCZOS)


class Folder:
    """Where pictures go. @param soft keeps every shade, for pictures that are made of nothing else."""
    def __init__(self, root, soft=False): self.root, self.soft, self.count, self.bytes = root, soft, 0, 0

    def put(self, path, sheet, scaling=None, colours=None):
        image = sheet.done() if isinstance(sheet, Sheet) else sheet
        file = os.path.join(self.root, path + '.png'); os.makedirs(os.path.dirname(file), exist_ok=True)
        colours = None if self.soft else colours or (64 if image.width * image.height > 4096 else None)
        if colours: image = image.quantize(colours, method=Image.Quantize.FASTOCTREE)
        image.save(file, optimize=True); self.count += 1; self.bytes += os.path.getsize(file)
        if scaling:
            w, h, border = scaling
            if not isinstance(border, int): border = dict(zip(('left', 'top', 'right', 'bottom'), border))
            json.dump({'gui': {'scaling': {'type': 'nine_slice', 'width': w, 'height': h, 'border': border, 'stretch_inner': True}}}, open(file + '.mcmeta', 'w'))
        elif os.path.exists(file + '.mcmeta'): os.remove(file + '.mcmeta')


def tape(name, w, h, colour, slant=(4, -3), marks=None, inset=0.6, count=16):
    s = Sheet(name, w, h); s.poly(s.rough(inset, inset, w - inset, h - inset, slant), colour)
    light = sum(colour) > 380
    s.streaks(count, (0, 0, 0) if light else (255, 255, 255), 26 if light else 34, thick=0.3)
    s.streaks(count // 3, (0, 0, 0), 40 if light else 120, thick=0.9)
    if marks == 'nib': s.poly([(w - 9, inset), (w - 3, inset), (w - 7, h * 0.45)], (0, 0, 0) if light else (52, 52, 54), 90)
    return s


def board(name, w, h, colour=INK, rim=None):
    """Two or three sheets of black card on top of each other, none of them straight."""
    s = Sheet(name, w, h)
    s.poly(s.rough(0.4, 2.2, w - 1.6, h - 0.8, (1.2, 1.6), 0.4), NIGHT if rim is None else rim)
    s.poly(s.rough(1.8, 0.6, w - 0.4, h - 2.0, (0.8, -1.2), 0.4), colour)
    return s.streaks(26, (255, 255, 255), 20, thick=0.3)


def paper(name, w, h, colour=PAPER, edge=INK, thick=1.3):
    s = Sheet(name, w, h); s.poly(s.rough(0.3, 0.3, w - 0.3, h - 0.3, (0, 0), 0.5, 3), edge)
    s.poly(s.rough(thick, thick, w - thick, h - thick, (0, 0), 0.45, 3), colour)
    return s.streaks(10, (60, 60, 50), 26, thick=0.4).grain(9)


def plus(s, colour, half=False, core=None):
    c = 4.5; a, b = 1.25, 3.35
    pts = [(c - a, c - b), (c + a, c - b), (c + a, c - a), (c + b, c - a), (c + b, c + a), (c + a, c + a), (c + a, c + b), (c - a, c + b), (c - a, c + a), (c - b, c + a), (c - b, c - a), (c - a, c - a)]
    layer = s.layer(); draw = ImageDraw.Draw(layer); jag = s.rng.normal(0, 0.09, (len(pts), 2))
    draw.polygon([((x + j[0]) * s.f, (y + j[1]) * s.f) for (x, y), j in zip(pts, jag)], fill=(*colour, 255))
    if core: draw.rectangle(((c - 0.8) * s.f, (c - 0.8) * s.f, (c + 0.8) * s.f, (c + 0.8) * s.f), fill=(*core, 255))
    if half: layer.paste((0, 0, 0, 0), (int(c * s.f), 0, layer.width, layer.height))
    s.image.alpha_composite(layer); return s


def blot(name, colour=INK, rim=None):
    s = Sheet(name, 9, 9)
    if rim: s.poly(s.rough(0, 0, 9, 9, (0, 0), 0.2, 2), rim); s.poly(s.rough(0.8, 0.8, 8.2, 8.2, (0, 0), 0.2, 2), colour)
    else: s.poly(s.rough(0.2, 0.2, 8.8, 8.8, (0.5, -0.4), 0.22, 2), colour)
    return s


def crate(s, colour, half=False):
    layer = s.layer(); draw = ImageDraw.Draw(layer); f = s.f
    draw.polygon([(1.6 * f, 2.3 * f), (7.5 * f, 2.0 * f), (7.3 * f, 7.0 * f), (1.8 * f, 7.2 * f)], fill=(*colour, 255))
    dark = tuple(int(c * 0.45) for c in colour)
    for x in (3.2, 5.6): draw.rectangle((x * f, 2.0 * f, (x + 0.6) * f, 7.2 * f), fill=(*dark, 255))
    if half: layer.paste((0, 0, 0, 0), (0, 0, int(4.5 * f), layer.height))
    s.image.alpha_composite(layer); return s


def vest(s, colour, half=False):
    layer = s.layer(); draw = ImageDraw.Draw(layer); f = s.f
    draw.polygon([(x * f, y * f) for x, y in ((1.5, 1.7), (3.3, 1.5), (4.5, 2.7), (5.7, 1.5), (7.5, 1.7), (7.2, 4.2), (6.8, 7.4), (2.2, 7.4), (1.8, 4.2))], fill=(*colour, 255))
    draw.line((4.5 * f, 2.7 * f, 4.5 * f, 7.4 * f), fill=(*INK, 255), width=int(0.5 * f)); draw.line((2.2 * f, 5.4 * f, 6.9 * f, 5.4 * f), fill=(*INK, 255), width=int(0.4 * f))
    if half: layer.paste((0, 0, 0, 0), (int(4.5 * f), 0, layer.width, layer.height))
    s.image.alpha_composite(layer); return s


def bubble(s, colour, burst=False):
    layer = s.layer(); draw = ImageDraw.Draw(layer); f = s.f
    if burst:
        for a in range(0, 360, 45): draw.line(((4.5 + 1.8 * np.cos(np.radians(a))) * f, (4.5 + 1.8 * np.sin(np.radians(a))) * f, (4.5 + 3.4 * np.cos(np.radians(a))) * f, (4.5 + 3.4 * np.sin(np.radians(a))) * f), fill=(*colour, 255), width=int(0.6 * f))
    else:
        draw.ellipse((1.6 * f, 1.6 * f, 7.4 * f, 7.4 * f), outline=(*colour, 255), width=int(0.9 * f)); draw.arc((2.9 * f, 2.9 * f, 6.1 * f, 6.1 * f), 190, 270, fill=(*WHITE, 255), width=int(0.6 * f))
    s.image.alpha_composite(layer); return s


def bar(name, w, h, colour, back=False):
    s = Sheet(name, w, h)
    if back: s.poly(s.rough(0.1, 0.2, w - 0.1, h - 0.2, (1.5, -1.0), 0.2), INK)
    else: s.poly(s.rough(1.2, 1.35, w - 1.2, h - 1.35, (0.6, -0.5), 0.12), colour)
    return s


def barcode(rng, w, h):
    s = Sheet('barcode', w, h); x = 0.0
    while x < w:
        t = rng.choice([0.5, 0.5, 1.0, 1.5]); s.poly([(x, 0), (min(w, x + t), 0), (min(w, x + t), h), (x, h)], INK); x += t + rng.choice([0.5, 0.5, 1.0])
    return s


def scratches(name, w, h, slant=(4, -3), count=18):
    """The creases of a dark strip by themselves, to be laid over one of any colour."""
    s = Sheet(name, w, h); s.poly(s.rough(1.4, 1.4, w - 1.4, h - 1.4, slant), (0, 0, 0)); body = np.array(s.image.getchannel('A'))
    s.image = s.layer(); r = s.rng; draw = ImageDraw.Draw(s.image)
    for _ in range(count):
        x, y = r.uniform(0, w), r.uniform(0, h); length = r.exponential(w * 0.16) + 2; drop = r.normal(0, 0.35)
        draw.line((x * s.f, y * s.f, (x + length) * s.f, (y + drop) * s.f), fill=(255, 255, 255, int(46 * r.uniform(0.3, 1))), width=max(1, int(s.f * 0.3 * r.uniform(0.4, 1.3))))
    marks = np.array(s.image); marks[..., 3] = np.minimum(marks[..., 3], body); s.image = Image.fromarray(marks); return s


def sign(name):
    """A sign of the HUD: white, so it can take any colour, with the black edge everything in this style has."""
    s = Sheet('sign ' + name, 16, 16); f = s.f; mask = Image.new('L', s.image.size, 0); draw = ImageDraw.Draw(mask); shade = Image.new('L', s.image.size, 0); dark = ImageDraw.Draw(shade)
    def at(points): return [(x * f, y * f) for x, y in points]
    if name == 'cross':
        a, b, c = 2.1, 5.6, 8.0
        draw.polygon(at([(c - a, c - b), (c + a - 0.2, c - b + 0.2), (c + a, c - a), (c + b, c - a + 0.2), (c + b - 0.2, c + a), (c + a, c + a), (c + a - 0.1, c + b), (c - a, c + b - 0.2), (c - a, c + a), (c - b, c + a), (c - b + 0.2, c - a), (c - a, c - a)]), fill=255)
    elif name == 'vest':
        draw.polygon(at([(2.8, 3.0), (5.8, 2.4), (8, 4.8), (10.2, 2.4), (13.2, 3.0), (12.5, 7.2), (12.0, 13.6), (4.0, 13.6), (3.5, 7.2)]), fill=255)
        dark.line(at([(8, 4.8), (8, 13.6)]), fill=255, width=int(0.7 * f)); dark.line(at([(3.6, 9.2), (12.4, 9.0)]), fill=255, width=int(0.7 * f))
    elif name == 'food':
        draw.polygon(at([(5.2, 8.0), (6.0, 4.2), (9.2, 2.4), (12.6, 3.6), (13.6, 6.8), (11.8, 10.0), (8.0, 10.8)]), fill=255)
        draw.line(at([(6.6, 9.4), (3.4, 12.6)]), fill=255, width=int(1.7 * f))
        for x, y in ((2.6, 11.6), (4.4, 13.4)): draw.ellipse((x * f - 1.3 * f, y * f - 1.3 * f, x * f + 1.3 * f, y * f + 1.3 * f), fill=255)
        dark.line(at([(9.4, 4.6), (11.4, 5.4), (11.8, 7.2)]), fill=255, width=int(0.7 * f)); dark.line(at([(5.4, 8.2), (7.8, 10.6)]), fill=255, width=int(0.6 * f))
    elif name == 'bubble':
        for x, y, r in ((6.2, 9.2, 4.4), (12.0, 4.6, 2.4), (12.4, 11.8, 1.5)): draw.ellipse(((x - r) * f, (y - r) * f, (x + r) * f, (y + r) * f), fill=255); dark.ellipse(((x - r * 0.62) * f, (y - r * 0.62) * f, (x + r * 0.62) * f, (y + r * 0.62) * f), fill=255)
    else:
        draw.ellipse((2.6 * f, 2.2 * f, 13.4 * f, 14.6 * f), fill=255); draw.ellipse((5.8 * f, 5.2 * f, 10.2 * f, 12.4 * f), fill=0); draw.polygon(at([(5.8, 8.8), (10.2, 8.8), (9.6, 15), (6.4, 15)]), fill=0)
    fat = mask.filter(ImageFilter.MaxFilter(2 * int(0.8 * f) + 1))
    out = np.zeros((*np.array(mask).shape, 4), np.uint8); out[..., :3] = INK; out[..., 3] = np.array(fat)
    inside = (np.array(mask) > 127) & ~(np.array(shade) > 127); out[inside, :3] = 255
    s.image = Image.fromarray(out); return s


def own(folder):
    """What the client's own code draws with. All of it is pale, because the code gives it its colour."""
    ends = (200, 20, (10, 4, 10, 4))
    for i, slant in enumerate(((4, -3), (-3, 4), (3, 3))):
        folder.put(f'tape_{i}', tape(f'white{i}', 200, 20, (255, 255, 255), slant), ends, 48)
        folder.put(f'scratches_{i}', scratches(f'scratch{i}', 200, 20, slant), ends, 24)
    s = Sheet('card', 96, 64); s.poly(s.rough(0.5, 0.5, 95.5, 63.5, (0.8, -1.0), 0.4), (255, 255, 255)); folder.put('card', s.streaks(20, (0, 0, 0), 22, thick=0.3), (96, 64, 8), 48)
    folder.put('paper', paper('paper', 96, 64, (250, 250, 250)), (96, 64, 8), 96)
    folder.put('label', paper('label', 60, 34, WHITE, WHITE, 0.4), (60, 34, 4), 64)
    s = Sheet('slot', 26, 26); s.poly(s.rough(0.5, 0.5, 25.5, 25.5, (1.4, -1.2), 0.45, 4), (255, 255, 255)); folder.put('slot', s.streaks(7, (0, 0, 0), 24, thick=0.3), None, 32)
    for name in ('cross', 'vest', 'food', 'bubble', 'hoof'): folder.put('sign_' + name, sign(name), None, 24)
    folder.put('barcode', barcode(seeded('barcode'), 46, 8), None, 8)


def theirs(folder):
    """What replaces the game's own."""
    w = 'widget/'; ends = (200, 20, (10, 4, 10, 4))
    folder.put(w + 'button', tape('b', 200, 20, INK, (4, -3), 'nib'), ends)
    folder.put(w + 'button_highlighted', tape('bh', 200, 20, WHITE, (4, -3)), ends)
    folder.put(w + 'button_disabled', tape('bd', 200, 20, (46, 46, 47), (4, -3)), ends)
    for name in ('realms_button', 'realms_button_highlighted', 'realms_button_disabled'):
        folder.put(w + name, tape(name, 200, 20, WHITE if name.endswith('ed') and 'high' in name else (46, 46, 47) if 'dis' in name else INK), ends)
    folder.put(w + 'slider', tape('s', 200, 20, INK, (3, 3)), ends); folder.put(w + 'slider_highlighted', tape('sh', 200, 20, NIGHT, (3, 3)), ends)
    for name, colour in (('slider_handle', RED), ('slider_handle_highlighted', WHITE)):
        s = Sheet(name, 8, 20); s.poly(s.rough(2.2, 1.0, 5.8, 19.0, (0.8, 0.8), 0.15), colour); folder.put(w + name, s, (8, 20, (3, 3, 3, 3)))
    for name, line in (('text_field', GREY), ('text_field_highlighted', WHITE)):
        s = tape(name, 200, 20, INK, (0, -3), inset=0.4); s.poly([(0.4, 0.8), (2.0, 0.6), (2.0, 19.4), (0.4, 19.2)], line); folder.put(w + name, s, ends)
    folder.put(w + 'preedit', tape('preedit', 200, 20, INK), ends)
    for name in ('checkbox', 'checkbox_highlighted', 'checkbox_selected', 'checkbox_selected_highlighted'):
        s = Sheet(name, 20, 20); s.poly(s.rough(1, 1, 19, 19, (1, -1), 0.3), WHITE if 'high' in name else (110, 110, 110)); s.poly(s.rough(2.6, 2.6, 17.4, 17.4, (0.8, -0.8), 0.25), INK)
        if 'selected' in name:
            for a, b in (((4.5, 10), (9, 15.5)), ((8.4, 15.6), (16.4, 4.4))):
                d = 1.5; s.poly([(a[0] - d * 0.7, a[1] - d * 0.4), (a[0] + d * 0.7, a[1] - d), (b[0] + d * 0.8, b[1] - d * 0.2), (b[0] - d * 0.6, b[1] + d * 0.6)], RED)
        folder.put(w + name, s)
    for name in ('cross_button', 'cross_button_highlighted'):
        s = Sheet(name, 14, 14); s.poly(s.rough(0.5, 0.5, 13.5, 13.5, (1, -1), 0.25), WHITE if 'high' in name else INK); c = INK if 'high' in name else RED
        s.poly([(3, 4), (4.2, 2.8), (11, 10), (9.8, 11.2)], c); s.poly([(9.8, 2.8), (11, 4), (4.2, 11.2), (3, 10)], c); folder.put(w + name, s)
    for name in ('tab', 'tab_highlighted', 'tab_selected', 'tab_selected_highlighted'):
        s = Sheet(name, 130, 24); chosen = 'selected' in name; low = 0.5 if chosen else 4
        s.poly([(1, 24), (4.5, low), (125.5, low + 0.4), (129, 24)], WHITE if 'high' in name else RED if chosen else (70, 70, 72)); d = 1.4
        s.poly([(1.6 if chosen else 1 + d, 24), (4.5 + (0.6 if chosen else d), low + d), (125.5 - (0.6 if chosen else d), low + d + 0.4), (128.4 if chosen else 129 - d, 24)], INK if chosen else (44, 44, 46))
        folder.put(w + name, s, (130, 24, (8, 6, 8, 1)))
    s = Sheet('scroller', 6, 32); s.poly(s.rough(0.6, 0.4, 5.4, 31.6, (0.6, 0.6), 0.15), WHITE); folder.put(w + 'scroller', s, (6, 32, (1, 3, 1, 3)))
    s = Sheet('scroller_background', 6, 32); s.poly(s.rough(1.4, 0, 4.6, 32, (0, 0), 0.1), INK); folder.put(w + 'scroller_background', s, (6, 32, (1, 3, 1, 3)))
    for name in ('page_backward', 'page_backward_highlighted', 'page_forward', 'page_forward_highlighted'):
        s = Sheet(name, 23, 13); s.poly(s.rough(0.5, 0.8, 22.5, 12.2, (2, -2), 0.25), WHITE if 'high' in name else INK); c = RED if 'high' in name else WHITE
        p = [(7, 6.5), (13, 2.8), (13, 5.2), (17, 5.2), (17, 7.8), (13, 7.8), (13, 10.2)]
        s.poly(p if 'back' in name else [(23 - x, y) for x, y in p], c); folder.put(w + name, s)

    h = 'hud/'
    s = tape('hotbar', 182, 22, INK, (2, -2), inset=0.3, count=22)
    for i in range(1, 9): x = 1 + i * 20; s.poly([(x - 0.35, 4), (x + 0.35, 3.6), (x + 0.35, 18.2), (x - 0.35, 18.6)], (74, 74, 76))
    folder.put(h + 'hotbar', s)
    s = Sheet('hotbar_selection', 24, 23); s.poly(s.rough(0.3, 0.3, 23.7, 22.7, (0.8, -0.8), 0.25, 4), WHITE)
    hole = Image.new('L', s.image.size, 255); ImageDraw.Draw(hole).polygon([(x * s.f, y * s.f) for x, y in ((2.7, 2.6), (21.4, 2.3), (21.2, 20.4), (2.5, 20.7))], fill=0)
    s.image.putalpha(Image.fromarray(np.minimum(np.array(s.image.getchannel('A')), np.array(hole)))); s.poly([(0.3, 0.3), (8, 0.5), (0.5, 8)], RED); folder.put(h + 'hotbar_selection', s)
    for side in ('left', 'right'):
        s = Sheet('offhand' + side, 29, 24); x = 0 if side == 'left' else 7; s.poly(s.rough(x + 0.3, 1.3, x + 21.7, 22.7, (1.5, -1.5), 0.3), INK); folder.put(h + 'hotbar_offhand_' + side, s)
    folder.put(h + 'experience_bar_background', bar('xpb', 182, 5, INK, True)); folder.put(h + 'experience_bar_progress', bar('xpp', 182, 5, YELLOW))
    folder.put(h + 'jump_bar_background', bar('jb', 182, 5, INK, True)); folder.put(h + 'jump_bar_cooldown', bar('jc', 182, 5, GREY)); folder.put(h + 'jump_bar_progress', bar('jp', 182, 5, CYAN))
    for name, rim in (('container', None), ('container_blinking', WHITE), ('container_hardcore', None), ('container_hardcore_blinking', WHITE)): folder.put(h + 'heart/' + name, blot('hc' + ('b' if rim else ''), INK, rim))
    folder.put(h + 'heart/vehicle_container', blot('vc'))
    for kind, colour, blink in (('', GREEN, (206, 255, 190)), ('poisoned_', (190, 206, 48), (240, 250, 170)), ('withered_', (120, 120, 122), (214, 214, 214)), ('absorbing_', YELLOW, (255, 244, 180)), ('frozen_', CYAN, (200, 244, 255))):
        for hard in ('', 'hardcore_'):
            for amount in ('full', 'half'):
                for blinking in ('', '_blinking'):
                    folder.put(f'{h}heart/{kind}{hard}{amount}{blinking}', plus(Sheet('p' + kind, 9, 9), blink if blinking else colour, amount == 'half', RED if hard else None))
    for amount in ('full', 'half'): folder.put(f'{h}heart/vehicle_{amount}', plus(Sheet('veh', 9, 9), ORANGE, amount == 'half'))
    for hunger, colour in (('', ORANGE), ('_hunger', (150, 160, 70))):
        folder.put(h + 'food_empty' + hunger, blot('fe')); folder.put(h + 'food_full' + hunger, crate(Sheet('ff', 9, 9), colour)); folder.put(h + 'food_half' + hunger, crate(Sheet('ff', 9, 9), colour, True))
    folder.put(h + 'armor_empty', vest(blot('ae'), (58, 58, 60))); folder.put(h + 'armor_full', vest(blot('ae'), (206, 208, 200))); folder.put(h + 'armor_half', vest(vest(blot('ae'), (58, 58, 60)), (206, 208, 200), True))
    folder.put(h + 'air', bubble(blot('air'), CYAN)); folder.put(h + 'air_bursting', bubble(blot('air'), CYAN, True)); folder.put(h + 'air_empty', blot('air', (24, 24, 25)))
    for name in ('effect_background', 'effect_background_ambient'): s = Sheet(name, 24, 24); s.poly(s.rough(0.6, 0.6, 23.4, 23.4, (1.2, -1), 0.3), CYAN if 'ambient' in name else INK); s.poly(s.rough(1.8, 1.8, 22.2, 22.2, (1, -0.8), 0.2), INK); folder.put(h + name, s)

    folder.put('tooltip/background', board('tip', 100, 100), (100, 100, 9)); s = Sheet('tf', 100, 100); s.poly([(9.4, 9), (24, 8.6), (9.6, 9.8)], RED); folder.put('tooltip/frame', Sheet('nothing', 100, 100), (100, 100, 10))
    for name, sheet in (('advancement', board('ta', 160, 32)), ('recipe', paper('tr', 160, 32)), ('system', board('ts', 160, 64)), ('tutorial', paper('tt', 160, 32)), ('now_playing', board('tn', 160, 32))):
        s = sheet; s.poly([(0.6, 3), (2.6, 2.4), (2.8, s.h - 3), (0.9, s.h - 2.4)], RED if name in ('recipe', 'tutorial') else YELLOW)
        folder.put('toast/' + name, s, None if name in ('advancement', 'recipe') else (160, 64, (17, 30, 4, 4)) if name == 'system' else (160, 32, 4))
    folder.put('popup/background', board('popup', 236, 34), (236, 34, 10))
    colours = {'pink': (232, 110, 160), 'blue': CYAN, 'red': RED, 'green': GREEN, 'yellow': YELLOW, 'purple': (150, 100, 200), 'white': WHITE}
    for name, colour in colours.items(): folder.put(f'boss_bar/{name}_background', bar('bb', 182, 5, INK, True)); folder.put(f'boss_bar/{name}_progress', bar('bp', 182, 5, colour))


def flat(w, h, colour, alpha): return Image.new('RGBA', (w, h), (*colour, alpha))


def edge(name, w, h, top):
    s = Sheet(name, w, h); s.poly([(0, 0.2 if top else 0.0), (w, 0.2 if top else 0.0), (w, h), (0, h)], INK); return s


def lettering(name, words, font, w, h, size, colour, back, tilt, brackets=None):
    """A word cut out of card with a stencil: bridges left standing, brackets round it, on a torn strip."""
    s = Sheet(name, w, h); f = s.f; face = ImageFont.truetype(font, int(size * f)); layer = s.layer(); draw = ImageDraw.Draw(layer)
    box = draw.textbbox((0, 0), words, font=face); tw, th = box[2] - box[0], box[3] - box[1]; x, y = (w * f - tw) / 2 - box[0], (h * f - th) / 2 - box[1]
    if back: s.poly(s.rough((w - tw / f) / 2 - size * 0.55, h / 2 - th / f * 0.85, (w + tw / f) / 2 + size * 0.55, h / 2 + th / f * 0.85, (5, -4), 0.5, 6), back); s.streaks(40, (255, 255, 255), 30, thick=0.35)
    draw.text((x, y), words, font=face, fill=(*colour, 255))
    if brackets:
        left, right, top, low, t = (w * f - tw) / 2 - size * 0.34 * f, (w * f + tw) / 2 + size * 0.34 * f, h * f / 2 - th * 0.66, h * f / 2 + th * 0.66, size * 0.10 * f
        for side, d in ((left, 1), (right, -1)):
            draw.rectangle((min(side, side + d * t), top, max(side, side + d * t), low), fill=(*brackets, 255))
            for y0 in (top, low - t): draw.rectangle((min(side, side + d * t * 2.4), y0, max(side, side + d * t * 2.4), y0 + t), fill=(*brackets, 255))
    pixels = np.array(layer); body = pixels[..., 3] > 0
    cut = np.zeros(body.shape, bool); r = s.rng
    for _ in range(int(w * 0.9)):  # where the paint did not take
        cx, cy, rr = r.uniform(0, w * f), r.uniform(h * f / 2 - th, h * f / 2 + th), r.exponential(size * 0.018) * f; x0, x1, y0, y1 = int(max(0, cx - rr)), int(cx + rr) + 1, int(max(0, cy - rr)), int(cy + rr) + 1; cut[y0:y1, x0:x1] = True
    pixels[cut & body, 3] = 0
    s.image.alpha_composite(Image.fromarray(pixels)); s.image = s.image.rotate(tilt, resample=Image.BICUBIC, center=(w * f / 2, h * f / 2)); return s


def whole(folder, font):
    """What is not a sprite but a picture of its own."""
    folder.put('menu_background', flat(16, 16, INK, 92)); folder.put('menu_list_background', flat(16, 16, INK, 176))
    folder.put('inworld_menu_background', flat(16, 16, INK, 92)); folder.put('inworld_menu_list_background', flat(16, 16, INK, 168)); folder.put('tab_header_background', flat(16, 16, INK, 214))
    for place in ('', 'inworld_'): folder.put(place + 'header_separator', edge('hs', 32, 2, False)); folder.put(place + 'footer_separator', edge('fs', 32, 2, True))
    logo = Sheet('nothing', 256, 64)
    for name, words in (('minecraft', 'MINECRAFT'), ('minceraft', 'MINCERAFT')):
        word = lettering(name, words, font, 256, 44, 32, WHITE, INK, 1.1, RED).done(); page = Image.new('RGBA', (1024, 256), (0, 0, 0, 0)); page.paste(word, (0, 0)); folder.put('title/' + name, page, None, 64)
    word = lettering('edition', 'JAVA EDITION', font, 128, 14, 8, WHITE, RED, -1.0).done(); page = Image.new('RGBA', (512, 64), (0, 0, 0, 0)); page.paste(word, (0, 0)); folder.put('title/edition', page, None, 48)


if __name__ == '__main__':
    root, font = sys.argv[1], sys.argv[2]
    client = Folder(f'{root}/assets/agalarhack/textures/gui/sprites/redacted'); gui = f'{root}/skins/redacted/assets/minecraft/textures/gui'
    pack, pictures = Folder(f'{gui}/sprites'), Folder(gui); own(client); theirs(pack); whole(pictures, font)
    for folder in (client, pack, pictures): print(os.path.relpath(folder.root, root), folder.count, 'files', folder.bytes // 1024, 'KiB')
