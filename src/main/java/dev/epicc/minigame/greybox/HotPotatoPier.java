package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Hot Potato stand-in, a sunny harbour market, 51 wide and 41 deep inside its sea walls. A broad oak deck runs along the
 * north side in front of a row of warehouse fronts, the harbour master's house with its raised gallery, and a net loft;
 * the fish market on its west half, the cargo on its east half and the crane on its east corner give something to
 * juke round. Spawn and the twelve starts stand in the middle, which stays clear.
 * <p>
 * Three finger piers, seven wide and twenty-one long, run south from the deck with three wide water channels
 * between them; sandstone quays, nine wide, line the west and east walls behind three wide slips. A moored fishing boat
 * fills the berth between the first two piers and joins them with a gangplank on each side, a footbridge joins the
 * second and third pier, one more joins each outer pier to its quay, and the harbour master's gallery at +3 is the
 * last circuit with a stair at each end. A rowing boat is moored in each slip for scenery. The water is two deep over a
 * sea bed that climbs to every flight of steps, so whoever falls in, swimming or walking along the bed, reaches a
 * flight within a few blocks: every channel and slip has one at its head, one at its mouth and one at least every
 * eight blocks along each of its edges, the pier tips have one each, and every flight comes with a submerged first
 * step. Moored ships on the outer sea, a barred harbour mouth and a row of town houses close the box in; none of them
 * can be climbed.
 * <p>
 * One palette: oak and birch with dark oak, sandstone as the light colour, and red and white only on awnings and trims.
 * <p>
 * Markers: {@code spawn} are twelve starts spread round the middle of the deck in ring order, facing the spawn
 * point, so that {@link dev.epicc.minigame.ArenaSpawns#spread} places any party size evenly.
 */
public final class HotPotatoPier {

    public static final String ID = "hot_potato@pier";
    public static final String TEMPLATE = "hot_potato_pier";

    /** Walking level of every deck, pier and quay; the planks are the block below. */
    static final int GROUND = 64;
    /** Row of the top water blocks, one under the planks of a pier. */
    static final int WATER = GROUND - 2;
    /** Top row of the sea bed: the water is two deep, so a bot that sinks walks on rises of half a block. */
    static final int BED = GROUND - 4;
    /** Walking level of the harbour master's gallery. */
    static final int GALLERY = GROUND + 3;
    /** Play cells run from LOW to HIGH on x; the walls stand one block outside. */
    static final int LOW = -25;
    static final int HIGH = 25;
    /** Last row of the main deck; water, piers and quays start one row south of it. */
    static final int QUAY = -8;
    /** Last row of the piers. */
    static final int TIP = 13;
    /** Last play row, two rows of moat behind the pier tips; the south sea wall stands behind it. */
    static final int SOUTH = TIP + 2;
    /** First row of the outer sea behind the south wall. */
    static final int OUTER = SOUTH + 3;
    /** Rows of the fishing boat's berth. */
    static final int BERTH_NORTH = 3;
    static final int BERTH_SOUTH = 12;
    /** West and east edge of each finger pier. */
    static final int[][] PIERS = {{-13, -7}, {-3, 3}, {7, 13}};
    /** Last column of the west quay and first column of the east one. */
    static final int WEST_QUAY = -17;
    static final int EAST_QUAY = 17;
    /** West and east column and first and last row of the footbridges at deck level. */
    static final int[][] BRIDGES = {{-16, -14, 10, 12}, {4, 6, 9, 11}, {14, 16, 10, 12}};
    /** The circle round it is clear to a radius of five. */
    static final double SPAWN_X = 0.5;
    static final double SPAWN_Z = -15.5;

    private static final int STARTS = 12;
    private static final double RING_X = 10.0;
    private static final double RING_Z = 6.0;
    private static final int RING_STEPS = 3600;
    /** Front plane of the north wall, and of the frontages turned onto the west and east walls. */
    private static final int FACE = LOW - 1;
    /** Gallery rows in front of the harbour master's house, and its first column. */
    private static final int GALLERY_Z0 = LOW;
    private static final int GALLERY_Z1 = LOW + 3;
    private static final int GALLERY_X0 = 10;
    private static final int ROOF = GALLERY + 4;

    private static final String DARK = "dark_oak_planks";
    private static final String OAK = "oak_planks";
    private static final String BIRCH = "birch_planks";
    private static final String FENCE = "dark_oak_fence";
    private static final String STAIRS = "oak_stairs";
    private static final String ROOF_STAIRS = "dark_oak_stairs";
    private static final String SAND = "smooth_sandstone";
    private static final String SAND_STAIRS = "smooth_sandstone_stairs";
    private static final String SAND_SLAB = "smooth_sandstone_slab";
    /** The accent pair: awnings, trims and the lighthouse only. */
    private static final String RED = "red_wool";
    private static final String WHITE = "white_wool";
    private static final String LANTERN = "lantern";
    private static final String CHAIN = "iron_chain[axis=y]";
    private static final String LOG = "stripped_dark_oak_log[axis=y]";
    private static final String BARREL = "barrel[facing=up]";

    /** Walls of a building as a mix of one tone, with the frame, roof stairs and ridge that go with it. */
    private record Style(String[] wall, String frame, String roof, String cap) {
    }

    private static final Style BIRCH_HALL = new Style(new String[]{BIRCH, BIRCH, BIRCH, OAK}, "stripped_dark_oak_log", ROOF_STAIRS, DARK);
    private static final Style OAK_HALL = new Style(new String[]{OAK, OAK, BIRCH}, "stripped_dark_oak_log", ROOF_STAIRS, DARK);
    private static final Style SAND_HALL = new Style(new String[]{SAND, SAND, "cut_sandstone"}, "stripped_dark_oak_log",
            ROOF_STAIRS, DARK);

    /**
     * A building with its front on the face row and its ridge along z (gable) or x, the centres of its ground doors
     * and whether it gets rows of glowing windows.
     */
    private record Hall(int x0, int x1, int eave, boolean gable, Style style, boolean windows, int... doors) {
    }

    private final Voxels v;
    private final List<Turn> turns = new ArrayList<>();
    /** Arc length of the ring of starts, from its east end round to angle {@code i}. */
    private final double[] ring = new double[RING_STEPS + 1];

    private HotPotatoPier(Voxels v) {
        this.v = v;
        v.quarters(0, 0, turns::add);
        for (int i = 1; i <= RING_STEPS; i++) {
            double a = Math.toRadians(360.0 * i / RING_STEPS);
            double b = Math.toRadians(360.0 * (i - 1) / RING_STEPS);
            ring[i] = ring[i - 1] + Math.hypot(RING_X * (Math.cos(a) - Math.cos(b)), RING_Z * (Math.sin(a) - Math.sin(b)));
        }
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-44, GROUND - 8, -44, 44, GROUND + 38, 38);
        HotPotatoPier pier = new HotPotatoPier(v);
        pier.sea();
        pier.walls();
        pier.ground();
        pier.piers();
        pier.bridges();
        pier.boat();
        pier.landings();
        pier.frontages();
        pier.gallery();
        pier.town();
        pier.ships();
        pier.crane();
        pier.market();
        pier.quayside();
        pier.cargo();
        pier.lamps();
        pier.outskirts();
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, SPAWN_X, GROUND, SPAWN_Z, 0.0f, 10.0f,
                LOW - 1, GROUND - 7, LOW - 1, HIGH + 1, GROUND + 16, SOUTH + 1);
        return new GreyboxMap(ID, "Bến Tàu", arena, v, pier.markers());
    }

    static boolean pierColumn(int x) {
        for (int[] pier : PIERS) {
            if (x >= pier[0] && x <= pier[1]) {
                return true;
            }
        }
        return false;
    }

    /** The hull of the fishing boat fills the berth between the first two piers. */
    static boolean boat(int x, int z) {
        return x >= -7 && x <= -3 && z >= BERTH_NORTH && z <= BERTH_SOUTH;
    }

    /** The three cells on each side of the boat where a gangplank of stairs links its deck to a pier. */
    static boolean gangplank(int x, int z) {
        return (x == -8 || x == -2) && z >= 7 && z <= 9;
    }

    static boolean bridge(int x, int z) {
        for (int[] b : BRIDGES) {
            if (x >= b[0] && x <= b[1] && z >= b[2] && z <= b[3]) {
                return true;
            }
        }
        return false;
    }

    static boolean quay(int x, int z) {
        return z > QUAY && z <= SOUTH && (x <= WEST_QUAY || x >= EAST_QUAY);
    }

    /** The middle of each pier's tip, which steps down into the moat instead of ending in a drop. */
    static boolean tipSteps(int x, int z) {
        return z == TIP && (x >= -11 && x <= -9 || x >= -1 && x <= 1 || x >= 9 && x <= 11);
    }

    static boolean pier(int x, int z) {
        return z > QUAY && z <= TIP && pierColumn(x) && !boat(x, z) && !gangplank(x, z) && !tipSteps(x, z);
    }

    /** Deck level planks or stone anywhere in the box: main deck, quay, finger pier or footbridge. */
    static boolean floor(int x, int z) {
        if (x < LOW || x > HIGH || z < LOW || z > SOUTH) {
            return false;
        }
        return z <= QUAY || quay(x, z) || pier(x, z) || bridge(x, z);
    }

    /** A floor cell with something other than floor at its side, the water or the boat. */
    static boolean rim(int x, int z) {
        for (Facing facing : Facing.values()) {
            int nx = x + facing.dx();
            int nz = z + facing.dz();
            if (nz > QUAY && nx >= LOW && nx <= HIGH && nz <= SOUTH && !floor(nx, nz)) {
                return true;
            }
        }
        return false;
    }

    // ---- textures ----

    private static String planks(int x, int y, int z) {
        String base = Texture.mix(x, y, z, 6, BIRCH, BIRCH, OAK);
        return Texture.mix(x, y, z, 4, base, base, base, base, base, "stripped_oak_wood");
    }

    private static String stone(int x, int y, int z) {
        String base = Texture.mix(x, y, z, 6, SAND, SAND, "cut_sandstone");
        return Texture.mix(x, y, z, 3, base, base, base, "sandstone");
    }

    private static String piles(int x, int y, int z) {
        return Texture.mix(x, y, z, 3, DARK, DARK, "stripped_dark_oak_log[axis=y]");
    }

    private static String rock(int x, int y, int z) {
        String base = Texture.mix(x, y, z, 5, "sandstone", "sandstone", SAND);
        return Texture.mix(x, y, z, 2, base, base, base, "cut_sandstone");
    }

    /** Surface of a floor cell: planks, dark oak beams along the water on piers and bridges, sandstone paving and kerb on the quays. */
    private static String top(int x, int z) {
        if (rim(x, z)) {
            return z <= QUAY || quay(x, z) ? SAND : DARK;
        }
        return quay(x, z) ? stone(x, GROUND - 1, z) : planks(x, GROUND - 1, z);
    }

    // ---- water and walls ----

    private void sea() {
        for (int x = LOW - 1; x <= HIGH + 1; x++) {
            for (int z = QUAY + 1; z <= SOUTH + 2; z++) {
                bed(x, z);
            }
        }
        v.fill(LOW, BED + 1, QUAY + 1, HIGH, WATER, SOUTH, "water");
        v.fill(-4, BED + 1, SOUTH + 1, 4, WATER, SOUTH + 2, "water");
        for (int x = -34; x <= 34; x++) {
            for (int z = OUTER; z <= OUTER + 16; z++) {
                bed(x, z);
            }
        }
        v.fill(-34, BED + 1, OUTER, 34, WATER, OUTER + 16, "water");
    }

    private void bed(int x, int z) {
        v.set(x, BED - 1, z, "sandstone");
        v.set(x, BED, z, Texture.mix(x, BED, z, 4, "sand", "sand", "sand", "sandstone"));
    }

    /** West, east and south sea walls; the south one has the barred harbour mouth in the middle. */
    private void walls() {
        for (int y = BED - 1; y <= GROUND + 2; y++) {
            for (int z = QUAY + 1; z <= SOUTH + 2; z++) {
                v.set(LOW - 1, y, z, stone(LOW - 1, y, z));
                v.set(HIGH + 1, y, z, stone(HIGH + 1, y, z));
            }
            for (int x = LOW - 1; x <= HIGH + 1; x++) {
                if (Math.abs(x) > 4) {
                    for (int z = SOUTH + 1; z <= SOUTH + 2; z++) {
                        v.set(x, y, z, stone(x, y, z));
                    }
                }
            }
        }
        v.fill(-4, BED + 1, SOUTH + 1, 4, GROUND + 2, SOUTH + 1, "iron_bars");
        v.fill(-5, GROUND + 3, SOUTH + 1, 5, GROUND + 4, SOUTH + 2, "cut_sandstone");
        // the gate towers and their lights
        for (int side : new int[]{-1, 1}) {
            int x = side * 6;
            v.fill(x - 1, BED - 1, SOUTH + 1, x + 1, GROUND + 8, SOUTH + 2, "cut_sandstone");
            v.fill(x - 1, GROUND + 9, SOUTH + 1, x + 1, GROUND + 9, SOUTH + 2, SAND);
            v.fill(x, GROUND + 10, SOUTH + 1, x, GROUND + 10, SOUTH + 1, "sea_lantern");
            v.set(x, GROUND + 11, SOUTH + 1, LANTERN);
        }
        // coping over the sea walls, with a lamp post every ten blocks
        for (int z = QUAY + 1; z <= SOUTH + 2; z++) {
            v.set(LOW - 1, GROUND + 3, z, Blocks.slab(SAND_SLAB, false));
            v.set(HIGH + 1, GROUND + 3, z, Blocks.slab(SAND_SLAB, false));
            if ((z + 6) % 10 == 0 && z < SOUTH) {
                for (int x : new int[]{LOW - 1, HIGH + 1}) {
                    v.fill(x, GROUND + 4, z, x, GROUND + 5, z, FENCE);
                    v.set(x, GROUND + 6, z, LANTERN);
                }
            }
        }
        for (int x = LOW - 1; x <= HIGH + 1; x++) {
            if (Math.abs(x) > 6) {
                v.set(x, GROUND + 3, SOUTH + 1, Blocks.slab(SAND_SLAB, false));
            }
        }
    }

    // ---- decks ----

    /** Main deck and the two quays: stone below, planks on top, a stone kerb where the water starts. */
    private void ground() {
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= SOUTH; z++) {
                if (z > QUAY && !quay(x, z)) {
                    continue;
                }
                for (int y = BED - 1; y < GROUND - 1; y++) {
                    v.set(x, y, z, stone(x, y, z));
                }
                v.set(x, GROUND - 1, z, top(x, z));
            }
        }
    }

    private void piers() {
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = QUAY + 1; z <= TIP; z++) {
                if (!pier(x, z)) {
                    continue;
                }
                for (int y = BED; y <= WATER; y++) {
                    v.set(x, y, z, piles(x, y, z));
                }
                v.set(x, GROUND - 1, z, top(x, z));
            }
        }
    }

    /** Planks at deck level over the water, with the sea bed still walkable under them. */
    private void bridges() {
        for (int[] b : BRIDGES) {
            for (int x = b[0]; x <= b[1]; x++) {
                for (int z = b[2]; z <= b[3]; z++) {
                    v.set(x, GROUND - 1, z, top(x, z));
                }
            }
        }
    }

    // ---- boat, steps ----

    /**
     * The fishing boat in its berth: five wide with a three wide deck one block under the piers, a cabin at the
     * stern and a closed bow. Its sides are three high except where a gangplank of stairs from each pier opens them.
     */
    private void boat() {
        for (int z = BERTH_NORTH; z <= BERTH_SOUTH; z++) {
            for (int x = -7; x <= -3; x++) {
                boolean side = x == -7 || x == -3 || z == BERTH_NORTH || z >= 11;
                boolean gate = z >= 7 && z <= 9 && (x == -7 || x == -3);
                for (int y = WATER - 2; y <= GROUND + 1; y++) {
                    if (y < WATER || side && !gate) {
                        v.set(x, y, z, hull(y));
                    } else if (y == WATER) {
                        v.set(x, y, z, planks(x, y, z));
                    }
                }
            }
        }
        // the gangplanks climb from the deck of the boat to the edge of each pier, three wide
        for (int z = 7; z <= 9; z++) {
            v.fill(-8, BED, z, -8, WATER - 1, z, DARK);
            v.set(-8, WATER, z, Blocks.stairs(STAIRS, Facing.WEST, false));
            v.fill(-2, BED, z, -2, WATER - 1, z, DARK);
            v.set(-2, WATER, z, Blocks.stairs(STAIRS, Facing.EAST, false));
        }
        // the cabin with its roof, mast and boom
        v.fill(-6, GROUND - 1, 4, -4, GROUND + 1, 5, BIRCH);
        v.fill(-6, GROUND + 2, 4, -4, GROUND + 2, 5, DARK);
        v.set(-6, GROUND, 5, "glass_pane");
        v.set(-4, GROUND, 5, "glass_pane");
        v.set(-5, GROUND - 1, 5, DARK);
        v.set(-5, GROUND, 5, DARK);
        v.fill(-5, GROUND + 3, 4, -5, GROUND + 12, 4, LOG);
        v.fill(-6, GROUND + 7, 4, -4, GROUND + 7, 4, Blocks.axis("stripped_dark_oak_log", 'x'));
        v.line(-5, GROUND + 11, 5, -5, GROUND + 4, 10, Blocks.axis("dark_oak_log", 'z'));
        v.set(-5, GROUND + 13, 4, LANTERN);
        // the bowsprit over the mouth of the channel, with a lantern at its tip
        v.fill(-5, GROUND + 2, BERTH_SOUTH, -5, GROUND + 2, TIP + 1, Blocks.axis("dark_oak_log", 'z'));
        v.set(-5, GROUND + 1, TIP + 1, Blocks.hanging(LANTERN));
        v.set(-5, GROUND + 2, BERTH_SOUTH - 1, LANTERN);
    }

    private static String hull(int y) {
        if (y <= WATER) {
            return DARK;
        }
        return y == GROUND - 1 ? RED : y == GROUND ? WHITE : DARK;
    }

    /**
     * A rowing boat moored along a pier in a slip, as scenery: two wide, six long, raised at the bow and stern, a
     * red gunwale on the outer side, a barrel and a lantern post. {@code inner} is the column against the pier, which
     * stays open so that the deck, one block under the pier, is reached by a hop down. The column beyond it stays
     * water. The hull is solid down to the sea bed, so nothing is left to swim under.
     */
    private void rowboat(int inner, int outer, int z0) {
        for (int z = z0; z < z0 + 6; z++) {
            for (int x : new int[]{inner, outer}) {
                v.fill(x, BED + 1, z, x, WATER - 1, z, DARK);
                v.set(x, WATER, z, OAK);
                boolean end = z == z0 || z == z0 + 5;
                if (end) {
                    v.set(x, GROUND - 1, z, Blocks.stairs(STAIRS, z == z0 ? Facing.SOUTH : Facing.NORTH, false));
                } else if (x == outer) {
                    v.set(x, GROUND - 1, z, RED);
                }
            }
        }
        v.set(inner, GROUND - 1, z0 + 3, BARREL);
        v.set(outer, GROUND, z0, FENCE);
        v.set(outer, GROUND + 1, z0, LANTERN);
    }

    /**
     * Every flight of steps up out of the water as {x, z, ordinal of the direction it climbs}: at the head and at the
     * mouth of every channel and slip, on the pier tips, and along the edges so that no stretch of an edge is longer
     * than eight blocks without one. Each has a first step on the sea bed in front of it, so that a bot walking along
     * the bed meets rises of half a block up to the planks. The two sides of a slip stagger by one row, because
     * their first steps share the middle column; the rowing boats lie between them.
     */
    static List<int[]> flights() {
        List<int[]> flights = new ArrayList<>();
        for (int[] span : new int[][]{{-16, -14}, {-6, -4}, {4, 6}, {14, 16}}) {
            for (int x = span[0]; x <= span[1]; x++) {
                flights.add(new int[]{x, QUAY + 1, Facing.NORTH.ordinal()});
            }
        }
        for (int[] span : new int[][]{{-11, -9}, {-1, 1}, {9, 11}}) {
            for (int x = span[0]; x <= span[1]; x++) {
                flights.add(new int[]{x, TIP, Facing.NORTH.ordinal()});
            }
        }
        int west = Facing.WEST.ordinal();
        int east = Facing.EAST.ordinal();
        for (int[] single : new int[][]{{-6, TIP, west}, {6, TIP, east}, {-16, TIP + 1, west}, {16, TIP + 1, east},
                {-16, 0, west}, {-16, 8, west}, {-14, 1, east}, {-14, 9, east},
                {-6, -1, west}, {-4, -3, east}, {-4, 2, east},
                {4, 0, west}, {4, 8, west}, {6, -1, east}, {6, 5, east},
                {14, 1, west}, {14, 9, west}, {16, 0, east}, {16, 8, east}}) {
            flights.add(single);
        }
        return flights;
    }

    /** Sandstone stairs on the quays and at the heads, oak ones on the piers. */
    private void landings() {
        for (int[] f : flights()) {
            flight(f[0], f[1], Facing.values()[f[2]], f[1] == QUAY + 1 || Math.abs(f[0]) == 16 ? SAND_STAIRS : STAIRS);
        }
        rowboat(-14, -15, 2);
        rowboat(14, 15, 2);
    }

    /** A stair at the water row on a post, and in front of it on the sea bed the same stair one step lower. */
    private void flight(int x, int z, Facing ascent, String stairs) {
        v.fill(x, BED + 1, z, x, WATER - 1, z, DARK);
        v.set(x, WATER, z, Blocks.stairs(stairs, ascent, false));
        v.set(x - ascent.dx(), BED + 1, z - ascent.dz(), Blocks.stairs(stairs, ascent, false));
    }

    // ---- frontages ----

    /** The three warehouse fronts, the harbour master's house and tower, the net loft and the customs house. */
    private void frontages() {
        Turn north = turns.get(0);
        hall(north, FACE, 10, new Hall(-26, -15, 71, true, BIRCH_HALL, true, -20));
        hall(north, FACE, 10, new Hall(-14, -2, 72, true, OAK_HALL, true, -6));
        hall(north, FACE, 10, new Hall(-1, 9, 71, true, BIRCH_HALL, true, 4));
        // net loft on the west, customs house on the east: the north frame turned a quarter either way
        hall(turns.get(3), FACE, 10, new Hall(8, 25, 71, false, OAK_HALL, true, 12, 18));
        hall(turns.get(1), FACE, 10, new Hall(-25, -8, 74, false, BIRCH_HALL, true, -15));
        // the harbour master's house: shop windows under the gallery, doors above it, a tower at its west end
        hall(north, FACE, 9, new Hall(10, 26, 71, false, SAND_HALL, false));
        for (int x : new int[]{16, 20, 24}) {
            window(north, x, GROUND, 2, 2, FACE, false);
        }
        door(north, 18, GALLERY, 4, FACE, SAND_HALL);
        door(north, 23, GALLERY, 4, FACE, SAND_HALL);
        tower(north);
    }

    private void paint(Turn turn, int x0, int y0, int z0, int x1, int y1, int z1, Voxels.Painter painter) {
        for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    turn.set(x, y, z, painter.at(x, y, z));
                }
            }
        }
    }

    /** A solid hall behind {@code face} with plinth, pilasters, doors, glowing windows and a roof. */
    private void hall(Turn t, int face, int depth, Hall h) {
        Style s = h.style();
        int back = face - depth + 1;
        paint(t, h.x0(), GROUND - 1, back, h.x1(), h.eave(), face, (x, y, z) -> Texture.mix(x, y, z, 3, s.wall()));
        paint(t, h.x0(), GROUND - 1, face - 1, h.x1(), GROUND + 1, face, HotPotatoPier::stone);
        boolean front = face == FACE;
        for (int x = h.x0(); x <= h.x1(); x += 5) {
            t.fill(x, GROUND + 2, face, x, h.eave(), face, s.frame());
        }
        t.fill(h.x1(), GROUND + 2, face, h.x1(), h.eave(), face, s.frame());
        t.fill(h.x0(), h.eave(), face, h.x1(), h.eave(), face, Blocks.axis(s.frame(), t.axis('x')));
        for (int x = h.x0() + 2; h.windows() && x + 1 <= h.x1() - 2; x += 4) {
            boolean free = true;
            for (int xc : h.doors()) {
                free &= x > xc + 3 || x + 1 < xc - 3;
            }
            if (free) {
                window(t, x, h.eave() - 4, 2, 2, face, front);
            }
        }
        for (int xc : h.doors()) {
            door(t, xc, GROUND, 5, face, s);
            awning(t, xc - 2, xc + 2, GROUND + 6, face + 1, face + 2);
        }
        if (h.gable()) {
            gable(t, face, back, h);
        } else {
            longRoof(t, face, back, h);
        }
    }

    /** Dark leaves with a split, between two posts and a lintel that stand out from the wall, and a lantern. */
    private void door(Turn t, int xc, int base, int height, int face, Style s) {
        t.fill(xc - 1, base, face, xc + 1, base + height - 1, face, DARK);
        t.fill(xc, base, face, xc, base + height - 1, face, "stripped_dark_oak_log");
        t.fill(xc - 2, base, face + 1, xc - 2, base + height, face + 1, s.frame());
        t.fill(xc + 2, base, face + 1, xc + 2, base + height, face + 1, s.frame());
        t.fill(xc - 1, base + height, face + 1, xc + 1, base + height, face + 1, Blocks.axis(s.frame(), t.axis('x')));
        t.set(xc, base + height - 1, face + 1, Blocks.hanging(LANTERN));
    }

    /**
     * Glass over a warm light, so that the windows glow. On a front that players walk along it gets a sandstone sill
     * and open dark oak shutters, all above head height.
     */
    private void window(Turn t, int x, int y, int w, int h, int face, boolean relief) {
        t.fill(x, y, face, x + w - 1, y + h - 1, face, "glass_pane");
        t.fill(x, y, face - 1, x + w - 1, y + h - 1, face - 1, "ochre_froglight");
        if (!relief) {
            return;
        }
        t.fill(x, y - 1, face + 1, x + w - 1, y - 1, face + 1, Blocks.slab(SAND_SLAB, false));
        String shutter = "dark_oak_trapdoor[facing=" + t.face(Facing.SOUTH).id() + ",half=bottom,open=true]";
        t.fill(x - 1, y, face + 1, x - 1, y + h - 1, face + 1, shutter);
        t.fill(x + w, y, face + 1, x + w, y + h - 1, face + 1, shutter);
    }

    /** Boards of the accent pair side by side along x: an awning, or the valance of a roof. */
    private void awning(Turn t, int x0, int x1, int y, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            t.fill(x, y, z0, x, y, z1, (x - x0) % 2 == 0 ? RED : WHITE);
        }
    }

    /** Ridge along z: two slopes over the width, a solid gable on each end and a hoist beam on the front. */
    private void gable(Turn t, int face, int back, Hall h) {
        Style s = h.style();
        for (int i = 0; h.x0() - 1 + i <= h.x1() + 1 - i; i++) {
            int xl = h.x0() - 1 + i;
            int xr = h.x1() + 1 - i;
            int y = h.eave() + i;
            for (int z = back; z <= face + 1; z++) {
                if (xl == xr) {
                    t.set(xl, y, z, s.cap());
                    continue;
                }
                t.set(xl, y, z, Blocks.stairs(s.roof(), t.face(Facing.EAST), false));
                t.set(xr, y, z, Blocks.stairs(s.roof(), t.face(Facing.WEST), false));
            }
            if (i > 0 && h.x0() + i <= h.x1() - i) {
                paint(t, h.x0() + i, y, face - 1, h.x1() - i, y, face, (x, yy, z) -> Texture.mix(x, yy, z, 3, s.wall()));
                paint(t, h.x0() + i, y, back, h.x1() - i, y, back + 1, (x, yy, z) -> Texture.mix(x, yy, z, 3, s.wall()));
            }
        }
        int mid = (h.x0() + h.x1()) / 2;
        int apex = h.eave() + (h.x1() - h.x0() + 2) / 2;
        window(t, mid, h.eave() + 2, 2, 2, face, face == FACE);
        t.fill(mid, apex - 2, face + 1, mid, apex - 2, face + 3, Blocks.axis("stripped_dark_oak_log", t.axis('z')));
        t.fill(mid, apex - 5, face + 3, mid, apex - 3, face + 3, CHAIN);
        t.set(mid, apex - 6, face + 3, BARREL);
    }

    /** Ridge along x: a slope to the front and one to the back, solid ends. */
    private void longRoof(Turn t, int face, int back, Hall h) {
        Style s = h.style();
        for (int i = 0; face + 1 - i >= back - 1 + i; i++) {
            int zf = face + 1 - i;
            int zb = back - 1 + i;
            int y = h.eave() + i;
            for (int x = h.x0() - 1; x <= h.x1() + 1; x++) {
                if (zf == zb) {
                    t.set(x, y, zf, s.cap());
                    continue;
                }
                t.set(x, y, zf, Blocks.stairs(s.roof(), t.face(Facing.NORTH), false));
                t.set(x, y, zb, Blocks.stairs(s.roof(), t.face(Facing.SOUTH), false));
            }
            for (int end : new int[]{h.x0(), h.x1()}) {
                if (i > 0 && zb + 1 <= zf - 1) {
                    t.fill(end, y, zb + 1, end, y, zf - 1, s.wall()[0]);
                }
            }
        }
    }

    /** The harbour master's tower at the west end of the gallery, with a lit room under a stepped roof. */
    private void tower(Turn t) {
        paint(t, 10, GROUND - 1, FACE - 5, 14, GROUND + 14, FACE, (x, y, z) -> Texture.mix(x, y, z, 3, SAND_HALL.wall()));
        paint(t, 10, GROUND - 1, FACE - 1, 14, GROUND + 1, FACE, HotPotatoPier::stone);
        for (int y = GROUND + 2; y <= GROUND + 14; y++) {
            for (int x : new int[]{10, 14}) {
                t.fill(x, y, FACE - 5, x, y, FACE, "stripped_dark_oak_log");
            }
        }
        window(t, 12, GROUND + 5, 1, 3, FACE, true);
        window(t, 12, GROUND + 10, 1, 3, FACE, true);
        t.fill(9, GROUND + 15, FACE - 6, 15, GROUND + 15, FACE + 1, Blocks.slab(SAND_SLAB, false));
        t.fill(11, GROUND + 16, FACE - 4, 13, GROUND + 18, FACE - 2, "glass");
        t.fill(12, GROUND + 16, FACE - 3, 12, GROUND + 18, FACE - 3, "ochre_froglight");
        for (int i = 0; i < 3; i++) {
            t.fill(10 + i, GROUND + 19 + i, FACE - 5 + i, 14 - i, GROUND + 19 + i, FACE - 1 - i, DARK);
        }
        t.fill(12, GROUND + 22, FACE - 3, 12, GROUND + 24, FACE - 3, "lightning_rod");
    }

    // ---- the harbour master's gallery ----

    /**
     * The gallery at +3 along the front of the harbour master's house: a deck on posts with a rail, a flight at each
     * end and a roof over it, so that the walkway and the arcade under it are one more ring to run.
     */
    private void gallery() {
        for (int x = GALLERY_X0; x <= HIGH; x++) {
            for (int z = GALLERY_Z0; z <= GALLERY_Z1; z++) {
                v.set(x, GALLERY - 1, z, planks(x, GALLERY - 1, z));
            }
            v.set(x, GALLERY - 1, GALLERY_Z1, DARK);
        }
        for (int x : new int[]{14, 18}) {
            v.fill(x, GROUND, GALLERY_Z1, x, GALLERY - 2, GALLERY_Z1, LOG);
            v.fill(x, GALLERY, GALLERY_Z1, x, GALLERY + 3, GALLERY_Z1, FENCE);
        }
        // rail along the south edge, open over the east flight and in a gap in the middle
        for (int x = GALLERY_X0; x <= 21; x++) {
            if (x < 15 || x > 17) {
                v.set(x, GALLERY, GALLERY_Z1, FENCE);
            }
        }
        for (int x = GALLERY_X0; x <= HIGH; x++) {
            for (int z = GALLERY_Z0; z <= GALLERY_Z1; z++) {
                v.set(x, ROOF, z, Blocks.slab("dark_oak_slab", false));
            }
        }
        awning(turns.get(0), GALLERY_X0, HIGH, ROOF, GALLERY_Z1 + 1, GALLERY_Z1 + 1);
        for (int x : new int[]{12, 16, 20, 24}) {
            v.set(x, ROOF - 1, GALLERY_Z1 - 1, Blocks.hanging(LANTERN));
        }
        // the west flight climbs east at the foot of the tower, the east one north over the end of the deck
        for (int z = GALLERY_Z0; z <= GALLERY_Z1; z++) {
            v.fill(GALLERY_X0 - 1, GROUND, z, GALLERY_X0 - 1, GALLERY - 3, z, OAK);
            v.set(GALLERY_X0 - 1, GALLERY - 2, z, Blocks.stairs(STAIRS, Facing.EAST, false));
            v.set(GALLERY_X0 - 2, GALLERY - 3, z, Blocks.stairs(STAIRS, Facing.EAST, false));
        }
        for (int x = 22; x <= HIGH; x++) {
            v.fill(x, GROUND, GALLERY_Z1 + 1, x, GALLERY - 3, GALLERY_Z1 + 1, OAK);
            v.set(x, GALLERY - 2, GALLERY_Z1 + 1, Blocks.stairs(STAIRS, Facing.NORTH, false));
            v.set(x, GALLERY - 3, GALLERY_Z1 + 2, Blocks.stairs(STAIRS, Facing.NORTH, false));
        }
    }

    // ---- town and scenery beyond the walls ----

    /** Houses behind the west and east sea walls, with their windows lit towards the harbour. */
    private void town() {
        // local x of a quarter turned frame is the row along the wall: west rows run -x, east rows +x
        Hall[] west = {new Hall(-4, 3, 70, false, BIRCH_HALL, true), new Hall(-10, -5, 72, false, OAK_HALL, true),
                new Hall(-17, -11, 70, false, BIRCH_HALL, true)};
        for (Hall h : west) {
            hall(turns.get(3), FACE - 1, 9, h);
        }
        Hall[] east = {new Hall(-4, 2, 71, false, OAK_HALL, true), new Hall(3, 9, 70, false, BIRCH_HALL, true),
                new Hall(10, 17, 72, false, OAK_HALL, true)};
        for (Hall h : east) {
            hall(turns.get(1), FACE - 1, 9, h);
        }
    }

    /** Sand cliffs round the outer sea with palms on them, a lighthouse on an islet and the harbour mouth's beacon. */
    private void outskirts() {
        for (int x = -44; x <= 44; x++) {
            for (int z = OUTER; z <= OUTER + 18; z++) {
                int top = cliffTop(x, z);
                for (int y = BED - 1; y <= top; y++) {
                    v.set(x, y, z, y == top && top > WATER + 2 ? "moss_block" : rock(x, y, z));
                }
            }
        }
        for (int[] at : new int[][]{{-40, OUTER + 6}, {-37, OUTER + 12}, {-30, OUTER + 14}, {-21, OUTER + 14},
                {-8, OUTER + 13}, {7, OUTER + 14}, {19, OUTER + 13}, {30, OUTER + 14}, {37, OUTER + 11},
                {41, OUTER + 5}}) {
            int top = cliffTop(at[0], at[1]);
            if (top > WATER + 2) {
                palm(at[0], top + 1, at[1], 5 + Math.floorMod(at[0], 3));
            }
        }
        // lighthouse on an islet west of the mouth
        v.cone(-14, GROUND, OUTER + 5, 5, 7, "stone");
        v.retexture("minecraft:stone", HotPotatoPier::rock);
        palm(-10, GROUND + 1, OUTER + 5, 5);
        for (int y = GROUND + 1; y <= GROUND + 17; y++) {
            v.cylinder(-14, y, y, OUTER + 5, 2, y % 6 < 3 ? WHITE : RED);
        }
        v.cylinder(-14, GROUND + 18, GROUND + 18, OUTER + 5, 3, SAND);
        v.cylinder(-14, GROUND + 19, GROUND + 21, OUTER + 5, 1, "glass");
        v.fill(-14, GROUND + 19, OUTER + 5, -14, GROUND + 21, OUTER + 5, "sea_lantern");
        v.cone(-14, GROUND + 25, OUTER + 5, 3, 3, DARK);
    }

    /**
     * Top row of the sand cliff at a column of the outer sea, or {@code BED} where there is open water. The outline
     * wanders and the height falls away towards the edge, so no cliff ends in a sheer wall.
     */
    private static int cliffTop(int x, int z) {
        int shore = OUTER + 10;
        int far = OUTER + 18;
        if (Math.abs(x) < 34 && z < shore) {
            return BED;
        }
        double edge = Math.min(44 - Math.abs(x), far - z) + (Texture.noise(x, 5, z, 9) - 0.5) * 8.0;
        double lift = Math.clamp(edge / 9.0, 0.0, 1.0);
        lift = lift * lift * (3.0 - 2.0 * lift);
        double peak = GROUND + 2 + Texture.noise(x, 0, z, 7) * 6 + Texture.noise(x, 3, z, 3) * 2;
        int top = BED - 1 + (int) ((peak - BED + 1) * lift);
        return top < BED + 2 ? BED : top;
    }

    /** A palm: a straight trunk with a crown of fronds that arch out and droop. */
    private void palm(int x, int base, int z, int height) {
        String frond = "jungle_leaves[persistent=true]";
        v.fill(x, base, z, x, base + height - 1, z, "jungle_log[axis=y]");
        int top = base + height;
        v.fill(x - 1, top, z - 1, x + 1, top, z + 1, frond);
        v.set(x, top + 1, z, frond);
        for (Facing f : Facing.values()) {
            v.set(x + 2 * f.dx(), top, z + 2 * f.dz(), frond);
            v.set(x + 3 * f.dx(), top - 1, z + 3 * f.dz(), frond);
        }
    }

    // ---- ships ----

    /** Two moored ships on the outer sea, seen through the bars of the mouth: a trawler on the west, a schooner on the east. */
    private void ships() {
        ship(-33, -20, OUTER + 2, OUTER + 7, DARK, RED, DARK);
        v.fill(-31, GROUND, OUTER + 3, -28, GROUND + 3, OUTER + 6, BIRCH);
        v.fill(-31, GROUND + 4, OUTER + 3, -28, GROUND + 4, OUTER + 6, DARK);
        v.fill(-28, GROUND + 2, OUTER + 3, -28, GROUND + 2, OUTER + 6, "glass_pane");
        v.fill(-30, GROUND + 5, OUTER + 4, -29, GROUND + 8, OUTER + 5, DARK);
        v.fill(-30, GROUND + 6, OUTER + 4, -29, GROUND + 6, OUTER + 5, RED);
        mast(-25, OUTER + 4, 8, 5);
        ship(10, 27, OUTER + 3, OUTER + 8, DARK, OAK, LOG);
        v.fill(12, GROUND, OUTER + 4, 15, GROUND + 2, OUTER + 7, OAK);
        v.fill(12, GROUND + 3, OUTER + 4, 15, GROUND + 3, OUTER + 7, DARK);
        mast(18, OUTER + 5, 22, 8);
        mast(23, OUTER + 5, 20, 7);
    }

    /**
     * A hull seen from the quay: sides three above the deck so that nobody climbs aboard, tapering at the bow. Runs
     * along x from the stern at {@code x0} to the bow at {@code x1}, {@code z0} to {@code z1} wide.
     */
    private void ship(int x0, int x1, int z0, int z1, String lower, String band, String rail) {
        int narrowest = (z1 - z0 - 1) / 2;
        for (int x = x0; x <= x1; x++) {
            int cut = Math.min(narrowest, Math.max(0, x - (x1 - 3)));
            for (int z = z0 + cut; z <= z1 - cut; z++) {
                boolean edge = z == z0 + cut || z == z1 - cut || x == x0 || x == x1;
                for (int y = BED + 1; y <= WATER; y++) {
                    v.set(x, y, z, lower);
                }
                v.set(x, GROUND - 1, z, edge ? lower : planks(x, GROUND - 1, z));
                if (edge) {
                    v.set(x, GROUND, z, band);
                    v.set(x, GROUND + 1, z, rail);
                }
            }
        }
    }

    /** A mast across the ship, its yards along z. */
    private void mast(int x, int z, int height, int yard) {
        v.fill(x, GROUND, z, x, GROUND + height, z, LOG);
        for (int level : new int[]{height - 2, height / 2 + 2}) {
            v.fill(x, GROUND + level, z - yard / 2, x, GROUND + level, z + yard / 2, Blocks.axis("stripped_dark_oak_log", 'z'));
        }
        v.set(x, GROUND + height + 1, z, LANTERN);
    }

    /** The harbour crane on the south-east corner of the deck, its jib reaching out over the east quay. */
    private void crane() {
        v.fill(23, GROUND, -10, 25, GROUND + 1, -8, DARK);
        for (int y = GROUND + 2; y <= GROUND + 25; y++) {
            for (int x : new int[]{23, 25}) {
                for (int z : new int[]{-10, -8}) {
                    v.set(x, y, z, LOG);
                }
            }
            v.set(24, y, -10, FENCE);
            v.set(24, y, -8, FENCE);
            v.set(23, y, -9, FENCE);
            v.set(25, y, -9, FENCE);
        }
        v.fill(23, GROUND + 26, -10, 25, GROUND + 28, -8, DARK);
        v.fill(23, GROUND + 27, -7, 25, GROUND + 27, -7, "glass_pane");
        v.set(24, GROUND + 27, -9, "ochre_froglight");
        awning(turns.get(0), 23, 25, GROUND + 29, -10, -8);
        v.fill(24, GROUND + 26, -7, 24, GROUND + 26, TIP, "stripped_dark_oak_log[axis=z]");
        v.fill(24, GROUND + 28, -7, 24, GROUND + 28, TIP, "stripped_dark_oak_log[axis=z]");
        for (int z = -6; z <= TIP - 1; z += 3) {
            v.fill(24, GROUND + 27, z, 24, GROUND + 27, z, FENCE);
        }
        v.fill(24, GROUND + 26, -14, 24, GROUND + 28, -11, DARK);
        v.fill(24, GROUND + 25, -14, 24, GROUND + 25, -13, SAND);
        v.fill(24, GROUND + 14, 10, 24, GROUND + 25, 10, CHAIN);
        v.set(24, GROUND + 13, 10, SAND);
        v.set(24, GROUND + 12, 10, BARREL);
    }

    // ---- fish market, cargo, quay and lights ----

    private void market() {
        for (int x : new int[]{-25, -17, -11}) {
            stall(x, LOW);
        }
        for (int x : new int[]{-24, -16}) {
            stall(x, -20);
        }
        crates(-25, -14, -24, -13, 2);
        pots(-20, -13, 2);
        crates(-15, -14, -14, -13, 2);
        rack(-20, -9, 5);
        v.set(-18, GROUND + 4, -9, LANTERN);
    }

    /** Market stall of 3 x 2 cells: barrels at the back, a counter in front, a striped awning on four posts. */
    private void stall(int x0, int zBack) {
        for (int x = x0; x < x0 + 3; x++) {
            boolean post = x != x0 + 1;
            v.set(x, GROUND, zBack, post ? OAK : BARREL);
            v.set(x, GROUND, zBack + 1, OAK);
            if (post) {
                v.fill(x, GROUND + 1, zBack, x, GROUND + 2, zBack, FENCE);
                v.fill(x, GROUND + 1, zBack + 1, x, GROUND + 2, zBack + 1, FENCE);
            }
        }
        awning(turns.get(0), x0, x0 + 2, GROUND + 3, zBack, zBack + 2);
        v.set(x0 + 1, GROUND + 1, zBack + 1, BARREL);
        v.set(x0 + 1, GROUND + 2, zBack + 2, Blocks.hanging(LANTERN));
    }

    private void crates(int x0, int z0, int x1, int z1, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    v.set(x, GROUND + y, z, Texture.mix(x, GROUND + y, z, 2, OAK, OAK, DARK));
                }
            }
        }
    }

    private void barrels(int x0, int z0, int x1, int z1, int height) {
        v.fill(x0, GROUND, z0, x1, GROUND + height - 1, z1, BARREL);
    }

    /** A drying rack for nets: a rail on two posts with a net over the middle, out of reach. */
    private void rack(int x0, int z, int length) {
        v.fill(x0, GROUND, z, x0 + length - 1, GROUND, z, FENCE);
        v.fill(x0, GROUND + 1, z, x0, GROUND + 3, z, FENCE);
        v.fill(x0 + length - 1, GROUND + 1, z, x0 + length - 1, GROUND + 3, z, FENCE);
        v.fill(x0, GROUND + 3, z, x0 + length - 1, GROUND + 3, z, FENCE);
        v.fill(x0 + 1, GROUND + 2, z, x0 + length - 2, GROUND + 2, z, "cobweb");
    }

    private void pots(int x0, int z, int height) {
        for (int y = 0; y < height; y++) {
            v.fill(x0, GROUND + y, z, x0 + 1, GROUND + y, z, "composter");
        }
    }

    /** Crates, barrels and nets on the piers and the quays, off the gangplanks and the flights; each leaves three or more clear across. */
    private void quayside() {
        crates(-13, -1, -12, 0, 2);
        barrels(-13, 8, -13, 8, 1);
        crates(12, -1, 13, 0, 2);
        barrels(13, 6, 13, 6, 1);
        crates(1, -1, 2, 0, 1);
        rack(1, 10, 3);
        v.set(2, GROUND + 4, 10, LANTERN);
        // the boatyard on the west quay: a dinghy on blocks, crates against the wall
        dinghy(-22, 3);
        crates(-25, -3, -24, -2, 2);
        stall(-25, 13);
        // a container on the east quay
        container(23, 2, 25, 7);
        stall(23, 11);
        crates(19, 15, 20, 15, 2);
    }

    /** A rowing boat turned over on the quay, three wide and six long. */
    private void dinghy(int x0, int z0) {
        for (int z = z0; z <= z0 + 5; z++) {
            boolean end = z == z0 || z == z0 + 5;
            v.set(x0 + 1, GROUND, z, end ? Blocks.slab("oak_slab", false) : OAK);
            if (end) {
                continue;
            }
            v.set(x0 + 1, GROUND + 1, z, Blocks.slab("oak_slab", false));
            v.set(x0, GROUND, z, Blocks.stairs(STAIRS, Facing.EAST, false));
            v.set(x0 + 2, GROUND, z, Blocks.stairs(STAIRS, Facing.WEST, false));
        }
    }

    /** A container of dark planks, two high, with ribs on its long sides and a red door at its north end. */
    private void container(int x0, int z0, int x1, int z1) {
        v.fill(x0, GROUND, z0, x1, GROUND + 1, z1, DARK);
        for (int z = z0 + 1; z < z1; z += 2) {
            v.fill(x0, GROUND, z, x0, GROUND + 1, z, "stripped_dark_oak_log[axis=y]");
            v.fill(x1, GROUND, z, x1, GROUND + 1, z, "stripped_dark_oak_log[axis=y]");
        }
        v.fill(x0, GROUND, z0, x1, GROUND + 1, z0, RED);
        v.fill(x0, GROUND + 2, z0, x1, GROUND + 2, z1, Blocks.slab("dark_oak_slab", false));
    }

    /** Cargo on the east half of the main deck, to run round and to break a straight chase. */
    private void cargo() {
        crates(14, -18, 15, -17, 2);
        v.set(14, GROUND + 2, -18, BARREL);
        barrels(19, -15, 20, -14, 2);
        crates(14, -12, 15, -11, 1);
        barrels(15, -12, 15, -12, 2);
    }

    private void lamps() {
        for (int[] at : new int[][]{{-15, -9}, {-10, -9}, {19, -9}, {-13, -5}, {-7, -5}, {-3, -5},
                {3, -5}, {7, -5}, {13, -5}, {-13, 4}, {-8, 11}, {3, 4}, {-2, 5}, {13, 5}, {13, 13}, {-17, -3},
                {-17, 15}, {17, 2}, {17, 6}}) {
            lamp(at[0], at[1], 3);
        }
        // low lights on the ring of starts, so that the middle of the deck is not the darkest part of the map
        for (int k = 1; k < STARTS; k += 3) {
            int[] at = ringCell((double) k / STARTS);
            v.set(at[0], GROUND, at[1], "stripped_dark_oak_log[axis=y]");
            v.set(at[0], GROUND + 1, at[1], LANTERN);
        }
    }

    private void lamp(int x, int z, int height) {
        v.fill(x, GROUND, z, x, GROUND + height - 1, z, FENCE);
        v.set(x, GROUND + height, z, LANTERN);
    }

    // ---- markers ----

    /** The cell on the ring of starts at fraction {@code t} of its arc length, counted from its east end. */
    private int[] ringCell(double t) {
        double target = ring[RING_STEPS] * t;
        int i = 0;
        while (ring[i] < target) {
            i++;
        }
        double angle = Math.toRadians(360.0 * i / RING_STEPS);
        return new int[]{(int) Math.floor(SPAWN_X + RING_X * Math.cos(angle)), (int) Math.floor(SPAWN_Z + RING_Z * Math.sin(angle))};
    }

    /**
     * Twelve starts spread by arc length along an ellipse round the spawn, in ring order: ArenaSpawns.spread takes
     * every {@code 12 / n}th one, so any party size lands evenly round the ring.
     */
    private List<Marker> markers() {
        List<Marker> markers = new ArrayList<>();
        for (int k = 0; k < STARTS; k++) {
            int[] at = ringCell((k + 0.5) / STARTS);
            double yaw = Math.toDegrees(Math.atan2(at[0] + 0.5 - SPAWN_X, SPAWN_Z - (at[1] + 0.5)));
            markers.add(new Marker("spawn", at[0] + 0.5, GROUND, at[1] + 0.5, (float) yaw));
        }
        return markers;
    }
}
