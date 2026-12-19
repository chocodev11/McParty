"""Draws the block textures of the desert board (`orc`): red sand and six kinds of brick, each on vanilla blocks that
no other map uses, so only this board changes. Full cubes and slabs get one texture per side with the afternoon sun
baked in (warm south, plum north and west); stairs and walls turn their model with the block, so theirs is plain.

Run from the repository root: python tools/board_blocks.py [preview.png]
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "resourcepack/assets"
SIDES = ("west", "east", "down", "up", "north", "south")
SUN = np.array([[1.10, 1.0, 1.12], [1.14, 1.03, 1.08], [.95, .80, 1.0], [1.03, 1.0, .96], [.80, .68, .84],
                [1.20, 1.12, 1.02]])
WARM, PLUM = np.array([255, 236, 200.]), np.array([84, 40, 78.])
# Steps from the base colour: joint, low edge, dark, base-, base, base+, light edge
TONES = np.array([-.34, -.22, -.12, -.05, .02, .09, .22])
# Brick courses as (first row, height, joint columns)
BIG = [(0, 8, [15]), (8, 8, [7])]
HALF = [(0, 8, [4, 12]), (8, 8, [0, 8])]
SMALL = [(0, 4, [3, 11]), (4, 4, [7, 15]), (8, 4, [3, 11]), (12, 4, [7, 15])]
LONG = [(0, 4, [4]), (4, 4, [12]), (8, 4, [8]), (12, 4, [1])]
SINGLE = [(0, 16, [15])]


def colour(code):
    return np.array([int(code[i:i + 2], 16) for i in (1, 3, 5)], float)


def shaded(code, steps):
    """Steps above zero go towards warm light, below zero towards plum, never to grey or black."""
    base, k = colour(code), steps[..., None]
    return np.where(k > 0, base + (WARM - base) * k, base + (PLUM - base) * -k)


def grain(random):
    """Rank of every pixel in a noise that clusters and wraps at the edges, 0..1."""
    n = random.rand(16, 16)
    n = n + .9 * np.roll(n, 1, 1) + .45 * np.roll(n, 1, 0)
    return n.argsort(None).argsort().reshape(16, 16) / 255


def speckle(random, dark, darker, light):
    g, t = grain(random), np.full((16, 16), 4)
    t[g < dark] = 3
    t[g < darker] = 2
    t[g > light] = 5
    return t


def bricks(code, courses, seed, contrast=1., speck=1., edge=.8):
    """Vanilla-like brickwork: a broken light edge at the top left, chipped corners and speckle."""
    r = np.random.RandomState(seed)
    t = speckle(r, .30 * speck, .10 * speck, 1 - .20 * speck)
    for y, h, joints in courses:
        low = y + h - 1
        for q, joint in enumerate(joints):
            width = (joints[(q + 1) % len(joints)] - joint - 1) % 16 or 15
            xs = [(joint + 1 + x) % 16 for x in range(width)]
            if h < 6:  # thin courses: one tone a brick
                t[np.ix_(range(y, low), xs)] = np.where(r.rand(h - 1, width) < .12, 3, r.choice([3, 4, 4, 5]))
            for z, x in enumerate(xs):
                if r.rand() < edge - .35 * z / width:
                    t[y, x] = 6
                elif r.rand() < .5:
                    t[y, x] = 5
                if r.rand() < (.7 if h < 6 else .5):
                    t[low - 1, x] = min(t[low - 1, x], 2 if h > 5 or r.rand() < .8 else 1)
            for row in range(y + 1, low - 1):
                if r.rand() < edge - .25 - .3 * (row - y) / h:
                    t[row, xs[0]] = 6 if r.rand() < .5 else 5
                if r.rand() < .5:
                    t[row, xs[-1]] = 2
            for x, row in ((xs[0], y), (xs[-1], y), (xs[0], low - 1), (xs[-1], low - 1)):
                if r.rand() < .35:
                    t[row, x] = 1
            t[y:low, joint] = np.where(r.rand(h - 1) < .25, 1, 0)
        t[low] = np.where(r.rand(16) < .25, 1, 0)
    return shaded(code, TONES[t] * contrast)


def flagstones(code, seed=11, contrast=.62):
    r = np.random.RandomState(seed)
    t = speckle(r, .28, .07, .82)
    for x, y, w, h in ((0, 0, 9, 7), (9, 0, 7, 10), (0, 7, 9, 9), (9, 10, 7, 6)):
        for q in range(w - 1):
            if r.rand() < .6:
                t[y, x + q] = 6 if r.rand() < .6 else 5
        for q in range(h - 1):
            if r.rand() < .4:
                t[y + q, x] = 5
        t[y + h - 1, x:x + w] = np.where(r.rand(w) < .3, 1, 0)
        t[y:y + h, x + w - 1] = np.where(r.rand(h) < .3, 1, 0)
    return shaded(code, TONES[t] * contrast)


def sand(code, depth):
    """Dune ripples: long low waves in a few flat tones."""
    y, x = np.mgrid[0:16, 0:16]
    v = np.sin(2 * np.pi * (y / 8 + .18 * np.sin(2 * np.pi * x / 16))) + .35 * np.sin(2 * np.pi * (y / 16 - x / 16))
    return colour(code) + (np.round(v * 1.2) / 1.2)[..., None] * depth * np.array([1, 1.15, 1])


STONE = "#dcc7b2"
# family: side texture, top texture when it differs, then its carrier blocks (cube, slab and stairs, wall)
FAMILIES = {
    "sand": (sand("#d4553a", 2.2), None, "infested_stone", "waxed_exposed_cut_copper", None),
    "sand_shade": (sand("#a03a27", 1.6), None, "infested_deepslate", None, None),
    "stone": (bricks(STONE, BIG, 2, .85), flagstones(STONE), "infested_stone_bricks", None, None),
    "base": (bricks("#946f70", BIG, 4), None, "infested_cracked_stone_bricks", None, None),
    "rose": (bricks("#b98f80", HALF, 7, .9), None, "infested_cobblestone", "waxed_weathered_cut_copper", "granite"),
    "cream": (bricks("#ecdcc6", SINGLE, 5, .6, .9, .85), None, "infested_chiseled_stone_bricks", "waxed_cut_copper",
              None),
    "grey": (bricks("#b9aeb0", BIG, 9), None, "infested_mossy_stone_bricks", "diorite", "diorite"),
    "brown": (bricks("#a07a68", SMALL, 3, 1., .7), None, "waxed_weathered_cut_copper", "purpur", "mud_brick"),
    "plum": (bricks("#5b4a78", LONG, 6, 1., .8), None, "waxed_weathered_copper", "end_stone_brick", "deepslate_tile"),
}
TURN = {"east": 0, "south": 90, "west": 180, "north": 270}


def image(pixels):
    return Image.fromarray(np.clip(pixels, 0, 255).round().astype("uint8"), "RGB")


def turned(model, y, x=0):
    variant = {"model": model}
    if x:
        variant["x"] = x
    if y % 360:
        variant["y"] = y % 360
    if len(variant) > 1:
        variant["uvlock"] = True
    return variant


def stairs_state(model):
    variants = {}
    for facing, angle in TURN.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                y = angle
                if half == "bottom" and shape.endswith("left"):
                    y -= 90
                if half == "top" and shape.endswith("right"):
                    y += 90
                suffix = "" if shape == "straight" else "_" + shape.split("_")[0]
                variants[f"facing={facing},half={half},shape={shape}"] = turned(
                    model + suffix, y, 180 if half == "top" else 0)
    return {"variants": variants}


def wall_state(model):
    parts = [{"apply": {"model": model + "_post"}, "when": {"up": "true"}}]
    for height, suffix in (("low", "_side"), ("tall", "_side_tall")):
        for side, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            apply = {**turned(model + suffix, y), "uvlock": True}
            parts.append({"apply": apply, "when": {side: height}})
    return {"multipart": parts}


def slab_model(textures, low):
    """Own element, since `block/slab` has a single side texture."""
    side = [0, 16 - low - 8, 16, 16 - low]
    faces = {s: {"texture": "#" + s, **({} if s in ("up", "down") else {"uv": side})} for s in SIDES}
    for s in SIDES:
        if s not in ("up", "down") or (s == "down") == (low == 0):
            faces[s]["cullface"] = s
    return {"parent": "minecraft:block/block", "textures": textures,
            "elements": [{"from": [0, low, 0], "to": [16, low + 8, 16], "faces": faces}]}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")


def write(family, side, top, cube, shapes, wall):
    pictures = ASSETS / "mcparty/textures/block/board"
    pictures.mkdir(parents=True, exist_ok=True)
    models, states = ASSETS / "mcparty/models/block/board", ASSETS / "minecraft/blockstates"
    asset = f"mcparty:block/board/{family}"
    faces = {}
    for s, sun in zip(SIDES, SUN):
        image((top if top is not None and s in ("up", "down") else side) * sun).save(pictures / f"{family}_{s}.png")
        faces[s] = f"{asset}_{s}"
    faces["particle"] = faces["up"]
    write_json(models / f"{family}.json", {"parent": "minecraft:block/cube", "textures": faces})
    write_json(states / f"{cube}.json", {"variants": {"": {"model": asset}}})
    if shapes or wall:
        image(side).save(pictures / f"{family}.png")
    if shapes:
        write_json(models / f"{family}_slab.json", slab_model(faces, 0))
        write_json(models / f"{family}_slab_top.json", slab_model(faces, 8))
        write_json(states / f"{shapes}_slab.json", {"variants": {
            "type=bottom": {"model": asset + "_slab"}, "type=top": {"model": asset + "_slab_top"},
            "type=double": {"model": asset}}})
        for suffix, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
            write_json(models / f"{family}_stairs{suffix}.json", {
                "parent": f"minecraft:block/{parent}", "textures": {"bottom": asset, "side": asset, "top": asset}})
        write_json(states / f"{shapes}_stairs.json", stairs_state(asset + "_stairs"))
    if wall:
        for suffix in ("post", "side", "side_tall"):
            write_json(models / f"{family}_wall_{suffix}.json", {
                "parent": f"minecraft:block/template_wall_{suffix}", "textures": {"wall": asset}})
        write_json(states / f"{wall}_wall.json", wall_state(asset + "_wall"))


def preview(out):
    """South, top and north side of every family, tiled 2x2."""
    sheet = Image.new("RGB", (len(FAMILIES) * 100, 300))
    for i, (side, top, *_) in enumerate(FAMILIES.values()):
        for row, s in enumerate((5, 3, 4)):
            pixels = (top if top is not None and s == 3 else side) * SUN[s]
            sheet.paste(image(np.tile(pixels, (2, 2, 1))).resize((96, 96), Image.NEAREST), (i * 100, row * 100))
    sheet.save(out)


if __name__ == "__main__":
    for name, parts in FAMILIES.items():
        write(name, *parts)
    if len(sys.argv) > 1:
        preview(sys.argv[1])
    print("%d families" % len(FAMILIES))
