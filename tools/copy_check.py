"""Flags McParty PNGs that look copied from a reference pack (read-only; nothing in it is modified).

For every McParty PNG with at least MIN_PIXELS opaque pixels, each same-size reference PNG is compared.
It is flagged when more than half of the opaque pixels both images share have nearly the same colour, or when
the alpha masks overlap (IoU above 0.85) and more than 60% of its distinct colours occur in the reference.
A silhouette alone (a square badge, a round coin) is too common to count. Font atlases are compared cell by
cell against same-size cells of reference atlases.

Run from the repository root: python tools/copy_check.py <reference pack dir> [McParty png ...]
Without png arguments it checks the textures under resourcepack/assets/mcparty/textures/{hud,font,item}.
Exit code 1 when anything is flagged.
"""
import sys
from collections import defaultdict
from pathlib import Path

from PIL import Image

REPO = Path(__file__).resolve().parent.parent
MIN_PIXELS = 16
IOU_LIMIT = 0.85
COLOUR_LIMIT = 0.60
PIXEL_LIMIT = 0.50
NEAR = 24  # per-channel colour distance that still counts as the same pixel


def mask(image):
    return frozenset((x, y) for y in range(image.height) for x in range(image.width) if image.getpixel((x, y))[3])


def colours(image):
    return {image.getpixel((x, y))[:3] for y in range(image.height) for x in range(image.width)
            if image.getpixel((x, y))[3]}


def cells(image, cell_w, cell_h):
    for top in range(0, image.height - cell_h + 1, cell_h):
        for left in range(0, image.width - cell_w + 1, cell_w):
            yield (left, top), image.crop((left, top, left + cell_w, top + cell_h))


def compare(ours, theirs):
    a, b = mask(ours), mask(theirs)
    if len(a) < MIN_PIXELS or not b:
        return None
    shared_pixels = a & b
    same = sum(1 for xy in shared_pixels
               if all(abs(p - q) <= NEAR for p, q in zip(ours.getpixel(xy)[:3], theirs.getpixel(xy)[:3])))
    pixel_match = same / len(a)
    iou = len(shared_pixels) / len(a | b)
    ours_colours = colours(ours)
    shared = len(ours_colours & colours(theirs)) / len(ours_colours)
    if pixel_match > PIXEL_LIMIT or (iou > IOU_LIMIT and shared > COLOUR_LIMIT and len(ours_colours) > 2):
        return iou, shared, pixel_match
    return None


def main(reference, targets):
    by_size = defaultdict(list)
    for path in Path(reference).rglob("*.png"):
        try:
            image = Image.open(path).convert("RGBA")
        except OSError:
            continue
        by_size[image.size].append((path, image))
    flagged = 0
    for target in targets:
        ours = Image.open(target).convert("RGBA")
        candidates = [(path, image, None) for path, image in by_size.get(ours.size, [])]
        if target.parent.name == "font":
            # Atlas: compare each 8x8 .. 16x16 cell with same-size cells of reference atlases
            for cell_w, cell_h in ((8, 12), (12, 16), (8, 8), (16, 16)):
                if ours.width % cell_w or ours.height % cell_h:
                    continue
                theirs = [(p, i) for size, items in by_size.items() for p, i in items
                          if size[0] % cell_w == 0 and size[1] % cell_h == 0 and "font" in p.parts]
                for at, cell in cells(ours, cell_w, cell_h):
                    for path, image in theirs:
                        for their_at, their_cell in cells(image, cell_w, cell_h):
                            hit = compare(cell, their_cell)
                            if hit:
                                flagged += 1
                                print(f"{target.name}@{at} ~ {path.name}@{their_at}: IoU {hit[0]:.2f}, colours {hit[1]:.0%}, "
                                      f"pixels {hit[2]:.0%}")
        for path, image, _ in candidates:
            hit = compare(ours, image)
            if hit:
                flagged += 1
                name = target.relative_to(REPO) if target.is_relative_to(REPO) else target
                print(f"{name} ~ {path}: IoU {hit[0]:.2f}, colours {hit[1]:.0%}, pixels {hit[2]:.0%}")
    print(f"{len(targets)} checked, {flagged} flagged")
    return flagged


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    paths = [Path(p).resolve() for p in sys.argv[2:]]
    if not paths:
        base = REPO / "resourcepack/assets/mcparty/textures"
        paths = sorted(p for folder in ("hud", "font", "item") for p in (base / folder).glob("*.png"))
    sys.exit(1 if main(sys.argv[1], paths) else 0)
