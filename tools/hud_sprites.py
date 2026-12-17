"""Draws the HUD sprites registered in src/main/resources/font-images.yml into
resourcepack/assets/mcparty/textures/hud/.

Pill tiles are white: the text colour tints them, so one set serves every tone. Rule tiles and the sidebar title
carry their own saturated gold (TITLE_BANDS) and are drawn untinted. Each tile's
last column is opaque, so its advance is width + 1 and the markup follows every tile with a -1 space.
Icons (coin, star, time, check and the Antwar ones) are 9 px toned icons in the style of the item icons; the
queen_bar_<0..10> health bars of the Antwar queens keep an ink outline.

Run from the repository root: python tools/hud_sprites.py [preview.png]
"""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from palette import INK, RAMPS, RULE_SHADOW, TITLE_BANDS, WHITE  # noqa: E402
from small_font import GLYPHS, SPACE_ADVANCE  # noqa: E402
from ui_icons import blank, flat_colours, lint, place, toned  # noqa: E402

REPO = Path(__file__).resolve().parent.parent
OUT = REPO / "resourcepack/assets/mcparty/textures/hud"

# Pill: 7 rows, y to y+6 of a text line, round the small capitals (y+1..y+5) with a pixel to spare, so the
# lines above and below keep a gap; Vietnamese marks stand above it. Flat and square: one tone, no gradient.
PILL_H = 7
RULE_H = 9
RULE_LINE = TITLE_BANDS[1]
TITLE_TEXT = "◆ MCPARTY ◆"
MIDS = {"pill": (1, 2, 4, 8, 16, 32), "rule": (1, 2, 4, 8, 16, 32, 64)}


def pill_column():
    return [WHITE + (255,)] * PILL_H


def tile(columns):
    image = Image.new("RGBA", (len(columns), len(columns[0])), (0, 0, 0, 0))
    for x, column in enumerate(columns):
        for y, colour in enumerate(column):
            image.putpixel((x, y), colour)
    return image


