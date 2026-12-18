package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Red Light stand-in: a downtown boulevard in daylight. The race runs on the central carriageway, dark asphalt 16
 * wide and 90 long between two yellow kerbs, with white edge lines, dashed lanes, a yellow centre line and zebra
 * crossings at the start, at each checkpoint and past the finish. Racers start in two rows of six behind the start
 * gantry, run under two signal gantries (the checkpoints) and through the finish gate, two chequered pillars on the
 * medians, and always have the lens on the city hall tower at the far end in front of them. Three rows of low hazard
 * barriers and three of taller ones break the run into stretches.
 * <p>
 * Outside each kerb a planted median closes the race off: a light stone rim under a guard rail, then a bed of
 * hedges, flowers, birches and double street lamps. Beyond it a side lane holds parked cars, taxis, a van and a bus
 * at its stop, then a raised sidewalk with plane trees, lamps, benches, a café and a kiosk, then shopfronts with
 * striped awnings under facades in cream sandstone, white stone and brick, each with pilasters, recessed windows,
 * sills, shutters or balconies and a cornice, and roofs with water towers, plant, gardens and billboards. A
 * grandstand closes the start end; the city hall on its podium, with a copper-roofed tower, closes the finish end.
 * <p>
 * The game is Speed Race with a traffic light, so the markers are those of {@code speed_race}: {@code spawn},
 * {@code checkpoint} and {@code finish} poses with two {@code plane} corners each, and one {@code kill} height for
 * every pose (never reached: the road is solid and closed in). {@code light} marks every block of the lens and of the
 * light bars under the two checkpoint gantries; they are painted lime, yellow or red concrete as the light changes.
 */
public final class RedLightLane {

    public static final String ID = "red_light";
    public static final String TEMPLATE = "red_light_arena";

    /** Walking level of the road; the surface is the block below. */
    static final int GROUND = 64;
    /** The road runs from LEFT to RIGHT; a yellow kerb lies outside it on each side. */
    static final int LEFT = -8;
    static final int RIGHT = 7;
    static final int KERB_WEST = LEFT - 1;
    static final int KERB_EAST = RIGHT + 1;
    static final int START = 0;
    static final int[] CHECKPOINTS = {30, 60};
    static final int FINISH = 90;
    /** Last row behind the start that players can reach, and the last one past the finish. */
    static final int REAR = -16;
    static final int APRON = 100;
    /** The front of the grandstand behind the start and of the city hall podium past the finish. */
    private static final int BACK = REAR - 1;
    private static final int END = APRON + 1;
    private static final int TOP = GROUND + 16;

    /** Underside of the gantries; high, so that from the grid the road is clear under the first and over the second. */
    static final int GANTRY = GROUND + 14;
    /**
     * The lens is a disc round (0, LENS_Y) in a black plate on the tower face. It is high enough that the gantries
     * never hide all of it from the road, until the last dozen blocks before the finish.
     */
    static final double LENS_Y = 100.0;
    private static final double LENS_RADIUS = 5.3;
    private static final double RIM_RADIUS = 6.3;
    static final int LENS_Z = APRON;
    private static final int PLATE_BOTTOM = 93;
    private static final int PLATE_TOP = 106;

    /**
     * Rows of barriers as {z, height, from, to, from, to, ...}, each barrier two deep. Every row leaves two gaps of at
     * least three blocks, and the tall rows only gaps.
     */
    static final int[][] ROWS = {
            {10, 1, -7, -4, 1, 4},
            {20, 2, -8, -5, -1, 2},
            {42, 1, -8, -5, -1, 1, 5, 7},
            {52, 2, -5, -2, 2, 5},
            {72, 1, -7, -4, 0, 3},
            {82, 2, -8, -6, -2, 1, 5, 7}};

    // The cross-section, as the distance out from the race kerb; the same on both sides.
    /** Stone rim of the median under the guard rail: the first column outside the box. */
    static final int RAIL = 1;
    private static final int BED = 2;
    private static final int MEDIAN = 3;
    /** First of the four columns of the side lane. */
    private static final int LANE = 4;
    /** First of the five columns of the raised sidewalk; its outer edge is the kerb. */
    private static final int WALK = 8;
    /** The shopfronts. */
    private static final int FACE = 13;
    private static final int DEPTH = 12;
    /** Back wall of the grandstand, the north sidewalk behind it and the front of the buildings across the end. */
    private static final int STAND_BACK = BACK - 4;
    private static final int NORTH_FACE = STAND_BACK - 6;
    /** Front of the city hall behind its terrace, and the back of the hall and of the rows beside it. */
    private static final int HALL_FRONT = END + 3;
    private static final int HALL_BACK = END + 11;

    private static final int X_MIN = KERB_WEST - FACE - DEPTH - 2;
    private static final int X_MAX = KERB_EAST + FACE + DEPTH + 2;
    private static final int Z_MIN = NORTH_FACE - DEPTH - 2;
    private static final int Z_MAX = HALL_BACK + 3;

    private static final String BASE = "stone";
    private static final String ASPHALT = "gray_concrete";
    private static final String KERB = "yellow_concrete";
    private static final String PAINT = "white_concrete";
    private static final String BLACK = "black_concrete";
    private static final String LIME = "lime_concrete";
    private static final String STEEL = "polished_deepslate";
    private static final String RIM = "smooth_stone";
    private static final String CURB = "polished_andesite";
    /** Placeholder of every paved cell; the tiles and the kerb edge are laid once the street stands. */
    private static final String PAVING = "light_gray_concrete_powder";
    private static final String GUARD_RAIL = "iron_bars";
    private static final String POST = "dark_oak_fence";
    private static final String HEDGE = "oak_leaves[persistent=true]";
    private static final String BUSH = "azalea_leaves[persistent=true]";
    private static final String BLOSSOM = "flowering_azalea_leaves[persistent=true]";
    private static final String BIRCH = "birch_leaves[persistent=true]";
    private static final String BACKING = "cyan_terracotta";
    private static final String[] FLOWERS = {"poppy", "dandelion", "cornflower", "azure_bluet", "oxeye_daisy", "allium",
            "short_grass", "short_grass", "short_grass"};

