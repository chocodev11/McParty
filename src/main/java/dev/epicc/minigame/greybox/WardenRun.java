package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Warden Escape stand-in: an endless run. One straight road of about 720 blocks crosses what is left of a deep-dark
 * city that broke up into floating rock over the void, and nobody is meant to reach its end: the giant Warden climbs
 * out of its {@code den} behind the start, speeds up, and tears the road out under whoever it reaches. The racing
 * line ({@code route}) keeps to x 0.5 the whole way, with a point at every change of height and at both lips of every
 * gap. Each district sets its own lamps into the curbs, so the road reads at night:
 * <ol>
 *   <li>the den, a sculk pit under a cage of ribs, and the seal plaza with the sixteen spawns side by side</li>
 *   <li>the lower ward, amber lamps: a street between ruined walls and houses, rubble to hop, cracks, terraces</li>
 *   <li>the broken viaduct, sea lanterns: arched bridge pieces beside an aqueduct, beams, the first gaps of 3</li>
 *   <li>the pillared hall, violet lamps: up through a reinforced deepslate frame between broken columns</li>
 *   <li>the ice stores, sea lanterns: stairs down past heaps of ice, stepping stones</li>
 *   <li>the overgrowth, green lamps: sculk over everything and most of the shriekers</li>
 *   <li>the shattered reach: the road breaks up into fragments, and the last platform ends in the void</li>
 * </ol>
 * Five times the road forks round a slot in the rock: the middle keeps the line, the narrow way beside it holds
 * the echo shards ({@code coin}). Past the plaza, everything a runner can stand on lies within {@link #TEAR} of the
 * line and at most 3 below it, so a full chase leaves nothing behind; the ruined walls and the scenery stand further
 * out and too high to climb. A runner below {@link #FALL_Y} has fallen.
 */
public final class WardenRun {

    public static final String ID = "warden_escape";
    public static final String TEMPLATE = "warden_escape_arena";

    /** Floor block of the plaza; runners stand one above. */
    static final int BASE = 64;
    /** Ten below the floor of the den, the lowest floor of the map. */
    static final int FALL_Y = 50;
    /** Block row of the spawns: one row, so they all start the same way from the den. */
    static final int START_ROW = -4;
    /** First row past the plaza: from here on everything a runner can stand on lies within the tear. */
    static final int GATE_ROW = 7;
    /** The chase tears out the columns from x -TEAR to TEAR around the line at x 0.5. */
    static final int TEAR = 8;

    private static final int SPAWNS = 16;
    private static final double SPAWN_GAP = 1.5;
    private static final int DEN_FLOOR = BASE - 4;
    private static final int DEN_Z = -21;
    private static final int MIN_Z = -40;
    private static final int MAX_Z = 730;
    private static final String LANTERN = "soul_lantern";
    private static final String LOG = "stripped_dark_oak_log[axis=z]";
    private static final String SHRIEKER = "sculk_shrieker[can_summon=false]";
    private static final String CANDLES = "candle[candles=3,lit=true]";
    private static final int[] SIDES = {-1, 1};

    /** Paving, the runner down the middle, curbs and the lamps set into them, and how much sculk grows over rock. */
    private record District(String paving, String spine, String curb, String lamp, double sculk) {
    }

    private static final District WARD = new District("deepslate_tiles", "gray_wool", "polished_deepslate",
            "ochre_froglight", 0.5);
    private static final District VIADUCT = new District("deepslate_bricks", "polished_deepslate", "deepslate_tiles",
            "sea_lantern", 0.5);
    private static final District HALL = new District("deepslate_tiles", "polished_deepslate", "chiseled_deepslate",
            "pearlescent_froglight", 0.45);
    private static final District VAULT = new District("polished_deepslate", "gray_wool", "deepslate_tiles",
            "sea_lantern", 0.35);
    private static final District GROWTH = new District("deepslate_tiles", "sculk", "polished_deepslate",
            "verdant_froglight", 0.85);
    private static final District REACH = new District("cracked_deepslate_tiles", "polished_deepslate",
            "deepslate_tiles", "ochre_froglight", 0.55);

    /** What stands on one lot beside the road; {@code kind} is 0, 1 or 2. */
    private interface Lot {
        void build(int cx, int floor, int cz, int side, int kind);
    }

    private final Voxels v = new Voxels(-60, 30, MIN_Z, 60, 118, MAX_Z);
    private final List<Marker> markers = new ArrayList<>();
    private final List<Marker> route = new ArrayList<>();
    /** Per column, the level its rock underside hangs from. */
    private final Map<Long, Integer> base = new HashMap<>();
    /** Floor of the road per row, gaps included, for what stands beside it. */
    private final int[] levels = new int[MAX_Z - MIN_Z + 1];
    private District district = WARD;
    /** The next row of road and its floor block. */
    private int z = GATE_ROW;
    private int h = BASE;
    /** Half width of the last road rows, curbs not counted; below 0 where there are no curbs. */
    private int half = 2;
    /** The line changed height or crossed a gap: the next row built carries a route point. */
    private boolean pending;

    private WardenRun() {
        Arrays.fill(levels, BASE);
    }

    public static GreyboxMap build() {
        WardenRun run = new WardenRun();
        run.paint();
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, BASE + 1, START_ROW + 0.5, 0.0f, 0.0f,
                -17, FALL_Y - 6, -34, 17, 112, run.z + 4);
        return new GreyboxMap(ID, "Warden Escape", arena, run.v, run.markers);
    }

    private void paint() {
        den();
        plaza();
        gate();
        ward();
        viaduct();
        hall();
        vault();
        growth();
        reach();
        horizon();
        undersides();
        weather();
        markers.add(new Marker("den", 0.5, DEN_FLOOR + 1, DEN_Z + 0.5, 0.0f));
        markers.addAll(route);
        markers.add(Marker.at("fall", 0.5, FALL_Y, 0.5));
    }

    // ---- the start ----

    /** The rock behind the plaza, split open where the Warden sleeps, under a cage of ribs. */
    private void den() {
        for (int x = -11; x <= 11; x++) {
            for (int cz = -31; cz <= -14; cz++) {
                double rock = oval(x, cz - DEN_Z, 9.5 + Texture.noise(x, 0, cz, 4) * 2.0, 9.5);
                double pit = oval(x, cz - DEN_Z, 4.6, 5.4);
                if (rock > 1.0) {
                    continue;
                }
                if (pit <= 1.0) {
                    floor(x, DEN_FLOOR, cz, "sculk", true);
                } else {
                    floor(x, BASE, cz, pit < 1.6 ? "polished_deepslate" : turf(x, cz), true);
                }
            }
        }
        for (int[] c : new int[][]{{-2, -24}, {2, -20}, {-1, -18}, {1, -23}}) {
            v.set(c[0], DEN_FLOOR, c[1], "sculk_catalyst");
        }
        // the broken seal: shards of reinforced deepslate round the rim
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2 * i / 10;
            int x = (int) Math.round(Math.cos(a) * 5.6);
            int cz = DEN_Z + (int) Math.round(Math.sin(a) * 6.4);
            if (cz < -15) {
                v.fill(x, BASE + 1, cz, x, BASE + 1 + i % 2, cz, "reinforced_deepslate");
            }
        }
        // ribs rise from both sides of the pit and bend over it without meeting
        for (int rib = 0; rib < 4; rib++) {
            int cz = -28 + rib * 3;
            int reach = 6 + rib % 2;
            for (int side : SIDES) {
                for (double a = 0.0; a <= 1.35; a += 0.04) {
                    int x = side * (int) Math.round(1.5 + reach * Math.cos(a));
                    int y = BASE + 1 + (int) Math.round(11 * Math.sin(a));
                    v.set(x, y, cz, Blocks.axis("bone_block", a < 0.8 ? 'y' : 'x'));
                }
            }
        }
        for (int side : SIDES) {
            floor(side * 9, BASE, -25, "polished_deepslate", true);
            v.fill(side * 9, BASE + 1, -25, side * 9, BASE + 3, -25, "polished_deepslate");
            brazier(side * 9, BASE + 4, -25);
            v.set(side * 6, BASE + 1, -16, CANDLES);
            v.set(side * 8, BASE + 1, -20, "skeleton_skull[rotation=" + (side < 0 ? 12 : 4) + "]");
        }
    }

    /** The seal plaza: the spawns in one row across a ringed emblem, the road leaving it through the gate. */
    private void plaza() {
        for (int x = -13; x <= 13; x++) {
            for (int cz = -13; cz <= 6; cz++) {
                double r = Math.hypot(x, cz - START_ROW);
                String block = "deepslate_tiles";
                if (Math.abs(x) == 13 || cz == -13 || cz == 6) {
                    block = "polished_deepslate";
                } else if (cz == START_ROW - 1 && Math.floorMod(x, 3) == 0) {
                    block = "sea_lantern";
                } else if (cz == START_ROW) {
                    block = "polished_deepslate";
                } else if (r > 8.4 && r < 9.6 || r > 4.5 && r < 5.4) {
                    block = "chiseled_deepslate";
                } else if (cz > START_ROW && x == 0) {
                    block = "gray_wool";
                } else if (cz > 0 && Math.abs(x) == 3) {
                    block = Math.floorMod(cz, 3) == 0 ? "ochre_froglight" : "polished_deepslate";
                }
                floor(x, BASE, cz, block, true);
            }
        }
        for (int x = -12; x <= 12; x += 3) {
            v.set(x, BASE + 1, START_ROW - 2, CANDLES);
        }
        for (int i = -8; i <= 8; i += 4) {
            post(i, BASE, -13);
            post(-13, BASE, i / 2 - 4);
            post(13, BASE, i / 2 - 4);
        }
        for (int side : SIDES) {
            v.fill(side * 13, BASE + 1, -13, side * 13, BASE + 5, -13, "polished_deepslate");
            v.set(side * 13, BASE + 3, -13, "chiseled_deepslate");
            brazier(side * 13, BASE + 6, -13);
        }
        for (int i = 0; i < SPAWNS; i++) {
            double x = 0.5 + (i - (SPAWNS - 1) / 2.0) * SPAWN_GAP;
            markers.add(new Marker("spawn", x, BASE + 1, START_ROW + 0.5, 0.0f));
        }
        route.add(new Marker("route", 0.5, BASE + 1, -11.5, 0.0f));
    }

    /** The plaza's gate: towers clear of the tear, a curtain wall for the Warden to break, a cracked lintel. */
    private void gate() {
        for (int side : SIDES) {
            for (int x = 9; x <= 11; x++) {
                for (int cz = 6; cz <= 9; cz++) {
                    v.fill(side * x, BASE, cz, side * x, BASE + 15, cz, "deepslate_bricks");
                    base.merge(column(side * x, cz), BASE, Math::min);
                }
            }
            v.fill(side * 9, BASE + 1, 6, side * 11, BASE + 2, 9, "polished_deepslate");
            v.fill(side * 9, BASE + 9, 6, side * 11, BASE + 9, 9, "chiseled_deepslate");
            v.set(side * 9, BASE + 5, 6, LANTERN);
            brazier(side * 10, BASE + 16, 7);
            for (int x = 4; x <= 8; x++) {
                v.fill(side * x, BASE, 7, side * x, BASE + 4 + x % 2, 8, "deepslate_bricks");
                base.merge(column(side * x, 7), BASE, Math::min);
                base.merge(column(side * x, 8), BASE, Math::min);
            }
            v.set(side * 4, BASE + 2, 7, WARD.lamp());
            v.set(side * 5, BASE + 11, 7, Blocks.hanging(LANTERN));
        }
        v.fill(-11, BASE + 12, 7, 11, BASE + 13, 8, "deepslate_tiles");
        v.clear(-1, BASE + 13, 7, 2, BASE + 13, 8);
        v.clear(0, BASE + 12, 7, 1, BASE + 12, 7);
    }

    // ---- the districts, one stretch of the course per line ----

    private void ward() {
        district = WARD;
        int from = z;
        road(9).wall().road(10).gap(1).road(9).terraces(3, 3).road(6).slalom(2, 5).gap(2).road(8);
        shrieker(-2, h + 1, z - 4);
        stairsDown(3).road(4).fork(14, first -> {
            for (int[] piece : new int[][]{{0, 3}, {6, 8}, {11, 13}}) {
                lane(5, first + piece[0], first + piece[1], "polished_deepslate", true);
            }
            coins(5, first, 2, 7, 12);
        });
        road(8).wall().road(8).gap(2).road(10).gateway().road(6);
        coins(0, z, 3);
        stones(1, 1, 1, 2, 1).road(2).up().road(6);
        flank(from, z, false);
        scenery(from + 6, z, 19, this::town);
        tower(-30, BASE + 2, 58, 3, 22);
        tower(32, BASE - 4, 120, 4, 18);
    }

    private void viaduct() {
        district = VIADUCT;
        int from = z;
        span(9).gap(2).span(10).gap(2).beam(10, 0, 1);
        coins(0, z, -5);
        gap(3).span(8).up().span(8).fork(16, first -> {
            lane(-5, first, first + 5, LOG, false);
            lane(-5, first + 9, first + 15, LOG, false);
            coins(-5, first, 2, 11, 14);
            rubble(-2, 2, h + 1, first + 8);
        });
        span(6);
        coins(0, z, 2, 5);
        stones(0, 2, 2, 2).span(6).beam(10, 0, 0);
        coins(0, z, -7, -3);
        gap(2).span(12);
        shrieker(1, h + 1, z - 6);
        aqueduct(from, z);
        scenery(from, z, 24, this::house);
    }

    private void hall() {
        district = HALL;
        int from = z;
        road(12);
        frame(z - 4);
        terraces(4, 3).road(3).slalom(4, 4).gap(2).road(8).wall().road(6).fork(16, first -> {
            for (int[] piece : new int[][]{{0, 1}, {4, 4}, {7, 8}, {11, 11}, {13, 15}}) {
                for (int cz = first + piece[0]; cz <= first + piece[1]; cz++) {
                    v.set(5, h, cz, Blocks.slab("polished_deepslate_slab", false));
                }
            }
            coins(5, first, 4, 8, 11, 14);
            shrieker(0, h + 1, first + 8);
        });
        road(4).terraces(2, 3).road(4).gap(3).road(8);
        shrieker(2, h + 1, z - 5);
        gateway().road(8);
        flank(from, z, true);
        scenery(from, z, 24, this::town);
    }

    private void vault() {
        district = VAULT;
        int from = z;
        stairsDown(4).road(8).slalom(2, 6).gap(3, -1).road(6).beam(9, 0, 1);
        coins(1, z, -5);
        gap(2).road(4).stairsDown(3).road(6);
        shrieker(-2, h + 1, z - 3);
        fork(16, first -> {
            for (int at : new int[]{0, 3, 7, 10, 14, 15}) {
                floatingStone(-5, h, first + at);
            }
            coins(-5, first, 3, 7, 10);
            rubble(-2, 2, h + 1, first + 7);
        });
        road(5).gap(2).road(6);
        coins(0, z, 4, 7);
        stones(0, 1, 2, 2, 2, 1).road(6).wall().road(5);
        flank(from, z, false);
        scenery(from, z, 20, (cx, floor, at, side, kind) -> {
            if (kind == 0) {
                house(cx, floor, at, side, 1);
            } else {
                ice(cx, floor, at, side);
            }
        });
    }

    private void growth() {
        district = GROWTH;
        int from = z;
        terraces(2, 3).road(4).gap(3).road(18);
        for (int[] s : new int[][]{{-2, 16}, {1, 12}, {-1, 8}, {2, 4}}) {
            shrieker(s[0], h + 1, z - s[1]);
        }
        stairsDown(2).road(4).gap(3).road(4).fork(16, first -> {
            lane(5, first, first + 6, LOG, false);
            lane(5, first + 10, first + 15, LOG, false);
            coins(5, first, 3, 13);
            shrieker(0, h + 1, first + 5);
            shrieker(0, h + 1, first + 11);
        });
        road(5).wall().road(2).gap(2).road(8).gap(3).road(6).up().road(8).gap(2).road(6);
        flank(from, z, false);
        scenery(from, z, 20, this::mound);
    }

    /** The road breaks up; the last platform narrows to nothing over the void. */
    private void reach() {
        district = REACH;
        int from = z;
        road(5).gap(3).road(4, 1).gap(2, -1).beam(6, 0, 0);
        coins(0, z, -3);
        gap(3).road(5);
        shrieker(2, h + 1, z - 3);
        coins(0, z, 2, 6);
        stones(0, 2, 3, 2).road(5, 1).up().road(4, 1).gap(3).road(3, 1).gap(2).road(6).slalom(2, 5).gap(2);
        road(10, 3).road(3, 2).road(3, 1);
        int end = z - 1;
        if (route.getLast().z() != end + 0.5) {
            route.add(new Marker("route", 0.5, h + 1, end + 0.5, 0.0f));
        }
        post(-2, h, end);
        post(2, h, end - 3);
        scenery(from, z, 20, this::fragment);
    }

    // ---- building the road ----

    private WardenRun road(int rows) {
        return road(rows, 2);
    }

    private WardenRun road(int rows, int width) {
        return road(rows, width, true, true);
    }

    /**
     * Rows of road at the current level, {@code 2 * width + 1} wide between two curbs.
     *
     * @param shoulders rock beside the curbs, a step and two steps down
     * @param rock      on rock that hangs below it, or on a deck of its own
     */
    private WardenRun road(int rows, int width, boolean shoulders, boolean rock) {
        for (int i = 0; i < rows; i++, z++) {
            boolean lip = pending;
            step();
            for (int x = -width - 1; x <= width + 1; x++) {
                boolean curb = Math.abs(x) > width;
                boolean lamp = curb && (lip || Math.floorMod(z + (x < 0 ? 0 : 3), 6) == 0);
                floor(x, h, z, lamp ? district.lamp() : curb ? district.curb() : x == 0 ? district.spine()
                        : district.paving(), rock);
            }
            for (int side : shoulders ? SIDES : new int[0]) {
                int reach = width + 1 + (int) (Texture.noise(side * 13, h, z, 5) * 5.0);
                for (int x = width + 2; x <= Math.min(reach, TEAR - 1); x++) {
                    floor(side * x, x - width > 3 ? h - 2 : h - 1, z, turf(side * x, z), true);
                }
            }
            half = width;
        }
        return this;
    }

    /** Starts a row: records its level and puts the pending route point on it. */
    private void step() {
        levels[z - MIN_Z] = h;
        if (pending) {
            route.add(new Marker("route", 0.5, h + 1, z + 0.5, 0.0f));
            pending = false;
        }
    }

    /** The line leaves the level after the last row: a route point and lamps there, a point on the next row. */
    private void change() {
        if (pending) {
            return;
        }
        if (route.getLast().z() != z - 0.5) {
            route.add(new Marker("route", 0.5, h + 1, z - 0.5, 0.0f));
        }
        for (int side : half < 0 ? new int[0] : SIDES) {
            if (v.get(side * (half + 1), h, z - 1).equals("minecraft:" + district.curb())) {
                v.set(side * (half + 1), h, z - 1, district.lamp());
            }
        }
        pending = true;
    }

    private WardenRun gap(int rows) {
        return gap(rows, 0);
    }

    /** Void across the road; the far side is {@code rise} higher. */
    private WardenRun gap(int rows, int rise) {
        change();
        Arrays.fill(levels, z - MIN_Z, z + rows - MIN_Z, h);
        z += rows;
        h += rise;
        return this;
    }

    /** A step up, the height of a jump. */
    private WardenRun up() {
        change();
        h++;
        return this;
    }

    /** Steps up, one block each, {@code rows} rows apart. */
    private WardenRun terraces(int steps, int rows) {
        for (int i = 0; i < steps; i++) {
            up().road(rows);
        }
        return this;
    }

    /** A flight down, a block a row, with stairs for curbs. */
    private WardenRun stairsDown(int steps) {
        change();
        for (int i = 0; i < steps; i++, z++) {
            levels[z - MIN_Z] = h - i;
            for (int x = -3; x <= 3; x++) {
                String id = Math.abs(x) == 3 ? "polished_deepslate_stairs" : "deepslate_tile_stairs";
                floor(x, h - i, z, Blocks.stairs(id, Facing.NORTH, false), true);
            }
        }
        h -= steps;
        half = 2;
        return this;
    }

    /** A beam over the void, carried by nothing, lamps at both ends and lanterns hanging under it. */
    private WardenRun beam(int rows, int x0, int x1) {
        half = -1;
        for (int i = 0; i < rows; i++, z++) {
            step();
            boolean end = i == 0 || i == rows - 1;
            for (int x = x0; x <= x1; x++) {
                v.set(x, h, z, end ? district.lamp() : x0 == x1 ? LOG : "polished_deepslate");
            }
            if (!end && i % 3 == 1) {
                v.set(x0, h - 1, z, Blocks.hanging(LANTERN));
            }
        }
        return this;
    }

    /** Stones across the line, {@code 2 * width + 1} wide, with {@code gaps[i]} rows of void before stone i. */
    private WardenRun stones(int width, int... gaps) {
        for (int i = 0; i < gaps.length; i++) {
            gap(gaps[i]);
            if (i + 1 < gaps.length) {
                step();
                half = -1;
                for (int x = -width; x <= width; x++) {
                    if (width == 0) {
                        floatingStone(x, h, z);
                    } else {
                        floor(x, h, z, x == 0 ? "chiseled_deepslate" : "polished_deepslate", true);
                        if (x != 0) {
                            v.set(x, h + 1, z, CANDLES);
                        }
                    }
                }
                z++;
            }
        }
        return this;
    }

    /** A row with rubble across the rock, one block higher than the road everywhere: hop it. */
    private WardenRun wall() {
        road(1);
        int row = z - 1;
        for (int x = 1 - TEAR; x < TEAR; x++) {
            int top = top(x, row);
            if (top != Integer.MIN_VALUE) {
                for (int y = top + 1; y <= h + 1; y++) {
                    v.set(x, y, row, Math.abs(x) == 3 ? district.lamp() : rubble(x, y, row));
                }
            }
        }
        return this;
    }

    /** Road with 2 by 2 pillars standing on the line, every {@code every} rows, a little to each side by turns. */
    private WardenRun slalom(int count, int every) {
        int first = z + (every - 1) / 2;
        road(count * every);
        for (int i = 0; i < count; i++) {
            pillar(i % 2 == 0 ? -1 : 0, h, first + i * every);
        }
        return this;
    }

    /** A ruined wall across the rock, two rows thick, with a doorway three wide over the line. */
    private WardenRun gateway() {
        road(2);
        for (int row = z - 2; row < z; row++) {
            for (int x = 1 - TEAR; x < TEAR; x++) {
                int top = top(x, row);
                if (Math.abs(x) > 1 && top != Integer.MIN_VALUE) {
                    int crest = Math.abs(x) == 2 ? h + 6 : h + 3 + (int) (Texture.noise(x, h, row, 3) * 6);
                    v.fill(x, top + 1, row, x, crest, row,
                            Math.abs(x) == 2 ? "polished_deepslate" : "deepslate_bricks");
                }
            }
            for (int side : SIDES) {
                v.set(side * 2, h + 3, row, district.lamp());
            }
        }
        v.fill(-2, h + 5, z - 2, 2, h + 6, z - 1, "deepslate_tiles");
        v.set(0, h + 5, z - 2, "chiseled_deepslate");
        return this;
    }

    /**
     * The road forks round a slot in the rock: a landing as wide as the tear, {@code rows} of 3-wide road on the
     * line, and another landing. {@code risky} builds the narrow way beside the road from its first row.
     */
    private WardenRun fork(int rows, IntConsumer risky) {
        road(3, 6, false, true);
        int first = z;
        road(rows, 1, false, true);
        risky.accept(first);
        return road(3, 6, false, true);
    }

    /** A strip of footing beside the road, on rock or on nothing, with a lamp at both ends. */
    private void lane(int x, int z0, int z1, String block, boolean rock) {
        for (int cz = z0; cz <= z1; cz++) {
            floor(x, h, cz, cz == z0 || cz == z1 ? district.lamp() : block, rock);
            if (!rock && cz > z0 && cz < z1 && (cz - z0) % 3 == 1) {
                v.set(x, h - 1, cz, Blocks.hanging(LANTERN));
            }
        }
    }

    /** A piece of the viaduct: a 3-wide deck on an arch, with a pier down from each end. */
    private WardenRun span(int rows) {
        int from = z;
        road(rows, 1, false, false);
        for (int i = 0; i < rows; i++) {
            int row = from + i;
            boolean pier = i == 0 || i == rows - 1;
            double t = Math.abs(2.0 * (i + 0.5) / rows - 1.0);
            int depth = pier ? h - FALL_Y - 3 : 1 + (int) Math.round(5 * t * t * t);
            for (int x = -2; x <= 2; x++) {
                int reach = pier && Math.abs(x) == 2 ? 3 : depth;
                v.fill(x, h - reach, row, x, h - 1, row, "deepslate_bricks");
            }
            if (pier) {
                v.fill(-1, h - depth, row, 1, h - depth, row, "polished_deepslate");
            } else if (i == rows / 2) {
                v.set(0, h - depth - 1, row, Blocks.hanging(LANTERN));
            }
            if (!pier && i % 4 == 2) {
                post(i % 8 == 2 ? -2 : 2, h, row);
            }
        }
        return this;
    }

    // ---- small parts ----

    private void floor(int x, int y, int cz, String block, boolean rock) {
        v.set(x, y, cz, block);
        if (rock) {
            base.merge(column(x, cz), y, Math::min);
        }
    }

    /** Highest block of the column near the road level, or {@code MIN_VALUE} where it is void. */
    private int top(int x, int cz) {
        for (int y = h; y >= h - 2; y--) {
            if (!v.isAir(x, y, cz)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private String turf(int x, int cz) {
        return Texture.noise(x, 0, cz, 6) < district.sculk() ? "sculk" : "deepslate";
    }

    private void pillar(int x, int floor, int cz) {
        int height = 6 + Math.floorMod(hash(x, cz), 4);
        v.fill(x, floor + 1, cz, x + 1, floor + height, cz + 1, "polished_deepslate");
        v.fill(x, floor + 1, cz, x + 1, floor + 1, cz + 1, "chiseled_deepslate");
        v.fill(x, floor + height, cz, x + 1, floor + height, cz + 1, "chiseled_deepslate");
        v.set(x, floor + 4, cz - 1, "sculk_vein[south=true]");
        v.set(x + 1, floor + height + 1, cz, LANTERN);
    }

    /** One block of the risky lines, hanging in the void and lit from underneath. */
    private void floatingStone(int x, int y, int cz) {
        v.set(x, y, cz, "chiseled_deepslate");
        v.set(x, y - 1, cz, Blocks.hanging(LANTERN));
    }

    private void shrieker(int x, int y, int cz) {
        stain(x, y - 1, cz);
        v.set(x, y, cz, SHRIEKER);
        markers.add(Marker.at("shrieker", x + 0.5, y, cz + 0.5));
    }

    /** Sculk creeping over the floor round a spot, with veins at its rim. */
    private void stain(int cx, int y, int cz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int d = Math.abs(dx) + Math.abs(dz);
                String at = v.get(cx + dx, y, cz + dz);
                if (d > 2 || at.equals(Voxels.AIR) || at.contains("light") || at.contains("lantern")
                        || at.contains("stairs")) {
                    continue;
                }
                if (d <= 1 || Texture.noise(cx + dx, y, cz + dz, 2) < 0.5) {
                    v.set(cx + dx, y, cz + dz, "sculk");
                } else if (v.isAir(cx + dx, y + 1, cz + dz)) {
                    v.set(cx + dx, y + 1, cz + dz, "sculk_vein[down=true]");
                }
            }
        }
    }

    /** Echo shards over column {@code x}, {@code at} rows past {@code first}. */
    private void coins(int x, int first, int... at) {
        for (int row : at) {
            markers.add(Marker.at("coin", x + 0.5, h + 1, first + row + 0.5));
        }
    }

    /** A wall post with a soul lantern on it. */
    private void post(int x, int floor, int cz) {
        v.set(x, floor + 1, cz, "polished_deepslate_wall");
        v.set(x, floor + 2, cz, LANTERN);
    }

    /** A row of rubble across the road at one height. */
    private void rubble(int x0, int x1, int y, int cz) {
        for (int x = x0; x <= x1; x++) {
            v.set(x, y, cz, rubble(x, y, cz));
        }
    }

    private static String rubble(int x, int y, int cz) {
        return Texture.mix(x, y, cz, 1, "cobbled_deepslate", "deepslate_bricks", "cracked_deepslate_bricks",
                "polished_deepslate", "chiseled_deepslate");
    }

    /** Soul fire in a bowl; only ever placed where nobody can walk into it. */
    private void brazier(int x, int y, int cz) {
        v.set(x, y, cz, "soul_soil");
        v.set(x, y + 1, cz, "soul_fire");
    }

    // ---- beside the road ----

    /**
     * Ruined walls, or broken columns, on both sides just past the tear, each on a footing of its own. Every piece
     * stands at least four above the highest road near it, so nobody climbs out of the chase.
     */
    private void flank(int from, int to, boolean columns) {
        for (int side : SIDES) {
            int at = from + Math.floorMod(hash(from, side), 4);
            while (at < to) {
                int length = columns ? 2 : 2 + Math.floorMod(hash(at, side), 5);
                for (int row = at; row < Math.min(at + length, to); row++) {
                    int ground = levels[row - MIN_Z];
                    if (!v.isAir(side * 9, ground + 1, row)) {
                        continue;
                    }
                    int high = ground;
                    for (int r = row - 4; r <= row + 4; r++) {
                        high = Math.max(high, levels[r - MIN_Z]);
                    }
                    for (int x = 9; x <= 10; x++) {
                        double crown = Texture.noise(side * x, 0, row, 2);
                        int top = high + 4 + (int) (columns ? crown * crown * 15 : crown * 5);
                        v.fill(side * x, ground - 2, row, side * x, top, row,
                                columns ? "polished_deepslate" : "deepslate_bricks");
                        v.set(side * x, columns ? ground + 1 : top, row, columns ? "chiseled_deepslate"
                                : turf(side * x, row));
                        base.merge(column(side * x, row), ground - 2, Math::min);
                    }
                    if (row == at + 1) {
                        v.set(side * 9, high + 3, row, LANTERN);
                    }
                }
                at += length + (columns ? 8 : 3) + Math.floorMod(hash(at, 3 * side), columns ? 6 : 7);
            }
        }
    }

    /** Lots beside the road from {@code near} blocks out, on alternate sides. */
    private void scenery(int from, int to, int near, Lot lot) {
        int side = 1;
        for (int at = from + 6; at < to - 4; at += 13 + Math.floorMod(hash(at, 7), 8)) {
            side = -side;
            int cx = side * (near + Math.floorMod(hash(at, 3), 6));
            lot.build(cx, levels[at - MIN_Z] + Math.floorMod(hash(at, 5), 8) - 5, at, side,
                    Math.floorMod(hash(at, 11), 3));
        }
    }

    /** A rock floating on its own with its top at {@code top}; the underside comes with all the others. */
    private void isle(int cx, int top, int cz, int rx, int rz) {
        for (int dx = -rx - 1; dx <= rx + 1; dx++) {
            for (int dz = -rz - 1; dz <= rz + 1; dz++) {
                double edge = 1.0 + (Texture.noise(cx + dx, top, cz + dz, 3) - 0.5) * 0.5;
                if (oval(dx, dz, rx + 0.5, rz + 0.5) <= edge) {
                    floor(cx + dx, top, cz + dz, turf(cx + dx, cz + dz), true);
                }
            }
        }
    }

    private void town(int cx, int floor, int cz, int side, int kind) {
        if (kind == 0) {
            tower(cx, floor, cz, 3, 12 + Math.floorMod(hash(cz, 13), 9));
        } else {
            house(cx, floor, cz, side, kind);
        }
    }

    /** The shell of a house, wider by {@code kind}: walls broken to different heights, lit windows, a doorway. */
    private void house(int cx, int floor, int cz, int side, int kind) {
        int rx = 3 + kind;
        int rz = 4 - kind % 2;
        isle(cx, floor, cz, rx + 2, rz + 2);
        for (int x = cx - rx; x <= cx + rx; x++) {
            for (int hz = cz - rz; hz <= cz + rz; hz++) {
                boolean wallX = Math.abs(x - cx) == rx;
                boolean wallZ = Math.abs(hz - cz) == rz;
                if (!wallX && !wallZ) {
                    v.set(x, floor, hz, "deepslate_tiles");
                    continue;
                }
                boolean corner = wallX && wallZ;
                int top = corner ? floor + 5 + rx : floor + 2 + (int) (Texture.noise(x, floor, hz, 3) * (3 + rx));
                v.fill(x, floor + 1, hz, x, top, hz, corner ? "polished_deepslate" : "deepslate_bricks");
                int along = wallX ? hz - cz : x - cx;
                if (!corner && Math.abs(along) % 3 == 1 && top >= floor + 4) {
                    v.clear(x, floor + 2, hz, x, floor + 3, hz);
                }
            }
        }
        v.clear(cx - side * rx, floor + 1, cz - 1, cx - side * rx, floor + 3, cz + 1);
        v.set(cx, floor + 1, cz, LANTERN);
        v.set(cx + 2, floor + 1, cz - 2, CANDLES);
        v.set(cx - 2, floor + 1, cz + 2, "skeleton_skull[rotation=" + (side < 0 ? 4 : 12) + "]");
    }

    /** A round tower, its crown broken unevenly, lanterns in its slits and soul fire on top. */
    private void tower(int cx, int floor, int cz, int r, int height) {
        isle(cx, floor, cz, r + 2, r + 2);
        int limit = r * r + r;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int d = dx * dx + dz * dz;
                if (d > limit) {
                    continue;
                }
                boolean shell = d > (r - 1) * (r - 1) + (r - 1);
                int top = floor + height - (shell ? (int) (Texture.noise(cx + dx, floor, cz + dz, 2) * 4) : 1);
                for (int y = floor + 1; y <= top; y++) {
                    if (shell || y == top) {
                        v.set(cx + dx, y, cz + dz, (y - floor) % 6 == 0 ? "polished_deepslate" : "deepslate_bricks");
                    }
                }
            }
        }
        for (int y = floor + 4; y < floor + height - 4; y += 5) {
            for (Facing f : Facing.values()) {
                v.set(cx + f.dx() * r, y, cz + f.dz() * r, LANTERN);
            }
        }
        brazier(cx, floor + height, cz);
    }

    /** Ice from the old stores, heaped up block on block, highest in the middle. */
    private void ice(int cx, int floor, int cz, int side) {
        isle(cx, floor, cz, 5, 4);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int top = floor + 6 - Math.abs(dx) - Math.abs(dz) + Math.floorMod(hash(cx + dx, cz + dz), 3);
                if (top > floor) {
                    v.fill(cx + dx, floor + 1, cz + dz, cx + dx, top, cz + dz,
                            Math.floorMod(hash(cz + dz, cx + dx), 3) == 0 ? "blue_ice" : "packed_ice");
                }
            }
        }
        post(cx - side * 3, floor, cz + 3);
    }

    /** A dome of sculk round a catalyst, and for most a spire of veined rock behind it. */
    private void mound(int cx, int floor, int cz, int side, int kind) {
        isle(cx, floor, cz, 5, 5);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int rise = 3 - (int) Math.round(Math.hypot(dx, dz) * 0.9);
                for (int y = floor + 1; y <= floor + rise; y++) {
                    v.set(cx + dx, y, cz + dz, "sculk");
                }
            }
        }
        v.set(cx, floor + 4, cz, "sculk_catalyst");
        v.set(cx, floor + 5, cz, "sculk_sensor");
        if (kind > 0) {
            int sx = cx + side * 3;
            int height = 10 + kind * 5;
            v.fill(sx, floor + 1, cz + 3, sx + 1, floor + height, cz + 4, "deepslate");
            v.set(sx, floor + height + 1, cz + 3, "sculk_catalyst");
            for (int y = floor + 3; y < floor + height; y += 2) {
                v.set(sx - 1, y, cz + 3 + y % 2, "sculk_vein[east=true]");
            }
        }
    }

    /** A broken-off piece of the city: a small rock, a stub of wall, a lamp post. */
    private void fragment(int cx, int floor, int cz, int side, int kind) {
        isle(cx, floor, cz, 2 + kind, 2 + kind);
        if (kind > 0) {
            v.fill(cx, floor + 1, cz, cx, floor + 2 + kind * 2, cz + 1, "deepslate_bricks");
        }
        post(cx + side, floor, cz - 1);
    }

    /** The aqueduct west of the viaduct: piers from far below, a channel on arches, whole bays fallen. */
    private void aqueduct(int from, int to) {
        int top = BASE + 7;
        for (int at = from; at < to; at++) {
            int k = Math.floorMod(at - from, 10);
            if (Math.floorMod(hash((at - from) / 10, 41), 3) == 0 && k != 0) {
                continue;
            }
            int depth = k == 0 ? top - FALL_Y - 4 : 2 + (int) Math.round(4 * Math.pow(Math.abs(k - 5) / 5.0, 2));
            v.fill(-14, top - depth, at, -12, top, at, "deepslate_bricks");
            v.set(-12, top + 1, at, "deepslate_tile_slab[type=bottom]");
            v.set(-14, top + 1, at, "deepslate_tile_slab[type=bottom]");
            if (k == 0) {
                v.fill(-14, top + 1, at, -12, top + 2, at, "polished_deepslate");
                v.set(-13, top + 3, at, LANTERN);
            } else if (k == 5) {
                v.set(-13, top - depth - 1, at, Blocks.hanging(LANTERN));
            }
        }
    }

    /** A frame of reinforced deepslate over the road, its posts clear of the tear. */
    private void frame(int cz) {
        int floor = levels[cz - MIN_Z];
        for (int side : SIDES) {
            for (int x = 9; x <= 11; x++) {
                v.fill(side * x, floor, cz, side * x, floor + 16, cz + 1, "reinforced_deepslate");
                base.merge(column(side * x, cz), floor, Math::min);
                base.merge(column(side * x, cz + 1), floor, Math::min);
            }
            v.set(side * 8, floor + 13, cz, Blocks.hanging(LANTERN));
            v.set(side * 9, floor + 17, cz, "sculk_catalyst");
        }
        v.fill(-11, floor + 14, cz, 11, floor + 16, cz + 1, "reinforced_deepslate");
        v.fill(-3, floor + 17, cz, 3, floor + 17, cz + 1, "reinforced_deepslate");
        v.set(0, floor + 18, cz, "sculk_catalyst");
    }

    /** Big ruins far out over the void on both sides, for depth. */
    private void horizon() {
        int side = 1;
        for (int at = -20; at < z; at += 38 + Math.floorMod(hash(at, 17), 14)) {
            side = -side;
            int cx = side * (36 + Math.floorMod(hash(at, 19), 14));
            int top = BASE - 12 + Math.floorMod(hash(at, 23), 30);
            int r = 7 + Math.floorMod(hash(at, 29), 4);
            isle(cx, top, at, r, r + 1);
            if (Math.floorMod(hash(at, 31), 2) == 0) {
                tower(cx, top, at, 4, 16 + Math.floorMod(hash(at, 37), 12));
            } else {
                house(cx, top, at, side, 2);
            }
        }
    }

    // ---- finishing ----

    /**
     * Rock under every column with a floor: the further from the edge of its rock, the deeper it hangs, ending in
     * dripstone or glowing lichen.
     */
    private void undersides() {
        base.forEach((key, y) -> {
            int x = (int) (key >> 32);
            int cz = key.intValue();
            int in = inset(x, cz);
            int swell = in >= 2 ? (int) (Texture.noise(x, 0, cz, 5) * 6) : 0;
            int depth = Math.min(2 + (int) Math.round(in * 1.6), 22) + swell;
            int k = 1;
            for (; k <= depth && y - k > FALL_Y; k++) {
                if (v.isAir(x, y - k, cz)) {
                    double f = (double) k / depth + (Texture.noise(x, y - k, cz, 4) - 0.5) * 0.3;
                    v.set(x, y - k, cz, k == 1 ? "deepslate_bricks" : f > 0.8 ? "cracked_deepslate_tiles"
                            : f > 0.55 ? "smooth_basalt" : in == 1 && k <= 2 ? "cobbled_deepslate" : "deepslate");
                }
            }
            int tip = y - k;
            if (in >= 3 && tip > FALL_Y + 2 && v.isAir(x, tip, cz) && !v.isAir(x, tip + 1, cz)) {
                double pick = Texture.noise(x, 7, cz, 2);
                if (pick > 0.72) {
                    v.set(x, tip, cz, "pointed_dripstone[vertical_direction=down,thickness=frustum]");
                    v.set(x, tip - 1, cz, "pointed_dripstone[vertical_direction=down,thickness=tip]");
                } else if (pick < 0.2) {
                    v.set(x, tip, cz, "glow_lichen[up=true]");
                }
            }
        });
    }

    /** Steps, diagonals included, from a column to the nearest column off its rock, at most 13. */
    private int inset(int x, int cz) {
        for (int r = 1; r < 13; r++) {
            for (int d = -r; d <= r; d++) {
                if (!base.containsKey(column(x + d, cz - r)) || !base.containsKey(column(x + d, cz + r))
                        || !base.containsKey(column(x - r, cz + d)) || !base.containsKey(column(x + r, cz + d))) {
                    return r;
                }
            }
        }
        return 13;
    }

    /** Cracks through the masonry and rubble, ribs down the bare rock; the paving stays almost one tone. */
    private void weather() {
        v.retexture("deepslate_bricks", (x, y, cz) -> Texture.mix(x, y, cz, 3, "deepslate_bricks",
                "deepslate_bricks", "deepslate_bricks", "cracked_deepslate_bricks"));
        v.retexture("deepslate_tiles", (x, y, cz) -> Texture.mix(x, y, cz, 2, "deepslate_tiles", "deepslate_tiles",
                "deepslate_tiles", "deepslate_tiles", "cracked_deepslate_tiles"));
        v.retexture("deepslate", (x, y, cz) -> Texture.mix(x, Math.floorDiv(y, 4), cz, 3, "deepslate", "deepslate",
                "cobbled_deepslate", "smooth_basalt", "tuff"));
    }

    private static double oval(int dx, int dz, double rx, double rz) {
        return dx * dx / (rx * rx) + dz * dz / (rz * rz);
    }

    private static int hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return h ^ h >>> 16;
    }

    private static long column(int x, int cz) {
        return (long) x << 32 | cz & 0xFFFFFFFFL;
    }
}
