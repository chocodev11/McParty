package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Hot Potato stand-in, an ice rink in a winter market hall, 45x45 of play space. A round rink of packed ice (radius 16)
 * fills the middle. One block high spruce boards close it in, with twelve gates three wide every 30 degrees,
 * flanked by glowing posts as low as the boards, so that a runner who slides into the edge of a gate only bumps a
 * board; a red carpet rail, a sixteenth of a block thin, runs along the top of the boards. Outside the boards runs a
 * ring walkway of ordinary stone where the grip comes back: a runner leaves the slide through a gate over a threshold
 * of smooth stone and a painted red curb that marks where the ice ends, and a chaser who comes in fast overshoots.
 * On the ice stand a frozen fountain (radius 3) and four pillars to juke round, banded with warm shroomlight. The market lies outside the walkway, so that it frames the play and never clutters it: a
 * chalet in each corner with a kiosk (red and white awning) and a stack of crates against each of its two walls, and a
 * planted spruce on both sides of every portal. Red is the one accent of the hall: rail, curb and awnings; the warm
 * light is shroomlight and lanterns. Nothing leaves a pocket against a wall, so a holder cannot pin a runner in one.
 * <p>
 * The hall is roofed by one glazed sail vault on four arched walls, with a round opening over the rink, so the ice,
 * the boards and the walkway lie under the sky and the market round them under glass. Thin spruce fence ribs hold the
 * glass, with a lantern hung under every crossing of the two hoops and the eight spokes. A stone tower with a hip roof
 * and a spire stands on every outside corner and a gabled porch in front of every portal, so that the hall has a
 * skyline. Snowdrifts with crests, boulders and groves of spruce lie outside, seen through the windows, and a path
 * leads away from the south portal.
 * <p>
 * The arena spawn is on the ice south of the fountain with a clear circle of five blocks round it, so the ring the game
 * draws round the spawn (radius four) stands on bare ice. The 12 {@code spawn} markers lie on the ice on a circle of
 * nine and a half blocks round the fountain, facing it, in order round the circle: the game takes every n-th of them
 * for n players, so a small party starts spread over the whole rink with room to run. Obstacles are the same in every
 * quarter; only the goods in the kiosks differ.
 */
public final class HotPotatoRink {

    public static final String ID = "hot_potato@rink";
    public static final String TEMPLATE = "hot_potato_rink";

    /** Walking level; the floor is the block below. */
    static final int GROUND = 64;
    static final int FLOOR = GROUND - 1;
    /** Playable cells run from -HALF to HALF on both axes: 45 blocks. */
    static final int HALF = 22;
    /** Outer row of the two block thick wall. */
    static final int WALL = HALF + 2;
    /** The ice is the cells of a disc of this radius. */
    static final int RINK = 16;
    /** Ring of boards, the cells just outside the ice. */
    static final int BOARDS = RINK + 1;
    /** A gate every 30 degrees, starting due east. */
    static final int GATES = 12;
    /** Half the width of a gate in blocks of arc; the posts stand in the next block of arc. */
    private static final double GATE_ARC = 1.6;
    /** Outer radius of the walkway; a dark inlay one block wide closes it. */
    static final int WALKWAY = 20;
    /** Spawn block, on the ice south of the fountain. */
    static final int SPAWN_X = 0;
    static final int SPAWN_Z = 9;
    /** Clear circle round the spawn that the tests demand. */
    static final double SPAWN_CLEAR = 5.0;
    /** The twelve spawn markers lie on a circle of this radius round the fountain. */
    static final double SPAWN_RING = 9.5;

    /** Row of the cornice; the vault rises from it. */
    static final int SPRING = GROUND + 8;
    private static final int RISE = 14;
    /** Squared radius of the sphere through the corners of the hall, which the vault flattens. */
    private static final double VAULT = 2.0 * WALL * WALL;
    private static final int EDGE = 48;
    private static final int SKY = GROUND + 32;
    /** Centres of the four pillars on the ice are at plus or minus this on both axes. */
    private static final int PILLAR = 8;
    private static final double[] HOOPS = {19.0};
    /** The vault is open to the sky inside this distance from the middle, so the whole rink and its walkway lie free. */
    private static final double OCULUS = 18.5;
    /** Top row of a corner tower, a projecting cornice; its spire stands on it. */
    private static final int TOWER = GROUND + 15;
    /** Snowfield: flat out to this distance from the middle of the hall, drifts beyond it. */
    private static final int APRON = WALL + 6;

