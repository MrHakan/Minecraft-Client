"""The pieces of the ELDEN RING style: light that fades out to both sides, hairlines, thin frames, dark glass.

Nothing has a hard edge except the frames, and those are one pixel wide. Drawn at four times the size the
game asks for. The client's own pieces are white and get their colour in the game.
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'redacted'))
from sprites import Folder  # noqa: E402

UP = 4
GOLD, PALE, CREAM, NIGHT, MOSS, RED, GREEN, BLUE, AIR, STONE = (
    (201, 168, 92), (240, 222, 170), (230, 223, 200), (12, 12, 9), (36, 35, 26), (164, 42, 38), (74, 130, 74), (62, 104, 156), (150, 196, 206), (120, 114, 96))


def grid(w, h):
    ys, xs = np.mgrid[0:h * UP, 0:w * UP]
    return (xs + 0.5) / UP, (ys + 0.5) / UP


def soft(x, a, b):
    """0 up to a, 1 from b on, and smooth between."""
    t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)


def fading(x, w, reach, least=0.0): return least + (1 - least) * soft(np.minimum(x, w - x), 0, reach)


def line(y, at, width=0.55): return np.exp(-((y - at) / width) ** 2 * 1.6)


def picture(layers):
    """Puts (colour, strength) layers over each other, the first at the bottom."""
    h, w = layers[0][1].shape; rgb = np.zeros((h, w, 3)); alpha = np.zeros((h, w))
    for colour, strength in layers:
        s = np.clip(strength, 0, 1); out = s + alpha * (1 - s); keep = np.where(out > 0, s / np.maximum(out, 1e-6), 0)[..., None]
        rgb = np.asarray(colour, float) * keep + rgb * (1 - keep); alpha = out
    return Image.fromarray(np.dstack([rgb, alpha * 255]).round().clip(0, 255).astype(np.uint8), 'RGBA')


def edge(x, y, w, h, inset=0.5, width=0.5):
    """How much a point lies on the outline of a box."""
    far = np.minimum(np.minimum(x, w - x), np.minimum(y, h - y)); return np.exp(-((far - inset) / width) ** 2 * 1.6)


def corners(x, y, w, h, reach): return np.exp(-(np.minimum(x, w - x) + np.minimum(y, h - y)) / reach)


def diamond(x, y, cx, cy, r, blur=0.35): return 1 - soft(np.abs(x - cx) + np.abs(y - cy), r - blur, r + blur)


def star(size, r, width):
    """The client's own star, as a line: a square laid over the same square turned round."""
    f = 8; im = Image.new('L', (size * UP * f // 2,) * 2, 0); d = ImageDraw.Draw(im); s = UP * f / 2; c = size / 2
    for turn in (0, 45):
        p = [(c + r * np.cos(np.radians(turn + 45 + 90 * i)), c + r * np.sin(np.radians(turn + 45 + 90 * i))) for i in range(4)]
        d.line([(x * s, y * s) for x, y in p + p[:2]], fill=255, width=max(1, int(width * s)), joint='curve')
    return np.array(im.resize((size * UP, size * UP), Image.LANCZOS)) / 255


def ring(x, y, cx, cy, r, width): return np.exp(-((np.hypot(x - cx, y - cy) - r) / width) ** 2 * 1.6)


def own(folder):
    white = (255, 255, 255)
    x, y = grid(200, 20)
    glow = fading(x, 200, 78) * (0.40 + 0.34 * np.exp(-((y - 10) / 7.5) ** 2)); lines = fading(x, 200, 92) * (line(y, 0.6) + line(y, 19.4))
    folder.put('glow', picture([(white, glow * 0.72), (white, lines * 0.95)]))
    folder.put('band', picture([(white, fading(x, 200, 60))]))
    x, y = grid(200, 2); folder.put('hairline', picture([(white, fading(x, 200, 84) * line(y, 1.0, 0.6))]))
    x, y = grid(200, 2); folder.put('hairline_left', picture([(white, (1 - soft(x, 40, 200)) * line(y, 1.0, 0.6))]))
    x, y = grid(40, 20); folder.put('frame', picture([(white, edge(x, y, 40, 20) * (0.62 + 0.38 * corners(x, y, 40, 20, 5)))]), (40, 20, 6))
    inner = np.minimum(np.minimum(x, 40 - x), np.minimum(y, 20 - y))
    folder.put('well', picture([(white, 0.80 + 0.20 * (1 - soft(inner, 0, 6)))]), (40, 20, 7))
    x, y = grid(96, 64); far = np.minimum(np.minimum(x, 96 - x), np.minimum(y, 64 - y))
    folder.put('pane', picture([(white, soft(far, 0, 7))]), (96, 64, 16))
    x, y = grid(24, 24); far = np.minimum(np.minimum(x, 24 - x), np.minimum(y, 24 - y))
    folder.put('slot', picture([(white, 0.70 * soft(far, 0.4, 1.0) + 0.3 * (1 - soft(far, 0.8, 7)) * soft(far, 0.4, 1.0)), ]))
    folder.put('slot_edge', picture([(white, edge(x, y, 24, 24, 0.9, 0.45) * (0.45 + 0.55 * corners(x, y, 24, 24, 4)))]))
    halo = np.exp(-(np.maximum(np.abs(x - 12), np.abs(y - 12)) / 11.5) ** 6) * (0.35 + 0.5 * np.exp(-(np.hypot(x - 12, y - 12) / 9) ** 2))
    folder.put('halo', picture([(white, halo)]))
    x, y = grid(12, 12); folder.put('diamond', picture([(white, diamond(x, y, 6, 6, 5.4))]))
    folder.put('diamond_hollow', picture([(white, diamond(x, y, 6, 6, 5.4) * (1 - diamond(x, y, 6, 6, 3.5)))]))
    x, y = grid(40, 40); s = star(40, 11.5, 0.7)
    folder.put('emblem', picture([(white, 0.22 * (1 - soft(np.hypot(x - 20, y - 20), 14, 19))), (white, ring(x, y, 20, 20, 17.6, 0.6)), (white, 0.55 * ring(x, y, 20, 20, 15.2, 0.35)), (white, s * 0.9),
        (white, 0.8 * ring(x, y, 20, 20, 4.2, 0.5))]))
    folder.put('disc', picture([(white, 1 - soft(np.hypot(x - 20, y - 20), 17.4, 18.6))]))
    x, y = grid(60, 8); folder.put('bar', picture([(NIGHT, 0.86 * soft(np.minimum(y, 8 - y), 0.6, 1.4)), (white, (line(y, 1.0, 0.45) + line(y, 7.0, 0.45)) * 0.8), (white, line(np.minimum(x, 60 - x), 0.7, 0.45) * soft(np.minimum(y, 8 - y), 0.6, 1.2) * 0.9)]), (60, 8, (4, 2, 4, 2)))
    x, y = grid(8, 4); folder.put('bar_fill', picture([(white, np.ones_like(x)), ((0, 0, 0), 0.42 * soft(y, 1.2, 4)), (white, 0.3 * line(y, 0.6, 0.6))]), (8, 4, 1))
    # what stands behind the name of the game: a ring that was drawn with one hand, and what is left of a compass
    x, y = grid(180, 180); rng = np.random.default_rng(7); a = np.arctan2(y - 90, x - 90); worn = 0.55 + 0.45 * np.sin(a * 3 + 1.1) * np.sin(a * 7 + 0.4)
    grain = np.array(Image.fromarray((rng.random((90, 90)) * 255).astype(np.uint8)).resize((180 * UP, 180 * UP), Image.BICUBIC)) / 255; worn = np.clip(worn * (0.5 + 0.9 * grain), 0.08, 1)
    art = ring(x, y, 90, 90, 62, 0.8) * worn + 0.5 * ring(x, y, 90, 90, 58.5, 0.4) * worn + 0.8 * ring(x, y, 90, 74, 40, 0.7) * worn + 0.7 * ring(x, y, 90, 112, 30, 0.6) * worn
    for side in (-1, 1): art = art + 0.6 * ring(x, y, 90 + side * 26, 96, 36, 0.5) * worn * soft(88 - np.hypot(x - 90, y - 90), 0, 30)
    art = art + np.exp(-((x - 90) / 0.7) ** 2) * (1 - soft(np.abs(y - 90), 40, 88)) * 0.9 + np.exp(-((y - 126) / 0.6) ** 2) * (1 - soft(np.abs(x - 90), 20, 84)) * 0.5
    blur = np.array(Image.fromarray((np.clip(art, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(9))) / 255
    folder.put('ring', picture([(white, blur * 0.75), (white, art)]))


def theirs(folder):
    w = 'widget/'; ends = (200, 20, (60, 4, 60, 4)); x, y = grid(200, 20); lines = line(y, 0.6) + line(y, 19.4)
    def button(back, glow, rim, colour):
        side = fading(x, 200, 58, 0.22)
        return picture([(NIGHT, side * back), (GOLD, side * glow * (0.55 + 0.45 * np.exp(-((y - 10) / 7) ** 2))), (colour, fading(x, 200, 58, 0.12) * lines * rim)])
    for name in ('button', 'realms_button'):
        folder.put(w + name, button(0.66, 0.0, 0.42, STONE), ends); folder.put(w + name + '_highlighted', button(0.60, 0.46, 0.95, PALE), ends); folder.put(w + name + '_disabled', button(0.40, 0.0, 0.16, STONE), ends)
    for name, rim, tint in (('slider', 0.34, STONE), ('slider_highlighted', 0.75, GOLD)): folder.put(w + name, picture([(NIGHT, fading(x, 200, 40, 0.4) * 0.66), (tint, fading(x, 200, 30, 0.25) * line(y, 18.6, 0.6) * rim * 1.2), (tint, fading(x, 200, 30, 0.2) * line(y, 0.6) * rim * 0.5)]), ends)
    hx, hy = grid(8, 20)
    for name, colour in (('slider_handle', GOLD), ('slider_handle_highlighted', PALE)): folder.put(w + name, picture([(colour, 0.35 * np.exp(-((hx - 4) / 2.2) ** 2) * fading(hy, 20, 8)), (colour, diamond(hx, hy, 4, 17.2, 3.0) ), (colour, np.exp(-((hx - 4) / 0.45) ** 2) * fading(hy, 20, 9) * 0.8)]))
    framed = (200, 20, 6); fx, fy = x, y
    for name, colour, rim in (('text_field', STONE, 0.6), ('text_field_highlighted', GOLD, 1.0), ('preedit', STONE, 0.6)): folder.put(w + name, picture([(NIGHT, np.full_like(fx, 0.80)), (colour, edge(fx, fy, 200, 20) * (0.6 + 0.4 * corners(fx, fy, 200, 20, 6)) * rim)]), framed)
    cx, cy = grid(20, 20)
    for name in ('checkbox', 'checkbox_highlighted', 'checkbox_selected', 'checkbox_selected_highlighted'):
        rim = PALE if 'high' in name else STONE; layers = [(NIGHT, 0.8 * soft(np.minimum(np.minimum(cx, 20 - cx), np.minimum(cy, 20 - cy)), 2, 3)), (rim, edge(cx, cy, 20, 20, 2.6, 0.5))]
        if 'selected' in name: layers += [(GOLD, 0.4 * np.exp(-(np.hypot(cx - 10, cy - 10) / 5) ** 2)), (PALE if 'high' in name else GOLD, diamond(cx, cy, 10, 10, 5.0))]
        folder.put(w + name, picture(layers))
    cx, cy = grid(14, 14)
    for name, colour in (('cross_button', STONE), ('cross_button_highlighted', PALE)):
        cross = np.exp(-((cx - cy) / 0.9) ** 2) + np.exp(-((cx + cy - 14) / 0.9) ** 2); inside = 1 - soft(np.maximum(np.abs(cx - 7), np.abs(cy - 7)), 3.2, 3.8)
        folder.put(w + name, picture([(NIGHT, np.full_like(cx, 0.72)), (colour, edge(cx, cy, 14, 14)), (colour, cross * inside)]))
    tx, ty = grid(130, 24)
    for name in ('tab', 'tab_highlighted', 'tab_selected', 'tab_selected_highlighted'):
        chosen, hot = 'selected' in name, 'highlighted' in name; colour = PALE if hot else GOLD if chosen else STONE
        folder.put(w + name, picture([(NIGHT, fading(tx, 130, 24, 0.2) * (0.72 if chosen else 0.5)), (GOLD, fading(tx, 130, 40) * soft(ty, 6, 24) * (0.42 if chosen else 0.12 if hot else 0)), (colour, fading(tx, 130, 46) * line(ty, 23.3, 0.6) * (1.0 if chosen else 0.4))]), (130, 24, (30, 4, 30, 2)))
    sx, sy = grid(6, 32); folder.put(w + 'scroller', picture([(GOLD, np.exp(-((sx - 3) / 1.1) ** 2) * fading(sy, 32, 4))]), (6, 32, (1, 5, 1, 5))); folder.put(w + 'scroller_background', picture([(STONE, np.exp(-((sx - 3) / 0.5) ** 2) * 0.5 * fading(sy, 32, 5))]), (6, 32, (1, 6, 1, 6)))
    px, py = grid(23, 13)
    for name in ('page_backward', 'page_backward_highlighted', 'page_forward', 'page_forward_highlighted'):
        q = px if 'back' in name else 23 - px; arrow = (np.abs(py - 6.5) < (q - 5) * 0.7) * (q < 12) * 1.0; arrow = np.array(Image.fromarray((arrow * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1))) / 255
        folder.put(w + name, picture([(PALE if 'high' in name else GOLD, arrow), (PALE if 'high' in name else GOLD, np.exp(-((py - 6.5) / 0.45) ** 2) * soft(q, 10, 12) * (1 - soft(q, 14, 22)))]))

    h = 'hud/'; bx, by = grid(182, 22); wells = sum((edge(bx - 1 - i * 20, by - 1, 20, 20, 0.8, 0.4) * ((bx >= 1 + i * 20) & (bx < 21 + i * 20)) for i in range(9)))
    folder.put(h + 'hotbar', picture([(NIGHT, np.full_like(bx, 0.72)), (STONE, wells * 0.6)]))
    qx, qy = grid(24, 23); folder.put(h + 'hotbar_selection', picture([(GOLD, 0.45 * np.exp(-(np.hypot(qx - 12, qy - 11.5) / 9) ** 2)), (PALE, edge(qx, qy, 24, 23, 1.2, 0.6))]))
    for side in ('left', 'right'):
        ox, oy = grid(29, 24); z = ox if side == 'left' else 29 - ox; far = np.minimum(np.minimum(z, 22 - z), np.minimum(oy - 1, 23 - oy)); folder.put(h + 'hotbar_offhand_' + side, picture([(NIGHT, 0.72 * (far > 0)), (STONE, np.exp(-((far - 0.8) / 0.4) ** 2) * 0.8 * (far > 0))]))
    vx, vy = grid(182, 5)
    def bar(colour): return picture([(colour, soft(np.minimum(vy, 5 - vy), 1.1, 1.6) * (np.minimum(vx, 182 - vx) > 1)), ((0, 0, 0), 0.4 * soft(vy, 2.4, 4) * soft(np.minimum(vy, 5 - vy), 1.1, 1.6) * (np.minimum(vx, 182 - vx) > 1))])
    back = picture([(NIGHT, 0.8 * soft(np.minimum(vy, 5 - vy), 0.4, 0.9)), (STONE, 0.8 * (line(vy, 0.7, 0.35) + line(vy, 4.3, 0.35))), (GOLD, np.exp(-((np.minimum(vx, 182 - vx) - 0.6) / 0.4) ** 2) * soft(np.minimum(vy, 5 - vy), 0.2, 0.6))])
    folder.put(h + 'experience_bar_background', back); folder.put(h + 'experience_bar_progress', bar(GOLD)); folder.put(h + 'jump_bar_background', back); folder.put(h + 'jump_bar_cooldown', bar(STONE)); folder.put(h + 'jump_bar_progress', bar(BLUE))
    nx, ny = grid(9, 9)
    def gem(colour, amount, rim=STONE):
        body = diamond(nx, ny, 4.5, 4.5, 3.5); body = body * (nx < 4.5) if amount == 'half' else body
        return picture([(NIGHT, 0.85 * diamond(nx, ny, 4.5, 4.5, 4.4)), (rim, diamond(nx, ny, 4.5, 4.5, 4.4) * (1 - diamond(nx, ny, 4.5, 4.5, 3.6)))] + ([] if amount == 'empty' else [(colour, body), (PALE, 0.35 * diamond(nx, ny, 3.6, 3.4, 1.4))]))
    for name in ('container', 'container_blinking', 'container_hardcore', 'container_hardcore_blinking', 'vehicle_container'): folder.put(h + 'heart/' + name, gem(None, 'empty', PALE if 'blink' in name else STONE))
    for kind, colour in (('', RED), ('poisoned_', (134, 140, 40)), ('withered_', (84, 80, 74)), ('absorbing_', GOLD), ('frozen_', AIR)):
        for hard in ('', 'hardcore_'):
            for amount in ('full', 'half'):
                for blinking in ('', '_blinking'): folder.put(f'{h}heart/{kind}{hard}{amount}{blinking}', gem(PALE if blinking else colour, amount, PALE if hard else STONE))
    for amount in ('full', 'half'): folder.put(f'{h}heart/vehicle_{amount}', gem((170, 104, 48), amount))
    for hunger in ('', '_hunger'):
        for amount in ('empty', 'full', 'half'): folder.put(f'{h}food_{amount}{hunger}', gem((134, 140, 40) if hunger else GREEN, amount))
    for amount in ('empty', 'full', 'half'): folder.put(f'{h}armor_{amount}', gem(BLUE, amount))
    folder.put(h + 'air', gem(AIR, 'full')); folder.put(h + 'air_bursting', gem(AIR, 'half')); folder.put(h + 'air_empty', gem(None, 'empty'))
    ex, ey = grid(24, 24)
    for name, rim in (('effect_background', STONE), ('effect_background_ambient', GOLD)): folder.put(h + name, picture([(NIGHT, 0.74 * soft(np.minimum(np.minimum(ex, 24 - ex), np.minimum(ey, 24 - ey)), 0.6, 1.4)), (rim, edge(ex, ey, 24, 24, 1.2, 0.45) * 0.9)]))

    def dark(w0, h0, rim=STONE, strength=0.9, back=0.92):
        a, b = grid(w0, h0); far = np.minimum(np.minimum(a, w0 - a), np.minimum(b, h0 - b)); return picture([(NIGHT, back * soft(far, 0.2, 1.2)), (MOSS, 0.5 * soft(b, h0 * 0.35, h0 * 1.2) * soft(far, 0.2, 1.2)), (rim, edge(a, b, w0, h0, 1.0, 0.45) * (0.5 + 0.5 * corners(a, b, w0, h0, 8)) * strength)])
    folder.put('tooltip/background', dark(100, 100), (100, 100, 9)); folder.put('tooltip/frame', picture([(NIGHT, np.zeros((400, 400)))]), (100, 100, 10))
    def notice(h0, paper):
        a, b = grid(160, h0); fade = 0.35 + 0.65 * soft(a, 0, 50); lines = (line(b, 1.0) + line(b, h0 - 1.0)) * soft(a, 6, 90)
        return picture([(paper, fade * (0.96 if paper != NIGHT else 0.82) * soft(np.minimum(b, h0 - b), 0.2, 1)), (GOLD, lines * 0.9)])
    for name, h0 in (('advancement', 32), ('recipe', 32), ('system', 64), ('tutorial', 32), ('now_playing', 32)):
        folder.put('toast/' + name, notice(h0, (206, 196, 164) if name in ('recipe', 'tutorial') else NIGHT), None if name in ('advancement', 'recipe') else (160, 64, (17, 30, 4, 4)) if name == 'system' else (160, 32, 4))
    folder.put('popup/background', dark(236, 34), (236, 34, 10))
    zx, zy = grid(24, 24)
    folder.put('container/slot_highlight_back', picture([(GOLD, 0.40 * np.exp(-(np.hypot(zx - 12, zy - 12) / 9.5) ** 2) * (np.maximum(np.abs(zx - 12), np.abs(zy - 12)) < 9))]), (24, 24, 4)); folder.put('container/slot_highlight_front', picture([(PALE, np.exp(-((np.maximum(np.abs(zx - 12), np.abs(zy - 12)) - 8.7) / 0.5) ** 2) * 0.95)]), (24, 24, 4))
    for name, colour in {'pink': (190, 90, 130), 'blue': BLUE, 'red': RED, 'green': GREEN, 'yellow': GOLD, 'purple': (120, 84, 156), 'white': CREAM}.items(): folder.put(f'boss_bar/{name}_background', back); folder.put(f'boss_bar/{name}_progress', bar(colour))


def lettering(words, font, w, h, size, spread, gold=True):
    """Letters of old gold: light from above, worn, with a dim glow round them."""
    f = UP * 2; face = ImageFont.truetype(font, int(size * f)); mask = Image.new('L', (w * f, h * f), 0); draw = ImageDraw.Draw(mask)
    widths = [draw.textlength(c, font=face) + spread * f for c in words]; at = (w * f - sum(widths) + spread * f) / 2; box = draw.textbbox((0, 0), 'N', font=face); top = (h * f - box[1] - box[3]) / 2
    for c, step in zip(words, widths): draw.text((at, top), c, font=face, fill=255); at += step
    body = np.array(mask) / 255; ys, xs = np.mgrid[0:h * f, 0:w * f]; rng = np.random.default_rng(3)
    wear = np.array(Image.fromarray((rng.random((h * 3, w * 3)) * 255).astype(np.uint8)).resize((w * f, h * f), Image.BICUBIC)) / 255
    t = np.clip((ys / f - (h - size) / 2) / size, 0, 1); shade = 1.12 - 0.62 * t + 0.34 * (wear - 0.5)
    rgb = np.asarray((214, 186, 112) if gold else CREAM, float) * np.clip(shade, 0.35, 1.18)[..., None]
    rim = body - np.array(mask.filter(ImageFilter.MinFilter(5))) / 255; rgb = rgb * (1 - rim[..., None] * 0.35)
    glow = np.array(mask.filter(ImageFilter.GaussianBlur(f * 3))) / 255 * 0.55
    out = np.dstack([np.where(body[..., None] > 0.02, rgb, np.asarray((150, 110, 40), float)), np.maximum(body, glow * (1 - body)) * 255]).clip(0, 255).astype(np.uint8)
    return Image.fromarray(out, 'RGBA').resize((w * UP, h * UP), Image.LANCZOS)


def whole(folder, font):
    def flat(colour, alpha): return Image.new('RGBA', (16, 16), (*colour, alpha))
    folder.put('menu_background', flat(NIGHT, 0)); folder.put('menu_list_background', flat(NIGHT, 104)); folder.put('inworld_menu_background', flat(NIGHT, 90)); folder.put('inworld_menu_list_background', flat(NIGHT, 104)); folder.put('tab_header_background', flat(NIGHT, 170))
    for place in ('', 'inworld_'):
        for name in ('header_separator', 'footer_separator'): a, b = grid(32, 2); folder.put(place + name, picture([(GOLD, line(b, 1.0, 0.6) * 0.55)]))
    for name, words in (('minecraft', 'MINECRAFT'), ('minceraft', 'MINCERAFT')):
        page = Image.new('RGBA', (1024, 256), (0, 0, 0, 0)); page.paste(lettering(words, font, 256, 44, 31, 1.6), (0, 0)); folder.put('title/' + name, page, None, 128)
    page = Image.new('RGBA', (512, 64), (0, 0, 0, 0)); page.paste(lettering('JAVA EDITION', font, 128, 14, 7.5, 1.4, False), (0, 0)); folder.put('title/edition', page, None, 64)


if __name__ == '__main__':
    root, font = sys.argv[1], sys.argv[2]
    client = Folder(f'{root}/assets/agalarhack/textures/gui/sprites/elden', True); gui = f'{root}/skins/elden/assets/minecraft/textures/gui'
    pack, pictures = Folder(f'{gui}/sprites', True), Folder(gui, True); own(client); theirs(pack); whole(pictures, font)
    for folder in (client, pack, pictures): print(os.path.relpath(folder.root, root), folder.count, 'files', folder.bytes // 1024, 'KiB')