    /** A facade family; {@code windows} are the cells of a bay that hold glass, counted from its pilaster. */
    private record Style(String[] wall, String pier, String trim, String stairs, String slab, int bay, int[] windows,
                         boolean shutters, boolean lintels, boolean balconies, String[] roof) {

        boolean window(int m) {
            for (int w : windows) {
                if (w == m) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final Style CREAM = new Style(new String[]{"sandstone", "sandstone", "cut_sandstone", "smooth_sandstone"},
            "quartz_pillar", "smooth_quartz", "quartz_stairs", "smooth_quartz_slab", 5, new int[]{2, 3},
            true, false, false, new String[]{"smooth_sandstone", "sandstone", "cut_sandstone"});
    private static final Style WHITE = new Style(new String[]{"calcite", "calcite", "quartz_bricks"},
            "smooth_quartz", "polished_andesite", "polished_andesite_stairs", "polished_andesite_slab", 4,
            new int[]{1, 2, 3}, false, false, true, new String[]{"smooth_stone", "stone", "stone"});
    private static final Style BRICK = new Style(new String[]{"bricks", "bricks", "mud_bricks"},
            "bricks", "smooth_quartz", "quartz_stairs", "smooth_quartz_slab", 4, new int[]{1, 2},
            false, true, false, new String[]{"stone", "andesite", "stone"});
    private static final Style HALL = new Style(new String[]{"calcite", "quartz_bricks"},
            "quartz_pillar", "smooth_quartz", "quartz_stairs", "smooth_quartz_slab", 4, new int[]{1, 2, 3},
            false, true, false, new String[]{"smooth_stone", "stone"});
    private static final Style[] STYLES = {CREAM, WHITE, BRICK};
    /** Awning cloth and fascia of each shop colour; the white stripe is shared. */
    private static final String[][] SHOPS = {{"red_wool", "red_terracotta"}, {"cyan_wool", "cyan_terracotta"},
            {"lime_wool", "green_terracotta"}, {"orange_wool", "orange_terracotta"}};

    /** The buildings of a row as {from, to, storeys, style, shop}. */
    private static final int[][] WEST_ROW = {
            {-38, -24, 3, 0, 0}, {-23, -11, 2, 2, 1}, {-10, 4, 4, 1, 2}, {5, 18, 2, 0, 3}, {19, 33, 3, 2, 0},
            {34, 51, 2, 1, 1}, {52, 64, 4, 0, 2}, {65, 78, 2, 2, 3}, {79, 93, 3, 1, 0}, {94, HALL_BACK, 2, 0, 1}};
    private static final int[][] EAST_ROW = {
            {-38, -26, 2, 1, 2}, {-25, -12, 4, 0, 3}, {-11, 1, 2, 2, 0}, {2, 17, 3, 1, 1}, {18, 30, 2, 0, 2},
            {31, 46, 4, 2, 3}, {47, 60, 2, 1, 0}, {61, 75, 3, 0, 1}, {76, 89, 2, 2, 2}, {90, HALL_BACK, 4, 1, 3}};
    /** The buildings across the start end as {from x, to x, storeys, style, shop}. */
    private static final int[][] NORTH_ROW = {{-21, -9, 3, 2, 1}, {-8, 7, 2, 0, 0}, {8, 20, 3, 1, 2}};

    /** Parked vehicles as {z of the rear, kind, colour}: 0 car, 1 taxi, 2 van, 3 bus. */
    private static final int[][] WEST_CARS = {{-15, 1, 0}, {6, 0, 1}, {20, 0, 2}, {38, 3, 0}, {57, 0, 3}, {69, 2, 0},
            {84, 1, 0}};
    private static final int[][] EAST_CARS = {{-19, 0, 2}, {2, 1, 0}, {14, 0, 0}, {26, 0, 3}, {50, 2, 0}, {64, 1, 0},
            {79, 0, 1}, {92, 0, 2}};
    private static final String[] CAR_PAINT = {"white_concrete", "red_concrete", "light_blue_concrete", "cyan_concrete"};

    /** The stops and stalls on the sidewalks, as {from z, to z}: no tree, lamp or bench stands in them. */
    private static final int BUS_STOP = 40;
    private static final int KIOSK = 73;
    private static final int CAFE = 34;

    private enum Side {
        WEST, EAST;

        int x(int d) {
            return this == WEST ? KERB_WEST - d : KERB_EAST + d;
        }

        /** From the street towards the buildings. */
        Facing out() {
            return this == WEST ? Facing.WEST : Facing.EAST;
        }

        /** Whether column {@code x} lies at distance {@code from} to {@code to} from the kerb. */
        boolean within(int x, int from, int to) {
            int d = this == WEST ? KERB_WEST - x : x - KERB_EAST;
            return d >= from && d <= to;
        }
    }

    /** The columns a canopy may grow over. */
    private interface Columns {
        boolean test(int x, int z);
    }

    private record Building(int x0, int z0, int x1, int z1, int base, int storeys, Style style, Facing front,
                            int shop) {

        int deck() {
            return base + 6 + 4 * storeys;
        }
    }

    private final Voxels v = new Voxels(X_MIN, GROUND - 3, Z_MIN, X_MAX, GROUND + 60, Z_MAX);
    private final List<Marker> markers = new ArrayList<>();
    private final List<Building> buildings = new ArrayList<>();

    private RedLightLane() {
    }

    public static GreyboxMap build() {
        RedLightLane lane = new RedLightLane();
        lane.draw();
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, GROUND, -10.5, 0.0f, 0.0f,
                KERB_WEST, GROUND - 5, REAR, KERB_EAST, GROUND + 16, APRON);
        return new GreyboxMap(ID, "Đại Lộ", arena, lane.v, lane.markers);
    }

    private void draw() {
        ground();
        road();
        for (int[] row : ROWS) {
            barriers(row);
        }
        plan();
        for (Building b : buildings) {
            mass(b);
        }
        for (Building b : buildings) {
            decorate(b);
        }
        for (int i = 0; i < buildings.size(); i++) {
            roof(buildings.get(i), i);
        }
        for (Building b : buildings) {
            hollow(b);
        }
        outskirts();
        podium();
        gantry(START, false, "start");
        for (int z : CHECKPOINTS) {
            gantry(z, true, null);
        }
        gantry(FINISH, false, "chequered");
        finishGate();
        tower();
        grandstand();
        for (Side side : Side.values()) {
            median(side);
            lane(side, side == Side.WEST ? WEST_CARS : EAST_CARS);
            sidewalk(side);
        }
        busStop(Side.WEST, BUS_STOP);
        kiosk(Side.WEST, KIOSK);
        cafe(Side.EAST, CAFE);
        texture();
        grid();
        poses();
    }

    // ---------------------------------------------------------------- street

    /** Paving at sidewalk height everywhere, then the race road and the side lanes a block lower. */
    private void ground() {
        v.fill(X_MIN, GROUND - 3, Z_MIN, X_MAX, GROUND - 1, Z_MAX, BASE);
        v.fill(X_MIN, GROUND, Z_MIN, X_MAX, GROUND, Z_MAX, PAVING);
        v.clear(KERB_WEST, GROUND, BACK, KERB_EAST, GROUND, END);
        v.fill(KERB_WEST, GROUND - 1, BACK, KERB_EAST, GROUND - 1, END, ASPHALT);
        for (int z = REAR; z <= APRON; z++) {
            v.set(KERB_WEST, GROUND - 1, z, KERB);
            v.set(KERB_EAST, GROUND - 1, z, KERB);
        }
        for (Side side : Side.values()) {
            v.fill(side.x(RAIL), GROUND, BACK, side.x(MEDIAN), GROUND, APRON, RIM);
            v.fill(side.x(BED), GROUND - 1, BACK, side.x(BED), GROUND - 1, APRON, "dirt");
            v.fill(side.x(BED), GROUND, BACK, side.x(BED), GROUND, APRON, "grass_block");
            v.clear(side.x(LANE), GROUND, STAND_BACK, side.x(LANE + 3), GROUND, APRON);
            v.fill(side.x(LANE), GROUND - 1, STAND_BACK, side.x(LANE + 3), GROUND - 1, APRON, ASPHALT);
            // parking ticks by the kerb, between the cars
            for (int z = STAND_BACK + 3; z < APRON; z += 6) {
                v.set(side.x(LANE + 3), GROUND - 1, z, PAINT);
            }
        }
    }

    private static boolean crossing(int z) {
        for (int cp : CHECKPOINTS) {
            if (Math.abs(z - cp) <= 1) {
                return true;
            }
        }
        return z >= START - 2 && z <= START + 1 || z >= FINISH - 1 && z <= FINISH + 4;
    }

    /** White edge lines and lane dashes, a yellow centre line, zebra crossings and the chequered finish line. */
    private void road() {
        for (int z = REAR; z <= APRON; z++) {
            v.set(LEFT, GROUND - 1, z, PAINT);
            v.set(RIGHT, GROUND - 1, z, PAINT);
            if (z < START + 3 || z > FINISH - 3 || crossing(z)) {
                continue;
            }
            if (Math.floorMod(z, 6) < 3) {
                v.set(-5, GROUND - 1, z, PAINT);
                v.set(4, GROUND - 1, z, PAINT);
            }
            v.set(-1, GROUND - 1, z, KERB);
            v.set(0, GROUND - 1, z, KERB);
        }
        for (int x = LEFT; x <= RIGHT; x++) {
            String stripe = Math.floorMod(x, 4) < 2 ? PAINT : ASPHALT;
            for (int z = START - 2; z <= START; z++) {
                v.set(x, GROUND - 1, z, stripe);
            }
            v.set(x, GROUND - 1, START + 1, PAINT);
            for (int cp : CHECKPOINTS) {
                v.fill(x, GROUND - 1, cp - 1, x, GROUND - 1, cp + 1, stripe);
            }
            for (int z = FINISH + 2; z <= FINISH + 4; z++) {
                v.set(x, GROUND - 1, z, stripe);
            }
            for (int z : new int[]{FINISH - 1, FINISH}) {
                v.set(x, GROUND - 1, z, Math.floorMod(x + z, 2) == 0 ? PAINT : BLACK);
            }
        }
    }

    /** Two blocks deep, one or two high; the top of a barrier carries the hazard stripes over a white body. */
    private void barriers(int[] row) {
        int z = row[0];
        int height = row[1];
        for (int i = 2; i < row.length; i += 2) {
            for (int x = row[i]; x <= row[i + 1]; x++) {
                for (int dz = 0; dz < 2; dz++) {
                    for (int y = GROUND; y < GROUND + height; y++) {
                        boolean top = y == GROUND + height - 1;
                        v.set(x, y, z + dz, !top ? PAINT : Math.floorMod(x + z + dz, 4) < 2 ? KERB : BLACK);
                    }
                }
            }
        }
    }

    /**
     * Two-by-two pylons on each kerb and rim under a beam across the road, hazard bands at the foot and a yellow
     * cap. The checkpoint gantries carry a light bar in a black housing on the face the racers run at; the others a
     * banner under the beam.
     */
    private void gantry(int z, boolean lights, String banner) {
        for (Side side : Side.values()) {
            int a = side.x(0);
            int b = side.x(RAIL);
            v.fill(a, GROUND, z, b, GANTRY + 1, z + 1, STEEL);
            v.fill(a, GROUND + 1, z, b, GROUND + 1, z + 1, KERB);
            v.fill(a, GROUND + 2, z, b, GROUND + 2, z + 1, BLACK);
            v.fill(a, GROUND + 3, z, b, GROUND + 3, z + 1, KERB);
            int inner = side == Side.WEST ? LEFT : RIGHT;
            v.fill(inner, GANTRY - 1, z, inner, GANTRY - 1, z + 1,
                    Blocks.stairs("polished_deepslate_stairs", side.out(), true));
        }
        v.fill(KERB_WEST, GANTRY, z, KERB_EAST, GANTRY + 1, z + 1, STEEL);
        v.fill(Side.WEST.x(RAIL), GANTRY + 2, z, Side.EAST.x(RAIL), GANTRY + 2, z + 1, KERB);
        if (lights) {
            for (int x = -6; x <= 5; x++) {
                for (int y = GANTRY; y <= GANTRY + 1; y++) {
                    v.set(x, y, z - 1, LIME);
                    markers.add(marker("light", x, y, z - 1, 0.0f));
                }
            }
            v.fill(-7, GANTRY, z - 1, -7, GANTRY + 2, z - 1, BLACK);
            v.fill(6, GANTRY, z - 1, 6, GANTRY + 2, z - 1, BLACK);
            v.fill(-7, GANTRY + 2, z - 1, 6, GANTRY + 2, z - 1, BLACK);
            v.fill(-7, GANTRY + 2, z - 2, 6, GANTRY + 2, z - 2, "polished_blackstone_slab[type=bottom]");
        }
        if (banner == null) {
            return;
        }
        for (int x = LEFT; x <= RIGHT; x++) {
            for (int y = GANTRY - 3; y < GANTRY; y++) {
                String cloth = banner.equals("start")
                        ? (y == GANTRY - 2 ? KERB : BLACK)
                        : Math.floorMod(x + y, 2) == 0 ? PAINT : BLACK;
                v.set(x, y, z, cloth);
            }
        }
    }

    /**
     * The finish gate: on each median a chequered pillar on a stone plinth beside the finish gantry, with a yellow
     * crown, lanterns and a chequered flag; a chequered board over the beam joins them, low enough to leave the lens
     * in view.
     */
    private void finishGate() {
        for (Side side : Side.values()) {
            int a = side.x(RAIL);
            int c = side.x(MEDIAN);
            int crown = GROUND + 22;
            v.fill(a, GROUND, FINISH - 1, c, GROUND + 2, FINISH + 2, RIM);
            v.fill(a, GROUND + 3, FINISH - 1, c, GROUND + 4, FINISH + 2, STEEL);
            for (int y = GROUND + 5; y < crown; y++) {
                for (int z = FINISH - 1; z <= FINISH + 2; z++) {
                    for (int x = Math.min(a, c); x <= Math.max(a, c); x++) {
                        v.set(x, y, z, Math.floorMod(x + y + z, 2) == 0 ? PAINT : BLACK);
                    }
                }
            }
            v.fill(a, crown, FINISH - 1, c, crown + 1, FINISH + 2, KERB);
            v.fill(a, crown + 2, FINISH - 1, c, crown + 2, FINISH + 2, STEEL);
            Facing out = side.out();
            for (int z = FINISH - 1; z <= FINISH + 2; z++) {
                put(c + out.dx(), crown + 1, z, Blocks.stairs("polished_deepslate_stairs", out.opposite(), true));
            }
            for (int z : new int[]{FINISH - 2, FINISH + 3}) {
                for (int x = Math.min(a, c); x <= Math.max(a, c); x++) {
                    put(x, crown + 1, z, Blocks.stairs("polished_deepslate_stairs",
                            z < FINISH ? Facing.SOUTH : Facing.NORTH, true));
                }
            }
            put(c + out.dx(), crown, FINISH - 1, Blocks.hanging("lantern"));
            put(c + out.dx(), crown, FINISH + 2, Blocks.hanging("lantern"));
            int pole = side.x(BED);
            v.fill(pole, crown + 3, FINISH, pole, crown + 10, FINISH, POST);
            for (int z = FINISH + 1; z <= FINISH + 4; z++) {
                for (int y = crown + 7; y <= crown + 9; y++) {
                    v.set(pole, y, z, Math.floorMod(y + z, 2) == 0 ? "white_wool" : "black_wool");
                }
            }
        }
        for (int x = KERB_WEST; x <= KERB_EAST; x++) {
            for (int y = GANTRY + 3; y <= GANTRY + 4; y++) {
                v.set(x, y, FINISH, Math.floorMod(x + y, 2) == 0 ? PAINT : BLACK);
                v.set(x, y, FINISH + 1, STEEL);
            }
        }
    }

    // ---------------------------------------------------------------- medians, lanes and sidewalks

    /**
     * Whether a low barrier ends within reach of the median on this side at {@code z}: there the rim carries a hedge
     * two high instead of the guard rail, so no hop from the barrier clears it.
     */
    private static boolean guarded(Side side, int z) {
        for (int[] row : ROWS) {
            if (row[1] != 1 || z < row[0] - 3 || z > row[0] + 4) {
                continue;
            }
            for (int i = 2; i < row.length; i += 2) {
                if (side == Side.WEST ? row[i] <= LEFT + 2 : row[i + 1] >= RIGHT - 2) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean nearGantry(int z, int reach) {
        for (int g : new int[]{START, CHECKPOINTS[0], CHECKPOINTS[1], FINISH}) {
            if (z >= g - reach && z <= g + 1 + reach) {
                return true;
            }
        }
        return false;
    }

    /**
     * The median beside the race: a birch every twelve blocks and a double lamp halfway between, clipped hedges and
     * flowers in the bed, and a guard rail on the rim wherever nothing taller stands on it.
     */
    private void median(Side side) {
        int rail = side.x(RAIL);
        int bed = side.x(BED);
        for (int z = BACK + 1; z <= APRON; z++) {
            if (guarded(side, z)) {
                put(rail, GROUND + 1, z, HEDGE);
                put(rail, GROUND + 2, z, HEDGE);
            }
            if (!v.isAir(bed, GROUND + 1, z)) {
                continue;
            }
            int phase = Math.floorMod(z, 12);
            if (phase == 0 && !nearGantry(z, 2) && z > BACK + 2) {
                birch(side, bed, z);
            } else if (phase == 6 && !nearGantry(z, 2)) {
                medianLamp(side, z);
            } else if (phase >= 2 && phase <= 4 || phase >= 8 && phase <= 10) {
                v.set(bed, GROUND + 1, z, (z / 12 & 1) == 0 ? HEDGE : BUSH);
            } else {
                v.set(bed, GROUND + 1, z, FLOWERS[Math.floorMod(z * 7 + side.ordinal() * 3, FLOWERS.length)]);
            }
        }
        for (int z = BACK + 1; z <= APRON; z++) {
            put(rail, GROUND + 1, z, GUARD_RAIL);
        }
    }

    private void birch(Side side, int x, int z) {
        v.fill(x, GROUND + 1, z, x, GROUND + 5, z, "birch_log");
        canopy(x, GROUND + 4, z, new double[]{1.6, 2.4, 2.2, 1.3}, new String[]{BIRCH, BIRCH, HEDGE},
                (cx, cz) -> side.within(cx, 0, LANE + 1));
    }

    /** A post in the bed with an arm over the race kerb and one over the side lane, a lantern under each. */
    private void medianLamp(Side side, int z) {
        int bed = side.x(BED);
        v.fill(bed, GROUND + 1, z, bed, GROUND + 7, z, POST);
        for (int d : new int[]{0, RAIL, MEDIAN, LANE}) {
            v.set(side.x(d), GROUND + 7, z, POST);
        }
        v.set(side.x(0), GROUND + 6, z, Blocks.hanging("lantern"));
        v.set(side.x(LANE), GROUND + 6, z, Blocks.hanging("lantern"));
        v.set(bed, GROUND + 8, z, "polished_blackstone_slab[type=bottom]");
    }

    /** Leaves in rounded layers with a soft edge, only into air and only over the columns {@code allow} keeps. */
    private void canopy(int cx, int y0, int cz, double[] radii, String[] leaves, Columns allow) {
        for (int i = 0; i < radii.length; i++) {
            int y = y0 + i;
            int reach = (int) Math.ceil(radii[i] + 1);
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dx = -reach; dx <= reach; dx++) {
                    int x = cx + dx;
                    int z = cz + dz;
                    double d = Math.sqrt(dx * dx + dz * dz) + (Texture.noise(x, y, z, 2) - 0.5) * 1.3;
                    if (d > radii[i] || !allow.test(x, z) || !v.contains(x, y, z) || !v.isAir(x, y, z)) {
                        continue;
                    }
                    v.set(x, y, z, Texture.mix(x, y, z, 2, leaves));
                }
            }
        }
    }

    private void lane(Side side, int[][] cars) {
        for (int[] car : cars) {
            switch (car[1]) {
                case 1 -> car(side, car[0], KERB, true);
                case 2 -> van(side, car[0]);
                case 3 -> bus(side, car[0]);
                default -> car(side, car[0], CAR_PAINT[car[2]], false);
            }
        }
    }

    /** Three wide and five long by the kerb: body with wheels and lights, a glass cabin and a roof in the paint. */
    private void car(Side side, int z0, String paint, boolean taxi) {
        int a = side.x(LANE + 1);
        int c = side.x(LANE + 3);
        int lo = Math.min(a, c);
        int hi = Math.max(a, c);
        boolean south = Math.floorMod(z0, 2) == 0;
        v.fill(lo, GROUND, z0, hi, GROUND, z0 + 4, paint);
        for (int x : new int[]{lo, hi}) {
            v.set(x, GROUND, z0 + 1, BLACK);
            v.set(x, GROUND, z0 + 3, BLACK);
            v.set(x, GROUND, south ? z0 + 4 : z0, "pearlescent_froglight");
            v.set(x, GROUND, south ? z0 : z0 + 4, "red_concrete");
        }
        v.fill(lo, GROUND + 1, z0 + 1, hi, GROUND + 1, z0 + 3, "gray_stained_glass");
        String roof = paint.replace("_concrete", "_carpet");
        v.fill(lo, GROUND + 2, z0 + 1, hi, GROUND + 2, z0 + 3, roof);
        if (taxi) {
            v.set(side.x(LANE + 2), GROUND + 2, z0 + 2, "black_carpet");
        }
    }

    /** Six long: a cab with a windscreen and a white box two high behind it with a red stripe. */
    private void van(Side side, int z0) {
        int lo = Math.min(side.x(LANE + 1), side.x(LANE + 3));
        int hi = Math.max(side.x(LANE + 1), side.x(LANE + 3));
        v.fill(lo, GROUND, z0, hi, GROUND + 2, z0 + 3, PAINT);
        v.fill(lo, GROUND + 1, z0, hi, GROUND + 1, z0 + 3, "red_concrete");
        v.fill(lo, GROUND, z0 + 4, hi, GROUND, z0 + 5, PAINT);
        v.fill(lo, GROUND + 1, z0 + 4, hi, GROUND + 1, z0 + 4, "gray_stained_glass");
        v.fill(lo, GROUND + 2, z0 + 4, hi, GROUND + 2, z0 + 4, "white_carpet");
        for (int x : new int[]{lo, hi}) {
            v.set(x, GROUND, z0 + 1, BLACK);
            v.set(x, GROUND, z0 + 4, BLACK);
            v.set(x, GROUND, z0 + 5, "pearlescent_froglight");
        }
    }

    /** Eleven long at its stop: blue body, a band of windows, a white roof and a lit route board in front. */
    private void bus(Side side, int z0) {
        int lo = Math.min(side.x(LANE + 1), side.x(LANE + 3));
        int hi = Math.max(side.x(LANE + 1), side.x(LANE + 3));
        int z1 = z0 + 10;
        v.fill(lo, GROUND, z0, hi, GROUND, z1, "light_blue_concrete");
        v.fill(lo, GROUND + 1, z0, hi, GROUND + 1, z1, "gray_stained_glass");
        v.fill(lo, GROUND + 2, z0, hi, GROUND + 2, z1, PAINT);
        v.fill(lo, GROUND + 2, z1, hi, GROUND + 2, z1, BLACK);
        v.set(side.x(LANE + 2), GROUND + 2, z1, "ochre_froglight");
        for (int x : new int[]{lo, hi}) {
            for (int z : new int[]{z0 + 1, z0 + 2, z1 - 2}) {
                v.set(x, GROUND, z, BLACK);
            }
            v.set(x, GROUND, z1, "pearlescent_froglight");
        }
        // doors on the kerb side
        int kerb = side.x(LANE + 3);
        v.fill(kerb, GROUND, z1 - 4, kerb, GROUND + 1, z1 - 4, "gray_concrete_powder");
        v.fill(kerb, GROUND, z0 + 4, kerb, GROUND + 1, z0 + 4, "gray_concrete_powder");
    }

    private static boolean reserved(Side side, int z) {
        return side == Side.WEST
                ? z >= BUS_STOP - 3 && z <= BUS_STOP + 8 || z >= KIOSK - 2 && z <= KIOSK + 5
                : z >= CAFE - 1 && z <= CAFE + 12;
    }

    /** Plane trees in bush rings, lamps over the side lane, benches, bins and hydrants on the sidewalk. */
    private void sidewalk(Side side) {
        for (int z = NORTH_FACE + 3; z <= APRON - 2; z++) {
            if (reserved(side, z)) {
                continue;
            }
            int phase = Math.floorMod(z, 12);
            if (phase == 6) {
                plane(side, z);
            } else if (phase == 0) {
                sidewalkLamp(side, z);
                put(side.x(WALK + 1), GROUND + 1, z + 1, Math.floorMod(z, 24) == 0 ? "cauldron" : "red_nether_brick_wall");
            } else if (phase == 2 || phase == 9) {
                bench(side, z);
            }
        }
    }

    /** A plane tree close to the kerb, its crown over the side lane so the awnings behind it stay in view. */
    private void plane(Side side, int z) {
        int x = side.x(WALK + 1);
        int back = side.x(WALK + 2);
        for (int dz = -1; dz <= 1; dz++) {
            v.set(x, GROUND, z + dz, "grass_block");
            v.set(back, GROUND, z + dz, "grass_block");
            v.set(back, GROUND + 1, z + dz, (dz & 1) == 0 ? BUSH : BLOSSOM);
            if (dz != 0) {
                v.set(x, GROUND + 1, z + dz, dz < 0 ? BLOSSOM : BUSH);
            }
        }
        v.fill(x, GROUND + 1, z, x, GROUND + 7, z, "oak_log");
        v.set(x - side.out().dx(), GROUND + 6, z, Blocks.axis("oak_log", 'x'));
        canopy(x, GROUND + 5, z, new double[]{2.0, 2.9, 3.0, 2.4, 1.4}, new String[]{HEDGE, HEDGE, BUSH},
                (cx, cz) -> side.within(cx, LANE + 1, FACE - 3));
    }

    private void sidewalkLamp(Side side, int z) {
        int x = side.x(WALK + 1);
        v.fill(x, GROUND + 1, z, x, GROUND + 6, z, POST);
        put(side.x(WALK), GROUND + 6, z, POST);
        put(side.x(LANE + 3), GROUND + 6, z, POST);
        put(side.x(LANE + 3), GROUND + 5, z, Blocks.hanging("lantern"));
        put(x, GROUND + 7, z, "lantern");
    }

    /** Two seats facing the street with planter ends. */
    private void bench(Side side, int z) {
        int x = side.x(WALK + 1);
        if (!v.isAir(x, GROUND + 1, z) || !v.isAir(x, GROUND + 1, z + 1)) {
            return;
        }
        v.set(x, GROUND + 1, z, Blocks.stairs("spruce_stairs", side.out(), false));
        v.set(x, GROUND + 1, z + 1, Blocks.stairs("spruce_stairs", side.out(), false));
        put(x, GROUND + 1, z - 1, "spruce_trapdoor[facing=north,half=bottom,open=true]");
        put(x, GROUND + 1, z + 2, "spruce_trapdoor[facing=south,half=bottom,open=true]");
    }

    /** A glass shelter with a white roof and a bench, and the stop sign on a pole by the kerb. */
    private void busStop(Side side, int z0) {
        int z1 = z0 + 6;
        int front = side.x(WALK + 1);
        int back = side.x(WALK + 3);
        Facing out = side.out();
        for (int z : new int[]{z0, z1}) {
            v.fill(front, GROUND + 1, z, front, GROUND + 3, z, POST);
            v.fill(back, GROUND + 1, z, back, GROUND + 3, z, POST);
            v.fill(side.x(WALK + 2), GROUND + 2, z, side.x(WALK + 2), GROUND + 3, z,
                    "light_blue_stained_glass_pane");
        }
        v.fill(back, GROUND + 1, z0 + 1, back, GROUND + 3, z1 - 1, "light_blue_stained_glass_pane");
        v.fill(side.x(WALK), GROUND + 4, z0 - 1, back, GROUND + 4, z1 + 1, "smooth_quartz_slab[type=bottom]");
        v.fill(back, GROUND + 4, z0 - 1, back, GROUND + 4, z1 + 1, "smooth_quartz");
        for (int z = z0 + 2; z <= z1 - 2; z++) {
            v.set(side.x(WALK + 2), GROUND + 1, z, Blocks.stairs("spruce_stairs", out, false));
        }
        // a lit advert at the far end
        v.fill(side.x(WALK + 2), GROUND + 1, z1 + 1, back, GROUND + 3, z1 + 1, "pearlescent_froglight");
        v.fill(side.x(WALK + 2), GROUND + 2, z1 + 1, side.x(WALK + 2), GROUND + 2, z1 + 1, "light_blue_concrete");
        int pole = side.x(WALK);
        v.fill(pole, GROUND + 1, z0 - 2, pole, GROUND + 3, z0 - 2, POST);
        v.set(pole, GROUND + 4, z0 - 2, KERB);
        v.set(pole, GROUND + 5, z0 - 2, "light_blue_concrete");
    }

    /** A wooden kiosk with a counter on the street side under a striped roof. */
    private void kiosk(Side side, int z0) {
        int z1 = z0 + 3;
        int a = side.x(WALK + 1);
        int c = side.x(WALK + 3);
        int lo = Math.min(a, c);
        int hi = Math.max(a, c);
        v.fill(lo, GROUND + 1, z0, hi, GROUND + 3, z1, "spruce_planks");
        v.fill(lo, GROUND + 1, z0, lo, GROUND + 3, z0, "stripped_spruce_log");
        v.fill(hi, GROUND + 1, z0, hi, GROUND + 3, z0, "stripped_spruce_log");
        v.fill(lo, GROUND + 1, z1, lo, GROUND + 3, z1, "stripped_spruce_log");
        v.fill(hi, GROUND + 1, z1, hi, GROUND + 3, z1, "stripped_spruce_log");
        v.fill(a, GROUND + 2, z0 + 1, a, GROUND + 3, z1 - 1, Voxels.AIR);
        v.fill(a, GROUND + 1, z0 + 1, a, GROUND + 1, z1 - 1,
                "spruce_trapdoor[facing=" + side.out().opposite().id() + ",half=top,open=false]");
        v.fill(side.x(WALK + 2), GROUND + 2, z0 + 1, side.x(WALK + 2), GROUND + 2, z1 - 1, "barrel[facing=up]");
        for (int z = z0 - 1; z <= z1 + 1; z++) {
            String cloth = Math.floorMod(z, 2) == 0 ? "red_wool" : "white_wool";
            v.fill(side.x(WALK), GROUND + 4, z, c, GROUND + 4, z, cloth);
        }
        v.fill(lo + 1, GROUND + 5, z0, hi - 1, GROUND + 5, z1, "spruce_slab[type=bottom]");
    }

    /** Café tables under parasols in front of a shop, two chairs at each. */
    private void cafe(Side side, int z0) {
        int x = side.x(WALK + 1);
        String[] cloth = {"white_wool", "orange_wool", "white_wool"};
        for (int i = 0; i < 3; i++) {
            int z = z0 + 1 + i * 4;
            v.fill(x, GROUND + 1, z, x, GROUND + 3, z, "spruce_fence");
            put(x, GROUND + 1, z - 1, Blocks.stairs("spruce_stairs", Facing.NORTH, false));
            put(x, GROUND + 1, z + 1, Blocks.stairs("spruce_stairs", Facing.SOUTH, false));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    put(x + dx, GROUND + 4, z + dz, dx == 0 && dz == 0 ? "white_wool"
                            : Math.abs(dx) + Math.abs(dz) == 1 ? cloth[i] : "white_wool");
                }
            }
            put(x, GROUND + 5, z, "white_carpet");
        }
        for (int z = z0; z <= z0 + 12; z += 2) {
            put(side.x(WALK + 3), GROUND + 1, z, "spruce_trapdoor[facing=" + side.out().opposite().id()
                    + ",half=bottom,open=true]");
            put(side.x(WALK + 3), GROUND + 2, z, BUSH);
        }
    }

    // ---------------------------------------------------------------- buildings

    private void plan() {
        for (Side side : Side.values()) {
            int near = side.x(FACE);
            int far = side.x(FACE + DEPTH - 1);
            for (int[] b : side == Side.WEST ? WEST_ROW : EAST_ROW) {
                buildings.add(new Building(Math.min(near, far), b[0], Math.max(near, far), b[1], GROUND, b[2],
                        STYLES[b[3]], side.out().opposite(), b[4]));
            }
        }
        for (int[] b : NORTH_ROW) {
            buildings.add(new Building(b[0], NORTH_FACE - DEPTH + 1, b[1], NORTH_FACE, GROUND, b[2], STYLES[b[3]],
                    Facing.SOUTH, b[4]));
        }
        buildings.add(new Building(Side.WEST.x(FACE - 1), HALL_FRONT, Side.EAST.x(FACE - 1), HALL_BACK, GROUND + 2,
                2, HALL, Facing.NORTH, -1));
    }

    private void mass(Building b) {
        Style s = b.style();
        for (int y = GROUND - 2; y <= b.deck(); y++) {
            for (int z = b.z0(); z <= b.z1(); z++) {
                for (int x = b.x0(); x <= b.x1(); x++) {
                    v.set(x, y, z, y == b.deck() ? Texture.mix(x, y, z, 4, s.roof()) : Texture.mix(x, y, z, 4, s.wall()));
                }
            }
        }
    }

    /** All four faces; a cell whose outside is not air (a neighbour, a podium) stays plain wall. */
    private void decorate(Building b) {
        int width = b.x1() - b.x0() + 1;
        int length = b.z1() - b.z0() + 1;
        face(b, b.x0(), b.z0(), 1, 0, width, Facing.NORTH);
        face(b, b.x0(), b.z1(), 1, 0, width, Facing.SOUTH);
        face(b, b.x0(), b.z0(), 0, 1, length, Facing.WEST);
        face(b, b.x1(), b.z0(), 0, 1, length, Facing.EAST);
    }

    private void face(Building b, int ox, int oz, int ux, int uz, int length, Facing out) {
        Style s = b.style();
        boolean shops = b.shop() >= 0 && out == b.front();
        int off = length % s.bay() / 2;
        for (int u = 0; u < length; u++) {
            int x = ox + ux * u;
            int z = oz + uz * u;
            int m = Math.floorMod(u - off, s.bay());
            int bay = Math.floorDiv(u - off, s.bay());
            boolean pier = u == 0 || u == length - 1 || m == 0;
            for (int y = b.base() + 1; y < b.deck(); y++) {
                if (!v.isAir(x + out.dx(), y, z + out.dz())) {
                    continue;
                }
                Cell c = new Cell(x, y, z, out);
                int row = y - b.base() - 1;
                if (y == b.deck() - 1) {
                    c.at(0, s.trim());
                    c.relief(1, Blocks.stairs(s.stairs(), out.opposite(), true));
                } else if (pier) {
                    c.at(0, s.pier());
                    c.relief(1, s.pier());
                } else if (row < 5 && shops) {
                    shopfront(b, c, row, m, bay, u);
                } else if (row < 2 && u == length / 2 && b.base() == GROUND) {
                    c.at(0, "spruce_door[facing=" + out.id() + ",half=" + (row == 0 ? "lower" : "upper")
                            + ",hinge=left,open=false]");
                } else if (row == 4) {
                    c.at(0, s.trim());
                } else if (row < 4) {
                    storey(b, c, row, m, bay, false);
                } else {
                    storey(b, c, row - 5, m, bay, out == b.front());
                }
            }
        }
        if (shops) {
            bladeSign(b, ox, oz, ux, uz, length, out);
        }
    }

    /** A sign in a shop colour on the pier nearest the middle of the front, from the fascia to under the cornice. */
    private void bladeSign(Building b, int ox, int oz, int ux, int uz, int length, Facing out) {
        Style s = b.style();
        int off = length % s.bay() / 2;
        int pier = -1;
        for (int u = 1; u < length - 1; u++) {
            if (Math.floorMod(u - off, s.bay()) == 0 && (pier < 0 || Math.abs(2 * u - length) < Math.abs(2 * pier - length))) {
                pier = u;
            }
        }
        if (pier < 0) {
            return;
        }
        String cloth = SHOPS[Math.floorMod(b.shop() + 1, SHOPS.length)][0];
        int x = ox + ux * pier + out.dx() * 2;
        int z = oz + uz * pier + out.dz() * 2;
        int y0 = b.base() + 6;
        v.set(x, y0, z, Blocks.slab(s.slab(), true));
        v.fill(x, y0 + 1, z, x, y0 + 5, z, cloth);
        v.set(x, y0 + 3, z, "white_wool");
        v.set(x, y0 + 6, z, Blocks.slab(s.slab(), false));
    }

    /** A wall cell of a facade, with the cells behind it (depth > 0) and in front of it (relief). */
    private final class Cell {
        final int x;
        final int y;
        final int z;
        final Facing out;

        Cell(int x, int y, int z, Facing out) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.out = out;
        }

        void at(int depth, String block) {
            v.set(x - out.dx() * depth, y, z - out.dz() * depth, block);
        }

        void relief(int distance, String block) {
            relief(distance, 0, block);
        }

        void relief(int distance, int dy, String block) {
            put(x + out.dx() * distance, y + dy, z + out.dz() * distance, block);
        }
    }

