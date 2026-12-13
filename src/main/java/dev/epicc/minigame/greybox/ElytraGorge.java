package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Elytra Race demo map: a volcanic gorge at sunrise cut along the ring line, with the launch perch. A basalt
 * balcony juts from a caldera wall of basalt columns over a wide valley (open dive, rings 1-3). Two towers mark
 * where the valley pinches into a sheer gorge whose walls swing in from alternate sides, with a lava fall down
 * the far wall of each bend (slalom, 4-6). A glowing portal swallows the line into a lava-lit tunnel under a
 * mountain ridge, with a hall of pillars (8-10), which opens into a basin of smoking vents round the updraft
 * ring (11). Close walls and three low rock arches make the technical run (12-15), and the finish hangs over a
 * crater lake under a smoking cone. The strata go from dark basalt by the lava river to sunlit terracotta and a
 * red sandstone cap rock at the rims, with moss and shrubs on the ledges.
 *
 * <p>Along the gorge the walls are never one cross-section: buttresses with grown-over shoulders, lit lighter than
 * the shaded bays between them, stand out of a main cliff that climbs in uneven tiers. Rock shelves with hanging
 * gardens jut out below the racers' eyes, leaves spill over the ledges, the crest overhangs here and there and the
 * rims rise into massifs and drop into saddles. Rock stacks beside the line and the basalt pipes round the portal
 * serve as landmarks to steer by. The falls, the weirs of the river and the flows down the cone are real lava,
 * run to rest by {@code LavaFlow}.
 *
 * <p>The ground is a height field plus slabs of rock over it (tunnel roof, arches, shelves, overhangs), and only the
 * visible skin is written, so the gorge stays hollow and small. {@code ElytraGorgeTest} flies through it.
 */
public final class ElytraGorge {

    private static final int NONE = Integer.MIN_VALUE;
    private static final byte ROCK = 0;
    private static final byte RIVER = 1;
    private static final byte BANK = 2;
    private static final byte WEIR = 3;
    private static final byte LAKE = 4;
    private static final byte SHORE = 5;
    /** Ledges and rims: flat tops that carry moss. */
    private static final byte MOSSY = 6;
    private static final byte CONE = 7;
    private static final byte STREAK = 8;
    private static final byte MOUTH = 9;
    /** Basin floor, cracked into glowing rings round the updraft. */
    private static final byte VENTS = 10;
    private static final byte PILLAR = 11;
    /** The caldera wall behind the perch: basalt columns with blackstone gullies between them. */
    private static final byte CALDERA = 12;

    /*
     * The gorge station by station. Course positions are in ring spacings: 0 is the first ring, 15 the finish.
     * Per station: distance from the line to the foot of each wall (left, right), floor depth below the line,
     * drop of the ledge in front of the walls below the line and its width, height of the wall's first column
     * above the line, rim height above the line and wall steepness (blocks up per block back). Values blend
     * smoothly between stations.
     */
    private static final int U = 0;
    private static final int LEFT = 1;
    private static final int RIGHT = 2;
    private static final int DEPTH = 3;
    private static final int BENCH = 4;
    private static final int LEDGE = 5;
    private static final int FACE = 6;
    private static final int RISE = 7;
    private static final int STEEP = 8;
    private static final double[][] STATIONS = {
            // u    left right depth bench ledge face rise steep
            // open dive: a slot in the floor of a wide valley whose slopes climb to the caldera's height
            {-1.2,  10,  10,  32,   0,  0.0, -12,   6, 1.1},
            {0.0,   10,  10,  30,   0,  0.0, -12,  16, 1.1},
            {2.2,   10,  10,  28,   0,  0.0, -12,  28, 1.1},
            {2.7,    9,   9,  22,   7,  2.0,   2,  24, 8.0},
            // slalom: the walls swing in from alternate sides between the rings
            {3.5,   20,   9,  22,   7,  2.0,   2,  22, 8.0},
            {4.5,    9,  20,  22,   7,  2.0,   2,  22, 8.0},
            {5.5,   20,   9,  22,   7,  2.0,   2,  22, 8.0},
            {6.2,   12,  12,  22,   7,  2.0,   2,  24, 8.0},
            // tunnel under a mountain, widening into the pillar hall round ring 9
            {6.6,    7,   7,  17,   6,  1.5,   2,  30, 8.0},
            {7.45,   7,   7,  17,   6,  1.5,   2,  32, 8.0},
            {7.7,   12,  12,  17,   6,  1.5,   2,  34, 8.0},
            {8.3,   12,  12,  17,   6,  1.5,   2,  34, 8.0},
            {8.55,   7,   7,  17,   6,  1.5,   2,  32, 8.0},
            {9.4,    7,   7,  17,   6,  1.5,   2,  30, 8.0},
            // the basin round the updraft ring is a disc; the gorge only feeds it
            {9.7,    8,   8,  21,   8,  3.0,   2,  18, 4.0},
            {10.3,   8,   8,  21,   8,  3.0,   2,  18, 4.0},
            // technical run: close walls, the outer wall of the bend closest
            {10.7,   9,   9,  19,   6,  2.0,   2,  20, 8.0},
            {12.0,  12,   9,  19,   6,  2.0,   2,  20, 8.0},
            {13.2,  12,   9,  19,   6,  2.0,   2,  20, 8.0},
            {14.3,   9,   9,  19,   6,  2.0,   2,  16, 6.0},
            {15.0,   8,   8,  22,   6,  4.0,   2,   9, 3.0},
    };

    private static final double GATE = 2.7;
    private static final double PORTAL = 6.6;
    private static final double EXIT = 9.4;
    /** Ring index of the updraft: the basin is centred on it. */
    private static final int UPDRAFT = 10;
    private static final double[] ARCHES = {11.5, 12.5, 13.5};
    /** How far each arch slants along the gorge per block across it. */
    private static final double[] SLANTS = {0.4, -0.5, 0.3};
    private static final double ARCH_HALF_DEPTH = 3.5;
    /** Arch underside above the line where it springs from the walls and at its crown. */
    private static final double ARCH_SPRING = 1.0;
    private static final double ARCH_CROWN = 8.0;
    /** Shelves stop this far to the side of the line. */
    private static final double SHELF_CLEAR = 6.0;
    /**
     * Rock shelves in the slalom and the technical run: course position, side, top above the line, reach out of
     * the wall, half length along it and thickness at the wall.
     */
    private static final double[][] SHELVES = {
            {3.0, 1, -4, 7, 9, 6}, {4.0, -1, -4, 8, 8, 6}, {4.15, 1, 7, 4, 6, 4}, {5.0, 1, -4, 8, 9, 6},
            {5.85, -1, -4, 7, 8, 5}, {11.0, -1, -4, 6, 8, 5}, {12.0, 1, -4, 6, 8, 5}, {13.0, -1, -3, 6, 8, 5},
            {14.1, 1, -4, 6, 7, 5},
    };
    /** Hall pillars: course position and side. */
    private static final double[][] PILLARS = {{7.72, -1}, {7.88, 1}, {8.12, -1}, {8.28, 1}};
    /** Lava falls: course position and side, each on the far wall of a slalom bend. */
    private static final double[][] FALLS = {{3.5, -1}, {4.5, 1}, {5.5, -1}};
    /**
     * Free rock stacks to steer by, well off the line: course position, offset from the line, top above the
     * line and radius of the main spire. A pair on the valley's slopes, one guarding the portal, two in the basin
     * and two over the crater lake.
     */
    private static final double[][] NEEDLES = {
            {1.0, -16, 38, 3.5}, {1.2, 17, 32, 3.0}, {6.1, -14, 22, 2.5}, {9.8, -19, 18, 3.0},
            {10.2, 19, 15, 2.8}, {15.32, -16, 22, 3.0}, {15.4, 17, 17, 2.6},
    };

