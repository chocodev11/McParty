"""Mocks the McParty sidebars and the prep action bar at 4x from the real font and sprite PNGs, with the
client's metrics (Hud.displayScoreboardSidebar, BitmapProvider). Review it before changing HUD code.

Run from the repository root:
python tools/hud_preview.py <vanilla assets dir> <unifont.zip> out.png
"""
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
import glyph_widths as gw  # noqa: E402
from palette import BRAND, PILL, PILL_SHADOW  # noqa: E402

REPO = gw.REPO
HUD = REPO / "resourcepack/assets/mcparty/textures/hud"
ZOOM = 4
WHITE = (255, 255, 255)
GREY = (170, 170, 170)
DARK_GREY = (85, 85, 85)

# id: (png, scale, y-position) as registered in font-images.yml
SPRITES = {
    "pill_l": ("pill_l", 7, 7), "pill_r": ("pill_r", 7, 7),
    **{f"pill_m{w}": (f"pill_m{w}", 7, 7) for w in (1, 2, 4, 8, 16, 32)},
    "rule_l": ("rule_l", 9, 7), "rule_r": ("rule_r", 9, 7),
    **{f"rule_m{w}": (f"rule_m{w}", 9, 7) for w in (1, 2, 4, 8, 16, 32, 64)},
    "cap_l": ("bossbar_cap_l", 14, 10), "cap_r": ("bossbar_cap_r", 14, 10),
    **{f"mid{w}": (f"bossbar_mid_{w}", 14, 10) for w in (1, 2, 4, 8, 16, 32, 64)},
    "coin": ("coin", 9, 8), "star": ("star", 9, 8), "time": ("time", 9, 8), "check": ("check", 9, 8),
    "div": ("div", 14, 10),
}
X_OFFSET = {"div": 4}


class Sprite:
    def __init__(self, png, scale, ascent):
        self.image = Image.open(HUD / f"{png}.png").convert("RGBA")
        self.scale = scale / self.image.height
        self.ascent = ascent
        opaque = [x for x in range(self.image.width) for y in range(self.image.height)
                  if self.image.getpixel((x, y))[3]]
        self.advance = int(0.5 + (max(opaque) + 1) * self.scale) + 1


class Fonts:
    def __init__(self, assets, unifont):
        self.default = gw.vanilla(assets, unifont)
        self.small = gw.repo_font("small", self.default)
        self.sprites = {name: Sprite(*spec) for name, spec in SPRITES.items()}


# A run is a list of segments: ("text", font, text, colour[, shadow]), ("sprite", name, tint or None), ("space", px)
def text(s, colour=WHITE, font="default", shadow=None):
    return [("text", font, s, colour, shadow)]


def sprite(name, tint=None):
    return [("sprite", name, tint)]


def space(px):
    return [("space", px)]


def tiles(px, prefix, largest, tint):
    """Binary run of mid tiles covering px, each followed by -1 (tile advance is width + 1)."""
    run = []
    for width in sorted((w for w in (1, 2, 4, 8, 16, 32, 64) if w <= largest), reverse=True):
        while px >= width:
            run += sprite(f"{prefix}{width}", tint) + space(-1)
            px -= width
    return run


def width(fonts, run):
    total = 0
    for segment in run:
        if segment[0] == "text":
            glyphs = fonts.small if segment[1] == "small" else fonts.default
            total += gw.width(glyphs, segment[2])
        elif segment[0] == "sprite":
            total += fonts.sprites[segment[1]].advance + X_OFFSET.get(segment[1], 0)
        elif segment[0] == "head":
            total += 8
        else:
            total += segment[1]
    return total


def pill(fonts, label, tone):
    s = gw.width(fonts.small, label)
    p = s + 5
    tint = PILL[tone]
    run = sprite("pill_l", tint) + space(-1) + tiles(p - 4, "pill_m", 32, tint) + sprite("pill_r", tint) + space(-1)
    return run + space(-(p - 3)) + text(label, WHITE, "small", PILL_SHADOW[tone]) + space(2)