    /**
     * Ground floor towards the street: recessed display windows and doors, a trim lintel under a striped awning two
     * deep, and a fascia in the shop's colour under a ledge.
     */
    private void shopfront(Building b, Cell c, int row, int m, int bay, int u) {
        Style s = b.style();
        String[] shop = SHOPS[Math.floorMod(b.shop() + bay, SHOPS.length)];
        if (row <= 2) {
            c.at(0, Voxels.AIR);
            boolean door = Math.floorMod(bay, 2) == 0 && m == 1;
            if (door && row < 2) {
                c.at(1, "spruce_door[facing=" + c.out.id() + ",half=" + (row == 0 ? "lower" : "upper")
                        + ",hinge=left,open=false]");
            } else {
                c.at(1, row == 2 ? "white_stained_glass" : "glass");
            }
            c.at(2, row == 2 && m == 2 ? "shroomlight" : "spruce_planks");
            return;
        }
        if (row == 3) {
            c.at(0, s.trim());
            String cloth = (u & 1) == 0 ? shop[0] : "white_wool";
            c.relief(1, cloth);
            c.relief(2, cloth);
            if ((u & 1) == 0) {
                c.relief(2, -1, shop[0]);
            }
            return;
        }
        c.at(0, shop[1]);
        c.relief(1, Blocks.slab(s.slab(), true));
    }