    private static final String ICE = "packed_ice";
    private static final String DEEP_ICE = "blue_ice";
    private static final String FROST = "calcite";
    /** Warm light: the gate posts, as low as the boards so that a sliding runner never clips a pillar, and the pillar bands. */
    private static final String POST = "shroomlight";
    /** The one accent: a thin rail on the boards, the curb outside them and the awnings of the market. */
    private static final String RAIL = "red_carpet";
    private static final String CURB = "red_terracotta";
    private static final String AWNING = "red_wool";
    private static final String AWNING_WHITE = "white_wool";
    private static final String[] ROCK = {"stone", "stone", "andesite", "cobblestone"};
    private static final String RIB = "spruce_fence";
    private static final String TIMBER = "spruce_planks";
    private static final String TIMBER_STAIRS = "spruce_stairs";
    private static final String LOG = Blocks.axis("stripped_spruce_log", 'y');
    private static final String STONE = "stone_bricks";
    private static final String TRIM = "polished_andesite";
    private static final String GLASS = "glass";
    private static final String PANE = "glass_pane";
    private static final String LANTERN = "lantern";
    private static final String HANGING = Blocks.hanging(LANTERN);
    private static final String LEAVES = "spruce_leaves[persistent=true]";
    private static final String LIGHT = "light[level=14]";

    /** Goods on the counter of a kiosk between its two posts: barrel, hay, cauldron, crafting table. */
    private static final String[] GOODS = {"HBH", "KCK"};
    /** Radius of the tiers of a conifer from the top down: narrow and wide in turn, so that the edge stays ragged. */
    private static final int[] TIERS = {0, 1, 1, 2, 1, 2, 3, 2, 3, 3, 3};

    private final Voxels v;
    private final Turn turn;

