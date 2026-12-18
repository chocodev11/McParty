package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Shooting Range stand-in in an abandoned mine that has gone green, the cavern "Hầm Mỏ": a timber gallery on piles
 * stands out of the south wall five blocks over an underground lake and faces north into a closed dome of stone, tuff
 * and deepslate. Moss and grass cover the valley floor, azalea trees stand on the banks and in the lake, glow berries
 * hang from the roof and three waterfalls feed the lake through short streams; cartwheel chandeliers and lit adits
 * keep the mine's own light, and three shafts let in a little daylight (the main one off-centre over the lake, under a
 * headframe and its winding shed).
 * The nine pens are no grid: two rock stacks rise out of the lake close to the gallery (13 to 15), an islet pair
 * lies in the middle (18 to 20), a grassy islet with a stand of trees, a rocky one and a mound lie far out (24 to 26)
 * and two terraced banks stand level with the gallery (24 to 25). They differ in size (19 to 33 cells), shape and
 * height (42 to 45); stacks, islets and banks have no fence on the sides the shooters look at, only a drop or the lake,
 * so a body is as open to an arrow as a head.
 * Behind them two trestle tracks (32 and 38) run into timber-framed drifts with parked ore carts, a lift tower stands
 * in the gap of the far one and a stepped incline joins the two. Bat lanes cross the air over the lake at 9 and 21 to 29.
 * Framed adits with their own hopper carts and lanterns are cut into the cavern walls.
 * The deck sits only five blocks over the water and its three rows climb one step each, so the pens that lie low are
 * far enough out to be seen over the front rail, and nothing is more than about forty blocks from the marks.
 * The gallery stands off-centre in the south wall (x -12 to 12, 25 wide around the axis 0.5).
 *
 * <p>Markers: {@code spawn} are the twelve firing marks, listed from the axis x = 0.5 outwards so that a small party
 * stands mirrored in the middle. {@code target} is a pen spot (the middle of a 3x3 patch of its bed), {@code rail_start}
 * and {@code rail_end} pair up by order (swimmers in the lake, minecart walkers on the decks, bats in
 * the air), {@code golden} is the middle of a straight run along its yaw on the near plank of a trestle deck,
 * {@code pickup} is a lit power-up pad on the middle gallery row behind every other mark.
 */
public final class ShootingRangeMine {

    public static final String ID = "shooting_range@mine";
    public static final String TEMPLATE = "shooting_range_mine";

    /** Walking level of the lake shore; the lake surface lies at this height too. */
    static final int GROUND = 40;
    /** Walking level of the firing gallery: low, so every pen is seen over its own fence. */
    static final int DECK = GROUND + 5;
    /** Gallery cells: 25 wide around x = 0.5 and three deep behind the front rail. Depth into the cavern is -z. */
    static final int LEFT = -12;
    static final int RIGHT = 12;
    static final int BACK = 2;

    private static final int MIN_X = -46;
    private static final int MAX_X = 47;
    private static final int MIN_Y = GROUND - 14;
    private static final int MAX_Y = GROUND + 66;
    private static final int MIN_Z = -68;
    private static final int MAX_Z = 20;

    /** Centre and half widths of the cavern at its floor; its walls are the superellipse of exponent three. */
    private static final double CX = 0.5;
    private static final double CZ = -21.5;
    private static final double HALF_X = 28.0;
    private static final double HALF_Z = 27.0;
    /** Height of the dome above the floor, and the metric under which rock still surrounds the cavern. */
    private static final double DOME = 32.0;
    private static final double SHELL = 1.9;

    private static final double LAKE_X = 0.5;
    private static final double LAKE_Z = -15.5;
    private static final double LAKE_RX = 15.0;
    private static final double LAKE_RZ = 18.0;

    /** Close to the front rail, so a downward shot clears it. */
    private static final double MARK_Z = 0.05;
    /** Power-up pads sit one row behind every other mark: no mark is much more than two blocks from one. */
    private static final double[] PICKUPS = {-8.5, -2.5, 3.5, 9.5};
    private static final double PAD_Z = 1.5;

    /** The lift tower stands in the gap of the far track. */
    private static final int TOWER_ROW = -38;

    /** Main shaft (x, z, radius, salt, first height above the floor) and two small ones. */
    private static final double[][] SHAFTS = {{8.5, -24.0, 7.0, 0, 14}, {-23.0, -44.0, 3.5, 1, 22},
            {25.0, -9.0, 3.0, 2, 22}};

    /** Placeholder that {@link #texture} replaces once everything is built. */
    private static final String ROCK = "bedrock";
    private static final String ROCK_STATE = "minecraft:" + ROCK;
    private static final String WATER = "water";
    private static final String PLANKS = "spruce_planks";
    private static final String DARK_PLANKS = "dark_oak_planks";
    private static final String LOG = "dark_oak_log";
    private static final String BEAM = "stripped_dark_oak_log";
    private static final String FENCE = "spruce_fence";
    private static final String DARK_FENCE = "dark_oak_fence";
    private static final String LANTERN = "lantern";
    private static final String BARREL = "barrel[facing=up]";
    private static final String CHAIN = Blocks.axis("iron_chain", 'y');
    private static final String BRICKS = "stone_bricks";
    private static final String CART = "hopper[facing=down]";
    private static final String LEAVES = "azalea_leaves[persistent=true]";
    private static final String BLOOM = "flowering_azalea_leaves[persistent=true]";
    private static final String FALLING = "water[level=8]";
    private static final int TUNNEL = Integer.MIN_VALUE;

    /** ISLE stands in the water on all sides; SHELF is cut into a bank and is fenced only on the {@code closed} sides. */
    private enum Kind { ISLE, SHELF }

    /**
     * A pen drawn as rows of cells, north first, from {@code (x0, z0)}: {@code #} is bed, {@code o} a boulder, {@code p} a
     * lamp post, {@code T} a tree trunk, {@code .} is not the pen. {@code rise} is the walking level above
     * {@link #GROUND}. A shelf is fenced on the sides named in {@code closed} (letters N, E, S, W, the side of the pen
     * the fence stands on); its other sides end in a drop of five blocks or more, as does an islet in the water.
     */
    private record Pen(int x0, int z0, int rise, Kind kind, String closed, String... rows) {

        int y() {
            return GROUND + rise;
        }

        private char at(int x, int z) {
            int row = z - z0;
            int col = x - x0;
            if (row < 0 || row >= rows.length || col < 0 || col >= rows[row].length()) {
                return '.';
            }
            return rows[row].charAt(col);
        }

        boolean inside(int x, int z) {
            return at(x, z) != '.';
        }

        boolean bed(int x, int z) {
            return at(x, z) == '#';
        }

        int width() {
            int width = 0;
            for (String row : rows) {
                width = Math.max(width, row.length());
            }
            return width;
        }

        /** The bed cells with a bed all round them that lie closest to the middle of the bed: where the spot goes. */
        double[] spot() {
            double cx = 0;
            double cz = 0;
            int n = 0;
            for (int z = z0; z < z0 + rows.length; z++) {
                for (int x = x0; x < x0 + width(); x++) {
                    if (bed(x, z)) {
                        cx += x + 0.5;
                        cz += z + 0.5;
                        n++;
                    }
                }
            }
            cx /= n;
            cz /= n;
            double best = Double.MAX_VALUE;
            double[] spot = null;
            for (int z = z0; z < z0 + rows.length; z++) {
                for (int x = x0; x < x0 + width(); x++) {
                    if (!open3x3(x, z)) {
                        continue;
                    }
                    double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                    if (d < best) {
                        best = d;
                        spot = new double[]{x + 0.5, z + 0.5};
                    }
                }
            }
            return spot;
        }