def band(row, height):
    """Title band of a row in a shape `height` rows tall: rows split 2/2/1 for 5, the last band the darkest."""
    return TITLE_BANDS[row * len(TITLE_BANDS) // height]


def rule_column():
    column = [(0, 0, 0, 0)] * RULE_H
    column[4], column[5] = RULE_LINE + (255,), RULE_SHADOW + (255,)
    return column


def rule_end(mirror):
    """5x5 diamond on rows 2-6 in the title bands, joined to the line on row 5."""
    shape = ["..#..", ".###.", "#####", ".###.", "..#.."]
    columns = [[(0, 0, 0, 0)] * RULE_H for _ in range(5)]
    for r, line in enumerate(shape):
        for c, cell in enumerate(line):
            if cell == "#":
                columns[c][r + 2] = band(r, len(shape)) + (255,)
    columns[4][5] = RULE_SHADOW + (255,)
    return columns[::-1] if mirror else columns


def title():
    """TITLE_TEXT in the small font's capitals in the three title bands, over a clear bottom row so the glyph can
    sit one pixel below the line top (ascent 6 needs 6 rows)."""
    columns = []
    for i, ch in enumerate(TITLE_TEXT):
        if ch == " ":
            columns += [None] * SPACE_ADVANCE
            continue
        rows = GLYPHS[ch]
        columns += [[line[x] for line in rows] for x in range(len(rows[0]))]
        if i + 1 < len(TITLE_TEXT) and TITLE_TEXT[i + 1] != " ":
            columns.append(None)
    height = len(GLYPHS["M"])
    image = Image.new("RGBA", (len(columns), height + 1), (0, 0, 0, 0))
    for x, column in enumerate(columns):
        for y, cell in enumerate(column or []):
            if cell == "#":
                image.putpixel((x, y), band(y, height) + (255,))
    return image


# Icons: 9x9 toned layers drawn like the item icons (tools/ui_icons.py), so sidebar, bars and hotbar share one
# style. A sidebar row is 9 px and its text leaves its last row empty, so a 9 px icon from one row above the
# capitals to the descender row keeps a pixel free above and below; a taller one touches the next line. A body of
# at most 7x7 leaves room for the outline. '#' is the shaded body, other letters flat DETAIL colours.
HUD_SIZE = 9
SWAP_ARROW = ["........#...", "........##..", "###########.", "############", "###########.", "........##..",
              "........#..."]
OCTAGON = ["..###..", ".#####.", "#######", "#######", "#######", ".#####.", "..###.."]
ICONS = {
    "coin": [("gold", place(OCTAGON, ["g", "g", "g"], (2, 2)), 3)],
    "star": [("gold", [
        "...#...",
        "...#...",
        "#######",
        ".#####.",
        "..###..",
        ".##.##.",
        ".#...#.",
    ], 3)],
    "time": [("white", place(OCTAGON, ["K..", "K..", "KKK"], (3, 1)), 2)],
    "check": [("green", [
        ".....##",
        "....###",
        "#..###.",
        "#####..",
        ".###...",
        "..#....",
    ], 3)],
    # Antwar: the queen core (tiara over its gem), kills, and what the ores give
    "queen": [("violet", place(blank(7, 7), ["#######", "#######", ".#####.", "..###..", "...#..."], (0, 2)), 3),
              ("gold", place(blank(7, 7), ["#..#..#", "#######"], (0, 0)), 2)],
    # Blade with a gold guard drawn on it as detail (a guard layer of its own drowns in outline at this size)
    "sword": [("steel", [
        ".....##",
        "....###",
        "...###.",
        "G.###..",
        "GG##...",
        ".GG....",
    ], 2), ("wood", place(blank(7, 7), ["#"], (0, 6)), 0)],
    "heart": [("red", [
        ".##.##.",
        "#######",
        "#######",
        ".#####.",
        "..###..",
        "...#...",
    ], 3)],
    "tnt": [("red", [
        "#######",
        "WWWWWWW",
        "WKWKWKW",
        "WWWWWWW",
        "#######",
        "#######",
    ], 2)],
    "armor": [("steel", [
        "##...##",
        "###.###",
        "#######",
        ".#####.",
        ".#####.",
        ".#####.",
    ], 2)],
    "diamond": [("blue", [
        ".#####.",
        "#######",
        ".#####.",
        "..###..",
        "...#...",
    ], 3)],
    "scout": [("violet", [
        "..#..",
        ".###.",
        "#####",
        "#####",
        "#####",
        ".###.",
        "..#..",
    ], 3)],
    # Board swap event, between the two players' heads in a title: two arrows passing each other on 14 rows, since
    # 9 rows only hold a cross (titles have no neighbour line to touch)
    "swap": [("gold", place(blank(12, 12), SWAP_ARROW, (0, 0)), 2),
             ("magenta", place(blank(12, 12), [row[::-1] for row in SWAP_ARROW], (0, 5)), 2)],
}

# Queen health bar: BAR_CELLS cells of 3x5 between ink lines; full cells green, then gold, then red as they run
# out, empty cells a dark slot
BAR_CELLS = 10
BAR_CELL_W, BAR_CELL_H = 3, 5
BAR_EMPTY = ((0x4A, 0x42, 0x57), (0x35, 0x2F, 0x40), (0x2A, 0x25, 0x33))


def queen_bar(filled):
    """A full ink frame with rounded corners round BAR_CELLS cells, {@code filled} of them lit."""
    ramp = RAMPS["green"] if filled * 10 >= BAR_CELLS * 6 else RAMPS["gold"] if filled * 10 >= BAR_CELLS * 3 \
        else RAMPS["red"]
    width = BAR_CELLS * (BAR_CELL_W + 1) + 1
    image = Image.new("RGBA", (width, BAR_CELL_H + 2), INK + (255,))
    for cell in range(BAR_CELLS):
        hi, mid, shade = ramp if cell < filled else BAR_EMPTY
        for dx in range(BAR_CELL_W):
            for y in range(BAR_CELL_H):
                colour = hi if y == 0 else shade if y == BAR_CELL_H - 1 else mid
                image.putpixel((1 + cell * (BAR_CELL_W + 1) + dx, 1 + y), colour + (255,))
    for corner in ((0, 0), (width - 1, 0), (0, BAR_CELL_H + 1), (width - 1, BAR_CELL_H + 1)):
        image.putpixel(corner, (0, 0, 0, 0))
    return image


def build():
    sprites = {
        "pill_l": tile([pill_column()] * 2),
        "pill_r": tile([pill_column()] * 2),
        "rule_l": tile(rule_end(mirror=False)),
        "title": title(),
        "rule_r": tile(rule_end(mirror=True)),
        # Divider between action-bar groups: a faint line over the text rows
        "div": tile([[(0, 0, 0, 0)] * 3 + [(255, 255, 255, 48)] * 8 + [(0, 0, 0, 0)] * 3]),
    }
    for width in MIDS["pill"]:
        sprites[f"pill_m{width}"] = tile([pill_column()] * width)
    for width in MIDS["rule"]:
        sprites[f"rule_m{width}"] = tile([rule_column()] * width)
    for name, layers in ICONS.items():
        # An icon taller than the HUD row (titles only) keeps its own square
        size = max(HUD_SIZE, max(len(rows) for _, rows, _ in layers) + 2)
        image = toned(layers, size)
        for problem in lint(name, image, flat_colours(layers)):
            print(problem)
        # Keep the full height so every icon shares one baseline; trim the width so it advances only its ink
        left, _, right, _ = image.getbbox()
        sprites[name] = image.crop((left, 0, right, size))
    for filled in range(BAR_CELLS + 1):
        sprites[f"queen_bar_{filled}"] = queen_bar(filled)
    OUT.mkdir(parents=True, exist_ok=True)
    for name, image in sprites.items():
        image.save(OUT / f"{name}.png")
    return sprites


def preview(sprites, out, zoom=12):
    names = ["coin", "star", "time", "check", "queen", "sword", "heart", "tnt", "armor", "diamond", "scout", "swap",
             "queen_bar_10", "queen_bar_5", "queen_bar_2", "pill_l", "pill_m4", "pill_r", "rule_l", "rule_m8", "rule_r", "div"]
    width = sum(sprites[n].width * zoom + 16 for n in names) + 16
    height = max(sprites[n].height for n in names) * zoom * 2 + 48
    sheet = Image.new("RGBA", (width, height), (0x3a, 0x5e, 0x8c, 255))
    for row, backdrop in enumerate(((0x8b, 0x8b, 0x8b, 255), (0x20, 0x22, 0x28, 255))):
        x, y = 16, 16 + row * (height // 2)
        for name in names:
            image = sprites[name].resize((sprites[name].width * zoom, sprites[name].height * zoom), Image.NEAREST)
            cell = Image.new("RGBA", image.size, backdrop)
            cell.alpha_composite(image)
            sheet.alpha_composite(cell, (x, y))
            x += image.width + 16
    sheet.save(out)


if __name__ == "__main__":
    built = build()
    print("wrote %d sprites to %s" % (len(built), OUT.relative_to(REPO)))
    if len(sys.argv) > 1:
        preview(built, sys.argv[1])
