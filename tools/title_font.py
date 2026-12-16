"""Builds the McParty title font: resourcepack/assets/mcparty/{font/title.json,textures/font/title.png}.

An all-caps pixel font (7 px caps, 2 px stems) with every Vietnamese letter: tone and vowel marks are
composed onto the base letters, lowercase reuses the capitals. Glyphs are white inside a baked 1 px black
outline: the text colour tints the white and leaves the outline black. The lower rows of the fill are a light
grey, so any colour comes out two-toned (light above, a shade below). Characters it lacks fall back to
minecraft:default. Run from the repository root: python tools/title_font.py [preview.png]
"""
import json
import sys
import unicodedata
from pathlib import Path

from PIL import Image, ImageDraw

CELL_W, CELL_H = 12, 16   # 14 glyph rows plus the outline row above and below
CAP_TOP = 5          # rows 0-4 hold marks above the capitals
BASELINE = 12        # first row below the capitals: rows 12-13 hold the dot below and tails
COLUMNS = 16
SHADE_FROM = 10      # cell rows from here down (bottom three cap rows, dots and tails) use SHADE
SHADE = (180, 180, 180, 255)

GLYPHS = {
    "A": [".####.", "##..##", "##..##", "######", "##..##", "##..##", "##..##"],
    "B": ["#####.", "##..##", "##..##", "#####.", "##..##", "##..##", "#####."],
    "C": [".####.", "##..##", "##....", "##....", "##....", "##..##", ".####."],
    "D": ["#####.", "##..##", "##..##", "##..##", "##..##", "##..##", "#####."],
    "E": ["######", "##....", "##....", "#####.", "##....", "##....", "######"],
    "F": ["######", "##....", "##....", "#####.", "##....", "##....", "##...."],
    "G": [".####.", "##..##", "##....", "##.###", "##..##", "##..##", ".#####"],
    "H": ["##..##", "##..##", "##..##", "######", "##..##", "##..##", "##..##"],
    "I": ["####", ".##.", ".##.", ".##.", ".##.", ".##.", "####"],
    "J": ["....##", "....##", "....##", "....##", "##..##", "##..##", ".####."],
    "K": ["##..##", "##.##.", "####..", "###...", "####..", "##.##.", "##..##"],
    "L": ["##....", "##....", "##....", "##....", "##....", "##....", "######"],
    "M": ["##...##", "###.###", "#######", "##.#.##", "##...##", "##...##", "##...##"],
    "N": ["##..##", "###.##", "######", "##.###", "##..##", "##..##", "##..##"],
    "O": [".####.", "##..##", "##..##", "##..##", "##..##", "##..##", ".####."],
    "P": ["#####.", "##..##", "##..##", "#####.", "##....", "##....", "##...."],
    "Q": [".####.", "##..##", "##..##", "##..##", "##.###", "##..##", ".###.#"],
    "R": ["#####.", "##..##", "##..##", "#####.", "####..", "##.##.", "##..##"],
    "S": [".####.", "##..##", "##....", ".####.", "....##", "##..##", ".####."],
    "T": ["######", "..##..", "..##..", "..##..", "..##..", "..##..", "..##.."],
    "U": ["##..##", "##..##", "##..##", "##..##", "##..##", "##..##", ".####."],
    "V": ["##..##", "##..##", "##..##", "##..##", ".####.", ".####.", "..##.."],
    "W": ["##...##", "##...##", "##...##", "##.#.##", "#######", "###.###", "##...##"],
    "X": ["##..##", "##..##", ".####.", "..##..", ".####.", "##..##", "##..##"],
    "Y": ["##..##", "##..##", ".####.", "..##..", "..##..", "..##..", "..##.."],
    "Z": ["######", "....##", "...##.", "..##..", ".##...", "##....", "######"],
    "Đ": [".#####.", ".##..##", ".##..##", "####.##", ".##..##", ".##..##", ".#####."],
    "0": [".####.", "##..##", "##.###", "######", "###.##", "##..##", ".####."],
    "1": ["..##..", ".###..", "####..", "..##..", "..##..", "..##..", "######"],
    "2": [".####.", "##..##", "....##", "..###.", ".##...", "##....", "######"],
    "3": [".####.", "##..##", "....##", "..###.", "....##", "##..##", ".####."],
    "4": ["...###", "..####", ".##.##", "##..##", "######", "....##", "....##"],
    "5": ["######", "##....", "#####.", "....##", "....##", "##..##", ".####."],
    "6": [".####.", "##....", "##....", "#####.", "##..##", "##..##", ".####."],
    "7": ["######", "##..##", "....##", "...##.", "..##..", "..##..", "..##.."],
    "8": [".####.", "##..##", "##..##", ".####.", "##..##", "##..##", ".####."],
    "9": [".####.", "##..##", "##..##", ".#####", "....##", "....##", ".####."],
    "!": ["##", "##", "##", "##", "##", "..", "##"],
    "?": [".####.", "##..##", "....##", "..###.", "..##..", "......", "..##.."],
    ".": ["..", "..", "..", "..", "..", "##", "##"],
    ",": ["..", "..", "..", "..", "..", "##", "##", "#."],
    ":": ["..", "##", "##", "..", "..", "##", "##"],
    ";": ["..", "##", "##", "..", "..", "##", "##", "#."],
    "'": ["##", "##", ".."],
    '"': ["##.##", "##.##", "....."],
    "-": ["....", "....", "....", "####", "....", "....", "...."],
    "+": ["......", "..##..", "..##..", "######", "..##..", "..##..", "......"],
    "=": [".....", ".....", "#####", ".....", "#####", ".....", "....."],
    "/": ["....##", "....##", "...##.", "..##..", ".##...", "##....", "##...."],
    "(": ["..##", ".##.", "##..", "##..", "##..", ".##.", "..##"],
    ")": ["##..", ".##.", "..##", "..##", "..##", ".##.", "##.."],
    "#": [".##.##.", ".##.##.", "#######", ".##.##.", "#######", ".##.##.", ".##.##."],
    "%": ["##..##", "##.##.", "...##.", "..##..", ".##...", ".##.##", "##..##"],
    "_": [".....", ".....", ".....", ".....", ".....", ".....", ".....", "#####"],
}

