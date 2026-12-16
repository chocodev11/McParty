"""Measures how people move in Minecraft and writes src/main/resources/bot-motion.txt for the bots.

Source: OpenAI VPT contractor recordings (https://github.com/openai/Video-Pre-Training), one action line per
client tick (20 Hz) with yaw, pitch, position, keys and mouse buttons. Only the derived quantile tables are
written; the recordings stay in the cache folder.

Run from the repository root:
    python tools/bot_motion.py [--cache build/vpt] [--files 48] [--seed 7]
"""
import argparse
import json
import math
import random
import urllib.request
from collections import defaultdict
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
OUT = REPO / "src/main/resources/bot-motion.txt"
INDEXES = {
    "6xx": "https://openaipublic.blob.core.windows.net/minecraft-rl/snapshots/all_6xx_Jun_29.json",
    "8xx": "https://openaipublic.blob.core.windows.net/minecraft-rl/snapshots/all_8xx_Jun_29.json",
    "9xx": "https://openaipublic.blob.core.windows.net/minecraft-rl/snapshots/all_9xx_Jun_29.json",
    "10xx": "https://openaipublic.blob.core.windows.net/minecraft-rl/snapshots/all_10xx_Jun_29.json",
}
QUANTILES = 11  # 0 %, 10 %, ..., 100 %


def download(url, dest):
    if dest.exists() and dest.stat().st_size > 0:
        return dest
    part = dest.with_suffix(dest.suffix + ".part")
    with urllib.request.urlopen(url, timeout=60) as response, open(part, "wb") as out:
        while chunk := response.read(1 << 20):
            out.write(chunk)
    part.replace(dest)
    return dest


def candidates(cache, seed):
    """Every recording, ordered to spread over the task versions and over as many contractors as possible."""
    rng = random.Random(seed)
    per_version = []
    for version, url in INDEXES.items():
        index = json.loads(download(url, cache / f"index_{version}.json").read_text())
        by_player = defaultdict(list)
        for rel in index["relpaths"]:
            alias = rel.rsplit("/", 1)[1].rsplit("-", 3)[0]
            by_player[alias].append(index["basedir"] + rel.removesuffix(".mp4") + ".jsonl")
        players = sorted(by_player)
        rng.shuffle(players)
        per_version.append([rng.choice(by_player[p]) for p in players])
    while any(per_version):
        for urls in per_version:
            if urls:
                yield urls.pop()


def fetch(cache, count, seed):
    """Downloads recordings until there are enough; some listed in the indexes were never uploaded."""
    cache.mkdir(parents=True, exist_ok=True)
    files = []
    for url in candidates(cache, seed):
        if len(files) == count:
            break
        dest = cache / url.rsplit("/", 1)[1]
        try:
            files.append(download(url, dest))
        except OSError as error:
            print(f"skip {url}: {error}")
    return files


# Items whose use is not a block placement
NOT_PLACED = ("_pickaxe", "_axe", "_shovel", "_hoe", "_sword", "bow", "bucket", "flint_and_steel", "bone_meal",
              "apple", "bread", "beef", "porkchop", "chicken", "mutton", "cod", "salmon", "potato", "carrot",
              "cookie", "melon_slice", "stew", "berries", "egg", "snowball", "ender_pearl", "shears", "boat",
              "spawn_egg", "kelp", "pie", "rabbit", "beetroot", "fishing_rod")
FLICK_SPEED = 1.0       # deg per tick: slower than this the camera is held, not turned
FLICK_BINS = (3, 10, 25, 50, 100)
CORRECTION_WINDOW = 8   # ticks after a flick in which a smaller flick counts as its correction


class Tick:
    __slots__ = ("yaw", "pitch", "x", "y", "z", "keys", "buttons", "placed")

    def __init__(self, line, placed):
        self.yaw, self.pitch = line["yaw"], line["pitch"]
        self.x, self.y, self.z = line["xpos"], line["ypos"], line["zpos"]
        keyboard = line["keyboard"]
        self.keys = {k.removeprefix("key.keyboard.") for k in keyboard["keys"]}
        self.buttons = set(line["mouse"]["buttons"])
        self.placed = placed


def placements(stats):
    return sum(count for key, count in stats.items()
               if key.startswith("minecraft.use_item:") and not key.endswith(NOT_PLACED))


