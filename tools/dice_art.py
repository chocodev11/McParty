"""Draws McParty's dice. For every face DiceSkin ships: a 16x16 face texture, shown on all six sides of the cube and
as the action-bar glyph (font-images.yml), the cube's model and an item definition that shows the cube everywhere but
in the GUI. There each skin has one 16x16 icon, an isometric die with pips that carries no number.

Run from the repository root: python tools/dice_art.py [preview.png]
"""
import json
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from palette import BRAND_HI, INK, TITLE_BANDS, TONES  # noqa: E402

REPO = Path(__file__).resolve().parent.parent
ASSETS = REPO / "resourcepack/assets/mcparty"

# skin (DiceSkin name, '' for STANDARD): frame tone, faces
SKINS = {
    "": ("red", range(1, 7)),
    "bronze": ("wood", range(1, 4)),
    "silver": ("steel", range(2, 6)),
    "gold": ("gold", range(4, 7)),
    "chaos": ("violet", range(-3, 7)),
}
# The title font's digits, one row taller so they fill the face; negatives get narrower ones so the minus keeps a
# white gap from the digit
DIGITS = {
    "0": [".####.", "##..##", "##..##", "##.###", "###.##", "##..##", "##..##", ".####."],
    "1": ["..##..", ".###..", "####..", "..##..", "..##..", "..##..", "..##..", "######"],
    "2": [".####.", "##..##", "....##", "...##.", "..##..", ".##...", "##....", "######"],
    "3": [".####.", "##..##", "....##", "..###.", "....##", "....##", "##..##", ".####."],
    "4": ["...###", "..####", ".##.##", "##..##", "######", "....##", "....##", "....##"],
    "5": ["######", "##....", "##....", "#####.", "....##", "....##", "##..##", ".####."],
    "6": [".####.", "##....", "##....", "#####.", "##..##", "##..##", "##..##", ".####."],
}
NARROW = {
    "1": [".##.", "###.", ".##.", ".##.", ".##.", ".##.", ".##.", "####"],
    "2": [".###.", "##.##", "...##", "..##.", ".##..", "##...", "##...", "#####"],
    "3": ["####.", "...##", "...##", ".###.", "...##", "...##", "...##", "####."],
}
MINUS = ["..", "..", "..", "##", "##", "..", "..", ".."]
# White of a face, top to bottom: highlight along the top and left, body, the cooler lower rows and the inner edge
# along the right and bottom, which the number's shadow shares
FACE_HI = (0xFF, 0xFF, 0xFF)
FACE = (0xF3, 0xF7, 0xFC)
FACE_LOW = (0xDC, 0xE7, 0xF3)
FACE_EDGE = (0xC4, 0xD4, 0xE8)
FRAME = 2
SIDES = ((1, 0), (-1, 0), (0, 1), (0, -1))
# Icon pips as (column, row) on a 7x7 side face; the top face's one pip sits in its middle
LEFT_PIPS = ((2, 2), (4, 4))
RIGHT_PIPS = ((1, 1), (3, 3), (5, 5))


def icon_id(skin):
    return f"dice_{skin}_icon" if skin else "dice_icon"


def asset_id(skin, face):
    if not skin:
        return f"dice_{face}"
    return f"dice_{skin}_{'m%d' % -face if face < 0 else face}"


def number(face):
    """Cells of a face's number from its top-left, width and height."""
    if face < 0:
        parts = [(MINUS, 3), (NARROW[str(-face)], 0)]
    else:
        parts = [(DIGITS[str(face)], 0)]
    cells, x = set(), 0
    for rows, gap in parts:
        cells |= {(x + dx, y) for y, line in enumerate(rows) for dx, c in enumerate(line) if c == "#"}
        x += len(rows[0]) + gap
    return cells, x, len(DIGITS["0"])


def put_number(pixels, face, left, top, width, height):
    """Draws the outlined number centred in the box and returns its outline cells. Positive numbers take the title
    bands (yellow over gold, an orange lower edge), negative ones red."""
    cells, w, h = number(face)
    ox, oy = left + (width - w) // 2, top + (height - h) // 2
    fill = {(x + ox, y + oy) for x, y in cells}
    ring = {(x + dx, y + dy) for x, y in fill for dx in (-1, 0, 1) for dy in (-1, 0, 1)} - fill
    if face < 0:
        ramp = TONES["red"]
        light, upper, lower, edge = ramp[7], ramp[6], ramp[5], ramp[4]
    else:
        light, (upper, lower, edge) = BRAND_HI, TITLE_BANDS
    split = oy + h // 2
    for cell in ring:
        pixels[cell] = INK
    for x, y in fill:
        if (x, y + 1) not in fill:
            pixels[(x, y)] = edge
        elif (x, y - 1) not in fill and y < split:
            pixels[(x, y)] = light
        else:
            pixels[(x, y)] = upper if y < split else lower
    return fill, ring


def white_face(pixels, left, top, right, bottom):
    for y in range(top, bottom + 1):
        for x in range(left, right + 1):
            if x == right or y == bottom:
                colour = FACE_EDGE
            elif x == left or y == top:
                colour = FACE_HI
            else:
                colour = FACE_LOW if y > bottom - 4 else FACE
            pixels[(x, y)] = colour


def cast_shadow(pixels, fill, ring, left, top, right, bottom):
    """The number's one-pixel shadow down and right on the white face."""
    for x, y in ring:
        cell = (x + 1, y + 1)
        if cell not in fill and cell not in ring and left <= cell[0] <= right and top <= cell[1] <= bottom:
            pixels[cell] = FACE_EDGE


