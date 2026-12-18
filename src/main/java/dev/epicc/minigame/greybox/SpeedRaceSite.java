package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Speed Race on a building site, climbing where the canyon falls. Racers leave a hoarded yard through a mesh gate,
 * sprint a covered walkway and the ground hall of an unfinished concrete tower (a stack of precast beams splits the
 * hall in two lanes, one clear and one with hurdles and coins), then ride three lift cores up its frame to the steel
 * girder level at +30. From there the way runs round the outside on 3-wide plank scaffolds (with two jump gaps and
 * bare steel beams at the corners), a trampoline throws racers across a gap into the cage of a tower crane's jib,
 * the jib and the counter-jib lead to a switchback stair tower, and a last trampoline drops them onto the roof of a
 * low annex where the finish line waits just inside its west parapet.
 * <ul>
 * <li>Ground (64): yard, 9-wide walkway and hall into the first lift core, which lifts onto the north band (74).</li>
 * <li>Frame: the second core lifts onto the east band (84), the third onto the steel walkway of the south face
 * (94); the tower's own frame carries the bands, the girders and the core wall in the middle. The south-west bays
 * hold a cast floor and a formwork deck, the outer columns stand level with a ring beam and rebar on top.</li>
 * <li>Scaffold (94): along the west and north faces, 3 wide with 2-high guard rails; the corner and the last stretch
 * to the trampoline are bare steel.</li>
 * <li>Crane (96): jib cage, slewing deck and counter-jib, then stairs down through two landings (88, 80) to a
 * 3-wide chute and the second trampoline; the roof (72) is the finish.</li>
 * <li>Around the course: an excavation with a ramp, a haul road, silos, containers and stockpiles on the lot, and
 * eight blocks of the neighbourhood in the distance, all lower than the crane.</li>
 * </ul>
 * The game reads the markers: {@code gate} is one per mesh block; {@code trampoline} sits on the middle of a cap 3
 * wide and 5 long (yaw = throw direction); {@code fan} and {@code fan_top} are the bottom and top of a 3x3 updraft
 * column (the top is one above the deck it empties onto); {@code checkpoint} and {@code finish} are respawn poses;
 * {@code plane} holds two opposite corners of each of their planes, finish last, each only as tall as the floor it
 * guards so a plane never catches a racer on another storey; {@code kill} is the fall height after 0 to 12
 * checkpoints; {@code coin} sits on the track.
 * <p>
 * The lifts suit a bot, which has no fan logic: it walks to the next checkpoint and, where the way is not
 * walkable, presses straight at it. Every lift has a checkpoint in its shaft (reached on foot through the door, so
 * a racer put back there is simply lifted again) and the next one right beyond its exit wall. The nearest cell on
 * foot to that checkpoint is a shaft cell, so a bot presses at it inside the updraft until the lift carries it
 * over the wall.
 * <p>
 * Look: a dark charcoal frame carries one bright accent along the whole route. Floors the racers run on are pale
 * concrete, the lift cores are safety orange, guard rails and the netting on the facades are orange mesh, and the
 * corners and free deck edges carry yellow and black hazard stripes. The core wall and the hall bays are clad in
 * formwork timber, the ground is beaten earth with gravel where it is trodden, and the neighbouring blocks come in
 * three tones.
 */
public final class SpeedRaceSite {

    public static final String ID = "speed_race@site";
    public static final String TEMPLATE = "speed_race_site";

    /** Standing levels (feet) of the storeys, the crane, the stair landings and the finish roof. */
    static final int GROUND = 64;
    static final int FLOOR_1 = 74;
    static final int FLOOR_2 = 84;
    static final int FLOOR_3 = 94;
    static final int CRANE = 95;
    static final int LANDING_1 = 88;
    static final int LANDING_2 = 80;
    static final int ROOF = 72;
    static final int GATE_Z = 40;
    /** Cell of the finish pose; its plane lies on the east edge of the cell, one block off the west parapet's lee. */
    static final int FINISH_X = 34;
    /** Top of the arena box; the crane mast and its ties rise above it as scenery. */
    private static final int TOP = 112;
    /** Eastmost column of the annex roof; a throw from the chute lands between x 36 and 55. */
    private static final int ANNEX_EAST = 56;
    /**
     * First column of the jib deck. Two columns before it lie one lower, level with the mat: a throw that leaves it
     * late has not climbed to the deck yet and lands on that apron instead of its front face.
     */
    private static final int JIB_X = 33;
    /** North and south walls of the annex; its roof is 19 wide so that a throw drifting sideways still lands. */
    private static final int ANNEX_NORTH = -18;
    private static final int ANNEX_SOUTH = 2;
    private static final int APRON_X = 31;
    /** Top block of the outer columns and the ring beam; the walkways beside them are at most 94. */
    private static final int RING_TOP = 97;
    private static final int HALL_TOP = 77;
    /** Height range of the netting on the facades, hung from the ring beam. */
    private static final int NET_LOW = 86;
    private static final int NET_HIGH = 95;

    /** Placeholders that {@link #texture} replaces once everything is built. */
    private static final String EARTH = "bedrock";
    private static final String FRAME = "obsidian";
    private static final String FLOOR = "coal_block";
    private static final String BOARD = "spruce_planks";
    /** Pale cast floors the racers run on, and the safety-orange cladding of the lift cores and the crane's chord. */
    private static final String LIGHT = "smooth_quartz";
    private static final String CLAD = "bricks";
    /** Walls of the buildings around the site in three tones (pale, warm, cool), and their dark roofs. */
    private static final String WALL = "dead_tube_coral_block";
    private static final String WALL_COOL = "dead_horn_coral_block";
    private static final String WALL_WARM = "dead_bubble_coral_block";
    private static final String CAP = "dead_brain_coral_block";

    private static final String STEEL = "iron_block";
    private static final String BARS = "iron_bars";
    private static final String MESH = "orange_stained_glass_pane";
    private static final String POST = "stripped_spruce_log";
    private static final String COPPER = "cut_copper";
    private static final String COPPER_STAIRS = "cut_copper_stairs";
    private static final String GRATE = "copper_grate";
    private static final String YELLOW = "yellow_concrete";
    private static final String BLACK = "black_concrete";
    private static final String TRIM = "gray_concrete";
    private static final String GLAZING = "polished_deepslate";
    private static final String LAMP = "sea_lantern";

    /** Sides of a building that get window strips. */
    private static final int N = 1;
    private static final int S = 2;
    private static final int W = 4;
    private static final int E = 8;

    /** Column grid of the tower: lines at -20, -10, 0, 10 and 20 in both directions. */
    private static final int[] LINES = {-20, -10, 0, 10, 20};

    /**
     * Centreline of the main route as {x, feet, z} block cells, from the grid to just past the finish. The rises
     * at the lift cores are the three vertical joins.
     */
    static final int[][] ROUTE = {
            {-15, GROUND, 47}, {-15, GROUND, -9}, {-15, FLOOR_1, -12}, {-15, FLOOR_1, -16}, {15, FLOOR_1, -16},
            {15, FLOOR_2, -13}, {15, FLOOR_2, 17}, {12, FLOOR_3, 17}, {-26, FLOOR_3, 17}, {-26, FLOOR_3, -26},
            {21, FLOOR_3, -26}, {36, CRANE, -26}, {81, CRANE, -26}, {81, CRANE, -22}, {81, LANDING_1, -13},
            {81, LANDING_1, -9}, {76, LANDING_1, -9}, {69, LANDING_2 + 1, -9}, {62, LANDING_2, -9}, {38, ROOF, -9},
            {33, ROOF, -9}};

    /**
     * Twelve checkpoints, then the finish: respawn cell and feet level, travel direction, and the first and last
     * lateral cell of the plane, which lies on the edge of the respawn cell behind it. A plane reaches from just
     * under its floor to well over a racer's head. Each lift has one on the entry edge of its updraft (the bot's
     * target at the foot, and nobody is lifted without having crossed it) and one where it empties, two cells
     * beyond the exit wall, so the fall height changes as soon as the racer stands on the new storey and a bot's
     * target is right above the shaft it is in.
     */
    private static final Plane[] PLANES = {
            new Plane(-15, GROUND, -8, Facing.NORTH, -16, -14),
            new Plane(-15, FLOOR_1, -13, Facing.NORTH, -21, 12),
            new Plane(14, FLOOR_1, -16, Facing.EAST, -17, -15),
            new Plane(15, FLOOR_2, -13, Facing.SOUTH, 11, 19),
            new Plane(15, FLOOR_2, 16, Facing.SOUTH, 14, 16),
            new Plane(12, FLOOR_3, 17, Facing.WEST, 16, 18),
            new Plane(-26, FLOOR_3, -1, Facing.NORTH, -27, -25),
            new Plane(-6, FLOOR_3, -26, Facing.EAST, -27, -25),
            new Plane(16, FLOOR_3, -26, Facing.EAST, -27, -25),
            new Plane(46, CRANE, -26, Facing.EAST, -27, -25),
            new Plane(81, CRANE, -21, Facing.SOUTH, 79, 83),
            new Plane(66, LANDING_2, -9, Facing.WEST, -16, -3),
            new Plane(FINISH_X, ROOF, -9, Facing.WEST, ANNEX_NORTH + 1, ANNEX_SOUTH - 1)};

    /**
     * Fall height after 0, 1, ... 12 checkpoints: three under the lowest floor racers stand on in that section, so a
     * fall off any edge ends before it reaches a lower storey.
     */
    private static final int[] KILL = {61, 61, 71, 71, 81, 81, 91, 91, 91, 91, 91, 77, 69};

