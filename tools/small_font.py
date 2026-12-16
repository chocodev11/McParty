"""Builds the McParty small-caps font: resourcepack/assets/mcparty/{font/small.json,textures/font/small.png}.

5 px capitals with 1 px stems for HUD labels (sidebar pills, short tags), with every Vietnamese capital.
Lowercase maps to the capitals. Plain white glyphs without outline: the text colour tints them. Cells are
12 rows: 0-1 a tilde stacked on a vowel mark, 2-3 marks, 4 gap, 5-9 capitals, 10 gap, 11 dot below. With
ascent 11 the capitals sit one pixel above the default font's baseline, centred on its capitals. Characters it lacks fall back to
minecraft:default. Run from the repository root: python tools/small_font.py [preview.png]
"""
import json
import sys
import unicodedata
from pathlib import Path

from PIL import Image, ImageDraw

CELL_W, CELL_H = 8, 12
ASCENT = 11
CAP_TOP = 5
MARK_BOTTOM = 3      # last row of a single mark
STACK_BOTTOM = 1     # last row of a tone stacked on a circumflex or breve
DOT_ROW = 11
COLUMNS = 16
SPACE_ADVANCE = 3
# Bitmap space characters shared with mcparty:images, so a pill can step back inside this font too
NEG_SPACE_BASE, POS_SPACE_BASE = 0xF001, 0xF011

GLYPHS = {
    "A": [".##.", "#..#", "####", "#..#", "#..#"],
    "B": ["###.", "#..#", "###.", "#..#", "###."],
    "C": [".###", "#...", "#...", "#...", ".###"],
    "D": ["###.", "#..#", "#..#", "#..#", "###."],
    "E": ["####", "#...", "###.", "#...", "####"],
    "F": ["####", "#...", "###.", "#...", "#..."],
    "G": [".###", "#...", "#.##", "#..#", ".###"],
    "H": ["#..#", "#..#", "####", "#..#", "#..#"],
    "I": ["###", ".#.", ".#.", ".#.", "###"],
    "J": ["..##", "...#", "...#", "#..#", ".##."],
    "K": ["#..#", "#.#.", "##..", "#.#.", "#..#"],
    "L": ["#...", "#...", "#...", "#...", "####"],
    "M": ["#...#", "##.##", "#.#.#", "#...#", "#...#"],
    "N": ["#..#", "##.#", "#.##", "#..#", "#..#"],
    "O": [".##.", "#..#", "#..#", "#..#", ".##."],
    "P": ["###.", "#..#", "###.", "#...", "#..."],
    "Q": [".##.", "#..#", "#..#", "#.#.", ".#.#"],
    "R": ["###.", "#..#", "###.", "#.#.", "#..#"],
    "S": [".###", "#...", ".##.", "...#", "###."],
    "T": ["###", ".#.", ".#.", ".#.", ".#."],
    "U": ["#..#", "#..#", "#..#", "#..#", ".##."],
    "V": ["#...#", "#...#", ".#.#.", ".#.#.", "..#.."],
    "W": ["#...#", "#...#", "#.#.#", "##.##", "#...#"],
    "X": ["#..#", "#..#", ".##.", "#..#", "#..#"],
    "Y": ["#.#", "#.#", ".#.", ".#.", ".#."],
    "Z": ["####", "...#", ".##.", "#...", "####"],
    "Đ": [".###.", ".#..#", "###.#", ".#..#", ".###."],
    "0": ["###", "#.#", "#.#", "#.#", "###"],
    "1": [".#.", "##.", ".#.", ".#.", "###"],
    "2": ["###", "..#", "###", "#..", "###"],
    "3": ["###", "..#", "###", "..#", "###"],
    "4": ["#.#", "#.#", "###", "..#", "..#"],
    "5": ["###", "#..", "###", "..#", "###"],
    "6": ["###", "#..", "###", "#.#", "###"],
    "7": ["###", "..#", "..#", "..#", "..#"],
    "8": ["###", "#.#", "###", "#.#", "###"],
    "9": ["###", "#.#", "###", "..#", "###"],
    "/": ["..#", "..#", ".#.", "#..", "#.."],
    "#": [".#.#.", "#####", ".#.#.", "#####", ".#.#."],
    ":": [".", "#", ".", "#", "."],
    "!": ["#", "#", "#", ".", "#"],
    ".": [".", ".", ".", ".", "#"],
    "-": ["...", "...", "###", "...", "..."],
    "+": ["...", ".#.", "###", ".#.", "..."],
    "◆": ["..#..", ".###.", "#####", ".###.", "..#.."],
}

MARKS = {
    "grave": ["#.", ".#"],
    "acute": [".#", "#."],
    "hook": ["##", ".#"],
    "tilde": [".#.#", "#.#."],
    "circumflex": [".#.", "#.#"],
    "breve": ["#.#", ".#."],
}
TONES = {"̀": "grave", "́": "acute", "̉": "hook", "̃": "tilde", "̣": "dot"}
VOWELS = {"A": None, "Ă": "breve", "Â": "circumflex", "E": None, "Ê": "circumflex", "I": None,
          "O": None, "Ô": "circumflex", "Ơ": "horn", "U": None, "Ư": "horn", "Y": None}


def width(rows):
    return max(len(row) for row in rows)


def base_pixels(rows):
    return {(x, CAP_TOP + r) for r, row in enumerate(rows) for x, ch in enumerate(row) if ch == "#"}


def put(pixels, mark, left, bottom):
    rows = MARKS[mark]
    top = bottom - len(rows) + 1
    for r, row in enumerate(rows):
        for c, ch in enumerate(row):
            if ch == "#":
                pixels.add((max(0, left + c), top + r))