def image_of(pixels):
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for cell, colour in pixels.items():
        image.putpixel(cell, colour + (255,))
    return image


def face_texture(tone, face):
    """A face of the cube: a bevelled frame in the skin's tone (lit top and left, dark bottom and right) round a
    cool white face holding the number. A model gets no dark outline, which would wrap round the cube."""
    ramp = TONES[tone]
    pixels = {}
    for y in range(16):
        for x in range(16):
            depth = min(x, y, 15 - x, 15 - y)
            if depth >= FRAME:
                continue
            lit = y == depth or (x == depth and y < 15 - depth)
            if depth == 0:
                pixels[(x, y)] = ramp[7] if y == 0 else ramp[6] if lit else ramp[2]
            else:
                pixels[(x, y)] = ramp[5] if lit else ramp[3]
    inner = (FRAME, FRAME, 15 - FRAME, 15 - FRAME)
    white_face(pixels, *inner)
    fill, ring = put_number(pixels, face, FRAME, FRAME, 16 - 2 * FRAME, 16 - 2 * FRAME)
    cast_shadow(pixels, fill, ring, *inner)
    return image_of(pixels)


def icon(tone):
    """A skin's inventory icon: the cube seen from above a corner, its faces white inside a frame of the skin's tone,
    lit on the left, pips in the tone's dark shade, ringed in the tone's two outline shades like every item icon."""
    ramp = TONES[tone]
    top = set()
    for y in range(1, 8):
        half = 2 * min(y, 8 - y) - 1
        top |= {(x, y) for x in range(8 - half, 8 + half)}
    # Side faces: 7 columns of 7 rows, stepping down a pixel every two columns towards the near edge
    left, right = {}, {}
    for i in range(7):
        drop = 5 + (i + 1) // 2
        for k in range(7):
            left[(i, k)] = (1 + i, drop + k)
            right[(i, k)] = (14 - i, drop + k)
    solid = top | set(left.values()) | set(right.values())
    ring = {(x + dx, y + dy) for x, y in solid for dx in (-1, 0, 1) for dy in (-1, 0, 1)} - solid
    split = round(0.6 * 16)
    pixels = {cell: ramp[1] if cell[1] < split else ramp[0] for cell in ring}
    for x, y in top:
        edge = any((x + dx, y + dy) not in top for dx, dy in SIDES)
        pixels[(x, y)] = ramp[7] if edge else FACE_HI
    for face, lit in ((left, True), (right, False)):
        for (i, k), cell in face.items():
            if i in (0, 6) or k in (0, 6):
                pixels[cell] = ramp[5] if lit else ramp[3]
            elif lit:
                pixels[cell] = FACE if k < 4 else FACE_LOW
            else:
                pixels[cell] = FACE_LOW if k < 4 else FACE_EDGE
    pip = ramp[2]
    for cell in ((7, 4), (8, 4)):
        pixels[cell] = pip
    for spot in LEFT_PIPS:
        pixels[left[spot]] = pip
    for spot in RIGHT_PIPS:
        pixels[right[spot]] = pip
    return image_of(pixels)


def cube_model(name):
    texture = f"mcparty:item/{name}"
    sides = {side: {"uv": [0, 0, 16, 16], "texture": "#0"} for side in ("north", "east", "south", "west", "up", "down")}
    # DiceHatService and DicePresenter place the die by this box: 14 wide, standing on y 0
    return {"textures": {"0": texture, "particle": texture},
            "elements": [{"from": [1, 0, 1], "to": [15, 14, 15], "faces": sides}]}


def item_definition(name, icon_name):
    return {"model": {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"mcparty:item/{icon_name}"}}],
        "fallback": {"type": "minecraft:model", "model": f"mcparty:item/{name}"},
    }}


def write_json(path, data):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def build():
    """Face textures by asset id, then icons by skin."""
    faces = {asset_id(skin, face): face_texture(tone, face) for skin, (tone, range_) in SKINS.items() for face in range_}
    icons = {icon_id(skin): icon(tone) for skin, (tone, _) in SKINS.items()}
    return faces, icons


def preview(images, out, zoom=6):
    """Every image large, then at 1x."""
    cell = 16 * zoom + 6
    canvas = Image.new("RGBA", (12 + len(images) * cell, 12 + cell + 22), (0x8b, 0x8b, 0x8b, 255))
    for i, image in enumerate(images.values()):
        x = 12 + i * cell
        canvas.alpha_composite(image.resize((16 * zoom, 16 * zoom), Image.NEAREST), (x, 12))
        canvas.alpha_composite(image, (x, 12 + cell))
    canvas.save(out)


if __name__ == "__main__":
    faces, icons = build()
    for skin, (_, range_) in SKINS.items():
        for face in range_:
            name = asset_id(skin, face)
            faces[name].save(ASSETS / f"textures/item/{name}.png")
            write_json(ASSETS / f"models/item/{name}.json", cube_model(name))
            write_json(ASSETS / f"items/{name}.json", item_definition(name, icon_id(skin)))
    for name, image in icons.items():
        image.save(ASSETS / f"textures/item/{name}.png")
        write_json(ASSETS / f"models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"mcparty:item/{name}"}})
    if len(sys.argv) > 1:
        preview({**faces, **icons}, sys.argv[1])
    print("%d faces, %d icons" % (len(faces), len(icons)))
