package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Brawl stand-in, the forge yard: a 41x41 yard of packed earth inside a crenellated stone curtain, in daylight. A
 * round hole nine wide and two deep lies in the middle, entered by a stone stair on each axis; the forge stands in it,
 * four soot-black piers round a column of lava behind iron bars under a brick hood, and its brick chimney rises over
 * the walls as the landmark. It breaks every long sight line through the centre. A dirt road runs from each gatehouse
 * to the hole; the cover beside it is smithy stock at player height with a different load at each of its eight places
 * (crates, a woodshed, a hay cart, a workbench), and a kiln, a cistern, an ore bin or a log stack fills each corner, so
 * no spawn sees another.
 *
 * <p>Eight spawns sit in timber stalls under striped awnings, two on every side, listed round the yard so a small
 * party spreads out; each faces the way out of its stall. The {@code pit} marker is the middle of the hole at its
 * floor: the nine wide hole is the 4.5 radius the game counts as the pit, stairs and lanes not included. There is no
 * {@code fall} marker: nothing in the yard leads out of it. One sector is drawn and turned three times, so all four
 * sides play the same; the loads, the colours and the village and hills beyond the wall differ.
 */
public final class BrawlPit {

    public static final String ID = "brawl";
    public static final String TEMPLATE = "brawl_arena";

    /** Walking level of the yard; its surface is the block below. */
    static final int GROUND = 64;
    private static final int SURFACE = GROUND - 1;
    /** Walking level inside the pit. */
    static final int PIT_FLOOR = GROUND - 2;
    /** The yard is 41 blocks wide, from -HALF to HALF, inside a wall two blocks thick. */
    static final int HALF = 20;
    private static final int WALL = HALF + 2;
    private static final int PIT_RADIUS = 4;
    /** Top row of the curtain wall; the merlons stand on it. */
    private static final int WALL_TOP = GROUND + 5;
    /** Half the width of the model: the yard, its wall and the land round it. */
    private static final int EDGE = 52;
    private static final int BOTTOM = 50;
    private static final int SKY = 100;
    /** Distances from the middle of a side at which a buttress stands against the wall: clear of the gate and the stalls. */
    private static final List<Integer> PILASTERS = List.of(3, 12, 16);

    /** Placeholders for dressed stone and rubble, patched with blocks of their tone once everything is drawn. */
    private static final String STONE = "stone_bricks";
    private static final String RUBBLE = "cobblestone";
    private static final String[] STONE_MIX = {"stone_bricks", "stone_bricks", "stone_bricks", "cracked_stone_bricks",
            "mossy_stone_bricks"};
    private static final String[] RUBBLE_MIX = {"cobblestone", "cobblestone", "mossy_cobblestone", "andesite"};
    private static final String[] SOOT = {"polished_blackstone_bricks", "polished_blackstone_bricks",
            "cracked_polished_blackstone_bricks", "polished_blackstone"};
    private static final String PATH = "dirt_path";
    private static final String RIM = "polished_andesite";
    private static final String BRICK = "bricks";
    private static final String LOG = "dark_oak_log";
    private static final String BEAM = "stripped_dark_oak_log";
    private static final String PLASTER = "calcite";
    private static final String PLANKS = "spruce_planks";
    /** Slate on the gatehouses, towers and shed, so the fort never merges with the timber of the stalls and cottages. */
    private static final String ROOF = "deepslate_tile_stairs";
    private static final String ROOF_SLAB = "deepslate_tile_slab";
    private static final String ROOF_BLOCK = "deepslate_tiles";
    /** Shingles on the stalls and the cover in the yard. */
    private static final String SHINGLE = "spruce_stairs";
    private static final String SHINGLE_SLAB = "spruce_slab";
    private static final String LAMP = "lantern";
    private static final String OAK_LEAVES = "oak_leaves[persistent=true]";
    private static final String BIRCH_LEAVES = "birch_leaves[persistent=true]";
    private static final String NEEDLES = "spruce_leaves[persistent=true]";
    private static final String[] FUEL = {"spruce_log", "spruce_log", "oak_log", "dark_oak_log"};

    /** Single smithy blocks by the pit and by the stalls, one set per side; {@code %n} and {@code %w} turn with it. */
    private static final String[][] PROPS = {
            {"anvil[facing=%n]", "grindstone[face=floor,facing=%w]", "smithing_table", "barrel[facing=up]"},
            {"cauldron", "anvil[facing=%w]", "barrel[facing=up]", "smithing_table"},
            {"grindstone[face=floor,facing=%n]", "chipped_anvil[facing=%n]", "fletching_table", "cauldron"},
            {"smithing_table", "anvil[facing=%w]", "grindstone[face=floor,facing=%w]", "barrel[facing=up]"}};

    /** Cottages beyond the wall: footprint corners and the side the door is on. */
    private record House(int x0, int z0, int x1, int z1, Facing front) {
    }

    private static final List<House> HOUSES = List.of(
            new House(31, -11, 37, -7, Facing.SOUTH),
            new House(38, 7, 42, 13, Facing.NORTH),
            new House(-12, 31, -8, 37, Facing.EAST),
            new House(8, 38, 14, 42, Facing.WEST),
            new House(-37, 7, -31, 11, Facing.NORTH),
            new House(-42, -13, -38, -7, Facing.SOUTH),
            new House(7, -37, 11, -31, Facing.WEST),
            new House(-14, -42, -8, -38, Facing.EAST));
    private static final int[] POND = {-35, -32};
    private static final int[] PADDOCK = {28, 30, 36, 36};