def runs(path):
    """Unbroken stretches of gameplay ticks: no open screen, no skipped tick, no teleport."""
    run, last_tick, last_placed = [], None, None
    with open(path, encoding="utf-8") as lines:
        for raw in lines:
            try:
                line = json.loads(raw)
            except json.JSONDecodeError:
                line = {}
            if "yaw" not in line:
                last_tick = None
                continue
            placed_total = placements(line.get("stats", {}))
            placed = last_placed is not None and placed_total > last_placed
            last_placed = placed_total
            tick = Tick(line, placed)
            broken = (line["isGuiOpen"] or last_tick is None or line["tick"] != last_tick + 1
                      or run and math.dist((tick.x, tick.y, tick.z), (run[-1].x, run[-1].y, run[-1].z)) > 2.0)
            last_tick = line["tick"]
            if broken:
                if len(run) > 20:
                    yield run
                run = [] if line["isGuiOpen"] else [tick]
                continue
            run.append(tick)
    if len(run) > 20:
        yield run


def turn(a, b):
    """(yaw, pitch) change from tick a to tick b, yaw wrapped to [-180, 180)."""
    return (b.yaw - a.yaw + 540.0) % 360.0 - 180.0, b.pitch - a.pitch


def flicks(run):
    """Stretches of fast camera movement: (first tick, last tick, net yaw, net pitch)."""
    found, start = [], None
    for i in range(1, len(run) + 1):
        moving = i < len(run) and math.hypot(*turn(run[i - 1], run[i])) >= FLICK_SPEED
        if moving and start is None:
            start = i
        elif not moving and start is not None:
            yaw = sum(turn(run[j - 1], run[j])[0] for j in range(start, i))
            found.append((start, i - 1, yaw, run[i - 1].pitch - run[start - 1].pitch))
            start = None
    return found


def quantiles(values):
    values = sorted(values)
    if not values:
        return [0.0] * QUANTILES
    return [values[round(q * (len(values) - 1) / (QUANTILES - 1))] for q in range(QUANTILES)]