    private static final double RIM_WIDTH = 3.0;
    /** The mountain over the tunnel: ridge height over the rims at its middle, and its half width. */
    private static final double MOUNTAIN = 18.0;
    private static final double MOUNTAIN_HALF_WIDTH = 22.0;
    /** Height of one step of the valley's terraced slopes. */
    private static final double TERRACE = 4.0;
    /** Thickness of the cap rock under the moss of a rim: the first light of the sunrise. */
    private static final int CAP = 2;
    /** The lava river's floor drops in steps this high, so weirs cross it only now and then. */
    private static final int FLOOR_STEP = 3;
    /** Tunnel roof above the line at its middle, and how much lower it meets the walls. */
    private static final double CEILING = 8.0;
    private static final double VAULT = 2.0;
    private static final double HALL_CEILING = 2.0;
    private static final double BASIN_RADIUS = 24.0;
    /** The basin floor inside this radius is cracked into glowing rings. */
    private static final double BASIN_FLOOR = 14.0;
    /** The river drains into a round pool this far short of the finish, well clear of the lake. */
    private static final double SINK_BEFORE = 32.0;
    private static final double SINK_RADIUS = 6.0;
    private static final double CRATER_RADIUS = 28.0;
    private static final double LAKE_RADIUS = 18.0;
    private static final double CONE_BEHIND = 48.0;
    private static final double CONE_RADIUS = 30.0;
    /** Flat ground round the cone's foot, wider than lava runs, so no flow pours off the map's edge. */
    private static final double CONE_APRON = 4.0;
    private static final double CONE_MOUTH = 7.0;
    private static final int CONE_HEIGHT = 58;
    /** The mouth's floor lies this far under its rim, which hides the posts of the smoke fires in the lava pool. */
    private static final int MOUTH_DEPTH = 8;
    /** Bearings of the three lava flows down the side of the cone the racers see. */
    private static final double[] STREAKS = {-0.65, 0.05, 0.8};
    /*
     * A flow's channel: half its width, how deep it is cut and the half width of the banks round it. Cut deeper than
     * the flank drops per block, or the lava slips out and fans over the whole side.
     */
    private static final double CHANNEL = 1.1;
    private static final int CHANNEL_DEPTH = 3;
    private static final double LEVEE = 3.0;

    /** Rows of rock behind the caldera wall's face; nothing is built past them. */
    private static final int CALDERA_DEPTH = 10;
    /** Half the width of the basalt pipes round the portal. */
    private static final int COLLAR = 16;
    /** Trailing leaves stay this far from the ring line. */
    private static final double TRAIL_CLEAR = 8.0;

    private static final int PERCH_HALF_WIDTH = 10;
    private static final int PERCH_BACK = -12;
    private static final int PERCH_FRONT = 3;
    private static final int PERCH_LAYERS = 6;
    private static final String SMOKE = "campfire[lit=true,signal_fire=true]";
    private static final String GLOW = "shroomlight";
    private static final String SHRUB = "azalea_leaves[persistent=true]";
    // each family mixes blocks of one tone; the strata families get lighter from the lava up to the rims
    private static final String[] SOOT = {"blackstone", "blackstone", "blackstone",
            "cracked_polished_blackstone_bricks"};
    private static final String[] BASALT = {"basalt", "basalt", "smooth_basalt", "cobbled_deepslate"};
    private static final String[] UMBER = {"brown_terracotta", "brown_terracotta", "stripped_dark_oak_wood"};
    private static final String[] CRIMSON = {"red_terracotta", "stripped_mangrove_wood"};
    private static final String[] RED = {"red_terracotta", "red_terracotta", "stripped_mangrove_wood"};
    private static final String[] ORANGE = {"orange_terracotta", "orange_terracotta", "orange_terracotta",
            "stripped_acacia_wood"};
    private static final String[] SUNLIT = {"orange_terracotta", "stripped_acacia_wood"};
    private static final String[] CAP_ROCK = {"red_sandstone", "red_sandstone", "smooth_red_sandstone"};
    private static final String[] MOSS = {"moss_block", "moss_block", "moss_block", "moss_block", "lime_terracotta"};
    /** Tones of the basalt pipes of the caldera and the portal, one per pipe. */
    private static final String[] PIPES = {"basalt", "polished_basalt", "smooth_basalt", "deepslate"};
    /** The wood in the strata and the stone of its tone that takes its place within reach of the lava. */
    private static final Map<String, String> FIREPROOF = Map.of(
            "minecraft:stripped_dark_oak_wood", "brown_terracotta",
            "minecraft:stripped_mangrove_wood", "red_terracotta",
            "minecraft:stripped_acacia_wood", "orange_terracotta");

    private final Voxels v;
    /** Spawn first, then the rings: the flight line. */
    private final double[][] line;
    private final double[] spawn;
    private final double[] finish;
    private final double[] updraft;
    private final double spacing;
    /** Station values per block row along Z. */
    private final double[][] rows;
    /** Walking level of the canyon floor per block row; it only ever steps down. */
    private final int[] floors;
    private final int[] tops;
    private final byte[] kinds;
    /** Rock slab over a column (tunnel roof, arches): lowest and highest block, or NONE. */
    private final int[] roofLo;
    private final int[] roofHi;
    /** Block row of the caldera wall's face, behind the perch. */
    private final int cliffZ;

    private ElytraGorge(MinigameArenaSpec arena, double[][] rings) {
        v = new Voxels(arena.minX(), arena.minY(), arena.minZ(), arena.maxX(), arena.maxY(), arena.maxZ());
        spawn = new double[]{arena.spawnX(), arena.spawnY(), arena.spawnZ()};
        finish = rings[rings.length - 1];
        updraft = rings[UPDRAFT];
        line = new double[rings.length + 1][];
        line[0] = spawn;
        System.arraycopy(rings, 0, line, 1, rings.length);
        spacing = (finish[2] - rings[0][2]) / (rings.length - 1);
        cliffZ = (int) Math.floor(spawn[2]) + PERCH_BACK - 1;

        int length = v.maxZ() - v.minZ() + 1;
        rows = new double[length][];
        floors = new int[length];
        int level = Integer.MAX_VALUE;
        int stepped = -2;
        for (int i = 0; i < length; i++) {
            double z = v.minZ() + i + 0.5;
            rows[i] = station(span(z));
            // level from just before the sink pool on, so the pool and the lake each have one surface
            double at = Math.min(z, finish[2] - SINK_BEFORE - SINK_RADIUS - 1);
            int target = Math.floorDiv((int) Math.round(along(at, 1) - station(span(at))[DEPTH]), FLOOR_STEP)
                    * FLOOR_STEP;
            // a step's sill wants the full river above it, so two steps are never on neighbouring rows
            if (target < level && i - stepped >= 2) {
                level = target;
                stepped = i;
            }
            floors[i] = level;
        }
        tops = new int[(v.maxX() - v.minX() + 1) * length];
        kinds = new byte[tops.length];
        roofLo = new int[tops.length];
        roofHi = new int[tops.length];
        Arrays.fill(tops, NONE);
        Arrays.fill(roofLo, NONE);
        Arrays.fill(roofHi, NONE);
    }

    /**
     * @param arena the course arena: the flight starts at its spawn, its box bounds the scenery
     * @param rings ring centres as {@code {x, y, z}} in flying order, each further along +Z; the last one is
     *              the finish
     */
    public static Voxels build(MinigameArenaSpec arena, double[][] rings) {
        ElytraGorge gorge = new ElytraGorge(arena, rings);
        gorge.shape();
        gorge.despike();
        gorge.roofs();
        gorge.skin();
        for (double[] needle : NEEDLES) {
            gorge.needle(needle);
        }
        gorge.portal();
        gorge.perch();
        gorge.caldera();
        gorge.gate();
        gorge.tunnelLights();
        gorge.vents();
        gorge.crater();
        gorge.lava();
        gorge.vegetation();
        return gorge.v;
    }

    private void shape() {
        for (int z = cliffZ - CALDERA_DEPTH; z <= v.maxZ(); z++) {
            for (int x = v.minX(); x <= v.maxX(); x++) {
                ground(x, z);
                cliff(x, z);
                cone(x, z);
            }
        }
    }