    /**
     * One row {@code q} of a storey: 0 sill, 1 and 2 windows, 3 lintel. Windows are recessed one block over a slab
     * sill; cream walls get shutters, brick walls lintels, white walls a balcony on every second storey of the front.
     */
    private void storey(Building b, Cell c, int r, int m, int bay, boolean front) {
        Style s = b.style();
        int q = Math.floorMod(r, 4);
        int storey = Math.floorDiv(r, 4);
        boolean window = s.window(m);
        if (window && (q == 1 || q == 2)) {
            boolean pale = Texture.noise(bay * 5 + c.x * 3, storey * 7 + c.y / 4, c.z * 3 + c.out.ordinal() * 11, 1) < 0.3;
            c.at(0, Voxels.AIR);
            c.at(1, pale ? "white_stained_glass" : "light_blue_stained_glass");
            c.at(2, BACKING);
            if (s.balconies() && front && (storey & 1) == 1 && q == 1) {
                c.relief(2, GUARD_RAIL);
                if (m == s.windows()[0] || m == s.windows()[s.windows().length - 1]) {
                    c.relief(1, GUARD_RAIL);
                }
            }
        } else if (window && q == 0) {
            if (s.balconies() && front && (storey & 1) == 1) {
                c.relief(1, "smooth_stone_slab[type=top]");
                c.relief(2, "smooth_stone_slab[type=top]");
            } else {
                c.relief(1, Blocks.slab(s.slab(), true));
            }
        } else if (window && q == 3 && s.lintels()) {
            c.relief(1, Blocks.stairs(s.stairs(), c.out.opposite(), true));
        }
        if (s.shutters() && (q == 1 || q == 2) && (m == 1 || m == s.bay() - 1)) {
            c.relief(1, "spruce_trapdoor[facing=" + c.out.id() + ",half=bottom,open=true]");
        }
        if (s == WHITE && q == 3) {
            c.at(0, s.trim());
        }
    }