        private boolean open3x3(int x, int z) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (!bed(x + dx, z + dz)) {
                        return false;
                    }
                }
            }
            return true;
        }

        double x() {
            return spot()[0];
        }

        double z() {
            return spot()[1];
        }
    }

    /**
     * A plank deck 3 wide on trestles with a rail in its middle row; {@code west} and {@code east} are where the deck
     * ends or {@link #TUNNEL} for a run into the cavern wall, {@code from} and {@code to} bound the walk.
     */
    private record Track(int row, int rise, int west, int east, double from, double to) {

        int y() {
            return GROUND + rise;
        }
    }

    /** From the lake outwards by depth; each level sits where the lines of the marks need it, see the class comment. */
    private static final List<Pen> PENS = List.of(
            new Pen(-12, -13, 3, Kind.ISLE, "",
                    ".####.",
                    "######",
                    "######",
                    ".#####",
                    "..###."),
            new Pen(7, -12, 4, Kind.ISLE, "",
                    "..##.",
                    ".####",
                    "#####",
                    "#####",
                    ".###."),
            new Pen(-8, -21, 2, Kind.ISLE, "",
                    ".####.",
                    "######",
                    "##o###",
                    "######",
                    ".####."),
            new Pen(4, -22, 3, Kind.ISLE, "",
                    "..###.",
                    ".#####",
                    "######",
                    "#####o",
                    ".#####",
                    "..###."),
            new Pen(-14, -26, 3, Kind.ISLE, "",
                    ".###..",
                    "####o.",
                    "######",
                    "######",
                    ".#####",
                    "..###."),
            new Pen(-5, -28, 4, Kind.ISLE, "",
                    ".####.",
                    "######",
                    "######",
                    "######",
                    ".####.",
                    "..##.."),
            new Pen(11, -24, 2, Kind.ISLE, "",
                    ".####.",
                    "#o####",
                    "#####.",
                    "######",
                    "#####.",
                    ".###.."),
            new Pen(-23, -17, 5, Kind.SHELF, "WN",
                    "######.",
                    "######.",
                    "#######",
                    "..#####",
                    "..#####",
                    "...###."),
            new Pen(18, -18, 4, Kind.SHELF, "EN",
                    ".#####",
                    "######",
                    "######",
                    "#####.",
                    "###p..",
                    "###..."));

    private static final List<Track> TRACKS = List.of(
            new Track(-32, 3, TUNNEL, TUNNEL, -17.5, 18.5),
            new Track(TOWER_ROW, 6, TUNNEL, -4, -15.5, -6.5),
            new Track(TOWER_ROW, 6, 4, TUNNEL, 7.5, 16.5));

    /** Ore carts left standing out of the walkers' reach, by row * 10 + rise of the track: their west x. */
    private static final Map<Integer, int[]> PARKED = Map.of(-32 * 10 + 3, new int[]{-26, -22, 21, 25},
            TOWER_ROW * 10 + 6, new int[]{-21, -19, 19, 22});

    /** Stalactites that carry a chain and a lantern, as x, z. */
    private static final int[][] CHANDELIERS = {{-10, -4}, {12, -6}, {-18, -16}, {18, -18}, {0, -22}, {-6, -34},
            {8, -33}, {-16, -36}, {18, -38}, {0, -46}};

    /** Cartwheel chandeliers as x, z, height above the floor. */
    private static final int[][] WHEELS = {{-10, -7, 15}, {11, -8, 15}, {-19, -18, 17}, {20, -18, 17}, {1, -20, 16},
            {-14, -29, 15}, {15, -29, 15}, {-22, -39, 16}, {22, -40, 16}};

    /** Adits in the cavern walls as x, z of a cavern cell in front of them, the direction into the cavern and height. */
    private static final int[][] ADITS = {{-15, -42, 0, 1, 7}, {14, -42, 0, 1, 12}, {-22, -24, 1, 0, 10},
            {22, -14, -1, 0, 8}};

    /** Basins under the waterfalls as x, z and the two radii; the streams join them to the lake as x, z, x, z, half width. */
    private static final double[][] POOLS = {{-8, -46.5, 5.0, 3.8}, {23, -26, 5.5, 4.0}, {-22, -30, 5.0, 3.6}};
    private static final double[][] STREAMS = {{-8, -43, -6, -37, 1.7}, {-6, -37, -2, -33.5, 1.7},
            {19, -28, 14, -30, 1.7}, {14, -30, 9, -30.5, 1.7}, {-19, -31.5, -14, -31, 1.6}, {-14, -31, -9, -30, 1.6}};

    /** Waterfalls as x, z of a cavern cell in front of the wall, the direction into the cavern, height and width. */
    private static final int[][] FALLS = {{-9, -43, 0, 1, GROUND + 14, 3}, {24, -26, -1, 0, GROUND + 9, 2},
            {-24, -29, 1, 0, GROUND + 8, 2}};

    /** Trees as x, z of the trunk (north-west block of a thick one), trunk height, canopy radius, thick, salt. */
    private static final int[][] TREES = {{-26, -16, 9, 5, 0, 3}, {26, -17, 9, 5, 0, 4}, {-19, -22, 10, 4, 0, 5}};

    private ShootingRangeMine() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(MIN_X, MIN_Y, MIN_Z, MAX_X, MAX_Y, MAX_Z);
        int[][] floor = floorMap();
        Set<Long> beds = bedCells();
        cavern(v, floor);
        soil(v, floor, beds);
        roof(v);
        stalactites(v);
        stalagmites(v, floor);
        gallery(v);
        for (Pen pen : PENS) {
            clearAbove(v, pen);
        }
        for (Pen pen : PENS) {
            pen(v, pen);
        }
        for (Track track : TRACKS) {
            trestle(v, track);
        }
        tower(v);
        incline(v);
        for (int[] spot : WHEELS) {
            wheel(v, spot[0], spot[1], GROUND + spot[2], 3);
        }
        for (int dir : new int[]{-1, 1}) {
            yard(v, dir);
        }
        exit(v, TRACKS.get(0), 1);
        exit(v, TRACKS.get(1), -1);
        for (int[] at : ADITS) {
            adit(v, at[0], at[1], at[2], at[3], GROUND + at[4]);
        }
        headframe(v);
        for (int[] fall : FALLS) {
            waterfall(v, fall[0], fall[1], fall[2], fall[3], fall[4], fall[5]);
        }
        for (int[] tree : TREES) {
            tree(v, floor, tree);
        }
        caveVines(v);
        lichen(v);
        clingingVines(v);
        scatter(v, beds);
        hollow(v);
        texture(v);
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, DECK + 1, 1.5, 180.0f, 0.0f,
                -32, GROUND - 6, -52, 33, DECK + 22, BACK);
        return new GreyboxMap(ID, "Hầm Mỏ", arena, v, markers());
    }

    private static double noise(int x, int y, int z, int size, int salt) {
        return Texture.noise(x + salt * 7919, y + salt * 104729, z - salt * 15485, size);
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    /** Distance from the cavern axis in cavern radii, with the outline broken up by two scales of noise. */
    private static double radius(int x, int y, int z) {
        double u = Math.abs(x + 0.5 - CX) / HALF_X;
        double w = Math.abs(z + 0.5 - CZ) / HALF_Z;
        double r = Math.cbrt(u * u * u + w * w * w);
        return r + 0.10 * (2 * noise(x, y, z, 19, 11) - 1) + 0.05 * (2 * noise(x, y, z, 8, 12) - 1);
    }

    /** Under 1 inside the cavern, under {@link #SHELL} inside the rock around it; the rock tapers below the floor. */
    private static double metric(int x, int y, int z) {
        double rise = Math.max(0, y - GROUND) / DOME;
        double sink = Math.max(0, GROUND - 4 - y) / 11.0;
        return Math.pow(Math.max(radius(x, y, z), 0.0), 2.6) + rise * rise * rise + sink * sink * sink;
    }

    /** Last column of the cavern when walking from the axis in direction {@code dir}. */
    private static int edge(int y, int z, int dir) {
        int x = 0;
        while (metric(x + dir, y, z) < 1.0) {
            x += dir;
        }
        return x;
    }

    /** Top solid block of the cavern floor in every column of the build box. */
    private static int[][] floorMap() {
        int[][] floor = new int[MAX_X - MIN_X + 1][MAX_Z - MIN_Z + 1];
        for (int x = MIN_X; x <= MAX_X; x++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                double r = radius(x, GROUND, z);
                int talus = (int) Math.min(14, Math.pow(Math.max(0, (r - 0.74) / 0.26), 1.4) * 11);
                int top = GROUND - 1 + talus + (int) (noise(x, 3, z, 5, 1) * 2.5);
                double s = Math.hypot((x + 0.5 - LAKE_X) / LAKE_RX, (z + 0.5 - LAKE_Z) / LAKE_RZ)
                        + 0.13 * (2 * noise(x, 9, z, 9, 2) - 1);
                if (s < 1.0 && talus < 3) {
                    top = GROUND - 2 - (int) (Math.min(1.0, (1.0 - s) / 0.3) * 3.2);
                }
                floor[x - MIN_X][z - MIN_Z] = top;
            }
        }
        for (double[] pool : POOLS) {
            carve(floor, pool[0], pool[1], pool[2], pool[3]);
        }
        for (double[] stream : STREAMS) {
            int steps = (int) Math.ceil(Math.hypot(stream[2] - stream[0], stream[3] - stream[1]) * 2);
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                carve(floor, stream[0] + (stream[2] - stream[0]) * t, stream[1] + (stream[3] - stream[1]) * t,
                        stream[4], stream[4]);
            }
        }
        for (int dir : new int[]{-1, 1}) {
            int e = edge(DECK, -5, dir);
            mesa(floor, Math.min(e, e - dir * 9), Math.max(e, e - dir * 9), -8, -3, DECK - 2, 1.7);
        }
        for (Pen pen : PENS) {
            shapeAround(floor, pen);
        }
        for (Pen pen : PENS) {
            shapeBed(floor, pen);
        }
        return floor;
    }

    /** Sinks the floor to a bed of water under the ellipse, two blocks deeper in the middle. */
    private static void carve(int[][] floor, double cx, double cz, double rx, double rz) {
        for (int x = (int) Math.floor(cx - rx - 2); x <= cx + rx + 2; x++) {
            for (int z = (int) Math.floor(cz - rz - 2); z <= cz + rz + 2; z++) {
                if (x < MIN_X || x > MAX_X || z < MIN_Z || z > MAX_Z) {
                    continue;
                }
                double s = Math.hypot((x + 0.5 - cx) / rx, (z + 0.5 - cz) / rz) + 0.14 * (2 * noise(x, 7, z, 7, 61) - 1);
                if (s < 1.0) {
                    int bed = GROUND - 3 - (int) (Math.min(1.0, (1.0 - s) / 0.35) * 2.0);
                    floor[x - MIN_X][z - MIN_Z] = Math.min(floor[x - MIN_X][z - MIN_Z], bed);
                }
            }
        }
    }

    /** Flat ground over the given block rectangle, with a rough skirt of rock down to the floor around it. */
    private static void mesa(int[][] floor, int x0, int x1, int z0, int z1, int top, double slope) {
        for (int x = Math.max(MIN_X, x0 - 10); x <= Math.min(MAX_X, x1 + 10); x++) {
            for (int z = Math.max(MIN_Z, z0 - 10); z <= Math.min(MAX_Z, z1 + 10); z++) {
                int dx = Math.max(Math.max(x0 - x, x - x1), 0);
                int dz = Math.max(Math.max(z0 - z, z - z1), 0);
                double d = Math.hypot(dx, dz);
                int at = floor[x - MIN_X][z - MIN_Z];
                if (d == 0) {
                    floor[x - MIN_X][z - MIN_Z] = top;
                    continue;
                }
                int skirt = top - (int) (d * slope + 1.8 * noise(x, 0, z, 4, 3));
                if (skirt > at) {
                    floor[x - MIN_X][z - MIN_Z] = skirt;
                }
            }
        }
    }

    /** The cells of a pen's rim: the ring a shelf's fence stands on, only on its closed sides. */
    private static Set<Long> rim(Pen pen) {
        Set<Long> rim = new HashSet<>();
        if (pen.kind() != Kind.SHELF) {
            return rim;
        }
        String closed = pen.closed();
        int x1 = pen.x0() + pen.width();
        int z1 = pen.z0() + pen.rows().length;
        for (int z = pen.z0() - 1; z <= z1; z++) {
            for (int x = pen.x0() - 1; x <= x1; x++) {
                if (pen.inside(x, z)) {
                    continue;
                }
                if (pen.inside(x, z - 1) && closed.contains("S") || pen.inside(x, z + 1) && closed.contains("N")
                        || pen.inside(x - 1, z) && closed.contains("E") || pen.inside(x + 1, z) && closed.contains("W")) {
                    rim.add(key(x, z));
                }
            }
        }
        // a corner cell touching the pen only by its corner joins the rim beside it
        Set<Long> corners = new HashSet<>();
        for (int z = pen.z0() - 1; z <= z1; z++) {
            for (int x = pen.x0() - 1; x <= x1; x++) {
                boolean touching = pen.inside(x, z - 1) || pen.inside(x, z + 1) || pen.inside(x - 1, z) || pen.inside(x + 1, z);
                boolean diagonal = pen.inside(x - 1, z - 1) || pen.inside(x + 1, z - 1) || pen.inside(x - 1, z + 1)
                        || pen.inside(x + 1, z + 1);
                if (pen.inside(x, z) || touching || !diagonal || rim.contains(key(x, z))) {
                    continue;
                }
                if (rim.contains(key(x - 1, z)) || rim.contains(key(x + 1, z)) || rim.contains(key(x, z - 1))
                        || rim.contains(key(x, z + 1))) {
                    corners.add(key(x, z));
                }
            }
        }
        rim.addAll(corners);
        return rim;
    }

    /** Interior and rim cells of every pen: where the soil is always green. */
    private static Set<Long> bedCells() {
        Set<Long> beds = new HashSet<>();
        for (Pen pen : PENS) {
            for (int z = pen.z0() - 1; z <= pen.z0() + pen.rows().length; z++) {
                for (int x = pen.x0() - 1; x <= pen.x0() + pen.width(); x++) {
                    if (pen.inside(x, z)) {
                        beds.add(key(x, z));
                    }
                }
            }
            beds.addAll(rim(pen));
        }
        return beds;
    }

    /** Whether a column lies within {@code distance} blocks of a pen: no vines or lily pads there, which a mob could cross. */
    private static boolean nearPen(int x, int z, double distance) {
        for (Pen pen : PENS) {
            if (reach(pen, x, z, null) <= distance) {
                return true;
            }
        }
        return false;
    }

    private static double reach(Pen pen, int x, int z, Set<Long> rim) {
        double nearest = Double.MAX_VALUE;
        for (int cz = pen.z0(); cz < pen.z0() + pen.rows().length; cz++) {
            for (int cx = pen.x0(); cx < pen.x0() + pen.width(); cx++) {
                if (pen.inside(cx, cz)) {
                    nearest = Math.min(nearest, Math.hypot(cx - x, cz - z));
                }
            }
        }
        if (rim != null) {
            for (long cell : rim) {
                nearest = Math.min(nearest, Math.hypot((int) (cell >> 32) - x, (int) cell - z));
            }
        }
        return nearest;
    }

    /**
     * The ground around a pen: an islet stands in a moat of water, a shelf ends in a cliff of five blocks on its open
     * sides (so that nothing walks off the open sides of the bed) and in a rough skirt beyond it.
     */
    private static void shapeAround(int[][] floor, Pen pen) {
        int top = pen.y() - 1;
        Set<Long> rim = rim(pen);
        int x1 = pen.x0() + pen.width();
        int z1 = pen.z0() + pen.rows().length;
        for (int x = Math.max(MIN_X, pen.x0() - 9); x <= Math.min(MAX_X, x1 + 8); x++) {
            for (int z = Math.max(MIN_Z, pen.z0() - 9); z <= Math.min(MAX_Z, z1 + 8); z++) {
                if (pen.inside(x, z) || rim.contains(key(x, z))) {
                    continue;
                }
                double near = reach(pen, x, z, null);
                double d = reach(pen, x, z, rim);
                int at = floor[x - MIN_X][z - MIN_Z];
                if (pen.kind() == Kind.ISLE) {
                    if (near <= 2.3) {
                        floor[x - MIN_X][z - MIN_Z] = Math.min(at, Math.min(GROUND - 3, top - 5));
                    }
                    continue;
                }
                if (near <= 1.5) {
                    floor[x - MIN_X][z - MIN_Z] = Math.min(at, top - 5);
                    continue;
                }
                int skirt = top - (int) Math.ceil(d * 2.6 + 1.5 * noise(x, 1, z, 4, 4));
                if (skirt > at) {
                    floor[x - MIN_X][z - MIN_Z] = skirt;
                }
            }
        }
    }

    private static void shapeBed(int[][] floor, Pen pen) {
        int top = pen.y() - 1;
        Set<Long> rim = rim(pen);
        for (int z = pen.z0() - 1; z <= pen.z0() + pen.rows().length; z++) {
            for (int x = pen.x0() - 1; x <= pen.x0() + pen.width(); x++) {
                if (pen.inside(x, z) || rim.contains(key(x, z))) {
                    floor[x - MIN_X][z - MIN_Z] = top;
                }
            }
        }
    }

    /** Rock round the cavern, the cavern itself, and the lake in its low columns. */
    private static void cavern(Voxels v, int[][] floor) {
        for (int x = MIN_X; x <= MAX_X; x++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                int top = floor[x - MIN_X][z - MIN_Z];
                for (int y = MIN_Y; y <= MAX_Y; y++) {
                    double m = metric(x, y, z);
                    if (m >= SHELL + 0.22 * (2 * noise(x, y, z, 13, 31) - 1) + 0.1 * (2 * noise(x, y, z, 6, 32) - 1)
                            + 0.3 * (2 * noise(x, y, z, 27, 33) - 1)) {
                        continue;
                    }
                    if (y <= top || m >= 1.0) {
                        v.set(x, y, z, ROCK);
                    } else if (y <= GROUND - 1 && top < GROUND - 1) {
                        v.set(x, y, z, WATER);
                    }
                }
            }
        }
    }

    /**
     * Moss and grass on the floor above the lake: the whole bed of a pen, most of the flat ground and only patches on
     * the steep rubble beside the walls, where bare rock shows through.
     */
    private static void soil(Voxels v, int[][] floor, Set<Long> beds) {
        for (int x = MIN_X + 1; x < MAX_X; x++) {
            for (int z = MIN_Z + 1; z < MAX_Z; z++) {
                int top = floor[x - MIN_X][z - MIN_Z];
                if (top < GROUND - 1 || top > GROUND + 14 || !v.get(x, top, z).equals(ROCK_STATE) || !v.isAir(x, top + 1, z)) {
                    continue;
                }
                boolean bed = beds.contains(key(x, z));
                if (!bed) {
                    int slope = Math.max(Math.max(Math.abs(top - floor[x - 1 - MIN_X][z - MIN_Z]),
                            Math.abs(top - floor[x + 1 - MIN_X][z - MIN_Z])),
                            Math.max(Math.abs(top - floor[x - MIN_X][z - 1 - MIN_Z]),
                                    Math.abs(top - floor[x - MIN_X][z + 1 - MIN_Z])));
                    double lush = 0.7 * noise(x, 0, z, 11, 60) + 0.3 * noise(x, 0, z, 5, 61);
                    if (lush < (slope >= 3 ? 0.72 : slope == 2 ? 0.58 : 0.36)) {
                        continue;
                    }
                }
                v.set(x, top, z, bed ? Texture.mix(x, 0, z, 4, "moss_block", "grass_block", "grass_block", "grass_block")
                        : Texture.mix(x, 0, z, 4, "moss_block", "moss_block", "grass_block", "grass_block",
                        "grass_block", "podzol", "rooted_dirt"));
            }
        }
    }

    /** One broad shaft over the lake lets the daylight in; two small ones stay in the far corners. */
    private static void roof(Voxels v) {
        for (double[] hole : SHAFTS) {
            int salt = 20 + (int) hole[3];
            for (int x = (int) (hole[0] - hole[2] - 4); x <= hole[0] + hole[2] + 4; x++) {
                for (int z = (int) (hole[1] - hole[2] - 4); z <= hole[1] + hole[2] + 4; z++) {
                    double reach = hole[2] + 2.0 * (2 * noise(x, 0, z, 6, salt) - 1);
                    if (Math.hypot(x + 0.5 - hole[0], z + 0.5 - hole[1]) >= reach) {
                        continue;
                    }
                    for (int y = GROUND + (int) hole[4]; y <= MAX_Y; y++) {
                        v.set(x, y, z, Voxels.AIR);
                    }
                }
            }
        }
    }

    /** First rock block above the air of a column, or -1 where the column is open to the sky or not in the cavern. */
    private static int ceiling(Voxels v, int x, int z) {
        if (!v.isAir(x, GROUND + 6, z)) {
            return -1;
        }
        for (int y = GROUND + 7; y <= MAX_Y; y++) {
            if (!v.isAir(x, y, z)) {
                return y;
            }
        }
        return -1;
    }

    /** Hanging rock cones in rough rows, and a chain with a lantern under each chandelier spot. */
    private static void stalactites(Voxels v) {
        Random random = new Random(0x4D1E);
        for (int i = 0; i < 80; i++) {
            int x = MIN_X + 8 + random.nextInt(MAX_X - MIN_X - 16);
            int z = MIN_Z + 8 + random.nextInt(MAX_Z - MIN_Z - 16);
            int top = ceiling(v, x, z);
            int r = 1 + random.nextInt(3);
            if (top < 0) {
                continue;
            }
            int len = Math.min(4 + random.nextInt(6) + r * 2, top - 1 - (GROUND + 21));
            if (len >= 3) {
                spike(v, x, top - 1, z, r, len, -1);
            }
        }
        for (int[] spot : CHANDELIERS) {
            int top = ceiling(v, spot[0], spot[1]);
            int lamp = GROUND + 19;
            if (top < 0 || top - 6 <= lamp + 1) {
                continue;
            }
            spike(v, spot[0], top - 1, spot[1], 2, 5, -1);
            for (int y = top - 6; y > lamp; y--) {
                v.set(spot[0], y, spot[1], CHAIN);
            }
            v.set(spot[0], lamp, spot[1], Blocks.hanging(LANTERN));
        }
    }

    /** A rock spike of {@code len} layers from {@code y} in direction {@code dir}, thinning from radius {@code r}. */
    private static void spike(Voxels v, int x, int y, int z, int r, int len, int dir) {
        for (int i = 0; i < len; i++) {
            v.disc(x, y + dir * i, z, (int) Math.round(r * (1.0 - (double) i / len)), ROCK);
        }
    }

    /** Standing rock cones on the rubble beside the walls, clear of the pens and the far slope. */
    private static void stalagmites(Voxels v, int[][] floor) {
        Random random = new Random(0x51A9);
        for (int i = 0; i < 40; i++) {
            int x = MIN_X + 6 + random.nextInt(MAX_X - MIN_X - 12);
            int z = MIN_Z + 6 + random.nextInt(MAX_Z - MIN_Z - 12);
            int base = floor[x - MIN_X][z - MIN_Z];
            if (nearPen(x, z, 7) || base < GROUND || !v.isAir(x, base + 2, z)
                    || v.get(x, base, z).equals(Voxels.AIR) || Math.abs(x) < 24 && z > -9) {
                continue;
            }
            spike(v, x, base + 1, z, 1 + random.nextInt(2), 3 + random.nextInt(5), 1);
        }
    }

    private static boolean nearPen(int x, int z, int margin) {
        for (Pen pen : PENS) {
            if (x >= pen.x0() - margin && x <= pen.x0() + pen.width() + margin && z >= pen.z0() - margin
                    && z <= pen.z0() + pen.rows().length + margin) {
                return true;
            }
        }
        return false;
    }

    private static void fillAir(Voxels v, int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (v.isAir(x, y, z)) {
                        v.set(x, y, z, block);
                    }
                }
            }
        }
    }

    /** Column of logs down from {@code fromY} through air and water to the first solid block. */
    private static void pile(Voxels v, int x, int z, int fromY) {
        for (int y = fromY; y >= MIN_Y; y--) {
            String state = v.get(x, y, z);
            if (!state.equals(Voxels.AIR) && !state.equals("minecraft:" + WATER)) {
                return;
            }
            v.set(x, y, z, LOG);
        }
    }

    /** Fence post with a lantern on top, {@code height} fence blocks tall. */
    private static void lamp(Voxels v, int x, int y, int z, int height) {
        v.fill(x, y, z, x, y + height - 1, z, FENCE);
        v.set(x, y + height, z, LANTERN);
    }

    /** Two hoppers in a row as an ore cart, loaded with raw ore. */
    private static void cart(Voxels v, int x, int y, int z, char axis, String load) {
        int dx = axis == 'x' ? 1 : 0;
        int dz = axis == 'z' ? 1 : 0;
        for (int i = 0; i < 2; i++) {
            v.set(x + dx * i, y, z + dz * i, CART);
            v.set(x + dx * i, y + 1, z + dz * i, load);
        }
    }

    /**
     * The firing gallery: a plank floor on piles that rises one step per row towards the back wall (so the rows
     * behind the marks see over the front rail), side walls and a back wall of planks, a flat roof on beams, a fence
     * along the front, hanging lanterns and a lit pad on the middle row behind every other mark. Nothing stands on
     * the cells the players use.
     */
    private static void gallery(Voxels v) {
        int west = LEFT - 1;
        int east = RIGHT + 1;
        int floor = DECK - 1;
        int roof = DECK + 7;
        v.clear(west - 1, floor - 1, -4, east + 1, roof + 2, BACK + 1);
        fillAir(v, west - 3, floor - 8, BACK + 2, east + 3, roof + 6, BACK + 7, ROCK);
        // floor boards under the rail and the first row, then one step up per row behind it
        v.fill(west, floor, -1, east, floor, BACK + 1, PLANKS);
        v.fill(west, floor, -1, east, floor, -1, DARK_PLANKS);
        for (int row = 1; row <= BACK; row++) {
            v.fill(west, floor + 1, row, east, floor + row, row, row % 2 == 0 ? DARK_PLANKS : PLANKS);
        }
        for (double pad : PICKUPS) {
            int x = (int) Math.floor(pad);
            v.set(x, DECK, 1, "shroomlight");
            v.set(x - 1, DECK, 1, Blocks.axis(BEAM, 'x'));
            v.set(x + 1, DECK, 1, Blocks.axis(BEAM, 'x'));
            v.set(x, floor, 0, Blocks.axis(BEAM, 'z'));
            v.set(x, DECK + 1, 2, Blocks.axis(BEAM, 'z'));
        }
        // piles with beams under the floor
        int[] bents = {-12, -6, 0, 6, 12};
        for (int x : bents) {
            pile(v, x, -1, floor - 1);
            pile(v, x, BACK + 1, floor - 1);
        }
        v.fill(west, floor - 1, -1, east, floor - 1, -1, Blocks.axis(LOG, 'x'));
        v.fill(west, floor - 1, BACK + 1, east, floor - 1, BACK + 1, Blocks.axis(LOG, 'x'));
        for (int x : bents) {
            v.fill(x, floor - 1, 0, x, floor - 1, BACK, Blocks.axis(LOG, 'z'));
        }
        // walls and roof
        v.fill(west, DECK, -1, west, roof - 1, BACK + 1, DARK_PLANKS);
        v.fill(east, DECK, -1, east, roof - 1, BACK + 1, DARK_PLANKS);
        v.fill(west, DECK, BACK + 1, east, roof - 1, BACK + 1, PLANKS);
        v.fill(west, DECK, BACK + 1, east, DECK + BACK, BACK + 1, DARK_PLANKS);
        v.fill(west - 1, roof, -2, east + 1, roof, BACK + 2, DARK_PLANKS);
        v.fill(west - 1, roof + 1, -2, east + 1, roof + 1, -2, Blocks.slab("dark_oak_slab", false));
        v.fill(west - 1, roof, -3, east + 1, roof, -3, Blocks.stairs("dark_oak_stairs", Facing.SOUTH, true));
        for (int x : new int[]{west, -8, -4, 4, 8, east}) {
            v.fill(x, roof - 1, 0, x, roof - 1, BACK, Blocks.axis(BEAM, 'z'));
        }
        v.fill(west, roof - 1, -1, east, roof - 1, -1, Blocks.axis(BEAM, 'x'));
        // timber shoring on the back wall: a post every four blocks up to the roof beam
        for (int x : new int[]{-8, -4, 4, 8}) {
            v.fill(x, DECK, BACK + 1, x, roof - 2, BACK + 1, LOG);
        }
        // front rail: nothing above it, so a downward shot over it is clear
        v.fill(LEFT, DECK, -1, RIGHT, DECK, -1, FENCE);
        v.fill(west, DECK, -1, west, roof - 1, -1, BEAM);
        v.fill(east, DECK, -1, east, roof - 1, -1, BEAM);
        // hanging lanterns above head height, on chains under the roof
        for (int x : new int[]{-9, -3, 3, 9}) {
            v.set(x, roof - 2, 0, Blocks.hanging(LANTERN));
            v.set(x, roof - 1, 0, CHAIN);
        }
        for (int x : new int[]{-6, 6}) {
            v.set(x, roof - 2, 1, Blocks.hanging(LANTERN));
            v.set(x, roof - 1, 1, CHAIN);
        }
    }

    /**
     * Frees the air over a pen and a block round it, where the rock cones of the cavern would stand; the bed of a
     * higher pen close by is left alone.
     */
    private static void clearAbove(Voxels v, Pen pen) {
        int y = pen.y();
        for (int z = pen.z0() - 2; z <= pen.z0() + pen.rows().length + 1; z++) {
            for (int x = pen.x0() - 2; x <= pen.x0() + pen.width() + 1; x++) {
                if (reach(pen, x, z, null) <= 2.5 && !higherBed(pen, x, z)) {
                    v.clear(x, y, z, x, y + 5, z);
                }
            }
        }
    }

    private static boolean higherBed(Pen pen, int x, int z) {
        for (Pen other : PENS) {
            if (other.y() > pen.y() && (other.inside(x, z) || rim(other).contains(key(x, z)))) {
                return true;
            }
        }
        return false;
    }

    /** A boulder two blocks high with glow lichen on the sides that face the bed. */
    private static void boulder(Voxels v, Pen pen, int x, int y, int z) {
        v.fill(x, y, z, x, y + 1, z, ROCK);
        for (String[] side : SIDES) {
            int nx = x - Integer.parseInt(side[1]);
            int nz = z - Integer.parseInt(side[2]);
            if (pen.bed(nx, nz)) {
                v.fill(nx, y, nz, nx, y + 1, nz, "glow_lichen[" + side[0] + "=true]");
            }
        }
    }

    /** What stands on a pen's bed: boulders, lamp posts, and on a shelf the fence of its closed sides. */
    private static void pen(Voxels v, Pen pen) {
        int y = pen.y();
        for (int z = pen.z0(); z < pen.z0() + pen.rows().length; z++) {
            for (int x = pen.x0(); x < pen.x0() + pen.width(); x++) {
                switch (pen.at(x, z)) {
                    case 'o' -> boulder(v, pen, x, y, z);
                    case 'p' -> lamp(v, x, y, z, 2);
                    default -> {
                    }
                }
            }
        }
        List<long[]> posts = new ArrayList<>();
        for (long cell : rim(pen)) {
            int x = (int) (cell >> 32);
            int z = (int) cell;
            v.set(x, y, z, DARK_FENCE);
            posts.add(new long[]{x, z});
        }
        // a lantern on the two rear posts only: a front one would stand in the way of the pens behind
        posts.sort(Comparator.<long[]>comparingLong(p -> p[1]).thenComparingLong(p -> p[0]));
        if (!posts.isEmpty()) {
            long[] first = posts.getFirst();
            v.set((int) first[0], y + 1, (int) first[1], LANTERN);
            posts.stream().filter(p -> Math.abs(p[0] - first[0]) >= 4).findFirst()
                    .ifPresent(p -> v.set((int) p[0], y + 1, (int) p[1], LANTERN));
        }
    }

    /**
     * A plank deck (log stringers either side of a plank row that carries the rail) on log bents, running into
     * the cavern walls or up to a tower, with lamp posts along its far edge.
     */
    private static void trestle(Voxels v, Track track) {
        int y = track.y();
        int row = track.row();
        int left = track.west() == TUNNEL ? edge(y + 1, row, -1) - 3 : track.west();
        int right = track.east() == TUNNEL ? edge(y + 1, row, 1) + 3 : track.east();
        v.clear(left, y, row - 2, right, y + 4, row + 2);
        v.fill(left, y - 1, row - 1, right, y - 1, row - 1, Blocks.axis(BEAM, 'x'));
        v.fill(left, y - 1, row, right, y - 1, row, PLANKS);
        v.fill(left, y - 1, row + 1, right, y - 1, row + 1, Blocks.axis(BEAM, 'x'));
        v.fill(left, y, row, right, y, row, "rail[shape=east_west]");
        if (track.west() == TUNNEL) {
            portal(v, left + 3, y, row);
        }
        if (track.east() == TUNNEL) {
            portal(v, right - 3, y, row);
        }
        for (int x = left + 2; x <= right - 1; x += 7) {
            bent(v, x, y, row);
            lamp(v, x, y, row - 1, 2);
        }
        if (track.east() != TUNNEL) {
            bent(v, right, y, row);
        }
        for (int x : PARKED.getOrDefault(row * 10 + track.rise(), new int[0])) {
            if (x > left + 3 && x + 1 < right - 3 && v.isAir(x, y + 1, row) && v.isAir(x + 1, y + 1, row)
                    && v.isAir(x, y + 2, row) && v.isAir(x + 1, y + 2, row)) {
                cart(v, x, y, row, 'x', (x & 1) == 0 ? "raw_iron_block" : "raw_copper_block");
            }
        }
    }

    /** Two piles and a cap log across them. */
    private static void bent(Voxels v, int x, int y, int row) {
        for (int z = row - 1; z <= row + 1; z += 2) {
            pile(v, x, z, y - 2);
        }
        v.fill(x, y - 2, row - 1, x, y - 2, row + 1, Blocks.axis(LOG, 'z'));
    }

    /** A timber frame in a tunnel: a post either side of the deck, a lintel across and a lantern under it. */
    private static void portal(Voxels v, int x, int y, int row) {
        for (int z : new int[]{row - 2, row + 2}) {
            v.fill(x, y, z, x, y + 3, z, LOG);
        }
        v.fill(x, y + 4, row - 2, x, y + 4, row + 2, Blocks.axis(BEAM, 'z'));
        v.set(x, y + 3, row, Blocks.hanging(LANTERN));
    }

    /**
     * The lift: four log posts to the roof of the cavern in the gap of the far track, trusses between them, a
     * winch house on top and a cage on chains at the level of the decks.
     */
    private static void tower(Voxels v) {
        int row = TOWER_ROW;
        int y = GROUND + 6;
        int top = GROUND + 20;
        for (int x : new int[]{-3, 3}) {
            for (int z : new int[]{row - 2, row + 2}) {
                pile(v, x, z, top);
            }
        }
        for (int level : new int[]{y - 1, y + 6, top}) {
            v.fill(-3, level, row - 2, 3, level, row - 2, Blocks.axis(BEAM, 'x'));
            v.fill(-3, level, row + 2, 3, level, row + 2, Blocks.axis(BEAM, 'x'));
            v.fill(-3, level, row - 2, -3, level, row + 2, Blocks.axis(BEAM, 'z'));
            v.fill(3, level, row - 2, 3, level, row + 2, Blocks.axis(BEAM, 'z'));
        }
        // trusses on the front and back faces
        for (int z : new int[]{row - 2, row + 2}) {
            v.line(-2, y, z, 2, y + 5, z, DARK_PLANKS);
            v.line(2, y, z, -2, y + 5, z, DARK_PLANKS);
            v.line(-2, y + 7, z, 2, top - 1, z, DARK_PLANKS);
            v.line(2, y + 7, z, -2, top - 1, z, DARK_PLANKS);
        }
        // the cage: floor, fence ring and two chains up to the winch beams
        v.fill(-2, y - 1, row - 1, 2, y - 1, row + 1, PLANKS);
        v.fill(-2, y, row - 1, 2, y, row - 1, FENCE);
        v.fill(-2, y, row + 1, 2, y, row + 1, FENCE);
        v.fill(-2, y, row - 1, -2, y, row + 1, FENCE);
        v.fill(2, y, row - 1, 2, y, row + 1, FENCE);
        for (int x : new int[]{-2, 2}) {
            v.fill(x, top, row - 2, x, top, row + 2, Blocks.axis(BEAM, 'z'));
            v.fill(x, y + 1, row, x, top - 1, row, CHAIN);
        }
        // winch house on top
        v.fill(-3, top + 1, row - 2, 3, top + 2, row + 2, DARK_PLANKS);
        v.clear(-2, top + 1, row - 1, 2, top + 2, row + 1);
        v.fill(-3, top + 3, row - 2, 3, top + 3, row + 2, Blocks.slab("dark_oak_slab", false));
        v.fill(-1, top + 1, row + 2, 1, top + 2, row + 2, Voxels.AIR);
        v.set(0, top + 1, row, "grindstone[face=floor,facing=north]");
        v.set(0, top - 1, row - 2, Blocks.hanging(LANTERN));
    }

    /** A stepped incline on the east side that joins the near track to the far one. */
    private static void incline(Voxels v) {
        int x = 23;
        Track low = TRACKS.get(0);
        Track high = TRACKS.get(2);
        int start = low.row() - 1;
        for (int i = 1; i <= 3; i++) {
            int z = start - i;
            int y = low.y() + i;
            v.fill(x - 1, y - 1, z, x + 1, y - 1, z, PLANKS);
            v.set(x - 1, y, z, FENCE);
            v.set(x + 1, y, z, FENCE);
            v.set(x, y, z, "rail[shape=ascending_north]");
            pile(v, x - 1, z, y - 2);
            pile(v, x + 1, z, y - 2);
        }
        int z = start - 4;
        v.fill(x - 1, high.y() - 1, z, x + 1, high.y() - 1, z, PLANKS);
        v.set(x, high.y(), z, "rail[shape=north_south]");
    }

    /**
     * A cartwheel chandelier: a slab ring with a cross of spokes and a hub, hung from the dome on four chains, with a
     * lantern under every other rim cell. Skipped where the dome is not within reach of its chains.
     */
    private static void wheel(Voxels v, int cx, int cz, int y, int r) {
        String slab = Blocks.slab("dark_oak_slab", false);
        int[][] chains = {{cx - r, cz}, {cx + r, cz}, {cx, cz - r}, {cx, cz + r}};
        int[] tops = new int[chains.length];
        for (int i = 0; i < chains.length; i++) {
            tops[i] = ceilingAbove(v, chains[i][0], y + 1, chains[i][1]);
            if (tops[i] < 0) {
                return;
            }
        }
        v.ring(cx, y, cz, r, slab);
        v.fill(cx - r + 1, y, cz, cx + r - 1, y, cz, slab);
        v.fill(cx, y, cz - r + 1, cx, y, cz + r - 1, slab);
        v.set(cx, y, cz, BEAM);
        for (int i = 0; i < chains.length; i++) {
            v.fill(chains[i][0], y + 1, chains[i][1], chains[i][0], tops[i] - 1, chains[i][1], CHAIN);
            v.set(chains[i][0], y - 1, chains[i][1], Blocks.hanging(LANTERN));
        }
        v.set(cx, y - 1, cz, Blocks.hanging(LANTERN));
        for (int d : new int[]{-1, 1}) {
            int diagonal = (int) Math.round(r * 0.7);
            v.set(cx + d * diagonal, y - 1, cz + diagonal, Blocks.hanging(LANTERN));
            v.set(cx + d * diagonal, y - 1, cz - diagonal, Blocks.hanging(LANTERN));
        }
    }

    /** First solid block above {@code y} in a column, or -1 where it is open to the sky. */
    private static int ceilingAbove(Voxels v, int x, int y, int z) {
        for (int at = y; at <= MAX_Y; at++) {
            if (!v.isAir(x, at, z)) {
                return at;
            }
        }
        return -1;
    }

    /**
     * A mine yard on a shelf of the south wall beside the gallery: a framed drift into the rock, rails out of
     * it with two ore carts, barrels and a lamp post.
     */
    private static void yard(Voxels v, int dir) {
        int y = DECK - 1;
        int z = -5;
        int e = edge(DECK, z, dir);
        // the mouth is the first rock block along the shelf
        int mx = e + dir;
        v.clear(mx, y, z - 1, mx + dir * 4, y + 2, z + 1);
        for (int i = 0; i <= 8; i++) {
            v.set(mx + dir * i, y - 1, z, i < 7 ? "stone_bricks" : "cobblestone");
        }
        int fx = e;
        for (int dz : new int[]{-2, 2}) {
            v.fill(fx, y, z + dz, fx, y + 3, z + dz, LOG);
        }
        v.fill(fx, y + 3, z - 2, fx, y + 3, z + 2, Blocks.axis(BEAM, 'z'));
        v.set(fx, y + 2, z, Blocks.hanging(LANTERN));
        v.fill(Math.min(e, e - dir * 6), y, z, Math.max(e, e - dir * 6), y, z, "rail[shape=east_west]");
        cart(v, e - dir * 3, y + 1, z, 'x', dir < 0 ? "raw_copper_block" : "raw_iron_block");
        v.fill(e - dir * 3, y, z, e - dir * 4, y, z, "rail[shape=east_west]");
        v.set(e - dir * 4, y + 1, z + 3, BARREL);
        v.set(e - dir * 5, y + 1, z + 3, BARREL);
        v.set(e - dir * 4, y + 2, z + 3, BARREL);
        lamp(v, e - dir * 7, y, z - 3, 2);
    }

    /** A track runs on through the rock to the outside of the hill: a tunnel, a frame and a stub of trestle. */
    private static void exit(Voxels v, Track track, int dir) {
        int y = track.y();
        int row = track.row();
        int out = edge(y + 1, row, dir);
        while (v.isAir(out + dir, y + 1, row)) {
            out += dir;
        }
        int in = out;
        while (v.contains(out + dir, y + 1, row) && !v.isAir(out + dir, y + 1, row)) {
            out += dir;
        }
        int tunnel = out + dir * 3;
        int a = Math.min(in - dir * 3, tunnel);
        int b = Math.max(in - dir * 3, tunnel);
        v.clear(a, y, row - 1, b, y + 3, row + 1);
        v.fill(a, y, row, b, y, row, "rail[shape=east_west]");
        v.fill(a, y - 1, row, b, y - 1, row, PLANKS);
        for (int dz : new int[]{-2, 2}) {
            v.fill(out, y, row + dz, out, y + 4, row + dz, LOG);
        }
        v.fill(out, y + 5, row - 2, out, y + 5, row + 2, Blocks.axis(BEAM, 'z'));
        v.set(out, y + 4, row, Blocks.hanging(LANTERN));
        // a short pier outside
        for (int i = 1; i <= 5; i++) {
            int x = tunnel + dir * i;
            if (!v.contains(x, y, row)) {
                break;
            }
            v.fill(x, y - 1, row - 1, x, y - 1, row + 1, PLANKS);
            v.set(x, y, row, "rail[shape=east_west]");
        }
    }

    /**
     * A framed adit into a cavern wall at height {@code y}, found by walking from the cavern cell {@code (x, z)}
     * against {@code (dx, dz)}, the direction from the rock into the cavern. A plank landing on piles lies in front of
     * it, a rail runs in from its edge and an ore cart waits on it.
     */
    private static void adit(Voxels v, int x, int z, int dx, int dz, int y) {
        int fx = x;
        int fz = z;
        while (v.isAir(fx - dx, y + 1, fz - dz)) {
            fx -= dx;
            fz -= dz;
        }
        // u runs along the wall, w out of it
        int lx = dz != 0 ? 1 : 0;
        int lz = dx != 0 ? 1 : 0;
        String rail = dz != 0 ? "rail[shape=north_south]" : "rail[shape=east_west]";
        for (int w = -5; w <= 4; w++) {
            for (int u = -3; u <= 3; u++) {
                int cx = fx + lx * u + dx * w;
                int cz = fz + lz * u + dz * w;
                boolean room = w >= -1 || Math.abs(u) <= 1;
                if (room) {
                    v.clear(cx, y, cz, cx, y + (w >= -1 ? 3 : 2), cz);
                }
                if (w >= -1 && Math.abs(u) <= 2 && w <= 3) {
                    v.set(cx, y - 1, cz, w == 3 || Math.abs(u) == 2 ? DARK_PLANKS : PLANKS);
                } else if (w < -1 && Math.abs(u) <= 1) {
                    v.set(cx, y - 1, cz, ROCK);
                }
                if (Math.abs(u) <= 1 && w <= 2) {
                    v.set(cx, y, cz, rail);
                }
            }
        }
        // timber frame at the mouth, lantern under its lintel
        for (int u : new int[]{-2, 2}) {
            v.fill(fx + lx * u - dx, y, fz + lz * u - dz, fx + lx * u - dx, y + 3, fz + lz * u - dz, LOG);
        }
        v.fill(fx - lx * 2 - dx, y + 3, fz - lz * 2 - dz, fx + lx * 2 - dx, y + 3, fz + lz * 2 - dz,
                Blocks.axis(BEAM, dz != 0 ? 'x' : 'z'));
        v.set(fx - dx, y + 2, fz - dz, Blocks.hanging(LANTERN));
        // two hoppers and their ore on the rail, a rail stop post, a rim of fence round the landing
        for (int w = 1; w <= 2; w++) {
            v.set(fx + dx * w, y, fz + dz * w, CART);
            v.set(fx + dx * w, y + 1, fz + dz * w, dx + dz > 0 ? "raw_iron_block" : "raw_copper_block");
        }
        for (int u = -2; u <= 2; u++) {
            v.set(fx + lx * u + dx * 3, y, fz + lz * u + dz * 3, FENCE);
        }
        for (int u : new int[]{-2, 2}) {
            for (int w = 1; w <= 2; w++) {
                v.set(fx + lx * u + dx * w, y, fz + lz * u + dz * w, FENCE);
            }
            int px = fx + lx * u + dx * 3;
            int pz = fz + lz * u + dz * 3;
            pile(v, px, pz, y - 2);
            v.set(px, y + 1, pz, LANTERN);
        }
        // braces from the piles back to the rock
        for (int u : new int[]{-2, 2}) {
            v.line(fx + lx * u + dx * 3, y - 4, fz + lz * u + dz * 3, fx + lx * u, y - 1, fz + lz * u, DARK_PLANKS);
        }
    }

    /** A timber headframe over the main shaft, on a stone collar: four legs, a wheel and cables into the shaft. */
    private static void headframe(Voxels v) {
        int cx = (int) SHAFTS[0][0];
        int cz = (int) SHAFTS[0][1];
        int base = 0;
        for (int x = cx - 11; x <= cx + 11; x++) {
            for (int z = cz - 6; z <= cz + 6; z++) {
                base = Math.max(base, topRock(v, x, z));
            }
        }
        // stone collar round the lip of the shaft
        for (int x = cx - 11; x <= cx + 11; x++) {
            for (int z = cz - 11; z <= cz + 11; z++) {
                int top = topRock(v, x, z);
                if (top < GROUND + 30 || !holeNear(v, x, z)) {
                    continue;
                }
                v.set(x, top + 1, z, BRICKS);
            }
        }
        int height = 12;
        int[][] legs = {{-8, -4}, {-8, 4}, {8, -4}, {8, 4}};
        for (int[] leg : legs) {
            int lx = cx + leg[0];
            int lz = cz + leg[1];
            int from = Math.max(topRock(v, lx, lz), GROUND + 30) + 1;
            int tx = cx + (leg[0] < 0 ? -2 : 2);
            int tz = cz + (leg[1] < 0 ? -1 : 1);
            v.fill(lx, from, lz, lx, base + 3, lz, LOG);
            v.line(lx, base + 3, lz, tx, base + height, tz, LOG);
        }
        v.fill(cx - 2, base + height + 1, cz - 1, cx + 2, base + height + 1, cz + 1, DARK_PLANKS);
        v.fill(cx - 3, base + height, cz - 1, cx + 3, base + height, cz - 1, Blocks.axis(BEAM, 'x'));
        v.fill(cx - 3, base + height, cz + 1, cx + 3, base + height, cz + 1, Blocks.axis(BEAM, 'x'));
        // the wheel stands in the x-y plane above the shaft
        int hub = base + height + 4;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                int d = dx * dx + dy * dy;
                if (d >= 8 && d <= 14 || dx == 0 && Math.abs(dy) <= 4 || dy == 0 && Math.abs(dx) <= 4) {
                    v.set(cx + dx, hub + dy, cz, d < 3 ? BEAM : "spruce_planks");
                }
            }
        }
        for (int y = hub - 4; y >= base - 12; y--) {
            v.set(cx - 1, y, cz, CHAIN);
            v.set(cx + 1, y, cz, CHAIN);
        }
        v.set(cx - 1, base - 13, cz, Blocks.hanging(LANTERN));
        v.set(cx + 1, base - 13, cz, Blocks.hanging(LANTERN));
        // winch shed beside the frame
        v.fill(cx + 9, base, cz - 3, cx + 14, base, cz + 3, PLANKS);
        v.fill(cx + 9, base + 1, cz - 3, cx + 14, base + 3, cz + 3, DARK_PLANKS);
        v.clear(cx + 10, base + 1, cz - 2, cx + 13, base + 3, cz + 2);
        v.fill(cx + 8, base + 4, cz - 4, cx + 15, base + 4, cz + 4, Blocks.slab("dark_oak_slab", false));
        v.clear(cx + 9, base + 1, cz, cx + 9, base + 2, cz);
        v.set(cx + 8, base + 3, cz, Blocks.hanging(LANTERN));
    }

    /** Highest solid block of a column, or the bottom of the box. */
    private static int topRock(Voxels v, int x, int z) {
        for (int y = MAX_Y; y >= MIN_Y; y--) {
            if (!v.isAir(x, y, z)) {
                return y;
            }
        }
        return MIN_Y;
    }

    /** Whether one of the four neighbours of a column is a shaft column, open all the way up from the dome. */
    private static boolean holeNear(Voxels v, int x, int z) {
        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] side : around) {
            if (v.isAir(x + side[0], GROUND + 30, z + side[1]) && v.isAir(x + side[0], GROUND + 28, z + side[1])
                    && topRock(v, x + side[0], z + side[1]) < GROUND + 22) {
                return true;
            }
        }
        return false;
    }

    /**
     * A waterfall out of the cavern wall at height {@code y}, found by walking from the cavern cell {@code (x, z)}
     * against {@code (dx, dz)}, the direction from the rock into the cavern. Each of the {@code width} strands is a
     * source block sunk into the wall, the first flowing block in front of it and a column of falling water down to
     * the pool: exactly the state vanilla settles into, so it stays as painted.
     */
    private static void waterfall(Voxels v, int x, int z, int dx, int dz, int y, int width) {
        int lx = dz != 0 ? 1 : 0;
        int lz = dx != 0 ? 1 : 0;
        for (int u = 0; u < width; u++) {
            int fx = x + lx * u;
            int fz = z + lz * u;
            while (v.isAir(fx - dx, y, fz - dz)) {
                fx -= dx;
                fz -= dz;
            }
            int sx = fx - dx;
            int sz = fz - dz;
            v.set(sx, y, sz, WATER);
            // rock all round the source but its front
            int[][] around = {{sx - dz, sz - dx}, {sx + dz, sz + dx}, {sx - dx, sz - dz}};
            for (int[] cell : around) {
                if (v.isAir(cell[0], y, cell[1])) {
                    v.set(cell[0], y, cell[1], ROCK);
                }
            }
            for (int dy : new int[]{-1, 1}) {
                if (v.isAir(sx, y + dy, sz)) {
                    v.set(sx, y + dy, sz, ROCK);
                }
            }
            v.set(fx, y, fz, "water[level=1]");
            int fy = y - 1;
            for (; v.isAir(fx, fy, fz); fy--) {
                v.set(fx, fy, fz, FALLING);
            }
            sump(v, fx, fy, fz);
        }
    }

    /** Where a fall lands outside every pool: a one block basin sunk into the rock, so the water always ends in water. */
    private static void sump(Voxels v, int x, int y, int z) {
        if (v.get(x, y, z).equals("minecraft:" + WATER)) {
            return;
        }
        v.set(x, y, z, WATER);
        int[][] around = {{x - 1, y, z}, {x + 1, y, z}, {x, y, z - 1}, {x, y, z + 1}, {x, y - 1, z}};
        for (int[] cell : around) {
            if (v.isAir(cell[0], cell[1], cell[2])) {
                v.set(cell[0], cell[1], cell[2], ROCK);
            }
        }
    }

    /**
     * An azalea tree: a log trunk, a canopy of azalea and flowering azalea leaves from a few overlapping blobs, rooted
     * dirt round the foot and a hidden light in the leaves. A thick tree has a 2x2 trunk.
     */
    private static void tree(Voxels v, int[][] floor, int[] t) {
        int x = t[0];
        int z = t[1];
        int height = t[2];
        int radius = t[3];
        int width = t[4] == 1 ? 2 : 1;
        int salt = 40 + t[5];
        int base = Integer.MIN_VALUE;
        for (int dx = 0; dx < width; dx++) {
            for (int dz = 0; dz < width; dz++) {
                base = Math.max(base, floor[x + dx - MIN_X][z + dz - MIN_Z] + 1);
            }
        }
        for (int dx = -2; dx < width + 2; dx++) {
            for (int dz = -2; dz < width + 2; dz++) {
                int ground = floor[x + dx - MIN_X][z + dz - MIN_Z];
                boolean ring = dx < 0 || dz < 0 || dx >= width || dz >= width;
                if (v.get(x + dx, ground, z + dz).startsWith("minecraft:") && !v.get(x + dx, ground, z + dz).equals(ROCK_STATE)
                        && (!ring || noise(x + dx, 0, z + dz, 3, salt) > 0.45) && v.isAir(x + dx, ground + 1, z + dz)
                        && Math.abs(ground + 1 - base) <= 1 && !v.get(x + dx, ground, z + dz).contains("water")) {
                    v.set(x + dx, ground, z + dz, "rooted_dirt");
                }
            }
        }
        int cy = base + height - 1;
        double[][] blobs = {{0, 0, 0, radius, radius * 0.6}, {radius * 0.55, -1, radius * 0.25, radius * 0.7, radius * 0.5},
                {-radius * 0.5, -1, -radius * 0.35, radius * 0.65, radius * 0.5},
                {radius * 0.1, 1.5, -radius * 0.5, radius * 0.55, radius * 0.45}};
        double mid = (width - 1) / 2.0;
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dz = -radius - 2; dz <= radius + 2; dz++) {
                for (int dx = -radius - 2; dx <= radius + 2; dx++) {
                    int lx = x + dx;
                    int ly = cy + dy;
                    int lz = z + dz;
                    double wobble = 0.3 * (noise(lx, ly, lz, 4, salt) - 0.5);
                    for (double[] blob : blobs) {
                        double bx = (dx - mid - blob[0]) / blob[3];
                        double by = (dy - blob[1]) / blob[4];
                        double bz = (dz - mid - blob[2]) / blob[3];
                        if (bx * bx + by * by + bz * bz < 1.0 + wobble && v.isAir(lx, ly, lz)) {
                            v.set(lx, ly, lz, Texture.mix(lx, ly, lz, 3, LEAVES, LEAVES, LEAVES, BLOOM, BLOOM));
                            break;
                        }
                    }
                }
            }
        }
        for (int dx = 0; dx < width; dx++) {
            for (int dz = 0; dz < width; dz++) {
                v.fill(x + dx, base, z + dz, x + dx, cy, z + dz, "oak_log");
            }
        }
        v.set(x, cy - 1, z, "light[level=13]");
    }

    /** Whether a block is the rock placeholder. */
    private static boolean rockAt(Voxels v, int x, int y, int z) {
        return v.get(x, y, z).equals(ROCK_STATE);
    }

    private static boolean nearFence(Voxels v, int x, int y, int z) {
        return v.get(x + 1, y, z).endsWith("_fence") || v.get(x - 1, y, z).endsWith("_fence")
                || v.get(x, y, z + 1).endsWith("_fence") || v.get(x, y, z - 1).endsWith("_fence");
    }

    /** Glow berries hanging in strands from the roof where it comes within reach of the eye. */
    private static void caveVines(Voxels v) {
        Random random = new Random(0x6C0B);
        for (int gz = -47; gz <= 3; gz += 3) {
            for (int gx = -27; gx <= 28; gx += 3) {
                int x = gx + random.nextInt(3) - 1;
                int z = gz + random.nextInt(3) - 1;
                boolean grows = noise(x, 0, z, 9, 73) >= 0.4 && random.nextInt(3) != 0;
                int top = ceilingAbove(v, x, GROUND + 9, z);
                int length = 4 + random.nextInt(7);
                if (!grows || top < 0 || top > GROUND + 27 || !rockAt(v, x, top, z)) {
                    continue;
                }
                int bottom = Math.max(top - length, GROUND + 11);
                for (int y = top - 1; y >= bottom; y--) {
                    if (!v.isAir(x, y, z)) {
                        break;
                    }
                    boolean berries = random.nextInt(10) < 7;
                    v.set(x, y, z, y == bottom || !v.isAir(x, y - 1, z)
                            ? "cave_vines[age=25,berries=" + berries + "]"
                            : "cave_vines_plant[berries=" + berries + "]");
                }
            }
        }
    }

    private static final String[][] SIDES = {{"north", "0", "-1"}, {"east", "1", "0"}, {"south", "0", "1"},
            {"west", "-1", "0"}};

    /** Properties of the faces of an air cell that touch rock; the sides only unless {@code vertical}. */
    private static String faces(Voxels v, int x, int y, int z, boolean vertical) {
        List<String> faces = new ArrayList<>(6);
        for (String[] side : SIDES) {
            if (rockAt(v, x + Integer.parseInt(side[1]), y, z + Integer.parseInt(side[2]))) {
                faces.add(side[0] + "=true");
            }
        }
        if (vertical) {
            if (rockAt(v, x, y + 1, z)) {
                faces.add("up=true");
            }
            if (rockAt(v, x, y - 1, z)) {
                faces.add("down=true");
            }
        }
        return String.join(",", faces);
    }

    /** Patches of glow lichen on the rock of the lower cavern. */
    private static void lichen(Voxels v) {
        Random random = new Random(0x71C4);
        int placed = 0;
        for (int y = GROUND - 1; y <= GROUND + 17 && placed < 420; y++) {
            for (int z = -50; z <= 4; z++) {
                for (int x = -30; x <= 30; x++) {
                    if (!v.isAir(x, y, z) || noise(x, y, z, 6, 72) < 0.7 || random.nextInt(2) == 0
                            || nearFence(v, x, y, z)) {
                        continue;
                    }
                    String faces = faces(v, x, y, z, true);
                    if (!faces.isEmpty()) {
                        v.set(x, y, z, "glow_lichen[" + faces + "]");
                        placed++;
                    }
                }
            }
        }
    }

    /** Plain vines down the cliffs of the lower cavern. */
    private static void clingingVines(Voxels v) {
        Random random = new Random(0x5E1B);
        for (int y = GROUND + 12; y >= GROUND; y--) {
            for (int z = -50; z <= 4; z++) {
                for (int x = -30; x <= 30; x++) {
                    if (!v.isAir(x, y, z) || noise(x, y, z, 7, 74) < 0.55 || random.nextInt(9) != 0 || nearPen(x, z, 4.5)) {
                        continue;
                    }
                    int length = 2 + random.nextInt(6);
                    for (int i = 0; i < length && y - i >= GROUND - 1; i++) {
                        String faces = faces(v, x, y - i, z, false);
                        if (!v.isAir(x, y - i, z) || faces.isEmpty() || nearFence(v, x, y - i, z)) {
                            break;
                        }
                        v.set(x, y - i, z, "vine[" + faces + "]");
                    }
                }
            }
        }
    }

    /** Grass, ferns, flowers and bushes on the soil, and lily pads on the lake. */
    private static void scatter(Voxels v, Set<Long> beds) {
        Random random = new Random(0x4F10);
        for (int z = -50; z <= 4; z++) {
            for (int x = -30; x <= 30; x++) {
                int y = GROUND + 16;
                while (y >= GROUND - 1 && !(isSoil(v.get(x, y, z)) && v.isAir(x, y + 1, z))
                        && !(y == GROUND - 1 && v.get(x, y, z).equals("minecraft:water") && v.isAir(x, y + 1, z))) {
                    y--;
                }
                if (y < GROUND - 1 || nearFence(v, x, y + 1, z)) {
                    continue;
                }
                if (v.get(x, y, z).equals("minecraft:water")) {
                    if (noise(x, 0, z, 6, 75) > 0.62 && random.nextInt(4) == 0 && !nearPen(x, z, 4.5)) {
                        v.set(x, y + 1, z, "lily_pad");
                    }
                    continue;
                }
                double roll = random.nextDouble();
                double flowers = noise(x, 0, z, 6, 76);
                if (beds.contains(key(x, z))) {
                    if (v.get(x, y + 1, z).equals(Voxels.AIR)) {
                        pick(v, x, y + 1, z, roll < 0.26 ? "short_grass" : roll < 0.3 ? "fern"
                                : roll < (flowers > 0.55 ? 0.38 : 0.31) ? "poppy"
                                : roll < (flowers > 0.55 ? 0.46 : 0.34) ? "pink_petals[facing=north,flower_amount="
                                + (1 + random.nextInt(4)) + "]" : null);
                    }
                    continue;
                }
                double dense = flowers > 0.6 ? 0.1 : 0.0;
                if (roll < 0.26) {
                    pick(v, x, y + 1, z, "short_grass");
                } else if (roll < 0.3) {
                    pick(v, x, y + 1, z, "fern");
                } else if (roll < 0.34) {
                    double kind = random.nextDouble();
                    if (v.isAir(x, y + 2, z)) {
                        pick(v, x, y + 1, z, kind < 0.4 ? "tall_grass[half=lower]" : kind < 0.7 ? "peony[half=lower]"
                                : "rose_bush[half=lower]");
                        if (!v.isAir(x, y + 1, z)) {
                            v.set(x, y + 2, z, v.get(x, y + 1, z).replace("half=lower", "half=upper"));
                        }
                    }
                } else if (roll < 0.4 + dense) {
                    pick(v, x, y + 1, z, "poppy");
                } else if (roll < 0.45 + dense) {
                    pick(v, x, y + 1, z, "red_tulip");
                } else if (roll < 0.5 + dense) {
                    pick(v, x, y + 1, z, "pink_tulip");
                } else if (roll < 0.54 + dense) {
                    pick(v, x, y + 1, z, "pink_petals[facing=north,flower_amount=" + (1 + random.nextInt(4)) + "]");
                } else if (roll < 0.555 + dense) {
                    pick(v, x, y + 1, z, "flowering_azalea");
                } else if (roll < 0.565 + dense) {
                    pick(v, x, y + 1, z, "azalea");
                }
            }
        }
    }

    private static boolean isSoil(String state) {
        return state.equals("minecraft:moss_block") || state.equals("minecraft:grass_block")
                || state.equals("minecraft:podzol") || state.equals("minecraft:rooted_dirt");
    }

    private static void pick(Voxels v, int x, int y, int z, String block) {
        if (block != null && v.isAir(x, y, z)) {
            v.set(x, y, z, block);
        }
    }

    /**
     * Cuts the hidden fill: rock more than three blocks from any air, water or timber stays out of the template.
     * What is left is a skin of three blocks round the cavern and round the hill.
     */
    private static void hollow(Voxels v) {
        int sx = MAX_X - MIN_X + 1;
        int sy = MAX_Y - MIN_Y + 1;
        int sz = MAX_Z - MIN_Z + 1;
        boolean[] rock = new boolean[sx * sy * sz];
        v.forEach((x, y, z, state) -> rock[(y - MIN_Y) * sx * sz + (z - MIN_Z) * sx + (x - MIN_X)] = state.equals(ROCK_STATE));
        int[] depth = new int[rock.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int[][] around = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int y = MIN_Y; y <= MAX_Y; y++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                for (int x = MIN_X; x <= MAX_X; x++) {
                    int at = (y - MIN_Y) * sx * sz + (z - MIN_Z) * sx + (x - MIN_X);
                    if (!rock[at]) {
                        continue;
                    }
                    for (int[] side : around) {
                        int nx = x + side[0];
                        int ny = y + side[1];
                        int nz = z + side[2];
                        if (!v.contains(nx, ny, nz) || !rock[(ny - MIN_Y) * sx * sz + (nz - MIN_Z) * sx + (nx - MIN_X)]) {
                            depth[at] = 1;
                            queue.add(at);
                            break;
                        }
                    }
                }
            }
        }
        while (!queue.isEmpty()) {
            int at = queue.poll();
            if (depth[at] >= 3) {
                continue;
            }
            int x = at % sx;
            int z = at / sx % sz;
            int y = at / (sx * sz);
            for (int[] side : around) {
                int nx = x + side[0];
                int ny = y + side[1];
                int nz = z + side[2];
                if (nx < 0 || ny < 0 || nz < 0 || nx >= sx || ny >= sy || nz >= sz) {
                    continue;
                }
                int next = ny * sx * sz + nz * sx + nx;
                if (rock[next] && depth[next] == 0) {
                    depth[next] = depth[at] + 1;
                    queue.add(next);
                }
            }
        }
        for (int at = 0; at < rock.length; at++) {
            if (rock[at] && depth[at] == 0) {
                v.set(at % sx + MIN_X, at / (sx * sz) + MIN_Y, at / sx % sz + MIN_Z, Voxels.AIR);
            }
        }
    }

    /** Blocks the cavern and its rock are made of, mixed in patches of one tone. */
    private static void texture(Voxels v) {
        v.retexture(ROCK, (x, y, z) -> rock(v, x, y, z));
    }

    /**
     * Deepslate low, a tuff band in between and stone above, each boundary wandering by two scales of noise so it
     * never runs level; moss takes the lower faces that open into the cavern in patches, and ore seams and scattered ore
     * show only on faces that open into air.
     */
    private static String rock(Voxels v, int x, int y, int z) {
        // strata tilt a little and wander by three scales of noise, so no boundary runs level
        double height = y - GROUND + 0.2 * x - 0.12 * z + 8 * (noise(x, y, z, 11, 5) - 0.5)
                + 16 * (noise(x, y, z, 29, 6) - 0.5) + 6 * (noise(x, y, z, 5, 7) - 0.5);
        boolean dark = height < -2;
        boolean exposed = exposed(v, x, y, z);
        double m = metric(x, y, z);
        if (exposed && m < 1.25 && y < GROUND + 13 + 8 * (noise(x, y, z, 9, 52) - 0.5) && noise(x, y, z, 8, 51) > 0.46
                && y >= GROUND - 1) {
            return Texture.mix(x, y, z, 3, "moss_block", "mossy_cobblestone", "mossy_cobblestone", "moss_block");
        }
        if (exposed && m < 1.25 && y >= GROUND + 18 && noise(x, y, z, 7, 53) > 0.8) {
            return "moss_block";
        }
        String ore = ore(v, x, y, z);
        if (ore != null) {
            return ore.equals("shroomlight") || !dark ? ore : "deepslate_" + ore;
        }
        if (dark) {
            return Texture.mix(x, y, z, 5, "deepslate", "deepslate", "deepslate", "cobbled_deepslate");
        }
        if (height < 10) {
            return Texture.mix(x, y, z, 5, "tuff", "tuff", "tuff", "cobbled_deepslate", "andesite");
        }
        return Texture.mix(x, y, z, 5, "stone", "stone", "stone", "andesite", "tuff");
    }

    /** Ore for an exposed wall block: three diagonal seams (one with glowing nuggets) and sparse scatter. */
    private static String ore(Voxels v, int x, int y, int z) {
        if (metric(x, y, z) >= 1.25 || !exposed(v, x, y, z)) {
            return null;
        }
        double gold = Math.abs(0.8 * x + 0.6 * y + 5 * (noise(x, y, z, 14, 41) - 0.5) - 14);
        double copper = Math.abs(0.6 * x - 0.8 * z + 5 * (noise(x, y, z, 14, 42) - 0.5) + 20);
        double iron = Math.abs(0.5 * y - 0.85 * z + 5 * (noise(x, y, z, 14, 43) - 0.5) + 6);
        if (gold < 0.9) {
            return noise(x, y, z, 3, 44) > 0.8 ? "shroomlight" : "gold_ore";
        }
        if (copper < 0.8) {
            return "copper_ore";
        }
        if (iron < 0.8) {
            return "iron_ore";
        }
        if (noise(x, y, z, 4, 8) > 0.84) {
            double kind = noise(x, y, z, 9, 9);
            return kind < 0.5 ? "coal_ore" : kind < 0.8 ? "iron_ore" : "copper_ore";
        }
        return null;
    }

    private static boolean exposed(Voxels v, int x, int y, int z) {
        return v.isAir(x + 1, y, z) || v.isAir(x - 1, y, z) || v.isAir(x, y + 1, z) || v.isAir(x, y - 1, z)
                || v.isAir(x, y, z + 1) || v.isAir(x, y, z - 1);
    }

    private static List<Marker> markers() {
        List<Marker> markers = new ArrayList<>();
        for (int d = 1; d <= 11; d += 2) {
            markers.add(new Marker("spawn", 0.5 - d, DECK, MARK_Z, 180.0f));
            markers.add(new Marker("spawn", 0.5 + d, DECK, MARK_Z, 180.0f));
        }
        for (Pen pen : PENS) {
            markers.add(Marker.at("target", pen.x(), pen.y(), pen.z()));
        }
        // swimmers just under the surface, in open water between the stacks and the middle islets
        rail(markers, -5.5, GROUND - 0.6, -14.5, 6.5, GROUND - 0.6, -14.5);
        rail(markers, 0.5, GROUND - 0.6, -21.0, 0.5, GROUND - 0.6, -16.5);
        // walkers on the decks
        for (Track track : TRACKS) {
            double z = track.row() + 0.5;
            rail(markers, track.from(), track.y(), z, track.to(), track.y(), z);
        }
        // bats
        rail(markers, -13.0, GROUND + 10.5, -9.5, 14.0, GROUND + 10.5, -9.5);
        rail(markers, 16.0, GROUND + 13.0, -21.5, -15.0, GROUND + 13.0, -25.5);
        rail(markers, -14.0, GROUND + 11.5, -30.5, 15.0, GROUND + 11.5, -30.5);
        for (double x : new double[]{-11.0, 12.0}) {
            markers.add(new Marker("golden", x, TRACKS.get(0).y(), TRACKS.get(0).row() + 1.5, 90.0f));
        }
        for (double x : new double[]{-10.5, 11.5}) {
            markers.add(new Marker("golden", x, TRACKS.get(1).y(), TRACKS.get(1).row() + 1.5, 90.0f));
        }
        for (double x : PICKUPS) {
            markers.add(Marker.at("pickup", x, DECK + 1, PAD_Z));
        }
        return markers;
    }

    private static void rail(List<Marker> markers, double x0, double y0, double z0, double x1, double y1, double z1) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(x1 - x0), z1 - z0));
        markers.add(new Marker("rail_start", x0, y0, z0, yaw));
        markers.add(new Marker("rail_end", x1, y1, z1, yaw));
    }
}