    /** Coins as {x, feet, z}, in clusters of three to five along the course. */
    private static final int[][] COINS = {
            {-15, 64, 33}, {-15, 64, 30}, {-15, 64, 27}, {-15, 64, 24},
            {-18, 64, 11}, {-18, 65, 9}, {-18, 64, 7}, {-18, 65, 5}, {-18, 64, 3},
            {-10, 74, -16}, {-7, 74, -16}, {-4, 74, -16}, {0, 74, -16},
            {15, 84, -6}, {15, 84, -3}, {15, 84, 0}, {15, 84, 3},
            {6, 94, 17}, {2, 94, 17}, {-2, 94, 17}, {-6, 94, 17},
            {-26, 94, 9}, {-26, 94, 6}, {-26, 94, 3},
            {-26, 94, -19}, {-26, 94, -22}, {-26, 94, -25},
            {-14, 94, -26}, {-10, 94, -26}, {-2, 94, -26}, {2, 94, -26},
            {36, 95, -26}, {40, 95, -26}, {44, 95, -26}, {48, 95, -26},
            {81, 95, -22}, {81, 91, -17}, {81, 88, -12},
            {72, 84, -9}, {70, 82, -9}, {68, 80, -9}, {66, 80, -9},
            {52, 72, -9}, {48, 72, -9}, {44, 72, -9}};

    private record Plane(int x, int feet, int z, Facing forward, int from, int to) {
    }

