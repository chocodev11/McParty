package dev.epicc.minigame;

import dev.epicc.minigame.greybox.Blocks;
import dev.epicc.minigame.greybox.Facing;
import dev.epicc.minigame.greybox.GreyboxMap;
import dev.epicc.minigame.greybox.Marker;
import dev.epicc.minigame.greybox.Texture;
import dev.epicc.minigame.greybox.Turn;
import dev.epicc.minigame.greybox.VoxelPainter;
import dev.epicc.minigame.greybox.Voxels;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Greybox Hot Potato arena baked into the template by {@code /partyadmin hotpotato generate}: a lantern festival
 * square at night, 37 blocks across, centred on the arena spawn. The spawn is the dry stage of a round fountain
 * under a lantern pavilion; rim, water and rim around it make the juke loop. Two stalls, a cherry tree between
 * stone lanterns, barrels and lamps per quarter cut the plaza into short lanes, and a lantern tower stands in each
 * corner. Shop houses close it in: an arcade on the ground and a gallery at +4 over it, reached by two flights per
 * side and joined in front of each gate tower by a two wide bridge, so the upper level is one loop. Outside, a
 * street and a lake run round the houses, a hedge lines the far shore, and a landmark rises over the roofs on every
 * side: a pagoda, a weeping cherry, a torii and a Ferris wheel. One quarter of the square is drawn four times. The
 * blueprint is drawn around the spawn column with 0 the walking level; {@link #map} moves it onto the configured
 * spawn.
 */
public final class HotPotatoPlaza {

    static final String ID = "hot_potato";

    /** Walkable cells run from -PLAY to PLAY on both axes around the spawn column: 37 blocks. */
    static final int PLAY = 18;
    /** fits() wants this square, the plaza and the house fronts, and the rows FLOOR_Y to WALL_TOP_Y in the box. */
    static final int WALL_OUTER = 20;
    static final int FLOOR_Y = -1;
    static final int WALL_TOP_Y = 9;
    /** Row of the upper level's planks: players stand on it at +4. */
    static final int DECK = 3;
    /** Rings (Chebyshev distance from the spawn column) of the open plaza and the gallery over the arcade. */
    static final int OPEN = 12;
    static final int GALLERY = 16;

    /** Rings of the house fronts, the roof ridge and the back walls. */
    private static final int FRONT = 19;
    private static final int RIDGE = 21;
    private static final int BACK = 26;
    /** Distance from the middle of a side of the plaster firewall that parts two houses across the roof. */
    private static final int FIREWALL = 12;
    /** Outside the houses a street runs round to this ring; a lake lies between it and the stone shore. */
    private static final int STREET = 29;
    private static final int SCENERY = 40;
    /** The blueprint reaches from -SCENERY to SCENERY on both axes and from the lake bed up to SKY. */
    private static final int LAKE_BED = -3;
    private static final int SKY = 34;
    /** Squared distances from the spawn column: the fountain's stage, inner rim, water and outer rim. */
    private static final int STAGE = 2;
    private static final int INNER_RIM = 5;
    private static final int POOL = 13;
    private static final int OUTER_RIM = 20;
    /** The pale ring path round the fountain, as a squared distance. */
    private static final int JUKE_PATH = 42;

    /** Spawn cells of one side, x and z from the spawn column: about eleven blocks out, all facing the fountain. */
    private static final int[][] SPAWNS = {{0, -11}, {5, -10}, {10, -5}};
    /** Every landmark stands this far out from the spawn column and this far left of the middle of its side. */
    private static final int LANDMARK_OUT = 34;
    private static final int LANDMARK_LEFT = 14;
    /**
     * Lanterns afloat on the lake along one side and round its corner. The landmarks stand on turned copies of one
     * spot, so on every side they keep clear of x -25 to -3 here.
     */
    private static final int[][] RAFTS = {{4, -35}, {12, -33}, {20, -35}, {28, -33}, {34, -34}, {-28, -35}};
    /** Lily pads near both shores of the lake along one side, clear of the landmarks too. */
    private static final int[][] LILY_PADS = {{15, -38}, {16, -38}, {16, -37}, {18, -39}, {-32, -31}, {-31, -31}, {-31, -30}};

    private static final String RIM = "quartz_bricks";
    private static final String PAVING = "mud_bricks";
    private static final String PATH = "polished_andesite";
    private static final String STONE = "stone_bricks";
    private static final String PLASTER = "calcite";
    private static final String TIMBER = "dark_oak_planks";
    private static final String POST = "stripped_dark_oak_log[axis=y]";
    private static final String RAIL = "dark_oak_fence";
    private static final String PLANKS = "spruce_planks";
    private static final String RED = "mangrove_planks";
    private static final String RED_POST = "stripped_mangrove_log[axis=y]";
    private static final String RED_RAIL = "mangrove_fence";
    private static final String TILES = "deepslate_tiles";
    private static final String TILE_STAIRS = "deepslate_tile_stairs";
    private static final String KERB = "polished_deepslate";
    private static final String CHERRY_LOG = "cherry_log";
    private static final String CHERRY_LEAVES = "cherry_leaves[persistent=true]";
    private static final String BARREL = "barrel[facing=up]";
    private static final String GOLD = "gold_block";
    private static final String VERMILION = "red_concrete";
    private static final String HEDGE = "azalea_leaves[persistent=true]";
    /** A raft afloat on the water, just proud of its surface, for a lantern to stand on. */
    private static final String RAFT = "bamboo_mosaic_slab[type=top,waterlogged=true]";
    private static final String LANTERN = "lantern";
    private static final String HANGING = Blocks.hanging(LANTERN);
    /** Floor tile under a power-up spot. */
    private static final String PAD = "ochre_froglight";
    /** Window lights of the house fronts, one per bay in turn. */
    private static final String[] WINDOWS = {"ochre_froglight", "shroomlight"};

    /** The plaza and the house fronts round it must sit inside the arena box; roofs and scenery may reach past it. */
    public static boolean fits(MinigameArenaSpec arena) {
        int centerX = (int) Math.floor(arena.spawnX());
        int centerZ = (int) Math.floor(arena.spawnZ());
        int walkY = (int) Math.floor(arena.spawnY());
        return centerX - WALL_OUTER >= arena.minX() && centerX + WALL_OUTER <= arena.maxX()
                && centerZ - WALL_OUTER >= arena.minZ() && centerZ + WALL_OUTER <= arena.maxZ()
                && walkY + FLOOR_Y >= arena.minY() && walkY + WALL_TOP_Y <= arena.maxY();
    }

    /** Main thread. */
    public void paint(World world, MinigameArenaSpec arena) {
        VoxelPainter.paint(world, map(arena).voxels());
    }

    /** The plaza and its markers in world coordinates, centred on the arena spawn. */
    public static GreyboxMap map(MinigameArenaSpec arena) {
        int cx = (int) Math.floor(arena.spawnX());
        int cy = (int) Math.floor(arena.spawnY());
        int cz = (int) Math.floor(arena.spawnZ());
        Voxels plan = blueprint();
        Voxels v = new Voxels(plan.minX() + cx, plan.minY() + cy, plan.minZ() + cz,
                plan.maxX() + cx, plan.maxY() + cy, plan.maxZ() + cz);
        for (int y = plan.minY(); y <= plan.maxY(); y++) {
            for (int z = plan.minZ(); z <= plan.maxZ(); z++) {
                for (int x = plan.minX(); x <= plan.maxX(); x++) {
                    if (!plan.isAir(x, y, z)) {
                        v.set(x + cx, y + cy, z + cz, plan.get(x, y, z));
                    }
                }
            }
        }
        List<Marker> markers = new ArrayList<>();
        for (Marker m : markers(plan)) {
            markers.add(new Marker(m.kind(), m.x() + cx, m.y() + cy, m.z() + cz, m.yaw()));
        }
        return new GreyboxMap(ID, "Hot Potato", arena, v, markers);
    }

    private static Voxels blueprint() {
        Voxels v = new Voxels(-SCENERY, LAKE_BED, -SCENERY, SCENERY, SKY, SCENERY);
        for (int x = -SCENERY; x <= SCENERY; x++) {
            for (int z = -SCENERY; z <= SCENERY; z++) {
                int ring = ring(x, z);
                if (ring == STREET || ring == SCENERY) {
                    v.fill(x, LAKE_BED, z, x, FLOOR_Y, z, STONE);
                }
                if (ring <= STREET) {
                    v.set(x, FLOOR_Y, z, paving(x, z));
                } else if (ring < SCENERY) {
                    v.set(x, LAKE_BED, z, "mud");
                    v.set(x, LAKE_BED + 1, z, "water");
                } else {
                    // the far shore: a grass bank under a low hedge
                    v.set(x, FLOOR_Y, z, "grass_block");
                    v.set(x, 0, z, HEDGE);
                }
            }
        }
        houses(v);
        facadeTrim(v);
        v.quarters(0, 0, turn -> {
            gate(turn);
            bridge(turn);
            flights(turn);
            market(turn);
            string(turn);
        });
        fountain(v);
        skyline(v);
        texture(v);
        return v;
    }

    /**
     * Mixes blocks of one tone into the large surfaces. The choice is made in the coordinates of the north side, so
     * the four turned copies of the square keep matching.
     */
    private static void texture(Voxels v) {
        for (int y = v.minY(); y <= v.maxY(); y++) {
            for (int z = v.minZ(); z <= v.maxZ(); z++) {
                for (int x = v.minX(); x <= v.maxX(); x++) {
                    if (v.isAir(x, y, z)) {
                        continue;
                    }
                    int a = x;
                    int b = z;
                    while ((a != 0 || b != 0) && (a < b || a >= -b)) {
                        int turned = a;
                        a = -b;
                        b = turned;
                    }
                    v.set(x, y, z, textured(v.get(x, y, z), a, y, b));
                }
            }
        }
    }

    /** The block to put in place of {@code state}; floors that are played on get the quietest mixes. */
    private static String textured(String state, int x, int y, int z) {
        int bracket = state.indexOf('[');
        String id = state.substring(state.indexOf(':') + 1, bracket < 0 ? state.length() : bracket);
        return switch (id) {
            case TILES -> Texture.mix(x, y, z, 2, TILES, TILES, TILES, "cracked_deepslate_tiles", "deepslate_bricks");
            case TILE_STAIRS -> Texture.mix(x, y, z, 2, TILE_STAIRS, TILE_STAIRS, TILE_STAIRS, "deepslate_brick_stairs")
                    + state.substring(bracket);
            case STONE -> Texture.mix(x, y, z, 3, STONE, STONE, STONE, STONE, "cracked_stone_bricks", "andesite");
            case KERB -> Texture.mix(x, y, z, 3, KERB, KERB, "deepslate_bricks", "cracked_deepslate_bricks");
            case PAVING -> Texture.mix(x, y, z, 3, PAVING, PAVING, PAVING, "packed_mud");
            case PATH -> Texture.mix(x, y, z, 2, PATH, PATH, PATH, PATH, "andesite");
            case VERMILION -> Texture.gradient(x, y, z, 0, SKY, VERMILION, VERMILION, "red_wool");
            case "azalea_leaves" -> Texture.mix(x, y, z, 3, HEDGE, HEDGE, "flowering_azalea_leaves[persistent=true]");
            default -> state;
        };
    }

    /**
     * A pale ring round the fountain and pale lanes out to the bridges over warm brick; stone under the houses and
     * along the street outside, with a darker kerb on the lake.
     */
    private static String paving(int x, int z) {
        if (ring(x, z) == STREET) {
            return KERB;
        }
        if (ring(x, z) > OPEN) {
            return STONE;
        }
        if (x * x + z * z <= JUKE_PATH || Math.min(Math.abs(x), Math.abs(z)) <= 1) {
            return PATH;
        }
        return PAVING;
    }

    /**
     * The round fountain: a dry stage for the spawn, a rim, glowing water and an outer rim, all one block high, so
     * that it can be run round or vaulted. A pavilion on four posts roofs the stage and carries the lantern mast.
     */
    private static void fountain(Voxels v) {
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                int d = x * x + z * z;
                if (d <= STAGE) {
                    v.set(x, FLOOR_Y, z, d == 0 ? "chiseled_quartz_block" : "smooth_quartz");
                } else if (d <= INNER_RIM || d > POOL && d <= OUTER_RIM) {
                    v.fill(x, FLOOR_Y, z, x, 0, z, x == 0 || z == 0 ? "chiseled_quartz_block" : RIM);
                } else if (d <= POOL) {
                    v.set(x, FLOOR_Y, z, "sea_lantern");
                    v.set(x, 0, z, "water");
                }
            }
        }
        v.quarters(0, 0, turn -> {
            turn.fill(0, 1, -2, 0, 4, -2, RED_POST);
            turn.set(0, 1, -2, "chiseled_stone_bricks");
            turn.set(1, 4, -1, HANGING);
            turn.set(3, 4, -3, HANGING);
        });
        // hipped roof: eaves over the water, rising to the mast
        for (int half = 3; half >= 1; half--) {
            int y = 8 - half;
            int level = half;
            v.quarters(0, 0, turn -> {
                for (int x = 1 - level; x < level; x++) {
                    turn.set(x, y, -level, Blocks.stairs(TILE_STAIRS, turn.face(Facing.SOUTH), false));
                }
                turn.set(level, y, -level, TILES);
            });
            v.fill(1 - half, y, 1 - half, half - 1, y, half - 1, TILES);
        }
        v.set(0, 7, 0, GOLD);
        v.fill(0, 8, 0, 0, 10, 0, RED_POST);
        v.set(0, 11, 0, LANTERN);
    }

    /**
     * The ring of shop houses: arcade, gallery and house front under one roof, hipped at the corners and parted by a
     * brick firewall in each half of a side.
     */
    private static void houses(Voxels v) {
        for (int x = -BACK; x <= BACK; x++) {
            for (int z = -BACK; z <= BACK; z++) {
                int ring = ring(x, z);
                if (ring < GALLERY) {
                    continue;
                }
                int along = Math.abs(Math.abs(z) >= Math.abs(x) ? x : z);
                if (along > 3 || ring > RIDGE) {
                    roof(v, x, z, ring, along);
                }
                if (ring <= PLAY && along > 3) {
                    gallery(v, x, z, ring, along);
                } else if (ring == FRONT && along > 3) {
                    front(v, x, z, along);
                } else if (ring == BACK) {
                    back(v, x, z, along);
                }
            }
        }
    }

    private static void roof(Voxels v, int x, int z, int ring, int along) {
        int y = 7 + RIDGE - GALLERY - Math.abs(ring - RIDGE);
        if (along == FIREWALL && ring > GALLERY && ring < BACK) {
            v.set(x, y + 1, z, "deepslate_bricks");
            v.set(x, y + 2, z, Blocks.slab("deepslate_tile_slab", false));
        }
        if (Math.abs(x) == Math.abs(z) || ring == RIDGE) {
            v.set(x, y, z, TILES);
            return;
        }
        Facing out = Math.abs(z) > Math.abs(x) ? (z < 0 ? Facing.NORTH : Facing.SOUTH) : (x < 0 ? Facing.WEST : Facing.EAST);
        v.set(x, y, z, Blocks.stairs(TILE_STAIRS, ring < RIDGE ? out : out.opposite(), false));
    }

    /**
     * Planks at deck height over the arcade and a post every four blocks. The inner edge is open to jump down from,
     * except for a railing where a flight runs alongside, over the slot between flight and gallery.
     */
    private static void gallery(Voxels v, int x, int z, int ring, int along) {
        v.set(x, DECK, z, PLANKS);
        if (ring == GALLERY) {
            // no post next to the gate tower, where it would shut the corner behind it
            if (along % 4 == 0 && along > 4) {
                v.fill(x, 0, z, x, 6, z, POST);
            } else if (along > 8 && along < 12) {
                v.set(x, DECK + 1, z, RAIL);
            }
            if (along % 4 == 2) {
                v.set(x, 6, z, HANGING);
            }
        } else if (ring == GALLERY + 1 && along % 4 == 2) {
            v.set(x, DECK - 1, z, HANGING);
        }
    }

    /** Shop windows behind the arcade, rooms behind the gallery, a post in line with every gallery post. */
    private static void front(Voxels v, int x, int z, int along) {
        if (along % 4 == 0 || along == FRONT) {
            v.fill(x, 0, z, x, 9, z, POST);
            return;
        }
        String light = WINDOWS[along / 4 % WINDOWS.length];
        boolean middle = along % 4 == 2;
        v.fill(x, 0, z, x, 9, z, PLASTER);
        v.set(x, 0, z, TIMBER);
        v.set(x, 1, z, middle ? TIMBER : light);
        v.set(x, 2, z, TIMBER);
        v.set(x, DECK, z, TIMBER);
        v.set(x, 5, z, middle ? TIMBER : light);
        if (middle) {
            v.set(x, 4, z, TIMBER);
        }
        v.set(x, 7, z, TIMBER);
    }

    /** The street side of the houses: stone plinth, boarded foot, a post every four blocks, a window on each floor. */
    private static void back(Voxels v, int x, int z, int along) {
        v.set(x, 0, z, STONE);
        if (along % 4 == 0 || along == BACK) {
            v.fill(x, 1, z, x, 6, z, POST);
            return;
        }
        v.fill(x, 1, z, x, 6, z, PLASTER);
        v.set(x, 1, z, TIMBER);
        v.set(x, DECK, z, TIMBER);
        v.set(x, 6, z, TIMBER);
        if (along % 4 == 2) {
            v.set(x, 2, z, WINDOWS[along / 4 % WINDOWS.length]);
            v.set(x, 5, z, WINDOWS[(along / 4 + 1) % WINDOWS.length]);
        }
    }

    /**
     * Depth for the street side, one cell out from the back walls: a sloped plinth, a tiled pent roof between the
     * floors, the roof's overhanging eaves and open shutters beside every window.
     */
    private static void facadeTrim(Voxels v) {
        int out = BACK + 1;
        for (int x = -out; x <= out; x++) {
            for (int z = -out; z <= out; z++) {
                if (ring(x, z) != out) {
                    continue;
                }
                if (Math.abs(x) == Math.abs(z)) {
                    v.set(x, 0, z, Blocks.slab("stone_brick_slab", false));
                    v.set(x, DECK, z, Blocks.slab("deepslate_tile_slab", false));
                    v.set(x, 6, z, TILES);
                    continue;
                }
                Facing face = Math.abs(z) > Math.abs(x) ? (z < 0 ? Facing.NORTH : Facing.SOUTH) : (x < 0 ? Facing.WEST : Facing.EAST);
                int along = Math.min(Math.abs(x), Math.abs(z));
                v.set(x, 0, z, Blocks.stairs("stone_brick_stairs", face.opposite(), false));
                v.set(x, DECK, z, Blocks.stairs(TILE_STAIRS, face.opposite(), false));
                v.set(x, 6, z, Blocks.stairs(TILE_STAIRS, face.opposite(), false));
                if (along % 2 == 1 && along < BACK - 1) {
                    String shutter = "spruce_trapdoor[facing=" + face.id() + ",half=bottom,open=true]";
                    v.set(x, 2, z, shutter);
                    v.set(x, 5, z, shutter);
                }
            }
        }
    }

    /** A red gate tower in the middle of each side, rising over the roofs to a lantern. */
    private static void gate(Turn turn) {
        turn.fill(-3, 0, -15, 3, 11, -21, PLASTER);
        for (int t : new int[]{-3, 3}) {
            turn.fill(t, 0, -15, t, 11, -15, RED_POST);
            turn.fill(t, 0, -21, t, 11, -21, RED_POST);
        }
        turn.fill(-2, 0, -15, 2, 2, -15, "red_terracotta");
        turn.fill(-1, 0, -15, 1, 1, -15, TIMBER);
        turn.fill(-2, DECK, -15, 2, DECK, -15, TIMBER);
        turn.fill(-2, 4, -15, 2, 6, -15, "red_terracotta");
        turn.fill(-1, 4, -15, 1, 6, -15, "shroomlight");
        turn.fill(-2, 7, -15, 2, 7, -15, TIMBER);
        turn.fill(-1, 9, -15, 1, 9, -15, WINDOWS[0]);
        // the flanks close the arcade and the gallery: framed like the house fronts, with a window on each floor
        for (int t : new int[]{-3, 3}) {
            for (int y : new int[]{0, DECK, 7}) {
                turn.fill(t, y, -16, t, y, -20, TIMBER);
            }
            turn.fill(t, 0, -18, t, 10, -18, POST);
            turn.set(t, 1, -17, WINDOWS[1]);
            turn.set(t, DECK + 2, -17, WINDOWS[1]);
        }
        turn.fill(-3, 9, -17, -3, 9, -19, WINDOWS[0]);
        turn.fill(3, 9, -17, 3, 9, -19, WINDOWS[0]);
        // a timber top plate and brackets that carry the eaves
        turn.fill(-2, 11, -15, 2, 11, -15, TIMBER);
        turn.fill(-3, 11, -16, -3, 11, -20, TIMBER);
        turn.fill(3, 11, -16, 3, 11, -20, TIMBER);
        for (int t : new int[]{-3, 0, 3}) {
            turn.set(t, 11, -14, Blocks.stairs("dark_oak_stairs", turn.face(Facing.NORTH), true));
        }
        for (int d : new int[]{15, 18, 21}) {
            turn.set(-4, 11, -d, Blocks.stairs("dark_oak_stairs", turn.face(Facing.EAST), true));
            turn.set(4, 11, -d, Blocks.stairs("dark_oak_stairs", turn.face(Facing.WEST), true));
        }
        for (int half = 4; half >= 0; half--) {
            int y = 16 - half;
            for (int t = -half; t <= half; t++) {
                for (int d = 18 - half; d <= 18 + half; d++) {
                    boolean side = Math.abs(t) == half;
                    boolean end = Math.abs(d - 18) == half;
                    if (half == 0 || side && end || !side && !end) {
                        turn.set(t, y, -d, TILES);
                    } else if (side) {
                        turn.set(t, y, -d, Blocks.stairs(TILE_STAIRS, turn.face(t < 0 ? Facing.EAST : Facing.WEST), false));
                    } else {
                        turn.set(t, y, -d, Blocks.stairs(TILE_STAIRS, turn.face(d < 18 ? Facing.NORTH : Facing.SOUTH), false));
                    }
                }
            }
        }
        turn.set(0, 17, -18, GOLD);
        turn.set(0, 18, -18, LANTERN);
    }

    /**
     * The bridge across the front of the gate tower and the landings at both ends, at deck height: two blocks to
     * walk on behind a red railing that leaves a gap in the middle to jump down from.
     */
    private static void bridge(Turn turn) {
        turn.fill(-7, DECK, -12, 7, DECK, -14, RED);
        turn.fill(-7, DECK, -15, -4, DECK, -15, RED);
        turn.fill(4, DECK, -15, 7, DECK, -15, RED);
        // the corner between landing, gallery and the top step of the flight
        turn.set(-8, DECK, -15, PLANKS);
        turn.set(8, DECK, -15, PLANKS);
        for (int t : new int[]{-7, -5, 5, 7}) {
            turn.fill(t, 0, -12, t, DECK - 1, -12, RED_POST);
            turn.fill(t, DECK + 1, -12, t, DECK + 2, -12, RED_RAIL);
            turn.set(t, DECK + 3, -12, LANTERN);
        }
        turn.fill(-6, DECK + 1, -12, -2, DECK + 1, -12, RED_RAIL);
        turn.fill(2, DECK + 1, -12, 6, DECK + 1, -12, RED_RAIL);
        turn.set(0, DECK, -14, PAD);
        turn.set(0, DECK - 1, -13, HANGING);
        turn.set(-5, DECK - 1, -14, HANGING);
        turn.set(5, DECK - 1, -14, HANGING);
    }

    /** Two flights per side in front of the house fronts, climbing towards the landings. */
    private static void flights(Turn turn) {
        for (int side : new int[]{-1, 1}) {
            String stair = Blocks.stairs("spruce_stairs", turn.face(side > 0 ? Facing.WEST : Facing.EAST), false);
            for (int step = 0; step <= DECK; step++) {
                int t = side * (11 - step);
                if (step > 0) {
                    turn.fill(t, 0, -13, t, step - 1, -14, PLANKS);
                }
                turn.fill(t, step, -13, t, step, -14, stair);
            }
        }
    }

    /**
     * One quarter of the market, mirrored across its diagonal: two stalls, a cherry tree between two stone lanterns
     * with sake barrels and straw behind it, barrels and lamps, each free on all sides so that it can be run round,
     * and a lantern tower in the corner.
     */
    private static void market(Turn turn) {
        stall(turn, 2, -11, 3, -9, Facing.WEST, "red", "jack_o_lantern[facing=" + turn.face(Facing.WEST).id() + "]");
        stall(turn, 9, -3, 11, -2, Facing.SOUTH, "orange", "melon");
        cherry(turn, 6, -6);
        lamp(turn, 2, -7);
        lamp(turn, 7, -2);
        stoneLantern(turn, 4, -6);
        stoneLantern(turn, 6, -4);
        turn.fill(8, 0, -5, 8, 1, -5, BARREL);
        turn.fill(5, 0, -8, 5, 1, -8, BARREL);
        turn.fill(8, 0, -8, 8, 1, -8, BARREL);
        turn.set(8, 2, -8, LANTERN);
        turn.set(9, 0, -8, Blocks.axis("hay_block", turn.axis('x')));
        turn.set(8, 0, -9, Blocks.axis("hay_block", turn.axis('z')));
        lanternTower(turn, 13, -14);
        // power-up spot on the lane to the bridge
        turn.set(0, FLOOR_Y, -8, PAD);
    }

    /**
     * A market stall, two deep and three long: shelves of barrels at the back, a counter with its wares between two
     * posts at the front, a lantern over the wares and a striped roof. The roof is as high as the deck, so a player
     * on it is no higher than upstairs. {@code front} is the side the counter faces.
     */
    private static void stall(Turn turn, int x0, int z0, int x1, int z1, Facing front, String stripe, String wares) {
        String shelf = "barrel[facing=" + turn.face(front).id() + "]";
        int last = front.dx() != 0 ? z1 - z0 : x1 - x0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean counter = front.dx() != 0 ? x == (front.dx() > 0 ? x1 : x0) : z == (front.dz() > 0 ? z1 : z0);
                int across = front.dx() != 0 ? z - z0 : x - x0;
                boolean post = across == 0 || across == last;
                if (!counter) {
                    turn.fill(x, 0, z, x, 1, z, shelf);
                    turn.set(x, 2, z, stripe + "_wool");
                } else if (post) {
                    turn.set(x, 0, z, PLANKS);
                    turn.fill(x, 1, z, x, 2, z, RAIL);
                } else {
                    turn.set(x, 0, z, PLANKS);
                    turn.set(x, 1, z, wares);
                    turn.set(x, 2, z, HANGING);
                }
                turn.set(x, 3, z, (across % 2 == 0 ? stripe : "white") + "_wool");
            }
        }
    }

    /**
     * A cherry tree in a bed of moss strewn with petals. Branches and crown start four above the ground, clear of
     * every head, and two lanterns hang from the branches. Blossom hangs from the rim of the crown, each block with
     * another over it, so the crown has no step to climb on.
     */
    private static void cherry(Turn turn, int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                turn.set(x + dx, FLOOR_Y, z + dz, "moss_block");
                if (dx != 0 || dz != 0) {
                    Facing facing = Facing.values()[Math.floorMod(dx * 3 + dz, 4)];
                    turn.set(x + dx, 0, z + dz, "pink_petals[facing=" + turn.face(facing).id() + ",flower_amount="
                            + (2 + Math.abs(dx + dz) % 3) + "]");
                }
            }
        }
        turn.fill(x, 0, z, x, 4, z, Blocks.axis(CHERRY_LOG, 'y'));
        // the long branches reach away from the fountain
        turn.fill(x - 1, 4, z, x + 2, 4, z, Blocks.axis(CHERRY_LOG, turn.axis('x')));
        turn.fill(x, 4, z - 2, x, 4, z + 1, Blocks.axis(CHERRY_LOG, turn.axis('z')));
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int d = dx * dx + dz * dz;
                boolean rim = d == 9 || d == 10;
                for (int y = 3; y <= 7; y++) {
                    boolean crown = switch (y) {
                        case 3 -> d == 9;
                        case 4 -> rim || d <= 5 && dx != 0 && dz != 0;
                        case 5 -> d <= 6 || rim;
                        case 6 -> d <= 4;
                        default -> d <= 1;
                    };
                    if (crown) {
                        turn.set(x + dx, y, z + dz, CHERRY_LEAVES);
                    }
                }
            }
        }
        turn.set(x + 2, 3, z, HANGING);
        turn.set(x, 3, z - 2, HANGING);
    }

    /** A red lantern tower in a corner of the plaza: nothing sticks out of its shaft below the glowing lantern room. */
    private static void lanternTower(Turn turn, int x, int z) {
        turn.fill(x, 0, z, x + 1, 0, z + 1, "chiseled_stone_bricks");
        turn.fill(x, 1, z, x + 1, 1, z + 1, STONE);
        turn.fill(x, 2, z, x + 1, 5, z + 1, RED_POST);
        turn.fill(x, 6, z, x + 1, 7, z + 1, "ochre_froglight");
        for (int dx = -1; dx <= 2; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                boolean side = dx == -1 || dx == 2;
                boolean end = dz == -1 || dz == 2;
                if (side && end) {
                    turn.set(x + dx, 8, z + dz, TILES);
                    turn.set(x + dx, 7, z + dz, HANGING);
                } else if (side) {
                    turn.set(x + dx, 8, z + dz, Blocks.stairs(TILE_STAIRS, turn.face(dx < 0 ? Facing.EAST : Facing.WEST), false));
                } else if (end) {
                    turn.set(x + dx, 8, z + dz, Blocks.stairs(TILE_STAIRS, turn.face(dz < 0 ? Facing.SOUTH : Facing.NORTH), false));
                } else {
                    turn.set(x + dx, 8, z + dz, TILES);
                }
            }
        }
        turn.fill(x, 9, z, x + 1, 9, z + 1, TILES);
        turn.fill(x, 10, z, x + 1, 10, z + 1, Blocks.slab("deepslate_tile_slab", false));
    }

    private static void lamp(Turn turn, int x, int z) {
        turn.fill(x, 0, z, x, 1, z, RAIL);
        turn.set(x, 2, z, LANTERN);
    }

    private static void stoneLantern(Turn turn, int x, int z) {
        turn.set(x, 0, z, "chiseled_stone_bricks");
        turn.set(x, 1, z, "stone_brick_wall");
        turn.set(x, 2, z, "shroomlight");
        turn.set(x, 3, z, Blocks.slab("stone_brick_slab", false));
    }

    /** A chain of lanterns from the pavilion mast to the gate tower. */
    private static void string(Turn turn) {
        turn.fill(0, 9, -1, 0, 9, -14, Blocks.axis("iron_chain", turn.axis('z')));
        for (int z = -5; z >= -11; z -= 3) {
            turn.set(0, 8, z, Blocks.axis("iron_chain", 'y'));
            turn.set(0, 7, z, HANGING);
        }
    }

    /**
     * What shows round the square: lamps along the street, lanterns afloat and lily pads on the lake, and a landmark
     * on every side, the only thing that tells the four turned copies of the square apart. Each one stands left of
     * its gate tower as seen from the fountain, so that the tower does not hide it, and rises far enough over the
     * roofs to be seen from the plaza.
     */
    private static void skyline(Voxels v) {
        v.quarters(0, 0, turn -> {
            for (int t = -24; t <= 24; t += 8) {
                lamp(turn, t, -STREET);
            }
            for (int[] raft : RAFTS) {
                turn.set(raft[0], LAKE_BED + 1, raft[1], RAFT);
                turn.set(raft[0], FLOOR_Y, raft[1], LANTERN);
            }
            for (int[] pad : LILY_PADS) {
                turn.set(pad[0], FLOOR_Y, pad[1], "lily_pad");
            }
        });
        pagoda(v, -LANDMARK_LEFT, -LANDMARK_OUT);
        bigCherry(v, LANDMARK_OUT, -LANDMARK_LEFT);
        torii(v, LANDMARK_LEFT, LANDMARK_OUT);
        wheel(v, -LANDMARK_OUT, LANDMARK_LEFT);
    }

    /**
     * A seven-tiered pagoda on a stone footing, framed at the corners, its windows towards the square, under a spire
     * with two gold rings.
     */
    private static void pagoda(Voxels v, int cx, int cz) {
        v.fill(cx - 4, LAKE_BED, cz - 4, cx + 4, 0, cz + 4, STONE);
        int y = 1;
        for (int tier = 0; tier < 7; tier++) {
            int body = 3 - (tier + 1) / 3;
            v.fill(cx - body, y, cz - body, cx + body, y + 2, cz + body, tier % 2 == 0 ? "red_terracotta" : PLASTER);
            for (int dx : new int[]{-body, body}) {
                for (int dz : new int[]{-body, body}) {
                    v.fill(cx + dx, y, cz + dz, cx + dx, y + 2, cz + dz, tier % 2 == 0 ? POST : RED_POST);
                }
            }
            v.fill(cx - 1, y + 1, cz + body, cx + 1, y + 1, cz + body, WINDOWS[0]);
            int eave = body + 2;
            for (int x = cx - eave; x <= cx + eave; x++) {
                for (int z = cz - eave; z <= cz + eave; z++) {
                    int dx = x - cx;
                    int dz = z - cz;
                    boolean edge = Math.max(Math.abs(dx), Math.abs(dz)) == eave;
                    if (!edge) {
                        v.set(x, y + 3, z, TILES);
                    } else if (Math.abs(dx) == Math.abs(dz)) {
                        v.set(x, y + 3, z, TILES);
                        v.set(x, y + 2, z, HANGING);
                    } else {
                        Facing in = Math.abs(dz) > Math.abs(dx) ? (dz < 0 ? Facing.SOUTH : Facing.NORTH) : (dx < 0 ? Facing.EAST : Facing.WEST);
                        v.set(x, y + 3, z, Blocks.stairs(TILE_STAIRS, in, false));
                    }
                }
            }
            y += 4;
        }
        v.fill(cx, y, cz, cx, y + 4, cz, RED_POST);
        v.set(cx, y + 1, cz, GOLD);
        v.set(cx, y + 3, cz, GOLD);
        v.set(cx, y + 5, cz, LANTERN);
    }

    /**
     * An old weeping cherry on an island of moss: buttress roots, lanterns under the branches, a dome of blossom high
     * over the roofs and sixteen strands of it hanging from the rim, their lengths in a fixed rhythm round the tree.
     */
    private static void bigCherry(Voxels v, int cx, int cz) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                int d = dx * dx + dz * dz;
                if (d <= 20) {
                    v.fill(cx + dx, LAKE_BED, cz + dz, cx + dx, FLOOR_Y - 1, cz + dz, "dirt");
                    v.set(cx + dx, FLOOR_Y, cz + dz, "moss_block");
                    if (d > 2 && (dx + 2 * dz) % 3 != 0) {
                        v.set(cx + dx, 0, cz + dz, "pink_petals[facing=" + Facing.values()[Math.floorMod(dx - dz, 4)].id()
                                + ",flower_amount=" + (1 + Math.floorMod(dx * dz, 4)) + "]");
                    }
                }
            }
        }
        String trunk = Blocks.axis(CHERRY_LOG, 'y');
        v.fill(cx, 0, cz, cx, 24, cz, trunk);
        for (Facing f : Facing.values()) {
            v.fill(cx + f.dx(), 0, cz + f.dz(), cx + f.dx(), 5 + 2 * f.ordinal(), cz + f.dz(), trunk);
            String branch = Blocks.axis(CHERRY_LOG, f.dx() != 0 ? 'x' : 'z');
            for (int i = 2; i <= 5; i++) {
                v.set(cx + f.dx() * i, 19 + i / 2, cz + f.dz() * i, branch);
            }
            v.set(cx + f.dx() * 4, 20, cz + f.dz() * 4, HANGING);
        }
        // the crown stays clear of the houses, whose look the quarter turns share
        int[] strands = {8, 6, 7, 5};
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                int d = dx * dx + dz * dz;
                if (d > 36) {
                    continue;
                }
                for (int dy = 0; dy <= 8; dy++) {
                    if (64 * d + 36 * dy * dy <= 2304) {
                        blossom(v, cx + dx, 22 + dy, cz + dz);
                    }
                }
                if (d > 9) {
                    blossom(v, cx + dx, 21, cz + dz);
                }
                int step = (int) Math.round(Math.atan2(dz, dx) / (2 * Math.PI) * 32);
                if (d > 25 && step % 2 == 0) {
                    for (int y = 21 - strands[Math.floorMod(step / 2, strands.length)]; y <= 20; y++) {
                        blossom(v, cx + dx, y, cz + dz);
                    }
                }
            }
        }
    }

    /** Leaves where nothing else is, so branches and lanterns keep their place. */
    private static void blossom(Voxels v, int x, int y, int z) {
        if (v.isAir(x, y, z)) {
            v.set(x, y, z, CHERRY_LEAVES);
        }
    }

    /** A vermilion torii on two by two posts with black feet in the lake, its lintels high over the roofs. */
    private static void torii(Voxels v, int cx, int cz) {
        for (int side : new int[]{-9, -8, 8, 9}) {
            v.fill(cx + side, LAKE_BED + 1, cz, cx + side, FLOOR_Y, cz + 1, "chiseled_stone_bricks");
            v.fill(cx + side, 0, cz, cx + side, 29, cz + 1, VERMILION);
            v.fill(cx + side, 0, cz, cx + side, 2, cz + 1, "polished_blackstone");
        }
        v.fill(cx - 11, 24, cz, cx + 11, 24, cz + 1, VERMILION);
        v.fill(cx, 25, cz, cx, 28, cz + 1, VERMILION);
        v.fill(cx, 26, cz, cx, 26, cz + 1, "gilded_blackstone");
        v.fill(cx - 11, 29, cz, cx + 11, 29, cz + 1, VERMILION);
        v.fill(cx - 13, 30, cz, cx + 13, 30, cz + 1, TILES);
        v.fill(cx - 14, 31, cz, cx - 12, 31, cz + 1, TILES);
        v.fill(cx + 12, 31, cz, cx + 14, 31, cz + 1, TILES);
    }

    /** A Ferris wheel on a stone pier in the lake, turning towards the square. */
    private static void wheel(Voxels v, int cx, int cz) {
        int hub = 20;
        int radius = 13;
        v.fill(cx - 2, LAKE_BED, cz - 11, cx + 2, FLOOR_Y, cz + 11, STONE);
        for (int side : new int[]{-1, 1}) {
            v.line(cx + side, 0, cz - 10, cx + side, hub, cz, "light_gray_concrete");
            v.line(cx + side, 0, cz + 10, cx + side, hub, cz, "light_gray_concrete");
        }
        v.fill(cx - 1, hub, cz, cx + 1, hub, cz, "iron_block");
        int inner = (2 * radius - 1) * (2 * radius - 1);
        int outer = (2 * radius + 1) * (2 * radius + 1);
        for (int dy = -radius - 1; dy <= radius + 1; dy++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                int d = 4 * (dy * dy + dz * dz);
                if (d > inner && d <= outer) {
                    v.set(cx, hub + dy, cz + dz, "white_concrete");
                }
            }
        }
        String[] cabins = {"red", "orange", "yellow", "lime", "light_blue", "magenta", "pink", "purple"};
        int[][] spokes = {{radius, 0}, {9, 9}, {0, radius}, {-9, 9}, {-radius, 0}, {-9, -9}, {0, -radius}, {9, -9}};
        for (int i = 0; i < spokes.length; i++) {
            int dy = spokes[i][0];
            int dz = spokes[i][1];
            v.line(cx, hub, cz, cx, hub + dy, cz + dz, "light_gray_concrete");
            int sy = Integer.signum(dy);
            int sz = Integer.signum(dz);
            v.set(cx, hub + dy + sy, cz + dz + sz, cabins[i] + "_concrete");
        }
        v.set(cx, hub, cz, "shroomlight");
    }

    /** Four of every kind, listed spot by spot, so that consecutive players start on different sides. */
    private static List<Marker> markers(Voxels v) {
        List<Marker> markers = new ArrayList<>();
        for (int[] spot : SPAWNS) {
            double x = spot[0] + 0.5;
            double z = spot[1] + 0.5;
            float yaw = (float) Math.toDegrees(Math.atan2(spot[0], -spot[1]));
            v.quarters(0, 0, turn -> markers.add(turn.marker("spawn", x, 0, z, yaw)));
        }
        v.quarters(0, 0, turn -> markers.add(turn.marker("pickup", 0.5, 0, -7.5, 0.0f)));
        v.quarters(0, 0, turn -> markers.add(turn.marker("pickup", 0.5, DECK + 1, -13.5, 0.0f)));
        markers.add(new Marker("center", 0.5, 0, 0.5, 0.0f));
        return markers;
    }

    private static int ring(int x, int z) {
        return Math.max(Math.abs(x), Math.abs(z));
    }
}
