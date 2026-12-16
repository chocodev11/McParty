"""Measures glyph advances the way the 26.1 client does and writes src/main/resources/glyph-widths.txt.

Sections: [default] from the vanilla font (first provider that has a character wins, as in
font/include/default.json), [mcparty:small] and [mcparty:title] from this repository's own fonts.
Lines are HEX=advance. A bitmap glyph advances round(opaqueWidth * height / cellHeight) + 1.

Also renders text for previews (other tools import load_font and draw_text).
Run from the repository root: python tools/glyph_widths.py <vanilla assets dir> [unifont.zip]
where the assets dir holds minecraft/font and minecraft/textures (e.g. a client jar's assets folder) and
unifont.zip is the client's font/unifont.zip (downloaded asset). Without it, glyphs only unifont draws
(dingbats such as U+2726) count as unknown.
"""
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image

REPO = Path(__file__).resolve().parent.parent
UNKNOWN_ADVANCE = 9  # the client's missing glyph


class Glyph:
    def __init__(self, advance, pixels=(), ascent=7, scale=1.0):
        self.advance = advance
        self.pixels = pixels    # (x, y) in source pixels, y from the cell top
        self.ascent = ascent
        self.scale = scale      # font height / cell height


class HexGlyph(Glyph):
    """A unifont glyph: 16 rows at half scale, pixels decoded on first use."""

    def __init__(self, advance, bits, bit_width, left):
        super().__init__(advance, ascent=7, scale=0.5)
        self._bits, self._width, self._left = bits, bit_width, left

    @property
    def pixels(self):
        return [(x - self._left, y) for y in range(16) for x in range(self._width)
                if self._bits[y] >> (self._width - 1 - x) & 1]

    @pixels.setter
    def pixels(self, value):
        pass


def _bitmap(provider, textures):
    namespace, path = provider["file"].split(":")
    image = Image.open(textures(namespace) / path).convert("RGBA")
    rows = provider["chars"]
    cell_w = image.width // len(rows[0])
    cell_h = image.height // len(rows)
    height = provider.get("height", 8)
    ascent = provider["ascent"]
    scale = height / cell_h
    glyphs = {}
    for r, row in enumerate(rows):
        for c, ch in enumerate(row):
            if ch in ("\u0000", " ") or ch in glyphs:
                continue
            pixels = [(x, y) for y in range(cell_h) for x in range(cell_w)
                      if image.getpixel((c * cell_w + x, r * cell_h + y))[3] > 0]
            width = max((x for x, _ in pixels), default=-1) + 1
            glyphs[ch] = Glyph(int(0.5 + width * scale) + 1, pixels, ascent, scale)
    return glyphs


def _unihex(path):
    """{char: HexGlyph} of a unifont .hex zip; advance = (right - left + 1) / 2 + 1 as in UnihexProvider."""
    glyphs = {}
    with zipfile.ZipFile(path) as archive:
        name = next(n for n in archive.namelist() if n.endswith(".hex"))
        for line in archive.read(name).decode("ascii").splitlines():
            code, _, data = line.partition(":")
            bit_width = len(data) * 4 // 16
            if not code or bit_width not in (8, 16, 24, 32):
                continue
            step = bit_width // 4
            bits = [int(data[i * step:(i + 1) * step], 16) for i in range(16)]
            mask = 0
            for row in bits:
                mask |= row
            if mask == 0:
                left, right = 0, bit_width
            else:
                left = bit_width - mask.bit_length()
                right = bit_width - 1 - ((mask & -mask).bit_length() - 1)
            glyphs[chr(int(code, 16))] = HexGlyph((right - left + 1) // 2 + 1, bits, bit_width, left)
    return glyphs


def load_font(providers, textures, fallback=None):
    """{char: Glyph} of a provider list; earlier providers win. {@code fallback} answers the rest."""
    glyphs = {}
    for provider in providers:
        kind = provider["type"]
        if kind == "space":
            for ch, advance in provider["advances"].items():
                glyphs.setdefault(ch, Glyph(advance))
        elif kind == "bitmap":
            for ch, glyph in _bitmap(provider, textures).items():
                glyphs.setdefault(ch, glyph)
        elif kind == "reference" and fallback is not None:
            for ch, glyph in fallback.items():
                glyphs.setdefault(ch, glyph)
    return glyphs


def vanilla(assets, unifont=None):
    assets = Path(assets)
    textures = lambda ns: assets / ns / "textures"
    include = assets / "minecraft/font/include"
    providers = json.loads((include / "space.json").read_text(encoding="utf-8"))["providers"]
    providers += json.loads((include / "default.json").read_text(encoding="utf-8"))["providers"]
    glyphs = load_font(providers, textures)
    if unifont:
        for ch, glyph in _unihex(unifont).items():
            glyphs.setdefault(ch, glyph)
    return glyphs


def repo_font(name, default):
    textures = lambda ns: REPO / "resourcepack/assets" / ns / "textures"
    providers = json.loads((REPO / f"resourcepack/assets/mcparty/font/{name}.json").read_text(encoding="utf-8"))
    return load_font(providers["providers"], textures, default)


def width(glyphs, text):
    return sum(glyphs[ch].advance if ch in glyphs else UNKNOWN_ADVANCE for ch in text)


def draw_text(draw, glyphs, text, x, y, colour, zoom, shadow=None):
    """Draws {@code text} with its line top at screen pixel (x, y), {@code zoom} image pixels per screen
    pixel; returns the advance. Sprites keep their own colours when {@code colour} is None."""
    start = x
    for ch in text:
        glyph = glyphs.get(ch)
        if glyph is None:
            x += UNKNOWN_ADVANCE
            continue
        top = y + 7 - glyph.ascent
        for offset, tint in (((1, 1), shadow), ((0, 0), colour)) if shadow else (((0, 0), colour),):
            for px, py in glyph.pixels:
                X = round((x + px * glyph.scale + offset[0]) * zoom)
                Y = round((top + py * glyph.scale + offset[1]) * zoom)
                size = max(1, round(glyph.scale * zoom))
                draw.rectangle([X, Y, X + size - 1, Y + size - 1], fill=tint)
        x += glyph.advance
    return x - start


def write_table(default):
    small = repo_font("small", {})
    title = repo_font("title", {})
    out = [
        "# Glyph advances measured like the 26.1 client (tools/glyph_widths.py). HEX=advance.",
        "# Characters missing from [mcparty:small] or [mcparty:title] fall back to [default]; unknown ones advance 9.",
    ]
    for name, glyphs in (("default", default), ("mcparty:small", small), ("mcparty:title", title)):
        out.append(f"[{name}]")
        for ch in sorted(glyphs, key=ord):
            glyph = glyphs[ch]
            # Unifont covers most of the BMP; only list what differs from the unknown advance, outside CJK
            if isinstance(glyph, HexGlyph) and (glyph.advance == UNKNOWN_ADVANCE or ord(ch) >= 0x2E80):
                continue
            out.append(f"{ord(ch):X}={glyph.advance}")
    target = REPO / "src/main/resources/glyph-widths.txt"
    target.write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
    return len(default), len(small), len(title)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    counts = write_table(vanilla(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None))
    print("default %d, small %d, title %d glyphs" % counts)