# Marks drawn above the capitals, bottom row first touching the gap row; stacked tones go on top
MARKS = {
    "grave": ["##.", ".##"],
    "acute": [".##", "##."],
    "hook": ["##.", "..#", ".#."],
    "hook_small": ["###", ".#."],
    "tilde": [".##.#", "#.##."],
    "circumflex": [".##.", "#..#"],
    "breve": ["#..#", ".##."],
}
TONES = {"\u0300": "grave", "\u0301": "acute", "\u0309": "hook", "\u0303": "tilde", "\u0323": "dot"}
VOWELS = {"A": None, "Ă": "breve", "Â": "circumflex", "E": None, "Ê": "circumflex", "I": None,
          "O": None, "Ô": "circumflex", "Ơ": "horn", "U": None, "Ư": "horn", "Y": None}


def base_pixels(rows):
    """{(x, y)} with y in cell rows: capitals start at CAP_TOP, row 7 of a glyph is the first tail row."""
    pixels = set()
    for r, row in enumerate(rows):
        y = CAP_TOP + r if r < 7 else BASELINE + (r - 7)
        for x, ch in enumerate(row):
            if ch == "#":
                pixels.add((x, y))
    return pixels


def width(rows):
    return max(len(row) for row in rows)


def put_mark(pixels, mark, centre, bottom):
    """Draws a mark centred on column {@code centre} (x2) with its last row on cell row {@code bottom}."""
    rows = MARKS[mark]
    left = (centre - len(rows[0]) + 1) // 2
    top = bottom - len(rows) + 1
    for r, row in enumerate(rows):
        for c, ch in enumerate(row):
            if ch == "#":
                pixels.add((max(0, left + c), top + r))


def compose(letter):
    """Pixels of a precomposed capital built from its base letter, vowel mark and tone."""
    decomposed = unicodedata.normalize("NFD", letter)
    tone = next((TONES[c] for c in decomposed if c in TONES), None)
    vowel = unicodedata.normalize("NFC", "".join(c for c in decomposed if c not in TONES))
    rows = GLYPHS[decomposed[0]]
    pixels = base_pixels(rows)
    centre = width(rows) - 1  # twice the centre column
    vowel_mark = VOWELS.get(vowel)
    if vowel_mark == "horn":
        w = width(rows)
        pixels |= {(w, CAP_TOP - 1), (w, CAP_TOP)}
    elif vowel_mark:
        put_mark(pixels, vowel_mark, centre, CAP_TOP - 2)
    if tone == "dot":
        put_mark_dot(pixels, centre)
    elif tone:
        stacked = vowel_mark in ("circumflex", "breve")
        if stacked:
            # Tone sits right of the vowel mark's top, Vietnamese style
            mark = "hook_small" if tone == "hook" else tone
            shift = 0 if tone == "tilde" else 3
            put_mark(pixels, mark, centre + shift, CAP_TOP - 4)
        else:
            put_mark(pixels, tone, centre, CAP_TOP - 2)
    return pixels


def put_mark_dot(pixels, centre):
    x = (centre - 1) // 2
    pixels.add((x, BASELINE + 1))
    pixels.add((x + 1, BASELINE + 1))


