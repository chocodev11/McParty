package dev.epicc.minigame.greybox;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Runs the lava of a blueprint the way the overworld does until nothing would move, so a painted map holds still: a
 * spring spreads three blocks towards the nearest drop, falls where it can and spreads again where it lands. Follows
 * {@code FlowingFluid} and {@code LavaFluid} of 26.1.2, with no new sources (the game rule's default). Only air and
 * lava take the flow; every other block counts as a full one.
 */
final class LavaFlow {

    private static final String SOURCE = "minecraft:lava";
    private static final String FLOWING = "minecraft:lava[level=";
    private static final int NONE = -1;
    /** Block levels as the game writes them: 0 is a source, 2, 4 and 6 run ever thinner, 8 is falling. */
    private static final int FALLING = 8;
    private static final int DROP_OFF = 2;
    private static final int SLOPE_SEARCH = 2;
    private static final int MAX_TICKS = 2_000_000;
    private static final int[][] SIDES = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    private record Cell(int x, int y, int z) {
    }

    private final Voxels v;
    private final ArrayDeque<Cell> queue = new ArrayDeque<>();
    private final Set<Cell> queued = new HashSet<>();
    private int changes;

    private LavaFlow(Voxels v) {
        this.v = v;
    }

    static boolean isLava(String state) {
        return state.equals(SOURCE) || state.startsWith(FLOWING);
    }

    /**
     * @return how many blocks changed, 0 when the lava was already at rest
     * @throws IllegalArgumentException when the lava would run out of the blueprint
     */
    static int settle(Voxels v) {
        LavaFlow flow = new LavaFlow(v);
        v.forEach((x, y, z, state) -> {
            if (isLava(state)) {
                flow.wake(x, y, z);
            }
        });
        for (int ticks = 0; !flow.queue.isEmpty(); ticks++) {
            if (ticks > MAX_TICKS) {
                throw new IllegalStateException("the lava never comes to rest");
            }
            Cell cell = flow.queue.poll();
            flow.queued.remove(cell);
            flow.tick(cell.x, cell.y, cell.z);
        }
        return flow.changes;
    }

    private void tick(int x, int y, int z) {
        int level = level(x, y, z);
        if (level == NONE) {
            return;
        }
        if (level != 0) {
            int next = fed(x, y, z);
            if (next != level) {
                set(x, y, z, next);
                if (next == NONE) {
                    return;
                }
                level = next;
            }
        }
        if (v.isAir(x, y - 1, z)) {
            set(x, y - 1, z, FALLING);
            if (sources(x, y, z) >= 3) {
                spread(x, y, z, level);
            }
        } else if (level == 0 || !drops(x, y, z)) {
            spread(x, y, z, level);
        }
    }

    /** Every side with the shortest way to a drop takes the lava; the others stay dry. */
    private void spread(int x, int y, int z, int level) {
        if (level < FALLING && amount(level) <= DROP_OFF) {
            return;
        }
        int shortest = Integer.MAX_VALUE;
        List<Cell> targets = new ArrayList<>(4);
        for (int[] side : SIDES) {
            int tx = x + side[0];
            int tz = z + side[1];
            if (!passable(tx, y, tz)) {
                continue;
            }
            int distance = drops(tx, y, tz) ? 0 : slope(tx, y, tz, 1, x, z);
            if (distance < shortest) {
                targets.clear();
            }
            if (distance <= shortest) {
                shortest = distance;
                if (v.isAir(tx, y, tz)) {
                    targets.add(new Cell(tx, y, tz));
                }
            }
        }
        for (Cell target : targets) {
            set(target.x, target.y, target.z, fed(target.x, target.y, target.z));
        }
    }

    /** Steps to the nearest drop, searching on from a cell reached from {@code (fromX, fromZ)}. */
    private int slope(int x, int y, int z, int step, int fromX, int fromZ) {
        int shortest = 1000;
        for (int[] side : SIDES) {
            int tx = x + side[0];
            int tz = z + side[1];
            if (tx == fromX && tz == fromZ || !passable(tx, y, tz)) {
                continue;
            }
            if (drops(tx, y, tz)) {
                return step;
            }
            if (step < SLOPE_SEARCH) {
                shortest = Math.min(shortest, slope(tx, y, tz, step + 1, x, z));
            }
        }
        return shortest;
    }

    /** The level a cell that is not a source holds, given what flows into it. */
    private int fed(int x, int y, int z) {
        if (level(x, y + 1, z) != NONE) {
            return FALLING;
        }
        int highest = 0;
        for (int[] side : SIDES) {
            int next = level(x + side[0], y, z + side[1]);
            if (next != NONE) {
                highest = Math.max(highest, amount(next));
            }
        }
        return highest <= DROP_OFF ? NONE : FALLING - highest + DROP_OFF;
    }

    private int sources(int x, int y, int z) {
        int count = 0;
        for (int[] side : SIDES) {
            if (level(x + side[0], y, z + side[1]) == 0) {
                count++;
            }
        }
        return count;
    }

    private boolean drops(int x, int y, int z) {
        return v.isAir(x, y - 1, z) || level(x, y - 1, z) != NONE;
    }

    private boolean passable(int x, int y, int z) {
        return v.isAir(x, y, z) || level(x, y, z) > 0;
    }

    private static int amount(int level) {
        return level == 0 || level >= FALLING ? 8 : 8 - level;
    }

    private int level(int x, int y, int z) {
        String state = v.get(x, y, z);
        if (state.equals(SOURCE)) {
            return 0;
        }
        return state.startsWith(FLOWING) ? Integer.parseInt(state.substring(FLOWING.length(), state.length() - 1)) : NONE;
    }

    private void set(int x, int y, int z, int level) {
        v.set(x, y, z, level == NONE ? Voxels.AIR : level == 0 ? SOURCE : FLOWING + level + "]");
        changes++;
        wake(x, y, z);
        wake(x, y - 1, z);
        wake(x, y + 1, z);
        for (int[] side : SIDES) {
            wake(x + side[0], y, z + side[1]);
        }
    }

    private void wake(int x, int y, int z) {
        Cell cell = new Cell(x, y, z);
        if (level(x, y, z) != NONE && queued.add(cell)) {
            queue.add(cell);
        }
    }
}