    /**
     * Brings every one-block sliver of rock down to its neighbours: where the tiers' steps shift from row to row
     * they would leave the rims toothed like a comb. A sliver that an overhang hangs from stays.
     */
    private void despike() {
        int[] before = tops.clone();
        int width = v.maxX() - v.minX() + 1;
        for (int z = v.minZ() + 1; z < v.maxZ(); z++) {
            for (int x = v.minX() + 1; x < v.maxX(); x++) {
                int i = index(x, z);
                if (before[i] == NONE || kinds[i] != ROCK && kinds[i] != MOSSY || roofLo[i - 1] != NONE
                        || roofLo[i + 1] != NONE || roofLo[i - width] != NONE || roofLo[i + width] != NONE) {
                    continue;
                }
                for (int step : new int[]{1, width}) {
                    int beside = Math.max(before[i - step], before[i + step]);
                    if (beside != NONE && before[i] - beside >= 3) {
                        tops[i] = Math.min(tops[i], beside);
                    }
                }
            }
        }
    }

    /**
     * Floor, ledges and walls. Each open shape (the gorge strip, the basin and the crater) says how far past
     * the foot of its wall a column is; the union of the shapes is open. Along the gorge, buttresses stand out
     * of the main cliff to the strip's edge, each topped by a grown-over shoulder at its own height, and the
     * cliff's crest juts out over them here and there.
     */
    private void ground(int x, int z) {
        double px = x + 0.5;
        double pz = z + 0.5;
        double[] p = row(z);
        double ly = along(pz, 1);
        double basin = Math.hypot(px - updraft[0], pz - updraft[2]);
        double crater = Math.hypot(px - finish[0], pz - finish[2]);
        // the basin and the crater bulge out in rounded bays
        double open = Math.min(basin - BASIN_RADIUS - 6 * Texture.noise(x, 0, z, 10),
                crater - CRATER_RADIUS - 5 * Texture.noise(x, 1, z, 9));
        double cliff = open;
        double spur = open;
        double ledge = open;
        int s = px < along(pz, 0) ? -1 : 1;
        boolean gorge = false;
        if (pz <= finish[2]) {
            double foot = Math.abs(px - along(pz, 0)) - p[s < 0 ? LEFT : RIGHT];
            double relief = relief(p, s, z);
            gorge = foot - relief < open;
            cliff = Math.min(open, foot - relief);
            // the buttresses' faces ripple back from the line, so none of them is one flat plane
            double ripple = relief > 0 ? 2.5 * Texture.noise(s * 1000, 18, z, 3) : 0;
            spur = Math.min(open, foot - relief * bay(pz, s) - ripple);
            ledge = Math.min(open, foot);
        }

        // the rock's patterns mirror about the spawn, so every launch spot looks down the same valley
        double across = Math.abs(px - spawn[0]);
        double crest = ridge(across, pz);
        double rise = p[RISE] + crest + mountain(px, pz);
        double rim = rimOut(p, rise, z, s);
        if (cliff >= 0) {
            // the outer edge ignores the crests, so a massif never leaves a stray island beyond the rim
            if (cliff > rimOut(p, p[RISE] + mountain(px, pz), z, s) + RIM_WIDTH) {
                return;
            }
            double wall = wall(p, cliff, (int) across, z, s);
            // a crest falls away behind the rim, so the rims read as peaks and saddles rather than mesas
            double cap = rise - Math.min(Math.max(0.0, crest), 1.5 * Math.max(0.0, cliff - rim - 2));
            boolean green = wall >= cap || (p[STEEP] < 2
                    ? Math.sin(across / 8.0) + Math.sin(pz / 11.0 + across / 23.0) > 0.4
                    : Texture.noise(x, 8, z, 5) > 0.5);
            put(x, z, (int) Math.floor(ly + Math.min(wall, cap)), green ? MOSSY : ROCK);
        } else if (spur >= 0) {
            double shoulder = p[FACE] + (p[RISE] - p[FACE]) * (0.15 + 0.7 * Texture.noise(s * 1000, 2, z, 16));
            double wall = p[FACE] + p[STEEP] * spur;
            put(x, z, (int) Math.floor(ly + Math.min(shoulder, wall)), wall >= shoulder ? MOSSY : ROCK);
        } else if (ledge >= -p[LEDGE]) {
            // the ledge runs on into the bays between the buttresses and sags here and there
            put(x, z, (int) Math.floor(ly - p[BENCH] - 3 * Texture.noise(x, 9, z, 7)), MOSSY);
        } else {
            bed(x, z, px, pz, crater, basin);
        }
        int lip = gorge && p[STEEP] >= 6 ? lip(z, s) : 0;
        if (lip > 0 && cliff >= rim - 1 - lip && cliff < rim) {
            int hi = (int) Math.floor(ly + rise);
            roof(x, z, hi - 3 - (int) (3 * Texture.noise(x, 2, z, 4)), hi);
        }
    }

    /**
     * Height above the line of the cliff {@code out} blocks behind its foot. The valley's gentle slopes break
     * into terraces with wandering edges; the steep walls climb in tiers of uneven height and width whose ledges
     * wander up and down along the gorge, so no ledge runs like a ruled line.
     */
    private double wall(double[] p, double out, int across, int z, int side) {
        if (p[STEEP] < 2) {
            // the slope swells and dips, so the terrace edges wander like contour lines
            double slope = p[FACE] + p[STEEP] * out + 8 * (Texture.noise(across, 1, z, 13) - 0.5);
            double shift = TERRACE * Texture.noise(across, 0, z, 9);
            return Math.floor((slope + shift) / TERRACE) * TERRACE - shift;
        }
        double[] tier = tier(p, z, side);
        return p[FACE] + tier[0] * (Math.floor(out / tier[1] + tier[2]) + 1 - tier[2]);
    }

    /** How far behind its foot the cliff reaches {@code rise} above the line: where the rim starts. */
    private double rimOut(double[] p, double rise, int z, int side) {
        if (p[STEEP] < 2) {
            return (rise - p[FACE]) / p[STEEP];
        }
        double[] tier = tier(p, z, side);
        return Math.max(0.0, (Math.ceil((rise - p[FACE]) / tier[0] - 1 + tier[2]) - tier[2]) * tier[1]);
    }

    /** The tiers of a steep wall here: height of a step, its width and where the first step starts. */
    private static double[] tier(double[] p, int z, int side) {
        double height = 6 + 5 * Texture.noise(side * 1000, 6, z, 14);
        return new double[]{height, height / (0.45 * p[STEEP]), Texture.noise(side * 1000, 7, z, 11)};
    }

    /** The bottom of the slot: lava river, its banks, the sink pool, the basin's vent floor and the lake. */
    private void bed(int x, int z, double px, double pz, double crater, double basin) {
        int base = floor(z);
        if (crater <= LAKE_RADIUS) {
            put(x, z, base - 2, LAKE);
            return;
        }
        if (crater <= LAKE_RADIUS + 2) {
            put(x, z, base, SHORE);
            return;
        }
        double sink = finish[2] - SINK_BEFORE;
        // distance outside the lava: the river itself or the pool at its end
        double lava = Math.hypot(px - riverX(sink), pz - sink) - SINK_RADIUS;
        if (pz <= sink) {
            lava = Math.min(lava, Math.abs(px - riverX(pz)) - riverHalfWidth(z));
        }
        if (lava <= 1.5 && floor(z - 1) > base) {
            // where the floor steps down, the river spills over a sill; the banks beside it stay up
            put(x, z, floor(z - 1) - (lava <= 0 ? 2 : 1), lava <= 0 ? WEIR : BANK);
        } else if (lava <= 0) {
            put(x, z, base - 2, RIVER);
        } else if (lava <= 1.5) {
            put(x, z, base, BANK);
        } else {
            put(x, z, base, basin < BASIN_FLOOR ? VENTS : ROCK);
        }
    }