    /** Parapet in the trim round the deck and one piece of roof plant, picked in turn; the hall gets a garden. */
    private void roof(Building b, int i) {
        Style s = b.style();
        int y = b.deck() + 1;
        for (int x = b.x0(); x <= b.x1(); x++) {
            for (int z = b.z0(); z <= b.z1(); z++) {
                if (x == b.x0() || x == b.x1() || z == b.z0() || z == b.z1()) {
                    v.set(x, y, z, s.trim());
                }
            }
        }
        if (s == HALL) {
            garden(b, y);
            return;
        }
        int cx = (b.x0() + b.x1()) / 2;
        int cz = (b.z0() + b.z1()) / 2;
        switch (i % 4) {
            case 0 -> {
                waterTower(cx - 2, y, cz - 2);
                airUnit(cx + 2, y, cz + 2);
            }
            case 1 -> {
                stairHut(b, cx - 1, y, cz - 1);
                airUnit(cx + 2, y, cz - 3);
                airUnit(cx - 3, y, cz + 3);
            }
            case 2 -> {
                skylight(cx - 1, b.deck(), cz - 2);
                mast(cx + 2, y, cz + 2);
            }
            default -> garden(b, y);
        }
        if (s == BRICK) {
            v.fill(b.x0() + 1, y, b.z1() - 1, b.x0() + 1, y + 2, b.z1() - 1, "bricks");
            v.set(b.x0() + 1, y + 3, b.z1() - 1, "smooth_quartz_slab[type=bottom]");
        }
    }