def rule(px, tint=BRAND):
    return (sprite("rule_l", tint) + space(-1) + tiles(px - 10, "rule_m", 64, tint)
            + sprite("rule_r", tint) + space(-1))


def panel(fonts, content):
    w = width(fonts, content)
    t = w + 11
    background = sprite("cap_l") + space(-1) + tiles(w + 5, "mid", 64, None) + sprite("cap_r") + space(-1)
    return background + space(-(t - 6)) + content + space(5)


def head(seed):
    rng = random.Random(seed)
    skin = rng.choice([(198, 134, 99), (238, 190, 150), (120, 80, 55)])
    hair = rng.choice([(60, 40, 20), (230, 200, 90), (30, 30, 30), (180, 60, 30)])
    image = Image.new("RGBA", (8, 8), skin + (255,))
    for x in range(8):
        image.putpixel((x, 0), hair + (255,))
        image.putpixel((x, 1), hair + (255,))
    image.putpixel((0, 2), hair + (255,))
    image.putpixel((7, 2), hair + (255,))
    for x in (1, 5):
        image.putpixel((x, 4), (255, 255, 255, 255))
        image.putpixel((x + 1, 4), (60, 60, 160, 255))
    for x in (3, 4):
        image.putpixel((x, 6), (110, 60, 50, 255))
    return image


