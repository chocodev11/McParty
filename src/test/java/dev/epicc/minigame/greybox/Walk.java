package dev.epicc.minigame.greybox;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Reachability over a {@link Voxels} grid for map tests: a player steps onto the next column at the same level,
 * hops up one block (which also climbs stairs), drops off an edge by up to four blocks and, when a test allows
 * it, sprint-jumps a gap.
 */
final class Walk {

    private static final int MAX_DROP = 4;
    private static final int JUMP_DROP = 3;
    private static final int NONE = Integer.MIN_VALUE;
    /** Blocks without a collision box worth stopping for. */
    private static final Set<String> THIN = Set.of("minecraft:snow", "minecraft:fire", "minecraft:soul_fire",
            "minecraft:poppy", "minecraft:dandelion", "minecraft:cornflower", "minecraft:azure_bluet",
            "minecraft:oxeye_daisy", "minecraft:allium", "minecraft:dead_bush", "minecraft:pink_petals",
            "minecraft:sculk_vein", "minecraft:glow_lichen", "minecraft:light");

    private Walk() {
    }

    static long key(int x, int y, int z) {
        return ((long) (x & 0xFFFF) << 32) | ((long) (y & 0xFFFF) << 16) | (z & 0xFFFF);
    }

    /** Body-sized gap of two free blocks over a block that holds a player up. */
    static boolean standable(Voxels v, int x, int y, int z) {
        return passable(v, x, y, z) && passable(v, x, y + 1, z) && supports(v, x, y - 1, z);
    }

    static boolean passable(Voxels v, int x, int y, int z) {
        String state = v.get(x, y, z);
        if (state.equals(Voxels.AIR)) {
            return true;
        }
        int bracket = state.indexOf('[');
        String id = bracket < 0 ? state : state.substring(0, bracket);
        return THIN.contains(id) || id.endsWith("_carpet") || id.endsWith("torch") || id.endsWith("candle")
                || id.endsWith("_skull") || id.endsWith("grass") || id.endsWith("fern");
    }

    private static boolean supports(Voxels v, int x, int y, int z) {
        if (!v.contains(x, y, z) || passable(v, x, y, z)) {
            return false;
        }
        String id = v.get(x, y, z);
        return !(id.contains("water") || id.contains("lava") || id.contains("cobweb") || id.contains("ladder"));
    }

    /** Every standing cell (feet position) a player can walk to from the start. */
    static Set<Long> reach(Voxels v, int sx, int sy, int sz) {
        return reach(v, sx, sy, sz, 0);
    }

    /**
     * Like {@link #reach(Voxels, int, int, int)}; with {@code maxGap > 0} the player may also jump a gap of up to
     * {@code maxGap} blocks to the same level or up to three below, or {@code maxGap - 1} blocks one level up.
     */
    static Set<Long> reach(Voxels v, int sx, int sy, int sz, int maxGap) {
        if (!standable(v, sx, sy, sz)) {
            throw new IllegalArgumentException("start is not standable: " + sx + " " + sy + " " + sz);
        }
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        seen.add(key(sx, sy, sz));
        queue.add(new int[]{sx, sy, sz});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            for (Facing facing : Facing.values()) {
                int nx = at[0] + facing.dx();
                int nz = at[2] + facing.dz();
                int ny = step(v, at[0], at[1], at[2], nx, nz);
                if (ny != NONE && seen.add(key(nx, ny, nz))) {
                    queue.add(new int[]{nx, ny, nz});
                }
            }
            if (maxGap > 0) {
                jumps(v, at, maxGap, seen, queue);
            }
        }
        return seen;
    }

    private static int step(Voxels v, int x, int y, int z, int nx, int nz) {
        if (passable(v, nx, y, nz) && passable(v, nx, y + 1, nz)) {
            for (int drop = 0; drop <= MAX_DROP; drop++) {
                if (!passable(v, nx, y - drop, nz)) {
                    return NONE;
                }
                if (supports(v, nx, y - drop - 1, nz)) {
                    return y - drop;
                }
            }
            return NONE;
        }
        return passable(v, x, y + 2, z) && standable(v, nx, y + 1, nz) ? y + 1 : NONE;
    }

    private static void jumps(Voxels v, int[] at, int maxGap, Set<Long> seen, ArrayDeque<int[]> queue) {
        int x = at[0];
        int y = at[1];
        int z = at[2];
        if (!passable(v, x, y + 2, z)) {
            return;
        }
        for (int dx = -maxGap - 1; dx <= maxGap + 1; dx++) {
            for (int dz = -maxGap - 1; dz <= maxGap + 1; dz++) {
                double gap = Math.hypot(dx, dz) - 1.0;
                if (gap <= 0.0 || gap > maxGap) {
                    continue;
                }
                for (int dy = gap > maxGap - 1 ? 0 : 1; dy >= -JUMP_DROP; dy--) {
                    int ny = y + dy;
                    if (standable(v, x + dx, ny, z + dz) && clearArc(v, x, y, z, dx, dz, ny)
                            && seen.add(key(x + dx, ny, z + dz))) {
                        queue.add(new int[]{x + dx, ny, z + dz});
                    }
                }
            }
        }
    }

    /** Head room along the flight and a free drop onto the landing column. */
    private static boolean clearArc(Voxels v, int x, int y, int z, int dx, int dz, int ny) {
        int steps = (int) Math.ceil(Math.hypot(dx, dz) * 4);
        for (int i = 1; i <= steps; i++) {
            int px = (int) Math.floor(x + 0.5 + (double) dx * i / steps);
            int pz = (int) Math.floor(z + 0.5 + (double) dz * i / steps);
            if (!passable(v, px, y + 1, pz) || !passable(v, px, y + 2, pz)) {
                return false;
            }
        }
        for (int k = ny; k <= y; k++) {
            if (!passable(v, x + dx, k, z + dz)) {
                return false;
            }
        }
        return true;
    }
}
