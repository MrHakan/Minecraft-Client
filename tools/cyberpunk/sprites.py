"""The pieces of the CYBERPUNK 2077 style: boxes with one corner cut off, thin red frames, solid cyan, and the lettering.

Everything is worked out from how far a point lies inside a shape, so the slanted edges come out smooth. Drawn at
four times the size the game asks for. The client's own pieces are white and get their colour in the game.
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'redacted'))
from sprites import Folder  # noqa: E402

UP = 4
WHITE, BLACK = (255, 255, 255), (0, 0, 0)
RED, CYAN, YELLOW = (255, 97, 88), (94, 246, 255), (252, 221, 48)
FRAME, EMBER, MAROON, NIGHT, NAVY = (142, 52, 54), (104, 34, 40), (52, 18, 27), (15, 11, 20), (9, 14, 24)
ORANGE, GREEN, AIR, SICK, ASH = (255, 154, 72), (52, 224, 150), (178, 226, 255), (176, 206, 58), (150, 138, 148)


def grid(w, h):
    ys, xs = np.mgrid[0:h * UP, 0:w * UP]
    return (xs + 0.5) / UP, (ys + 0.5) / UP


def soft(x, a, b):
    """0 up to a, 1 from b on, and smooth between."""
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)


def box(x, y, x0, y0, x1, y1, lr=0, ul=0, ur=0, ll=0):
    """How far a point lies inside a box whose corners are cut off by so much, below 0 outside of it."""
    far = np.minimum(np.minimum(x - x0, x1 - x), np.minimum(y - y0, y1 - y)); s = np.sqrt(0.5)
    for cut, a in ((lr, (x1 - x) + (y1 - y)), (ul, (x - x0) + (y - y0)), (ur, (x1 - x) + (y - y0)), (ll, (x - x0) + (y1 - y))):
        if cut: far = np.minimum(far, (a - cut) * s)
    return far


def fill(far): return np.clip(far * UP + 0.5, 0, 1)


def line(far, at=0.5, width=0.5): return np.exp(-((far - at) / width) ** 2 * 1.6)


def halo(far, reach): return np.where(far < 0.5, np.exp(-(np.maximum(0.5 - far, 0) / reach) ** 1.3 * 2.2), 0) * soft(far, -reach * 2.2, -reach * 0.8)


def picture(layers):
    """Puts (colour, strength) layers over each other, the first at the bottom. A colour may be one for every point."""
    h, w = layers[0][1].shape; rgb = np.zeros((h, w, 3)); alpha = np.zeros((h, w))
    for colour, strength in layers:
        s = np.clip(strength, 0, 1); out = s + alpha * (1 - s); keep = np.where(out > 0, s / np.maximum(out, 1e-6), 0)[..., None]
        rgb = np.asarray(colour, float) * keep + rgb * (1 - keep); alpha = out
    return Image.fromarray(np.dstack([rgb, alpha * 255]).round().clip(0, 255).astype(np.uint8), 'RGBA')


def between(a, b, t): return np.asarray(a, float) * (1 - t[..., None]) + np.asarray(b, float) * t[..., None]


def poly(w, h, *shapes):
    """Shapes given by their corners, as a mask."""
    f = 4; im = Image.new('L', (w * UP * f, h * UP * f), 0); d = ImageDraw.Draw(im)
    for points in shapes: d.polygon([(px * UP * f, py * UP * f) for px, py in points], fill=255)
    return np.array(im.resize((w * UP, h * UP), Image.BOX)) / 255


def code(w, h, rng, lines=3, pitch=2.0):
    """What looks like very small print from where anybody sits: rows of dashes."""
    x, y = grid(w, h); out = np.zeros_like(x)
    for i in range(lines):
        at = 0.0; top = 0.5 + i * pitch; end = w * rng.uniform(0.45, 1)
        while at < end:
            long = rng.uniform(0.8, 3.4); out = np.maximum(out, (x >= at) * (x < min(at + long, end)) * (y >= top) * (y < top + 0.9) * rng.uniform(0.5, 1)); at += long + rng.choice([0.6, 0.6, 1.8])
    return out


def bars(w, h, rng, least=0.35, most=1.6):
    x, y = grid(w, h); out = np.zeros_like(x); at = 0.0
    while at < w - most: long = rng.uniform(least, most); out = np.maximum(out, (x >= at) * (x < at + long)); at += long + rng.uniform(0.4, 1.3)
    return out


def own(folder):
    x, y = grid(40, 20); far = box(x, y, 0, 0, 40, 20, lr=5)
    folder.put('plate', picture([(between((255, 255, 255), (214, 214, 222), soft(y, 0, 20)), fill(far))]), (40, 20, 7))
    corner = fill(np.minimum(np.minimum(40 - x, 20 - y), ((x - 40) + (y - 20) + 3.4) * np.sqrt(0.5)))
    folder.put('edge', picture([(WHITE, line(far) * fill(far)), (WHITE, corner * 0.9)]), (40, 20, 7))
    folder.put('ticks', picture([(WHITE, line(far) * fill(far) * np.where(np.minimum(x, 40 - x) + np.minimum(y, 20 - y) < 6.5, 1, 0.34))]), (40, 20, 7))
    x, y = grid(48, 36); far = box(x, y, 8, 8, 40, 28, lr=5)
    folder.put('glow', picture([(WHITE, halo(far, 4.5))]), (48, 36, 15))
    x, y = grid(96, 64); far = box(x, y, 0, 0, 96, 64, lr=10, ul=4)
    folder.put('pane', picture([(WHITE, fill(far))]), (96, 64, 14))
    reach = np.minimum(x, 96 - x) + np.minimum(y, 64 - y)
    folder.put('pane_edge', picture([(WHITE, line(far) * fill(far) * np.where(reach < 13, 1, 0.55)), (WHITE, fill(np.minimum(np.minimum(96 - x, 64 - y), ((x - 96) + (y - 64) + 7.4) * np.sqrt(0.5))) * 0.95)]), (96, 64, 14))
    x, y = grid(8, 64); folder.put('sheen', picture([(WHITE, (1 - soft(y, 0, 64)) ** 1.3)]))
    x, y = grid(200, 20); folder.put('band', picture([(WHITE, soft(np.minimum(x, 200 - x), 0, 46))]))
    x, y = grid(12, 12); far = box(x, y, 0, 0, 12, 12, lr=4)
    folder.put('block', picture([(WHITE, fill(far))]))
    far = box(x, y, 0.5, 0.5, 11.5, 11.5)
    folder.put('cursor', picture([(WHITE, np.clip(line(far, 0.7, 0.62) * 1.1, 0, 1) * fill(far)), (WHITE, fill(np.minimum(np.minimum(x - 4, 8 - x), np.minimum(y - 5.4, 6.6 - y))))]))
    # the line under a title: thin all the way, with a thick piece at its beginning that ends in a slant
    x, y = grid(200, 5); folder.put('rule', picture([(WHITE, np.exp(-((y - 1) / 0.5) ** 2 * 1.6) * (1 - soft(x, 130, 200)) * 0.8), (WHITE, fill(np.minimum(np.minimum(x, y - 0.5), np.minimum(2.5 - y, 42 - x - y))))]))
    rng = np.random.default_rng(20); x, y = grid(64, 14); print_ = np.zeros((14 * UP, 64 * UP)); print_[2 * UP:9 * UP, 0:26 * UP] = bars(26, 7, rng); print_[2 * UP:9 * UP, 29 * UP:64 * UP] = code(35, 7, rng, 3, 2.4) * 0.8
    folder.put('print', picture([(WHITE, print_)]))
    x, y = grid(7, 9); folder.put('triangle', picture([(WHITE, poly(7, 9, [(1, 0.8), (6.2, 4.5), (1, 8.2)]))]))

    # the HUD
    x, y = grid(24, 24); far = box(x, y, 1, 1, 23, 23, lr=8, ll=8, ul=3, ur=3)
    folder.put('badge', picture([(WHITE, fill(far))])); folder.put('badge_edge', picture([(WHITE, 0.4 * halo(far, 1.0)), (WHITE, line(far, 0.6, 0.62) * fill(far)), (WHITE, 0.35 * line(far, 2.6, 0.4))]))
    x, y = grid(60, 8); far = box(x, y, 0, 0, 60, 8, lr=3)
    folder.put('groove', picture([(WHITE, fill(far))]), (60, 8, (3, 3, 5, 4)))
    x, y = grid(12, 6); folder.put('charge', picture([(between((255, 255, 255), (206, 206, 214), soft(y, 2, 5)), np.ones_like(x)), (WHITE, line(y, 0.9, 0.7) * 0.55)]), (12, 6, 1))
    x, y = grid(12, 12); inside = poly(12, 12, [(6, 0.6), (11.6, 11), (0.4, 11)]); mark = fill(np.minimum(0.75 - np.abs(x - 6), np.minimum(y - 4.4, 8.0 - y))) + fill(np.minimum(0.75 - np.abs(x - 6), np.minimum(y - 8.8, 10.1 - y)))
    folder.put('alert', picture([(WHITE, inside * (1 - np.clip(mark, 0, 1)))]))
    # where one stands on the map, and which way one looks
    folder.put('arrow', picture([(BLACK, poly(12, 12, [(6, -0.4), (11.4, 11.8), (6, 9.2), (0.6, 11.8)]) * 0.8), (WHITE, poly(12, 12, [(6, 1.4), (9.9, 10.2), (6, 8), (2.1, 10.2)]))]))
    x, y = grid(60, 60); far = box(x, y, 0, 0, 60, 60, lr=7); reach = np.minimum(x, 60 - x) + np.minimum(y, 60 - y)
    folder.put('chart', picture([(WHITE, line(far, 0.6, 0.55) * fill(far) * np.where(reach < 9, 1, 0.72)), (WHITE, fill(np.minimum(np.minimum(60 - x, 60 - y), ((x - 60) + (y - 60) + 5.2) * np.sqrt(0.5))))]))
    # the strip that a menu stands on, darkest in the middle, with thin lines along its sides
    x, y = grid(120, 64); side = np.minimum(x, 120 - x)
    folder.put('column', picture([(between(MAROON, NIGHT, soft(y, 0, 52)), 0.90 * soft(side, 0, 7)), (RED, 0.55 * np.exp(-((side - 7) / 0.4) ** 2)), (RED, 0.16 * np.exp(-((side - 10) / 0.4) ** 2))]))
    # a heart that beats twice and then no more
    x, y = grid(320, 40); path = [(0, 20), (52, 20), (56, 15), (60, 20), (68, 20), (72, 24), (78, 3), (85, 37), (90, 20), (98, 20), (103, 16), (108, 20), (320, 20)]; far = np.full(x.shape, 99.0)
    for (ax, ay), (bx, by) in zip(path, path[1:]):
        t = np.clip(((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2), 0, 1); far = np.minimum(far, np.hypot(x - ax - t * (bx - ax), y - ay - t * (by - ay)))
    fade = soft(x, 0, 30) * (1 - soft(x, 240, 320)); folder.put('pulse', picture([(WHITE, (np.exp(-(far / 3.4) ** 2) * 0.30 + np.exp(-(far / 0.8) ** 2)) * fade)]))


def theirs(folder):
    w = 'widget/'; ends = (200, 20, (9, 7, 9, 7)); x, y = grid(200, 20); far = box(x, y, 0, 0, 200, 20, lr=6); corner = fill(np.minimum(np.minimum(200 - x, 20 - y), ((x - 200) + (y - 20) + 4.2) * np.sqrt(0.5)))
    def button(top, foot, back, rim, strip, lit=0.0):
        side = fill(np.minimum(far, 3 - x))
        return picture([(between(top, foot, soft(y, 0, 20)), fill(far) * back), (rim, lit * fill(far) * np.exp(-np.maximum(far, 0) / 2.6)), (rim, line(far) * fill(far)), (rim, corner), (strip, side)])
    for name in ('button', 'realms_button'):
        folder.put(w + name, button((34, 13, 22), (14, 11, 21), 0.88, FRAME, (196, 68, 64)), ends)
        folder.put(w + name + '_highlighted', button((78, 25, 33), (48, 17, 27), 0.94, CYAN, CYAN, 0.42), ends)
        folder.put(w + name + '_disabled', button((22, 11, 18), (13, 11, 19), 0.62, (74, 34, 40), (92, 40, 44)), ends)
    well = (200, 20, (4, 4, 7, 7)); far4 = box(x, y, 0, 0, 200, 20, lr=5)
    for name, rim, lit in (('slider', (92, 42, 52), 0), ('slider_highlighted', CYAN, 0.25)): folder.put(w + name, picture([(between((18, 14, 26), (12, 15, 25), soft(y, 0, 20)), fill(far4) * 0.90), (rim, lit * fill(far4) * np.exp(-np.maximum(far4, 0) / 2.2)), (rim, line(far4) * fill(far4))]), well)
    hx, hy = grid(8, 20); block = box(hx, hy, 0, 1, 8, 19, lr=3.5)
    # the label is written right over it, so it is solid only at the foot
    for name, colour, back in (('slider_handle', (232, 84, 78), (88, 26, 32)), ('slider_handle_highlighted', (255, 122, 112), (112, 34, 40))): folder.put(w + name, picture([(back, fill(block)), (colour, line(block) * fill(block)), (colour, fill(np.minimum(block, hy - 15)))]))
    for name, colour, lit in (('text_field', (112, 46, 54), 0), ('text_field_highlighted', CYAN, 0.2), ('preedit', (112, 46, 54), 0)): folder.put(w + name, picture([((11, 11, 20), fill(far4) * 0.90), (colour, lit * fill(far4) * np.exp(-np.maximum(far4, 0) / 2.2)), (colour, line(far4) * fill(far4))]), well)
    cx, cy = grid(20, 20); frame = box(cx, cy, 2, 2, 18, 18, lr=4.5); core = box(cx, cy, 5, 5, 15, 15, lr=3.5)
    for name in ('checkbox', 'checkbox_highlighted', 'checkbox_selected', 'checkbox_selected_highlighted'):
        chosen, hot = 'selected' in name, 'high' in name
        folder.put(w + name, picture([((14, 11, 21), 0.9 * fill(frame)), (CYAN if chosen or hot else FRAME, line(frame) * fill(frame))] + ([(CYAN, fill(core)), (CYAN, 0.35 * halo(core, 2) * fill(frame))] if chosen else [(EMBER, 0.75 * fill(core))])))
    cx, cy = grid(14, 14); frame = box(cx, cy, 0, 0, 14, 14, lr=4)
    for name, colour, rim in (('cross_button', RED, FRAME), ('cross_button_highlighted', CYAN, CYAN)):
        cross = np.exp(-((cx - cy) / 0.95) ** 2) + np.exp(-((cx + cy - 14) / 0.95) ** 2); inside = 1 - soft(np.maximum(np.abs(cx - 7), np.abs(cy - 7)), 3.0, 3.6)
        folder.put(w + name, picture([((22, 12, 20), 0.88 * fill(frame)), (rim, line(frame) * fill(frame)), (colour, cross * inside)]))
    tx, ty = grid(130, 24); page = box(tx, ty, 1, 2, 129, 24, ur=6)
    for name in ('tab', 'tab_highlighted', 'tab_selected', 'tab_selected_highlighted'):
        chosen, hot = 'selected' in name, 'highlighted' in name; colour = CYAN if chosen or hot else FRAME; under = fill(np.minimum(np.minimum(tx - 1, 129 - tx), np.minimum(ty - 22, 24 - ty)))
        folder.put(w + name, picture([(between((70, 23, 31), (40, 15, 25), soft(ty, 2, 24)) if chosen else between((26, 12, 21), (14, 11, 21), soft(ty, 2, 24)), fill(page) * (0.94 if chosen else 0.80)),
            (colour, (0.30 if chosen else 0.0) * soft(ty, 10, 24) * fill(page)), (colour, line(page) * fill(page) * (0.9 if chosen or hot else 0.7)), (CYAN if chosen else EMBER, under)]), (130, 24, (6, 9, 9, 3)))
    sx, sy = grid(6, 32); folder.put(w + 'scroller', picture([(RED, 0.28 * np.exp(-((sx - 3) / 2.0) ** 2) * soft(np.minimum(sy, 32 - sy), 0, 2)), (RED, fill(np.minimum(1.0 - np.abs(sx - 3), np.minimum(sy, 32 - sy))))]), (6, 32, (1, 5, 1, 5)))
    folder.put(w + 'scroller_background', picture([(FRAME, np.exp(-((sx - 3) / 0.5) ** 2) * 0.7)]), (6, 32, (1, 6, 1, 6)))
    for name in ('page_backward', 'page_backward_highlighted', 'page_forward', 'page_forward_highlighted'):
        shape = poly(23, 13, [(5, 6.5), (14, 1.2), (14, 11.8)]) if 'back' in name else poly(23, 13, [(18, 6.5), (9, 1.2), (9, 11.8)]); hole = poly(23, 13, [(8, 6.5), (12.4, 3.9), (12.4, 9.1)]) if 'back' in name else poly(23, 13, [(15, 6.5), (10.6, 3.9), (10.6, 9.1)])
        folder.put(w + name, picture([(CYAN if 'high' in name else RED, shape * (1 if 'high' in name else 1 - hole))]))

    h = 'hud/'; bx, by = grid(182, 22); slots = [box(bx, by, 1 + i * 20 + 0.5, 1.5, 21 + i * 20 - 0.5, 20.5, lr=4) for i in range(9)]
    folder.put(h + 'hotbar', picture([((14, 13, 24), 0.80 * sum(fill(s) for s in slots)), (FRAME, sum(line(s) * fill(s) for s in slots))]))
    qx, qy = grid(24, 23); frame = box(qx, qy, 1.5, 1.5, 22.5, 21.5, lr=5); folder.put(h + 'hotbar_selection', picture([(CYAN, 0.5 * halo(frame, 1.6)), (CYAN, line(frame, 0.7, 0.7) * fill(frame))]))
    for side in ('left', 'right'):
        ox, oy = grid(29, 24); z = ox if side == 'left' else ox - 7; s = box(z, oy, 1, 2, 21, 22, lr=4); folder.put(h + 'hotbar_offhand_' + side, picture([((14, 13, 24), 0.8 * fill(s)), (FRAME, line(s) * fill(s))]))
    vx, vy = grid(182, 5); part = np.mod(vx, 18.2); gaps = 1 - (np.minimum(part, 18.2 - part) < 0.5) * (vx > 5) * (vx < 177); inner = np.minimum(np.minimum(vx - 0.6, 181.4 - vx), np.minimum(vy - 1.2, 3.8 - vy))
    def bar(colour, cells=True): return picture([(between(np.minimum(255, np.asarray(colour) * 1.0 + 26), np.asarray(colour) * 0.86, soft(vy, 1.2, 3.6)), fill(inner) * (gaps if cells else 1))])
    back = picture([(NIGHT, 0.82 * fill(np.minimum(np.minimum(vx, 182 - vx), np.minimum(vy, 5 - vy)))), ((86, 36, 46), 0.75 * fill(inner) * gaps)])
    folder.put(h + 'experience_bar_background', back); folder.put(h + 'experience_bar_progress', bar(CYAN)); folder.put(h + 'jump_bar_background', back); folder.put(h + 'jump_bar_cooldown', bar((110, 84, 92))); folder.put(h + 'jump_bar_progress', bar(YELLOW))
    lx, ly = grid(12, 5); folder.put(h + 'locator_bar_background', picture([(NIGHT, 0.82 * np.ones_like(lx)), ((86, 36, 46), 0.75 * fill(np.minimum(ly - 1.2, 3.8 - ly)))]), (12, 5, (5, 1, 5, 1)))
    nx, ny = grid(9, 9); cell = box(nx, ny, 0.6, 0.9, 8.4, 8.1, lr=3)
    def lamp(colour, amount, rim=FRAME):
        body = fill(cell - 1.2) * ((nx < 4.5) if amount == 'half' else 1)
        return picture([(NIGHT, 0.88 * fill(cell)), (rim, line(cell) * fill(cell))] + ([] if amount == 'empty' else [(colour, body), (WHITE, 0.35 * body * (ny < 3.2))]))
    for name in ('container', 'container_blinking', 'container_hardcore', 'container_hardcore_blinking', 'vehicle_container'): folder.put(h + 'heart/' + name, lamp(None, 'empty', WHITE if 'blink' in name else FRAME))
    for kind, colour in (('', RED), ('poisoned_', SICK), ('withered_', ASH), ('absorbing_', YELLOW), ('frozen_', AIR)):
        for hard in ('', 'hardcore_'):
            for amount in ('full', 'half'):
                for blinking in ('', '_blinking'): folder.put(f'{h}heart/{kind}{hard}{amount}{blinking}', lamp(WHITE if blinking else colour, amount, CYAN if hard else FRAME))
    for amount in ('full', 'half'): folder.put(f'{h}heart/vehicle_{amount}', lamp(ORANGE, amount))
    for hunger in ('', '_hunger'):
        for amount in ('empty', 'full', 'half'): folder.put(f'{h}food_{amount}{hunger}', lamp(SICK if hunger else YELLOW, amount))
    for amount in ('empty', 'full', 'half'): folder.put(f'{h}armor_{amount}', lamp(CYAN, amount))
    folder.put(h + 'air', lamp(AIR, 'full')); folder.put(h + 'air_bursting', lamp(AIR, 'half')); folder.put(h + 'air_empty', lamp(None, 'empty'))
    ex, ey = grid(24, 24); frame = box(ex, ey, 1, 1, 23, 23, lr=5)
    for name, rim in (('effect_background', FRAME), ('effect_background_ambient', CYAN)): folder.put(h + name, picture([(between((34, 13, 23), (12, 13, 23), soft(ey, 1, 23)), 0.86 * fill(frame)), (rim, line(frame) * fill(frame)), (rim, fill(np.minimum(np.minimum(23 - ex, 23 - ey), ((ex - 23) + (ey - 23) + 3.4) * np.sqrt(0.5))))]))
    # four short strokes round a dot; the game turns whatever is under them round
    ax, ay = grid(15, 15); near, off = np.minimum(np.abs(ax - 7.5), np.abs(ay - 7.5)), np.maximum(np.abs(ax - 7.5), np.abs(ay - 7.5)); folder.put(h + 'crosshair', picture([(WHITE, ((near < 0.5) & (off > 2.5) & (off < 6.0)) * 1.0), (WHITE, (off < 0.5) * 1.0)]))

    def dark(w0, h0, cut, inset=0.0, rim=FRAME, strip=None, back=0.95, top=(46, 17, 27), foot=(14, 14, 27)):
        a, b = grid(w0, h0); d = box(a, b, inset, inset, w0 - inset, h0 - inset, lr=cut); layers = [(BLACK, 0.34 * halo(d, 2.0))] if inset > 3 else []
        layers += [(between(top, foot, soft(b, 0, min(h0, 60))), back * fill(d)), (rim, line(d) * fill(d)), (rim, fill(np.minimum(np.minimum(w0 - inset - a, h0 - inset - b), ((a - w0 + inset) + (b - h0 + inset) + cut - 1.8) * np.sqrt(0.5))))]
        if strip: layers.append((strip, fill(np.minimum(d, inset + 3 - a))))
        return picture(layers)
    folder.put('tooltip/background', dark(100, 100, 7, 4.5, (176, 62, 62), RED, 0.96), (100, 100, 14)); folder.put('tooltip/frame', picture([(NIGHT, np.zeros((400, 400)))]), (100, 100, 10))
    a, b = grid(160, 32); d = box(a, b, 0, 0, 160, 32, lr=8)
    # what is new in the recipe book, and what the game would like one to know: black on yellow, as an answer in a talk
    yellow = picture([(between(YELLOW, (240, 196, 34), soft(b, 0, 32)), fill(d)), ((60, 40, 0), 0.8 * fill(np.minimum(d, 4 - a))), (YELLOW, fill(np.minimum(np.minimum(160 - a, 32 - b), ((a - 160) + (b - 32) + 6) * np.sqrt(0.5))))])
    for name, h0, strip in (('advancement', 32, YELLOW), ('now_playing', 32, CYAN), ('system', 64, CYAN)):
        folder.put('toast/' + name, dark(160, h0, 8, 0, FRAME, strip, 0.95), None if name == 'advancement' else (160, 64, (17, 30, 10, 10)) if name == 'system' else (160, 32, 10))
    folder.put('toast/recipe', yellow); folder.put('toast/tutorial', yellow, (160, 32, 10))
    folder.put('popup/background', dark(236, 34, 8, 0, (176, 62, 62), RED), (236, 34, 10))
    zx, zy = grid(24, 24); d = box(zx, zy, 4, 4, 20, 20, lr=4)
    folder.put('container/slot_highlight_back', picture([(CYAN, 0.24 * fill(d))]), (24, 24, 9)); folder.put('container/slot_highlight_front', picture([(CYAN, 0.55 * halo(d + 0.6, 1.6)), (CYAN, line(d + 0.6, 0.6, 0.6) * fill(d + 0.6)), (CYAN, fill(np.minimum(np.minimum(20 - zx, 20 - zy), ((zx - 20) + (zy - 20) + 2.6) * np.sqrt(0.5))))]), (24, 24, 9))
    for name, colour in {'pink': (255, 92, 176), 'blue': (74, 140, 255), 'red': RED, 'green': GREEN, 'yellow': YELLOW, 'purple': (176, 96, 255), 'white': (226, 240, 244)}.items(): folder.put(f'boss_bar/{name}_background', back); folder.put(f'boss_bar/{name}_progress', bar(colour, False))


# The letters of the name, on a field ten high: strokes as thick as a hand and corners that were cut with a blade.
LETTERS = {
    'M': (10.4, [[(0, 10), (0, 0), (2.7, 0), (5.2, 4.0), (7.7, 0), (10.4, 0), (10.4, 10), (8.0, 10), (8.0, 4.0), (5.9, 7.4), (4.5, 7.4), (2.4, 4.0), (2.4, 8.6), (1.0, 10)]]),
    'I': (2.4, [[(0, 0), (2.4, 0), (2.4, 8.6), (1.0, 10), (0, 10)]]),
    'N': (8.0, [[(0, 10), (0, 0), (2.4, 0), (5.7, 5.4), (5.7, 1.4), (7.1, 0), (8.0, 0), (8.0, 10), (5.9, 10), (2.3, 4.2), (2.3, 10)]]),
    'E': (6.9, [[(0, 0), (6.9, 0), (5.9, 2.0), (2.4, 2.0), (2.4, 4.0), (6.0, 4.0), (5.0, 5.9), (2.4, 5.9), (2.4, 8.0), (6.9, 8.0), (5.9, 10), (1.6, 10), (0, 8.4)]]),
    'C': (7.0, [[(1.6, 0), (7.0, 0), (6.0, 2.0), (2.4, 2.0), (2.4, 8.0), (7.0, 8.0), (6.0, 10), (1.6, 10), (0, 8.4), (0, 1.6)]]),
    'R': (7.7, [[(0, 0), (6.1, 0), (7.7, 1.6), (7.7, 4.8), (6.4, 6.1), (7.9, 10), (5.4, 10), (4.0, 6.4), (2.4, 6.4), (2.4, 10), (0, 10)], [(2.4, 2.0), (5.3, 2.0), (5.3, 4.5), (2.4, 4.5)]]),
    'A': (8.4, [[(2.7, 0), (5.7, 0), (8.4, 8.8), (8.4, 10), (6.3, 10), (5.6, 7.8), (2.8, 7.8), (2.1, 10), (0, 10), (0, 9.0)], [(3.4, 5.9), (5.0, 5.9), (4.2, 3.0)]]),
    'F': (6.7, [[(0, 0), (6.7, 0), (5.7, 2.0), (2.4, 2.0), (2.4, 4.2), (5.9, 4.2), (4.9, 6.2), (2.4, 6.2), (2.4, 8.6), (1.0, 10), (0, 10)]]),
    'T': (7.8, [[(0, 0), (7.8, 0), (6.8, 2.0), (5.1, 2.0), (5.1, 8.6), (3.7, 10), (2.7, 10), (2.7, 2.0), (0, 2.0)]]),
}


def name(words, w, h, tall, gap=1.55):
    """The name of the game in yellow, as if the picture jumped the moment it was taken: slices out of place, red and cyan at the edges."""
    f = UP * 3; unit = tall / 10; lean = 0.16; total = sum(LETTERS[c][0] for c in words) + gap * (len(words) - 1); left = (w - (total * unit)) / 2 + lean * tall / 2 - 1; top = (h - tall) / 2 - 1.5
    mask = Image.new('L', (w * f, h * f), 0); draw = ImageDraw.Draw(mask); at = 0
    place = lambda px, py: ((left + (at + px) * unit - lean * py * unit) * f, (top + py * unit) * f)
    for c in words:
        wide, shapes = LETTERS[c]
        for i, shape in enumerate(shapes): draw.polygon([place(*p) for p in shape], fill=0 if i else 255)
        at += wide + gap
    body = np.array(mask) / 255; ys, xs = np.mgrid[0:h * f, 0:w * f]; row = (ys[:, 0] / f - top) / unit
    # a cut from end to end, and three slices that lie a little to the side
    middle = (left + total * unit / 2) * f; cut = np.abs((ys / f - top) / unit - 5.0 - (xs - middle) / (w * f) * 1.3); body = body * (cut > 0.16)
    def moved(m, by): return np.roll(m, int(round(by * f)), 1)
    for a, b, by in ((0.9, 1.7, 1.5), (6.7, 7.5, -1.8), (8.7, 9.2, 1.1)):
        rows = (row >= a) & (row < b); body[rows] = moved(body[rows], by)
    red, blue = moved(body, 0.75), moved(body, -0.75); shade = soft((ys / f - top) / tall, 0, 1)
    dark = np.array(Image.fromarray((np.clip(body + red + blue, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(f * 0.9))) / 255
    glow = np.array(Image.fromarray((body * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(f * 4))) / 255
    slash = np.exp(-(((ys / f - top) / unit - 5.0 - (xs - middle) / (w * f) * 1.3) / 0.075) ** 2) * soft(xs / f, 4, 60) * (1 - soft(xs / f, w - 60, w - 4))
    return picture([((10, 6, 12), np.clip(dark * 1.7, 0, 0.92)), (YELLOW, glow * 0.16), ((255, 44, 62), red), ((40, 226, 246), blue), (between((255, 236, 66), (246, 204, 22), shade), body), ((255, 60, 70), slash)]).resize((w * UP, h * UP), Image.LANCZOS)


def edition(words, font, w, h, size):
    f = UP * 2; face = ImageFont.truetype(font, int(size * f)); spread = 3.2 * f; mask = Image.new('L', (w * f, h * f), 0); draw = ImageDraw.Draw(mask)
    widths = [draw.textlength(c, font=face) + spread for c in words]; at = (w * f - sum(widths) + spread) / 2; start = at; box_ = draw.textbbox((0, 0), 'N', font=face); top = (h * f - box_[1] - box_[3]) / 2
    for c, step in zip(words, widths): draw.text((at, top), c, font=face, fill=255); at += step
    body = np.array(mask) / 255; ys, xs = np.mgrid[0:h * f, 0:w * f]; back = np.array(mask.filter(ImageFilter.GaussianBlur(f * 0.9))) / 255
    rules = (np.abs(ys / f - h / 2) < 0.35) * (((xs / f > 6) & (xs < start - 4 * f)) | ((xs / f < w - 6) & (xs > at - spread + 4 * f)))
    return picture([((10, 6, 12), np.clip(back * 1.9, 0, 0.9)), (RED, rules * 0.9), (CYAN, body)]).resize((w * UP, h * UP), Image.LANCZOS)


def whole(folder, font):
    def flat(colour, alpha): return Image.new('RGBA', (16, 16), (*colour, alpha))
    folder.put('menu_background', flat(NIGHT, 0)); folder.put('menu_list_background', flat(NIGHT, 112)); folder.put('inworld_menu_background', flat(NIGHT, 90)); folder.put('inworld_menu_list_background', flat(NIGHT, 112)); folder.put('tab_header_background', flat((24, 10, 18), 190))
    for place in ('', 'inworld_'):
        for line_ in ('header_separator', 'footer_separator'): a, b = grid(32, 2); folder.put(place + line_, picture([(RED if 'header' in line_ else FRAME, np.exp(-((b - 1) / 0.5) ** 2 * 1.6) * 0.85)]))
    for file, words in (('minecraft', 'MINECRAFT'), ('minceraft', 'MINCERAFT')):
        page = Image.new('RGBA', (1024, 256), (0, 0, 0, 0)); page.paste(name(words, 256, 44, 30), (0, 0)); folder.put('title/' + file, page, None, 128)
    # what the tree of advancements stands on: a plan with nothing on it yet
    for file, back, rule in (('stone', (14, 15, 30), (46, 62, 92)), ('adventure', (12, 22, 30), (34, 86, 92)), ('husbandry', (18, 20, 24), (76, 78, 44)), ('nether', (32, 12, 20), (116, 42, 46)), ('end', (22, 14, 34), (84, 60, 116))):
        a, b = grid(16, 16); far = np.minimum(np.minimum(a, 16 - a), np.minimum(b, 16 - b)); folder.put('advancements/backgrounds/' + file, picture([(back, np.ones_like(a)), (rule, 0.55 * (far < 0.25)), (rule, 0.95 * ((np.minimum(a, 16 - a) + np.minimum(b, 16 - b)) < 1.6)), (rule, 0.22 * ((np.abs(a - 8) < 0.13) | (np.abs(b - 8) < 0.13)))]))
    page = Image.new('RGBA', (512, 64), (0, 0, 0, 0)); page.paste(edition('JAVA EDITION', font, 128, 14, 9), (0, 0)); folder.put('title/edition', page, None, 64)


if __name__ == '__main__':
    root, font = sys.argv[1], sys.argv[2]
    client = Folder(f'{root}/assets/agalarhack/textures/gui/sprites/cyberpunk', True); gui = f'{root}/skins/cyberpunk/assets/minecraft/textures/gui'
    pack, pictures = Folder(f'{gui}/sprites', True), Folder(gui, True); own(client); theirs(pack); whole(pictures, font)
    for folder in (client, pack, pictures): print(os.path.relpath(folder.root, root), folder.count, 'files', folder.bytes // 1024, 'KiB')