def draw_run(canvas, fonts, run, x, y, shadow=False):
    draw = ImageDraw.Draw(canvas)
    for segment in run:
        kind = segment[0]
        if kind == "space":
            x += segment[1]
        elif kind == "head":
            image = segment[1].resize((8 * ZOOM, 8 * ZOOM), Image.NEAREST)
            canvas.alpha_composite(image, (x * ZOOM, y * ZOOM))
            x += 8
        elif kind == "sprite":
            spr = fonts.sprites[segment[1]]
            x += X_OFFSET.get(segment[1], 0)
            image = spr.image
            if segment[2]:
                tint = segment[2]
                image = image.copy()
                pixels = image.load()
                for i in range(image.width):
                    for j in range(image.height):
                        r, g, b, a = pixels[i, j]
                        pixels[i, j] = (r * tint[0] // 255, g * tint[1] // 255, b * tint[2] // 255, a)
            size = (round(image.width * spr.scale * ZOOM), round(image.height * spr.scale * ZOOM))
            top = y + 7 - spr.ascent
            canvas.alpha_composite(image.resize(size, Image.NEAREST), (x * ZOOM, top * ZOOM))
            x += spr.advance
        else:
            glyphs = fonts.small if segment[1] == "small" else fonts.default
            colour = segment[3]
            dark = segment[4] or (tuple(c // 4 for c in colour) if shadow else None)
            x += gw.draw_text(draw, glyphs, segment[2], x, y, colour, ZOOM, shadow=dark)
    return x


def sidebar(fonts, title, lines):
    """Image of a right-anchored vanilla sidebar (blank score format) on a 240-wide gui strip."""
    gui_w = 240
    widths = [width(fonts, line) for line in lines]
    biggest = max([width(fonts, title)] + widths)
    height = len(lines) * 9
    canvas_h = height + 9 + 24
    canvas = Image.new("RGBA", (gui_w * ZOOM, canvas_h * ZOOM), (0, 0, 0, 0))
    for row in range(canvas_h):
        shade = 150 + row * 60 // canvas_h
        ImageDraw.Draw(canvas).rectangle([0, row * ZOOM, gui_w * ZOOM, (row + 1) * ZOOM], fill=(95, shade, 230, 255))
    bottom = 9 + 12 + height
    left = gui_w - biggest - 3
    right = gui_w - 3 + 2
    header_y = bottom - height
    overlay = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    od.rectangle([(left - 2) * ZOOM, (header_y - 10) * ZOOM, right * ZOOM - 1, (header_y - 1) * ZOOM - 1], fill=(0, 0, 0, 102))
    od.rectangle([(left - 2) * ZOOM, (header_y - 1) * ZOOM, right * ZOOM - 1, bottom * ZOOM - 1], fill=(0, 0, 0, 76))
    canvas.alpha_composite(overlay)
    draw_run(canvas, fonts, title, left + biggest // 2 - width(fonts, title) // 2, header_y - 9)
    for i, line in enumerate(lines):
        draw_run(canvas, fonts, line, left, bottom - (len(lines) - i) * 9)
    return canvas.crop(((left - 30) * ZOOM, 0, gui_w * ZOOM, canvas_h * ZOOM))


def with_rule(fonts, lines):
    w = max(width(fonts, line) for line in lines)
    return [rule(max(20, w - 1))] + lines


def board(fonts):
    title = text("◆ MCPARTY ◆", BRAND, "small")
    lines = [
        pill(fonts, "Ô", "context"),
        text("3/54"),
        [],
        pill(fonts, "HẠNG", "rank") + text(" #2"),
        [],
        pill(fonts, "TÀI SẢN", "wealth"),
        text("0 ") + sprite("star") + text("  138 ") + sprite("coin"),
        [],
        sprite("star") + text(" ô 17 · 20 ", GREY) + sprite("coin"),
        text("Vòng ", GREY) + text("2/4"),
    ]
    return sidebar(fonts, title, with_rule(fonts, lines))


def lobby(fonts):
    title = text("◆ MCPARTY ◆", BRAND, "small")
    lines = [
        pill(fonts, "BẢN ĐỒ", "context"),
        text("Đảo Nhiệt Đới"),
        [],
        pill(fonts, "NGƯỜI CHƠI", "rank") + text(" 2/8"),
        [],
        pill(fonts, "PARKOUR", "time"),
        text("1:23.45"),
        [],
        text("#a1b2c3d4", GREY),
    ]
    return sidebar(fonts, title, with_rule(fonts, lines))


def minigame(fonts):
    title = text("◆ MCPARTY ◆", BRAND, "small")
    rows = [("12", "Alice"), ("9", "Bob_the_Builder"), ("7", "Carol"), ("5", "Dave"), ("1", "Steve_1234567890")]
    col = max(gw.width(fonts.default, m) for m, _ in rows) + 3
    body = []
    for i, (metric, name) in enumerate(rows):
        own = i == len(rows) - 1
        body.append(text(metric) + space(col - gw.width(fonts.default, metric)) + [("head", head(name))]
                    + space(3) + text(name, BRAND if own else WHITE))
    lines = [
        pill(fonts, "TRÒ CHƠI", "context"),
        text("Color Chaos"),
        [],
        pill(fonts, "THỜI GIAN", "time"),
        text("1 phút 31 giây"),
        [],
        pill(fonts, "HẠNG", "rank") + text(" #8") + text("/12", GREY),
        *body,
        text("↓ 7 người", GREY),
    ]
    return sidebar(fonts, title, with_rule(fonts, lines))


def action_bar(fonts):
    content = (sprite("time") + text(" 9s") + sprite("div") + text(" ") + sprite("coin") + text(" 138", BRAND)
               + sprite("div") + text(" ") + sprite("check") + text(" ") + text("SẴN SÀNG", GREY, "small")
               + text(" 1/2"))
    run = panel(fonts, content)
    w = width(fonts, run)
    canvas = Image.new("RGBA", ((w + 40) * ZOOM, 30 * ZOOM), (95, 170, 230, 255))
    draw_run(canvas, fonts, run, 20, 10, shadow=True)
    return canvas


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    fonts = Fonts(sys.argv[1], sys.argv[2])
    parts = [board(fonts), lobby(fonts), minigame(fonts)]
    bar = action_bar(fonts)
    gap = 8 * ZOOM
    sheet_w = max(sum(p.width for p in parts) + gap * 4, bar.width + gap * 2)
    sheet_h = max(p.height for p in parts) + bar.height + gap * 3
    sheet = Image.new("RGBA", (sheet_w, sheet_h), (40, 44, 52, 255))
    x = gap
    for part in parts:
        sheet.alpha_composite(part, (x, gap))
        x += part.width + gap
    sheet.alpha_composite(bar, (gap, max(p.height for p in parts) + gap * 2))
    sheet.save(sys.argv[3])
    print("board widths ok; saved", sys.argv[3])