    private void waterTower(int x, int y, int z) {
        for (int dx : new int[]{0, 2}) {
            for (int dz : new int[]{0, 2}) {
                v.fill(x + dx, y, z + dz, x + dx, y + 2, z + dz, "spruce_fence");
            }
        }
        v.fill(x, y + 3, z, x + 2, y + 5, z + 2, "spruce_planks");
        for (int dx : new int[]{0, 2}) {
            for (int dz : new int[]{0, 2}) {
                v.fill(x + dx, y + 3, z + dz, x + dx, y + 5, z + dz, "stripped_spruce_log");
            }
        }
        v.fill(x, y + 6, z, x + 2, y + 6, z + 2, "spruce_slab[type=bottom]");
        v.set(x + 1, y + 6, z + 1, "spruce_planks");
        v.set(x + 1, y + 7, z + 1, "spruce_slab[type=bottom]");
    }

    private void airUnit(int x, int y, int z) {
        if (!v.isAir(x, y, z) || !v.isAir(x + 1, y, z)) {
            return;
        }
        v.fill(x, y, z, x + 1, y, z, "iron_block");
        v.fill(x, y + 1, z, x + 1, y + 1, z, "iron_trapdoor[facing=north,half=bottom,open=false]");
    }

    private void stairHut(Building b, int x, int y, int z) {
        Style s = b.style();
        v.fill(x, y, z, x + 2, y + 2, z + 2, Texture.mix(x, y, z, 4, s.wall()));
        v.fill(x, y + 3, z, x + 2, y + 3, z + 2, Blocks.slab(s.slab(), false));
        v.set(x + 1, y, z, "iron_door[facing=north,half=lower,hinge=left,open=false]");
        v.set(x + 1, y + 1, z, "iron_door[facing=north,half=upper,hinge=left,open=false]");
    }

    private void skylight(int x, int deck, int z) {
        v.fill(x - 1, deck + 1, z - 1, x + 3, deck + 1, z + 4, "smooth_stone_slab[type=bottom]");
        v.fill(x, deck + 1, z, x + 2, deck + 1, z + 3, "light_blue_stained_glass");
    }

    private void mast(int x, int y, int z) {
        v.fill(x, y, z, x, y + 5, z, GUARD_RAIL);
        v.set(x, y + 6, z, "lightning_rod");
    }

    /** A moss lawn crossed by two paths inside a ring of shrubs, with a bench at the crossing. */
    private void garden(Building b, int y) {
        int cx = (b.x0() + b.x1()) / 2;
        int cz = (b.z0() + b.z1()) / 2;
        for (int x = b.x0() + 1; x <= b.x1() - 1; x++) {
            for (int z = b.z0() + 1; z <= b.z1() - 1; z++) {
                boolean path = x == cx || z == cz;
                boolean ring = x == b.x0() + 1 || x == b.x1() - 1 || z == b.z0() + 1 || z == b.z1() - 1;
                if (ring && !path) {
                    v.set(x, y, z, Texture.mix(x, y, z, 2, BUSH, BUSH, BLOSSOM, HEDGE));
                } else if (!path) {
                    v.set(x, y - 1, z, "moss_block");
                    if (Texture.noise(x, y, z, 1) < 0.18) {
                        v.set(x, y, z, FLOWERS[Math.floorMod(x * 7 + z * 3, FLOWERS.length)]);
                    }
                }
            }
        }
        put(cx + 1, y, cz + 1, "spruce_stairs[facing=west,half=bottom]");
        put(cx - 1, y, cz - 1, "spruce_stairs[facing=east,half=bottom]");
    }

