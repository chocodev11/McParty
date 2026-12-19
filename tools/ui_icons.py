"""Draws McParty's 16x16 item icons from character grids into resourcepack/assets/mcparty/textures/item/,
lints them and renders a contact sheet. Also draws the textures of custom item models (the coin box, the round recap stage),
the icons of the newer minigames and the reveal card of every minigame into
resourcepack/assets/mcparty/textures/minigame/.

'#' is the body of a layer, shaded from one TONES ramp; other letters are flat DETAIL colours on it; '.' is
transparent.

Run from the repository root: python tools/ui_icons.py [sheet.png] [icon ...]
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from palette import DETAIL, RECAP_DROP, RECAP_ROAD, RECAP_ROAD_EDGE, TONES, WHITE  # noqa: E402

REPO = Path(__file__).resolve().parent.parent
OUT = REPO / "resourcepack/assets/mcparty/textures/item"

# Every icon is one or more layers. Each layer: one hue, a square outline (corners included) in two dark shades split across at 60% of the height
# (2.5D), a continuous inline just inside it that is lighter than the body (brighter above the split), a dark
# under layer between outline and inline along every lower edge, a body in three bands (two for matte icons) that
# darkens top to bottom, light on the upper top-left corners, and a one-step shadow under every detail. Solid
# shapes only, edges straight or at 45 degrees (or even 2:1 steps), square corners and flat ends. A layer over
# another casts the same shadow on it. The outline may reach the canvas edge but never past it; margins are equal,
# so give an icon an even footprint. A layer with 0 bands is flat: no outline, inline or shading, for lines too
# thin to carry an outline (a bow string, an arrow shaft).
SPLIT = 0.6
CHECK = [
    "..........##",
    ".........###",
    "........####",
    ".......####.",
    "......####..",
    "##...####...",
    "###.####....",
    "#######.....",
    ".#####......",
    "..###.......",
    "...#........",
]
# Bar and triangle: skip back to the start (restart); mirrored it skips to the next match (play again)
SKIP = [
    ".........###",
    "###.....####",
    "###....#####",
    "###...######",
    "###..#######",
    "###.########",
    "###.########",
    "###..#######",
    "###...######",
    "###....#####",
    "###.....####",
    ".........###",
]
START = [
    "##........",
    "####......",
    "######....",
    "########..",
    "##########",
    "##########",
    "##########",
    "##########",
    "########..",
    "######....",
    "####......",
    "##........",
]
# Door with a gold knob, and over it a white arrow walking out with its own outline
DOOR = ["#######...."] * 8 + ["#####G#...."] + ["#######...."] * 3
ARROW = [
    "...........",
    "...........",
    "...........",
    "........#..",
    "........##.",
    "...########",
    "...########",
    "........##.",
    "........#..",
    "...........",
    "...........",
    "...........",
]
STAR = [
    ".....##.....",
    ".....##.....",
    "....####....",
    "....####....",
    "############",
    ".##########.",
    "..########..",
    "...######...",
    "...######...",
    "..###..###..",
    "..##....##..",
    ".##......##.",
]
# Board space pins: a badge in the space colour over a pointer, with a symbol in the middle of the badge. White
# symbols are flat details; the coin is a layer of its own so it keeps its outline on the green badge.
BADGE = ["#" * 14] * 10 + [".....####.....", "......##......"]
COIN = [".####.", "######", "##g###", "##g###", "######", ".####."]
SYMBOLS = {
    "lucky": ("blue", [".WWWW.", "WW..WW", "....WW", "..WWW.", "..WW..", "......", "..WW.."]),
    "event": ("magenta", ["..WW..", "..WW..", "WWWWWW", "WWWWWW", "..WW..", "..WW.."]),
    "trap": ("red", ["WW", "WW", "WW", "WW", "..", "WW"]),
    "finish": ("steel", ["WWKKWWKK", "WWKKWWKK", "KKWWKKWW", "KKWWKKWW",
                         "WWKKWWKK", "WWKKWWKK", "KKWWKKWW", "KKWWKKWW"]),
}


def blank(width, height):
    return ["." * width] * height


def place(base, rows, at):
    """Copy of grid `base` with `rows` drawn at `at` (left, top); '.' in `rows` keeps what is under it."""
    grid = [list(line) for line in base]
    for dy, line in enumerate(rows):
        for dx, c in enumerate(line):
            if c != ".":
                grid[at[1] + dy][at[0] + dx] = c
    return ["".join(line) for line in grid]


def on_badge(symbol, base):
    """`symbol` centred on the badge face, drawn into a copy of `base` (BADGE, or blank for a layer of its own)."""
    return place(base, symbol, ((len(BADGE[0]) - len(symbol[0])) // 2, 1 + (8 - len(symbol)) // 2))


GAMEPAD = [
    "##############",
    "##############",
    "###K#######BB#",
    "##KKK######BB#",
    "###K##SS#RR###",
    "#########RR###",
    "##############",
    "##############",
]
# Market stall: striped awning over a wooden counter with a dark window and a gold coin slot
AWNING = place(blank(14, 14), ["##WW##WW##WW##"] * 4, (0, 0))
STALL = place(place(place(blank(14, 14), ["#" * 12] * 10, (1, 4)), ["K" * 10] * 3, (2, 4)), ["GG"], (6, 10))
CUP = place(blank(14, 14), [
    "##############",
    "#..########..#",
    "#..########..#",
    "##############",
    "...########...",
    "....######....",
    ".....####.....",
    "......##......",
    "......##......",
    "......##......",
], (0, 0))
PLINTH = place(place(blank(14, 14), ["..####..", "########", "########", "########"], (3, 10)), ["GGGG"], (5, 12))
COIN8 = ["..####..", ".######.", "########", "###g####", "###g####", "########", ".######.", "..####.."]
# Motorbike facing right: spoked wheels, steel fork and bar, red tank with a headlight, black seat
WHEEL = [".###.", "##K##", "#KKK#", "##K##", ".###."]
WHEELS = place(place(blank(14, 12), WHEEL, (0, 7)), WHEEL, (9, 7))
FORK = place(blank(14, 12), ["###", ".#.", ".#.", ".##", "..#", "..##", "...#"], (9, 0))
TANK = place(blank(14, 12), ["......####G", "#########..", "..######...", "....SS....."], (0, 3))
SEAT = place(blank(14, 12), [".#####"], (0, 3))
# Racer view buttons: open eye (shown), eye outline (faded), shut eye (hidden)
BUTTON = ["#" * 14] * 14
EYE = ["...####...", ".##BBBB##.", "###BWKB###", "###BKKB###", ".##BBBB##.", "...####..."]
EYE_LINE = ["...WWWW...", ".WW....WW.", "WW..WW..WW", "WW.WWWW.WW", ".WW.WW.WW.", "...WWWW..."]
EYE_SHUT = ["WW........WW", ".WW......WW.", "..WWWWWWWW..", ".WW..WW..WW.", "WW...WW...WW"]
POLE = place(blank(14, 14), ["##"] * 12, (1, 0))
FLAG = place(blank(14, 14), ["#" * 11, "#" * 11, "#" * 10, "#" * 9, "#" * 10, "#" * 11], (3, 1))
FLAG_BASE = place(blank(14, 14), ["..##..", "######", "######"], (0, 11))
TICK = ["........##", ".......###", "......###.", "##...###..", "###.###...", ".#####....", "..###.....", "...#......"]

# Minigame items
CIRCLE14 = [
    ".....####.....",
    "...########...",
    "..##########..",
    ".############.",
    ".############.",
    "##############",
    "##############",
    "##############",
    "##############",
    ".############.",
    ".############.",
    "..##########..",
    "...########...",
    ".....####.....",
]
CIRCLE12 = [
    "....####....",
    "..########..",
    ".##########.",
    ".##########.",
    "############",
    "############",
    "############",
    "############",
    ".##########.",
    ".##########.",
    "..########..",
    "....####....",
]
CIRCLE10 = ["...####...", ".########.", ".########.", "##########", "##########",
            "##########", "##########", ".########.", ".########.", "...####..."]
CIRCLE6 = [".####.", "######", "######", "######", "######", ".####."]
# Crown: spikes over a jewelled band that has its own outline
CROWN_TOP = place(blank(14, 11), [
    "##....##....##",
    "##....##....##",
    "###..####..###",
    "####.####.####",
    "##############",
    "##############",
    "##############",
], (0, 0))
CROWN_BAND = place(blank(14, 11), ["#" * 14, "##BB##RR##BB##", "##BB##RR##BB##", "#" * 14], (0, 7))
# Queen core: a cut gem with a light girdle, a small crown on top
GEM = place([
    "...########...",
    "..##########..",
    ".############.",
    "##############",
    "##############",
    ".############.",
    "..##########..",
    "...########...",
    "....######....",
    ".....####.....",
], ["VVVVVVVVVV"], (2, 2))
TIARA = ["##..##..##", "##..##..##", "##########", "##########"]
CHEVRON = [
    "......##......",
    ".....####.....",
    "....######....",
    "...########...",
    "..####..####..",
    ".####....####.",
    "####......####",
    "###........###",
]
ARROW_DOWN = ["....######...."] * 6 + [
    "##############",
    ".############.",
    "..##########..",
    "...########...",
    "....######....",
    ".....####.....",
    "......##......",
]
# Scout pulse: a crystal between two brackets
CRYSTAL = ["..##..", ".####."] + ["######"] * 10 + [".####.", "..##.."]
BRACKET = ["..."] + [".##"] * 2 + ["##."] * 8 + [".##"] * 2 + ["..."]
BRACKETS = place(place(blank(14, 14), BRACKET, (0, 0)), [line[::-1] for line in BRACKET], (11, 0))
# Coin model face: square gold plate with an engraved rim and a slot, the whole 14x14 face of the box
COIN_FACE = [
    "##############",
    "##############",
    "##############",
    "###gggggggg###",
    "###g######g###",
    "###g##gg##g###",
    "###g##gg##g###",
    "###g##gg##g###",
    "###g##gg##g###",
    "###g######g###",
    "###gggggggg###",
    "##############",
    "##############",
    "##############",
]
# Compass: gold case, a white face one pixel flatter than round, red needle north-east and a dark tail
COMPASS_FACE = ["..####..", ".####RR.", "###RR###", "##KK####", "#KK#####", ".######.", "..####.."]
# Paint bomb: glossy ball with a blue splash, steel cap and a lit fuse
PAINT_BALL = place(blank(14, 14), place(CIRCLE12, ["BBBB", "BBBB", ".BB.", ".BB."], (6, 3)), (0, 2))
PAINT_CAP = place(blank(14, 14), ["....GG", "....##", "####..", "####.."], (4, 0))
TARGET = place(CIRCLE14, [line.replace("#", "W") for line in CIRCLE10], (2, 2))
TARGET = place(place(TARGET, [line.replace("#", "R") for line in CIRCLE6], (4, 4)), ["WW", "WW"], (6, 6))
# Lollipop: a white spiral on a pink disc, white stick to the lower left
LOLLIPOP = place(blank(14, 14), [
    "....####....",
    "..##WWWWW#..",
    ".##WWWWWWW#.",
    ".#WWW###WWW.",
    "##WW#####WWW",
    "##WW##WW##WW",
    "##WW##WW##WW",
    "###WWWWW##WW",
    ".###WWW###W.",
    ".W#######WW.",
    "..W#####WW..",
    "....WWWW....",
], (2, 0))
STICK = place(blank(14, 14), ["...##", "..##.", ".##..", "##..."], (0, 10))
# Non la: straw cone with bamboo rings over the dark inside of its brim, thin red chin strap
HAT = [
    "......##......",
    ".....####.....",
    "....tttttt....",
    "...########...",
    "..tttttttttt..",
    ".############.",
    "##############",
]
HAT_BRIM = place(blank(14, 14), ["#" * 10], (2, 7))
HAT_STRAP = place(blank(14, 14), ["#........#", ".#......#.", "..######.."], (2, 8))
CHECKER = place(blank(14, 14), ["##KK##KK##K", "##KK##KK##K", "KK##KK##KK.", "KK##KK##K..", "##KK##KK##.", "##KK##KK##K"],
                (3, 1))
# Firecrackers: three sticks tied with a gold band, a thin fuse on each
CRACKER_SIDES = place(place(blank(14, 14), ["####"] * 10, (1, 4)), ["####"] * 10, (9, 4))
CRACKER_MID = place(blank(14, 14), ["####"] * 12, (5, 2))
CRACKER_TIE = place(blank(14, 14), ["#" * 14] * 2, (0, 9))
CRACKER_FUSES = place(blank(14, 14), ["...#....", "...#....", "#.......#", "#.......#"], (3, 0))
# Chicken glider: white hen with spread wings, red comb, orange beak and feet
HEN_WINGS = place(blank(14, 14), ["##..........##", "###........###", "####......####", ".####....####.", "..##########.."],
                  (0, 3))
HEN = place(blank(14, 14), ["..####..", ".######.", ".#K##K#.", ".##OO##.", "###RR###", "########", "########",
                            ".######.", "..####.."], (3, 2))
HEN_COMB = place(blank(14, 14), [".##.", "####"], (5, 0))
HEN_FEET = place(blank(14, 14), ["##..##", "##..##"], (4, 11))
# Crocs: bubble toe with holes, open heel, strap round the back, dark sole
CROC = place(blank(14, 14), [
    "........####..",
    "......########",
    ".....###K#K###",
    "##..###K#K#K##",
    "###.##########",
    "##############",
    "##############",
    ".############.",
], (0, 1))
CROC_STRAP = place(blank(14, 14), ["####", "#..#", "#..."], (0, 1))
CROC_SOLE = place(blank(14, 14), ["#" * 14, "." + "#" * 12 + "."], (0, 9))
# Hot potato: one flame (red base to yellow tips, yellow core) behind a tan potato with dark eyes
FLAME = place(blank(14, 14), [
    "......##..",
    "..##..##..",
    "..##.###.#",
    ".#######.#",
    ".#########",
    "##########",
    "####YY####",
    "###YYYY###",
    "###YYYY##.",
], (4, 0))
POTATO = place(blank(14, 14), [
    "....#####.",
    "..########",
    ".#########",
    "##p#######",
    "######p##.",
    "#########.",
    "####p###..",
    "#######...",
    "..##......",
], (1, 5))
# Milk tea: domed lid, tall cup with black pearls at the bottom, red straw
TEA_LID = place(blank(14, 14), ["..####..", ".######.", "########"], (3, 3))
TEA_CUP = place(blank(14, 14), ["########"] * 4 + ["#K##K###", "KK#KK#K#", ".#KK#KK.", ".######."], (3, 6))
TEA_STRAW = place(blank(14, 14), ["##"] * 5, (7, 0))
# Noise maker: striped party horn widening into a gold bell
HORN = place(blank(14, 14), [
    "##.......",
    "##WW.....",
    "##WW##...",
    "##WW##WW.",
    "##WW##WW#",
    "##WW##WW#",
    "##WW##WW.",
    "##WW##...",
    "##WW.....",
    "##.......",
], (0, 2))
HORN_BELL = place(blank(14, 14), ["..###", ".####"] + ["#####"] * 6 + [".####", "..###"], (9, 2))
# Range bow: striped limbs with a gold grip; the string and the arrow are flat lines, the arrowhead stays put
BOW = place(blank(14, 14), [
    "........####",
    ".....#WW####",
    "....G##W##.#",
    "...GGG#.....",
    "..GGG.......",
    ".##G........",
    ".W##........",
    ".WW.........",
    "###.........",
    "###.........",
    "##..........",
    "###.........",
], (1, 1))
BOW_STRING = place(blank(14, 14), ["." * (11 - i) + "#" + "." * i for i in range(12)], (1, 1))
BOW_PULLED = [
    place(blank(14, 14), [
        "...........#",
        "...........#",
        "..w.......#.",
        "...w......#.",
        "....w....#..",
        ".....w...#..",
        "......w..#..",
        ".......wB...",
        ".......B#...",
        "....###.....",
        "..##........",
        "##..........",
    ], (1, 1)),
    place(blank(14, 14), [
        "...........#",
        "...........#",
        "..w........#",
        "...w......#.",
        "....w.....#.",
        ".....w....#.",
        "......w...#.",
        ".......w.#..",
        "........wB..",
        ".......#B#..",
        "...####.....",
        "###.........",
    ], (1, 1)),
    place(blank(14, 14), [
        "...........#",
        "...........#",
        "..w........#",
        "...w.......#",
        "....w......#",
        ".....w.....#",
        "......w...#.",
        ".......w..#.",
        "........w.#.",
        ".........wB.",
        "......###B#.",
        "######......",
    ], (1, 1)),
]
ARROWHEAD = place(blank(14, 14), ["##", "##"], (1, 1))
# Smoke grenade: two smoke puffs over a steel cap on an olive body with a gold band
GRENADE = place(blank(14, 14), [".####.", "######", "GGGGGG", "######", "######", "######", "######", ".####."], (4, 6))
GRENADE_CAP = place(blank(14, 14), ["####", "######"], (4, 4))
PUFF = place(blank(14, 14), CIRCLE6, (0, 0))
PUFF_SMALL = place(blank(14, 14), [".##.", "####", "####", ".##."], (5, 0))
# Snow shovel on the diagonal: grip lower left, handle, steel blade upper right
SHOVEL_HANDLE = place(blank(14, 14), [".....##", "....##.", "...##..", "..##...", ".##....", "##.....", "#......"], (2, 6))
SHOVEL_GRIP = place(blank(14, 14), ["#..", "##.", "###"], (0, 11))
SHOVEL_BLADE = place(blank(14, 14), ["....#..", "...###.", "..#####", ".######", "######.", ".####..", "..##..."], (7, 0))
# Throwing TNT: red stick on the diagonal with a white band, fuse and spark at the upper right
TNT = place(blank(14, 14), [
    "........#..",
    ".......###.",
    "......#####",
    ".....#####.",
    "....WW###..",
    "...##WW#...",
    "..####W....",
    ".#####.....",
    "#####......",
    ".###.......",
    "..#........",
], (1, 2))
TNT_FUSE = place(blank(14, 14), [".#", "#."], (11, 1))
TNT_SPARK = place(blank(14, 14), ["##", "##"], (12, 0))

# Minigame icons (textures/minigame/<id>.png) and their reveal cards
# Traffic light: red, yellow and green lamps in a slate housing, a glint on the red one
TRAFFIC_LIGHT = place(place(place(place(blank(14, 14), ["#" * 8] * 14, (3, 0)),
                                  ["WRRR", "RRRR", "RRRR"], (5, 1)), ["YYYY"] * 3, (5, 5)), ["LLLL"] * 3, (5, 9))
# Crossed swords: steel blades, wood grips, gold guards; the right-hand sword lies over the left one
SWORD_BLADE = place(blank(14, 14), [
    "............##",
    "...........###",
    "..........###.",
    ".........###..",
    "........###...",
    ".......###....",
    "......###.....",
    ".....###......",
    "....###.......",
], (0, 0))
SWORD_GUARD = place(blank(14, 14), ["##....", ".##...", "..##..", "...##."], (1, 7))
SWORD_GRIP = place(blank(14, 14), ["..#", ".#.", "##.", "##."], (0, 10))


def mirrored(grid):
    return [line[::-1] for line in grid]


# Chair in three-quarter view with red cushions on the back and the seat, a beamed note over it
CHAIR = place(blank(14, 14), ["######"] * 6 + ["########", "#########", "##########", "##########",
                                                "#..#...#.#", "#..#...#.#", "#......#..", "#......#.."], (2, 0))
CHAIR_BACK = place(blank(14, 14), ["####"] * 4, (3, 1))
CHAIR_SEAT = place(blank(14, 14), [".######.", "########"], (3, 7))
NOTES = place(blank(14, 14), ["..####", "..####", "..#..#", "###.##", "###.##", "###..."], (8, 0))
# Sumo wrestler from the front: hair with a topknot over the face, round belly, belt with hanging cords, wide stance
WRESTLER = place(blank(14, 14), [
    "....######....",
    "....######....",
    "....#K##K#....",
    "....######....",
    "..##########..",
    ".############.",
    "##############",
    "##.########.##",
    "...########...",
    "...########...",
    "..###....###..",
    ".###......###.",
    ".###......###.",
], (0, 1))
TOPKNOT = place(blank(14, 14), ["......##......", "....######...."], (0, 0))
MAWASHI = place(blank(14, 14), ["########"] * 2, (3, 9))
MAWASHI_CORDS = place(blank(14, 14), ["#.#..#.#"] * 2, (3, 11))

# minigame id: layers, as in ICONS
MINIGAMES = {
    "red_light": [("slate", TRAFFIC_LIGHT, 2)],
    "brawl": [("steel", SWORD_BLADE, 3), ("wood", SWORD_GRIP, 2), ("gold", SWORD_GUARD, 3),
              ("steel", mirrored(SWORD_BLADE), 3), ("wood", mirrored(SWORD_GRIP), 2), ("gold", mirrored(SWORD_GUARD), 3)],
    "musical_chairs": [("wood", CHAIR, 2), ("red", CHAIR_BACK, 3), ("red", CHAIR_SEAT, 3), ("violet", NOTES, 3)],
    "sumo": [("wood", WRESTLER, 2), ("ink", TOPKNOT, 2), ("blue", MAWASHI, 3), ("blue", MAWASHI_CORDS, 0)],
}

# name: layers from back to front, each (tone, grid, body bands); the grids of one icon share their size
ICONS = {
    "ui_start": [("green", START, 3)],
    "ui_ready": [("green", CHECK, 3)],
    "ui_ready_done": [("steel", CHECK, 3)],
    "ui_restart": [("blue", SKIP, 3)],
    "ui_play_again": [("green", [line[::-1] for line in SKIP], 3)],
    "ui_leave": [("red", DOOR, 2), ("white", ARROW, 3)],
    "space_star": [("gold", STAR, 3)],
    "space_coin": [("lime", BADGE, 2), ("gold", on_badge(COIN, blank(14, 12)), 3)],
    **{f"space_{name}": [(tone, on_badge(symbol, BADGE), 2)] for name, (tone, symbol) in SYMBOLS.items()},
    "parkour_goal": [("gold", STAR, 3)],
    "checkpoint_flag": [("white", POLE, 2), ("green", FLAG, 3), ("wood", FLAG_BASE, 2)],
    "ui_check_green": [("green", BUTTON, 2), ("white", place(blank(14, 14), TICK, (2, 3)), 3)],
    "ui_gamepad": [("white", GAMEPAD, 2)],
    "ui_shop": [("wood", STALL, 2), ("red", AWNING, 2)],
    "ui_trophy": [("gold", CUP, 3), ("wood", PLINTH, 2)],
    "ui_double_coins": [("gold", place(blank(12, 12), COIN8, (0, 0)), 3),
                        ("gold", place(blank(12, 12), COIN8, (4, 4)), 3)],
    "ui_motorbike": [("steel", WHEELS, 2), ("steel", FORK, 2), ("red", TANK, 2), ("ink", SEAT, 2)],
    "ui_players_shown": [("blue", BUTTON, 2), ("white", place(blank(14, 14), EYE, (2, 4)), 3)],
    "ui_players_faded": [("magenta", place(BUTTON, EYE_LINE, (2, 4)), 2)],
    "ui_players_hidden": [("steel", place(BUTTON, EYE_SHUT, (1, 5)), 2)],
    "crown": [("gold", CROWN_TOP, 3), ("gold", CROWN_BAND, 3)],
    "queen_core": [("violet", place(blank(14, 14), GEM, (0, 4)), 3), ("gold", place(blank(14, 14), TIARA, (2, 0)), 3)],
    "speed_boost": [("orange", place(blank(14, 14), CHEVRON, (0, 6)), 3),
                    ("gold", place(blank(14, 14), CHEVRON, (0, 0)), 3)],
    "jump_marker": [("green", ARROW_DOWN, 3)],
    "scout_pulse": [("white", BRACKETS, 2), ("violet", place(blank(14, 14), CRYSTAL, (4, 0)), 3)],
    "spectate_compass": [("gold", CIRCLE14, 3), ("white", place(blank(14, 14), COMPASS_FACE, (3, 3)), 2)],
    "paint_bomb": [("pink", PAINT_BALL, 3), ("steel", PAINT_CAP, 2)],
    "target": [("red", TARGET, 3)],
    "sugar_rush": [("white", STICK, 2), ("pink", LOLLIPOP, 3)],
    "conical_hat": [("wood", HAT_BRIM, 2), ("red", HAT_STRAP, 0), ("straw", HAT, 3)],
    "finish_flag": [("steel", POLE, 2), ("white", CHECKER, 2), ("wood", FLAG_BASE, 2)],
    "firecracker": [("red", CRACKER_SIDES, 3), ("red", CRACKER_MID, 3), ("gold", CRACKER_TIE, 2),
                    ("ink", CRACKER_FUSES, 0)],
    "glider": [("orange", HEN_FEET, 2), ("white", HEN_WINGS, 2), ("red", HEN_COMB, 2), ("white", HEN, 3)],
    "clog": [("green", CROC_STRAP, 2), ("lime", CROC, 3), ("ink", CROC_SOLE, 2)],
    "hot_potato": [("fire", FLAME, 3), ("potato", POTATO, 3)],
    "milk_tea": [("white", TEA_LID, 2), ("straw", TEA_CUP, 3), ("red", TEA_STRAW, 2)],
    "noise_maker": [("violet", HORN, 3), ("gold", HORN_BELL, 3)],
    # The frames share one footprint, so the bow keeps its place while the string is drawn
    "range_bow": [("red", BOW, 3), ("white", BOW_STRING, 0)],
    **{f"range_bow_pulling_{i}": [("red", BOW, 3), ("white", pulled, 0), ("steel", ARROWHEAD, 2)]
       for i, pulled in enumerate(BOW_PULLED)},
    "smoke_grenade": [("white", PUFF, 2), ("white", PUFF_SMALL, 2), ("steel", GRENADE_CAP, 2), ("olive", GRENADE, 3)],
    "snow_shovel": [("wood", SHOVEL_HANDLE, 2), ("wood", SHOVEL_GRIP, 2), ("steel", SHOVEL_BLADE, 3)],
    "throwing_tnt": [("red", TNT, 3), ("ink", TNT_FUSE, 0), ("gold", TNT_SPARK, 3)],
}
SIDES = ((1, 0), (-1, 0), (0, 1), (0, -1))
AROUND = SIDES + ((1, 1), (1, -1), (-1, 1), (-1, -1))
OUTLINES = {shade for ramp in TONES.values() for shade in ramp[:2]}


def ring(cells):
    return {(x + dx, y + dy) for x, y in cells for dx, dy in AROUND} - set(cells)


def offset(cells, flat=frozenset(), size=16):
    """Shift that leaves equal margins around every opaque pixel, outline included (flat cells have none). When the
    size is odd, the spare pixel goes to the side that brings the centroid closer to the slot centre."""
    pixels = set(cells) | ring(cells) | set(flat)

    def axis(values):
        spare = size - 1 - min(values) - max(values)
        mean = sum(v + 0.5 for v in values) / len(values)
        return min((spare // 2, (spare + 1) // 2), key=lambda shift: abs(mean + shift - size / 2))
    return axis([x for x, _ in pixels]), axis([y for _, y in pixels])


def shade(tone, cells, bands):
    """Colours of one layer, outline included, and the darker step of each body colour for shadows cast on it."""
    if not bands:
        return {cell: DETAIL[c] if c != "#" else TONES[tone][6] for cell, c in cells.items()}, {}
    lower_line, upper_line, under, low, middle, lower_inline, high, upper_inline, light = TONES[tone]
    shadow = {upper_inline: high, light: high, high: middle, lower_inline: middle, middle: low, low: under,
              under: under}
    body = (high, middle, low)[:bands]
    top = min(y for _, y in cells)
    height = max(y for _, y in cells) - top + 1
    split = top - 1 + round(SPLIT * (height + 2))
    lower_edge = {(x, y) for x, y in cells if (x, y + 1) not in cells}
    colours = {}
    for (x, y), c in cells.items():
        if c != "#":
            colours[(x, y)] = DETAIL[c]
            continue

        def out(dx, dy):
            return (x + dx, y + dy) not in cells
        upper = y < split
        if upper and out(-1, 0) and out(0, -1):
            colour = light
        elif (x, y) in lower_edge:
            colour = under
        elif (x, y + 1) in lower_edge or any(out(dx, dy) for dx, dy in SIDES):
            colour = upper_inline if upper else lower_inline
        else:
            colour = body[(y - top) * bands // height]
        if cells.get((x, y - 1), "#") != "#":
            colour = shadow[colour]
        colours[(x, y)] = colour
    for x, y in ring(cells):
        colours[(x, y)] = upper_line if y < split else lower_line
    return colours, shadow


def toned(layers, size=16):
    """Square icon of `size` pixels (16 for items, 10 for the HUD) from its layers."""
    grids = [{(x, y): c for y, line in enumerate(rows) for x, c in enumerate(line) if c != "."}
             for _, rows, _ in layers]
    shift_x, shift_y = offset({cell for (_, _, bands), grid in zip(layers, grids) if bands for cell in grid},
                              {cell for (_, _, bands), grid in zip(layers, grids) if not bands for cell in grid},
                              size)
    painted = {}
    below = None
    for (tone, _, bands), grid in zip(layers, grids):
        cells = {(x + shift_x, y + shift_y): c for (x, y), c in grid.items()}
        colours, shadow = shade(tone, cells, bands)
        if below:
            # Each layer casts a one-step shadow on the uncovered body of the layer under it
            fill, darker = below
            for x, y in colours:
                if (x, y + 1) in fill and (x, y + 1) not in colours:
                    painted[(x, y + 1)] = darker.get(painted[(x, y + 1)], painted[(x, y + 1)])
        painted.update(colours)
        below = cells, shadow
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for pixel, colour in painted.items():
        image.putpixel(pixel, colour + (255,))
    return image


def icons():
    return {name: toned(layers) for name, layers in ICONS.items()}


MINIGAME_OUT = REPO / "resourcepack/assets/mcparty/textures/minigame"
# A reveal card (26x26) is a gold rim lit from the top round a cream panel, with the minigame icon on its 16x16 middle.
# The light panel lets every icon's dark outline stand out, warm ones (fire, ants, wrestler) included.
CARD_INK = (0x24, 0x10, 0x06)
CARD_RIM = ((0xFF, 0xF0, 0xA8), (0xFF, 0xD8, 0x4A), (0xFC, 0xBA, 0x1E), (0xD0, 0x86, 0x10), (0x8E, 0x52, 0x08))
CARD_PANEL = ((0xFF, 0xF2, 0xD2), (0xF4, 0xDC, 0xA6))
CARD_PANEL_LINE = (0xB8, 0x79, 0x1A)
CARD_LOWER = 13


def card(icon):
    image = Image.new("RGBA", (26, 26), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    light, upper, body, lower, deep = CARD_RIM
    # ink outline with cut corners, then the rim: light top and upper sides, darker lower sides and bottom
    draw.rectangle([2, 0, 23, 25], fill=CARD_INK)
    draw.rectangle([0, 2, 25, 23], fill=CARD_INK)
    draw.point([(1, 1), (24, 1), (1, 24), (24, 24)], fill=CARD_INK)
    draw.rectangle([2, 1, 23, 24], fill=body)
    draw.rectangle([1, 2, 24, 23], fill=body)
    draw.line([2, 1, 23, 1], fill=light)
    draw.line([1, 2, 1, 12], fill=light)
    draw.line([24, 2, 24, 12], fill=upper)
    draw.line([2, 2, 23, 2], fill=upper)
    draw.line([1, 13, 1, 23], fill=lower)
    draw.line([24, 13, 24, 23], fill=lower)
    draw.line([2, 23, 23, 23], fill=lower)
    draw.line([2, 24, 23, 24], fill=deep)
    draw.rectangle([3, 3, 22, 22], fill=CARD_PANEL_LINE)
    draw.rectangle([4, 4, 21, 21], fill=CARD_PANEL[0])
    draw.rectangle([4, 4 + CARD_LOWER, 21, 21], fill=CARD_PANEL[1])
    image.alpha_composite(icon, (5, 5))
    return image


def coin_texture():
    """Texture of the 14x14x4 coin box (32x32, 2 px per UV unit, one texel per model unit): the face at 0,0, the
    edge strip under it and the same strip turned upright beside it. A model gets no dark outline: it wraps round
    the box and looks dirty, so the face keeps only its bevel and the flat edge is lighter where it meets a face."""
    face = toned([("gold", COIN_FACE, 3)]).crop((1, 1, 15, 15))
    tone = TONES["gold"]
    strip = Image.new("RGBA", (14, 4))
    for y, colour in enumerate((tone[7], tone[4], tone[4], tone[7])):
        for x in range(14):
            strip.putpixel((x, y), colour + (255,))
    image = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    image.paste(face, (0, 0))
    image.paste(strip, (0, 14))
    image.paste(strip.transpose(Image.Transpose.ROTATE_90), (14, 0))
    return image


# Round recap: every space is a 12 px tile on a 4 px road, one art pixel per texel. Tiles and tokens are centred on
# the texture centre, which is the space's place on the road; a straight road runs between two space centres
# RECAP_PITCH apart, a turn joins the ends of two rows RECAP_ROW_PITCH apart (RecapLayout.PITCH and ROW_PITCH).
# Lit roads and the token are white, tinted by the plugin.
RECAP_TILE = ["#" * 10] * 10
RECAP_TILES = {
    "normal": [("slate", RECAP_TILE, 2)],
    "start": [("green", place(RECAP_TILE, ["WW....", "WWWW..", "WWWWWW", "WWWWWW", "WWWW..", "WW...."], (3, 2)), 2)],
    "coin": [("lime", RECAP_TILE, 2), ("gold", place(blank(10, 10), COIN, (2, 2)), 3)],
    "lucky": [("blue", place(RECAP_TILE, SYMBOLS["lucky"][1], (2, 1)), 2)],
    "event": [("magenta", place(RECAP_TILE, SYMBOLS["event"][1], (2, 2)), 2)],
    "trap": [("red", place(RECAP_TILE, SYMBOLS["trap"][1], (4, 2)), 2)],
    "finish": [("steel", place(RECAP_TILE, SYMBOLS["finish"][1], (1, 1)), 2)],
}
RECAP_PITCH = 18
RECAP_ROW_PITCH = 20
TURN_RADIUS = RECAP_ROW_PITCH // 2


def recap_tile(layers):
    """A space tile with the shadow it casts on the road below it."""
    image = toned(layers)
    for x in range(2, 14):
        for y in range(14, 16):
            image.putpixel((x, y), RECAP_DROP + (255,))
    return image


def paint(size, cells, colour, rim=None):
    """`cells` in `colour` on a clear square, ringed by `rim` (8 neighbours) where given; off-canvas cells drop."""
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    layers = ((ring(cells), rim), (cells, colour)) if rim else ((cells, colour),)
    for pixels, tone in layers:
        for x, y in pixels:
            if 0 <= x < size and 0 <= y < size:
                image.putpixel((x, y), tone + (255,))
    return image


def straight(step, width):
    """Road cells of `width` rows from the left space centre (x 0) to the right one (x RECAP_PITCH), `step` px lower
    there, on a square texture of RECAP_PITCH."""
    mid = RECAP_PITCH // 2
    return {(x, mid + (step if x >= mid else 0) + dy) for x in range(RECAP_PITCH)
            for dy in range(-(width // 2), width - width // 2)}


def turn(width):
    """Road cells of a right-hand turn from a space centre at (8, 16 - TURN_RADIUS) round to the one at
    (8, 16 + TURN_RADIUS) below it."""
    cells = set()
    for t in range(49):
        angle = math.pi * t / 48
        x = math.floor(8 + TURN_RADIUS * math.sin(angle) + 0.5)
        y = math.floor(16 - TURN_RADIUS * math.cos(angle) + 0.5)
        cells |= {(x + dx, y + dy) for dx in range(-(width // 2), width - width // 2)
                  for dy in range(-(width // 2), width - width // 2)}
    return cells


def recap_token():
    """A token's frame: white face mat ringed in ink, corners cut; the player's face sits in its middle 8 x 8."""
    cells = {(x, y) for x in range(2, 14) for y in range(2, 14)} - {(2, 2), (13, 2), (2, 13), (13, 13)}
    image = paint(16, cells, WHITE)
    for x, y in cells:
        if not {(x + dx, y + dy) for dx, dy in SIDES} <= cells:
            image.putpixel((x, y), TONES["ink"][0] + (255,))
    return image


# name: builder of a custom model's texture, saved next to the icons but kept out of the lint and contact sheet
MODEL_TEXTURES = {
    "coin": coin_texture,
    **{f"recap_tile_{name}": (lambda layers=layers: recap_tile(layers)) for name, layers in RECAP_TILES.items()},
    **{f"recap_road{suffix}": (lambda step=step: paint(RECAP_PITCH, straight(step, 4), RECAP_ROAD, RECAP_ROAD_EDGE))
       for suffix, step in (("", 0), ("_up", -1), ("_down", 1))},
    **{f"recap_road_lit{suffix}": (lambda step=step: paint(RECAP_PITCH, straight(step, 2), WHITE))
       for suffix, step in (("", 0), ("_up", -1), ("_down", 1))},
    "recap_turn": lambda: paint(32, turn(4), RECAP_ROAD, RECAP_ROAD_EDGE),
    "recap_turn_lit": lambda: paint(32, turn(2), WHITE),
    "recap_token": recap_token,
}


def flat_colours(layers):
    """Colours of the flat layers, which may sit on the edge of an icon without an outline."""
    return {DETAIL[c] if c != "#" else TONES[tone][6]
            for tone, rows, bands in layers if not bands for line in rows for c in line if c != "."}


def lint(name, image, flat=frozenset()):
    """Problems of one icon: half-transparent pixels, an edge pixel that is not an outline or flat colour, or
    margins that differ by more than a pixel."""
    problems = []
    pixels = image.load()
    size = image.width
    for y in range(size):
        for x in range(size):
            r, g, b, a = pixels[x, y]
            if a not in (0, 255):
                problems.append(f"alpha {a} at {x},{y}")
            if a == 0:
                continue
            edge = any(not (0 <= x + dx < size and 0 <= y + dy < size) or pixels[x + dx, y + dy][3] == 0
                       for dx, dy in SIDES)
            if edge and (r, g, b) not in OUTLINES and (r, g, b) not in flat:
                problems.append(f"edge {x},{y} is not an outline colour")
    left, top, right, bottom = image.getbbox()
    if abs(left - (size - right)) > 1 or abs(top - (size - bottom)) > 1:
        problems.append(f"margins left {left}, right {size - right}, top {top}, bottom {size - bottom}")
    return [f"{name}: {p}" for p in problems]


def sheet(images, out, zoom=8):
    names = list(images)
    cell = 16 * zoom + 12
    width = len(names) * cell + 12
    canvas = Image.new("RGBA", (width, cell * 2 + 16 * 2 + 36), (0x3a, 0x5e, 0x8c, 255))
    draw = ImageDraw.Draw(canvas)
    for row, backdrop in enumerate(((0x8b, 0x8b, 0x8b, 255), (0x20, 0x22, 0x28, 255))):
        for i, name in enumerate(names):
            x, y = 12 + i * cell, 12 + row * cell
            draw.rectangle([x, y, x + 16 * zoom - 1, y + 16 * zoom - 1], fill=backdrop)
            canvas.alpha_composite(images[name].resize((16 * zoom, 16 * zoom), Image.NEAREST), (x, y))
    # 1x and 2x rows as the game shows them
    y = 12 + cell * 2
    for i, name in enumerate(names):
        canvas.alpha_composite(images[name], (12 + i * 20, y))
        canvas.alpha_composite(images[name].resize((32, 32), Image.NEAREST), (12 + len(names) * 20 + 16 + i * 36, y))
    canvas.save(out)


if __name__ == "__main__":
    built = icons()
    games = {name: toned(layers) for name, layers in MINIGAMES.items()}
    wanted = set(sys.argv[2:])
    if wanted:
        built = {k: v for k, v in built.items() if k in wanted}
        games = {k: v for k, v in games.items() if k in wanted}
    layers_of = ICONS | MINIGAMES
    problems = [p for name, image in (built | games).items() for p in lint(name, image, flat_colours(layers_of[name]))]
    for problem in problems:
        print(problem)
    OUT.mkdir(parents=True, exist_ok=True)
    for name, image in built.items():
        image.save(OUT / f"{name}.png")
    for name, build in MODEL_TEXTURES.items():
        if not wanted or name in wanted:
            build().save(OUT / f"{name}.png")
    for name, image in games.items():
        image.save(MINIGAME_OUT / f"{name}.png")
    # every minigame icon, drawn here or by hand, gets its card
    for path in sorted(MINIGAME_OUT.glob("*.png")):
        if not path.stem.startswith("card_") and (not wanted or path.stem in wanted):
            card(Image.open(path).convert("RGBA")).save(MINIGAME_OUT / f"card_{path.stem}.png")
    if len(sys.argv) > 1:
        sheet(built | games, sys.argv[1])
    print("%d icons, %d problems" % (len(built) + len(games), len(problems)))
    sys.exit(1 if problems else 0)