def median(values):
    return quantiles(values)[QUANTILES // 2]


def measure(files):
    rest_yaw, rest_pitch, rest_ticks, rest_same, rest_signed = [], [], 0, 0, 0
    flick_ticks = defaultdict(list)
    correction, side, correction_gap = [], [], []
    walk_pitch_by_file, walk_drift = [], []
    walk_ticks = strafe_ticks = 0
    strafe_runs = []
    jump_rates, jump_gaps = [], []
    place_gaps, bridge_pitch, bridge_backward, bridge_moving = [], [], 0, 0
    ticks_total = 0

    for path in files:
        pitches, fast, jumps = [], 0, 0
        for run in runs(path):
            ticks_total += len(run)
            moves = flicks(run)
            busy = set()
            for start, end, _, _ in moves:
                busy.update(range(start - 2, end + 3))
            # Held camera: every tick away from a flick
            last_sign = 0
            for i in range(1, len(run)):
                if i in busy:
                    continue
                dyaw, dpitch = turn(run[i - 1], run[i])
                rest_ticks += 1
                if dyaw:
                    rest_yaw.append(abs(dyaw))
                    sign = 1 if dyaw > 0 else -1
                    if last_sign:
                        rest_signed += 1
                        rest_same += sign == last_sign
                    last_sign = sign
                if dpitch:
                    rest_pitch.append(abs(dpitch))
            for k, (start, end, yaw, pitch) in enumerate(moves):
                amplitude = math.hypot(yaw, pitch)
                if amplitude < FLICK_BINS[0]:
                    continue
                bin_floor = max(b for b in FLICK_BINS if amplitude >= b)
                flick_ticks[bin_floor].append(end - start + 1)
                if amplitude < 10:
                    continue
                ux, uy = yaw / amplitude, pitch / amplitude
                follow = next((m for m in moves[k + 1:] if m[0] - end <= CORRECTION_WINDOW), None)
                if follow and math.hypot(follow[2], follow[3]) < 0.5 * amplitude:
                    correction.append((follow[2] * ux + follow[3] * uy) / amplitude)
                    side.append((follow[3] * ux - follow[2] * uy) / amplitude)
                    correction_gap.append(follow[0] - end - 1)
                else:
                    correction.append(0.0)
                    side.append(0.0)
            # Walking, sneaking, jumping and placing
            last_jump = None
            for i in range(1, len(run)):
                a, b = run[i - 1], run[i]
                speed = math.hypot(b.x - a.x, b.z - a.z)
                if "w" in b.keys and not b.buttons and "left.shift" not in b.keys and speed > 0.1:
                    walk_ticks += 1
                    pitches.append(b.pitch)
                    if b.keys & {"a", "d"}:
                        strafe_ticks += 1
                if speed > 0.2 and "left.shift" not in b.keys:
                    fast += 1
                    if "space" in b.keys and "space" not in a.keys:
                        jumps += 1
                        if last_jump is not None and i - last_jump <= 30:
                            jump_gaps.append(i - last_jump)
                        last_jump = i
                if b.placed:
                    if "left.shift" in b.keys and b.pitch >= 55:
                        bridge_pitch.append(b.pitch)
                        if speed > 0.005:
                            bridge_moving += 1
                            look_x, look_z = -math.sin(math.radians(b.yaw)), math.cos(math.radians(b.yaw))
                            bridge_backward += (b.x - a.x) * look_x + (b.z - a.z) * look_z < 0
            placed_at = [i for i, t in enumerate(run) if t.placed]
            place_gaps.extend(b - a for a, b in zip(placed_at, placed_at[1:]) if b - a <= 40)
            for key in ("a", "d"):
                held = 0
                for t in run:
                    if key in t.keys:
                        held += 1
                    elif held:
                        strafe_runs.append(held)
                        held = 0
        if len(pitches) > 200:
            centre = median(pitches)
            walk_pitch_by_file.append(centre)
            walk_drift.extend(p - centre for p in pitches)
        if fast > 200:
            jump_rates.append(100.0 * jumps / fast)

    return {
        "ticks": ticks_total,
        "rest.yaw-moving": len(rest_yaw) / max(1, rest_ticks),
        "rest.pitch-moving": len(rest_pitch) / max(1, rest_ticks),
        "rest.same-sign": rest_same / max(1, rest_signed),
        "rest.yaw": quantiles(rest_yaw),
        "rest.pitch": quantiles(rest_pitch),
        **{f"flick.ticks.{b}": quantiles(flick_ticks[b]) for b in FLICK_BINS},
        "flick.correction": quantiles(correction),
        "flick.side": quantiles(side),
        "flick.gap": quantiles(correction_gap),
        "walk.pitch": quantiles(walk_pitch_by_file),
        "walk.drift": quantiles(walk_drift),
        "walk.strafe": strafe_ticks / max(1, walk_ticks),
        "walk.strafe-ticks": quantiles(strafe_runs),
        "run.jumps": quantiles(jump_rates),
        "run.jump-gap": quantiles(jump_gaps),
        "place.gap": quantiles(place_gaps),
        "bridge.pitch": quantiles(bridge_pitch),
        "bridge.backward": bridge_backward / max(1, bridge_moving),
        "counts": {"recordings": len(files), "flicks": sum(map(len, flick_ticks.values())),
                   "walk files": len(walk_pitch_by_file), "jump files": len(jump_rates),
                   "placements": len(place_gaps), "bridge placements": len(bridge_pitch),
                   "bridge moving": bridge_moving},
    }


def write(stats):
    counts = stats.pop("counts")
    ticks = stats.pop("ticks")
    lines = [
        f"# Human camera and key habits from {counts['recordings']} OpenAI VPT contractor recordings, {ticks} client",
        "# ticks (tools/bot_motion.py). Degrees and ticks; a list holds 11 quantiles, 0 % to 100 % in steps of 10 %.",
    ]
    for key, value in stats.items():
        text = " ".join(f"{v:.4g}" for v in value) if isinstance(value, list) else f"{value:.4g}"
        lines.append(f"{key}={text}")
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(counts)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--cache", type=Path, default=REPO / "build/vpt")
    parser.add_argument("--files", type=int, default=48)
    parser.add_argument("--seed", type=int, default=7)
    args = parser.parse_args()
    write(measure(fetch(args.cache, args.files, args.seed)))