    /** A verge round the blocks: a hedge on the outer edge, grass with flowers, and a small tree every eight steps. */
    private void outskirts() {
        for (int x = X_MIN; x <= X_MAX; x++) {
            for (int z = Z_MIN; z <= Z_MAX; z++) {
                int edge = edge(x, z);
                if (edge > 1 || !PAVING.equals(v.get(x, GROUND, z))) {
                    continue;
                }
                v.set(x, GROUND, z, "grass_block");
                if (edge == 0) {
                    v.set(x, GROUND + 1, z, Texture.mix(x, GROUND + 1, z, 3, HEDGE, HEDGE, BUSH));
                } else if (Texture.noise(x, GROUND, z, 1) < 0.3) {
                    v.set(x, GROUND + 1, z, FLOWERS[Math.floorMod(x * 5 + z * 7, FLOWERS.length)]);
                }
            }
        }
        for (int z = Z_MIN + 4; z <= Z_MAX - 4; z += 8) {
            verge(X_MIN + 1, z);
            verge(X_MAX - 1, z);
        }
        for (int x = X_MIN + 8; x <= X_MAX - 8; x += 8) {
            verge(x, Z_MIN + 1);
            verge(x, Z_MAX - 1);
        }
    }

    private static int edge(int x, int z) {
        return Math.min(Math.min(x - X_MIN, X_MAX - x), Math.min(z - Z_MIN, Z_MAX - z));
    }

    private void verge(int x, int z) {
        v.fill(x, GROUND + 1, z, x, GROUND + 4, z, "oak_log");
        canopy(x, GROUND + 3, z, new double[]{1.4, 2.1, 1.9, 1.0}, new String[]{HEDGE, HEDGE, BUSH},
                (cx, cz) -> edge(cx, cz) <= 2);
    }

    private void hollow(Building b) {
        if (b.x1() - b.x0() < 7 || b.z1() - b.z0() < 7) {
            return;
        }
        v.clear(b.x0() + 3, b.base() + 1, b.z0() + 3, b.x1() - 3, b.deck() - 1, b.z1() - 3);
    }

    // ---------------------------------------------------------------- the two ends

    /** The city hall stands on a podium three high, its front a terrace with planters and a portico on each side. */
    private void podium() {
        int x0 = Side.WEST.x(FACE - 1);
        int x1 = Side.EAST.x(FACE - 1);
        int top = GROUND + 2;
        v.fill(x0, GROUND, END, x1, top, HALL_FRONT - 1, "polished_andesite");
        v.fill(x0, GROUND, END, x1, GROUND, END, "stone_bricks");
        v.fill(x0, top, END, x1, top, HALL_FRONT - 1, "smooth_stone");
        for (int x = x0; x <= x1; x++) {
            // buttresses and planters where nobody runs; the race lane meets a flat face
            boolean lane = x >= KERB_WEST && x <= KERB_EAST;
            if (!lane && Math.floorMod(x, 4) == 0) {
                v.fill(x, GROUND, END - 1, x, top, END - 1, "stone_bricks");
                v.set(x, top + 1, END - 1, "smooth_stone_slab[type=bottom]");
            }
            if (Math.floorMod(x, 4) != 0) {
                v.set(x, top + 1, END, "spruce_planks");
                v.set(x, top + 2, END, Math.floorMod(x, 4) == 2 ? BLOSSOM : BUSH);
            }
        }
        // porticos of quartz columns under an entablature in front of the hall wings
        for (int[] wing : new int[][]{{x0, -10}, {9, x1}}) {
            for (int x = wing[0]; x <= wing[1]; x++) {
                v.fill(x, top + 9, HALL_FRONT - 2, x, top + 9, HALL_FRONT - 1, "smooth_quartz");
                v.set(x, top + 10, HALL_FRONT - 2, "smooth_quartz_slab[type=bottom]");
                if (Math.floorMod(x - wing[0], 3) == 0) {
                    v.fill(x, top + 1, HALL_FRONT - 2, x, top + 8, HALL_FRONT - 2, "quartz_pillar");
                    v.set(x, top + 8, HALL_FRONT - 2, "chiseled_quartz_block");
                }
            }
        }
    }