    /**
     * The caldera wall the perch juts out of, mirrored about the spawn: 4-wide basalt columns stand 2 proud of
     * the 4-wide gullies between them, each to its own height like organ pipes.
     */
    private void cliff(int x, int z) {
        double dx = Math.abs(x + 0.5 - spawn[0]);
        int column = calderaColumn(x);
        boolean gully = column % 2 == 1;
        // a pipe's outer cells stand a block back, so it reads as a rounded prism
        int place = ((int) dx + 2) % 4;
        int depth = cliffZ - z - (gully ? 2 : place == 0 || place == 3 ? 1 : 0);
        if (depth < 0 || dx > 52) {
            return;
        }
        double pipe = gully ? 0 : 4 + 3 * Math.sin(column * 1.7);
        double top = spawn[1] + 34 - Math.max(0, dx - 14) * 0.9 + pipe;
        if (depth <= 6) {
            // the face behind the perch: a wall over the deck, then the crest set back
            top = Math.min(top, spawn[1] + 12 + pipe / 2);
        }
        raise(x, z, (int) top, CALDERA);
    }

    /** Columns and gullies of the caldera wall counted out from the spawn: even ones are columns. */
    private int calderaColumn(int x) {
        return (across(x) + 2) / 4;
    }

    private void cone(int x, int z) {
        double dx = x + 0.5 - finish[0];
        double dz = finish[2] + CONE_BEHIND - (z + 0.5);
        double r = Math.hypot(dx, dz);
        if (r > CONE_RADIUS + CONE_APRON) {
            return;
        }
        double t = Math.max(0.0, CONE_RADIUS - r) / (CONE_RADIUS - CONE_MOUTH);
        int height = r < CONE_MOUTH ? CONE_HEIGHT - MOUTH_DEPTH : (int) (CONE_HEIGHT * t * (0.6 + 0.4 * t));
        byte kind = r < CONE_MOUTH ? MOUTH : CONE;
        // winding scorched channels with raised banks for the lava to run down, plus the glowing lip of the mouth
        double angle = Math.atan2(dx, dz) + 0.08 * Math.sin(r / 3);
        double off = r * Arrays.stream(STREAKS).map(streak -> Math.abs(angle - streak)).min().orElseThrow();
        if (r >= CONE_MOUTH && r < CONE_MOUTH + 2) {
            kind = STREAK;
        } else if (r >= CONE_MOUTH + 2 && r <= CONE_RADIUS && off < CHANNEL) {
            kind = STREAK;
            height = Math.max(0, height - CHANNEL_DEPTH);
        } else if (r >= CONE_MOUTH + 2 && r <= CONE_RADIUS && off < LEVEE) {
            height += 2;
        } else if (kind == CONE && r < CONE_RADIUS - 4 && Math.cos(11 * angle) > 0.6) {
            // erosion ribs break the smooth flank between the flows
            height += 2;
        }
        raise(x, z, floor(z) + height, kind);
    }

    /** The tunnel roof, a mountain over rings 8-10, the arches over the technical run and the rock shelves. */
    private void roofs() {
        int from = (int) Math.floor(courseZ(PORTAL));
        int to = (int) Math.floor(courseZ(EXIT));
        for (int z = from; z <= to; z++) {
            double ly = along(z + 0.5, 1);
            double hall = hall(z + 0.5);
            for (int x = v.minX(); x <= v.maxX(); x++) {
                double q = reachRatio(x, z);
                // lumps only rise into the rock, so the cave is never lower than its vault
                roof(x, z, (int) Math.floor(ly + CEILING + HALL_CEILING * hall - VAULT * q * q
                                + (1 - hall) * Math.max(0.0, 7 * Texture.noise(x, 22, z, 5) - 3.5)),
                        (int) Math.floor(ly + row(z)[RISE] + ridge(Math.abs(x + 0.5 - spawn[0]), z + 0.5)
                                + mountain(x + 0.5, z + 0.5)));
            }
        }
        flutes(to, 1);
        for (int i = 0; i < ARCHES.length; i++) {
            arch((int) Math.floor(courseZ(ARCHES[i])), SLANTS[i]);
        }
        for (double[] shelf : SHELVES) {
            shelf(shelf);
        }
        for (double[] pillar : PILLARS) {
            double z = courseZ(pillar[0]);
            double x = along(z, 0) + pillar[1] * 8.5;
            pillar((int) Math.floor(x), (int) Math.floor(z));
        }
    }

    /**
     * Eroded flutes standing up to two rows out of the tunnel exit's face, high over the opening, so the mountain
     * ends in ribbed rock instead of a flat wall.
     *
     * @param mouth the face's row
     * @param out   -1 or 1 along Z, away from the mountain
     */
    private void flutes(int mouth, int out) {
        double ly = along(mouth + 0.5, 1);
        for (int x = v.minX(); x <= v.maxX(); x++) {
            int proud = Math.min(2, (int) (4 * Texture.noise(x, 0, mouth, 3)) - 1);
            int crest = (int) Math.floor(ly + row(mouth)[RISE] + ridge(Math.abs(x + 0.5 - spawn[0]), mouth + 0.5)
                    + mountain(x + 0.5, mouth + 0.5));
            for (int step = 1; step <= proud; step++) {
                roof(x, mouth + out * step, (int) ly + 12, crest - 2 * step);
            }
        }
    }

    /**
     * A natural arch slanting across the technical run: its underside curves down into the walls, its two faces
     * are rounded off and its back is a grown-over hump.
     */
    private void arch(int middle, double slant) {
        double center = along(middle + 0.5, 0);
        for (int z = middle - 9; z <= middle + 9; z++) {
            double ly = along(z + 0.5, 1);
            for (int x = v.minX(); x <= v.maxX(); x++) {
                // distance from the slanting spine, 1 at the arch's faces
                double d = Math.abs(z - middle - slant * (x + 0.5 - center))
                        / (ARCH_HALF_DEPTH + 2 * Texture.noise(x, 10, z, 4) - 1);
                if (d > 1) {
                    continue;
                }
                double q = reachRatio(x, z);
                // the haunches are knobbly, the crown is smooth
                double under = ARCH_SPRING + (ARCH_CROWN - ARCH_SPRING) * Math.sqrt(1 - q * q) + 2 * d * d
                        + 3 * q * q * Texture.noise(x, 19, z, 3);
                double over = 12 + 3 * q * q + 3 * Texture.noise(x, 11, z, 5) - 3 * d * d;
                roof(x, z, (int) Math.floor(ly + under), (int) Math.floor(ly + over));
            }
        }
    }

    /** A rock shelf jutting from the wall: thick where it leaves the rock, thin and rounded at its edge. */
    private void shelf(double[] shelf) {
        int middle = (int) Math.floor(courseZ(shelf[0]));
        int side = (int) shelf[1];
        int half = (int) shelf[4];
        for (int z = middle - half; z <= middle + half; z++) {
            double t = (z - middle) / (half + 0.5);
            int top = (int) Math.floor(along(z + 0.5, 1) + shelf[2] + 2 * Texture.noise(side * 1000, 12, z, 5) - 1);
            double line = along(z + 0.5, 0);
            int face = wallAt(z, side, top);
            int reach = (int) Math.round(shelf[3] * Math.sqrt(1 - t * t) + 2 * Texture.noise(side * 1000, 13, z, 3) - 1);
            for (int out = 1; out <= reach && Math.abs(face - side * out + 0.5 - line) >= SHELF_CLEAR; out++) {
                int thick = (int) (shelf[5] * (1 - out / (reach + 1.0)));
                roof(face - side * out, z, top - thick, top);
            }
        }
    }

    /** The first column from the line towards {@code side} whose ground reaches {@code y}: the wall's face. */
    private int wallAt(int z, int side, int y) {
        int x = (int) Math.floor(along(z + 0.5, 0));
        while (top(x, z) != NONE && top(x, z) < y) {
            x += side;
        }
        return x;
    }