    private HotPotatoRink(Voxels v, Turn turn) {
        this.v = v;
        this.turn = turn;
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-EDGE, GROUND - 4, -EDGE, EDGE, SKY, EDGE);
        terrain(v);
        floor(v);
        fountain(v);
        List<HotPotatoRink> quarters = new ArrayList<>();
        v.quarters(0, 0, turn -> quarters.add(new HotPotatoRink(v, turn)));
        quarters.forEach(HotPotatoRink::boards);
        quarters.forEach(HotPotatoRink::wall);
        quarters.forEach(HotPotatoRink::market);
        quarters.forEach(HotPotatoRink::pillar);
        vault(v);
        quarters.forEach(HotPotatoRink::tower);
        quarters.forEach(HotPotatoRink::porch);
        lights(v);
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, SPAWN_X + 0.5, GROUND, SPAWN_Z + 0.5, 180.0f, 6.0f,
                -HALF - 1, GROUND - 2, -HALF - 1, HALF + 1, GROUND + 18, HALF + 1);
        return new GreyboxMap(ID, "Sân Băng", arena, v, markers());
    }

    /**
     * Twelve starts on the ice round the fountain, in plain order round the circle. The game gives {@code n} players
     * every {@code 12 / n}-th of them ({@code ArenaSpawns.spread}), which only spreads them if the list runs round once.
     */
    private static List<Marker> markers() {
        List<Marker> markers = new ArrayList<>();
        double cx = 0.5;
        double cz = 0.5;
        for (int slot = 0; slot < 12; slot++) {
            double angle = 2.0 * Math.PI * slot / 12;
            double x = cx + Math.cos(angle) * SPAWN_RING;
            double z = cz + Math.sin(angle) * SPAWN_RING;
            float yaw = (float) Math.toDegrees(Math.atan2(x - cx, cz - z));
            markers.add(new Marker("spawn", x, GROUND, z, yaw));
        }
        return markers;
    }

    private void set(int x, int y, int z, String block) {
        turn.set(x, y, z, block);
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
        turn.fill(x0, y0, z0, x1, y1, z1, block);
    }

    private String mix(int patch, int x, int y, int z, String... blocks) {
        return Texture.mix(turn.x(x, z), y, turn.z(x, z), patch, blocks);
    }

    private String stairs(String id, Facing ascent, boolean upsideDown) {
        return Blocks.stairs(id, turn.face(ascent), upsideDown);
    }

    /** Cells of a disc, rounded like {@link Voxels#disc} and cut off where the wall begins. */
    private void disc(int cx, int y, int cz, int r, String block) {
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                if (dx * dx + dz * dz <= r * r + r && Math.max(Math.abs(cx + dx), Math.abs(cz + dz)) <= HALF) {
                    set(cx + dx, y, cz + dz, block);
                }
            }
        }
    }

    // ---- ground ----

    private static double ease(double t) {
        double c = Math.clamp(t, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }

    /**
     * Height of the snowfield above the floor row outside the hall: flat at the walls and on the path, then drifts
     * with crests that grow towards the edge. The fraction of a block is drawn with snow layers, so a slope has no
     * steps. A crest runs where a noise that turns over about twelve blocks crosses its middle, so the ridges are long
     * and bent, never in rows. The far hills are low and wide: three blocks more at most, on noise that turns over
     * about thirty blocks.
     */
    private static double drift(int x, int z) {
        int out = Math.max(Math.abs(x), Math.abs(z));
        double near = ease((out - APRON) / 5.0);
        double far = ease((out - 34) / 14.0);
        double lane = z > 0 ? ease((Math.abs(x) - 3) / 8.0) : 1.0;
        double swell = 0.7 * Texture.noise(x, 3, z, 28) + 0.3 * Texture.noise(x, 5, z, 14);
        double ridge = 1.0 - Math.abs(2.0 * Texture.noise(x, 13, z, 12) - 1.0);
        ridge *= ridge;
        // half a block of unevenness right up to the walls, but not in front of a portal, where the porch and the path are
        double skirt = 0.5 * ease((out - WALL) / 3.0) * ease((Math.min(Math.abs(x), Math.abs(z)) - 9) / 4.0)
                * Texture.noise(x, 15, z, 5);
        return lane * (skirt + near * (swell + 1.8 * ridge * ridge)
                + far * 3.0 * (0.75 * Texture.noise(x, 7, z, 34) + 0.25 * Texture.noise(x, 9, z, 17)));
    }

    /** Height of the snowfield in eighths of a block above the floor row. */
    private static int eighths(int x, int z) {
        return (int) Math.round(drift(x, z) * 8.0);
    }

    /** Row of the highest full block of the snowfield in this column. */
    private static int top(int x, int z) {
        return FLOOR + (eighths(x, z) >> 3);
    }

    private static void terrain(Voxels v) {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) <= WALL) {
                    continue;
                }
                int eighths = eighths(x, z);
                int top = FLOOR + (eighths >> 3);
                int layers = eighths & 7;
                v.fill(x, GROUND - 4, z, x, FLOOR - 1, z, "stone");
                v.fill(x, FLOOR, z, x, top, z, "snow_block");
                if (layers > 0) {
                    v.set(x, top + 1, z, "snow[layers=" + layers + "]");
                }
            }
        }
        // the path out of the south portal, lit by posts
        for (int z = WALL + 1; z <= EDGE; z++) {
            for (int x = -2; x <= 2; x++) {
                v.set(x, FLOOR, z, Texture.mix(x, 0, z, 3, STONE, STONE, "andesite"));
            }
            if (z % 8 == 0) {
                for (int side : new int[]{-3, 3}) {
                    v.fill(side, GROUND, z, side, GROUND + 2, z, "spruce_fence");
                    v.set(side, GROUND + 3, z, LANTERN);
                }
            }
        }
        scenery(v);
    }

    /**
     * Groves of spruce and fields of boulders on a jittered grid beyond the apron, where a cell's hash says so, so the
     * snow is never an empty plain. Every cell has its own seed, so the same map comes out every time.
     */
    private static void scenery(Voxels v) {
        for (int gx = -EDGE + 4; gx <= EDGE - 4; gx += 12) {
            for (int gz = -EDGE + 4; gz <= EDGE - 4; gz += 12) {
                int h = hash(gx, gz);
                int x = gx + Math.floorMod(h, 7) - 3;
                int z = gz + Math.floorMod(h >>> 8, 7) - 3;
                boolean path = Math.abs(x) <= 10 && z > 0;
                if (Math.max(Math.abs(x), Math.abs(z)) < 33 || path) {
                    continue;
                }
                Random random = new Random(h);
                switch (Math.floorMod(h >>> 16, 5)) {
                    case 0, 1 -> grove(v, x, z, random);
                    case 2, 3 -> boulders(v, x, z, random);
                    default -> {
                    }
                }
            }
        }
    }

    /** Four to six spruces round a point, tallest in the middle, over a patch of bare forest floor in the middle. */
    private static void grove(Voxels v, int cx, int cz, Random random) {
        int reach = 5;
        for (int dz = -reach - 1; dz <= reach + 1; dz++) {
            for (int dx = -reach - 1; dx <= reach + 1; dx++) {
                int x = cx + dx;
                int z = cz + dz;
                double edge = 3.5 + 3.0 * (Texture.noise(x, 17, z, 4) - 0.5);
                if (Math.hypot(dx, dz) > edge || Math.max(Math.abs(x), Math.abs(z)) > EDGE) {
                    continue;
                }
                v.set(x, top(x, z), z, "podzol");
                if (v.get(x, top(x, z) + 1, z).contains("snow[")) {
                    v.set(x, top(x, z) + 1, z, Voxels.AIR);
                }
            }
        }
        List<int[]> trees = new ArrayList<>();
        for (int attempt = 0; attempt < 24 && trees.size() < 6; attempt++) {
            int x = cx + random.nextInt(2 * reach + 1) - reach;
            int z = cz + random.nextInt(2 * reach + 1) - reach;
            boolean crowded = trees.stream().anyMatch(tree -> Math.hypot(tree[0] - x, tree[1] - z) < 3.5);
            if (crowded || Math.max(Math.abs(x), Math.abs(z)) > EDGE - 3 || Math.max(Math.abs(x), Math.abs(z)) < 32) {
                continue;
            }
            trees.add(new int[]{x, z});
        }
        for (int[] tree : trees) {
            int middle = 5 - (int) Math.min(5.0, Math.hypot(tree[0] - cx, tree[1] - cz));
            spruce(v, tree[0], top(tree[0], tree[1]) + 1, tree[1], 6 + middle + random.nextInt(3));
        }
    }

    /** Two to four boulders of different sizes with a snowy shrub beside them. */
    private static void boulders(Voxels v, int cx, int cz, Random random) {
        List<int[]> rocks = new ArrayList<>();
        int[] sizes = {3, 2, 2, 1};
        int count = 2 + random.nextInt(3);
        for (int attempt = 0; attempt < 20 && rocks.size() < count; attempt++) {
            int radius = Math.max(1, sizes[rocks.size()] - random.nextInt(2));
            int x = cx + random.nextInt(11) - 5;
            int z = cz + random.nextInt(11) - 5;
            boolean crowded = rocks.stream().anyMatch(rock -> Math.hypot(rock[0] - x, rock[1] - z) < rock[2] + radius + 2.5);
            if (crowded || Math.max(Math.abs(x), Math.abs(z)) > EDGE - 4 || Math.max(Math.abs(x), Math.abs(z)) < 32) {
                continue;
            }
            rocks.add(new int[]{x, z, radius});
        }
        for (int[] rock : rocks) {
            boulder(v, rock[0], rock[1], rock[2]);
        }
        int sx = cx + random.nextInt(5) - 2;
        int sz = cz + random.nextInt(5) - 2;
        if (rocks.stream().noneMatch(rock -> Math.hypot(rock[0] - sx, rock[1] - sz) < rock[2] + 2.0)
                && Math.max(Math.abs(sx), Math.abs(sz)) <= EDGE - 3 && Math.max(Math.abs(sx), Math.abs(sz)) >= 32) {
            shrub(v, sx, sz);
        }
    }

    /** A lumpy half ellipsoid of grey stone with snow on its crown, as wide as {@code 2 * radius + 1}. */
    private static void boulder(Voxels v, int cx, int cz, int radius) {
        int base = top(cx, cz);
        int height = radius + 1;
        for (int dz = -radius - 1; dz <= radius + 1; dz++) {
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                int x = cx + dx;
                int z = cz + dz;
                int roof = 0;
                for (int dy = 1; dy <= height; dy++) {
                    double lump = 0.5 * (Texture.noise(x, dy, z, 3) - 0.5);
                    double round = (dx * dx + dz * dz) / ((radius + 0.5) * (radius + 0.5)) + (double) (dy * dy) / (height * height);
                    if (round <= 1.0 + lump) {
                        roof = dy;
                    }
                }
                int ground = top(x, z);
                if (base + roof <= ground || roof == 0) {
                    continue;
                }
                for (int y = ground + 1; y <= base + roof; y++) {
                    v.set(x, y, z, Texture.mix(x, y, z, 3, ROCK));
                }
                if (roof >= height - 1) {
                    v.set(x, base + roof + 1, z, "snow[layers=" + (roof == height ? 4 : 2) + "]");
                }
            }
        }
    }

    /** A low mound of spruce leaves with snow on it. */
    private static void shrub(Voxels v, int cx, int cz) {
        int base = top(cx, cz) + 1;
        v.cylinder(cx, base, base, cz, 1, LEAVES);
        v.set(cx, base + 1, cz, LEAVES);
        v.set(cx, base + 2, cz, "snow[layers=2]");
    }

    private static int hash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return h ^ h >>> 16;
    }

    /** A conifer: a bare trunk for two blocks, then the tiers. */
    private static void spruce(Voxels v, int x, int y0, int z, int height) {
        v.fill(x, y0, z, x, y0 + height - 1, z, Blocks.axis("spruce_log", 'y'));
        for (int t = 0; t < height - 2; t++) {
            v.cylinder(x, y0 + height - 1 - t, y0 + height - 1 - t, z, TIERS[Math.min(t, TIERS.length - 1)], LEAVES);
        }
    }

    private static String paving(int x, int z) {
        int d = x * x + z * z;
        if (d <= RINK * RINK + RINK) {
            return ICE;
        }
        if (d <= BOARDS * BOARDS + BOARDS) {
            return TRIM;
        }
        if (Math.max(Math.abs(x), Math.abs(z)) > HALF) {
            return "stone";
        }
        if (d <= (BOARDS + 1) * (BOARDS + 1) + BOARDS + 1) {
            return CURB;
        }
        if (d <= WALKWAY * WALKWAY + WALKWAY) {
            return Texture.mix(x, 0, z, 6, TRIM, TRIM, "andesite", "stone");
        }
        if (d <= (WALKWAY + 1) * (WALKWAY + 1) + WALKWAY + 1) {
            return "polished_deepslate";
        }
        return Texture.mix(x, 0, z, 5, STONE, STONE, "andesite", "stone");
    }

    private static void floor(Voxels v) {
        for (int x = -WALL; x <= WALL; x++) {
            for (int z = -WALL; z <= WALL; z++) {
                v.fill(x, GROUND - 4, z, x, FLOOR - 1, z, "stone");
                v.set(x, FLOOR, z, paving(x, z));
            }
        }
    }

    // ---- rink ----

    /** Distance in blocks of arc along the board ring from the middle of the nearest gate (a gate lies at 0 degrees). */
    static double gateArc(int x, int z) {
        double step = 360.0 / GATES;
        double into = (Math.toDegrees(Math.atan2(z, x)) % step + step) % step;
        return Math.toRadians(Math.min(into, step - into)) * BOARDS;
    }

    /**
     * The boards of the first quarter, {@code x > 0} and {@code z >= 0}: the turns copy that quarter round, so the gates
     * repeat exactly whatever {@link #GATE_ARC} is, and a gate on an axis is made of the two quarters beside it.
     */
    private void boards() {
        for (int x = 1; x <= BOARDS; x++) {
            for (int z = 0; z <= BOARDS; z++) {
                int d = x * x + z * z;
                if (d <= RINK * RINK + RINK || d > BOARDS * BOARDS + BOARDS) {
                    continue;
                }
                double arc = gateArc(x, z);
                if (arc <= GATE_ARC) {
                    set(x, FLOOR, z, "smooth_stone");
                } else if (arc <= GATE_ARC + 1.0) {
                    set(x, GROUND, z, POST);
                } else {
                    set(x, GROUND, z, mix(3, x, GROUND, z, TIMBER, TIMBER, "stripped_spruce_wood"));
                    set(x, GROUND + 1, z, RAIL);
                }
            }
        }
    }

    /** A frozen fountain: a calcite basin with ice in it, a pedestal and spire, and arcs of ice thrown out of the top. */
    private static void fountain(Voxels v) {
        v.cylinder(0, GROUND, GROUND + 1, 0, 3, FROST);
        v.cylinder(0, GROUND + 1, GROUND + 1, 0, 2, DEEP_ICE);
        v.cylinder(0, GROUND + 2, GROUND + 3, 0, 1, DEEP_ICE);
        for (int[] lamp : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            v.set(lamp[0], GROUND + 3, lamp[1], "sea_lantern");
        }
        v.fill(0, GROUND + 4, 0, 0, GROUND + 8, 0, DEEP_ICE);
        v.set(0, GROUND + 9, 0, "sea_lantern");
        double[][] arc = {{1.0, GROUND + 9}, {1.8, GROUND + 8}, {2.4, GROUND + 7}, {2.8, GROUND + 5}, {3.0, GROUND + 3}};
        for (int k = 0; k < 8; k++) {
            double angle = Math.PI / 4 * k;
            int[] from = null;
            for (double[] point : arc) {
                int[] at = {(int) Math.round(Math.cos(angle) * point[0]), (int) point[1],
                        (int) Math.round(Math.sin(angle) * point[0])};
                if (from != null) {
                    v.line(from[0], from[1], from[2], at[0], at[1], at[2], ICE);
                }
                from = at;
            }
        }
    }

    /** One of four pillars: a calcite shaft with two warm shroomlight bands, four arms that end in a glow and a lantern. */
    private void pillar() {
        for (int[] arm : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int x = PILLAR + arm[0];
            int z = PILLAR + arm[1];
            fill(x, GROUND, z, x, GROUND + 2, z, TRIM);
            set(x, GROUND + 3, z, POST);
            set(x, GROUND + 4, z, LANTERN);
        }
        fill(PILLAR, GROUND, PILLAR, PILLAR, GROUND + 6, PILLAR, FROST);
        set(PILLAR, GROUND + 2, PILLAR, POST);
        set(PILLAR, GROUND + 5, PILLAR, POST);
        set(PILLAR, GROUND + 7, PILLAR, LANTERN);
    }

    // ---- hall ----

    private String wallBlock(int x, int y, int z) {
        if (y == SPRING) {
            return TRIM;
        }
        if (y == SPRING - 1) {
            return TIMBER;
        }
        if (y <= GROUND + 1) {
            return mix(3, x, y, z, "stone", "stone", "andesite");
        }
        return mix(5, x, y, z, STONE, STONE, "andesite", "cracked_stone_bricks");
    }

    /** The wall on the north side, drawn once per quarter turn: piers, windows between them, a portal in the middle. */
    private void wall() {
        for (int x = -WALL; x <= WALL; x++) {
            for (int z = -WALL; z <= -HALF - 1; z++) {
                for (int y = FLOOR; y <= SPRING; y++) {
                    set(x, y, z, wallBlock(x, y, z));
                }
            }
        }
        for (int pier : new int[]{-20, -12, -4, 4, 12, 20}) {
            for (int z = -WALL; z <= -HALF - 1; z++) {
                fill(pier, GROUND + 2, z, pier, SPRING - 2, z, TRIM);
                set(pier, SPRING - 1, z, TRIM);
            }
            fill(pier, FLOOR, -WALL - 1, pier, SPRING - 1, -WALL - 1, TRIM);
        }
        // two windows, and a niche with a lantern in each of the bays that the market hides from inside
        for (int middle : new int[]{-16, -8, 8, 16}) {
            for (int x = middle - 2; x <= middle + 2; x++) {
                int top = Math.abs(x - middle) <= 1 ? GROUND + 6 : GROUND + 5;
                for (int y = GROUND + 2; y <= top; y++) {
                    set(x, y, -WALL, Voxels.AIR);
                    if (Math.abs(middle) == 8) {
                        set(x, y, -HALF - 1, PANE);
                    }
                }
            }
            if (Math.abs(middle) == 16) {
                set(middle, GROUND + 2, -WALL, LANTERN);
            }
        }
        portal();
        for (int x = -20; x <= 20; x += 4) {
            set(x, SPRING + 1, -HALF - 1, LANTERN);
        }
    }

    /** A pointed arch five wide in a spruce frame, closed by a pane in the inner face, with the snow and the path beyond. */
    private void portal() {
        for (int x = -3; x <= 3; x++) {
            for (int y = GROUND; y <= GROUND + 7; y++) {
                boolean open = Math.abs(x) <= 2 && y <= GROUND + 3 || Math.abs(x) <= 1 && y == GROUND + 4
                        || x == 0 && y == GROUND + 5;
                for (int z = -WALL; z <= -HALF - 1; z++) {
                    set(x, y, z, open ? Voxels.AIR : Math.abs(x) == 3 ? LOG : mix(2, x, y, z, TIMBER, TIMBER, "stripped_spruce_wood"));
                }
                if (open) {
                    set(x, y, -HALF - 1, PANE);
                }
            }
        }
        set(-2, GROUND + 5, -HALF - 1, HANGING);
        set(2, GROUND + 5, -HALF - 1, HANGING);
    }

    // ---- market ----

    private void market() {
        hut(-HALF, -HALF, -HALF + 5, -HALF + 5);
        kiosk(-16, -HALF, -12, -HALF + 2, true, turn.quarters() % 2);
        kiosk(-HALF, -16, -HALF + 2, -12, false, (turn.quarters() + 1) % 2);
        crates(-11, -HALF, -8, -HALF + 2);
        crates(-HALF, -11, -HALF + 2, -8);
        planter(-7, -HALF, -5, -HALF + 2);
        planter(-HALF, -7, -HALF + 2, -5);
    }

    /** Two rows of crates, barrels and hay that close the gap between a kiosk and a planter, so no pocket is left. */
    private void crates(int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                set(x, GROUND, z, mix(3, x, GROUND, z, TIMBER, TIMBER, "stripped_spruce_wood"));
                set(x, GROUND + 1, z, mix(2, x, GROUND + 1, z, "barrel[facing=up]", "hay_block", TIMBER));
            }
        }
        set((x0 + x1) / 2, GROUND + 2, (z0 + z1) / 2, LANTERN);
    }

    /** A chalet in a corner: plaster over timber, a window and a post on each inner face, a snowy gable roof, a chimney. */
    private void hut(int x0, int z0, int x1, int z1) {
        fill(x0, GROUND, z0, x1, GROUND + 1, z1, TIMBER);
        fill(x0, GROUND + 2, z0, x1, GROUND + 4, z1, FROST);
        for (int x : new int[]{x0, x1}) {
            for (int z : new int[]{z0, z1}) {
                fill(x, GROUND, z, x, GROUND + 4, z, LOG);
            }
        }
        fill(x0 + 3, GROUND + 2, z1, x0 + 3, GROUND + 4, z1, LOG);
        fill(x1, GROUND + 2, z0 + 3, x1, GROUND + 4, z0 + 3, LOG);
        for (int i = 1; i <= 2; i++) {
            fill(x0 + i, GROUND + 2, z1, x0 + i, GROUND + 3, z1, PANE);
            fill(x1, GROUND + 2, z0 + i, x1, GROUND + 3, z0 + i, PANE);
        }
        int[] rise = {0, 1, 2, 2, 1, 0};
        for (int row = 0; row < 6; row++) {
            int top = GROUND + 5 + rise[row];
            for (int x = x0; x <= x1; x++) {
                fill(x, GROUND + 5, z0 + row, x, top - 1, z0 + row, TIMBER);
                String roof = row == 2 || row == 3 ? TIMBER : stairs(TIMBER_STAIRS, row < 3 ? Facing.SOUTH : Facing.NORTH, false);
                set(x, top, z0 + row, roof);
                if (row == 2 || row == 3) {
                    set(x, top + 1, z0 + row, "snow");
                }
            }
        }
        fill(x1 - 1, GROUND + 5, z0 + 2, x1 - 1, GROUND + 10, z0 + 2, STONE);
        set(x1 - 1, GROUND + 11, z0 + 2, "stone_brick_slab");
    }

    /** A market stall: counter, goods, posts, a plank roof with snow and a red and white awning two blocks deep over the front; {@code alongX} runs it along the wall. */
    private void kiosk(int x0, int z0, int x1, int z1, boolean alongX, int variant) {
        fill(x0, GROUND, z0, x1, GROUND + 1, z1, TIMBER);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int along = alongX ? x - x0 : z - z0;
                int depth = alongX ? z - z0 : x - x0;
                boolean post = (along == 0 || along == 4) && depth != 1;
                if (post) {
                    fill(x, GROUND + 2, z, x, GROUND + 4, z, LOG);
                } else if (depth == 0) {
                    fill(x, GROUND + 2, z, x, GROUND + 4, z, TIMBER);
                } else if (depth == 2) {
                    set(x, GROUND + 2, z, goods(GOODS[variant].charAt(along - 1)));
                    if (along % 2 == 1) {
                        set(x, GROUND + 4, z, HANGING);
                    }
                }
                set(x, GROUND + 5, z, depth == 0 ? TIMBER : along % 2 == 0 ? AWNING : AWNING_WHITE);
                if (depth == 0) {
                    set(x, GROUND + 6, z, "snow");
                }
            }
        }
    }

    private static String goods(char kind) {
        return switch (kind) {
            case 'B' -> "barrel[facing=up]";
            case 'H' -> "hay_block";
            case 'C' -> "cauldron";
            case 'K' -> "crafting_table";
            default -> Voxels.AIR;
        };
    }

    /** A stone planter with a spruce whose lowest tier starts five blocks over the floor. */
    private void planter(int x0, int z0, int x1, int z1) {
        int cx = (x0 + x1) / 2;
        int cz = (z0 + z1) / 2;
        fill(x0, GROUND, z0, x1, GROUND + 1, z1, STONE);
        set(cx, GROUND + 1, cz, "podzol");
        for (int x : new int[]{x0, x1}) {
            for (int z : new int[]{z0, z1}) {
                set(x, GROUND + 2, z, LANTERN);
            }
        }
        fill(cx, GROUND + 2, cz, cx, GROUND + 9, cz, Blocks.axis("spruce_log", 'y'));
        int[] radius = {2, 2, 1, 1, 0};
        for (int tier = 0; tier < radius.length; tier++) {
            disc(cx, GROUND + 5 + tier, cz, radius[tier], LEAVES);
        }
        set(cx, GROUND + 10, cz, "sea_lantern");
    }

    // ---- skyline ----

    /**
     * A stone tower on the outside of a corner: the belts of the wall run on through it, slits light it, a cornice
     * closes it and a hip roof of spruce stairs with a lantern on its spire crowns it. Seven blocks square; its inner
     * corner is the corner of the hall.
     */
    private void tower() {
        int a = -WALL - 5;
        int b = -HALF - 1;
        int mid = (a + b) / 2;
        for (int x = a; x <= b; x++) {
            for (int z = a; z <= b; z++) {
                boolean post = (x == a || x == b) && (z == a || z == b);
                for (int y = FLOOR; y < TOWER; y++) {
                    set(x, y, z, post ? LOG : y == TOWER - 1 ? TIMBER : wallBlock(x, y, z));
                }
            }
        }
        for (int y = GROUND + 10; y <= GROUND + 12; y++) {
            for (int side : new int[]{-1, 1}) {
                set(mid + side, y, a, TRIM);
                set(a, y, mid + side, TRIM);
                set(mid + side, y, b, TRIM);
                set(b, y, mid + side, TRIM);
            }
            set(mid, y, a, PANE);
            set(a, y, mid, PANE);
            set(mid, y, b, PANE);
            set(b, y, mid, PANE);
        }
        fill(mid - 4, TOWER, mid - 4, mid + 4, TOWER, mid + 4, TRIM);
        for (int layer = 0; layer < 5; layer++) {
            int h = 4 - layer;
            int y = TOWER + 1 + layer;
            fill(mid - h, y, mid - h, mid + h, y, mid + h, TIMBER);
            if (h == 0) {
                break;
            }
            for (int i = -h + 1; i < h; i++) {
                set(mid + i, y, mid - h, stairs(TIMBER_STAIRS, Facing.SOUTH, false));
                set(mid + i, y, mid + h, stairs(TIMBER_STAIRS, Facing.NORTH, false));
                set(mid - h, y, mid + i, stairs(TIMBER_STAIRS, Facing.EAST, false));
                set(mid + h, y, mid + i, stairs(TIMBER_STAIRS, Facing.WEST, false));
            }
        }
        fill(mid, TOWER + 6, mid, mid, TOWER + 9, mid, RIB);
        set(mid, TOWER + 10, mid, LANTERN);
    }

    /**
     * A gabled porch in front of the portal of the north wall: four posts and two beams under a spruce stair roof whose
     * ridge runs away from the wall, a plank gable on the front and a lantern under the ridge. The path of the south
     * portal runs under it.
     */
    private void porch() {
        int front = -WALL - 4;
        int back = -WALL - 1;
        int eave = GROUND + 8;
        int span = 6;
        String beam = Blocks.axis("stripped_spruce_log", turn.axis('z'));
        for (int side : new int[]{-5, 5}) {
            for (int z : new int[]{front, back}) {
                fill(side, GROUND, z, side, GROUND + 6, z, LOG);
            }
            fill(side, GROUND + 7, front, side, GROUND + 7, back, beam);
        }
        for (int x = -span; x <= span; x++) {
            int top = eave + span - Math.abs(x);
            String roof = x == 0 ? TIMBER : stairs(TIMBER_STAIRS, x < 0 ? Facing.EAST : Facing.WEST, false);
            for (int z = front - 1; z <= back; z++) {
                set(x, top, z, roof);
            }
            if (Math.abs(x) < span) {
                fill(x, eave, front, x, top - 1, front, TIMBER);
            }
        }
        fill(0, eave + span + 1, front - 1, 0, eave + span + 1, back, "snow");
        set(0, eave + span - 1, back - 1, HANGING);
    }

    // ---- roof ----

    private static boolean under(int x, int y, int z) {
        if (Math.abs(x) > WALL || Math.abs(z) > WALL || y <= SPRING) {
            return false;
        }
        double up = (double) (y - SPRING) / RISE;
        return (x * x + z * z) / VAULT + up * up <= 1.0;
    }

    /** Eight spokes from the edge of the opening outwards and hoops at the radii in {@link #HOOPS}, one fence post wide. */
    private static boolean rib(int x, int z) {
        double rho = Math.hypot(x, z);
        if (rho < OCULUS) {
            return false;
        }
        double step = Math.PI / 4;
        double phi = Math.atan2(z, x);
        double off = Math.abs(phi - Math.round(phi / step) * step);
        if (rho * Math.sin(off) < 0.5) {
            return true;
        }
        for (double hoop : HOOPS) {
            if (Math.abs(rho - hoop) < 0.5) {
                return true;
            }
        }
        return false;
    }

    /**
     * A sail vault: the part of a flattened sphere over the square hall that its four walls cut off, with a round
     * opening over the rink. Every wall ends in a half-moon of glass in a stone arch. The rest of the vault is glass,
     * held by thin spruce fence ribs, with a lantern under every crossing of the two hoops and the eight spokes.
     */
    private static void vault(Voxels v) {
        for (int x = -WALL; x <= WALL; x++) {
            for (int z = -WALL; z <= WALL; z++) {
                if (Math.hypot(x, z) < OCULUS) {
                    continue;
                }
                for (int y = SPRING + 1; y <= SPRING + RISE; y++) {
                    if (!under(x, y, z)) {
                        continue;
                    }
                    boolean shell = !under(x + 1, y, z) || !under(x - 1, y, z) || !under(x, y, z + 1)
                            || !under(x, y, z - 1) || !under(x, y + 1, z);
                    if (!shell) {
                        continue;
                    }
                    boolean lunette = Math.abs(x) == WALL || Math.abs(z) == WALL;
                    if (lunette) {
                        boolean frame = Math.abs(z) == WALL && (!under(x + 1, y, z) || !under(x - 1, y, z))
                                || Math.abs(x) == WALL && (!under(x, y, z + 1) || !under(x, y, z - 1)) || !under(x, y + 1, z);
                        v.set(x, y, z, frame ? TRIM : GLASS);
                    } else {
                        v.set(x, y, z, rib(x, z) ? RIB : GLASS);
                    }
                }
            }
        }
        for (double hoop : HOOPS) {
            for (int k = 0; k < 8; k++) {
                double px = Math.cos(Math.PI / 4 * k) * hoop;
                double pz = Math.sin(Math.PI / 4 * k) * hoop;
                int[] at = null;
                double nearest = Double.MAX_VALUE;
                for (int x = (int) Math.round(px) - 1; x <= (int) Math.round(px) + 1; x++) {
                    for (int z = (int) Math.round(pz) - 1; z <= (int) Math.round(pz) + 1; z++) {
                        if (rib(x, z) && Math.hypot(x - px, z - pz) < nearest) {
                            nearest = Math.hypot(x - px, z - pz);
                            at = new int[]{x, z};
                        }
                    }
                }
                int y = SPRING + RISE;
                while (y > SPRING && !under(at[0], y, at[1])) {
                    y--;
                }
                if (y > SPRING + 1 && v.isAir(at[0], y - 1, at[1])) {
                    v.set(at[0], y - 1, at[1], HANGING);
                }
            }
        }
    }

    /** Hidden light blocks over the floor, so that the hall is bright whatever the sky does. */
    private static void lights(Voxels v) {
        for (int x = -18; x <= 18; x += 6) {
            for (int z = -18; z <= 18; z += 6) {
                if (v.isAir(x, GROUND + 6, z)) {
                    v.set(x, GROUND + 6, z, LIGHT);
                }
            }
        }
    }
}