def compose(letter):
    """Pixels of a precomposed capital: base letter, vowel mark (or horn) and tone."""
    decomposed = unicodedata.normalize("NFD", letter)
    tone = next((TONES[c] for c in decomposed if c in TONES), None)
    vowel = unicodedata.normalize("NFC", "".join(c for c in decomposed if c not in TONES))
    rows = GLYPHS[decomposed[0]]
    w = width(rows)
    pixels = base_pixels(rows)
    vowel_mark = VOWELS.get(vowel)
    if vowel_mark == "horn":
        pixels |= {(w, CAP_TOP - 1), (w, CAP_TOP)}
    elif vowel_mark:
        put(pixels, vowel_mark, (w - 3) // 2, MARK_BOTTOM)
    if tone == "dot":
        pixels.add(((w - 1) // 2, DOT_ROW))
    elif tone and vowel_mark in ("circumflex", "breve"):
        # Stacked on the vowel mark: the tilde centred, the others above its right half
        left = max(0, (w - 4) // 2) if tone == "tilde" else (w - 3) // 2 + 2
        put(pixels, tone, left, STACK_BOTTOM)
    elif tone:
        put(pixels, tone, (w - len(MARKS[tone][0])) // 2, MARK_BOTTOM)
    return pixels


def charset():
    """(char, pixels) for every glyph, its lowercase twin and every Vietnamese capital."""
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


def advance(pixels):
    """The client's advance of a bitmap glyph whose cell height equals its font height."""
    return max(x for x, _ in pixels) + 2


def advances():
    table = {ch: advance(pixels) for ch, pixels in charset()}
    table[" "] = SPACE_ADVANCE
    return table


def text_width(text, table=None):
    table = table or advances()
    return sum(table[ch] for ch in text)


def build(root):
    glyphs = charset()
    rows = (len(glyphs) + COLUMNS - 1) // COLUMNS
    sheet = Image.new("RGBA", (COLUMNS * CELL_W, rows * CELL_H), (0, 0, 0, 0))
    chars = []
    for i, (ch, pixels) in enumerate(glyphs):
        cx, cy = i % COLUMNS * CELL_W, i // COLUMNS * CELL_H
        for x, y in pixels:
            assert 0 <= x < CELL_W and 0 <= y < CELL_H, (ch, x, y)
            sheet.putpixel((cx + x, cy + y), (255, 255, 255, 255))
        if i % COLUMNS == 0:
            chars.append("")
        chars[-1] += ch
    chars[-1] += "\u0000" * (COLUMNS - len(chars[-1]))
    texture = root / "resourcepack/assets/mcparty/textures/font/small.png"
    texture.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(texture)
    spaces = {" ": SPACE_ADVANCE}
    for bit in range(8):
        spaces[chr(NEG_SPACE_BASE + bit)] = -(1 << bit)
        spaces[chr(POS_SPACE_BASE + bit)] = 1 << bit
    font = {"providers": [
        {"type": "space", "advances": spaces},
        {"type": "bitmap", "file": "mcparty:font/small.png", "height": CELL_H, "ascent": ASCENT, "chars": chars},
        {"type": "reference", "id": "minecraft:default"},
    ]}
    target = root / "resourcepack/assets/mcparty/font/small.json"
    target.write_text(json.dumps(font, ensure_ascii=True, indent=2) + "\n", encoding="utf-8", newline="\n")
    return dict(glyphs)


def draw_text(draw, glyphs, text, x, y, colour, scale):
    """Draws {@code text} with its line top at (x, y) in screen pixels; returns the advance."""
    start = x
    for ch in text:
        if ch == " ":
            x += SPACE_ADVANCE
            continue
        pixels = glyphs[ch]
        for px, py in pixels:
            X, Y = (x + px) * scale, (y + py + 7 - ASCENT) * scale
            draw.rectangle([X, Y, X + scale - 1, Y + scale - 1], fill=colour)
        x += advance(pixels)
    return x - start


def preview(glyphs, lines, out, scale=6):
    height = len(lines) * 14 + 6
    width_px = max(text_width(line) for line in lines) + 12
    img = Image.new("RGBA", (width_px * scale, height * scale), (40, 44, 52, 255))
    draw = ImageDraw.Draw(img)
    for i, line in enumerate(lines):
        draw_text(draw, glyphs, line, 6, 5 + i * 14, (255, 255, 255, 255), scale)
    img.save(out)


LABELS = ["Ô", "HẠNG", "TÀI SẢN", "TRÒ CHƠI", "THỜI GIAN", "CÒN LẠI", "BẢN ĐỒ", "NGƯỜI CHƠI", "PARKOUR",
          "GIÁ", "ĐÃ CÓ", "SẴN SÀNG", "◆ MCPARTY ◆"]

if __name__ == "__main__":
    repo = Path(__file__).resolve().parent.parent
    built = build(repo)
    table = advances()
    for label in LABELS:
        print(f"{label}: {text_width(label, table)}")
    if len(sys.argv) > 1:
        sample = LABELS + ["ẤẦẨẪẬ ẮẰẲẴẶ ẾỀỂỄỆ", "ỐỒỔỖỘ ỚỜỞỠỢ ỨỪỬỮỰ", "ÍÌỈĨỊ ÝỲỶỸỴ ĐƠƯ",
                           "ABCDEFGHIJKLMNOPQRSTUVWXYZ", "0123456789 #1 2/8 +5 -3: !"]
        preview(built, sample, sys.argv[1])