    /**
     * Basalt pipes round the tunnel's portal, like the caldera's: they hang over the opening and stand beside it to
     * ragged heights, so the mouth is a dark crown to steer for from far up the gorge.
     */
    private void portal() {
        int mouth = (int) Math.floor(courseZ(PORTAL));
        int center = (int) Math.floor(along(mouth + 0.5, 0));
        int ly = (int) along(mouth + 0.5, 1);
        for (int dx = -COLLAR; dx <= COLLAR; dx++) {
            int pipe = Math.floorDiv(dx + 1, 3);
            // one random value per pipe; the middle pipe of three stands a block prouder
            double n = Texture.noise(pipe, 14, mouth, 1);
            int proud = Math.floorMod(dx + 1, 3) == 1 ? 2 : 1;
            // highest just outside the opening
            int head = ly + 24 - Math.abs(Math.abs(pipe * 3) - 8) + (int) (11 * n);
            String rock = PIPES[Math.floorMod(pipe, PIPES.length)];
            int z = mouth - proud;
            if (top(center + dx, z) == NONE) {
                continue;
            }
            int foot = Math.abs(dx) <= 6 ? ly + 8 + (int) (3 * n) : top(center + dx, z) + 1;
            for (int y = foot; y <= head; y++) {
                v.set(center + dx, y, z, rock);
            }
            // a proud pipe is hollow behind its face; only its two ends show there
            if (proud == 2 && foot <= head) {
                v.set(center + dx, head, mouth - 1, rock);
                v.set(center + dx, foot, mouth - 1, rock);
            }
        }
    }

    /** A slab of rock from {@code lo} to {@code hi} over an open column; it rests on the walls it meets. */
    private void roof(int x, int z, int lo, int hi) {
        int i = index(x, z);
        if (tops[i] == NONE || tops[i] >= hi) {
            return;
        }
        roofLo[i] = Math.max(lo, tops[i] + 1);
        roofHi[i] = hi;
    }

