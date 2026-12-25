"""The pieces of the terminal in the shelter: phosphor lines on dark glass, square brackets, measuring scales.

A control lies between two brackets, and whatever is pointed at turns into inverse video. Values are rows of
cells over a scale. Drawn at four times the size the game asks for. The client's own pieces are white and get
their colour in the game.
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'redacted'))
from sprites import Folder  # noqa: E402

UP = 4
LIT, PALE, DIM, GLASS, INK, AMBER = (126, 240, 116), (214, 255, 200), (66, 134, 66), (6, 17, 9), (5, 14, 7), (255, 184, 76)


class Shelf(Folder):
    """A folder whose pictures may also repeat, whole or between their borders, so that a scale keeps its measure."""
    def tiled(self, path, image, w, h, border=None):
        self.put(path, image)
        about = {'type': 'tile', 'width': w, 'height': h} if border is None else {'type': 'nine_slice', 'width': w, 'height': h, 'border': dict(zip(('left', 'top', 'right', 'bottom'), border))}
        json.dump({'gui': {'scaling': about}}, open(os.path.join(self.root, path + '.png.mcmeta'), 'w'))


def grid(w, h):
    ys, xs = np.mgrid[0:h * UP, 0:w * UP]
    return (xs + 0.5) / UP, (ys + 0.5) / UP


def soft(x, a, b):
    """0 up to a, 1 from b on, and smooth between."""
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)


def picture(*layers):
    """Puts (colour, strength) layers over each other, the first at the bottom."""
    h, w = np.broadcast(*(s for _, s in layers)).shape; rgb = np.zeros((h, w, 3)); alpha = np.zeros((h, w))
    for colour, strength in layers:
        s = np.clip(strength, 0, 1) * np.ones((h, w)); out = s + alpha * (1 - s); keep = np.where(out > 0, s / np.maximum(out, 1e-6), 0)[..., None]
        rgb = np.asarray(colour, float) * keep + rgb * (1 - keep); alpha = out
    return Image.fromarray(np.dstack([rgb, alpha * 255]).round().clip(0, 255).astype(np.uint8), 'RGBA')


def box(x, y, x0, y0, x1, y1): return ((x >= x0) & (x < x1) & (y >= y0) & (y < y1)) * 1.0


def inside(x, y, w, h, inset=0.0, r=0.0):
    """How far a point is inside a box with round corners, in pixels, and less than 0 outside."""
    ax, ay = np.abs(x - w / 2) - (w / 2 - inset - r), np.abs(y - h / 2) - (h / 2 - inset - r)
    return r - np.hypot(np.maximum(ax, 0), np.maximum(ay, 0)) - np.minimum(np.maximum(ax, ay), 0)


def haze(mask, radius):
    """What a tube makes of a bright line: light in the glass around it."""
    pad = int(radius * UP * 3); m = np.pad(mask, pad)
    out = np.array(Image.fromarray((np.clip(m, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(radius * UP))) / 255
    return out[pad:-pad, pad:-pad]


def brackets(x, y, w, h, arm, inset=1.0, thick=1.0):
    """One square bracket at each end, as around a choice on a terminal."""
    far = np.minimum(x, w - x); up = np.minimum(y, h - y)
    return ((far >= inset) & (far < inset + thick) & (up >= inset) | (far >= inset) & (far < inset + arm) & (up >= inset) & (up < inset + thick)) * 1.0


def corners(x, y, w, h, arm, inset=1.0, thick=1.0):
    """The four corners of a box, and nothing of the sides but what fades away from them."""
    fx, fy = np.minimum(x, w - x), np.minimum(y, h - y); run = 1 - soft(np.maximum(fx, fy), inset + arm * 0.45, inset + arm)
    return ((np.minimum(fx, fy) >= inset) & (np.minimum(fx, fy) < inset + thick)) * run


def frame(x, y, w, h, inset=1.0, thick=1.0):
    far = np.minimum(np.minimum(x, w - x), np.minimum(y, h - y)); return ((far >= inset) & (far < inset + thick)) * 1.0


def ticks(x, y, step, high, low, base, upwards=True):
    """The marks of a scale: every fifth is longer."""
    at = np.floor(x / step).astype(int); mark = (x - at * step) < 1; tall = np.where(at % 5 == 0, high, low)
    return (mark & ((y < base) & (y >= base - tall) if upwards else (y >= base) & (y < base + tall))) * 1.0


def lines(y, strength=0.10, period=2): return strength * ((y % period) >= period / 2)


def own(folder):
    white = (255, 255, 255)
    # glass that is a little lighter where the tube bulges towards whoever looks at it
    x, y = grid(96, 64); far = inside(x, y, 96, 64, 3, 4)
    folder.put('pane', picture((white, soft(far, -0.2, 0.3)), ((0, 0, 0), 0.30 * (1 - soft(far, 0, 11)) * soft(far, -0.2, 0.3))), (96, 64, 18))
    folder.put('shade', picture((white, soft(inside(x, y, 96, 64, 0, 8), 0, 9))), (96, 64, 16))
    c = corners(x, y, 96, 64, 15); folder.put('corners', picture((white, haze(c, 1.4) * 0.55), (white, c)), (96, 64, 17))
    x, y = grid(40, 20); f = frame(x, y, 40, 20, 0); folder.put('frame', picture((white, f)), (40, 20, 5))
    folder.put('halo', picture((white, (1 - soft(inside(x, y, 40, 20), 0, 6)) * 0.42), (white, f)), (40, 20, 7))
    b = brackets(x, y, 40, 20, 4, 0); folder.put('brackets', picture((white, haze(b, 0.9) * 0.4), (white, b)), (40, 20, (6, 3, 6, 3)))
    # a line of a list: glass that lets go to the right, and a bar where it starts
    x, y = grid(200, 20); folder.put('row', picture((white, 1 - 0.62 * soft(x, 30, 200))))
    folder.put('beam', picture((white, (0.62 - 0.5 * soft(x, 6, 190)) * (1 - lines(y, 0.16)))))
    x, y = grid(200, 2); folder.put('rule', picture((white, (y < 1) * (1 - soft(x, 60, 200)))))
    x, y = grid(200, 2); folder.put('rule_both', picture((white, (y < 1) * soft(np.minimum(x, 200 - x), 0, 60))))
    x, y = grid(40, 5); folder.tiled('scale', picture((white, ticks(x, y, 4, 4, 2, 0, False))), 40, 5)
    x, y = grid(64, 4); folder.tiled('scan', picture(((0, 0, 0), ((y % 2) >= 1) * 0.12)), 64, 4)
    x, y = grid(40, 8); folder.tiled('cells', picture((white, ((x % 4) < 3) * 1.0), ((0, 0, 0), 0.22 * ((x % 4) < 3) * (y >= 5))), 40, 8)
    x, y = grid(40, 8); folder.tiled('cells_empty', picture((white, ((x % 4) < 3) * (0.16 + 0.5 * (y >= 7)))), 40, 8)
    x, y = grid(12, 12); folder.put('lamp', picture((white, soft(inside(x, y, 12, 12, 1.6, 1.4), -0.15, 0.15)), (white, 0.5 * box(x, y, 3, 3, 6, 4.4))))
    folder.put('lamp_out', picture((white, soft(inside(x, y, 12, 12, 1.6, 1.4), -0.15, 0.15) * (1 - soft(inside(x, y, 12, 12, 3.4, 0.6), -0.15, 0.15)))))
    x, y = grid(9, 5); folder.put('pointer', picture((white, (np.abs(x - 4.5) < 4.5 - y) * 1.0)))
    # the round instrument beside a title: a dial with a scale, a needle and a screw
    x, y = grid(18, 18); r, a = np.hypot(x - 9, y - 9), np.degrees(np.arctan2(9 - y, x - 9)) % 360; dial = soft(8.6 - r, 0, 0.4); arc = np.abs(r - 7.9) < 0.55
    marks = ((r > 5.4) & (r < 7.2) & (np.abs((a + 11.25) % 22.5 - 11.25) * r * np.pi / 180 < 0.42) & (a > -1) & (a < 181)) * 1.0
    t = np.radians(58); along, off = (x - 9) * np.cos(t) + (9.6 - y) * np.sin(t), (x - 9) * np.sin(t) - (9.6 - y) * np.cos(t); needle = ((np.abs(off) < 0.45) & (along > 0) & (along < 6.4)) * 1.0
    folder.put('dial', picture((white, dial * 0.16), (white, arc * 1.0), (white, marks * 0.8), (white, np.maximum(needle, (np.hypot(x - 9, y - 9.6) < 1.5) * 1.0)), (white, 0.55 * box(x, y, 5.5, 12.4, 12.5, 13.4))))
    x, y = grid(24, 24); folder.put('slot', picture((white, 0.86 + 0.14 * (1 - soft(inside(x, y, 24, 24), 0, 6)))), (24, 24, 7))
    metal(folder)


def metal(folder):
    """A plate of worn steel with four screws, for the name of the set. In its own colours."""
    w, h = 96, 22; x, y = grid(w, h); rng = np.random.default_rng(12); far = inside(x, y, w, h, 0.5, 2.4); body = soft(far, 0, 0.4)
    def noise(cw, ch): return np.array(Image.fromarray((rng.random((ch, cw)) * 255).astype(np.uint8)).resize((w * UP, h * UP), Image.BICUBIC)) / 255
    brushed, blots = noise(20, h * UP), noise(26, 8); worn = np.clip((blots - 0.62) * 4, 0, 1) * (1 - soft(far, 1, 9) * 0.8)
    tone = 0.92 + 0.16 * (brushed - 0.5) - 0.22 * (y / h) + 0.30 * (1 - soft(far, 0.4, 1.2)) * (1 - 1.7 * y / h)
    steel = np.array((104, 116, 98)) * tone[..., None]; steel = steel * (1 - worn[..., None] * 0.55) + np.array((92, 62, 38)) * worn[..., None] * 0.55
    for sx in (4.2, w - 4.2):
        for sy in (4.2, h - 4.2):
            d = np.hypot(x - sx, y - sy); screw = soft(1.9 - d, 0, 0.3)[..., None]; slot = (np.abs((x - sx) * 0.8 + (y - sy) * 0.6) < 0.32)[..., None]
            steel = steel * (1 - 0.5 * soft(2.7 - d, 0, 0.6)[..., None]); steel = steel * (1 - screw) + np.array((146, 156, 136)) * (1.05 - 0.13 * (y - sy))[..., None] * screw * (1 - 0.6 * slot)
    folder.put('plate', Image.fromarray(np.dstack([steel.clip(0, 255), body * 255]).round().astype(np.uint8), 'RGBA'), (w, h, 8))


def theirs(folder):
    w = 'widget/'; x, y = grid(200, 20); ends = (200, 20, (9, 4, 9, 4)); b = brackets(x, y, 200, 20, 5); glow = haze(b, 1.1)
    body = soft(inside(x, y, 200, 20, 1, 0.6), -0.1, 0.1)
    for name in ('button', 'realms_button'):
        folder.put(w + name, picture((GLASS, body * 0.78), (LIT, body * 0.05), (LIT, glow * 0.35), (LIT, b * 0.92)), ends)
        folder.put(w + name + '_highlighted', picture((LIT, body), (PALE, body * 0.30 * (1 - soft(np.abs(y - 9), 0, 9))), (INK, body * lines(y, 0.10)), (PALE, frame(x, y, 200, 20) * 0.8)), ends)
        folder.put(w + name + '_disabled', picture((GLASS, body * 0.60), (DIM, b * 0.55)), ends)
    # a slider lies on a scale, and so do the bars
    x, y = grid(200, 20)
    for name, colour, back in (('slider', DIM, 0.76), ('slider_highlighted', LIT, 0.84)):
        folder.tiled(w + name, picture((GLASS, body * back), (colour, brackets(x, y, 200, 20, 3) * 0.9), (colour, ticks(x - 10, y, 4, 4, 2, 19) * box(x, y, 9, 0, 191, 20) * 0.8)), 200, 20, (10, 4, 10, 6))
    x, y = grid(8, 20)
    for name, colour in (('slider_handle', LIT), ('slider_handle_highlighted', PALE)):
        bar = box(x, y, 2, 1, 6, 19); folder.put(w + name, picture((LIT, haze(bar, 0.9) * 0.5), (colour, bar), (INK, box(x, y, 3.5, 4, 4.5, 16) * 0.75)))
    x, y = grid(200, 20)
    for name, colour, rim in (('text_field', DIM, 0.95), ('text_field_highlighted', LIT, 1.0), ('preedit', DIM, 0.95)):
        folder.put(w + name, picture((GLASS, np.full_like(x, 0.88)), (colour, frame(x, y, 200, 20, 0) * rim)), (200, 20, 4))
    x, y = grid(20, 20)
    for name in ('checkbox', 'checkbox_highlighted', 'checkbox_selected', 'checkbox_selected_highlighted'):
        colour = PALE if 'high' in name else LIT; rim = brackets(x, y, 20, 20, 5, 2); layers = [(GLASS, 0.85 * box(x, y, 2, 2, 18, 18)), (LIT, haze(rim, 1) * 0.3), (colour, rim)]
        if 'selected' in name: mark = box(x, y, 6, 6, 14, 14); layers += [(LIT, haze(mark, 1.6) * 0.6), (colour, mark)]
        folder.put(w + name, picture(*layers))
    x, y = grid(14, 14)
    for name, hot in (('cross_button', False), ('cross_button_highlighted', True)):
        cross = ((np.minimum(np.abs(x - y), np.abs(x + y - 14)) < 1.0) & (np.maximum(np.abs(x - 7), np.abs(y - 7)) < 3.4)) * 1.0
        folder.put(w + name, picture((LIT if hot else GLASS, np.full_like(x, 1.0 if hot else 0.84)), (LIT, brackets(x, y, 14, 14, 3, 0)), (INK if hot else LIT, cross)))
    x, y = grid(130, 24); up = np.minimum(x, 130 - x)
    for name in ('tab', 'tab_highlighted', 'tab_selected', 'tab_selected_highlighted'):
        chosen, colour = 'selected' in name, PALE if 'highlighted' in name else LIT if 'selected' in name else DIM
        side = ((up >= 1) & (up < 2) & (y >= 2) | (y >= 2) & (y < 3) & (up >= 1)) * 1.0; foot = ((y >= 22) & (y < 23)) * 1.0
        folder.put(w + name, picture((GLASS, box(x, y, 1, 2, 129, 24) * (0.90 if chosen else 0.62)), (LIT, box(x, y, 2, 3, 128, 24) * (0.20 - 0.12 * soft(y, 3, 24) if chosen else 0.07 if 'high' in name else 0)),
            (colour, side if chosen else foot * 0.9 + side * (y < 3) * (up < 6) + side * (y < 7) * (up < 2))), (130, 24, (8, 7, 8, 3)))
    x, y = grid(6, 32); folder.tiled(w + 'scroller', picture((LIT, box(x, y, 1, 0, 5, 32)), (INK, box(x, y, 2, 3, 4, 29) * ((y % 4) >= 2.6) * 0.7)), 6, 32, (1, 4, 1, 4))
    folder.tiled(w + 'scroller_background', picture((GLASS, box(x, y, 1, 0, 5, 32) * 0.7), (DIM, box(x, y, 2.5, 0, 3.5, 32) * 0.9)), 6, 32, (1, 4, 1, 4))
    x, y = grid(23, 13)
    for name in ('page_backward', 'page_backward_highlighted', 'page_forward', 'page_forward_highlighted'):
        q = x if 'back' in name else 23 - x; hot = 'high' in name; chevron = sum(((np.abs(q - s - np.abs(y - 6.5)) < 1.2) & (np.abs(y - 6.5) < 4.6)) * 1.0 for s in (4.5, 10.5))
        folder.put(w + name, picture((LIT if hot else GLASS, np.full_like(x, 1.0 if hot else 0.82)), (LIT, brackets(x, y, 23, 13, 3, 0)), (INK if hot else LIT, chevron)))
    hud(folder)

    def panel(w0, h0, rim=LIT, back=0.94, scale=True):
        """Glass between four corners, with a scale along the top."""
        a, b = grid(w0, h0); c = corners(a, b, w0, h0, 13); f = frame(a, b, w0, h0)
        return picture((GLASS, back * box(a, b, 1, 1, w0 - 1, h0 - 1)), (LIT, 0.07 * box(a, b, 1, 1, w0 - 1, h0 - 1) * (1 - soft(b, 0, h0))), (DIM, f * 0.75), (rim, haze(c, 1.2) * 0.4), (rim, c),
            (rim, (ticks(a, b, 4, 3, 1.5, 2, False) * box(a, b, 16, 0, w0 - 16, h0) * 0.55) if scale else 0 * a))
    folder.tiled('tooltip/background', panel(100, 100, scale=False), 100, 100, (16, 16, 16, 16))
    folder.put('tooltip/frame', picture((GLASS, np.zeros((400, 400)))), (100, 100, 10))
    folder.tiled('popup/background', panel(236, 34), 236, 34, (16, 15, 16, 15))
    for name, h0 in (('advancement', 32), ('system', 64), ('now_playing', 32)):
        scaling = None if name == 'advancement' else (160, 64, (17, 30, 15, 15)) if name == 'system' else (160, 32, (15, 15, 15, 15))
        folder.put('toast/' + name, panel(160, h0, AMBER if name == 'system' else LIT, scale=name == 'advancement'), scaling)
    # the game writes these two in black and purple, which wants a light ground: a screen in inverse video
    a, b = grid(160, 32); body = box(a, b, 1, 1, 159, 31)
    light = picture((LIT, body), (PALE, body * 0.55), (INK, body * lines(b, 0.06)), (INK, frame(a, b, 160, 32, 2) * 0.45), (INK, ticks(a, b, 4, 3, 1.5, 3, False) * box(a, b, 16, 0, 144, 32) * 0.4))
    folder.put('toast/recipe', light); folder.put('toast/tutorial', light, (160, 32, 6))
    x, y = grid(24, 24)
    folder.put('container/slot_highlight_back', picture((LIT, box(x, y, 4, 4, 20, 20) * 0.34 * (1 - lines(y, 0.3)))), (24, 24, 4))
    folder.put('container/slot_highlight_front', picture((PALE, brackets(x, y, 24, 24, 5, 3))), (24, 24, 4))


def hud(folder):
    h = 'hud/'; x, y = grid(182, 22); between = (((x - 1) % 20) < 1) * ((x > 2) & (x < 180)) * (np.minimum(y, 22 - y) < 5)
    folder.put(h + 'hotbar', picture((GLASS, np.full_like(x, 0.74)), (DIM, between * 1.0), (LIT, brackets(x, y, 182, 22, 5, 0))))
    x, y = grid(24, 23); f = frame(x, y, 24, 23, 1); folder.put(h + 'hotbar_selection', picture((LIT, box(x, y, 1, 1, 23, 22) * 0.18), (LIT, haze(f, 0.9) * 0.4), (PALE, f)))
    for side in ('left', 'right'):
        x, y = grid(29, 24); z = x if side == 'left' else 29 - x
        folder.put(h + 'hotbar_offhand_' + side, picture((GLASS, box(z, y, 0, 1, 22, 23) * 0.74), (LIT, box(z, y, 0, 1, 22, 23) * brackets(z, y - 1, 22, 22, 5, 0))))
    # a fine scale that fills up cell by cell
    x, y = grid(182, 5); ends = np.minimum(x, 182 - x) < 1
    back = picture((GLASS, np.full_like(x, 0.80)), (DIM, ((y >= 4) | (y >= 3) & (((x - 1) % 20) < 1)) * 1.0), (LIT, ends * 1.0))
    def bar(colour, dull=1.0): return picture((colour, box(x, y, 1, 1, 181, 4) * (((x - 1) % 2) < 1.5) * dull))
    folder.put(h + 'experience_bar_background', back); folder.put(h + 'experience_bar_progress', bar(LIT))
    folder.put(h + 'jump_bar_background', back); folder.put(h + 'jump_bar_cooldown', bar(DIM)); folder.put(h + 'jump_bar_progress', bar(PALE))
    for name, colour in {'pink': (240, 146, 190), 'blue': (118, 206, 240), 'red': (250, 128, 104), 'green': LIT, 'yellow': AMBER, 'purple': (196, 156, 246), 'white': PALE}.items():
        folder.put(f'boss_bar/{name}_background', back); folder.put(f'boss_bar/{name}_progress', bar(colour))
    x, y = grid(9, 9)
    def cell(colour, amount, rim=DIM):
        body = box(x, y, 2, 2, 4.5 if amount == 'half' else 7, 7); layers = [(GLASS, box(x, y, 0, 0, 9, 9) * 0.85), (rim, frame(x, y, 9, 9, 0))]
        return picture(*layers) if amount == 'empty' else picture(*layers, (colour, body))
    for name in ('container', 'container_blinking', 'container_hardcore', 'container_hardcore_blinking', 'vehicle_container'): folder.put(f'{h}heart/{name}', cell(None, 'empty', PALE if 'blink' in name else LIT if 'hard' in name else DIM))
    for kind, colour in (('', LIT), ('poisoned_', (206, 214, 70)), ('withered_', (108, 128, 106)), ('absorbing_', PALE), ('frozen_', (160, 236, 224))):
        for hard in ('', 'hardcore_'):
            for amount in ('full', 'half'):
                for blinking in ('', '_blinking'): folder.put(f'{h}heart/{kind}{hard}{amount}{blinking}', cell(PALE if blinking else colour, amount, LIT if hard else DIM))
    for amount in ('full', 'half'): folder.put(f'{h}heart/vehicle_{amount}', cell(AMBER, amount))
    for hunger in ('', '_hunger'):
        for amount in ('empty', 'full', 'half'): folder.put(f'{h}food_{amount}{hunger}', cell((206, 214, 70) if hunger else LIT, amount))
    for amount in ('empty', 'full', 'half'): folder.put(f'{h}armor_{amount}', cell(PALE, amount))
    folder.put(h + 'air', cell((160, 236, 224), 'full')); folder.put(h + 'air_bursting', cell((160, 236, 224), 'half')); folder.put(h + 'air_empty', cell(None, 'empty'))
    x, y = grid(24, 24)
    for name, colour in (('effect_background', LIT), ('effect_background_ambient', PALE)): folder.put(h + name, picture((GLASS, box(x, y, 1, 1, 23, 23) * 0.78), (colour, brackets(x, y, 24, 24, 5))))


def lettering(words, font, w, h, size, spread, bright=True):
    """Letters out of the dots of a tube, the lines it is swept in running through them."""
    f = UP * 2; face = ImageFont.truetype(font, int(size * f)); mask = Image.new('L', (w * f, h * f), 0); draw = ImageDraw.Draw(mask)
    widths = [draw.textlength(c, font=face) + spread * f for c in words]; at = (w * f - sum(widths) + spread * f) / 2; cap = draw.textbbox((0, 0), 'N', font=face); top = (h * f - cap[1] - cap[3]) / 2
    for c, step in zip(words, widths): draw.text((at, top), c, font=face, fill=255); at += step
    body = np.array(mask) / 255; ys = np.mgrid[0:h * f, 0:w * f][0] / f; swept = 1 - 0.34 * ((ys % 2) >= 1.2)
    near, wide = (np.array(mask.filter(ImageFilter.GaussianBlur(f * r))) / 255 for r in (0.9, 3.4))
    core = np.array(mask.filter(ImageFilter.MinFilter(5))) / 255; ink = np.array(LIT) * (1 - core[..., None] * 0.7) + np.array(PALE) * core[..., None] * 0.7
    halo = np.clip(near * 0.45 + wide * 0.55, 0, 0.8) * (1.0 if bright else 0.5); alpha = np.maximum(body * swept, halo * (1 - body * 0.4))
    rgb = np.where(body[..., None] > 0.3, ink, np.array((58, 168, 62), float))
    return Image.fromarray(np.dstack([rgb, alpha * 255]).clip(0, 255).astype(np.uint8), 'RGBA').resize((w * UP, h * UP), Image.LANCZOS)


def whole(folder, font):
    def flat(alpha): return Image.new('RGBA', (16, 16), (*GLASS, alpha))
    for name, alpha in (('menu_background', 0), ('menu_list_background', 118), ('inworld_menu_background', 90), ('inworld_menu_list_background', 150), ('tab_header_background', 150)): folder.put(name, flat(alpha))
    a, b = grid(32, 2)
    for place in ('', 'inworld_'):
        folder.put(place + 'header_separator', picture((LIT, box(a, b, 0, 0, 32, 1) * 0.75), (LIT, box(a, b, 0, 1, 32, 2) * ((a % 8) < 1) * 0.75))); folder.put(place + 'footer_separator', picture((LIT, box(a, b, 0, 1, 32, 2) * 0.75), (LIT, box(a, b, 0, 0, 32, 1) * ((a % 8) < 1) * 0.75)))
    for name, words in (('minecraft', 'MINECRAFT'), ('minceraft', 'MINCERAFT')):
        page = Image.new('RGBA', (1024, 256), (0, 0, 0, 0)); page.paste(lettering(words, font, 256, 44, 60, 2.6), (0, 0)); folder.put('title/' + name, page, None, 128)
    page = Image.new('RGBA', (512, 64), (0, 0, 0, 0)); page.paste(lettering('JAVA EDITION', font, 128, 14, 13, 1.2, False), (0, 0)); folder.put('title/edition', page, None, 64)


if __name__ == '__main__':
    root, font = sys.argv[1], sys.argv[2]
    client = Shelf(f'{root}/assets/agalarhack/textures/gui/sprites/fallout', True); gui = f'{root}/skins/fallout/assets/minecraft/textures/gui'
    pack, pictures = Shelf(f'{gui}/sprites', True), Shelf(gui, True); own(client); theirs(pack); whole(pictures, font)
    for folder in (client, pack, pictures): print(os.path.relpath(folder.root, root), folder.count, 'files', folder.bytes // 1024, 'KiB')