    /**
     * The tower in the middle of the hall: white stone with quartz piers, a doorway on the podium, tall windows, the
     * black signal plate with its lens and yellow bars, a cornice and a copper hip roof with a gilded finial.
     */
    private void tower() {
        int shaft = PLATE_TOP + 2;
        int z0 = END;
        int z1 = END + 8;
        for (int y = GROUND; y <= shaft; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = -8; x <= 7; x++) {
                    v.set(x, y, z, Texture.mix(x, y, z, 4, "calcite", "calcite", "quartz_bricks"));
                }
            }
        }
        for (int x : new int[]{-8, 7}) {
            v.fill(x, GROUND + 3, z0 - 1, x, shaft, z0 - 1, "quartz_pillar");
            v.fill(x, GROUND, z0, x, shaft, z0, "quartz_pillar");
            v.fill(x, GROUND, z1, x, shaft, z1, "quartz_pillar");
        }
        // doorway, flush with the face because the apron runs right up to it
        v.fill(-2, GROUND, z0, 1, GROUND + 1, z0, "spruce_planks");
        for (int x = -2; x <= 1; x++) {
            v.set(x, GROUND, z0, "spruce_door[facing=north,half=lower,hinge=" + (x < 0 ? "left" : "right") + ",open=false]");
            v.set(x, GROUND + 1, z0, "spruce_door[facing=north,half=upper,hinge=" + (x < 0 ? "left" : "right") + ",open=false]");
        }
        v.fill(-2, GROUND + 2, z0, 1, GROUND + 3, z0, "light_blue_stained_glass");
        v.fill(-3, GROUND, z0, -3, GROUND + 4, z0, "quartz_pillar");
        v.fill(2, GROUND, z0, 2, GROUND + 4, z0, "quartz_pillar");
        v.fill(-3, GROUND + 5, z0, 2, GROUND + 5, z0, "chiseled_quartz_block");
        // tall windows in two tiers, set back one block, between string courses
        for (int[] tier : new int[][]{{GROUND + 8, GROUND + 14}, {GROUND + 19, GROUND + 26}}) {
            for (int x : new int[]{-6, -5, -1, 0, 4, 5}) {
                v.fill(x, tier[0], z0, x, tier[1], z0, Voxels.AIR);
                v.fill(x, tier[0], z0 + 1, x, tier[1], z0 + 1, "light_blue_stained_glass");
                v.set(x, tier[0] - 1, z0 - 1, "smooth_quartz_slab[type=top]");
            }
            v.fill(-7, tier[1] + 2, z0 - 1, 6, tier[1] + 2, z0 - 1, "smooth_quartz_slab[type=top]");
        }
        towerSides(z0, z1, shaft);
        // the plate, its lens and the yellow bars
        v.fill(-7, PLATE_BOTTOM, LENS_Z, 6, PLATE_TOP, LENS_Z, BLACK);
        for (int x = -7; x <= 6; x++) {
            for (int y = PLATE_BOTTOM; y <= PLATE_TOP; y++) {
                double r = Math.hypot(x + 0.5, y + 0.5 - LENS_Y);
                if (r <= LENS_RADIUS) {
                    v.set(x, y, LENS_Z, LIME);
                    markers.add(marker("light", x, y, LENS_Z, 0.0f));
                } else if (r <= RIM_RADIUS) {
                    v.set(x, y, LENS_Z, "light_gray_concrete");
                }
            }
        }
        v.fill(-7, PLATE_BOTTOM - 1, LENS_Z, 6, PLATE_BOTTOM - 1, LENS_Z, KERB);
        v.fill(-7, PLATE_TOP + 1, LENS_Z, 6, PLATE_TOP + 1, LENS_Z, KERB);
        // cornice round the top of the shaft, then the hip roof
        for (int x = -9; x <= 8; x++) {
            put(x, shaft, z0 - 1, Blocks.stairs("quartz_stairs", Facing.SOUTH, true));
            put(x, shaft, z1 + 1, Blocks.stairs("quartz_stairs", Facing.NORTH, true));
        }
        for (int z = z0; z <= z1; z++) {
            put(-9, shaft, z, Blocks.stairs("quartz_stairs", Facing.EAST, true));
            put(8, shaft, z, Blocks.stairs("quartz_stairs", Facing.WEST, true));
        }
        for (int i = 0; -8 + i <= 7 - i && z0 + i <= z1 - i; i++) {
            int y = shaft + 1 + i;
            for (int x = -8 + i; x <= 7 - i; x++) {
                for (int z = z0 + i; z <= z1 - i; z++) {
                    Facing up = x == -8 + i ? Facing.EAST : x == 7 - i ? Facing.WEST
                            : z == z0 + i ? Facing.SOUTH : z == z1 - i ? Facing.NORTH : null;
                    v.set(x, y, z, up == null ? "oxidized_cut_copper" : Blocks.stairs("oxidized_cut_copper_stairs", up, false));
                }
            }
        }
        int peak = shaft + 6;
        v.fill(-1, peak, END + 4, 0, peak, END + 4, "gold_block");
        v.fill(-1, peak + 1, END + 4, -1, peak + 3, END + 4, GUARD_RAIL);
        v.set(-1, peak + 4, END + 4, "lightning_rod");
    }

    /**
     * The sides and back of the tower: a pier in the middle of each face, string courses at the hall roof and at the
     * foot of the plate, and pairs of tall windows set back between the piers.
     */
    private void towerSides(int z0, int z1, int shaft) {
        int[] courses = {GROUND + 16, PLATE_BOTTOM - 1};
        for (int x : new int[]{-8, 7}) {
            Facing out = x < 0 ? Facing.WEST : Facing.EAST;
            int ox = x + out.dx();
            v.fill(ox, GROUND + 3, (z0 + z1) / 2, ox, shaft - 1, (z0 + z1) / 2, "quartz_pillar");
            for (int y : courses) {
                for (int z = z0; z <= z1; z++) {
                    put(ox, y, z, "smooth_quartz_slab[type=top]");
                }
            }
            for (int[] band : new int[][]{{GROUND + 18, GROUND + 26}, {PLATE_BOTTOM + 1, PLATE_TOP - 1}}) {
                for (int z : new int[]{z0 + 2, z1 - 2}) {
                    v.fill(x, band[0], z, x, band[1], z, Voxels.AIR);
                    v.fill(x - out.dx(), band[0], z, x - out.dx(), band[1], z, "light_blue_stained_glass");
                    put(ox, band[0] - 1, z, "smooth_quartz_slab[type=top]");
                }
            }
        }
        int oz = z1 + 1;
        v.fill(-1, GROUND + 17, oz, 0, shaft - 1, oz, "quartz_pillar");
        for (int y : courses) {
            for (int x = -8; x <= 7; x++) {
                put(x, y, oz, "smooth_quartz_slab[type=top]");
            }
        }
        for (int[] band : new int[][]{{GROUND + 18, GROUND + 26}, {PLATE_BOTTOM + 1, PLATE_TOP - 1}}) {
            for (int x : new int[]{-5, -4, 3, 4}) {
                v.fill(x, band[0], z1, x, band[1], z1, Voxels.AIR);
                v.fill(x, band[0], z1 - 1, x, band[1], z1 - 1, "light_blue_stained_glass");
            }
        }
    }

    /**
     * Behind the start: a grandstand across the race lane and both medians. Its front wall is two high under a
     * striped band, so nothing behind the grid can be climbed; three tiers of yellow and white seats rise to a back
     * wall under a roof on posts, with flags and a dark board on top.
     */
    private void grandstand() {
        int x0 = Side.WEST.x(MEDIAN);
        int x1 = Side.EAST.x(MEDIAN);
        v.fill(x0, GROUND, BACK, x1, GROUND + 1, BACK, RIM);
        for (int x = x0; x <= x1; x++) {
            v.set(x, GROUND + 1, BACK, Math.floorMod(x, 4) < 2 ? KERB : BLACK);
            v.set(x, GROUND + 2, BACK, "smooth_stone_slab[type=bottom]");
        }
        for (int i = 0; i < 3; i++) {
            int z = BACK - 1 - i;
            v.fill(x0, GROUND, z, x1, GROUND + 1 + i, z, "polished_andesite");
            for (int x = x0 + 1; x < x1; x++) {
                boolean aisle = x == -1 || x == 0;
                String seat = aisle ? "polished_andesite_stairs"
                        : Math.floorMod(x, 4) < 2 ? "bamboo_stairs" : "quartz_stairs";
                v.set(x, GROUND + 2 + i, z, Blocks.stairs(seat, Facing.NORTH, false));
            }
        }
        int roof = GROUND + 9;
        v.fill(x0, GROUND, STAND_BACK, x1, roof, STAND_BACK, "smooth_quartz");
        v.fill(x0, GROUND + 4, STAND_BACK, x1, GROUND + 4, STAND_BACK, "polished_andesite");
        for (int x : new int[]{x0, x1}) {
            v.fill(x, GROUND, STAND_BACK, x, roof - 1, BACK - 1, "smooth_quartz");
            v.fill(x, GROUND + 2, BACK, x, roof - 1, BACK, STEEL);
        }
        for (int x : new int[]{-5, 4}) {
            v.set(x, GROUND + 2, BACK, RIM);
            v.fill(x, GROUND + 3, BACK, x, roof - 1, BACK, GUARD_RAIL);
        }
        v.fill(x0, roof, STAND_BACK, x1, roof, BACK, "smooth_quartz_slab[type=top]");
        for (int x = x0; x <= x1; x++) {
            v.set(x, roof, BACK, Math.floorMod(x, 4) < 2 ? KERB : BLACK);
            v.set(x, roof - 1, BACK, Blocks.stairs("polished_deepslate_stairs", Facing.NORTH, true));
        }
        for (int x : new int[]{-5, 4}) {
            v.set(x, roof - 1, BACK, GUARD_RAIL);
        }
        // board over the roof, flags on the corners
        v.fill(-5, roof + 1, STAND_BACK, 4, roof + 5, STAND_BACK, KERB);
        v.fill(-4, roof + 2, STAND_BACK, 3, roof + 4, STAND_BACK, BLACK);
        for (int x = -3; x <= 2; x++) {
            v.set(x, roof + 3, STAND_BACK, (x & 1) == 0 ? "ochre_froglight" : BLACK);
        }
        for (int x : new int[]{x0, x1}) {
            v.fill(x, roof + 1, BACK, x, roof + 7, BACK, POST);
            int dir = x == x0 ? 1 : -1;
            for (int k = 1; k <= 3; k++) {
                v.set(x + dir * k, roof + 6, BACK, "yellow_wool");
                v.set(x + dir * k, roof + 5, BACK, k == 3 ? "yellow_wool" : "black_wool");
            }
        }
    }

    // ---------------------------------------------------------------- finishing

    /** Asphalt patches, paving tiles with a darker kerb edge; the painted blocks keep their colour. */
    private void texture() {
        v.retexture(PAVING, (x, y, z) -> {
            for (Facing f : Facing.values()) {
                int nx = x + f.dx();
                int nz = z + f.dz();
                if (v.contains(nx, y, nz) && v.isAir(nx, y, nz)) {
                    return CURB;
                }
            }
            return Texture.mix(x, y, z, 3, "smooth_stone", "smooth_stone", "polished_diorite", "calcite");
        });
        v.retexture(ASPHALT, (x, y, z) -> Texture.mix(x, y, z, 5, ASPHALT, ASPHALT, ASPHALT, "gray_concrete_powder"));
    }

    /** Twelve spawns in two rows of six behind the start line, each on a white pad. */
    private void grid() {
        for (int row = 0; row < 2; row++) {
            for (int x = -5; x <= 5; x += 2) {
                v.set(x, GROUND - 1, START - 4 - 2 * row, PAINT);
                markers.add(marker("spawn", x, GROUND, START - 4 - 2 * row, 0.0f));
            }
        }
    }

    /** Checkpoints, finish and the plane and fall height of each; the planes span the whole street. */
    private void poses() {
        int[] stops = {CHECKPOINTS[0], CHECKPOINTS[1], FINISH};
        for (int i = 0; i < stops.length; i++) {
            markers.add(marker(i < stops.length - 1 ? "checkpoint" : "finish", 0, GROUND, stops[i], 0.0f));
        }
        for (int stop : stops) {
            markers.add(new Marker("plane", KERB_WEST, GROUND - 3, stop + 0.5, 0.0f));
            markers.add(new Marker("plane", KERB_EAST + 1, TOP, stop + 0.5, 0.0f));
        }
        for (int i = 0; i < stops.length; i++) {
            markers.add(marker("kill", 0, GROUND - 3, stops[i], 0.0f));
        }
    }

    private void put(int x, int y, int z, String block) {
        if (v.contains(x, y, z) && v.isAir(x, y, z)) {
            v.set(x, y, z, block);
        }
    }

    private static Marker marker(String kind, int x, int y, int z, float yaw) {
        return new Marker(kind, x + 0.5, y, z + 0.5, yaw);
    }
}