    /** A column from the floor up to the roof, which stays the mountain's mossy top; only its skin is written. */
    private void pillar(int cx, int cz) {
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                int i = index(cx + dx, cz + dz);
                if (dx * dx + dz * dz <= 5 && roofLo[i] != NONE) {
                    tops[i] = roofLo[i] - 1;
                    kinds[i] = PILLAR;
                }
            }
        }
    }

    private void skin() {
        for (int z = v.minZ(); z <= v.maxZ(); z++) {
            for (int x = v.minX(); x <= v.maxX(); x++) {
                if (top(x, z) != NONE) {
                    column(x, z);
                }
            }
        }
    }

    /** Ground from just above the lowest neighbour, then any slab over it, each cell only if it shows. */
    private void column(int x, int z) {
        int i = index(x, z);
        int top = tops[i];
        int from = top;
        for (int side : new int[]{top(x - 1, z), top(x + 1, z), top(x, z - 1), top(x, z + 1)}) {
            if (side != NONE) {
                from = Math.min(from, side + 1);
            }
        }
        for (int y = from; y <= top; y++) {
            if (exposed(x, y, z)) {
                v.set(x, y, z, material(x, y, z, kinds[i], top - y));
            }
        }
        if (kinds[i] == RIVER || kinds[i] == MOUTH) {
            v.set(x, top + 1, z, "lava");
        } else if (kinds[i] == LAKE) {
            v.set(x, top + 1, z, "water");
        }
        if (roofLo[i] != NONE) {
            for (int y = roofLo[i]; y <= roofHi[i]; y++) {
                if (exposed(x, y, z)) {
                    v.set(x, y, z, material(x, y, z, MOSSY, roofHi[i] - y));
                }
            }
        }
    }

    private boolean solid(int x, int y, int z) {
        if (!v.contains(x, v.minY(), z)) {
            return false;
        }
        int i = index(x, z);
        return tops[i] != NONE && y <= tops[i] || roofLo[i] != NONE && y >= roofLo[i] && y <= roofHi[i];
    }

    private boolean exposed(int x, int y, int z) {
        return !solid(x, y + 1, z) || !solid(x, y - 1, z) || !solid(x - 1, y, z) || !solid(x + 1, y, z)
                || !solid(x, y, z - 1) || !solid(x, y, z + 1);
    }

    /** @param depth how far below the column's top the block is; 0 is the top itself */
    private String material(int x, int y, int z, byte kind, int depth) {
        int height = y - floor(z);
        boolean surface = depth == 0 && !solid(x, y + 1, z);
        int across = across(x);
        if (kind == ROCK || kind == MOSSY || kind == PILLAR) {
            double ly = along(z + 0.5, 1);
            if (inTunnel(z) && y <= ly + CEILING + HALL_CEILING + 3) {
                return cave(across, y, z, y - ly, kind == PILLAR);
            }
            if (kind == MOSSY && surface) {
                return Texture.mix(across, y, z, 4, MOSS);
            }
            // the sunlit band runs at rim height only, under the moss of the flat rims
            if (kind == MOSSY && depth <= CAP && y > ly + row(z)[RISE] - CAP - 1) {
                return Texture.mix(across, y, z, 3, CAP_ROCK);
            }
            // the moss of a ledge creeps a block or two over its edge, so the ledges read from below
            boolean steep = row(z)[STEEP] >= 2;
            int creep = steep ? 1 + (int) (2 * Texture.noise(across, y, z, 4)) : 1;
            if (kind == MOSSY && depth <= creep && height > 0) {
                return Texture.mix(across, y, z, 4, MOSS);
            }
            if (height <= 0) {
                return Texture.mix(across, y, z, 3, SOOT);
            }
            return strata(y - ly + light(x, z), across, y, z);
        }
        return switch (kind) {
            case RIVER -> "blackstone";
            case BANK -> Texture.mix(across, y, z, 3, BASALT);
            case WEIR -> "blackstone";
            case LAKE -> "cyan_concrete";
            case SHORE -> surface ? Texture.mix(across, y, z, 3, CAP_ROCK) : "blackstone";
            case VENTS -> surface && ring(x, z) ? "magma_block" : Texture.mix(across, y, z, 3, SOOT);
            // ashier towards the mouth
            case CONE -> Texture.gradient(across, y, z, floor(z), floor(z) + CONE_HEIGHT,
                    "blackstone", "basalt", "smooth_basalt", "cobbled_deepslate", "polished_basalt");
            case STREAK -> "magma_block";
            case CALDERA -> calderaRock(x, y);
            default -> "magma_block";
        };
    }

    /** A pipe keeps its tone from top to bottom above the wall's dark foot; the gullies stay dark. */
    private String calderaRock(int x, int y) {
        int column = calderaColumn(x);
        if (column % 2 == 1 || y < spawn[1] - 20 + 8 * Texture.noise(across(x), 0, 0, 6)) {
            return "blackstone";
        }
        return PIPES[column / 2 % PIPES.length];
    }

    /**
     * Shading of the steep walls as a shift in the strata: buttresses take the lighter layers of higher up and the
     * bays between them the darker ones, so the shape of the wall reads from the flight line.
     */
    private double light(int x, int z) {
        double[] p = row(z);
        int side = x + 0.5 < along(z + 0.5, 0) ? -1 : 1;
        return relief(p, side, z) > 0 ? 5 - 10 * bay(z + 0.5, side) : 0;
    }

    /**
     * Rock by height above the flight line: dark basalt down by the lava, terracotta warming towards the rims
     * where the sunrise reaches. The layers dip and rise so they never run like ruled lines.
     */
    private static String strata(double above, int across, int y, int z) {
        double h = above + 7 * Texture.noise(across, 0, z, 17) + 2 * Texture.noise(across, 0, z, 6) - 4.5;
        if (h < -9) {
            return Texture.mix(across, y / 2, z, 4, BASALT);
        }
        if (h < -1) {
            return Texture.mix(across, y, z, 4, UMBER);
        }
        if (h < 8) {
            return Texture.mix(across, y, z, 4, h < 2 ? CRIMSON : RED);
        }
        // stretched down the wall, like water streaks
        return Texture.mix(across, y / 3, z, 4, h < 18 ? ORANGE : SUNLIT);
    }

    /**
     * Rock inside the tunnel: blackstone under the flight, basalt over it and a broken glowing seam wandering along
     * the walls at the racers' height. The hall pillars are polished basalt with a lit band.
     *
     * @param above height over the flight line
     */
    private static String cave(int across, int y, int z, double above, boolean pillar) {
        if (pillar) {
            return Math.abs(above) < 0.5 ? GLOW : "polished_basalt";
        }
        if (Math.abs(above + 4 - 6 * Texture.noise(across, 23, z, 7)) < 0.6 && Texture.noise(across, 24, z, 5) > 0.35) {
            return "magma_block";
        }
        return Texture.mix(across, y / 2, z, 3, above <= -3 ? SOOT : BASALT);
    }

    /** Glowing cracks round the updraft: two rings and a throat right below the ring. */
    private boolean ring(int x, int z) {
        double r = Math.hypot(x + 0.5 - updraft[0], z + 0.5 - updraft[2]);
        return r < 2 || Math.abs(r - 5.5) < 0.6 || Math.abs(r - 10.5) < 0.6;
    }

    /** The launch balcony: a deck on a stepped basalt corbel, railed on three sides and open towards ring 1. */
    private void perch() {
        int sx = (int) Math.floor(spawn[0]);
        int sz = (int) Math.floor(spawn[2]);
        int deck = (int) Math.floor(spawn[1]) - 1;
        for (int layer = 0; layer < PERCH_LAYERS; layer++) {
            for (int z = sz + PERCH_BACK + layer; z <= sz + PERCH_FRONT - layer; z++) {
                for (int x = sx - PERCH_HALF_WIDTH + layer; x <= sx + PERCH_HALF_WIDTH - layer; x++) {
                    boolean edge = Math.abs(x - sx) == PERCH_HALF_WIDTH || z == sz + PERCH_BACK || z == sz + PERCH_FRONT;
                    v.set(x, deck - layer, z, layer > 0 ? Texture.mix(across(x), deck - layer, z, 3, BASALT)
                            : edge ? "polished_blackstone_bricks" : "polished_blackstone");
                }
            }
        }
        for (int z = sz + PERCH_BACK; z <= sz + PERCH_FRONT; z++) {
            v.set(sx - PERCH_HALF_WIDTH, deck + 1, z, "nether_brick_fence");
            v.set(sx + PERCH_HALF_WIDTH, deck + 1, z, "nether_brick_fence");
        }
        for (int x = sx - PERCH_HALF_WIDTH; x <= sx + PERCH_HALF_WIDTH; x++) {
            v.set(x, deck + 1, sz + PERCH_BACK, "nether_brick_fence");
        }
        for (int x : new int[]{sx - PERCH_HALF_WIDTH, sx + PERCH_HALF_WIDTH}) {
            for (int z : new int[]{sz + PERCH_BACK, sz + PERCH_FRONT}) {
                v.fill(x, deck + 1, z, x, deck + 2, z, "nether_bricks");
                v.set(x, deck + 3, z, "lantern");
            }
        }
    }

    /**
     * A rock stack to steer by, standing free: a broad foot, pinched waists and swollen heads that lean as they
     * climb, so it reads as eroded rock from every side and never as a chimney. Only its skin is written.
     */
    private void needle(double[] needle) {
        double cz = courseZ(needle[0]);
        double cx = along(cz, 0) + needle[1];
        double ly = along(cz, 1);
        int x0 = (int) Math.floor(cx);
        int z0 = (int) Math.floor(cz);
        int base = ground(x0, z0, (int) needle[3]);
        int head = (int) (ly + needle[2]);
        int reach = (int) Math.ceil(3.5 * needle[3]);
        for (int z = z0 - reach; z <= z0 + reach; z++) {
            for (int x = x0 - reach; x <= x0 + reach; x++) {
                for (int y = Math.max(base, top(x, z) + 1); y <= head; y++) {
                    if (!inStack(needle, base, x, y, z)) {
                        continue;
                    }
                    boolean open = !inStack(needle, base, x, y + 1, z);
                    // moss on the head and in broad patches on the ledges, never on every little step
                    if (open && (y >= head - 3 || Texture.noise(x, 20, z, 5) > 0.6)) {
                        v.set(x, y, z, Texture.mix(across(x), y, z, 4, MOSS));
                    } else if (open || !inStack(needle, base, x - 1, y, z) || !inStack(needle, base, x + 1, y, z)
                            || !inStack(needle, base, x, y, z - 1) || !inStack(needle, base, x, y, z + 1)
                            || !inStack(needle, base, x, y - 1, z)) {
                        v.set(x, y, z, strata(y - ly, across(x), y, z));
                    }
                }
            }
        }
    }

    /** Whether a cell lies inside the rock stack standing on {@code base}. */
    private boolean inStack(double[] needle, int base, int x, int y, int z) {
        double cz = courseZ(needle[0]);
        double head = along(cz, 1) + needle[2];
        if (y > head) {
            return false;
        }
        double t = Math.max(0.0, (y - base) / (head - base));
        double lean = 1.5 * needle[3] * t * t;
        double dx = x + 0.5 - along(cz, 0) - needle[1] - lean * Math.sin(needle[0] * 2.4);
        double dz = z + 0.5 - cz - lean * Math.cos(needle[0] * 2.4);
        // never pinched through, so no head floats
        double radius = needle[3] * Math.max(0.75, 1.75 - 1.0 * t + 1.2 * (Texture.noise((int) needle[2], y, 0, 6) - 0.5))
                * (0.8 + 0.4 * Texture.noise(x, y / 6, z, 4));
        return dx * dx + dz * dz <= radius * radius;
    }

    /** The two needles that frame the launch. */
    private void caldera() {
        int x = (int) Math.floor(spawn[0]);
        int z = (int) Math.floor(spawn[2]) + 12;
        for (int needle : new int[]{x - 23, x + 23}) {
            tower(needle, z, (int) spawn[1] + 14, 3);
        }
    }

    /** Two towers where the valley pinches into the gorge. */
    private void gate() {
        double z = courseZ(GATE);
        double[] p = row((int) Math.floor(z));
        double x = along(z, 0);
        tower((int) Math.floor(x - p[LEFT] - 5), (int) Math.floor(z), (int) spawn[1] + 10, 5);
        tower((int) Math.floor(x + p[RIGHT] + 5), (int) Math.floor(z), (int) spawn[1] + 10, 5);
    }

    /**
     * A glowing fissure of shroomlight bars along the tunnel roof right over the line, so the cave is lit
     * without Night Vision; under the high roof of the hall the bars hang on stalactites. The portal and the
     * exit get a magma lintel.
     */
    private void tunnelLights() {
        int from = (int) Math.floor(courseZ(PORTAL));
        int to = (int) Math.floor(courseZ(EXIT));
        for (int z = from; z <= to; z++) {
            int x = (int) Math.floor(along(z + 0.5, 0));
            if (Math.floorMod(z - from, 2) == 1) {
                for (int dx = -1; dx <= 1; dx++) {
                    int roof = roofLo[index(x + dx, z)];
                    int lamp = Math.min(roof, (int) Math.floor(along(z + 0.5, 1) + CEILING));
                    v.fill(x + dx, lamp + 1, z, x + dx, roof, z, "basalt");
                    v.set(x + dx, lamp, z, GLOW);
                }
            }
            if (z == from || z == to) {
                for (int dx = -9; dx <= 9; dx++) {
                    int i = index(x + dx, z);
                    // over the opening only: where the roof rests on a wall it starts far higher
                    if (roofLo[i] != NONE && roofLo[i] <= along(z + 0.5, 1) + CEILING) {
                        v.set(x + dx, roofLo[i], z, Math.abs(dx) <= 1 ? GLOW : "magma_block");
                        v.set(x + dx, roofLo[i] + 1, z, "magma_block");
                    }
                }
            }
        }
    }

    private void vents() {
        double start = spawn[2] + 26;
        vent(spawn[0] - 20, start);
        vent(spawn[0] + 20, start);
        // round the updraft, well to the sides of the line through the basin
        double[] before = line[UPDRAFT];
        double[] after = line[UPDRAFT + 2];
        double heading = Math.atan2(after[0] - before[0], after[2] - before[2]);
        for (double turn : new double[]{-2.1, -1.1, 1.1, 2.1}) {
            double angle = heading + turn;
            vent(updraft[0] + 13.5 * Math.sin(angle), updraft[2] + 13.5 * Math.cos(angle));
        }
    }

    /** A chimney with a signal campfire inside for the smoke; its hay bale is closed in on every side. */
    private void vent(double atX, double atZ) {
        int x = (int) Math.floor(atX);
        int z = (int) Math.floor(atZ);
        // starts on the lowest ground under it, so a step under the chimney leaves no slit
        int base = ground(x, z, 3);
        v.cylinder(x, base, base + 1, z, 3, "blackstone");
        v.cylinder(x, base + 2, base + 3, z, 3, "smooth_basalt");
        v.disc(x, base + 4, z, 1, "magma_block");
        v.ring(x, base + 4, z, 2, "basalt");
        v.ring(x, base + 5, z, 2, "basalt");
        v.ring(x, base + 6, z, 2, "magma_block");
        v.set(x, base + 4, z, "hay_block");
        v.set(x, base + 5, z, SMOKE);
    }

    /** Two banner-hung spires that mark the finish over the lake, and the smoke of the cone behind it. */
    private void crater() {
        int center = (int) Math.floor(finish[0]);
        int z = (int) Math.floor(finish[2]);
        int top = (int) finish[1] + 12;
        for (int side : new int[]{-1, 1}) {
            int x = center + side * 22;
            tower(x, z, top, 3);
            int y = (int) finish[1] + 5;
            v.set(x, y, z - 2, "orange_wall_banner[facing=north]");
            v.set(x - side * 2, y, z, "orange_wall_banner[facing=" + (side < 0 ? "east" : "west") + "]");
        }
        int mouthZ = (int) Math.floor(finish[2] + CONE_BEHIND);
        int mouth = floor(mouthZ) + CONE_HEIGHT - MOUTH_DEPTH;
        for (int[] offset : new int[][]{{0, 0}, {-3, 0}, {3, 0}, {0, -3}, {0, 3}}) {
            // on a post, with the hay out of reach of the lava pool in the mouth
            v.fill(center + offset[0], mouth + 1, mouthZ + offset[1], center + offset[0], mouth + 4,
                    mouthZ + offset[1], "basalt");
            v.set(center + offset[0], mouth + 5, mouthZ + offset[1], "hay_block");
            v.set(center + offset[0], mouth + 6, mouthZ + offset[1], SMOKE);
        }
    }

    /**
     * A hollow basalt tower from the ground to {@code top}, lighter towards the top, one block thinner per section
     * with a collar at each step, and a glowing tip.
     */
    private void tower(int x, int z, int top, int radius) {
        int base = ground(x, z, radius);
        for (int i = 0; i < radius; i++) {
            int from = base + (top - base) * i / radius;
            int to = base + (top - base) * (i + 1) / radius;
            for (int y = from; y <= to; y++) {
                v.ring(x, y, z, radius - i,
                        Texture.gradient(0, y, 0, base, top, "blackstone", "basalt", "basalt", "polished_basalt"));
            }
            if (i > 0) {
                // flush with the thicker section below: a dark cap on every setback, no shelf sticking out
                v.ring(x, from, z, radius - i + 1, "polished_blackstone");
            }
        }
        v.disc(x, top + 1, z, 1, GLOW);
    }

    /**
     * Springs where the lava pours: high on the far wall of each slalom bend, in a chute under the perch that feeds
     * the river, and at the head of each channel under the cone's mouth. Then the lava runs until it rests.
     */
    private void lava() {
        for (double[] fall : FALLS) {
            int side = (int) fall[1];
            int middle = (int) Math.floor(courseZ(fall[0]));
            int y = (int) Math.floor(along(middle + 0.5, 1)) + 15;
            int face = wallAt(middle, side, y);
            for (int z = middle - 1; z <= middle + 1; z++) {
                spring(face, y, z);
            }
        }

        int center = (int) Math.floor(spawn[0]);
        int lip = (int) spawn[1] - PERCH_LAYERS - 2;
        v.fill(center - 1, floor(cliffZ) - 1, cliffZ, center + 1, lip - 1, cliffZ, "magma_block");
        v.set(center - 2, lip, cliffZ, "basalt");
        v.set(center + 2, lip, cliffZ, "basalt");
        for (int dx = -1; dx <= 1; dx++) {
            spring(center + dx, lip, cliffZ);
        }

        double head = CONE_MOUTH + 2.5;
        for (double streak : STREAKS) {
            double angle = streak - 0.08 * Math.sin(head / 3);
            int x = (int) Math.floor(finish[0] + head * Math.sin(angle));
            int z = (int) Math.floor(finish[2] + CONE_BEHIND - head * Math.cos(angle));
            spring(x, top(x, z) + 1, z);
        }

        LavaFlow.settle(v);
        scorch();
    }

    /** A source set into the rock, with any hollow behind or under it plugged, so it only runs out into the open. */
    private void spring(int x, int y, int z) {
        for (int[] side : new int[][]{{-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {0, -1, 0}}) {
            if (v.isAir(x + side[0], y + side[1], z + side[2]) && solid(x + side[0], y + side[1], z + side[2])) {
                v.set(x + side[0], y + side[1], z + side[2], "blackstone");
            }
        }
        v.set(x, y, z, "lava");
    }

    /** Wood within the lava's reach turns to stone, and the rock beside a running flow is charred, with embers. */
    private void scorch() {
        List<int[]> lava = new ArrayList<>();
        List<int[]> running = new ArrayList<>();
        v.forEach((x, y, z, state) -> {
            if (LavaFlow.isLava(state)) {
                lava.add(new int[]{x, y, z});
                if (!state.equals("minecraft:lava")) {
                    running.add(new int[]{x, y, z});
                }
            }
        });
        for (int[] at : lava) {
            for (int y = at[1] - 1; y <= at[1] + 3; y++) {
                for (int z = at[2] - 3; z <= at[2] + 3; z++) {
                    for (int x = at[0] - 3; x <= at[0] + 3; x++) {
                        String stone = FIREPROOF.get(v.get(x, y, z));
                        if (stone != null) {
                            v.set(x, y, z, stone);
                        }
                    }
                }
            }
        }
        for (int[] at : running) {
            for (int[] side : new int[][]{{-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {0, -1, 0}}) {
                int x = at[0] + side[0];
                int y = at[1] + side[1];
                int z = at[2] + side[2];
                String rock = v.get(x, y, z);
                if (rock.endsWith("terracotta") || rock.endsWith("sandstone") || rock.endsWith("moss_block")) {
                    v.set(x, y, z, Texture.noise(across(x), y, z, 2) > 0.65 ? "magma_block" : "blackstone");
                }
            }
        }
    }

    /** Whether lava could set a flammable block here alight (LavaFluid#randomTick). */
    private boolean lavaNear(int x, int y, int z) {
        for (int dy = -3; dy <= 1; dy++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dx = -3; dx <= 3; dx++) {
                    if (LavaFlow.isLava(v.get(x + dx, y + dy, z + dz))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Low shrubs and moss cushions in rounded clumps on the grown-over tops, mirrored like the rock, and leaves that
     * spill over the edges of the steep walls' ledges.
     */
    private void vegetation() {
        for (int z = v.minZ(); z <= v.maxZ(); z++) {
            for (int x = v.minX(); x <= v.maxX(); x++) {
                int i = index(x, z);
                if (tops[i] == NONE) {
                    continue;
                }
                int y = roofLo[i] != NONE ? roofHi[i] : tops[i];
                String ground = v.get(x, y, z);
                if (!ground.endsWith(":moss_block") && !ground.endsWith(":lime_terracotta") || !v.isAir(x, y + 1, z)
                        || lavaNear(x, y + 1, z)) {
                    continue;
                }
                double clump = Texture.noise(across(x), 0, z, 5);
                // the ledges down the walls grow thicker than the windswept rims
                double lush = y < along(z + 0.5, 1) + row(z)[RISE] - 4 ? 0.19 : 0.0;
                if (clump > 0.82 - lush) {
                    v.set(x, y + 1, z, SHRUB);
                    if (clump > 0.89 - lush && !lavaNear(x, y + 2, z)) {
                        v.set(x, y + 2, z, SHRUB);
                    }
                } else if (clump > 0.77 - lush) {
                    v.set(x, y + 1, z, "moss_carpet");
                }
                if (lush > 0 && row(z)[STEEP] >= 2) {
                    for (int[] side : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                        trail(x + side[0], y, z + side[1]);
                    }
                }
            }
        }
    }

    /**
     * A strand of leaves down the face beside a ledge's edge, longer in the thick of a clump. It stops short of the
     * flight, so an arch trails leaves only near its feet.
     */
    private void trail(int x, int y, int z) {
        if (top(x, z) == NONE || top(x, z) > y - 5) {
            return;
        }
        double aside = x + 0.5 - along(z + 0.5, 0);
        double ly = along(z + 0.5, 1);
        int length = (int) (15 * Texture.noise(across(x), 16, z, 4) - 8.4);
        for (int down = 0; down < length && v.isAir(x, y - down, z)
                && Math.hypot(aside, y - down - ly) > TRAIL_CLEAR && !lavaNear(x, y - down, z); down++) {
            v.set(x, y - down, z, SHRUB);
        }
    }

    /** The lowest ground top within {@code radius} of a column: where something standing there starts. */
    private int ground(int x, int z, int radius) {
        int base = Integer.MAX_VALUE;
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                int t = top(x + dx, z + dz);
                base = Math.min(base, t == NONE ? floor(z + dz) : t);
            }
        }
        return base;
    }

    /**
     * How far the main cliff stands behind the station distance, which only the buttresses reach: deep along the
     * steep walls, shallow in the tunnel, none on the valley's slopes.
     */
    private double relief(double[] p, int side, int z) {
        double room = Math.clamp(p[side < 0 ? LEFT : RIGHT] - 3, 3.0, inTunnel(z) ? 4.0 : 7.0);
        return room * Math.clamp((p[STEEP] - 2) / 4, 0.0, 1.0);
    }

    /**
     * 0 where a buttress stands out to the station distance, 1 in a bay where the main cliff comes down to the
     * ledge. Buttresses and bays of uneven width alternate; every lava fall pours down a bay.
     */
    private double bay(double z, int side) {
        int row = (int) Math.floor(z);
        double n = 0.7 * Texture.noise(side * 1000, 0, row, 12) + 0.3 * Texture.noise(side * 1000, 1, row, 5);
        double bay = Math.clamp((n - 0.42) / 0.16, 0.0, 1.0);
        for (double[] fall : FALLS) {
            if (fall[1] == side) {
                bay = Math.max(bay, Math.clamp((10 - Math.abs(z - courseZ(fall[0]))) / 3, 0.0, 1.0));
            }
        }
        return bay;
    }

    /**
     * How many blocks the crest of the main cliff juts out over the gorge, 0 for most of it. Never where a
     * lava fall pours or where the tunnel and the arches lay their own rock.
     */
    private int lip(int z, int side) {
        double u = span(z + 0.5);
        if (u > PORTAL - 0.2 && u < EXIT + 0.2 || u > ARCHES[0] - 0.25 && u < ARCHES[ARCHES.length - 1] + 0.25
                || bay(z + 0.5, side) >= 1) {
            return 0;
        }
        return Math.max(0, (int) (7 * Texture.noise(side * 1000, 3, z, 7) - 3));
    }

    /**
     * What the mountain over the tunnel adds to its rims and roof: a ridge along the line, highest over the hall,
     * so the portal and the exit show a peak instead of a flat lid.
     */
    private double mountain(double px, double pz) {
        int z = (int) Math.floor(pz);
        double across = (px - along(pz, 0)) / MOUNTAIN_HALF_WIDTH;
        if (z < Math.floor(courseZ(PORTAL)) || z > Math.floor(courseZ(EXIT)) || Math.abs(across) >= 1) {
            return 0;
        }
        double through = (span(pz) - PORTAL) / (EXIT - PORTAL);
        return MOUNTAIN * (1 - across * across) * (0.4 + 0.6 * Math.sin(Math.PI * through));
    }

    /**
     * What the rims add to their station height: saddles up to six blocks lower and massifs up to twelve
     * higher, from noise at two scales, so the skyline rises and falls instead of running like a ruled line.
     */
    private static double ridge(double across, double z) {
        int x = (int) across;
        int row = (int) Math.floor(z);
        double n = 0.65 * Texture.noise(x, 4, row, 26) + 0.35 * Texture.noise(x, 5, row, 9);
        double t = Math.clamp((n - 0.36) / 0.3, 0.0, 1.0);
        return -6 + 18 * t * t * (3 - 2 * t);
    }

    /** How far across the gorge a column is, 0 on the line and 1 at the wall face on its side. */
    private double reachRatio(int x, int z) {
        double side = x + 0.5 - along(z + 0.5, 0);
        double[] p = row(z);
        return Math.min(1.0, Math.abs(side) / p[side < 0 ? LEFT : RIGHT]);
    }

    private double hall(double z) {
        double u = span(z);
        return Math.clamp(Math.min(u - 7.5, 8.5 - u) / 0.2, 0.0, 1.0);
    }

    /** Whole blocks from the spawn across the gorge: textures read this for x, so the launch stays mirrored. */
    private int across(int x) {
        return (int) Math.abs(x + 0.5 - spawn[0]);
    }

    /** Rows inside the mountain; the portal and exit rows keep the gorge's strata on their faces. */
    private boolean inTunnel(int z) {
        return z > Math.floor(courseZ(PORTAL)) && z < Math.floor(courseZ(EXIT));
    }

    /** The river swells into pools and pinches into narrows. */
    private static double riverHalfWidth(int z) {
        return 1.5 + 2 * Texture.noise(0, 17, z, 13);
    }

    /** The river keeps to the middle of the floor and swings as far as the floor lets it. */
    private double riverX(double z) {
        double[] p = row((int) Math.floor(z));
        double swing = Math.clamp((p[LEFT] + p[RIGHT]) / 2 - p[LEDGE] - 4, 0.0, 6.0);
        double bend = z <= line[1][2] ? 0 : swing * Math.sin((z - line[1][2]) / 18);
        return along(z, 0) + (p[RIGHT] - p[LEFT]) / 2 + bend;
    }

    /** Course position of {@code z} in ring spacings: 0 at the first ring. */
    private double span(double z) {
        return (z - line[1][2]) / spacing;
    }

    private double courseZ(double span) {
        return line[1][2] + span * spacing;
    }

    private static double[] station(double u) {
        if (u <= STATIONS[0][U]) {
            return STATIONS[0];
        }
        for (int i = 1; i < STATIONS.length; i++) {
            if (u <= STATIONS[i][U]) {
                double t = (u - STATIONS[i - 1][U]) / (STATIONS[i][U] - STATIONS[i - 1][U]);
                t = t * t * (3 - 2 * t);
                double[] blend = new double[STATIONS[i].length];
                for (int k = 0; k < blend.length; k++) {
                    blend[k] = STATIONS[i - 1][k] + (STATIONS[i][k] - STATIONS[i - 1][k]) * t;
                }
                return blend;
            }
        }
        return STATIONS[STATIONS.length - 1];
    }

    private double[] row(int z) {
        return rows[Math.clamp((long) z - v.minZ(), 0, rows.length - 1)];
    }

    /** The flight line at {@code z}, held level before the spawn and past the finish. */
    private double along(double z, int axis) {
        if (z <= line[0][2]) {
            return line[0][axis];
        }
        for (int i = 1; i < line.length; i++) {
            if (z <= line[i][2]) {
                double t = (z - line[i - 1][2]) / (line[i][2] - line[i - 1][2]);
                return line[i - 1][axis] + (line[i][axis] - line[i - 1][axis]) * t;
            }
        }
        return finish[axis];
    }

    private int floor(int z) {
        return floors[Math.clamp((long) z - v.minZ(), 0, floors.length - 1)];
    }

    private void put(int x, int z, int top, byte kind) {
        tops[index(x, z)] = top;
        kinds[index(x, z)] = kind;
    }

    /** Like {@link #put}, but only where it ends up higher than what is there. */
    private void raise(int x, int z, int top, byte kind) {
        if (top > tops[index(x, z)]) {
            put(x, z, top, kind);
        }
    }

    private int top(int x, int z) {
        return v.contains(x, v.minY(), z) ? tops[index(x, z)] : NONE;
    }

    private int index(int x, int z) {
        return (z - v.minZ()) * (v.maxX() - v.minX() + 1) + (x - v.minX());
    }
}