    private SpeedRaceSite() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-60, 56, -70, 112, 132, 76);
        List<Marker> markers = new ArrayList<>();
        ground(v);
        hoardings(v);
        yard(v, markers);
        tunnel(v);
        tower(v);
        materials(v);
        lifts(v, markers);
        bands(v);
        girders(v);
        scaffolds(v);
        crane(v);
        descent(v);
        trampolines(v, markers);
        annex(v);
        lot(v);
        skyline(v);
        nets(v);
        hazards(v);
        props(v);
        trees(v);
        texture(v);
        checkpoints(markers);
        for (int[] coin : COINS) {
            markers.add(marker("coin", coin[0], coin[1], coin[2], 0.0f));
        }
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, -14.5, GROUND, 47.5, 180.0f, 0.0f,
                -31, 58, -37, 92, TOP, 53);
        return new GreyboxMap(ID, "Công Trường", arena, v, markers);
    }

    private static void ground(Voxels v) {
        v.fill(v.minX(), GROUND - 2, v.minZ(), v.maxX(), GROUND - 2, v.maxZ(), "stone");
        v.fill(v.minX(), GROUND - 1, v.minZ(), v.maxX(), GROUND - 1, v.maxZ(), EARTH);
    }

    /**
     * Plywood hoarding on a base course with a post every six blocks, along one axis. It stands four high, lower than
     * any fall height, so a racer who comes down on it is put back on the course.
     */
    private static void hoarding(Voxels v, int x0, int z0, int x1, int z1) {
        int length = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
        int dx = Integer.signum(x1 - x0);
        int dz = Integer.signum(z1 - z0);
        for (int i = 0; i <= length; i++) {
            int x = x0 + dx * i;
            int z = z0 + dz * i;
            v.set(x, GROUND, z, FRAME);
            v.fill(x, GROUND + 1, z, x, GROUND + 3, z, i % 6 == 0 ? POST : BOARD);
        }
    }

    /** The site fence along the arena box, then the yard's own walls. */
    private static void hoardings(Voxels v) {
        hoarding(v, -31, -37, -31, 53);
        hoarding(v, 92, -37, 92, 53);
        hoarding(v, -31, -37, 92, -37);
        hoarding(v, -31, 53, 92, 53);
        hoarding(v, -24, 40, -24, 53);
        hoarding(v, -6, 40, -6, 53);
        hoarding(v, -24, 40, -20, 40);
        hoarding(v, -10, 40, -6, 40);
    }

    /**
     * 17-wide yard, two rows of six waiting behind a 9-wide mesh gate whose frame is copper; a hazard strip marks the
     * line.
     */
    private static void yard(Voxels v, List<Marker> markers) {
        v.fill(-23, GROUND - 1, 41, -7, GROUND - 1, 52, LIGHT);
        for (int x = -19; x <= -11; x++) {
            v.set(x, GROUND - 1, 42, Math.floorMod(x, 2) == 0 ? YELLOW : BLACK);
        }
        for (int x : new int[]{-20, -10}) {
            v.fill(x, GROUND, GATE_Z, x, GROUND + 6, GATE_Z + 1, COPPER);
            v.set(x, GROUND + 7, GATE_Z, LAMP);
        }
        v.fill(-19, GROUND + 3, GATE_Z, -11, GROUND + 3, GATE_Z, COPPER);
        v.fill(-19, GROUND + 4, GATE_Z, -11, GROUND + 5, GATE_Z, FRAME);
        for (int x = -19; x <= -11; x++) {
            v.set(x, GROUND + 6, GATE_Z, Math.floorMod(x, 2) == 0 ? YELLOW : BLACK);
        }
        for (int x = -19; x <= -11; x++) {
            for (int y = GROUND; y <= GROUND + 2; y++) {
                v.set(x, y, GATE_Z, BARS);
                markers.add(marker("gate", x, y, GATE_Z, 0.0f));
            }
        }
        for (int z : new int[]{44, 46}) {
            for (int x = -20; x <= -10; x += 2) {
                markers.add(marker("spawn", x, GROUND, z, 180.0f));
            }
        }
        // a site office and a pallet stack in the corners, a floodlight by each
        v.fill(-23, GROUND, 47, -21, GROUND + 3, 51, FRAME);
        v.fill(-23, GROUND + 4, 47, -21, GROUND + 4, 51, FLOOR);
        for (int z = 48; z <= 50; z += 2) {
            v.fill(-20, GROUND + 1, z, -20, GROUND + 2, z, GRATE);
        }
        v.fill(-9, GROUND, 46, -7, GROUND + 1, 50, BOARD);
        v.fill(-9, GROUND + 2, 47, -8, GROUND + 2, 49, BOARD);
        floodlight(v, -22, 43, 9);
        floodlight(v, -8, 43, 9);
        // crates two high against the hoarding beside the grid: never a step to climb
        for (int z : new int[]{44, 45}) {
            v.fill(-23, GROUND, z, -23, GROUND + 1, z, Blocks.chest(Facing.EAST));
            v.fill(-7, GROUND, z, -7, GROUND + 1, z, Blocks.chest(Facing.WEST));
        }
    }

    private static void floodlight(Voxels v, int x, int z, int height) {
        v.fill(x, GROUND, z, x, GROUND + height, z, BARS);
        v.fill(x - 1, GROUND + height + 1, z, x + 1, GROUND + height + 1, z, STEEL);
        v.fill(x - 1, GROUND + height + 2, z, x + 1, GROUND + height + 2, z, LAMP);
    }

    /** Covered walkway from the gate to the tower: mesh walls on a concrete skirt, a plank roof on steel ribs. */
    private static void tunnel(Voxels v) {
        v.fill(-19, GROUND - 1, 22, -11, GROUND - 1, GATE_Z - 1, LIGHT);
        for (int x : new int[]{-20, -10}) {
            v.fill(x, GROUND, 22, x, GROUND + 2, GATE_Z - 1, FRAME);
            v.fill(x, GROUND + 3, 22, x, GROUND + 5, GATE_Z - 1, BARS);
            for (int z = 24; z <= 38; z += 6) {
                v.fill(x, GROUND, z, x, GROUND + 5, z, FRAME);
            }
        }
        v.fill(-21, GROUND + 6, 22, -9, GROUND + 6, GATE_Z - 1, BOARD);
        for (int z = 24; z <= 38; z += 6) {
            v.fill(-19, GROUND + 5, z, -11, GROUND + 5, z, STEEL);
            for (int x : new int[]{-17, -13}) {
                v.set(x, GROUND + 4, z, Blocks.hanging("lantern"));
            }
        }
    }

    /**
     * The frame: a hall of two shear walls with windows on the ground, columns on the 10-block grid and a core wall
     * in the middle that stands higher still. The outer columns all stand to the same height with a ring beam on
     * the south and east faces and half the north one, and rebar above; the inner ones stop level with a storey.
     * The three bays south-west of the core carry a cast first floor, the first two a formwork deck on props. The
     * columns beside a walkway stand over its level, and every slab keeps six blocks from the route's edge at its
     * own level, so nothing next to the route is a ledge to land on.
     */
    private static void tower(Voxels v) {
        v.fill(-21, GROUND - 1, -21, 21, GROUND - 1, 21, FLOOR);
        v.fill(-19, GROUND - 1, -7, -11, GROUND - 1, 21, LIGHT);
        for (int x : new int[]{-20, -10}) {
            v.fill(x, GROUND, -11, x, HALL_TOP, 21, FRAME);
            // formwork timber in the bays between the pilasters, the dark frame left as a band above
            for (int z : new int[]{-8, 2, 12}) {
                v.fill(x, GROUND, z, x, HALL_TOP - 3, z + 6, BOARD);
            }
            for (int z : new int[]{17, 9, 1}) {
                v.fill(x, GROUND + 3, z - 1, x, GROUND + 6, z + 1, BARS);
            }
        }
        for (int[] bay : new int[][]{{-10, 0, 0, 10}, {-10, 10, 0, 20}, {0, 10, 10, 20}}) {
            slab(v, bay[0], bay[1], bay[2], bay[3]);
        }
        deck(v, -10, 0, 0, 10);
        deck(v, -10, 10, 0, 20);
        for (int cx : LINES) {
            for (int cz : LINES) {
                if (cx == 0 && cz == 0) {
                    continue;
                }
                boolean ring = Math.abs(cx) == 20 || Math.abs(cz) == 20;
                int top = ring ? RING_TOP : cx == 10 ? FLOOR_3 + 1 : FLOOR_2 - 1;
                boolean hallWall = (cx == -20 || cx == -10) && cz >= -10;
                v.fill(cx - 1, hallWall ? HALL_TOP : GROUND, cz - 1, cx + 1, top, cz + 1, FRAME);
                if (ring) {
                    rebar(v, cx, top + 1, cz);
                }
            }
        }
        // ring beam: all of the south and east faces, the west half of the north face
        v.fill(-21, RING_TOP - 1, 19, 21, RING_TOP, 21, FRAME);
        v.fill(19, RING_TOP - 1, -21, 21, RING_TOP, 21, FRAME);
        v.fill(-21, RING_TOP - 1, -21, 1, RING_TOP, -19, FRAME);
        // slipformed core wall, taller than the frame, hollow with a sealed inside
        v.fill(-4, GROUND, -4, 4, 102, 4, FRAME);
        v.clear(-2, GROUND, -2, 2, 102, 2);
        v.fill(-2, GROUND, -2, 2, GROUND, 2, FRAME);
        // the upper storeys of the core are still in formwork: timber on all four faces between corner posts
        for (int y = FLOOR_1 + 2; y <= 98; y++) {
            for (int a = -4; a <= 4; a++) {
                for (int b : new int[]{-4, 4}) {
                    boolean post = Math.abs(a) == 4 || a == 0;
                    String block = post ? POST : BOARD;
                    v.set(a, y, b, block);
                    v.set(b, y, a, block);
                }
            }
        }
        for (int y = 68; y <= 100; y += 8) {
            for (int a = -3; a <= 3; a += 3) {
                v.set(a, y, -4, GRATE);
                v.set(a, y, 4, GRATE);
                v.set(-4, y, a, GRATE);
                v.set(4, y, a, GRATE);
            }
        }
        // climbing formwork round the top of the core: a plank gantry with a rail
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                if (Math.abs(x) > 4 || Math.abs(z) > 4) {
                    v.set(x, 99, z, BOARD);
                    if (Math.abs(x) == 6 || Math.abs(z) == 6) {
                        v.fill(x, 100, z, x, 101, z, BARS);
                    }
                }
            }
        }
        for (int a : new int[]{-4, 0, 4}) {
            for (int b : new int[]{-4, 4}) {
                v.fill(a, 103, b, a, 105, b, BARS);
                v.fill(b, 103, a, b, 105, a, BARS);
            }
        }
    }

    /** A cast floor between four columns: a 2-thick slab on a downstand beam all round. */
    private static void slab(Voxels v, int x0, int z0, int x1, int z1) {
        v.fill(x0, FLOOR_1 - 2, z0, x1, FLOOR_1 - 2, z1, FLOOR);
        v.fill(x0, FLOOR_1 - 1, z0, x1, FLOOR_1 - 1, z1, LIGHT);
        v.fill(x0, FLOOR_1 - 3, z0, x1, FLOOR_1 - 3, z0, FRAME);
        v.fill(x0, FLOOR_1 - 3, z1, x1, FLOOR_1 - 3, z1, FRAME);
        v.fill(x0, FLOOR_1 - 3, z0, x0, FLOOR_1 - 3, z1, FRAME);
        v.fill(x1, FLOOR_1 - 3, z0, x1, FLOOR_1 - 3, z1, FRAME);
    }

    /** Plywood formwork on joists and props over a cast floor, waiting for its pour. */
    private static void deck(Voxels v, int x0, int z0, int x1, int z1) {
        v.fill(x0, FLOOR_2 - 1, z0, x1, FLOOR_2 - 1, z1, BOARD);
        for (int z = z0 + 1; z < z1; z += 2) {
            v.fill(x0, FLOOR_2 - 2, z, x1, FLOOR_2 - 2, z, Blocks.axis(POST, 'x'));
        }
        for (int x = x0 + 2; x < x1; x += 3) {
            for (int z = z0 + 1; z < z1; z += 3) {
                v.fill(x, FLOOR_1, z, x, FLOOR_2 - 3, z, "spruce_fence");
            }
        }
    }

    /** Four rebar sprouts on a column top. */
    private static void rebar(Voxels v, int cx, int y, int cz) {
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dz = -1; dz <= 1; dz += 2) {
                v.fill(cx + dx, y, cz + dz, cx + dx, y + 1 + Math.floorMod(cx * 7 + cz * 3 + dx, 2), cz + dz, BARS);
            }
        }
    }

    /**
     * A stack of precast beams on pallets in the middle of the hall: the field splits in two lanes 3 wide. The west
     * one carries a coin line and two low pallet hurdles to jump, the east one is clear.
     */
    private static void materials(Voxels v) {
        v.fill(-16, GROUND, 3, -14, GROUND, 12, BOARD);
        v.fill(-16, GROUND + 1, 3, -14, GROUND + 2, 12, FRAME);
        for (int z = 4; z <= 10; z += 3) {
            v.fill(-16, GROUND + 3, z, -14, GROUND + 3, z, BOARD);
        }
        v.fill(-16, GROUND + 4, 3, -14, GROUND + 4, 12, FRAME);
        for (int z : new int[]{9, 5}) {
            v.fill(-19, GROUND, z, -17, GROUND, z, BOARD);
            v.set(-19, GROUND, z, YELLOW);
            v.set(-17, GROUND, z, YELLOW);
        }
    }

    /**
     * A lift core: a 5x5 block round a 3x3 shaft. The door is 3 high on the {@code door} side; the {@code exit} wall
     * stops level with the deck above so the way out is over its top, and the other walls stand four higher. The
     * shaft floor is a grate and lit strips run up two of its faces.
     */
    private static void core(Voxels v, int cx, int cz, int floor, int deck, Facing door, Facing exit) {
        v.fill(cx - 2, GROUND, cz - 2, cx + 2, deck + 3, cz + 2, FRAME);
        v.fill(cx - 2, floor, cz - 2, cx + 2, deck + 3, cz + 2, CLAD);
        v.clear(cx - 1, floor, cz - 1, cx + 1, deck + 7, cz + 1);
        v.fill(cx - 1, floor - 1, cz - 1, cx + 1, floor - 1, cz + 1, GRATE);
        Facing across = door.turn(1);
        for (int side = -1; side <= 1; side++) {
            int dx = door.dx() * 2 + across.dx() * side;
            int dz = door.dz() * 2 + across.dz() * side;
            v.clear(cx + dx, floor, cz + dz, cx + dx, floor + 2, cz + dz);
            v.set(cx + dx, floor + 3, cz + dz, COPPER);
            int ex = exit.dx() * 2 + exit.turn(1).dx() * side;
            int ez = exit.dz() * 2 + exit.turn(1).dz() * side;
            v.clear(cx + ex, deck, cz + ez, cx + ex, deck + 7, cz + ez);
        }
        for (int y = floor + 2; y < deck + 2; y += 4) {
            for (Facing face : Facing.values()) {
                if (face != door && face != exit) {
                    v.set(cx + face.dx() * 2, y, cz + face.dz() * 2, LAMP);
                }
            }
        }
        // hazard stripes up the sides of the door
        for (int side : new int[]{-2, 2}) {
            int dx = door.dx() * 2 + across.dx() * side;
            int dz = door.dz() * 2 + across.dz() * side;
            for (int y = floor; y <= floor + 3; y++) {
                v.set(cx + dx, y, cz + dz, y % 2 == 0 ? YELLOW : BLACK);
            }
        }
    }

    private static void lifts(Voxels v, List<Marker> markers) {
        // the first core is a wall across the whole hall with the shaft in its middle
        v.fill(-19, GROUND, -11, -11, HALL_TOP, -7, FRAME);
        core(v, -15, -9, GROUND, FLOOR_1, Facing.SOUTH, Facing.NORTH);
        core(v, 15, -16, FLOOR_1, FLOOR_2, Facing.WEST, Facing.SOUTH);
        core(v, 15, 17, FLOOR_2, FLOOR_3, Facing.NORTH, Facing.WEST);
        int[][] shafts = {{-15, -9, GROUND, FLOOR_1}, {15, -16, FLOOR_1, FLOOR_2}, {15, 17, FLOOR_2, FLOOR_3}};
        for (int[] shaft : shafts) {
            markers.add(marker("fan", shaft[0], shaft[2], shaft[1], 0.0f));
            markers.add(marker("fan_top", shaft[0], shaft[3] + 1, shaft[1], 0.0f));
        }
    }

    /**
     * Cast slabs: the north band (74) carries the route east to the second core, the east band (84) south to the
     * third. Each has a downstand beam, formwork props under its free edge, lamps in its soffit and guard rails where
     * a fall would end outside the hall.
     */
    private static void bands(Voxels v) {
        v.fill(-21, FLOOR_1 - 2, -21, 12, FLOOR_1 - 2, -12, FLOOR);
        v.fill(-21, FLOOR_1 - 1, -21, 12, FLOOR_1 - 1, -12, LIGHT);
        v.fill(-21, FLOOR_1 - 3, -12, 12, FLOOR_1 - 3, -12, FRAME);
        for (int x = -6; x <= 10; x += 4) {
            v.fill(x, GROUND, -12, x, FLOOR_1 - 4, -12, "spruce_fence");
            v.fill(x - 1, GROUND + 4, -12, x + 1, GROUND + 4, -12, "spruce_fence");
        }
        v.fill(11, FLOOR_2 - 2, -13, 19, FLOOR_2 - 2, 14, FLOOR);
        v.fill(11, FLOOR_2 - 1, -13, 19, FLOOR_2 - 1, 14, LIGHT);
        v.fill(11, FLOOR_2 - 3, -13, 11, FLOOR_2 - 3, 14, FRAME);
        v.fill(19, FLOOR_2 - 3, -13, 19, FLOOR_2 - 3, 14, FRAME);
        for (int z = -8; z <= 12; z += 4) {
            v.fill(15, GROUND, z, 15, FLOOR_2 - 4, z, "spruce_fence");
        }
        for (int x = -16; x <= 8; x += 6) {
            v.set(x, FLOOR_1 - 2, -17, LAMP);
        }
        for (int z = -9; z <= 11; z += 5) {
            v.set(14, FLOOR_2 - 2, z, LAMP);
            v.set(16, FLOOR_2 - 2, z, LAMP);
        }
        // mesh guard rails, 2 high: the whole south edge, which a racer can walk before the checkpoint beyond the
        // lift's exit, and the first stretch of the north edge and the west end
        for (int x = -21; x <= 12; x++) {
            for (int z : new int[]{-21, -12}) {
                boolean open = z == -21 ? x <= -4 : x < -19 || x > -11;
                if (open && v.isAir(x, FLOOR_1, z)) {
                    v.fill(x, FLOOR_1, z, x, FLOOR_1 + 1, z, MESH);
                }
            }
        }
        for (int z = -20; z <= -13; z++) {
            if (v.isAir(-21, FLOOR_1, z)) {
                v.fill(-21, FLOOR_1, z, -21, FLOOR_1 + 1, z, MESH);
            }
        }
    }

    /**
     * Steel level: a 3-wide girder walkway along the south face, on girders under its deck, out to the scaffold
     * corner. Its edge rows alternate yellow and steel.
     */
    private static void girders(Voxels v) {
        v.fill(-24, FLOOR_3 - 1, 16, 12, FLOOR_3 - 1, 18, STEEL);
        for (int z : new int[]{16, 18}) {
            v.fill(-24, FLOOR_3 - 2, z, 12, FLOOR_3 - 2, z, STEEL);
        }
        for (int x = -22; x <= 10; x += 4) {
            v.fill(x, FLOOR_3 - 2, 16, x, FLOOR_3 - 2, 18, STEEL);
            v.fill(x, FLOOR_3 - 3, 17, x, FLOOR_3 - 3, 17, BARS);
        }
        for (int x = -24; x <= 12; x++) {
            if (Math.floorMod(x, 4) < 2) {
                v.set(x, FLOOR_3 - 1, 16, YELLOW);
                v.set(x, FLOOR_3 - 1, 18, YELLOW);
            }
        }
    }

    /**
     * West run (x -26, from the girder corner north), then north run (z -26, east to the trampoline). Planks are 3
     * wide between guard rails with a 2-gap that needs a jump; the corner and the last ten blocks are bare steel.
     */
    private static void scaffolds(Voxels v) {
        for (int z = 18; z >= -27; z--) {
            boolean gap = z == -8 || z == -9;
            boolean steel = z <= -20;
            boolean joint = z >= 16;
            runCell(v, -26, z, false, gap, steel, joint, Math.floorMod(z, 4) == 0);
        }
        for (int x = -26; x <= 21; x++) {
            boolean gap = x == 3 || x == 4;
            boolean steel = x <= -20 || x >= 10;
            runCell(v, x, -26, true, gap, steel, false, Math.floorMod(x, 4) == 0);
        }
        // warning rows before each gap
        for (int x = -27; x <= -25; x++) {
            v.set(x, FLOOR_3 - 1, -7, Math.floorMod(x, 2) == 0 ? YELLOW : BLACK);
            v.set(x, FLOOR_3 - 1, -10, Math.floorMod(x, 2) == 0 ? YELLOW : BLACK);
        }
        for (int z = -27; z <= -25; z++) {
            v.set(2, FLOOR_3 - 1, z, Math.floorMod(z, 2) == 0 ? YELLOW : BLACK);
            v.set(5, FLOOR_3 - 1, z, Math.floorMod(z, 2) == 0 ? YELLOW : BLACK);
        }
    }

    /**
     * One cross-section of a scaffold: planks (or bare steel) three wide and, between guard rails, two cells wider
     * each side, and on pole rows poles to the ground with a transom under the deck. Between them run ledgers on two
     * storeys. A gap has no deck and nothing under it, so there is nothing to land on short of the next row.
     *
     * @param across true for the run along x, whose cross-section lies along z
     */
    private static void runCell(Voxels v, int x, int z, boolean across, boolean gap, boolean steel, boolean joint,
                                boolean pole) {
        if (gap) {
            return;
        }
        int half = steel ? 1 : 2;
        for (int lateral = -half; lateral <= half; lateral++) {
            int cx = across ? x : x + lateral;
            int cz = across ? z + lateral : z;
            if (v.isAir(cx, FLOOR_3 - 1, cz)) {
                v.set(cx, FLOOR_3 - 1, cz, steel ? STEEL : BOARD);
            }
        }
        for (int side : new int[]{-half, half}) {
            int cx = across ? x : x + side;
            int cz = across ? z + side : z;
            boolean rail = !steel && !(joint && side > 0);
            if (rail) {
                v.fill(cx, FLOOR_3, cz, cx, FLOOR_3 + 1, cz, MESH);
            }
            if (pole) {
                v.fill(cx, GROUND, cz, cx, FLOOR_3 - 3, cz, BARS);
                if (rail) {
                    v.set(cx, FLOOR_3 + 2, cz, "lantern");
                }
            } else {
                v.set(cx, GROUND + 16, cz, BARS);
                v.set(cx, GROUND + 24, cz, BARS);
            }
        }
        if (pole) {
            int ax = across ? x : x - half;
            int az = across ? z - half : z;
            int bx = across ? x : x + half;
            int bz = across ? z + half : z;
            v.fill(ax, FLOOR_3 - 2, az, bx, FLOOR_3 - 2, bz, STEEL);
        }
    }

    /**
     * The crane: a jib of 3-wide steel deck inside a lattice cage 7 high. The cage starts over the first trampoline's
     * mat and runs across the gap, so a throw cannot drift off to either side and a racer can only come in on the
     * deck. Then a slewing deck at the mast with the cab, a counter-jib with its ballast, and ties up to the cat head.
     */
    private static void crane(Voxels v) {
        int deck = CRANE - 1;
        int chord = CRANE + 7;
        v.fill(APRON_X, deck - 1, -28, JIB_X - 1, deck - 1, -24, STEEL);
        v.fill(JIB_X, deck, -28, 56, deck, -24, STEEL);
        for (int x = JIB_X; x <= 56; x++) {
            if (Math.floorMod(x, 4) < 2) {
                v.set(x, deck, -27, YELLOW);
                v.set(x, deck, -25, YELLOW);
            }
        }
        // kerbs beside the mat carry the cage over the pad; the walls run on across the gap
        v.fill(22, FLOOR_3 - 1, -28, 26, FLOOR_3 - 1, -28, STEEL);
        v.fill(22, FLOOR_3 - 1, -24, 26, FLOOR_3 - 1, -24, STEEL);
        for (int x : new int[]{24}) {
            v.fill(x, FLOOR_3 - 2, -28, x, FLOOR_3 - 2, -24, STEEL);
            for (int z : new int[]{-28, -24}) {
                v.fill(x, GROUND, z, x, FLOOR_3 - 3, z, BARS);
            }
        }
        for (int z : new int[]{-28, -24}) {
            v.fill(22, FLOOR_3, z, JIB_X - 1, chord - 1, z, BARS);
            v.fill(22, chord, z, 56, chord, z, STEEL);
            v.fill(JIB_X, CRANE, z, 56, chord - 1, z, BARS);
        }
        for (int x : new int[]{22, 26, 30, 36, 41, 46, 51, 56}) {
            for (int z : new int[]{-28, -24}) {
                v.fill(x, x < JIB_X ? FLOOR_3 : CRANE, z, x, chord, z, STEEL);
            }
            v.fill(x, chord, -28, x, chord, -24, STEEL);
        }
        trussUnder(v, JIB_X, 56, deck);
        // the top chord carries orange stretches like a painted jib
        for (int z : new int[]{-28, -24}) {
            for (int x = 22; x <= 56; x++) {
                if (Math.floorMod(x / 5, 2) == 0) {
                    v.set(x, chord, z, CLAD);
                }
            }
        }
        // slewing deck with rails on its rim, open where the jibs meet it, and the cab beside the mast
        v.fill(57, deck, -31, 65, deck, -21, STEEL);
        for (int x = 57; x <= 65; x++) {
            for (int z = -31; z <= -21; z++) {
                boolean rim = x == 57 || x == 65 || z == -31 || z == -21;
                boolean opening = (x == 57 || x == 65) && z >= -27 && z <= -25;
                if (rim && !opening) {
                    v.fill(x, CRANE, z, x, CRANE + 1, z, BARS);
                }
            }
        }
        v.fill(58, CRANE, -30, 59, CRANE + 2, -29, COPPER);
        v.fill(58, CRANE + 3, -30, 59, CRANE + 3, -29, FRAME);
        v.set(58, CRANE + 1, -29, GRATE);
        v.set(59, CRANE + 1, -29, GRATE);
        // mast: four posts with lacing, from the base slab to the cat head
        v.fill(59, GROUND, -31, 63, GROUND + 2, -27, FRAME);
        for (int x : new int[]{60, 62}) {
            for (int z : new int[]{-30, -28}) {
                v.fill(x, GROUND + 3, z, x, 118, z, STEEL);
            }
        }
        for (int y = GROUND + 4; y <= 114; y += 6) {
            v.fill(60, y, -29, 62, y, -29, BARS);
            v.fill(61, y, -30, 61, y, -28, BARS);
        }
        v.fill(60, 118, -28, 62, 118, -28, STEEL);
        v.fill(61, 119, -28, 61, 124, -28, STEEL);
        tie(v, 61, 124, 38, chord);
        tie(v, 61, 123, 49, chord);
        // counter-jib with ballast hung under its end and a post for its tie
        v.fill(66, deck, -28, 76, deck, -24, STEEL);
        for (int z : new int[]{-28, -24}) {
            v.fill(66, CRANE, z, 76, CRANE + 1, z, BARS);
        }
        v.fill(76, CRANE, -28, 76, CRANE + 3, -28, STEEL);
        tie(v, 61, 124, 76, CRANE + 3);
        trussUnder(v, 66, 76, deck);
        v.fill(70, deck - 5, -28, 75, deck - 1, -24, FRAME);
        v.fill(70, deck - 4, -29, 75, deck - 2, -29, GRATE);
    }

    /** A thin tie from the cat head down to a point on the jib's north wall line, as a stepped run of bars. */
    private static void tie(Voxels v, int x0, int y0, int x1, int y1) {
        int dir = Integer.signum(x1 - x0);
        for (int x = x0; x != x1; x += dir) {
            int from = y0 + (int) Math.round((double) (y1 - y0) * (x - x0) / (x1 - x0));
            int to = y0 + (int) Math.round((double) (y1 - y0) * (x + dir - x0) / (x1 - x0));
            v.fill(x, Math.min(from, to), -28, x, Math.max(from, to), -28, BARS);
        }
    }

    /** A truss below a deck run between x0 and x1: lower chord on both outer lines, with stepped V braces. */
    private static void trussUnder(Voxels v, int x0, int x1, int deck) {
        for (int z : new int[]{-28, -24}) {
            v.fill(x0, deck - 5, z, x1, deck - 5, z, STEEL);
            for (int x = x0; x + 6 <= x1 + 1; x += 6) {
                for (int i = 0; i < 4; i++) {
                    v.fill(x + i, deck - 1 - i, z, x + i, deck - 2 - i, z, BARS);
                    v.fill(x + 6 - i, deck - 1 - i, z, x + 6 - i, deck - 2 - i, z, BARS);
                }
                v.fill(x + 3, deck - 5, -28, x + 3, deck - 5, -24, BARS);
            }
        }
    }

    /**
     * A 3x5 rubber mat on a deck: black with yellow chevrons that point the way it throws. Its marker sits on the
     * middle cell.
     */
    private static void mat(Voxels v, List<Marker> markers, int cx, int feet, int cz, Facing way) {
        Facing across = way.turn(1);
        for (int along = -2; along <= 2; along++) {
            for (int lateral = -1; lateral <= 1; lateral++) {
                boolean chevron = along == 0 && lateral == 0 || along == 2 && lateral == 0
                        || (along == -1 || along == 1) && lateral != 0;
                v.set(cx + way.dx() * along + across.dx() * lateral, feet - 1,
                        cz + way.dz() * along + across.dz() * lateral, chevron ? YELLOW : BLACK);
            }
        }
        markers.add(marker("trampoline", cx, feet, cz, yaw(way)));
    }

    private static void trampolines(Voxels v, List<Marker> markers) {
        mat(v, markers, 24, FLOOR_3, -26, Facing.EAST);
        mat(v, markers, 62, LANDING_2, -9, Facing.WEST);
    }

    /**
     * From the counter-jib out to a railed platform, then two flights of stairs through a second platform (88) and
     * down a chute (80) to the mat. Only the first platform has rails: anything railed under the stairs' level would
     * be a ledge to land on, and a fall off the open ones ends at the fall height.
     */
    private static void descent(Voxels v) {
        int deck = CRANE - 1;
        platform(v, 77, -30, 85, -22, deck, true);
        v.clear(77, CRANE, -27, 77, CRANE + 2, -25);
        stairs(v, 81, -21, Facing.SOUTH, deck);
        platform(v, 77, -13, 85, -5, LANDING_1 - 1, false);
        stairs(v, 76, -9, Facing.WEST, LANDING_1 - 1);
        v.fill(60, LANDING_2 - 1, -10, 68, LANDING_2 - 1, -8, STEEL);
        for (int x = 60; x <= 68; x += 4) {
            v.fill(x, GROUND, -10, x, LANDING_2 - 2, -10, STEEL);
            v.fill(x, GROUND, -8, x, LANDING_2 - 2, -8, STEEL);
            v.fill(x, LANDING_2 - 2, -10, x, LANDING_2 - 2, -8, STEEL);
        }
    }

    /** A square deck on posts, with a rail all round if {@code railed}; stairs and the crane's joint leave openings. */
    private static void platform(Voxels v, int x0, int z0, int x1, int z1, int deck, boolean railed) {
        v.fill(x0, deck, z0, x1, deck, z1, STEEL);
        for (int x = x0; x <= x1 && railed; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x == x0 || x == x1 || z == z0 || z == z1) {
                    v.fill(x, deck + 1, z, x, deck + 2, z, MESH);
                }
            }
        }
        for (int x : new int[]{x0, (x0 + x1) / 2, x1}) {
            for (int z : new int[]{z0, (z0 + z1) / 2, z1}) {
                v.fill(x, GROUND, z, x, deck - 1, z, STEEL);
            }
        }
    }

    /**
     * A flight of eight copper stairs, 3 wide, from the platform it leaves (deck block {@code top}) down one block per
     * row, on steel posts under every other row. Each row has a bar on both sides at the stair's own level, so the
     * flight reads as railed without a rail that stands over the tread. Opens the platform rail where it starts.
     */
    private static void stairs(Voxels v, int x, int z, Facing way, int top) {
        Facing across = way.turn(1);
        for (int i = 0; i < 8; i++) {
            int cx = x + way.dx() * i;
            int cz = z + way.dz() * i;
            int y = top - i;
            for (int lateral = -1; lateral <= 1; lateral++) {
                v.set(cx + across.dx() * lateral, y, cz + across.dz() * lateral,
                        Blocks.stairs(COPPER_STAIRS, way.opposite(), false));
            }
            for (int side : new int[]{-2, 2}) {
                v.set(cx + across.dx() * side, y, cz + across.dz() * side, BARS);
            }
            if (i % 2 == 1) {
                for (int side : new int[]{-1, 1}) {
                    v.fill(cx + across.dx() * side, GROUND, cz + across.dz() * side, cx + across.dx() * side,
                            y - 1, cz + across.dz() * side, STEEL);
                }
            }
        }
        // the platform rail across the stairs' mouth
        for (int lateral = -1; lateral <= 1; lateral++) {
            int mx = x - way.dx() + across.dx() * lateral;
            int mz = z - way.dz() + across.dz() * lateral;
            v.clear(mx, top + 1, mz, mx, top + 2, mz);
        }
    }

    /**
     * The annex: a low concrete block with the finish on its roof. Parapets close the north, south and west edges;
     * the east edge, where the trampoline throws racers in, is open. A checkered line between two checkered pylons
     * marks the finish, a few blocks off the west parapet so that everyone lands first and then runs it down;
     * nothing hangs over it, because a long throw passes it high.
     */
    private static void annex(Voxels v) {
        int north = ANNEX_NORTH;
        int south = ANNEX_SOUTH;
        v.fill(32, GROUND, north, ANNEX_EAST, ROOF - 2, south, FRAME);
        v.fill(32, ROOF - 1, north, ANNEX_EAST, ROOF - 1, south, FLOOR);
        for (int x = 32; x <= ANNEX_EAST; x++) {
            for (int z : new int[]{north, south}) {
                v.fill(x, ROOF, z, x, ROOF + 1, z, FRAME);
            }
        }
        v.fill(32, ROOF, north, 32, ROOF + 1, south, FRAME);
        // window slots on three faces, a hazard band under the roof on the face the throw comes at
        for (int x = 35; x <= ANNEX_EAST - 3; x += 5) {
            for (int z : new int[]{north, south}) {
                v.fill(x, GROUND + 3, z, x + 1, GROUND + 5, z, GRATE);
            }
        }
        for (int z = north + 3; z <= south - 4; z += 5) {
            v.fill(32, GROUND + 3, z, 32, GROUND + 5, z + 1, GRATE);
            v.fill(ANNEX_EAST, GROUND + 3, z, ANNEX_EAST, GROUND + 5, z + 1, GRATE);
        }
        for (int z = north; z <= south; z++) {
            v.set(ANNEX_EAST, ROOF - 2, z, Math.floorMod(z, 2) == 0 ? YELLOW : BLACK);
        }
        // pale edge lines inside the parapets and a dashed centre line, so the roof reads from the air
        for (int x = FINISH_X + 3; x <= ANNEX_EAST - 1; x++) {
            v.set(x, ROOF - 1, north + 1, "white_concrete");
            v.set(x, ROOF - 1, south - 1, "white_concrete");
            if (Math.floorMod(x, 4) < 2) {
                v.set(x, ROOF - 1, (north + south) / 2, "white_concrete");
            }
        }
        // finish line, gantry and its checkered banner
        for (int z = north + 1; z <= south - 1; z++) {
            v.set(FINISH_X, ROOF - 1, z, Math.floorMod(z, 2) == 0 ? "white_concrete" : BLACK);
            v.set(FINISH_X + 1, ROOF - 1, z, Math.floorMod(z, 2) == 0 ? BLACK : "white_concrete");
        }
        for (int z : new int[]{north, south}) {
            v.fill(FINISH_X, ROOF + 2, z, FINISH_X + 1, ROOF + 9, z, STEEL);
            int inside = z == north ? z + 1 : z - 1;
            for (int x = FINISH_X; x <= FINISH_X + 1; x++) {
                for (int y = ROOF + 4; y <= ROOF + 8; y++) {
                    v.set(x, y, inside, Math.floorMod(x + y + z, 2) == 0 ? "white_concrete" : BLACK);
                }
            }
        }
        // rooftop plant sits on the parapets, clear of where racers land
        for (int x : new int[]{40, 46, 52}) {
            v.fill(x, ROOF + 2, north, x + 2, ROOF + 3, north, STEEL);
            v.set(x + 1, ROOF + 4, north, GRATE);
        }
        for (int z = north + 4; z <= south - 4; z += 6) {
            v.set(32, ROOF + 2, z, "lantern");
        }
    }

    /**
     * Site dressing off the course: an excavation with a ramp and a haul road to it, a mixer truck, silos, stacked
     * containers and cabins, stockpiles and racks of material. Everything stands lower than the fall heights of the
     * sections beside it, so a racer who comes down on it is put back on the course, and away from the annex roof.
     */
    private static void lot(Voxels v) {
        pit(v);
        // haul road from a mesh gate in the south hoarding to the excavation ramp
        v.fill(37, GROUND - 1, 12, 43, GROUND - 1, 52, FLOOR);
        v.fill(44, GROUND - 1, 22, 50, GROUND - 1, 25, FLOOR);
        v.fill(36, GROUND + 1, 53, 44, GROUND + 3, 53, BARS);
        for (int x : new int[]{36, 44}) {
            v.fill(x, GROUND + 1, 53, x, GROUND + 4, 53, STEEL);
        }
        mixer(v, 40, 28);
        silo(v, 81, 12);
        silo(v, 88, 12);
        container(v, 64, 44, true, WALL);
        container(v, 70, 44, true, CLAD);
        container(v, 64, 47, true, FRAME);
        container(v, 70, 47, true, WALL);
        container(v, 64, GROUND + 3, 44, true, CLAD);
        container(v, 70, GROUND + 3, 44, true, WALL);
        container(v, 66, GROUND + 3, 47, true, WALL_COOL);
        container(v, 67, GROUND + 6, 44, false, FRAME);
        container(v, 80, 34, true, WALL);
        container(v, 80, GROUND + 3, 34, true, FRAME);
        container(v, 80, 37, true, CLAD);
        // site office: two cabins and a stair
        container(v, 72, 22, true, WALL);
        container(v, 72, GROUND + 3, 22, true, WALL_COOL);
        v.fill(78, GROUND, 22, 78, GROUND + 2, 23, BARS);
        for (int i = 0; i < 3; i++) {
            v.fill(69 + i, GROUND, 24, 69 + i, GROUND + i, 24, BOARD);
        }
        container(v, 84, 0, true, CLAD);
        container(v, 80, 4, true, WALL);
        for (int[] stack : new int[][]{{70, 6}, {74, 6}, {70, 10}, {88, 40}, {88, 44}}) {
            pallets(v, stack[0], stack[1]);
        }
        for (int x = 42; x <= 48; x += 3) {
            v.fill(x, GROUND, -35, x + 1, GROUND + 2, -34, WALL_WARM);
            v.fill(x, GROUND + 3, -35, x + 1, GROUND + 3, -34, TRIM);
        }
        pile(v, 56, 46, 6, 5, "gravel", 1);
        pile(v, 49, 49, 4, 3, "tuff", 2);
        pile(v, 85, 46, 5, 4, "gravel", 3);
        pile(v, 20, 36, 5, 3, "tuff", 4);
        rack(v, 24, 8, 10, true);
        rack(v, 24, 12, 10, true);
        rack(v, 24, 16, 10, true);
        rack(v, 0, 32, 12, true);
        rack(v, 0, 36, 12, true);
        rack(v, 0, 40, 12, true);
        rack(v, -28, -34, 14, true);
        rack(v, -8, -34, 14, true);
        rack(v, 14, -34, 14, true);
        rack(v, 30, -34, 12, true);
        rack(v, 52, -34, 12, true);
        pile(v, 72, -32, 5, 3, "gravel", 5);
        rack(v, -29, 22, 14, false);
        rack(v, -29, 26, 14, false);
        for (int[] mast : new int[][]{{46, 10}, {76, 30}, {90, 50}, {60, 50}, {30, 30}, {10, 48}, {88, 20}}) {
            floodlight(v, mast[0], mast[1], 10);
        }
    }

    /** An excavation 4 deep with timber lagging on two walls, struts across it, a ramp and pile caps with rebar. */
    private static void pit(Voxels v) {
        v.fill(49, GROUND - 6, 13, 71, GROUND - 2, 35, EARTH);
        v.clear(50, GROUND - 4, 14, 70, GROUND - 1, 34);
        for (int x = 50; x <= 65; x++) {
            int top = GROUND - 1 - Math.floorDiv(x - 50, 4);
            if (top >= GROUND - 4) {
                v.fill(x, GROUND - 4, 22, x, top, 25, EARTH);
            }
        }
        v.fill(50, GROUND - 4, 14, 50, GROUND - 1, 21, BOARD);
        v.fill(50, GROUND - 4, 26, 50, GROUND - 1, 34, BOARD);
        v.fill(51, GROUND - 4, 14, 70, GROUND - 1, 14, BOARD);
        for (int x : new int[]{56, 62, 68}) {
            v.fill(x, GROUND - 2, 15, x, GROUND - 2, 33, STEEL);
        }
        for (int[] cap : new int[][]{{54, 17}, {54, 30}, {60, 17}, {60, 30}, {66, 17}, {66, 30}, {66, 24}}) {
            v.fill(cap[0], GROUND - 4, cap[1], cap[0] + 1, GROUND - 3, cap[1] + 1, FRAME);
            v.fill(cap[0], GROUND - 2, cap[1], cap[0] + 1, GROUND + 1, cap[1] + 1, BARS);
        }
        // edge protection: a 2-high mesh with the ramp left open
        for (int x = 48; x <= 72; x++) {
            v.fill(x, GROUND, 12, x, GROUND + 1, 12, MESH);
            v.fill(x, GROUND, 36, x, GROUND + 1, 36, MESH);
        }
        for (int z = 12; z <= 36; z++) {
            v.fill(72, GROUND, z, 72, GROUND + 1, z, MESH);
            if (z < 21 || z > 26) {
                v.fill(48, GROUND, z, 48, GROUND + 1, z, MESH);
            }
        }
    }

    /** A truck mixer facing north: black chassis, wheels, a light drum with a yellow stripe and a copper cab. */
    private static void mixer(Voxels v, int cx, int z0) {
        v.fill(cx - 1, GROUND + 1, z0, cx + 1, GROUND + 1, z0 + 11, TRIM);
        for (int z : new int[]{z0 + 2, z0 + 8, z0 + 10}) {
            for (int x : new int[]{cx - 2, cx + 2}) {
                v.fill(x, GROUND, z, x, GROUND + 1, z + 1, BLACK);
            }
        }
        v.fill(cx - 1, GROUND + 2, z0, cx + 1, GROUND + 4, z0 + 2, CLAD);
        v.fill(cx - 1, GROUND + 3, z0, cx + 1, GROUND + 3, z0, GRATE);
        for (int z = z0 + 4; z <= z0 + 11; z++) {
            int radius = z == z0 + 11 ? 1 : 2;
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (Math.abs(dx) + Math.abs(dy) <= radius + 1 - (radius == 1 ? 1 : 0)) {
                        boolean stripe = Math.floorMod(z + dx, 4) == 0 && dy == radius;
                        v.set(cx + dx, GROUND + 4 + dy, z, stripe ? YELLOW : LIGHT);
                    }
                }
            }
        }
    }

    /** A cement silo: a body on four legs with a hopper, a cone roof and a caged ladder. */
    private static void silo(Voxels v, int cx, int cz) {
        for (int dx : new int[]{-2, 2}) {
            for (int dz : new int[]{-2, 2}) {
                v.fill(cx + dx, GROUND, cz + dz, cx + dx, GROUND + 9, cz + dz, STEEL);
            }
        }
        v.cone(cx, GROUND + 10, cz, 3, 3, FRAME);
        v.cylinder(cx, GROUND + 11, GROUND + 25, cz, 3, LIGHT);
        for (int i = 0; i < 3; i++) {
            v.disc(cx, GROUND + 26 + i, cz, 2 - i, FRAME);
        }
        v.fill(cx, GROUND + 1, cz - 4, cx, GROUND + 24, cz - 4, BARS);
        for (int y = GROUND + 8; y <= GROUND + 22; y += 7) {
            v.fill(cx - 1, y, cz - 4, cx + 1, y, cz - 4, STEEL);
        }
        v.fill(cx - 1, GROUND + 25, cz - 3, cx + 1, GROUND + 25, cz - 3, STEEL);
        v.fill(cx, GROUND + 29, cz, cx, GROUND + 31, cz, BARS);
    }

    /**
     * A 20-foot container, 6 long, 2 wide and 3 high on the ground at (x, z) or on a stack at {@code y}, with dark
     * base and top rails and a dark door end.
     */
    private static void container(Voxels v, int x, int z, boolean alongX, String shell) {
        container(v, x, GROUND, z, alongX, shell);
    }

    private static void container(Voxels v, int x, int y, int z, boolean alongX, String shell) {
        int x1 = alongX ? x + 5 : x + 1;
        int z1 = alongX ? z + 1 : z + 5;
        v.fill(x, y, z, x1, y + 2, z1, shell);
        v.fill(x, y, z, x1, y, z1, TRIM);
        v.fill(x, y + 2, z, x1, y + 2, z1, TRIM);
        if (alongX) {
            v.fill(x1, y + 1, z, x1, y + 1, z1, TRIM);
        } else {
            v.fill(x, y + 1, z1, x1, y + 1, z1, TRIM);
        }
    }

    /** A pallet of bagged cement: planks under two layers of blocks. */
    private static void pallets(Voxels v, int x, int z) {
        v.fill(x, GROUND, z, x + 2, GROUND, z + 2, BOARD);
        v.fill(x, GROUND + 1, z, x + 2, GROUND + 2, z + 2, FRAME);
    }

    /** A heap of loose material: a cone with a lumpy surface, gravel or tuff. */
    private static void pile(Voxels v, int cx, int cz, int radius, int height, String block, int seed) {
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                double distance = Math.hypot(dx, dz) / (radius + 0.5);
                if (distance >= 1) {
                    continue;
                }
                double lump = 0.7 + 0.6 * Texture.noise(cx + dx, seed, cz + dz, 3);
                int top = (int) Math.round(height * (1 - distance) * lump);
                if (top > 0) {
                    v.fill(cx + dx, GROUND, cz + dz, cx + dx, GROUND + top - 1, cz + dz, block);
                }
            }
        }
    }

    /** Material on timber bearers: three layers of rebar bundles in a rack, 3 deep and 2 high. */
    private static void rack(Voxels v, int x, int z, int length, boolean alongX) {
        for (int i = 0; i <= length; i += length / 2) {
            int bx = alongX ? x + i : x;
            int bz = alongX ? z : z + i;
            v.fill(bx, GROUND, bz, alongX ? bx : bx + 2, GROUND, alongX ? bz + 2 : bz, BOARD);
        }
        for (int layer = 1; layer <= 2; layer++) {
            for (int lateral = 0; lateral < 3; lateral++) {
                if (alongX) {
                    v.fill(x, GROUND + layer, z + lateral, x + length, GROUND + layer, z + lateral, BARS);
                } else {
                    v.fill(x + lateral, GROUND + layer, z, x + lateral, GROUND + layer, z + length, BARS);
                }
            }
        }
    }

    /**
     * Neighbouring blocks past the hoarding, far enough off the course to never be reached, lower than the crane:
     * eight buildings of different shapes, some with window strips on the sides that face the site and some
     * blank, one a concrete frame in progress with its own scaffold and crane. Only the silhouette matters.
     */
    private static void skyline(Voxels v) {
        // northwest: a warm podium with a slim pale tower on it and a water tank
        block(v, -59, -64, -36, -42, GROUND, 76, WALL_WARM, S | E);
        block(v, -56, -61, -45, -51, 76, 92, WALL, S | E | W);
        tank(v, -40, 76, -47);
        // west: two tiers, the upper one pushed into the north-west corner
        block(v, -58, -28, -42, -4, GROUND, 80, WALL_COOL, E | S);
        block(v, -58, -28, -49, -17, 80, 90, WALL_WARM, E | S);
        plant(v, -54, 80, -10, 4, 3);
        // southwest: a concrete frame in progress with a scaffold and a crane
        framework(v, -58, 16, -42, 42);
        miniCrane(v, -50, 11);
        // north: a long cool slab with a tall pale end
        block(v, -36, -68, -6, -54, GROUND, 76, WALL_COOL, S | W);
        block(v, -17, -66, -8, -56, 76, 90, WALL, S | W);
        plant(v, -32, 76, -64, 5, 3);
        // north-east of the tower: a low warm wing and a tall pale block
        block(v, 14, -69, 44, -55, GROUND, 72, WALL_WARM, S);
        block(v, 30, -67, 42, -57, 72, 92, WALL, S | W | E);
        plant(v, 17, 72, -66, 4, 3);
        tank(v, 38, 72, -61);
        // north-east corner: a cool block with a warm setback
        block(v, 95, -64, 111, -42, GROUND, 80, WALL_COOL, W | S);
        block(v, 100, -60, 109, -46, 80, 91, WALL_WARM, W | S);
        // east: a pale mid-rise with a warm low tier
        block(v, 96, 6, 111, 32, GROUND, 74, WALL_WARM, W | N);
        block(v, 96, 6, 104, 18, 74, 86, WALL, W | N);
        plant(v, 100, 74, 24, 4, 4);
        // south: a pale office tower and a long cool hall with roof monitors
        block(v, 14, 59, 29, 75, GROUND, 86, WALL, N | E);
        block(v, 30, 59, 86, 75, GROUND, 74, WALL_COOL, N);
        for (int x : new int[]{38, 56, 74}) {
            v.fill(x, 75, 61, x + 9, 76, 73, CAP);
            v.fill(x + 1, 76, 61, x + 8, 76, 61, GLAZING);
        }
    }

    /**
     * A hollow block from {@code y0} to {@code top} with a roof and a parapet, and a 1-high strip of dark glazing
     * every four blocks on the sides named in {@code strips}; the other sides stay blank.
     */
    private static void block(Voxels v, int x0, int z0, int x1, int z1, int y0, int top, String wall, int strips) {
        v.shell(x0, y0, z0, x1, top, z1, wall);
        v.fill(x0, top, z0, x1, top, z1, CAP);
        for (int y = y0 + 3; y <= top - 3; y += 4) {
            if ((strips & N) != 0) {
                v.fill(x0 + 1, y, z0, x1 - 1, y, z0, GLAZING);
            }
            if ((strips & S) != 0) {
                v.fill(x0 + 1, y, z1, x1 - 1, y, z1, GLAZING);
            }
            if ((strips & W) != 0) {
                v.fill(x0, y, z0 + 1, x0, y, z1 - 1, GLAZING);
            }
            if ((strips & E) != 0) {
                v.fill(x1, y, z0 + 1, x1, y, z1 - 1, GLAZING);
            }
        }
        v.fill(x0, top + 1, z0, x1, top + 1, z0, CAP);
        v.fill(x0, top + 1, z1, x1, top + 1, z1, CAP);
        v.fill(x0, top + 1, z0, x0, top + 1, z1, CAP);
        v.fill(x1, top + 1, z0, x1, top + 1, z1, CAP);
        // pilasters on the sides that face the site: a wall never runs flat for more than five blocks
        for (int x = x0 + 3; x < x1 - 1; x += 6) {
            pilaster(v, x, z0 - 1, y0, top, wall, (strips & N) != 0);
            pilaster(v, x, z1 + 1, y0, top, wall, (strips & S) != 0);
        }
        for (int z = z0 + 3; z < z1 - 1; z += 6) {
            pilaster(v, x0 - 1, z, y0, top, wall, (strips & W) != 0);
            pilaster(v, x1 + 1, z, y0, top, wall, (strips & E) != 0);
        }
    }

    /** Only the base tier of a building gets them: an upper tier may share an edge with the one under it. */
    private static void pilaster(Voxels v, int x, int z, int y0, int top, String wall, boolean on) {
        if (on && y0 == GROUND && v.contains(x, y0, z)) {
            v.fill(x, y0, z, x, top - 1, z, wall);
        }
    }

    /** A rooftop plant room with a louvre on one side and a mast. */
    private static void plant(Voxels v, int x, int roof, int z, int width, int depth) {
        v.fill(x, roof + 1, z, x + width - 1, roof + 2, z + depth - 1, TRIM);
        v.fill(x + 1, roof + 2, z, x + width - 2, roof + 2, z, GRATE);
        v.fill(x + width - 1, roof + 3, z + depth - 1, x + width - 1, roof + 6, z + depth - 1, BARS);
    }

    /** A water tank on four legs with a conical lid. */
    private static void tank(Voxels v, int cx, int roof, int cz) {
        for (int dx : new int[]{-1, 1}) {
            for (int dz : new int[]{-1, 1}) {
                v.fill(cx + dx, roof + 1, cz + dz, cx + dx, roof + 3, cz + dz, BARS);
            }
        }
        v.cylinder(cx, roof + 4, roof + 6, cz, 2, TRIM);
        v.disc(cx, roof + 7, cz, 1, TRIM);
    }

    /**
     * A frame in progress: the first two storeys closed, then three bare floor plates on columns every eight blocks
     * with rebar sprouting from the top, and a plank scaffold up the face toward the site.
     */
    private static void framework(Voxels v, int x0, int z0, int x1, int z1) {
        v.shell(x0, GROUND, z0, x1, 72, z1, WALL_COOL);
        v.fill(x0, 72, z0, x1, 72, z1, CAP);
        for (int y : new int[]{67, 71}) {
            v.fill(x1, y, z0 + 1, x1, y, z1 - 1, GLAZING);
            v.fill(x0 + 1, y, z0, x1 - 1, y, z0, GLAZING);
        }
        for (int y = 76; y <= 84; y += 4) {
            v.fill(x0, y, z0, x1, y, z1, CAP);
        }
        for (int x : new int[]{x0, x0 + 7, x1 - 1}) {
            for (int z : new int[]{z0, z0 + 8, z0 + 16, z1 - 1}) {
                v.fill(x, 73, z, x + 1, 89, z + 1, WALL);
                v.fill(x, 90, z, x, 92, z, BARS);
                v.fill(x + 1, 90, z + 1, x + 1, 91, z + 1, BARS);
            }
        }
        int pole = x1 + 3;
        for (int z = z0; z <= z1; z += 4) {
            v.fill(pole, GROUND, z, pole, 87, z, BARS);
        }
        for (int y : new int[]{70, 78, 86}) {
            v.fill(x1 + 1, y, z0, pole, y, z1, BOARD);
            v.fill(pole, y + 1, z0, pole, y + 2, z1, BARS);
        }
    }

    /** A small tower crane beside a frame, its jib running along z over the building. */
    private static void miniCrane(Voxels v, int mx, int mz) {
        int top = 100;
        for (int dx : new int[]{-1, 1}) {
            for (int dz : new int[]{-1, 1}) {
                v.fill(mx + dx, GROUND, mz + dz, mx + dx, top, mz + dz, STEEL);
            }
        }
        for (int y = GROUND + 4; y < top; y += 5) {
            v.fill(mx - 1, y, mz, mx + 1, y, mz, BARS);
            v.fill(mx, y, mz - 1, mx, y, mz + 1, BARS);
        }
        v.fill(mx, top + 1, mz, mx, top + 5, mz, STEEL);
        v.fill(mx, top, mz - 7, mx, top, mz + 30, STEEL);
        v.fill(mx, top - 1, mz - 7, mx, top - 1, mz + 30, BARS);
        v.fill(mx - 1, top - 3, mz - 7, mx + 1, top - 1, mz - 5, FRAME);
        stay(v, mx, top + 5, mz, top, mz + 26);
        stay(v, mx, top + 5, mz, top, mz - 6);
    }

    /** A thin tie from a point on the mast down to the jib at (x, y1, z1), as a stepped run of bars along z. */
    private static void stay(Voxels v, int x, int y0, int z0, int y1, int z1) {
        int dir = Integer.signum(z1 - z0);
        for (int z = z0; z != z1; z += dir) {
            int from = y0 + (int) Math.round((double) (y1 - y0) * (z - z0) / (z1 - z0));
            int to = y0 + (int) Math.round((double) (y1 - y0) * (z + dir - z0) / (z1 - z0));
            v.fill(x, Math.min(from, to), z, x, Math.max(from, to), z, BARS);
        }
    }

    /**
     * Orange safety netting hung in the bays of the top storeys, from the ring beam down, on the faces that look
     * at the course. The west face leaves the bay that the girder walkway crosses.
     */
    private static void nets(Voxels v) {
        int[][] bays = {{-18, -12}, {-8, -2}, {2, 8}, {12, 18}};
        for (int[] bay : bays) {
            v.fill(bay[0], NET_LOW, 21, bay[1], NET_HIGH, 21, MESH);
            v.fill(21, NET_LOW, bay[0], 21, NET_HIGH, bay[1], MESH);
        }
        for (int i = 0; i < 2; i++) {
            v.fill(bays[i][0], NET_LOW, -21, bays[i][1], NET_HIGH, -21, MESH);
        }
        for (int i = 0; i < 3; i++) {
            v.fill(-21, NET_LOW, bays[i][0], -21, NET_HIGH, bays[i][1], MESH);
        }
    }

    /**
     * Props at racer height along the ground route: drums and crates three high (the pallet hurdles in the hall give
     * a racer a step up, so two high would be a perch) against the tunnel and hall walls, clear of the lanes, and
     * striped bollards flanking the first lift's door.
     */
    private static void props(Voxels v) {
        for (int z : new int[]{15, 16, 17, 26, 27, 34}) {
            v.fill(-19, GROUND, z, -19, GROUND + 2, z, "barrel[facing=up]");
        }
        for (int z : new int[]{17, 18, 30, 31, 36, 37}) {
            v.fill(-11, GROUND, z, -11, GROUND + 2, z, Blocks.chest(Facing.WEST));
        }
        for (int x : new int[]{-17, -13}) {
            v.set(x, GROUND, -6, YELLOW);
            v.set(x, GROUND + 1, -6, BLACK);
        }
    }

    /** Yellow and black on the free edges of the cast decks and on the corners where the scaffold turns. */
    private static void hazards(Voxels v) {
        kerb(v, FLOOR_1 - 1, -21, -21, 12, -12);
        kerb(v, FLOOR_2 - 1, 11, -13, 19, 14);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                String block = Math.floorMod(dx + dz, 2) == 0 ? YELLOW : BLACK;
                v.set(-26 + dx, FLOOR_3 - 1, 17 + dz, block);
                v.set(-26 + dx, FLOOR_3 - 1, -26 + dz, block);
            }
        }
    }

    /** Stripes along the edge cells of a deck whose outward neighbour is open air. */
    private static void kerb(Voxels v, int y, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean open = x == x0 && v.isAir(x - 1, y, z) || x == x1 && v.isAir(x + 1, y, z)
                        || z == z0 && v.isAir(x, y, z - 1) || z == z1 && v.isAir(x, y, z + 1);
                if (open) {
                    v.set(x, y, z, Math.floorMod(x + z, 2) == 0 ? YELLOW : BLACK);
                }
            }
        }
    }

    /** A few trees round the lot, for green against the earth and stone; each stands clear of everything built. */
    private static void trees(Voxels v) {
        int[][] spots = {{-28, 44, 5}, {-28, 49, 4}, {30, 47, 5}, {45, 42, 4}, {86, 26, 5}, {89, 33, 4},
                {-20, -33, 5}, {4, -33, 4}, {22, -33, 5}, {36, -31, 4}};
        for (int i = 0; i < spots.length; i++) {
            tree(v, spots[i][0], spots[i][1], spots[i][2], i % 3 == 2 ? "birch" : "oak");
        }
    }

    private static void tree(Voxels v, int cx, int cz, int trunk, String kind) {
        int[] reach = {2, 2, 1};
        for (int layer = 0; layer < reach.length; layer++) {
            int y = GROUND + trunk - 1 + layer;
            for (int dx = -reach[layer]; dx <= reach[layer]; dx++) {
                for (int dz = -reach[layer]; dz <= reach[layer]; dz++) {
                    boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                    if (!corner && v.isAir(cx + dx, y, cz + dz)) {
                        v.set(cx + dx, y, cz + dz, kind + "_leaves[persistent=true]");
                    }
                }
            }
        }
        v.fill(cx, GROUND, cz, cx, GROUND + trunk, cz, kind + "_log");
    }

    private static void texture(Voxels v) {
        v.retexture(EARTH, (x, y, z) -> {
            if (nearRoute(x, z)) {
                return Texture.mix(x, y, z, 8, "gravel", "gravel", "gravel", "andesite");
            }
            // pale gravel flats with patches of beaten earth, so the orange of the site does not melt into the ground
            if (Texture.noise(x, 0, z, 16) > 0.58) {
                return Texture.mix(x, y, z, 8, "coarse_dirt", "coarse_dirt", "dirt", "packed_mud");
            }
            return Texture.mix(x, y, z, 9, "gravel", "gravel", "gravel", "andesite", "coarse_dirt");
        });
        v.retexture(FRAME, (x, y, z) -> Texture.mix(x, y, z, 8, "polished_deepslate", "polished_deepslate",
                "polished_deepslate", "cobbled_deepslate", "cobbled_deepslate", "deepslate_tiles"));
        v.retexture(FLOOR, (x, y, z) -> Texture.mix(x, y, z, 6, "gray_concrete", "gray_concrete", "gray_concrete",
                "gray_concrete", "polished_deepslate", "cobbled_deepslate"));
        v.retexture(LIGHT, (x, y, z) -> Texture.mix(x, y, z, 5, "white_concrete", "white_concrete", "white_concrete",
                "calcite", "calcite", "polished_diorite"));
        v.retexture(CLAD, (x, y, z) -> Texture.mix(x, y, z, 6, "orange_concrete", "orange_concrete", "orange_concrete",
                "orange_concrete", "orange_concrete", "orange_terracotta"));
        v.retexture(WALL, (x, y, z) -> Texture.mix(x, y, z, 10, "white_concrete", "white_concrete", "white_concrete",
                "calcite", "calcite", "polished_diorite"));
        v.retexture(WALL_WARM, (x, y, z) -> Texture.mix(x, y, z, 10, "light_gray_terracotta", "light_gray_terracotta",
                "light_gray_terracotta", "terracotta", "terracotta"));
        v.retexture(WALL_COOL, (x, y, z) -> Texture.mix(x, y, z, 10, "polished_andesite", "polished_andesite",
                "polished_andesite", "andesite", "andesite", "stone"));
        v.retexture(CAP, (x, y, z) -> Texture.mix(x, y, z, 8, "stone_bricks", "stone_bricks", "stone_bricks",
                "cobblestone", "andesite"));
        v.retexture(BOARD, (x, y, z) -> Texture.mix(x, y, z, 3, "spruce_planks", "spruce_planks", "spruce_planks",
                "stripped_spruce_wood"));
    }

    /** Whether (x, z) lies within six to eleven blocks of the route's centreline, where the ground is trodden gravel. */
    private static boolean nearRoute(int x, int z) {
        double reach = 6 + 5 * Texture.noise(x, 0, z, 9);
        for (int i = 0; i + 1 < ROUTE.length; i++) {
            int ax = ROUTE[i][0];
            int az = ROUTE[i][2];
            int dx = ROUTE[i + 1][0] - ax;
            int dz = ROUTE[i + 1][2] - az;
            int span = dx * dx + dz * dz;
            double t = span == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (z - az) * dz) / (double) span));
            if (Math.hypot(ax + dx * t - x, az + dz * t - z) < reach) {
                return true;
            }
        }
        return false;
    }

    private static void checkpoints(List<Marker> markers) {
        for (int i = 0; i < PLANES.length; i++) {
            Plane p = PLANES[i];
            markers.add(marker(i < PLANES.length - 1 ? "checkpoint" : "finish", p.x(), p.feet(), p.z(),
                    yaw(p.forward())));
        }
        for (Plane p : PLANES) {
            float yaw = yaw(p.forward());
            int low = p.feet() - 3;
            int high = p.feet() + 12;
            // the line lies on the edge of the pose's cell, behind it, so a racer put back at the pose is already past it
            if (p.forward().dx() == 0) {
                double z = p.z() + 0.5 - 0.5 * p.forward().dz();
                markers.add(new Marker("plane", p.from(), low, z, yaw));
                markers.add(new Marker("plane", p.to() + 1, high, z, yaw));
            } else {
                double x = p.x() + 0.5 - 0.5 * p.forward().dx();
                markers.add(new Marker("plane", x, low, p.from(), yaw));
                markers.add(new Marker("plane", x, high, p.to() + 1, yaw));
            }
        }
        markers.add(marker("kill", -15, KILL[0], 47, 0.0f));
        for (int i = 1; i < KILL.length; i++) {
            Plane p = PLANES[i - 1];
            markers.add(marker("kill", p.x(), KILL[i], p.z(), 0.0f));
        }
    }

    private static Marker marker(String kind, int x, int y, int z, float yaw) {
        return new Marker(kind, x + 0.5, y, z + 0.5, yaw);
    }

    private static float yaw(Facing facing) {
        return (facing.ordinal() * 90 + 180) % 360;
    }
}
