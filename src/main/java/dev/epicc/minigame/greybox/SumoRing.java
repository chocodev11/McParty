package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Sumo stand-in, a sandstone dais in the middle of a sunny lake ringed by hills. The floor is a disc of radius 11 and
 * two layers thick, 23 across at its widest, two blocks over the water on a carved pedestal. Its top reads as a ring:
 * a quartz core a little wider than the floor that is left at the end, a light sandstone field, a copper band and a
 * mud brick rim whose underside is a row of upturned stairs, so the red ring of a shrink step shows against them.
 *
 * <p>The disc is {@code dx^2 + dz^2 <= 132} round the centre block, which is exactly the columns whose middle lies
 * within 11.5 of the centre marker, so the {@code edge} marker on the outer face of the compass cell makes the game
 * start from a floor with nothing to trim. A sprinting shove carries a player about seven blocks past the rim before
 * the fall height, so nothing but lily pads stands above the water within {@link #CLEAR} of the middle; whoever lands
 * on scenery further out is already out. Nothing touches the floor in its two rows ({@link #UNDERSIDE} and
 * {@link #SURFACE}), so the game's scan finds the disc and only the disc.
 *
 * <p>Round the dais: an islet with an oak and a mossy rock islet in the water, a boathouse with a jetty on the north
 * shore, a terraced viewing deck with benches, banners and a copper roofed pavilion on the south shore, a footpath with lamps round
 * the lake, a beach of sand, gravel and clay with reeds, and terraced hills with trees, boulders and flowers that
 * rise highest to the north-east and south-west and close the view all round.
 *
 * <p>Markers: {@code center} on the middle of the surface, {@code edge} on the east rim, {@code fall} one block under
 * the floor and above the water, and twelve {@code spawn} points 8 from the middle in ring order, each facing it. The
 * water stands 8 deep over a sand bed within 17 of the middle, and its surface is one block under the {@code fall}
 * height.
 */
public final class SumoRing {

    public static final String ID = "sumo";
    public static final String TEMPLATE = "sumo_arena";

    /** Walking level on the floor; the surface layer is the block below. */
    static final int GROUND = 64;
    static final int SURFACE = GROUND - 1;
    static final int UNDERSIDE = SURFACE - 1;
    /** Highest water block; its surface is one block higher still. */
    static final int WATER = UNDERSIDE - 3;
    private static final int BED = WATER - 9;
    private static final int ROCK = BED - 2;
    /** Disc radius in blocks; the true radius is half a block more, see the class comment. */
    static final int RADIUS = 11;
    /** Squared offset of the last column of the disc. */
    static final int REACH = RADIUS * RADIUS + RADIUS;
    /** Within this distance of the middle only the floor and lily pads stand above the water. */
    static final double CLEAR = 20.0;
    /** Squared offset of the last column of the floor that is left when the shrink stops at radius 3. */
    static final int LAST = 9;
    private static final int SPAWNS = 12;
    private static final int SPAWN_RING = 8;
    private static final int HALF = 22;
    private static final int EDGE = 58;
    private static final int TOP = GROUND + 42;
    private static final int NONE = Integer.MIN_VALUE;
    /** Squared offsets where the quartz disc ends and the copper band and the rim begin. */
    private static final int CORE = 12;
    private static final int BAND = 72;
    private static final int RIM = (RADIUS - 1) * (RADIUS - 1) + (RADIUS - 1);
    /** Distance past the shore line of the middle of the footpath round the lake. */
    private static final double PATH = 6.5;
    /** Height of one hill terrace. */
    private static final int STEP = 4;

    /** Boathouse walls and the water bay inside it; its walkways have their planks on {@link #DOCK}. */
    private static final int HOUSE_W = -17;
    private static final int HOUSE_E = -7;
    private static final int HOUSE_N = -38;
    private static final int HOUSE_S = -28;
    private static final int BAY_W = -14;
    private static final int BAY_E = -10;
    private static final int DOCK = WATER + 2;
    private static final int EAVE = DOCK + 6;
    /** The jetty runs south from the boathouse door to this row, which is still 22 from the middle. */
    private static final int JETTY_END = -21;
    private static final int JETTY_W = -9;
    private static final int JETTY_E = -7;

    /** Viewing deck: its front over the water, then three terraces up to the pavilion at the back. */
    private static final int DECK_W = -5;
    private static final int DECK_E = 11;
    private static final int DECK_N = 25;
    private static final int DECK_S = 34;

    private static final String OAK_LEAVES = "oak_leaves[persistent=true]";
    private static final String BIRCH_LEAVES = "birch_leaves[persistent=true]";
    private static final String SPRUCE_LEAVES = "spruce_leaves[persistent=true]";
    private static final String COPPER = "waxed_oxidized_cut_copper";
    private static final String COPPER_STAIRS = "waxed_oxidized_cut_copper_stairs";
    private static final String COPPER_SLAB = "waxed_oxidized_cut_copper_slab";
    private static final String POST = "stripped_spruce_log";
    private static final String FENCE = "spruce_fence";
    private static final String LANTERN = "lantern";
    private static final String BANNER = "cyan_banner[rotation=8]";
    private static final String[] FLOWERS = {"dandelion", "oxeye_daisy", "azure_bluet", "poppy", "dandelion",
            "cornflower", "oxeye_daisy", "allium"};

    /** An island in the lake: its middle, its radius and whether an oak grows on it. */
    private record Islet(int x, int z, double radius, boolean tree) {
    }

    private static final Islet[] ISLETS = {new Islet(-25, 9, 4.6, true), new Islet(24, -10, 3.6, false)};

    private final Voxels v;
    /** Row of the top block of the land, or {@link #NONE} in the open lake and outside the outline. */
    private final int[] ground = new int[(2 * EDGE + 1) * (2 * EDGE + 1)];
    /** Blocks past the shore line; negative in the lake. */
    private final double[] inland = new double[ground.length];

    private SumoRing(Voxels v) {
        this.v = v;
        java.util.Arrays.fill(ground, NONE);
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-EDGE, ROCK, -EDGE, EDGE, TOP, EDGE);
        SumoRing ring = new SumoRing(v);
        ring.land();
        ring.islets();
        ring.pedestal();
        ring.floor();
        ring.boathouse();
        ring.deck();
        ring.boulders();
        ring.trees();
        ring.lamps();
        ring.plants();
        List<Marker> markers = new ArrayList<>();
        markers.add(Marker.at("center", 0.5, GROUND, 0.5));
        markers.add(Marker.at("edge", RADIUS + 1.0, GROUND, 0.5));
        markers.add(Marker.at("fall", 0.5, UNDERSIDE - 1, 0.5));
        for (int i = 0; i < SPAWNS; i++) {
            double angle = 2.0 * Math.PI * i / SPAWNS;
            double x = Math.round(SPAWN_RING * Math.cos(angle)) + 0.5;
            double z = Math.round(SPAWN_RING * Math.sin(angle)) + 0.5;
            // facing the middle: the look direction of a yaw is (-sin, cos)
            float yaw = (float) Math.toDegrees(Math.atan2(x - 0.5, 0.5 - z));
            markers.add(new Marker("spawn", x, GROUND, z, yaw));
        }
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, GROUND, 0.5, 0.0f, 0.0f,
                -HALF, BED - 2, -HALF, HALF, GROUND + 36, HALF);
        return new GreyboxMap(ID, "Đài Giữa Hồ", arena, v, markers);
    }

    // ---- shape of the land ----

    private static double ease(double t) {
        double c = Math.clamp(t, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }

    private static int hash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return h ^ h >>> 16;
    }

    /** Radius of the shore line towards the column: coves and points between about 25 and 37, wider by the islets. */
    private static double shore(int x, int z) {
        double a = Math.atan2(z, x);
        double wave = 2.6 * Math.sin(2 * a + 0.7) + 2.0 * Math.sin(3 * a + 2.1) + 1.5 * Math.sin(5 * a + 4.0)
                + 0.9 * Math.sin(7 * a + 1.3);
        double room = 0;
        for (Islet islet : ISLETS) {
            double off = Math.IEEEremainder(Math.atan2(islet.z(), islet.x()) - a, 2 * Math.PI);
            room += 6.0 * Math.exp(-off * off / 0.09);
        }
        return 30.5 + wave + room + 2.4 * (Texture.noise(x, 7, z, 5) - 0.5);
    }

    /** Radius of the outer edge of the land towards the column. */
    private static double outline(int x, int z) {
        double a = Math.atan2(z, x);
        return EDGE - 6.0 + 2.2 * Math.sin(3 * a + 1.0) + 1.6 * Math.sin(5 * a + 3.0)
                + 4.0 * (Texture.noise(x, 4, z, 9) - 0.5);
    }

    /**
     * Height of the land over the top water row: a beach that leaves the water flush, a meadow a few blocks up, then
     * hills in broad terraces that climb for up to fourteen blocks, sooner where the land is narrow, and run out to a
     * rock cliff at the outer edge. The hills are highest to the north-east and south-west, so the two corner views
     * keep the lake in sight, and close the view from the floor all round.
     */
    private static double rise(int x, int z, double t, double edge) {
        double r = Math.max(1.0, Math.hypot(x, z));
        double side = (x - z) / (r * Math.sqrt(2.0));
        side *= side;
        double ridge = 1.0 - Math.abs(2.0 * Texture.noise(x, 13, z, 12) - 1.0);
        double amp = 9.5 + 10.0 * side + 6.0 * (Texture.noise(x, 2, z, 18) - 0.5) + 5.0 * ridge * ridge;
        double base = 1.3 * ease(t / 3.5) + 2.2 * ease((t - 3.0) / 7.0);
        // where the land is narrow (behind the coves by the islets) the hill climbs sooner, so no gap opens in the rim
        double climb = Math.clamp(t + edge - 10.0, 9.0, 14.0);
        double hill = amp * ease((t - 6.0) / climb);
        // a few broad terraces along slowly wandering contours, the top one running out to the outer cliff
        return base + STEP * Math.floor((hill + 1.5 * Texture.noise(x, 17, z, 16)) / STEP + 0.5);
    }

    private int index(int x, int z) {
        return (x + EDGE) * (2 * EDGE + 1) + z + EDGE;
    }

    private int ground(int x, int z) {
        return Math.abs(x) > EDGE || Math.abs(z) > EDGE ? NONE : ground[index(x, z)];
    }

    private double inland(int x, int z) {
        return inland[index(x, z)];
    }

    // ---- textures ----

    /** Bedrock of the hills: wavy beds three blocks high, two of stone to one of andesite, never single blocks. */
    private static String rock(int x, int y, int z) {
        int layer = Math.floorDiv(y + (int) Math.floor(3.0 * Texture.noise(x, 31, z, 14)), 3);
        return Math.floorMod(layer, 3) == 2 ? "andesite" : "stone";
    }

    private static String boulderRock(int x, int y, int z) {
        return Texture.mix(x, y, z, 3, "stone", "stone", "andesite");
    }

    private static String bed(int x, int y, int z) {
        return Texture.mix(x, y, z, 3, "sand", "sand", "sand", "gravel", "clay");
    }

    /** Light decking for every floor people walk on, so it reads against the spruce frames and the water. */
    private static String boards(int x, int y, int z) {
        return Texture.mix(x, y, z, 3, "oak_planks", "oak_planks", "oak_planks", "stripped_oak_wood");
    }

    private static String planks(int x, int y, int z) {
        return Texture.mix(x, y, z, 3, "spruce_planks", "spruce_planks", "spruce_planks", "stripped_spruce_wood");
    }

    private String surface(int x, int y, int z, double t, int drop) {
        double wet = 1.6 + 1.2 * Texture.noise(x, 6, z, 4);
        if (t < wet) {
            return bed(x, y, z);
        }
        if (t < wet + 2.6 && Texture.noise(x, 10, z, 3) > (t - wet) / 2.6) {
            return Texture.mix(x, y, z, 3, "sand", "sand", "sand", "coarse_dirt");
        }
        double path = Math.abs(t - PATH);
        if (path < 0.9 && drop <= 1) {
            return "dirt_path";
        }
        if (path < 1.5 && Texture.noise(x, 12, z, 2) > 0.55) {
            return Texture.mix(x, y, z, 2, "coarse_dirt", "gravel");
        }
        // moss lies in a few broad patches on the low ground by the water, never on the hills
        if (t < 10.0 && Texture.noise(x, 35, z, 9) > 0.62) {
            return "moss_block";
        }
        return "grass_block";
    }

    // ---- land and water ----

    private void land() {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                double t = Math.hypot(x, z) - shore(x, z);
                inland[index(x, z)] = t;
                if (t < 0) {
                    lake(x, z, t);
                    continue;
                }
                double edge = outline(x, z) - Math.hypot(x, z);
                if (edge >= 0) {
                    ground[index(x, z)] = WATER + (int) Math.floor(rise(x, z, t, edge));
                }
            }
        }
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                int top = ground(x, z);
                if (top == NONE) {
                    continue;
                }
                // how far the lowest neighbour lies below: two or more is a ledge face, drawn in rock
                int drop = 0;
                int lowest = top;
                for (Facing facing : Facing.values()) {
                    int next = ground(x + facing.dx(), z + facing.dz());
                    drop = Math.max(drop, top - (next == NONE ? ROCK : next));
                    if (next != NONE) {
                        lowest = Math.min(lowest, next);
                    }
                }
                double t = inland(x, z);
                double edge = outline(x, z) - Math.hypot(x, z);
                // the underside tapers towards the outer edge, but never above a neighbour's top, or the face has holes
                int bottom = Math.max(ROCK, Math.min(lowest,
                        top - 2 - (int) (edge * 1.2 + 3.0 * Texture.noise(x, 8, z, 5))));
                boolean beach = t < 4.5;
                // a low step is soil under its turf; every terrace face and the outer cliff are bare rock in beds
                int soil = drop >= 3 ? top : top - drop;
                for (int y = bottom; y < top; y++) {
                    String fill;
                    if (beach) {
                        fill = y >= top - 2 ? "sand" : rock(x, y, z);
                    } else {
                        fill = y >= soil ? "dirt" : rock(x, y, z);
                    }
                    v.set(x, y, z, fill);
                }
                v.set(x, top, z, surface(x, top, z, t, drop));
            }
        }
    }

    /** Sand bed 8 deep near the middle, climbing over the last eight blocks to the beach. */
    private void lake(int x, int z, double t) {
        double r = Math.hypot(x, z);
        int bed = BED + 1 + (int) Math.round(7.0 * ease((t + 8.0) / 8.0) * ease((r - 17.0) / 3.0));
        for (int y = ROCK; y < bed - 1; y++) {
            v.set(x, y, z, rock(x, y, z));
        }
        v.set(x, bed - 1, z, "sand");
        v.set(x, bed, z, bed(x, bed, z));
        v.fill(x, bed + 1, z, x, WATER, z, "water");
        if (bed <= BED + 3 && r > CLEAR && Texture.noise(x, 9, z, 4) > 0.62 && (hash(x, z) & 3) != 0) {
            v.set(x, bed + 1, z, "seagrass");
        }
    }

    private void islets() {
        for (Islet islet : ISLETS) {
            int reach = (int) Math.ceil(islet.radius()) + 3;
            for (int x = islet.x() - reach; x <= islet.x() + reach; x++) {
                for (int z = islet.z() - reach; z <= islet.z() + reach; z++) {
                    double d = Math.hypot(x - islet.x(), z - islet.z()) + 1.6 * (Texture.noise(x, 11, z, 3) - 0.5);
                    if (d > islet.radius() + 2.0) {
                        continue;
                    }
                    // a shallow sand shelf round the islet, then the islet itself
                    int top = d > islet.radius() ? WATER - 1
                            : WATER + (d < islet.radius() - 1.3 ? 1 : 0) + (d < islet.radius() - 2.8 ? 1 : 0);
                    for (int y = ROCK; y < top - 1; y++) {
                        v.set(x, y, z, rock(x, y, z));
                    }
                    v.set(x, top - 1, z, "sand");
                    v.set(x, top, z, top <= WATER ? bed(x, top, z)
                            : Texture.mix(x, top, z, 4, "grass_block", "grass_block", "grass_block", "moss_block"));
                    if (top > WATER) {
                        ground[index(x, z)] = top;
                    }
                }
            }
            if (islet.tree()) {
                oak(islet.x(), WATER + 2, islet.z(), 6, 3);
                boulder(islet.x() + 2, islet.z() - 2, 1.4, 2, WATER + 1);
            } else {
                boulder(islet.x(), islet.z(), 2.4, 4, WATER - 2);
                boulder(islet.x() - 2, islet.z() + 2, 1.6, 3, WATER - 1);
                boulder(islet.x() + 2, islet.z() + 1, 1.2, 2, WATER);
                bush(islet.x() + 1, WATER + 1, islet.z() - 3);
            }
        }
    }

    // ---- the dais ----

    /** A stepped foot on the bed, a shaft with a copper collar at the waterline and a corbelled capital. */
    private void pedestal() {
        for (int y = BED + 2; y < UNDERSIDE; y++) {
            int r = y == BED + 2 ? 6 : y == BED + 3 ? 5 : y < WATER ? 4 : y == WATER ? 4 : y == WATER + 1 ? 2 : 3;
            int limit = y == UNDERSIDE - 1 ? LAST : r * r + r;
            int inner = (r - 1) * (r - 1) + (r - 1);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int d = dx * dx + dz * dz;
                    if (d > limit) {
                        continue;
                    }
                    boolean outer = d > inner;
                    String block;
                    if (y == WATER) {
                        block = COPPER;
                    } else if (y == UNDERSIDE - 1) {
                        block = d > 4 ? stairs("sandstone_stairs", towardCentre(dx, dz), true, false) : "cut_sandstone";
                    } else if (y <= BED + 3 && outer) {
                        block = stairs("sandstone_stairs", towardCentre(dx, dz), false, true);
                    } else {
                        block = (dx + dz & 1) == 0 && outer ? "chiseled_sandstone" : "cut_sandstone";
                    }
                    v.set(dx, y, dz, block);
                }
            }
        }
    }

    private static Facing towardCentre(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx > 0 ? Facing.WEST : Facing.EAST;
        }
        return dz > 0 ? Facing.NORTH : Facing.SOUTH;
    }

    private static String stairs(String id, Facing facing, boolean upsideDown, boolean wet) {
        String state = Blocks.stairs(id, facing, upsideDown);
        return wet ? state.substring(0, state.length() - 1) + ",waterlogged=true]" : state;
    }

    private void floor() {
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                int d = dx * dx + dz * dz;
                if (d > REACH) {
                    continue;
                }
                v.set(dx, UNDERSIDE, dz, d > RIM ? stairs("mud_brick_stairs", towardCentre(dx, dz), true, false)
                        : Texture.mix(dx, UNDERSIDE, dz, 3, "cut_sandstone", "sandstone"));
                v.set(dx, SURFACE, dz, top(dx, dz, d));
            }
        }
    }

    private static String top(int x, int z, int d) {
        if (d == 0) {
            return "chiseled_quartz_block";
        }
        if (d <= CORE) {
            return Texture.mix(x, SURFACE, z, 2, "smooth_quartz", "smooth_quartz", "quartz_bricks");
        }
        if (d <= BAND) {
            return Texture.mix(x, SURFACE, z, 4, "smooth_sandstone", "smooth_sandstone", "cut_sandstone");
        }
        if (d <= RIM) {
            return COPPER;
        }
        return Texture.mix(x, SURFACE, z, 3, "mud_bricks", "mud_bricks", "packed_mud");
    }

    // ---- boathouse and jetty ----

    private void boathouse() {
        for (int x = HOUSE_W - 2; x <= HOUSE_E + 2; x++) {
            for (int z = HOUSE_N - 2; z <= HOUSE_S + 1; z++) {
                v.clear(x, DOCK + 1, z, x, TOP, z);
                int top = ground(x, z);
                if (top != NONE && top > DOCK) {
                    v.set(x, DOCK, z, Texture.mix(x, DOCK, z, 2, "gravel", "coarse_dirt", "dirt_path"));
                    ground[index(x, z)] = DOCK;
                }
            }
        }
        // the bay runs in from the lake to the back landing
        for (int x = BAY_W; x <= BAY_E; x++) {
            for (int z = HOUSE_N + 3; z <= HOUSE_S + 8; z++) {
                if (z > HOUSE_S && inland(x, z) < -2.0) {
                    break;
                }
                int bed = Math.min(WATER - 3, v.isAir(x, WATER - 3, z) ? WATER - 3 : WATER - 3);
                v.set(x, bed, z, "sand");
                v.fill(x, bed + 1, z, x, WATER, z, "water");
                v.clear(x, WATER + 1, z, x, DOCK, z);
                ground[index(x, z)] = NONE;
            }
        }
        for (int x = HOUSE_W; x <= HOUSE_E; x++) {
            for (int z = HOUSE_N; z <= HOUSE_S; z++) {
                boolean bay = x >= BAY_W && x <= BAY_E && z >= HOUSE_N + 3;
                if (!bay) {
                    v.set(x, DOCK, z, boards(x, DOCK, z));
                }
            }
        }
        int[] xs = {HOUSE_W, BAY_W - 1, BAY_E + 1, HOUSE_E};
        int[] zs = {HOUSE_N, (HOUSE_N + HOUSE_S) / 2, HOUSE_S};
        for (int x : xs) {
            for (int z : zs) {
                pile(x, z, EAVE - 1);
            }
        }
        pile(-12, HOUSE_N, EAVE - 1);
        // walls, with windows on the long sides and a beam along the eave
        for (int y = DOCK + 1; y < EAVE; y++) {
            for (int z = HOUSE_N; z <= HOUSE_S; z++) {
                for (int x : new int[]{HOUSE_W, HOUSE_E}) {
                    if (v.get(x, y, z).contains("log")) {
                        continue;
                    }
                    boolean window = (y == DOCK + 2 || y == DOCK + 3) && Math.floorMod(z - HOUSE_N, 5) != 0
                            && Math.floorMod(z - HOUSE_N, 5) != 4 && z != HOUSE_N && z != HOUSE_S;
                    v.set(x, y, z, y == EAVE - 1 ? Blocks.axis(POST, 'z') : window ? "glass_pane" : planks(x, y, z));
                }
            }
            for (int x = HOUSE_W + 1; x < HOUSE_E; x++) {
                if (!v.get(x, y, HOUSE_N).contains("log")) {
                    boolean door = x == -11 && y <= DOCK + 2;
                    v.set(x, y, HOUSE_N, y == EAVE - 1 ? Blocks.axis(POST, 'x') : door ? Voxels.AIR : planks(x, y, HOUSE_N));
                }
                if (v.get(x, y, HOUSE_S).contains("log")) {
                    continue;
                }
                boolean bayOpening = x >= BAY_W && x <= BAY_E && y < EAVE - 1;
                boolean jettyDoor = x == -8 && y <= DOCK + 3;
                String front = y == EAVE - 1 ? Blocks.axis(POST, 'x')
                        : bayOpening || jettyDoor ? Voxels.AIR
                        : x == -16 && y == DOCK + 3 ? "glass_pane" : planks(x, y, HOUSE_S);
                v.set(x, y, HOUSE_S, front);
            }
        }
        // copper gable roof, the ridge along z, with a slab cap
        for (int i = 0; i <= 5; i++) {
            for (int z = HOUSE_N - 1; z <= HOUSE_S + 1; z++) {
                v.set(HOUSE_W - 1 + i, EAVE + i, z, Blocks.stairs(COPPER_STAIRS, Facing.EAST, false));
                v.set(HOUSE_E + 1 - i, EAVE + i, z, Blocks.stairs(COPPER_STAIRS, Facing.WEST, false));
            }
        }
        for (int z = HOUSE_N - 1; z <= HOUSE_S + 1; z++) {
            v.set(-12, EAVE + 5, z, COPPER);
            v.set(-12, EAVE + 6, z, Blocks.slab(COPPER_SLAB, false));
        }
        for (int x = HOUSE_W; x <= HOUSE_E; x++) {
            int peak = EAVE + Math.min(x - HOUSE_W, HOUSE_E - x);
            for (int y = EAVE; y <= peak; y++) {
                for (int z : new int[]{HOUSE_N, HOUSE_S}) {
                    boolean round = z == HOUSE_S && Math.abs(x + 12) <= 1 && (y == EAVE + 2 || y == EAVE + 3);
                    v.set(x, y, z, round ? "glass_pane" : Texture.mix(x, y, z, 3, "spruce_planks", "spruce_planks",
                            "stripped_spruce_wood"));
                }
            }
        }
        v.set(-12, EAVE - 2, HOUSE_S, Blocks.hanging(LANTERN));
        v.set(HOUSE_W, EAVE - 3, HOUSE_S + 1, "cyan_wall_banner[facing=south]");
        v.set(HOUSE_E, EAVE - 3, HOUSE_S + 1, "cyan_wall_banner[facing=south]");
        v.fill(-12, EAVE + 1, -33, -12, EAVE + 4, -33, "iron_chain[axis=y]");
        v.set(-12, EAVE, -33, Blocks.hanging(LANTERN));
        boat(-12, HOUSE_N + 4, 1);
        // the gear on the walkways
        v.set(HOUSE_W + 1, DOCK + 1, HOUSE_N + 1, "barrel[facing=up]");
        v.set(HOUSE_W + 2, DOCK + 1, HOUSE_N + 1, "barrel[facing=up]");
        v.set(HOUSE_W + 1, DOCK + 2, HOUSE_N + 1, "barrel[facing=up]");
        v.set(HOUSE_E - 1, DOCK + 1, HOUSE_N + 1, Blocks.chest(Facing.SOUTH));
        v.set(HOUSE_E - 1, DOCK + 1, HOUSE_N + 4, "spruce_trapdoor[half=bottom,facing=west,open=false]");
        jetty();
    }

    /** A log post from the first solid block down to the bed up to {@code topY}. */
    private void pile(int x, int z, int topY) {
        int y = WATER;
        while (y > ROCK && (v.isAir(x, y, z) || v.get(x, y, z).contains("water"))) {
            y--;
        }
        v.fill(x, y + 1, z, x, topY, z, POST);
    }

    private void jetty() {
        for (int z = HOUSE_S + 1; z <= JETTY_END; z++) {
            for (int x = JETTY_W; x <= JETTY_E; x++) {
                v.clear(x, DOCK, z, x, DOCK + 4, z);
                v.set(x, DOCK - 1, z, Blocks.axis("stripped_oak_log", 'x'));
            }
            if (Math.floorMod(z - JETTY_END, 3) == 0) {
                pile(JETTY_W, z, DOCK - 2);
                pile(JETTY_E, z, DOCK - 2);
            }
        }
        for (int x : new int[]{JETTY_W, JETTY_E}) {
            v.fill(x, DOCK, JETTY_END, x, DOCK + 1, JETTY_END, FENCE);
            v.set(x, DOCK + 2, JETTY_END, LANTERN);
        }
        v.set(JETTY_E, DOCK, JETTY_END + 3 - 6, FENCE);
        boat(-5, JETTY_END - 4, -1);
    }

    /** A rowing boat three wide and six long at the waterline, its stern at {@code z0}. */
    private void boat(int cx, int z0, int dir) {
        for (int i = 0; i < 6; i++) {
            int z = z0 + dir * i;
            for (int dx = -1; dx <= 1; dx++) {
                if (i == 5 && dx != 0) {
                    continue;
                }
                v.set(cx + dx, WATER, z, "spruce_planks");
                boolean rim = i == 0 || i == 5 || dx != 0 || i == 3;
                v.set(cx + dx, WATER + 1, z, rim ? Blocks.slab("spruce_slab", false) : Voxels.AIR);
            }
        }
    }

    // ---- viewing deck ----

    private void deck() {
        for (int x = DECK_W; x <= DECK_E; x++) {
            for (int z = DECK_N; z <= DECK_S; z++) {
                int floor = deckFloor(z);
                v.clear(x, floor + 1, z, x, TOP, z);
                boolean front = z <= DECK_N + 2;
                if (!front) {
                    for (int y = floor - 1; y > ROCK && (v.isAir(x, y, z) || v.get(x, y, z).contains("water")
                            || y >= WATER); y--) {
                        v.set(x, y, z, planks(x, y, z));
                    }
                }
                v.set(x, floor, z, boards(x, floor, z));
                ground[index(x, z)] = NONE;
            }
        }
        for (int x = DECK_W; x <= DECK_E; x += 4) {
            pile(x, DECK_N, deckFloor(DECK_N) - 1);
        }
        // front rail, side rails that step up with the terraces, lamp posts on the corners
        for (int x = DECK_W + 1; x < DECK_E; x++) {
            v.set(x, deckFloor(DECK_N) + 1, DECK_N, FENCE);
        }
        for (int z = DECK_N; z <= DECK_S; z++) {
            for (int x : new int[]{DECK_W, DECK_E}) {
                v.set(x, deckFloor(z) + 1, z, FENCE);
            }
        }
        for (int x : new int[]{DECK_W, DECK_E}) {
            v.fill(x, deckFloor(DECK_N) + 1, DECK_N, x, deckFloor(DECK_N) + 5, DECK_N, POST);
            v.set(x, deckFloor(DECK_N) + 6, DECK_N, BANNER);
            v.set(x, deckFloor(DECK_N) + 3, DECK_N + 1, Blocks.hanging(LANTERN));
        }
        // three rows of benches facing the dais either side of the pavilion, an aisle down the middle
        for (int row = 0; row < 3; row++) {
            int z = DECK_N + 4 + 2 * row;
            for (int x = DECK_W + 2; x <= DECK_E - 2; x++) {
                if (x == 3 || row == 2 && x >= 0 && x <= 6) {
                    continue;
                }
                boolean end = x == DECK_W + 2 || x == DECK_E - 2 || x == 2 || x == 4;
                v.set(x, deckFloor(z) + 1, z, end ? Blocks.slab("spruce_slab", false)
                        : Blocks.stairs("spruce_stairs", Facing.SOUTH, false));
            }
        }
        pavilion(3, DECK_S - 2);
        // planters with azaleas along the side rails
        for (int z = DECK_N + 3; z <= DECK_S; z += 3) {
            for (int x : new int[]{DECK_W + 1, DECK_E - 1}) {
                v.set(x, deckFloor(z) + 1, z, (z & 1) == 0 ? "potted_flowering_azalea_bush" : "barrel[facing=up]");
            }
        }
        v.set(DECK_W + 1, deckFloor(DECK_N) + 1, DECK_N + 1, "potted_flowering_azalea_bush");
        v.set(DECK_E - 1, deckFloor(DECK_N) + 1, DECK_N + 1, "potted_flowering_azalea_bush");
    }

    /** A square pavilion five wide round {@code (cx, cz)} with a copper hip roof and a lantern under the peak. */
    private void pavilion(int cx, int cz) {
        int floor = deckFloor(cz + 2);
        for (int x = cx - 3; x <= cx + 3; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                v.set(x, floor, z, boards(x, floor, z));
                for (int y = deckFloor(z) + 1; y < floor; y++) {
                    v.set(x, y, z, planks(x, y, z));
                }
            }
        }
        int eave = floor + 4;
        for (int x : new int[]{cx - 3, cx + 3}) {
            for (int z : new int[]{cz - 2, cz + 2}) {
                v.fill(x, floor + 1, z, x, eave - 1, z, POST);
            }
        }
        for (int x = cx - 2; x <= cx + 2; x++) {
            v.set(x, eave - 1, cz - 2, Blocks.stairs("spruce_stairs", Facing.SOUTH, true));
            v.set(x, eave - 1, cz + 2, Blocks.stairs("spruce_stairs", Facing.NORTH, true));
        }
        for (int i = 0; i <= 2; i++) {
            int y = eave + i;
            for (int x = cx - 4 + i; x <= cx + 4 - i; x++) {
                v.set(x, y, cz - 3 + i, Blocks.stairs(COPPER_STAIRS, Facing.SOUTH, false));
                v.set(x, y, cz + 3 - i, Blocks.stairs(COPPER_STAIRS, Facing.NORTH, false));
            }
            for (int z = cz - 2 + i; z <= cz + 2 - i; z++) {
                v.set(cx - 4 + i, y, z, Blocks.stairs(COPPER_STAIRS, Facing.EAST, false));
                v.set(cx + 4 - i, y, z, Blocks.stairs(COPPER_STAIRS, Facing.WEST, false));
            }
        }
        v.fill(cx - 1, eave + 3, cz, cx + 1, eave + 3, cz, COPPER);
        v.set(cx, eave + 4, cz, Blocks.slab(COPPER_SLAB, false));
        v.set(cx, eave + 2, cz, Blocks.hanging(LANTERN));
        v.set(cx - 2, eave - 2, cz - 3, "cyan_wall_banner[facing=north]");
        v.set(cx + 2, eave - 2, cz - 3, "cyan_wall_banner[facing=north]");
        v.set(cx - 2, floor + 1, cz + 1, Blocks.stairs("spruce_stairs", Facing.SOUTH, false));
        v.set(cx + 2, floor + 1, cz + 1, Blocks.stairs("spruce_stairs", Facing.SOUTH, false));
        v.set(cx, floor + 1, cz + 1, "barrel[facing=up]");
    }

    /** Planks row of the deck in a row: the front over the water, then a step up every second row. */
    private static int deckFloor(int z) {
        return WATER + 1 + Math.max(0, (z - DECK_N - 1) / 2);
    }

    private static boolean reserved(int x, int z) {
        return x >= HOUSE_W - 3 && x <= HOUSE_E + 3 && z >= HOUSE_N - 3 && z <= JETTY_END + 1
                || x >= DECK_W - 3 && x <= DECK_E + 3 && z >= DECK_N - 2 && z <= DECK_S + 3;
    }

    // ---- scenery ----

    /** Mossy boulders on the shore and the hills, on a jittered ring so they never stand in rows. */
    private void boulders() {
        for (int i = 0; i < 26; i++) {
            int h = hash(i, 91);
            double angle = 2 * Math.PI * (i + 0.5 * (Math.floorMod(h, 100) / 100.0)) / 26;
            double past = i % 3 == 0 ? 1.5 + Math.floorMod(h >>> 8, 3) : 9.0 + Math.floorMod(h >>> 8, 14);
            int x = 0;
            int z = 0;
            for (double r = 20; r < EDGE; r += 0.5) {
                x = (int) Math.round(r * Math.cos(angle));
                z = (int) Math.round(r * Math.sin(angle));
                if (inland(x, z) >= past) {
                    break;
                }
            }
            if (ground(x, z) == NONE || reserved(x, z) || Math.max(Math.abs(x), Math.abs(z)) > EDGE - 4) {
                continue;
            }
            double size = 1.2 + Math.floorMod(h >>> 16, 4) * 0.5;
            boulder(x, z, size, (int) Math.round(size + 0.6), ground(x, z) - 1);
        }
    }

    /** A lumpy half ellipsoid of rock with moss on its crown. */
    private void boulder(int cx, int cz, double radius, int height, int base) {
        int reach = (int) Math.ceil(radius) + 1;
        for (int dz = -reach; dz <= reach; dz++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int x = cx + dx;
                int z = cz + dz;
                int roof = -1;
                for (int dy = 0; dy <= height; dy++) {
                    double lump = 0.5 * (Texture.noise(x, base + dy, z, 3) - 0.5);
                    double round = (dx * dx + dz * dz) / ((radius + 0.5) * (radius + 0.5))
                            + (double) (dy * dy) / ((height + 0.5) * (height + 0.5));
                    if (round <= 1.0 + lump) {
                        roof = dy;
                    }
                }
                if (roof < 0) {
                    continue;
                }
                int topY = base + roof;
                for (int y = base - 2; y <= topY; y++) {
                    v.set(x, y, z, boulderRock(x, y, z));
                }
                if (inland(cx, cz) < 10.0 && Texture.noise(x, 3, z, 3) > 0.42) {
                    v.set(x, topY, z, "moss_block");
                    if (Texture.noise(x, 5, z, 2) > 0.6 && v.isAir(x, topY + 1, z)) {
                        v.set(x, topY + 1, z, "moss_carpet");
                    }
                }
            }
        }
    }

    private void trees() {
        for (int gx = -EDGE + 3; gx <= EDGE - 3; gx += 4) {
            for (int gz = -EDGE + 3; gz <= EDGE - 3; gz += 4) {
                int h = hash(gx, gz);
                int x = gx + Math.floorMod(h, 3) - 1;
                int z = gz + Math.floorMod(h >>> 8, 3) - 1;
                int top = ground(x, z);
                if (top == NONE || top > TOP - 14 || Math.max(Math.abs(x), Math.abs(z)) > EDGE - 4 || reserved(x, z)) {
                    continue;
                }
                double t = inland(x, z);
                String soil = v.get(x, top, z);
                if (t < 4.0 || Math.abs(t - PATH) < 2.0 || !(soil.endsWith("grass_block") || soil.endsWith("moss_block"))
                        || !level(x, z, top)) {
                    continue;
                }
                // groves on the hills, a few loose trees on the meadow
                double grove = Texture.noise(x, 21, z, 14);
                double chance = 0.1 + 0.65 * ease((t - 8.0) / 5.0) * (0.4 + 0.6 * ease((grove - 0.25) / 0.3));
                if ((h >>> 16 & 0xFF) / 255.0 > chance) {
                    continue;
                }
                int kind = Math.floorMod(h >>> 24, 10);
                int grow = Math.floorMod(h >>> 4, 3);
                if (top >= WATER + 11 && kind < 4) {
                    spruce(x, top, z, 7 + grow);
                } else if (kind < 7) {
                    oak(x, top, z, 4 + grow, grow == 2 ? 3 : 2);
                } else if (kind < 9) {
                    birch(x, top, z, 6 + grow);
                } else {
                    bush(x, top + 1, z);
                }
            }
        }
        // two big oaks shade the deck
        oak(DECK_W - 5, groundNear(DECK_W - 5, DECK_S - 1), DECK_S - 1, 6, 3);
        oak(DECK_E + 5, groundNear(DECK_E + 5, DECK_S - 2), DECK_S - 2, 5, 3);
    }

    private int groundNear(int x, int z) {
        int top = ground(x, z);
        return top == NONE ? WATER + 1 : top;
    }

    private boolean level(int x, int z, int top) {
        for (Facing facing : Facing.values()) {
            int next = ground(x + facing.dx(), z + facing.dz());
            if (next == NONE || Math.abs(next - top) > 4) {
                return false;
            }
        }
        return true;
    }

    private void leaf(int x, int y, int z, String leaves) {
        if (v.contains(x, y, z) && v.isAir(x, y, z)) {
            v.set(x, y, z, leaves);
        }
    }

    /** A broad oak: a trunk, a ragged round crown and a few leaves hanging below it. */
    private void oak(int x, int top, int z, int height, int radius) {
        int crown = top + height;
        v.fill(x, top + 1, z, x, crown, z, "oak_log");
        for (int dy = -2; dy <= 2; dy++) {
            double r = radius + 0.45 - (dy == 2 ? 1.6 : dy == -2 ? 1.0 : Math.abs(dy) * 0.25);
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    double d = Math.hypot(dx, dz) + 0.9 * (Texture.noise(x + dx, crown + dy, z + dz, 2) - 0.5);
                    if (d <= r) {
                        leaf(x + dx, crown + dy, z + dz, OAK_LEAVES);
                    }
                }
            }
        }
    }

    private void birch(int x, int top, int z, int height) {
        int crown = top + height;
        v.fill(x, top + 1, z, x, crown - 1, z, "birch_log");
        for (int dy = -3; dy <= 1; dy++) {
            double r = dy == 1 ? 0.6 : dy == -3 ? 1.2 : 1.8;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    double d = Math.hypot(dx, dz) + 0.7 * (Texture.noise(x + dx, crown + dy, z + dz, 2) - 0.5);
                    if (d <= r) {
                        leaf(x + dx, crown + dy, z + dz, BIRCH_LEAVES);
                    }
                }
            }
        }
    }

    private void spruce(int x, int top, int z, int height) {
        v.fill(x, top + 1, z, x, top + height, z, "spruce_log");
        int[] tiers = {0, 1, 1, 2, 1, 2, 2, 3, 2, 3};
        for (int t = 0; t < height - 1; t++) {
            int r = tiers[Math.min(t, tiers.length - 1)];
            int y = top + height + 1 - t;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz <= r * r + r - (r > 1 ? 1 : 0)) {
                        leaf(x + dx, y, z + dz, SPRUCE_LEAVES);
                    }
                }
            }
        }
    }

    /** A low mound of azalea leaves, some in flower. */
    private void bush(int x, int y, int z) {
        String leaves = (hash(x, z) & 1) == 0 ? "flowering_azalea_leaves[persistent=true]" : "azalea_leaves[persistent=true]";
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) + Math.abs(dz) < 2) {
                    leaf(x + dx, y, z + dz, leaves);
                }
            }
        }
        leaf(x, y + 1, z, leaves);
    }

    /** Lamps on the land side of the footpath, every thirty degrees where the deck and boathouse leave room. */
    private void lamps() {
        for (int i = 0; i < 12; i++) {
            double angle = 2 * Math.PI * (i + 0.25) / 12;
            for (double r = 22; r < EDGE; r += 0.5) {
                int x = (int) Math.round(r * Math.cos(angle));
                int z = (int) Math.round(r * Math.sin(angle));
                if (inland(x, z) < PATH + 1.4) {
                    continue;
                }
                int top = ground(x, z);
                if (top != NONE && !reserved(x, z) && v.isAir(x, top + 1, z)) {
                    v.set(x, top + 1, z, POST);
                    v.fill(x, top + 2, z, x, top + 3, z, FENCE);
                    v.set(x, top + 4, z, LANTERN);
                }
                break;
            }
        }
    }

    /** Grass and flower patches, reeds along the waterline and lily pads on the water. */
    private void plants() {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                int top = ground(x, z);
                int h = hash(x, z);
                if (top == NONE) {
                    lily(x, z, h);
                    continue;
                }
                if (reserved(x, z) || !v.contains(x, top + 3, z) || !v.isAir(x, top + 1, z)) {
                    continue;
                }
                String below = v.get(x, top, z);
                if (top <= WATER + 1 && nextToWater(x, top, z) && !below.endsWith("gravel")
                        && !below.endsWith("clay") && Texture.noise(x, 12, z, 3) > 0.45) {
                    int tall = 1 + Math.floorMod(h >>> 6, 3);
                    v.fill(x, top + 1, z, x, top + tall, z, "sugar_cane");
                    continue;
                }
                if (!below.endsWith("grass_block")) {
                    continue;
                }
                int roll = Math.floorMod(h >>> 8, 100);
                if (Texture.noise(x, 5, z, 6) > 0.66 && roll < 70) {
                    v.set(x, top + 1, z, Texture.mix(x, 0, z, 4, FLOWERS));
                } else if (roll < 22) {
                    v.set(x, top + 1, z, "short_grass");
                } else if (roll < 26) {
                    v.set(x, top + 1, z, "fern");
                }
            }
        }
    }

    private boolean nextToWater(int x, int y, int z) {
        for (Facing facing : Facing.values()) {
            if (v.get(x + facing.dx(), y, z + facing.dz()).endsWith("water")
                    || v.get(x + facing.dx(), WATER, z + facing.dz()).endsWith("water")) {
                return true;
            }
        }
        return false;
    }

    private void lily(int x, int z, int h) {
        double r = Math.hypot(x, z);
        if (r < 15.5 || !v.get(x, WATER, z).endsWith("water") || !v.isAir(x, WATER + 1, z) || reserved(x, z)) {
            return;
        }
        // pads gather in rafts: dense in the middle of a patch of the noise, thinning to its edge
        double raft = Texture.noise(x, 14, z, 3) + (inland(x, z) > -5.0 ? 0.08 : 0.0);
        int fill = Math.floorMod(h, 100);
        if (raft > 0.76 && fill < 80 || raft > 0.70 && fill < 25) {
            v.set(x, WATER + 1, z, "lily_pad");
        }
    }
}
