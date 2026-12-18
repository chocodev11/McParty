package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mini Skywars on a badlands plateau that wore away to its pillars. Twelve player buttes stand on a ring of
 * radius 38, three to each quarter, with 9 to 11 blocks of void between neighbours. Four satellite buttes sit on
 * the axes at radius 21, two under the pillars; each is a ridge laid along the ring, so the pillar straight out
 * from it and the two beside that one are all about as far from it. In the middle a tall mesa rises in two
 * levels, 8 or 9 blocks from every satellite: a ledge level with the pillars and, twelve above it, a summit.
 * Nothing stands in the lanes between buttes, and no two of them come within 6 blocks, so every crossing is a
 * bridge. Beyond the border more buttes of the same rock stand at their own heights, all lower than the summit.
 *
 * <p>Two natural arches break the ring of satellites: one joins the east and south ridges, the other the west and
 * north ridges. Each is a deck five blocks wide that climbs a ramp of stairs from the end of one ridge, bows to
 * a crown eight blocks over the satellites and comes down on the end of the next, a high route over the middle
 * lane. The ridge ends that are not under an arch carry a tree instead.
 *
 * <p>Every butte is flat on top, banded terracotta under a two block cap of red sandstone, its outline and its
 * underside worn ragged and tapering to a knot of a few blocks. The top is a floor of red sand with broad patches
 * of coarse dirt and pale sand, edged by a rim of cream sandstone that is bevelled with stairs in places. Each
 * pillar is drawn on its own noise, from one of three profiles, so no two are the same, yet all of them keep the
 * same walking level and about the same room on top (a disc of 9 by 9), and sit on a ring within a block.
 *
 * <p>The mesa is a disc of radius 9, so it fits inside the final border (20 wide, centred on 0.5) on every side. A
 * trail of cream stairs climbs the tower from its east and from its west side: each is a slope of the ledge that
 * rises one step with every block towards the tower and towards the south (east trail) or the north (west trail),
 * and ends level with the summit. The two trails start in different quarters of the ledge and meet on the summit.
 * Where a satellite's bridge meets the ledge, three blocks of its lip are cut one lower, a step the bridge climbs
 * in two halves. The other two quarters of the ledge stay flat and hold the tier 2 chests, each beside an acacia
 * on a patch of grass.
 *
 * <p>A spawn is a glass cage the game removes at GO: the four blocks beside the player at feet and head height
 * and the one overhead, on a carved plate. The n-th {@code chest} marker is the n-th spawn's chest, in the
 * pillar's outer half beside a lamp post and two dead bushes (no cactus: the first scramble would brush it; the
 * cacti stand on the backdrop buttes only). {@code chest_satellite} is the middle of a satellite, four
 * {@code chest_t2} stand on the flat parts of the ledge, and the {@code chest_t3} supply chest stands on the
 * summit beside the enchanting table in its ring of eight bookshelves ({@code enchant}). The arena spawn is on the
 * ledge. The height cap is {@link #GROUND} + 18 and the world border is centred on 0.5, 0.5.
 */
public final class SkywarsMesa {

    public static final String ID = "mini_skywars@mesa";
    public static final String TEMPLATE = "mini_skywars_mesa";

    /** Walking level of every player pillar; their top surface is the block below. */
    static final int GROUND = 64;
    /** Walking level of the satellites, two under the pillars. */
    static final int LOW = GROUND - 2;
    /** Walking level of the central ledge, the same as the pillars. */
    static final int LEDGE = GROUND;
    /** Walking level of the summit. */
    static final int SUMMIT = GROUND + 12;
    /** Outermost block column of the ledge: the final border holds the blocks -9 to 9 on both sides of the middle. */
    static final int LIP = 9;
    /** Height of the arches' crown over the top block of a satellite. */
    static final int CROWN_RISE = 8;
    /** Half width of the boundary box; the scenery lies beyond the world border at 48. */
    private static final int BORDER = 48;
    private static final int EDGE = 84;
    private static final int FALL = GROUND - 32;
    private static final int RING = 38;
    private static final int SATELLITE_RING = 21;
    private static final int ISLANDS = 12;
    private static final int CAP_LAYERS = 2;
    private static final int RISE = SUMMIT - LEDGE;
    /** Last layers of a butte that end it in a small knot instead of a needle. */
    private static final int KNOT_LAYERS = 2;
    /** A satellite is this much longer than a ring butte across its axis and this much shorter along it. */
    private static final double SPREAD = 2.2;
    private static final double THIN = 0.85;

    /** First quarter of the ring as (x, z); the other three are quarter turns of it. */
    private static final int[][] FIRST_QUARTER = {{RING, 0}, {33, 19}, {19, 33}};
    /** Noise seeds of the pillars: each one is drawn from its own. */
    private static final int[] SEEDS = {1, 2, 3, 4, 5, 6, 7, 31, 9, 10, 11, 12};
    private static final int[] DEPTH = {20, 18, 21, 19, 18, 21, 20, 19, 21, 19, 18, 20};

    private static final String SAND = "red_sand";
    private static final String PALE = "sand";
    private static final String DIRT = "coarse_dirt";
    private static final String GRASS = "grass_block";
    private static final String[] CROWN = {"red_sandstone", "red_sandstone", "cut_red_sandstone"};
    /** The cream curb round the top of every butte, and the stairs that bevel it. */
    private static final String[] RIM = {"smooth_sandstone", "smooth_sandstone", "cut_sandstone", "sandstone"};
    private static final String BEVEL = "smooth_sandstone_stairs";
    private static final String TRIM = "cut_sandstone";
    private static final String CARVED = "chiseled_sandstone";
    private static final String TREAD = "smooth_sandstone";
    private static final String POST = "sandstone_wall";
    private static final String STAIRS = "sandstone_stairs";
    /** The arches are paved in red sandstone: a darker road between the pale ridges. */
    private static final String[] DECK = {"smooth_red_sandstone", "smooth_red_sandstone", "cut_red_sandstone"};
    private static final String DECK_STAIRS = "red_sandstone_stairs";
    private static final String LOG = "acacia_log";
    private static final String LEAVES = "acacia_leaves[persistent=true]";
    private static final Set<String> GROUND_BLOCKS = Set.of("minecraft:red_sand", "minecraft:sand",
            "minecraft:coarse_dirt", "minecraft:grass_block");

    /** Bands from the cap down; the first block of each is most of it, the rest are patches of a close tone. */
    private static final String[][] BANDS = {
            {"red_terracotta", "red_terracotta", "red_terracotta", "terracotta"},
            {"orange_terracotta", "orange_terracotta", "orange_terracotta", "terracotta"},
            {"white_terracotta", "white_terracotta", "white_terracotta", "yellow_terracotta"},
            {"terracotta", "terracotta", "terracotta", "orange_terracotta"},
            {"yellow_terracotta", "yellow_terracotta", "yellow_terracotta", "orange_terracotta"},
            {"orange_terracotta", "orange_terracotta", "terracotta", "terracotta"},
            {"red_terracotta", "red_terracotta", "red_terracotta", "brown_terracotta"},
            {"brown_terracotta", "brown_terracotta", "brown_terracotta", "red_terracotta"}};
    private static final double[] THICKNESS = {2.5, 2, 2, 2, 2, 1.5, 2, 1.2};
    private static final double STRATA = Arrays.stream(THICKNESS).sum();

    /** Radius of a butte at a fraction of its depth: a cap that overhangs its neck, a swelling, then the taper. */
    private static final double[][] HOODOO = {
            {0.00, 1.00}, {0.10, 1.00}, {0.17, 0.78}, {0.30, 0.86}, {0.40, 0.80}, {0.52, 0.68}, {0.66, 0.50},
            {0.82, 0.32}, {0.93, 0.22}, {1.00, 0.14}};
    /** A slim neck under the cap and a second, harder layer that swells lower down. */
    private static final double[][] BULGE = {
            {0.00, 1.00}, {0.10, 1.00}, {0.16, 0.80}, {0.28, 0.72}, {0.40, 0.74}, {0.48, 0.92}, {0.60, 0.88},
            {0.68, 0.64}, {0.82, 0.36}, {0.93, 0.22}, {1.00, 0.14}};
    /** Terraces: the radius steps in twice before the taper. */
    private static final double[][] TERRACE = {
            {0.00, 1.00}, {0.10, 1.00}, {0.15, 0.80}, {0.32, 0.82}, {0.36, 0.94}, {0.50, 0.92}, {0.56, 0.70},
            {0.70, 0.66}, {0.76, 0.46}, {0.90, 0.26}, {1.00, 0.14}};
    private static final double[][][] PILLARS = {HOODOO, BULGE, TERRACE};
    /** The middle mesa stays broad for the first third, steps in once and then tapers. */
    private static final double[][] MESA = {
            {0.00, 1.00}, {0.08, 1.00}, {0.14, 0.88}, {0.34, 0.96}, {0.46, 0.84}, {0.64, 0.66}, {0.82, 0.38},
            {0.94, 0.14}, {1.00, 0.00}};
    private static final double[][] CLIFF = {{0.00, 1.00}, {1.00, 1.00}};

    /** Rock of the arches: only its bands are used, read by the height above a satellite so they stay level. */
    private static final Butte ARCH_ROCK = new Butte(0, 0, 0, 1, 1, 0, 1, 61, 0, CLIFF);
    /** An arch is {@code ARCH_HALF * 2} wide, begins to climb this far along a ridge from its middle and rises this steeply. */
    private static final double ARCH_HALF = 2.5;
    private static final double ARCH_START = 2.0;
    private static final double ARCH_SLOPE = 0.85;
    /** Rise of the bow over a satellite's top block where the free span begins; over the middle of it is {@link #CROWN_RISE}. */
    private static final double ARCH_TIP = 4.0;
    /** Distance along the ring from a ridge's middle to the end of the ridge, where the free span begins. */
    private static final double RIDGE_END = 5.5;

    /** Buttes beyond the border as {x, z, top, radius, depth}. */
    private static final int[][] SCENERY = {
            {-60, -34, 60, 5, 18}, {-62, 30, 54, 4, 15}, {-58, -2, 48, 4, 13}, {-30, -60, 56, 4, 15},
            {20, -62, 62, 6, 20}, {62, -26, 52, 4, 14}, {60, 30, 58, 5, 17}, {32, 62, 50, 4, 14},
            {-26, 60, 60, 5, 18}, {0, 70, 46, 4, 12}};

    private SkywarsMesa() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-EDGE, 30, -EDGE, EDGE, 100, EDGE);
        List<Marker> markers = new ArrayList<>();
        for (int i = 0; i < ISLANDS; i++) {
            pillar(v, i, markers);
        }
        for (int quarter = 0; quarter < 4; quarter++) {
            ridge(v, quarter);
        }
        arch(v, 0);
        arch(v, 2);
        for (int quarter = 0; quarter < 4; quarter++) {
            satellite(v, quarter, markers);
        }
        mesa(v, markers);
        for (int i = 0; i < SCENERY.length; i++) {
            int[] s = SCENERY[i];
            new Butte(s[0], s[1], s[2], s[3], s[3] * 0.8, 0.3, s[4], 40 + i, 1.4, HOODOO).paint(v);
            backdrop(v, s, i);
        }
        markers.add(Marker.at("fall", 0.5, FALL, 0.5));
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, -4.5, LEDGE, 5.5, yawToward(-4.5, 5.5, 0.5, 0.5),
                0.0f, -BORDER, 24, -BORDER, BORDER, 110, BORDER);
        return new GreyboxMap(ID, "Cao Nguyên Đỏ", arena, v, markers);
    }

    private static void pillar(Voxels v, int index, List<Marker> markers) {
        int[] base = FIRST_QUARTER[index % 3];
        int[] at = turned(base[0], base[1], index / 3);
        int x = at[0];
        int z = at[1];
        new Butte(x, z, GROUND - 1, 4.5, 4.3, 0.24, DEPTH[index], SEEDS[index], 1.0,
                PILLARS[(index * 5 + index / 3) % PILLARS.length]).paint(v);
        Frame out = Frame.facingOut(x, z);

        // a carved plate under the cage: the one crisp thing on a weathered top
        v.fill(x - 1, GROUND - 1, z - 1, x + 1, GROUND - 1, z + 1, TRIM);
        v.set(x, GROUND - 1, z, CARVED);
        for (Facing side : Facing.values()) {
            v.set(x + side.dx(), GROUND, z + side.dz(), "glass");
            v.set(x + side.dx(), GROUND + 1, z + side.dz(), "glass");
        }
        v.set(x, GROUND + 2, z, "orange_stained_glass");

        int[] chest = out.cell(2, 0);
        v.set(chest[0], GROUND, chest[1], Blocks.chest(toward(-out.ux, -out.uz)));
        int[] lamp = out.cell(2, -2);
        lamp(v, lamp[0], GROUND, lamp[1]);
        int[] dry = out.cell(2, 2);
        plant(v, dry[0], GROUND, dry[1], "dead_bush", 1);
        int[] bush = out.cell(0, -3);
        plant(v, bush[0], GROUND, bush[1], "dead_bush", 1);
        // a patch of grass on the side facing the middle, alternating between the two corners
        int[] lawn = out.cell(-2, index % 2 == 0 ? 2.5 : -2.5);
        lawn(v, lawn[0], GROUND, lawn[1], 2.3);

        markers.add(new Marker("spawn", x + 0.5, GROUND, z + 0.5, yawToward(x + 0.5, z + 0.5, 0.5, 0.5)));
        markers.add(Marker.at("chest", chest[0] + 0.5, GROUND, chest[1] + 0.5));
    }

    /** The rock of a satellite: a ridge laid along the ring, so the pillars to either side of its axis are not much farther. */
    private static void ridge(Voxels v, int quarter) {
        int[] at = turned(SATELLITE_RING, 0, quarter);
        boolean alongX = at[0] == 0;
        // longer on the side of the tree: the arch's ramp already reaches out on the other one
        int[] middle = Frame.facingOut(at[0], at[1]).cell(0, quarter % 2 == 0 ? -1 : 1);
        new Butte(middle[0], middle[1], LOW - 1, 3.0, 2.6, 0.3, 13 + quarter % 2, 20 + quarter, 1.0, HOODOO,
                alongX ? SPREAD : THIN, alongX ? THIN : SPREAD).paint(v);
    }

    /**
     * A satellite's chest in the middle and, at the end of the ridge that no arch leaves from, an acacia on a patch
     * of grass. {@code side} is the way along the ring (counter-clockwise is positive) the arch leaves.
     */
    private static void satellite(Voxels v, int quarter, List<Marker> markers) {
        int[] at = turned(SATELLITE_RING, 0, quarter);
        int x = at[0];
        int z = at[1];
        int side = quarter % 2 == 0 ? 1 : -1;
        Frame out = Frame.facingOut(x, z);
        v.set(x, LOW, z, Blocks.chest(toward(-out.ux, -out.uz)));
        int[] lamp = out.cell(-1, -side * 1.5);
        lamp(v, lamp[0], LOW, lamp[1]);
        int[] bush = out.cell(1, side);
        plant(v, bush[0], LOW, bush[1], "dead_bush", 1);

        int[] tree = out.cell(0, -side * 4);
        lawn(v, tree[0], LOW, tree[1], 2.4);
        acacia(v, tree[0], LOW, tree[1], toward(side * out.uz, -side * out.ux), 3);
        int[] hay = out.cell(-1.5, -side * 3);
        hay(v, hay[0], LOW, hay[1]);
        markers.add(Marker.at("chest_satellite", x + 0.5, LOW, z + 0.5));
    }

    /**
     * An arch from the east ridge to the south ridge ({@code turns} 0) or its half turn, from the west ridge to the
     * north ridge. Cells are worked out in the first quarter and turned onto the map. The deck follows the ring of
     * the satellites and is as high over their top block as the lower of two curves: a ramp climbing
     * {@link #ARCH_SLOPE} a block from the ridge's middle, and a bow that is {@link #CROWN_RISE} over the middle of
     * the span. Over a ridge the rock fills down to the ridge; past its end the deck hangs, thicker the nearer a
     * ridge. Steps of the ramp are stairs, the edges of the deck a cream curb and the crown carries two lamp posts.
     */
    private static void arch(Voxels v, int turns) {
        double span = SATELLITE_RING * Math.PI / 4 - RIDGE_END;
        Map<Long, Span> cells = new HashMap<>();
        int reach = SATELLITE_RING + 4;
        for (int x = 0; x <= reach; x++) {
            for (int z = 0; z <= reach; z++) {
                double q = Math.hypot(x, z) - SATELLITE_RING;
                if (Math.abs(q) > ARCH_HALF + 0.8 * (Texture.noise(x + 5, 1, z - 9, 4) - 0.5)) {
                    continue;
                }
                double theta = Math.atan2(z, x);
                double along = Math.min(theta, Math.PI / 2 - theta) * SATELLITE_RING;
                double middle = (theta - Math.PI / 4) * SATELLITE_RING;
                double bow = CROWN_RISE - (CROWN_RISE - ARCH_TIP) * Math.pow(middle / span, 2);
                long rise = Math.round(Math.min((along - ARCH_START) * ARCH_SLOPE, bow));
                if (rise >= 1) {
                    cells.put(spanKey(x, z), new Span(x, z, LOW - 1 + (int) rise, q, middle));
                }
            }
        }
        for (Span s : cells.values()) {
            archColumn(v, turns, s, span);
        }
        archSurface(v, turns, cells);
    }

    /** The rock under one cell of the deck: a wedge down to the ridge, or a slab hanging over the void. */
    private static void archColumn(Voxels v, int turns, Span s, double span) {
        int y0 = LOW - 1;
        int[] w = turned(s.x, s.z, turns);
        boolean onRidge = !v.isAir(w[0], y0, w[1]);
        int thick = 3 + (int) Math.round(3 * Math.pow(Math.min(Math.abs(s.middle), span) / span, 2));
        if (Math.abs(s.q) > ARCH_HALF - 0.8) {
            thick--;
        }
        for (int y = onRidge ? y0 + 1 : s.top - thick + 1; y <= s.top; y++) {
            int d = s.top - y;
            String block = d == 0 ? Texture.mix(w[0], y, w[1], 3, DECK)
                    : d <= CAP_LAYERS ? Texture.mix(w[0], y, w[1], 2, CROWN)
                    : ARCH_ROCK.block(w[0], y, w[1], y0 + CROWN_RISE - y + CAP_LAYERS + 1, true);
            v.set(w[0], y, w[1], block);
        }
    }

    /** Stairs where the deck is a block higher than a neighbour, a curb where it drops away, a lamp post per edge. */
    private static void archSurface(Voxels v, int turns, Map<Long, Span> cells) {
        int y0 = LOW - 1;
        Span[] edge = new Span[2];
        for (Span s : cells.values()) {
            int[] w = turned(s.x, s.z, turns);
            Facing climb = null;
            boolean drop = false;
            for (Facing f : Facing.values()) {
                Span next = cells.get(spanKey(s.x + f.dx(), s.z + f.dz()));
                int[] nw = turned(s.x + f.dx(), s.z + f.dz(), turns);
                boolean lower = next != null ? next.top == s.top - 1
                        : s.top - 1 == y0 && !v.isAir(nw[0], y0, nw[1]) && v.isAir(nw[0], y0 + 1, nw[1]);
                drop |= next == null && v.isAir(nw[0], s.top - 1, nw[1]);
                if (lower && climb == null) {
                    climb = f.opposite();
                }
            }
            if (climb != null) {
                v.set(w[0], s.top, w[1], Blocks.stairs(DECK_STAIRS, climb.turn(turns), false));
                continue;
            }
            if (drop && Texture.noise(w[0] + 11, 4, w[1] - 7, 4) < 0.93) {
                v.set(w[0], s.top, w[1], Texture.mix(w[0], s.top, w[1], 2, RIM));
            }
            if (s.top == y0 + CROWN_RISE && drop) {
                // one lamp post on each edge, a few blocks apart along the span so the deck stays wide
                int side = s.q > 0 ? 1 : 0;
                double wanted = side == 1 ? 2.5 : -2.5;
                if (edge[side] == null || Math.abs(s.middle - wanted) < Math.abs(edge[side].middle - wanted)) {
                    edge[side] = s;
                }
            }
        }
        for (Span s : edge) {
            if (s != null) {
                int[] w = turned(s.x, s.z, turns);
                v.set(w[0], s.top + 1, w[1], POST);
                v.set(w[0], s.top + 2, w[1], "lantern");
            }
        }
    }

    private static long spanKey(int x, int z) {
        return x * 1000L + z;
    }

    /** A column of an arch in the first quarter: its top block, how far it lies outside the ring and from the span's middle (counter-clockwise is positive). */
    private record Span(int x, int z, int top, double q, double middle) {
    }

    /** The ledge, the summit tower on it, a trail of stairs up each of the east and west sides and the shrine. */
    private static void mesa(Voxels v, List<Marker> markers) {
        new Butte(0, 0, LEDGE - 1, 8.9, 8.6, 0.1, 26, 7, 0.8, MESA).paint(v);
        Butte tower = new Butte(0, 0, SUMMIT - 1, 5.0, 5.4, 0.2, RISE, 11, 1.0, CLIFF);
        tower.paint(v);
        trail(v, tower, 1);
        trail(v, tower, -1);
        notch(v, Facing.EAST, -3, -1);
        notch(v, Facing.WEST, 1, 3);
        notch(v, Facing.SOUTH, -2, 0);
        notch(v, Facing.NORTH, 0, 2);
        for (int half = 0; half < 2; half++) {
            // the two quarters the trails leave flat: a pair of chests about an acacia, lamp posts and tufts
            int[] near = turned(4, -6, half * 2);
            int[] far = turned(6, -4, half * 2);
            for (int[] chest : List.of(near, far)) {
                v.set(chest[0], LEDGE, chest[1], Blocks.chest(toward(-chest[0], -chest[1])));
                markers.add(Marker.at("chest_t2", chest[0] + 0.5, LEDGE, chest[1] + 0.5));
            }
            int[] tree = turned(6, -6, half * 2);
            lawn(v, tree[0], LEDGE, tree[1], 2.6);
            acacia(v, tree[0], LEDGE, tree[1], half == 0 ? Facing.WEST : Facing.EAST, 3);
            for (int[] lamp : List.of(turned(7, -5, half * 2), turned(3, -8, half * 2))) {
                lamp(v, lamp[0], LEDGE, lamp[1]);
            }
            int[] bush = turned(5, -3, half * 2);
            plant(v, bush[0], LEDGE, bush[1], "dead_bush", 1);
            int[] hay = turned(8, -2, half * 2);
            hay(v, hay[0], LEDGE, hay[1]);
        }
        shrine(v, markers);
    }

    /**
     * Stairs up the tower's side. In the frame of the east trail ({@code s} = 1; the west trail is the same turned
     * half way round) the ledge cells with x at least 1 and z at least 0 rise by one for every block towards the
     * tower or towards +z from the corner at (8, 0), up to the summit's level. Each cell that has a lower neighbour
     * is a stair climbed from that neighbour, the rest are level, so the slope is walked with no jump.
     */
    private static void trail(Voxels v, Butte tower, int s) {
        int[][] height = new int[LIP + 1][LIP + 1];
        for (int x = 1; x <= LIP; x++) {
            for (int z = 0; z <= LIP; z++) {
                height[x][z] = open(v, s * x, s * z) ? Math.min(RISE, Math.max(0, LIP - x + z - 1)) : -1;
            }
        }
        int[][] downhill = {{1, 0}, {0, -1}, {-1, 0}, {0, 1}};
        for (int x = 1; x <= LIP; x++) {
            for (int z = 0; z <= LIP; z++) {
                int h = height[x][z];
                if (h < 1) {
                    continue;
                }
                int wx = s * x;
                int wz = s * z;
                int top = LEDGE + h - 1;
                for (int y = LEDGE; y < top; y++) {
                    v.set(wx, y, wz, tower.block(wx, y, wz, SUMMIT - 1 - y, true));
                }
                String tread = TREAD;
                for (int[] step : downhill) {
                    if (level(v, height, s, x + step[0], z + step[1]) == h - 1) {
                        tread = Blocks.stairs(STAIRS, facing(-s * step[0], -s * step[1]), false);
                        break;
                    }
                }
                v.set(wx, top, wz, tread);
            }
        }
    }

    /** Height of a ledge cell of the trail's frame over the ledge, or -1 where no one can stand (tower, void). */
    private static int level(Voxels v, int[][] height, int s, int x, int z) {
        if (x >= 1 && x <= LIP && z >= 0 && z <= LIP) {
            return height[x][z];
        }
        return !v.isAir(s * x, LEDGE - 1, s * z) && v.isAir(s * x, LEDGE, s * z) && v.isAir(s * x, LEDGE + 1, s * z)
                ? 0 : -1;
    }

    /** Whether ledge rock has nothing over it up to the summit: no tower, and no cap of it overhanging the cell. */
    private static boolean open(Voxels v, int x, int z) {
        if (v.isAir(x, LEDGE - 1, z)) {
            return false;
        }
        for (int y = LEDGE; y < SUMMIT; y++) {
            if (!v.isAir(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private static Facing facing(int dx, int dz) {
        for (Facing facing : Facing.values()) {
            if (facing.dx() == dx && facing.dz() == dz) {
                return facing;
            }
        }
        throw new IllegalArgumentException(dx + " " + dz);
    }

    /**
     * Cuts the outermost block of three rows (or columns) of the ledge, running from {@code from} to {@code to}
     * across {@code out}, one lower: a bridge from a satellite two below the ledge climbs it in two blocks.
     */
    private static void notch(Voxels v, Facing out, int from, int to) {
        for (int across = from; across <= to; across++) {
            for (int along = LIP + 1; along >= 0; along--) {
                int x = out.dx() != 0 ? out.dx() * along : across;
                int z = out.dx() != 0 ? across : out.dz() * along;
                if (v.isAir(x, LEDGE - 1, z)) {
                    continue;
                }
                v.set(x, LEDGE - 2, z, TRIM);
                v.set(x, LEDGE - 1, z, Voxels.AIR);
                break;
            }
        }
    }

    /** Dais, enchanting table in its ring of eight bookshelves, four lamp posts and the supply chest. */
    private static void shrine(Voxels v, List<Marker> markers) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                v.set(x, SUMMIT - 1, z, x == 0 && z == 0 ? CARVED : Math.max(Math.abs(x), Math.abs(z)) == 2 ? TRIM
                        : TREAD);
            }
        }
        v.set(0, SUMMIT, 0, "enchanting_table");
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                v.set(2 * sx, SUMMIT, sz, "bookshelf");
                v.set(sx, SUMMIT, 2 * sz, "bookshelf");
                v.set(3 * sx, SUMMIT, 3 * sz, POST);
                v.set(3 * sx, SUMMIT + 1, 3 * sz, POST);
                v.set(3 * sx, SUMMIT + 2, 3 * sz, "lantern");
            }
        }
        v.set(0, SUMMIT - 1, -3, CARVED);
        v.set(0, SUMMIT, -3, Blocks.chest(Facing.SOUTH));
        markers.add(Marker.at("chest_t3", 0.5, SUMMIT, -2.5));
        markers.add(Marker.at("enchant", 0.5, SUMMIT, 0.5));
    }

    /** A tree, cacti and a dry bush on a backdrop butte; nobody walks there, so a cactus hurts no one. */
    private static void backdrop(Voxels v, int[] butte, int index) {
        int y = butte[2] + 1;
        double reach = butte[3] * 0.8 * 0.6;
        double angle = index * 1.3 + 4.2;
        int tx = butte[0] + (int) Math.round(reach * 0.5 * Math.cos(angle));
        int tz = butte[1] + (int) Math.round(reach * 0.5 * Math.sin(angle));
        lawn(v, tx, y, tz, 2.2);
        acacia(v, tx, y, tz, Facing.values()[index % 4], 3 + index % 2);
        for (int k = 0; k < 3; k++) {
            double around = index * 1.3 + k * 2.1;
            plant(v, butte[0] + (int) Math.round(reach * Math.cos(around)),
                    y, butte[1] + (int) Math.round(reach * Math.sin(around)), "cactus", 2 + (index + k) % 2);
        }
        plant(v, butte[0] - (int) Math.round(reach * 0.8 * Math.cos(angle)),
                y, butte[1] - (int) Math.round(reach * 0.8 * Math.sin(angle)), "dead_bush", 1);
    }

    private static int[] turned(int x, int z, int quarters) {
        int rx = x;
        int rz = z;
        for (int i = 0; i < quarters; i++) {
            int next = -rz;
            rz = rx;
            rx = next;
        }
        return new int[] {rx, rz};
    }

    private static Facing toward(double dx, double dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx > 0 ? Facing.EAST : Facing.WEST;
        }
        return dz > 0 ? Facing.SOUTH : Facing.NORTH;
    }

    /** Minecraft yaw that looks from (x, z) towards (tx, tz). */
    private static float yawToward(double x, double z, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
    }

    /** A lantern on a post, only where there is rock to stand it on and nothing in the way. */
    private static void lamp(Voxels v, int x, int y, int z) {
        if (v.isAir(x, y - 1, z) || !v.isAir(x, y, z)) {
            return;
        }
        v.set(x, y, z, POST);
        v.set(x, y + 1, z, "lantern");
    }

    /** A cactus or dead bush on a patch of sand over rock, a cactus only with air on all four sides. */
    private static void plant(Voxels v, int x, int y, int z, String plant, int height) {
        if (v.isAir(x, y - 1, z) || v.isAir(x, y - 2, z) || !v.isAir(x, y, z)) {
            return;
        }
        for (int h = 0; h < height; h++) {
            for (Facing side : Facing.values()) {
                if (height > 1 && !v.isAir(x + side.dx(), y + h, z + side.dz())) {
                    return;
                }
            }
        }
        String ground = v.get(x, y - 1, z);
        boolean sandy = ground.equals("minecraft:red_sand") || ground.equals("minecraft:sand");
        if (!sandy && (height > 1 || !ground.equals("minecraft:coarse_dirt"))) {
            v.set(x, y - 1, z, SAND);
        }
        for (int h = 0; h < height; h++) {
            v.set(x, y + h, z, plant);
        }
    }

    /** Whether the cell is bare ground over rock: a plain floor block under it and room above. */
    private static boolean bare(Voxels v, int x, int y, int z) {
        return !v.isAir(x, y - 2, z) && v.isAir(x, y, z) && GROUND_BLOCKS.contains(v.get(x, y - 1, z));
    }

    /** A patch of grass with coarse dirt round it and short grass on part of it; {@code y} is the walking level. */
    private static void lawn(Voxels v, int cx, int y, int cz, double radius) {
        int reach = (int) Math.ceil(radius) + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                double d = Math.hypot(dx, dz) + (Texture.noise(x + 3, 0, z - 5, 3) - 0.5) * 1.8;
                if (d > radius || !bare(v, x, y, z)) {
                    continue;
                }
                boolean inner = d <= radius - 1.0;
                v.set(x, y - 1, z, inner ? GRASS : DIRT);
                if (inner && !Texture.mix(x, y, z, 2, "air", "short_grass", "short_grass").equals("air")) {
                    v.set(x, y, z, "short_grass");
                }
            }
        }
    }

    /** A bale of hay as cover, only on bare ground. */
    private static void hay(Voxels v, int x, int y, int z) {
        if (bare(v, x, y, z)) {
            v.set(x, y, z, "hay_block");
        }
    }

    /**
     * An acacia: straight logs, one bend towards {@code lean}, and a flat canopy of two layers about the top. The
     * leaves only fill air, so a canopy beside rock hugs it. {@code y} is the level of the first log.
     */
    private static void acacia(Voxels v, int x, int y, int z, Facing lean, int straight) {
        v.set(x, y - 1, z, DIRT);
        for (int h = 0; h < straight; h++) {
            v.set(x, y + h, z, LOG);
        }
        int bx = x + lean.dx();
        int bz = z + lean.dz();
        v.set(bx, y + straight, bz, LOG);
        v.set(bx, y + straight + 1, bz, LOG);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int squared = dx * dx + dz * dz;
                int px = bx + dx;
                int pz = bz + dz;
                // ragged at the rim, whole near the trunk
                boolean ragged = squared >= 8 && Texture.noise(px + 31, 6, pz - 17, 2) > 0.62;
                if (squared <= 10 && !ragged) {
                    leaf(v, px, y + straight + 1, pz);
                }
                if (squared <= 4 || squared == 5 && Texture.noise(px - 23, 7, pz + 41, 2) > 0.4) {
                    leaf(v, px, y + straight + 2, pz);
                }
            }
        }
    }

    private static void leaf(Voxels v, int x, int y, int z) {
        if (v.isAir(x, y, z)) {
            v.set(x, y, z, LEAVES);
        }
    }

    /** The direction a butte faces out from the middle of the map, and cells placed along and across it. */
    private record Frame(int x, int z, double ux, double uz) {

        static Frame facingOut(int x, int z) {
            double length = Math.hypot(x, z);
            return new Frame(x, z, x / length, z / length);
        }

        /** The cell {@code along} blocks out from the butte's middle and {@code across} blocks counter-clockwise. */
        int[] cell(double along, double across) {
            return new int[] {(int) Math.round(x + along * ux - across * uz),
                    (int) Math.round(z + along * uz + across * ux)};
        }
    }

    /**
     * A flat topped butte: {@code top} is the block of its walking floor, {@code radius} its reach there (never
     * less than {@code floor}, so the room on top is the same on every butte) and {@code depth} the number of rock
     * layers under it. The outline wanders by {@code lobes} (a share of the radius, over about six blocks) and
     * {@code wobble} (blocks, over about three). {@code profile} gives its radius at each fraction of the depth;
     * {@link #CLIFF} keeps it to the bottom, as a tier of a bigger butte does. {@code stretchX} and
     * {@code stretchZ} turn the round plan into an ellipse, as long as the radius times the stretch along each axis.
     * The last layers of a butte with a profile are a knot of a few blocks, never a needle.
     */
    private record Butte(int cx, int cz, int top, double radius, double floor, double lobes, int depth, int seed,
                         double wobble, double[][] profile, double stretchX, double stretchZ) {

        Butte(int cx, int cz, int top, double radius, double floor, double lobes, int depth, int seed, double wobble,
              double[][] profile) {
            this(cx, cz, top, radius, floor, lobes, depth, seed, wobble, profile, 1.0, 1.0);
        }

        void paint(Voxels v) {
            int reach = (int) Math.ceil(radius * Math.max(stretchX, stretchZ) * (1 + lobes / 2) + wobble / 2) + 1;
            int size = 2 * reach + 1;
            boolean[][][] solid = new boolean[depth + 1][size][size];
            for (int d = 0; d <= depth; d++) {
                for (int i = 0; i < size; i++) {
                    for (int j = 0; j < size; j++) {
                        solid[d][i][j] = holds(cx + i - reach, top - d, cz + j - reach, i - reach, j - reach, d);
                    }
                }
            }
            prune(solid, reach);
            for (int d = 0; d <= depth; d++) {
                for (int i = 0; i < size; i++) {
                    for (int j = 0; j < size; j++) {
                        if (solid[d][i][j]) {
                            int x = cx + i - reach;
                            int z = cz + j - reach;
                            v.set(x, top - d, z, block(x, top - d, z, d, d < depth && solid[d + 1][i][j]));
                        }
                    }
                }
            }
            curb(v, solid[0], reach);
        }

        /**
         * A rim of cream sandstone round the top, broken here and there, bevelled with stairs where only one side
         * of the cell is open. The stairs rise towards the middle of the butte.
         */
        private void curb(Voxels v, boolean[][] flat, int reach) {
            int size = flat.length;
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < size; j++) {
                    if (!flat[i][j]) {
                        continue;
                    }
                    int open = 0;
                    Facing outward = null;
                    for (Facing side : Facing.values()) {
                        int ni = i + side.dx();
                        int nj = j + side.dz();
                        if (ni < 0 || nj < 0 || ni >= size || nj >= size || !flat[ni][nj]) {
                            open++;
                            outward = side;
                        }
                    }
                    int x = cx + i - reach;
                    int z = cz + j - reach;
                    if (open == 0 || Texture.noise(x + 7 * seed, 2, z - 13 * seed, 4) > 0.68) {
                        continue;
                    }
                    boolean bevel = open == 1 && Texture.noise(x - 3 * seed, 8, z + 5 * seed, 3) < 0.5;
                    v.set(x, top, z, bevel ? Blocks.stairs(BEVEL, outward.opposite(), false)
                            : Texture.mix(x, top, z, 2, RIM));
                }
            }
        }

        private boolean holds(int x, int y, int z, int di, int dj, int d) {
            double lobe = Texture.noise(x + 53 * seed, 0, z + 29 * seed, 6);
            double edge = radius * shape((double) d / depth) * (1 - lobes / 2 + lobes * lobe)
                    + wobble * (Texture.noise(x - 17 * seed, y, z + 71 * seed, 3) - 0.5);
            double distance = Math.hypot(di / stretchX, dj / stretchZ);
            if (d <= 1) {
                return distance <= Math.max(edge, floor);
            }
            if (profile != CLIFF && depth - d <= KNOT_LAYERS) {
                return knot(di, dj, depth - d);
            }
            // pits in the underside, never through the middle
            boolean pitted = profile != CLIFF && d > depth * 0.4 && distance > 1.5
                    && Texture.noise(x + 5 * seed, y, z - 9 * seed, 3) > 0.8;
            return !pitted && distance <= edge;
        }

        /** A cross, then a block of four, then two blocks: the tip of the butte, leaning to the side its seed picks. */
        private boolean knot(int di, int dj, int fromEnd) {
            int sx = (seed & 1) == 0 ? 1 : -1;
            int sz = (seed & 2) == 0 ? 1 : -1;
            return switch (fromEnd) {
                case 2 -> Math.abs(di) + Math.abs(dj) <= 1;
                case 1 -> (di == 0 || di == sx) && (dj == 0 || dj == sz);
                default -> (seed & 4) == 0 ? dj == 0 && (di == 0 || di == sx) : di == 0 && (dj == 0 || dj == sz);
            };
        }

        private double shape(double t) {
            for (int k = 1; k < profile.length; k++) {
                if (t <= profile[k][0]) {
                    double u = (t - profile[k - 1][0]) / (profile[k][0] - profile[k - 1][0]);
                    return profile[k - 1][1] + u * (profile[k][1] - profile[k - 1][1]);
                }
            }
            return 0.0;
        }

        /** Keeps what hangs on the top at the middle, so nothing floats free of the butte. */
        private static void prune(boolean[][][] solid, int reach) {
            boolean[][][] kept = new boolean[solid.length][solid[0].length][solid[0].length];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            kept[0][reach][reach] = true;
            queue.add(new int[] {0, reach, reach});
            int[][] steps = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
            while (!queue.isEmpty()) {
                int[] at = queue.poll();
                for (int[] step : steps) {
                    int d = at[0] + step[0];
                    int i = at[1] + step[1];
                    int j = at[2] + step[2];
                    if (d >= 0 && d < solid.length && i >= 0 && i < solid[0].length && j >= 0 && j < solid[0].length
                            && solid[d][i][j] && !kept[d][i][j]) {
                        kept[d][i][j] = true;
                        queue.add(new int[] {d, i, j});
                    }
                }
            }
            for (int d = 0; d < solid.length; d++) {
                solid[d] = kept[d];
            }
        }

        /** Red sand floor with patches of coarse dirt and pale sand where rock lies under it, the cap, then banded terracotta. */
        private String block(int x, int y, int z, int d, boolean supported) {
            if (d == 0) {
                return supported ? floorBlock(x, y, z) : Texture.mix(x, y, z, 3, CROWN);
            }
            if (d <= CAP_LAYERS) {
                return Texture.mix(x, y, z, 2, CROWN);
            }
            double at = d + seed * 1.7 + 1.2 * (Texture.noise(x + 41 * seed, 0, z + 17 * seed, 7) - 0.5);
            at -= Math.floor(at / STRATA) * STRATA;
            int band = 0;
            while (band < THICKNESS.length - 1 && at >= THICKNESS[band]) {
                at -= THICKNESS[band];
                band++;
            }
            return Texture.mix(x, y, z, 2, BANDS[band]);
        }

        private static String floorBlock(int x, int y, int z) {
            double broad = Texture.noise(x + 311, 5, z - 127, 12);
            double fine = Texture.noise(x - 59, 9, z + 83, 5);
            double c = 0.7 * broad + 0.3 * fine;
            if (c < 0.31) {
                return Texture.mix(x, y, z, 2, PALE, PALE, PALE, SAND);
            }
            if (c > 0.65) {
                return Texture.mix(x, y, z, 2, DIRT, DIRT, DIRT, SAND);
            }
            return Texture.mix(x, y, z, 2, SAND, SAND, SAND, SAND, PALE, DIRT);
        }
    }
}