    private BrawlPit() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-EDGE, BOTTOM, -EDGE, EDGE, SKY, EDGE);
        List<Marker> markers = new ArrayList<>();
        land(v);
        yard(v);
        pit(v);
        walls(v);
        v.quarters(0, 0, turn -> sector(turn, markers));
        village(v);
        v.retexture(STONE, BrawlPit::dressed);
        v.retexture(RUBBLE, (x, y, z) -> Texture.mix(x, y, z, 2, RUBBLE_MIX));
        finish(v);
        markers.sort(Comparator.comparingDouble(marker -> Math.atan2(marker.z() - 0.5, marker.x() - 0.5)));
        markers.add(Marker.at("pit", 0.5, PIT_FLOOR, 0.5));
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 14.5, GROUND, 0.5, 90.0f, 0.0f,
                -HALF - 1, 58, -HALF - 1, HALF + 1, 80, HALF + 1);
        return new GreyboxMap(ID, "Lò Rèn", arena, v, markers);
    }

    /** Stone bricks with cracked patches, and moss only where rain splashes the foot of a wall. */
    private static String dressed(int x, int y, int z) {
        String block = Texture.mix(x, y, z, 3, STONE_MIX);
        return block.startsWith("mossy") && y > GROUND + 2 ? STONE : block;
    }

    // ---------------------------------------------------------------- land

    /** Whether a column belongs to the model: a rounded square with a ragged edge, so it never reads as a cut block. */
    private static boolean onPlate(int x, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        double reach = Math.max(ax, az) + 0.3 * Math.min(ax, az) * Math.min(ax, az) / EDGE;
        return reach <= EDGE - 2 - 5 * Texture.noise(x, 3, z, 9);
    }

    /**
     * Top block of the land outside the wall: level with the yard round the wall and along the roads, rising into
     * hills towards the north-east and south-west, the corners neither preview looks across.
     */
    static int height(int x, int z) {
        int d = Math.max(Math.abs(x), Math.abs(z));
        double out = Math.clamp((d - 30) / 18.0, 0.0, 1.0);
        double corner = Math.clamp(-x * (double) z / 1000.0, 0.0, 1.0);
        double road = Math.clamp((Math.min(Math.abs(x), Math.abs(z)) - 3) / 6.0, 0.0, 1.0);
        double hill = out * out * (2.5 + 13.0 * corner) * (0.6 + 0.8 * Texture.noise(x, 0, z, 12));
        double swell = 1.6 * Texture.noise(x, 7, z, 6) * Math.clamp((d - 26) / 6.0, 0.0, 1.0);
        return SURFACE + (int) Math.floor(road * (hill + swell));
    }

    private static void land(Voxels v) {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                if (!onPlate(x, z)) {
                    continue;
                }
                boolean inside = Math.max(Math.abs(x), Math.abs(z)) <= WALL;
                int top = inside ? SURFACE - 1 : height(x, z);
                int bottom = BOTTOM + 4 + (int) (5 * Texture.noise(x, 11, z, 7));
                for (int y = bottom; y <= top; y++) {
                    v.set(x, y, z, y > top - 3 ? "dirt" : rock(x, y, z));
                }
                if (!inside) {
                    v.set(x, top, z, ground(x, top, z));
                }
            }
        }
    }

    /** Level beds of two close greys whose joints waver a little, so the cliff reads as one calm rock face. */
    private static String rock(int x, int y, int z) {
        int bed = Math.floorDiv(y + (int) (2.4 * Texture.noise(x, 5, z, 11)), 3);
        return Math.floorMod(bed, 2) == 0 ? "stone" : "andesite";
    }

    /** Roads out of the gates, bare rock where the hills are steep, grass elsewhere: patchy inland, clean at the cliff. */
    private static String ground(int x, int y, int z) {
        int minor = Math.min(Math.abs(x), Math.abs(z));
        if (minor <= 1 || minor == 2 && Texture.noise(x, 9, z, 3) > 0.45) {
            return PATH;
        }
        int steep = 0;
        boolean lip = false;
        for (Facing facing : Facing.values()) {
            steep = Math.max(steep, Math.abs(height(x + facing.dx(), z + facing.dz()) - y));
            lip |= !onPlate(x + 2 * facing.dx(), z + 2 * facing.dz());
        }
        if (lip) {
            return "grass_block";
        }
        if (steep >= 2) {
            return rock(x, y, z);
        }
        return Texture.noise(x, 4, z, 5) > 0.74 ? "coarse_dirt" : "grass_block";
    }

    // ---------------------------------------------------------------- yard and pit

    private static void yard(Voxels v) {
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                v.set(x, SURFACE, z, floor(x, z));
            }
        }
    }

    /** A paved apron round the pit, light roads to the gates, gravel with a few patches of packed earth, grass at the walls. */
    private static String floor(int x, int z) {
        int ring = Math.max(Math.abs(x), Math.abs(z));
        int lane = Math.min(Math.abs(x), Math.abs(z));
        double wobble = Texture.noise(x, 1, z, 4);
        if (x * x + z * z <= 46 + 16 * wobble) {
            return STONE;
        }
        if (lane <= 1 || lane == 2 && wobble > 0.5) {
            return PATH;
        }
        if (ring >= HALF - 1 && Texture.noise(x, 2, z, 4) > 0.55) {
            return "grass_block";
        }
        if (Texture.noise(x, 3, z, 6) > 0.72) {
            return "packed_mud";
        }
        return "gravel";
    }

    /** The hole: a dark forge floor, a stone face round it and a pale rim; the stairs are drawn with each sector. */
    private static void pit(Voxels v) {
        for (int x = -PIT_RADIUS - 1; x <= PIT_RADIUS + 1; x++) {
            for (int z = -PIT_RADIUS - 1; z <= PIT_RADIUS + 1; z++) {
                int d = x * x + z * z;
                if (d <= PIT_RADIUS * PIT_RADIUS + PIT_RADIUS) {
                    v.set(x, PIT_FLOOR, z, Voxels.AIR);
                    v.set(x, SURFACE, z, Voxels.AIR);
                    v.set(x, PIT_FLOOR - 1, z, d > 12 ? "polished_blackstone" : Texture.mix(x, 0, z, 2, SOOT));
                } else if (d <= 30) {
                    v.set(x, PIT_FLOOR, z, STONE);
                    v.set(x, SURFACE, z, RIM);
                }
            }
        }
        forge(v);
    }

    /**
     * The forge in the middle of the hole: soot-black piers round a column of lava, which glows through iron bars on
     * every face over a lit blast furnace; a brick hood above head height and a brick chimney over the walls.
     */
    private static void forge(Voxels v) {
        for (int y = PIT_FLOOR; y <= GROUND + 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    String block;
                    if (x != 0 && z != 0) {
                        block = SOOT[0];
                    } else if (x == 0 && z == 0) {
                        block = "lava";
                    } else if (y == PIT_FLOOR) {
                        block = "blast_furnace[facing=" + outward(x, z).id() + ",lit=true]";
                    } else {
                        block = "iron_bars";
                    }
                    v.set(x, y, z, block);
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (ring <= 1) {
                    v.fill(x, GROUND + 2, z, x, GROUND + 3, z, BRICK);
                } else if (Math.abs(x) == 2 && Math.abs(z) == 2) {
                    v.set(x, GROUND + 2, z, BRICK);
                    v.set(x, GROUND + 3, z, Blocks.slab("brick_slab", false));
                    v.set(x, GROUND + 1, z, Blocks.hanging(LAMP));
                } else {
                    Facing in = outward(x, z).opposite();
                    v.set(x, GROUND + 2, z, Blocks.stairs("brick_stairs", in, true));
                    v.set(x, GROUND + 3, z, Blocks.stairs("brick_stairs", in, false));
                }
            }
        }
        int belt = GROUND + 8;
        int crown = GROUND + 16;
        for (int y = GROUND + 4; y < crown; y++) {
            v.fill(-1, y, -1, 1, y, 1, y == belt + 1 || y >= crown - 2 ? SOOT[0] : BRICK);
        }
        // a lava source walled in on four sides and below: the open top glows and nothing flows
        v.set(0, crown - 1, 0, "lava");
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) <= 1) {
                    v.set(x, crown, z, x == 0 && z == 0 ? Voxels.AIR : BRICK);
                    v.set(x, crown + 1, z, x == 0 && z == 0 ? Voxels.AIR : "brick_wall");
                } else if (Math.abs(x) == 2 && Math.abs(z) == 2) {
                    v.set(x, crown, z, Blocks.slab("brick_slab", true));
                    v.set(x, crown + 1, z, LAMP);
                    v.set(x, belt, z, Blocks.slab("brick_slab", true));
                } else {
                    Facing in = outward(x, z).opposite();
                    v.set(x, crown, z, Blocks.stairs("brick_stairs", in, true));
                    v.set(x, belt, z, Blocks.stairs("brick_stairs", in, true));
                }
            }
        }
    }

    /** The side of the middle a cell on an axis or its border lies on. */
    private static Facing outward(int x, int z) {
        if (Math.abs(x) >= Math.abs(z)) {
            return x > 0 ? Facing.EAST : Facing.WEST;
        }
        return z > 0 ? Facing.SOUTH : Facing.NORTH;
    }

    // ---------------------------------------------------------------- curtain wall

    /** Two blocks of stone round the yard with a rubble foot, a cornice over the heads and merlons on the outer edge. */
    private static void walls(Voxels v) {
        for (int x = -WALL; x <= WALL; x++) {
            for (int z = -WALL; z <= WALL; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (ring <= HALF) {
                    continue;
                }
                for (int y = SURFACE; y <= WALL_TOP; y++) {
                    v.set(x, y, z, y <= GROUND + (ring == WALL ? 1 : 0) ? RUBBLE : STONE);
                }
                int along = Math.abs(x) == ring ? z : x;
                if (ring == WALL && Math.floorMod(along, 3) != 0) {
                    v.set(x, WALL_TOP + 1, z, STONE);
                }
            }
        }
        for (int i = -WALL; i <= WALL; i++) {
            for (Facing out : Facing.values()) {
                int x = out.dx() == 0 ? i : out.dx() * (WALL + 1);
                int z = out.dz() == 0 ? i : out.dz() * (WALL + 1);
                v.set(x, GROUND, z, Blocks.stairs("stone_brick_stairs", out.opposite(), false));
            }
        }
        for (int i = -HALF; i <= HALF; i++) {
            for (Facing out : Facing.values()) {
                int x = out.dx() == 0 ? i : out.dx() * HALF;
                int z = out.dz() == 0 ? i : out.dz() * HALF;
                v.set(x, WALL_TOP - 1, z, Blocks.stairs("stone_brick_stairs", out, true));
                if (PILASTERS.contains(Math.abs(i))) {
                    buttress(v, x, z, out, Math.abs(i) != 16);
                }
            }
        }
    }

    /** A buttress against the wall, three high, with a lamp on it or a sloped cap. */
    private static void buttress(Voxels v, int x, int z, Facing wall, boolean lamp) {
        v.set(x, GROUND, z, RUBBLE);
        v.fill(x, GROUND + 1, z, x, GROUND + 2, z, STONE);
        v.set(x, GROUND + 3, z, lamp ? LAMP : Blocks.stairs("stone_brick_stairs", wall, false));
    }

    // ---------------------------------------------------------------- one side

    /** Everything on the east side of the yard and beyond its wall; the turn copies it to the other three. */
    private static void sector(Turn t, List<Marker> markers) {
        int q = t.quarters();
        String colour = q % 2 == 0 ? "red" : "yellow";
        ramp(t);
        gatehouse(t);
        gate(t, colour);
        tower(t, colour);
        cover(t, 1, q % 4);
        cover(t, -1, (q + 2) % 4);
        booth(t, 7, colour, markers);
        booth(t, -7, colour, markers);
        corner(t, q);
        props(t, q);
        if (q % 2 == 0) {
            shed(t);
        }
    }

    private static String stairs(Turn t, String id, Facing ascent, boolean top) {
        return Blocks.stairs(id, t.face(ascent), top);
    }

    /** Two stone steps from the pit floor up to the yard, three wide. */
    private static void ramp(Turn t) {
        String step = stairs(t, "stone_brick_stairs", Facing.EAST, false);
        for (int z = -1; z <= 1; z++) {
            t.set(PIT_RADIUS + 1, SURFACE - 1, z, step);
            t.set(PIT_RADIUS + 1, SURFACE, z, Voxels.AIR);
            t.set(PIT_RADIUS + 2, SURFACE, z, step);
        }
    }

    /**
     * The gatehouse over the gate: a stone block through the wall, a jettied timber storey with shuttered windows, a
     * gable roof with its end towards the yard and a brick chimney through one slope.
     */
    private static void gatehouse(Turn t) {
        t.fill(HALF + 1, SURFACE, -4, 26, GROUND + 1, 4, RUBBLE);
        t.fill(HALF + 1, GROUND + 2, -4, 26, GROUND + 5, 4, STONE);
        for (int z = -4; z <= 4; z++) {
            t.set(27, GROUND + 5, z, stairs(t, "stone_brick_stairs", Facing.WEST, true));
        }
        for (int x = 23; x <= 26; x++) {
            t.set(x, GROUND + 5, -5, stairs(t, "stone_brick_stairs", Facing.SOUTH, true));
            t.set(x, GROUND + 5, 5, stairs(t, "stone_brick_stairs", Facing.NORTH, true));
        }
        int floor = GROUND + 6;
        int eave = GROUND + 9;
        for (int y = floor; y <= eave; y++) {
            for (int x = HALF; x <= 27; x++) {
                for (int z = -4; z <= 4; z++) {
                    boolean endX = x == HALF || x == 27;
                    boolean endZ = Math.abs(z) == 4;
                    if (!endX && !endZ) {
                        t.set(x, y, z, PLANKS);
                        continue;
                    }
                    String block;
                    if (endX && endZ) {
                        block = LOG;
                    } else if (y == floor || y == eave) {
                        block = Blocks.axis(BEAM, t.axis(endX ? 'z' : 'x'));
                    } else if (endX ? z == 0 : x == 23 || x == 24) {
                        block = LOG;
                    } else if (y == GROUND + 7 && (endX ? Math.abs(z) == 2 : x == 22 || x == 25)) {
                        block = "glass_pane";
                    } else {
                        block = PLASTER;
                    }
                    t.set(x, y, z, block);
                }
            }
        }
        for (int z : new int[]{-3, -1, 1, 3}) {
            t.set(HALF - 1, GROUND + 7, z, "spruce_trapdoor[facing=" + t.face(Facing.WEST).id() + ",half=bottom,open=true]");
        }
        for (int x = HALF - 1; x <= 28; x++) {
            for (int dz = -5; dz <= 5; dz++) {
                int y = eave + 5 - Math.abs(dz);
                t.set(x, y, dz, dz == 0 ? Blocks.slab(ROOF_SLAB, false)
                        : stairs(t, ROOF, dz < 0 ? Facing.SOUTH : Facing.NORTH, false));
                if (x < HALF || x > 27 || Math.abs(dz) > 4) {
                    continue;
                }
                for (int below = eave + 1; below < y; below++) {
                    boolean end = x == HALF || x == 27;
                    t.set(x, below, dz, !end ? PLANKS : dz == 0 ? LOG : PLASTER);
                }
            }
        }
        t.fill(25, eave + 1, -2, 25, eave + 6, -2, BRICK);
        t.fill(26, GROUND, -1, 26, GROUND + 2, 1, "dark_oak_planks");
        t.set(26, GROUND + 3, 0, "chiseled_stone_bricks");
        for (int z : new int[]{-2, 2}) {
            t.fill(27, GROUND, z, 27, GROUND + 1, z, "spruce_fence");
            t.set(27, GROUND + 2, z, LAMP);
        }
    }

    /** A recess in the wall where the road ends, an oak gate at its back, a keystone, a lamp and two banners. */
    private static void gate(Turn t, String colour) {
        t.fill(HALF + 1, GROUND, -1, HALF + 1, GROUND + 2, 1, Voxels.AIR);
        t.fill(HALF + 1, SURFACE, -1, HALF + 1, SURFACE, 1, STONE);
        t.fill(HALF + 2, GROUND, -1, HALF + 2, GROUND + 2, 1, "dark_oak_planks");
        t.fill(HALF + 2, GROUND, 0, HALF + 2, GROUND + 2, 0, Blocks.axis(BEAM, 'y'));
        t.fill(HALF + 1, GROUND + 3, -1, HALF + 1, GROUND + 3, 1, STONE);
        t.set(HALF + 1, GROUND + 3, 0, "chiseled_stone_bricks");
        t.set(HALF + 1, GROUND + 2, 0, Blocks.hanging(LAMP));
        for (int side : new int[]{-2, 2}) {
            t.fill(HALF + 1, GROUND + 1, side, HALF + 1, GROUND + 4, side, colour + "_wool");
            t.set(HALF + 1, GROUND + 5, side, Blocks.axis(BEAM, t.axis('z')));
        }
        // a banner down the gatehouse front, between its shutters
        t.fill(HALF - 1, GROUND + 6, 0, HALF - 1, GROUND + 8, 0, colour + "_wool");
        // Flush with the wall face between the far buttresses, so the yard keeps its shape.
        for (int side : new int[]{-14, 14}) {
            t.fill(HALF + 1, GROUND + 1, side, HALF + 1, GROUND + 3, side, colour + "_wool");
        }
    }

    /** A square tower on the corner: corbelled gallery, merlons, a slate spire and a pennant in the side's colour. */
    private static void tower(Turn t, String colour) {
        t.fill(21, SURFACE, 21, 25, GROUND + 1, 25, RUBBLE);
        t.fill(21, GROUND + 2, 21, 25, GROUND + 8, 25, STONE);
        for (int y = GROUND + 3; y <= GROUND + 4; y++) {
            t.set(25, y, 23, Voxels.AIR);
            t.set(23, y, 25, Voxels.AIR);
        }
        for (int x = 20; x <= 26; x++) {
            for (int z = 20; z <= 26; z++) {
                boolean border = x == 20 || x == 26 || z == 20 || z == 26;
                if (!border) {
                    t.fill(x, GROUND + 9, z, x, GROUND + 10, z, STONE);
                    continue;
                }
                Facing in = x == 20 ? Facing.EAST : x == 26 ? Facing.WEST : z == 20 ? Facing.SOUTH : Facing.NORTH;
                t.set(x, GROUND + 9, z, stairs(t, "stone_brick_stairs", in, true));
                t.set(x, GROUND + 10, z, STONE);
                if ((x + z) % 2 == 0) {
                    t.set(x, GROUND + 11, z, STONE);
                }
            }
        }
        for (int k = 0; k <= 2; k++) {
            int half = 2 - k;
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    boolean edgeX = Math.abs(dx) == half;
                    boolean edgeZ = Math.abs(dz) == half;
                    String block = ROOF_BLOCK;
                    if (half > 0 && edgeX != edgeZ) {
                        block = edgeX ? stairs(t, ROOF, dx > 0 ? Facing.WEST : Facing.EAST, false)
                                : stairs(t, ROOF, dz > 0 ? Facing.NORTH : Facing.SOUTH, false);
                    }
                    t.set(23 + dx, GROUND + 11 + k, 23 + dz, block);
                }
            }
        }
        t.fill(23, GROUND + 14, 23, 23, GROUND + 17, 23, "spruce_fence");
        t.fill(24, GROUND + 16, 23, 25, GROUND + 17, 23, colour + "_wool");
        t.set(26, GROUND + 17, 23, colour + "_wool");
    }

    /**
     * Cover along x = 11 from the lane outwards: eight blocks long and at least three high in every column, so it
     * hides a jumping player and offers no step up. The load changes from place to place.
     */
    private static void cover(Turn t, int side, int kind) {
        Random random = new Random(977L * kind + 31L * t.quarters() + side);
        switch (kind) {
            case 0 -> crates(t, side, random);
            case 1 -> woodshed(t, side, random);
            case 2 -> hayCart(t, side);
            default -> workbench(t, side);
        }
    }

    private static int coverZ(int side, int i) {
        return side * (3 + i);
    }

    /** End post of a cover, with a lamp on top. */
    private static void post(Turn t, int z) {
        t.fill(11, GROUND, z, 11, GROUND + 3, z, LOG);
        t.set(11, GROUND + 4, z, LAMP);
    }

    /** A supply stack of barrels and crates, three or four high, some with a lid on top. */
    private static void crates(Turn t, int side, Random random) {
        String[] crates = {"barrel[facing=up]", PLANKS, "stripped_spruce_wood", "barrel[facing=" + t.face(Facing.EAST).id() + "]"};
        for (int i = 0; i < 8; i++) {
            int z = coverZ(side, i);
            if (i == 0 || i == 7) {
                post(t, z);
                continue;
            }
            int high = 3 + random.nextInt(2);
            for (int y = 0; y < high; y++) {
                t.set(11, GROUND + y, z, crates[random.nextInt(crates.length)]);
            }
            if (random.nextInt(3) == 0) {
                t.set(11, GROUND + high, z, "spruce_trapdoor[half=bottom]");
            }
        }
    }

    /** Fuel for the forge: logs stacked across the pile so their ends face the yard, under a slab roof. */
    private static void woodshed(Turn t, int side, Random random) {
        for (int i = 0; i < 8; i++) {
            int z = coverZ(side, i);
            boolean end = i == 0 || i == 7;
            for (int y = GROUND; y <= GROUND + 2; y++) {
                t.set(11, y, z, end ? LOG : Blocks.axis(FUEL[random.nextInt(FUEL.length)], t.axis('x')));
            }
            if (end || random.nextInt(3) > 0) {
                t.set(11, GROUND + 3, z, end ? LOG : Blocks.axis(FUEL[random.nextInt(FUEL.length)], t.axis('x')));
            }
            for (int x = 10; x <= 12; x++) {
                t.set(x, GROUND + 4, z, Blocks.slab(SHINGLE_SLAB, false));
            }
        }
        t.set(11, GROUND + 5, coverZ(side, 0), LAMP);
    }

    /** Hay bales, then a cart on barrel wheels loaded with coal and iron ore, then barrels. */
    private static void hayCart(Turn t, int side) {
        String wheel = "barrel[facing=" + t.face(Facing.EAST).id() + "]";
        String bed = Blocks.axis("stripped_spruce_log", t.axis('z'));
        String[] load = {"hay_block", "coal_block", "raw_iron_block", "coal_block"};
        post(t, coverZ(side, 0));
        for (int i = 1; i <= 2; i++) {
            t.fill(11, GROUND, coverZ(side, i), 11, GROUND + (i == 1 ? 3 : 2), coverZ(side, i), "hay_block");
        }
        for (int i = 3; i <= 6; i++) {
            int z = coverZ(side, i);
            t.set(11, GROUND, z, i == 3 || i == 6 ? wheel : Blocks.slab("dark_oak_slab", true));
            t.set(11, GROUND + 1, z, bed);
            t.set(11, GROUND + 2, z, load[i - 3]);
        }
        t.set(11, GROUND + 3, coverZ(side, 4), "coal_block");
        t.fill(11, GROUND, coverZ(side, 7), 11, GROUND + 2, coverZ(side, 7), "barrel[facing=up]");
    }

    /** A row of work tables with a shelf of drawers over them, a rail on top and a slab roof with a lamp under it. */
    private static void workbench(Turn t, int side) {
        String[] tables = {"smithing_table", "crafting_table", "fletching_table", "smithing_table", "cartography_table",
                "crafting_table"};
        for (int i = 0; i < 8; i++) {
            int z = coverZ(side, i);
            if (i == 0 || i == 7) {
                t.fill(11, GROUND, z, 11, GROUND + 3, z, LOG);
            } else {
                t.set(11, GROUND, z, tables[i - 1]);
                t.set(11, GROUND + 1, z, i % 2 == 0 ? PLANKS : "barrel[facing=" + t.face(Facing.EAST).id() + "]");
                t.set(11, GROUND + 2, z, Blocks.axis(BEAM, t.axis('z')));
            }
            for (int x = 10; x <= 12; x++) {
                t.set(x, GROUND + 4, z, Blocks.slab(SHINGLE_SLAB, false));
            }
        }
        t.set(11, GROUND + 3, coverZ(side, 3), Blocks.hanging(LAMP));
        t.set(11, GROUND + 3, coverZ(side, 5), Blocks.hanging(LAMP));
    }

    /**
     * A three wide stall open towards the middle, walled off from its neighbours by timber-framed sides, under a spruce
     * gable with a striped awning in front; the spawn stands at its back on a mat in the side's colour.
     */
    private static void booth(Turn t, int c, String colour, List<Marker> markers) {
        for (int x = 15; x <= HALF; x++) {
            for (int z = c - 2; z <= c + 2; z++) {
                t.set(x, SURFACE, z, PLANKS);
            }
            for (int wall : new int[]{c - 2, c + 2}) {
                boolean frame = x == 15 || x == 18;
                t.set(x, GROUND, wall, x == 15 ? LOG : RUBBLE);
                t.set(x, GROUND + 1, wall, frame ? LOG : PLASTER);
                t.set(x, GROUND + 2, wall, x == 15 ? LOG : Blocks.axis(BEAM, t.axis('x')));
                t.set(x, GROUND + 3, wall, x == 15 ? LOG : PLANKS);
            }
        }
        for (int dz = -2; dz <= 2; dz++) {
            t.set(HALF, WALL_TOP - 1, c + dz, Voxels.AIR);
        }
        for (int x = 15; x <= HALF + 1; x++) {
            for (int dz = -2; dz <= 2; dz++) {
                int y = GROUND + 5 - Math.abs(dz);
                t.set(x, y, c + dz, dz == 0 ? Blocks.slab(SHINGLE_SLAB, false)
                        : stairs(t, SHINGLE, dz < 0 ? Facing.SOUTH : Facing.NORTH, false));
                if (x == 15 && Math.abs(dz) <= 1) {
                    for (int below = GROUND + 3; below < y; below++) {
                        t.set(x, below, c + dz, below == GROUND + 3 ? Blocks.axis(BEAM, t.axis('z')) : colour + "_wool");
                    }
                }
            }
        }
        for (int x = 16; x <= HALF; x++) {
            t.set(x, GROUND + 4, c, Blocks.axis(BEAM, t.axis('x')));
        }
        t.set(17, GROUND + 3, c, Blocks.hanging(LAMP));
        for (int x = 13; x <= 14; x++) {
            for (int dz = -2; dz <= 2; dz++) {
                String stripe = Math.floorMod(dz, 2) == 0 ? colour : "white";
                t.set(x, GROUND + 3, c + dz, x == 13 ? stripe + "_wool" : Blocks.slab(SHINGLE_SLAB, true));
                t.set(x, GROUND + 4, c + dz, stripe + "_carpet");
            }
        }
        t.set(HALF + 1, GROUND, c - 1, "barrel[facing=" + t.face(Facing.WEST).id() + "]");
        t.set(HALF + 1, GROUND, c, "smithing_table");
        t.set(HALF + 1, GROUND, c + 1, "blast_furnace[facing=" + t.face(Facing.WEST).id() + ",lit=true]");
        t.set(18, GROUND, c, colour + "_carpet");
        markers.add(t.marker("spawn", 18.5, GROUND, c + 0.5, 90.0f));
    }

    /** The 3x3 in the corner of the yard that cuts the diagonal views: a different workshop on each side. */
    private static void corner(Turn t, int q) {
        switch (q) {
            case 0 -> kiln(t);
            case 1 -> cistern(t);
            case 2 -> oreBin(t);
            default -> logStack(t);
        }
    }

    /** A brick kiln with its fire mouths towards the middle and a chimney. */
    private static void kiln(Turn t) {
        t.fill(14, GROUND, 14, 16, GROUND + 2, 16, BRICK);
        t.set(14, GROUND, 15, "blast_furnace[facing=" + t.face(Facing.WEST).id() + ",lit=true]");
        t.set(15, GROUND, 14, "furnace[facing=" + t.face(Facing.NORTH).id() + ",lit=true]");
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                t.set(15 + dx, GROUND + 3, 15 + dz, dx != 0 && dz != 0 ? Blocks.slab("brick_slab", false)
                        : stairs(t, "brick_stairs", outward(dx, dz).opposite(), false));
            }
        }
        t.fill(15, GROUND + 3, 15, 15, GROUND + 8, 15, BRICK);
        t.set(15, GROUND + 9, 15, "brick_wall");
    }

    /** A quench tank of stone with a timber rim and water, under a small canopy with a lamp. */
    private static void cistern(Turn t) {
        t.fill(14, GROUND, 14, 16, GROUND + 1, 16, STONE);
        t.fill(14, GROUND + 2, 14, 16, GROUND + 2, 16, PLANKS);
        t.set(15, GROUND + 2, 15, "water");
        for (int x : new int[]{14, 16}) {
            for (int z : new int[]{14, 16}) {
                t.fill(x, GROUND + 3, z, x, GROUND + 5, z, "spruce_fence");
            }
        }
        t.fill(14, GROUND + 6, 14, 16, GROUND + 6, 16, Blocks.slab(SHINGLE_SLAB, false));
        t.set(15, GROUND + 5, 15, Blocks.hanging(LAMP));
    }

    /** A rubble bin heaped with coal and iron ore. */
    private static void oreBin(Turn t) {
        t.fill(14, GROUND, 14, 16, GROUND + 2, 16, RUBBLE);
        t.set(15, GROUND + 3, 15, "coal_block");
        t.set(14, GROUND + 3, 15, "raw_iron_block");
        t.set(15, GROUND + 3, 14, "coal_block");
        t.set(16, GROUND + 3, 16, LAMP);
    }

    /** Logs laid in crossed layers, a lamp on top. */
    private static void logStack(Turn t) {
        for (int y = GROUND; y <= GROUND + 3; y++) {
            String log = Blocks.axis("spruce_log", t.axis(y % 2 == 0 ? 'x' : 'z'));
            t.fill(14, y, 14, 16, y, 16, log);
        }
        t.set(15, GROUND + 4, 15, LAMP);
    }

    /** Single blocks low enough to hop on: two by the pit, two by the stalls. */
    private static void props(Turn t, int q) {
        int[][] at = {{9, 5}, {9, -5}, {16, 3}, {16, -3}};
        for (int i = 0; i < at.length; i++) {
            String prop = PROPS[q][i].replace("%n", t.face(Facing.NORTH).id()).replace("%w", t.face(Facing.WEST).id());
            t.set(at[i][0], GROUND, at[i][1], prop);
        }
    }

    /** A lean-to against the outside of the wall with a woodpile, barrels and hay under it. */
    private static void shed(Turn t) {
        for (int z = 8; z <= 18; z++) {
            for (int x = 23; x <= 26; x++) {
                t.set(x, GROUND + 3 + (26 - x), z, stairs(t, ROOF, Facing.WEST, false));
            }
        }
        for (int z : new int[]{9, 13, 17}) {
            t.fill(26, GROUND, z, 26, GROUND + 2, z, LOG);
        }
        for (int z = 10; z <= 16; z++) {
            t.fill(23, GROUND, z, 23, GROUND + 1, z, Blocks.axis("spruce_log", t.axis('x')));
        }
        t.fill(24, GROUND, 10, 24, GROUND + 1, 10, "barrel[facing=up]");
        t.set(24, GROUND, 11, "barrel[facing=up]");
        t.fill(24, GROUND, 15, 25, GROUND, 16, "hay_block");
        t.set(24, GROUND + 1, 16, "hay_block");
    }

    // ---------------------------------------------------------------- beyond the wall

    /** Cottages along the roads, a paddock, a pond and trees, thickest on the hills. */
    private static void village(Voxels v) {
        Random random = new Random(4711L);
        for (House house : HOUSES) {
            cottage(v, house, random);
        }
        paddock(v);
        pond(v);
        trees(v);
    }

    /** A cottage: stone ground storey, timber-framed upper storey, a gable roof with overhang and a brick chimney. */
    private static void cottage(Voxels v, House h, Random random) {
        int base = SURFACE;
        for (int x = h.x0(); x <= h.x1(); x++) {
            for (int z = h.z0(); z <= h.z1(); z++) {
                base = Math.max(base, height(x, z));
            }
        }
        for (int x = h.x0(); x <= h.x1(); x++) {
            for (int z = h.z0(); z <= h.z1(); z++) {
                v.fill(x, height(x, z), z, x, base, z, RUBBLE);
            }
        }
        String wood = random.nextBoolean() ? "spruce" : "dark_oak";
        boolean alongX = h.x1() - h.x0() >= h.z1() - h.z0();
        int doorX = (h.x0() + h.x1()) / 2;
        int doorZ = (h.z0() + h.z1()) / 2;
        for (int y = base + 1; y <= base + 5; y++) {
            for (int x = h.x0(); x <= h.x1(); x++) {
                for (int z = h.z0(); z <= h.z1(); z++) {
                    boolean onX = x == h.x0() || x == h.x1();
                    boolean onZ = z == h.z0() || z == h.z1();
                    if (!onX && !onZ) {
                        continue;
                    }
                    int along = onZ ? x - h.x0() : z - h.z0();
                    int length = onZ ? h.x1() - h.x0() : h.z1() - h.z0();
                    boolean corner = onX && onZ;
                    String block;
                    if (corner) {
                        block = LOG;
                    } else if (y <= base + 2) {
                        block = along % 3 == 2 && y == base + 2 ? "glass_pane" : STONE;
                    } else if (y == base + 3) {
                        block = Blocks.axis(BEAM, onZ ? 'x' : 'z');
                    } else if (along % 3 == 0 || along == length) {
                        block = LOG;
                    } else {
                        block = along % 3 == 2 && y == base + 4 ? "glass_pane" : PLASTER;
                    }
                    v.set(x, y, z, block);
                }
            }
        }
        int fx = h.front().dx() > 0 ? h.x1() : h.front().dx() < 0 ? h.x0() : doorX;
        int fz = h.front().dz() > 0 ? h.z1() : h.front().dz() < 0 ? h.z0() : doorZ;
        v.set(fx, base + 1, fz, "spruce_door[facing=" + h.front().id() + ",half=lower]");
        v.set(fx, base + 2, fz, "spruce_door[facing=" + h.front().id() + ",half=upper]");
        int px = fx + h.front().dx();
        int pz = fz + h.front().dz();
        int sx = px + (h.front().dz() != 0 ? 2 : 0);
        int sz = pz + (h.front().dx() != 0 ? 2 : 0);
        if (v.isAir(sx, height(sx, sz) + 1, sz)) {
            v.set(sx, height(sx, sz) + 1, sz, random.nextBoolean() ? "barrel[facing=up]" : "hay_block");
        }
        roof(v, h, base + 6, wood, alongX);
        int cx = alongX ? h.x1() - 1 : doorX + 1;
        int cz = alongX ? doorZ + 1 : h.z1() - 1;
        int ridge = base + 6 + (alongX ? h.z1() - h.z0() : h.x1() - h.x0()) / 2 + 1;
        v.fill(cx, base + 5, cz, cx, ridge + 2, cz, BRICK);
    }

    /** A gable roof one block over every wall, its ridge along the long side, the gable ends in timber and plaster. */
    private static void roof(Voxels v, House h, int eave, String wood, boolean alongX) {
        int a0 = alongX ? h.x0() : h.z0();
        int a1 = alongX ? h.x1() : h.z1();
        int b0 = alongX ? h.z0() : h.x0();
        int b1 = alongX ? h.z1() : h.x1();
        int mid = (b0 + b1) / 2;
        int half = (b1 - b0) / 2 + 1;
        for (int a = a0 - 1; a <= a1 + 1; a++) {
            for (int b = b0 - 1; b <= b1 + 1; b++) {
                int db = b - mid;
                int y = eave + half - Math.abs(db);
                Facing up = alongX ? (db < 0 ? Facing.SOUTH : Facing.NORTH) : (db < 0 ? Facing.EAST : Facing.WEST);
                String block = db == 0 ? Blocks.slab(wood + "_slab", false) : Blocks.stairs(wood + "_stairs", up, false);
                v.set(alongX ? a : b, y, alongX ? b : a, block);
                if (Math.abs(db) >= half || a < a0 || a > a1) {
                    continue;
                }
                boolean end = a == a0 || a == a1;
                for (int below = eave; below < y; below++) {
                    v.set(alongX ? a : b, below, alongX ? b : a, !end ? PLANKS : db == 0 ? LOG : PLASTER);
                }
            }
        }
    }

    /** A fenced paddock with hay bales, a trough and a composter. */
    private static void paddock(Voxels v) {
        int x0 = PADDOCK[0];
        int z0 = PADDOCK[1];
        int x1 = PADDOCK[2];
        int z1 = PADDOCK[3];
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                boolean opening = z == z0 && (x == x0 + 3 || x == x0 + 4);
                int y = height(x, z);
                if (v.get(x, y, z).endsWith("grass_block") && !edge) {
                    v.set(x, y, z, Texture.noise(x, 5, z, 3) > 0.5 ? "coarse_dirt" : "grass_block");
                }
                if (edge && !opening) {
                    v.set(x, y + 1, z, "oak_fence");
                }
            }
        }
        int[][] bales = {{x0 + 2, z1 - 2}, {x0 + 3, z1 - 2}, {x0 + 2, z1 - 3}, {x1 - 2, z0 + 2}};
        for (int[] bale : bales) {
            v.set(bale[0], height(bale[0], bale[1]) + 1, bale[1], "hay_block");
        }
        v.set(x0 + 2, height(x0 + 2, z1 - 2) + 2, z1 - 2, "hay_block");
        v.set(x1 - 2, height(x1 - 2, z1 - 2) + 1, z1 - 2, "cauldron");
        v.set(x1 - 3, height(x1 - 3, z1 - 2) + 1, z1 - 2, "composter");
    }

    /** A pond level with the land, clay bed, sandy banks with reeds and lily pads on the water. */
    private static void pond(Voxels v) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                int x = POND[0] + dx;
                int z = POND[1] + dz;
                double r = Math.hypot(dx, dz * 1.3) + 2.5 * (Texture.noise(x, 12, z, 4) - 0.5);
                if (!onPlate(x, z) || r > 6.6) {
                    continue;
                }
                int top = height(x, z);
                if (r <= 5.2) {
                    v.fill(x, SURFACE, z, x, top, z, Voxels.AIR);
                    v.set(x, SURFACE, z, "water");
                    v.set(x, SURFACE - 1, z, r < 3 ? "water" : "clay");
                    v.set(x, SURFACE - 2, z, "clay");
                    if (Texture.noise(x, 13, z, 2) > 0.72) {
                        v.set(x, GROUND, z, "lily_pad");
                    }
                } else {
                    v.set(x, top, z, Texture.mix(x, 0, z, 2, "sand", "sand", "gravel"));
                    if (top == SURFACE && Texture.noise(x, 14, z, 2) > 0.55 && beside(v, x, z, "water")) {
                        v.fill(x, GROUND, z, x, GROUND + 1, z, "sugar_cane");
                    }
                }
            }
        }
    }

    private static boolean beside(Voxels v, int x, int z, String block) {
        for (Facing facing : Facing.values()) {
            if (v.get(x + facing.dx(), SURFACE, z + facing.dz()).endsWith(block)) {
                return true;
            }
        }
        return false;
    }

    /** Trees on a jittered grid, spruce on the hills and oak and birch in the low land, never on a road or a house. */
    private static void trees(Voxels v) {
        for (int gx = -EDGE + 3; gx <= EDGE - 3; gx += 7) {
            for (int gz = -EDGE + 3; gz <= EDGE - 3; gz += 7) {
                int h = hash(gx, gz);
                int x = gx + Math.floorMod(h, 5) - 2;
                int z = gz + Math.floorMod(h >>> 8, 5) - 2;
                if (!onPlate(x, z) || !onPlate(x + 3, z) || !onPlate(x - 3, z) || !onPlate(x, z + 3)
                        || !onPlate(x, z - 3) || Math.max(Math.abs(x), Math.abs(z)) < 29
                        || Math.min(Math.abs(x), Math.abs(z)) <= 5 || crowded(x, z)) {
                    continue;
                }
                double corner = Math.clamp(-x * (double) z / 900.0, 0.0, 1.0);
                if (Math.floorMod(h >>> 16, 100) > 40 + 55 * corner) {
                    continue;
                }
                int y = height(x, z) + 1;
                if (!v.isAir(x, y, z) || !v.get(x, y - 1, z).endsWith("grass_block")) {
                    continue;
                }
                int kind = Math.floorMod(h >>> 24, 4);
                if (corner > 0.35 || kind == 0) {
                    spruce(v, x, y, z, 7 + Math.floorMod(h >>> 4, 4));
                } else if (kind == 1) {
                    crown(v, x, y, z, "birch_log", 5 + Math.floorMod(h >>> 4, 2), BIRCH_LEAVES, 2);
                } else {
                    crown(v, x, y, z, "oak_log", 4 + Math.floorMod(h >>> 4, 2), OAK_LEAVES, 3);
                }
            }
        }
    }

    /** Whether a tree there would grow into a house, the paddock or the pond. */
    private static boolean crowded(int x, int z) {
        for (House h : HOUSES) {
            if (x >= h.x0() - 3 && x <= h.x1() + 3 && z >= h.z0() - 3 && z <= h.z1() + 3) {
                return true;
            }
        }
        boolean paddock = x >= PADDOCK[0] - 2 && x <= PADDOCK[2] + 2 && z >= PADDOCK[1] - 2 && z <= PADDOCK[3] + 2;
        return paddock || Math.hypot(x - POND[0], z - POND[1]) < 9;
    }

    /** A broadleaf: a trunk and a lumpy round crown on top of it. */
    private static void crown(Voxels v, int x, int y, int z, String log, int trunk, String leaves, int radius) {
        v.fill(x, y, z, x, y + trunk - 1, z, log);
        int cy = y + trunk - 1;
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double r = (dx * dx + dz * dz) / ((radius + 0.5) * (radius + 0.5)) + dy * dy / 5.0;
                    if (r <= 1.0 + 0.5 * (Texture.noise(x + dx, cy + dy, z + dz, 2) - 0.5)) {
                        leaf(v, x + dx, cy + dy, z + dz, leaves);
                    }
                }
            }
        }
    }

    /** A conifer: a bare foot, then tiers of needles that narrow to the tip. */
    private static void spruce(Voxels v, int x, int y, int z, int height) {
        int[] tiers = {0, 1, 1, 2, 1, 2, 3, 2, 3};
        v.fill(x, y, z, x, y + height - 2, z, "spruce_log");
        for (int k = 0; k < Math.min(tiers.length, height - 1); k++) {
            int r = tiers[k];
            int ly = y + height - k;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz <= r * r + r - (r > 1 ? 1 : 0)) {
                        leaf(v, x + dx, ly, z + dz, NEEDLES);
                    }
                }
            }
        }
    }

    private static void leaf(Voxels v, int x, int y, int z, String leaves) {
        if (v.contains(x, y, z) && v.isAir(x, y, z)) {
            v.set(x, y, z, leaves);
        }
    }

    private static int hash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return h ^ h >>> 16;
    }

    // ---------------------------------------------------------------- last pass

    /**
     * Grass and flowers on open turf, and no path block under anything solid, where it would turn to dirt on the
     * first block update.
     */
    private static void finish(Voxels v) {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                for (int y = BOTTOM; y < SKY; y++) {
                    String block = v.get(x, y, z);
                    boolean open = v.isAir(x, y + 1, z);
                    if (block.endsWith(PATH) && !open) {
                        v.set(x, y, z, "coarse_dirt");
                    } else if (block.endsWith("grass_block") && open && Texture.noise(x, 6, z, 4) > 0.6) {
                        double pick = Texture.noise(x, 8, z, 3);
                        v.set(x, y + 1, z, pick > 0.8 ? "poppy" : pick > 0.74 ? "dandelion" : pick < 0.2 ? "fern"
                                : "short_grass");
                    }
                }
            }
        }
    }
}