def charset():
    """(char, pixels) for every capital, its lowercase twin and every Vietnamese letter."""
    out = []
    for ch, rows in GLYPHS.items():
        out.append((ch, base_pixels(rows)))
        if ch.lower() != ch:
            out.append((ch.lower(), base_pixels(rows)))
    for vowel in VOWELS:
        for tone in [""] + list(TONES):
            letter = unicodedata.normalize("NFC", vowel + tone)
            if len(letter) != 1 or letter in GLYPHS:
                continue
            pixels = compose(letter)
            out.append((letter, pixels))
            out.append((letter.lower(), pixels))
    return out


def outlined(pixels):
    """(fill, outline) in cell coordinates: the glyph moved one pixel in, ringed by its 8-neighbours."""
    fill = {(x + 1, y + 1) for x, y in pixels}
    ring = {(x + dx, y + dy) for x, y in fill for dx in (-1, 0, 1) for dy in (-1, 0, 1)} - fill
    return fill, ring


def build(root):
    glyphs = [(ch, outlined(pixels)) for ch, pixels in charset()]
    rows = (len(glyphs) + COLUMNS - 1) // COLUMNS
    sheet = Image.new("RGBA", (COLUMNS * CELL_W, rows * CELL_H), (0, 0, 0, 0))
    chars = []
    for i, (ch, (fill, ring)) in enumerate(glyphs):
        cx, cy = i % COLUMNS * CELL_W, i // COLUMNS * CELL_H
        for pixels, colour in ((ring, (0, 0, 0, 255)), (fill, (255, 255, 255, 255))):
            for x, y in pixels:
                assert 0 <= x < CELL_W and 0 <= y < CELL_H, (ch, x, y)
                sheet.putpixel((cx + x, cy + y), SHADE if pixels is fill and y >= SHADE_FROM else colour)
        if i % COLUMNS == 0:
            chars.append("")
        chars[-1] += ch
    chars[-1] += "\u0000" * (COLUMNS - len(chars[-1]))
    texture = root / "resourcepack/assets/mcparty/textures/font/title.png"
    texture.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(texture)
    font = {"providers": [
        {"type": "space", "advances": {" ": 4}},
        {"type": "bitmap", "file": "mcparty:font/title.png", "height": CELL_H, "ascent": BASELINE + 1,
         "chars": chars},
        {"type": "reference", "id": "minecraft:default"},
    ]}
    target = root / "resourcepack/assets/mcparty/font/title.json"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(font, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    return dict(glyphs)


def preview(glyphs, lines, out, scale=4):
    """Renders lines roughly as a Minecraft title: outlined glyphs with a 1-unit dark shadow."""
    def advance(ch):
        if ch == " ":
            return 4
        return max(x for x, _ in glyphs[ch][1]) + 2

    height = len(lines) * (CELL_H + 4) + 8
    width_px = max(sum(advance(c) for c in line) for line in lines) + 16
    img = Image.new("RGBA", (width_px * scale, height * scale), (58, 94, 140, 255))
    draw = ImageDraw.Draw(img)
    y = 4
    for line in lines:
        x = 8
        for ch in line:
            if ch != " ":
                fill, ring = glyphs[ch]
                for pixels, colour, off in ((fill | ring, (16, 16, 16, 255), 1), (ring, (0, 0, 0, 255), 0),
                                            (fill, (252, 202, 50, 255), 0)):
                    for px, py in pixels:
                        X, Y = (x + px + off) * scale, (y + py + off) * scale
                        tint = colour
                        if pixels is fill and py >= SHADE_FROM:
                            tint = tuple(c * s // 255 for c, s in zip(colour[:3], SHADE)) + (255,)
                        draw.rectangle([X, Y, X + scale - 1, Y + scale - 1], fill=tint)
            x += advance(ch)
        y += CELL_H + 4
    img.save(out)


if __name__ == "__main__":
    repo = Path(__file__).resolve().parent.parent
    built = build(repo)
    if len(sys.argv) > 1:
        sample = ["BẮT ĐẦU! KẾT THÚC #1", "SẴN SÀNG! BỊ LOẠI", "ĐI TIẾP! +12 XU", "LỘ DIỆN! PVP ĐÃ BẬT!",
                  "X2 ĐIỂM +1 SAO TIẾN +2 Ô", "ẤẦẨẪẬ ẮẰẲẴẶ ẾỀỂỄỆ", "ỐỒỔỖỘ ỚỜỞỠỢ ỨỪỬỮỰ", "ÍÌỈĨỊ ÝỲỶỸỴ ĐƠƯ",
                  "KHOAI TRONG TAY BẠN!", "STEVE_123 45:67%"]
        preview({**built, **{k.upper(): v for k, v in built.items()}}, sample, sys.argv[1])
