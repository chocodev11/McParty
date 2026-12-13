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
 * Greybox Hot Potato arena baked into the template by {@code /partyadmin hotpotato generate}: a lantern festival on
 * an island town. The field is 61 blocks across and open, with a flat medallion in the middle where everybody
 * starts. Each quarter holds four props to juke round, a parasol mast, a tree, a showpiece and something low to hop
 * over, always on the same cells but with a theme of its own, and never less than five blocks apart. A deck at +4
 * runs round the field as one loop: over the arcade of the shop houses, and as a red bridge over the water gate in
 * the middle of every side. Eight flights lead straight up to it from the field and its inner edge is open, so it can
 * be left anywhere. Through the water gates one sees the lake with a landmark on every side: a pagoda, a weeping
 * cherry, a torii and a Ferris wheel. The blueprint is drawn around the spawn column with 0 the walking level;
 * {@link #map} moves it onto the configured spawn.
 */
public final class HotPotatoPlaza {

    static final String ID = "hot_potato";

    /** The open field runs from -FIELD to FIELD on both axes around the spawn column: 61 blocks. */
    private static final int FIELD = 30;
    /** Rings (Chebyshev distance from the spawn column) of the deck over the arcade: six blocks wide. */
    private static final int DECK_IN = FIELD + 1;
    private static final int DECK_OUT = FIELD + 6;
    /** Ring of the house fronts and of the rail on the water; behind it lie the lit rooms and the lake. */
    private static final int FRONT = DECK_OUT + 1;
    private static final int BACK = 45;
    private static final int QUAY = 47;
    /** The corners of the field are cut by the deck, those of the town by the lake: |x| + |z| from here on. */
    private static final int DECK_CUT = 56;
    private static final int TOWN_CUT = 87;

    private static final int FLOOR_Y = -1;
    private static final int LAKE_BED = -2;
    /** Row of the deck's planks: players stand on it at +4, and one higher on the crown of a bridge. */
    private static final int DECK = 3;
    /** Rows the arena box must leave free over the field: eight above a player on a bridge. */
    private static final int AIR_TOP = DECK + 10;

    /** Half the width of the water gate in the middle of each side, and the towers and flights beside it. */
    private static final int GATE = 8;
    private static final int TOWER = 12;
    private static final int MEDALLION = 9;
    /** Inner radius of the round track. */
    private static final double TRACK = 22.5;

    /** The blueprint reaches from -EDGE to EDGE on both axes and from the lake bed up to SKY. */
    private static final int EDGE = 73;
    private static final int SKY = 44;
    private static final int LANDMARK_OUT = 54;
    /** Row of the chains that carry the paper lanterns. */
    private static final int STRING = 13;

    /** Cells of the starts and of the lanterns afloat on one side, x and z from the spawn column. */
    private static final int[][] SPAWNS = {{1, -11}, {9, -7}, {5, -10}, {11, -3}};
    private static final int[][] RAFTS = {
            {-4, -42}, {5, -44}, {-11, -50}, {12, -53}, {-14, -57}, {20, -51}, {-24, -53}, {31, -50}, {37, -47}};

    private static final String PAVING = "mud_bricks";
    private static final String STONE = "stone_bricks";
    private static final String KERB = "polished_deepslate";
    private static final String MOSS = "moss_block";
    private static final String PLASTER = "calcite";
    private static final String TIMBER = "dark_oak_planks";
    private static final String POST = "stripped_dark_oak_log[axis=y]";
    private static final String LATTICE = "dark_oak_fence";
    private static final String PLANKS = "spruce_planks";
    private static final String RED = "mangrove_planks";
    private static final String RED_POST = "stripped_mangrove_log[axis=y]";
    private static final String TILES = "deepslate_tiles";
    private static final String TILE_STAIRS = "deepslate_tile_stairs";
    private static final String COPPER = "oxidized_cut_copper";
    private static final String COPPER_STAIRS = "oxidized_cut_copper_stairs";
    private static final String VERMILION = "red_concrete";
    private static final String CHERRY_LEAVES = "cherry_leaves[persistent=true]";
    private static final String AZALEA_LEAVES = "azalea_leaves[persistent=true]";
    private static final String PINE_LEAVES = "spruce_leaves[persistent=true]";
    private static final String GOLD = "gold_block";
    private static final String WARM = "ochre_froglight";
    private static final String LANTERN = "lantern";
    private static final String HANGING = Blocks.hanging(LANTERN);

    /** A shop house on one side: its first and last column, the row of its eaves, the turn of its roof, its walls. */
    private record House(int from, int to, int eaves, boolean gable, String wall, String cloth) {
    }

    /** The houses of the four sides, north, east, south, west, each between the towers and the corners. */
    private static final House[][] HOUSES = {
            {new House(-36, -27, 8, true, PLASTER, "red"), new House(-26, -16, 8, false, "mud_bricks", "orange"),
                    new House(16, 23, 10, false, PLASTER, "light_blue"), new House(24, 36, 8, false, PLANKS, "white")},
            {new House(-36, -24, 8, false, PLASTER, "orange"), new House(-23, -16, 10, true, "red_terracotta", "white"),
                    new House(16, 26, 8, true, PLASTER, "red"), new House(27, 36, 9, false, "mud_bricks", "yellow")},
            {new House(-36, -28, 10, false, "red_terracotta", "white"), new House(-27, -16, 8, false, PLASTER, "pink"),
                    new House(16, 25, 8, true, PLANKS, "orange"), new House(26, 36, 9, false, PLASTER, "red")},
            {new House(-36, -25, 9, false, PLASTER, "light_blue"), new House(-24, -16, 8, true, "mud_bricks", "red"),
                    new House(16, 24, 9, false, PLASTER, "yellow"), new House(25, 36, 8, true, "red_terracotta", "white")},
    };

    /** The field, the deck and the house fronts must sit inside the arena box; roofs and scenery may reach past it. */
    public static boolean fits(MinigameArenaSpec arena) {
        int centerX = (int) Math.floor(arena.spawnX());
        int centerZ = (int) Math.floor(arena.spawnZ());
        int walkY = (int) Math.floor(arena.spawnY());
        return centerX - FRONT >= arena.minX() && centerX + FRONT <= arena.maxX()
                && centerZ - FRONT >= arena.minZ() && centerZ + FRONT <= arena.maxZ()
                && walkY + FLOOR_Y >= arena.minY() && walkY + AIR_TOP <= arena.maxY();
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
        plan.forEach((x, y, z, state) -> v.set(x + cx, y + cy, z + cz, state));
        List<Marker> markers = new ArrayList<>();
        for (Marker m : markers(plan)) {
            markers.add(new Marker(m.kind(), m.x() + cx, m.y() + cy, m.z() + cz, m.yaw()));
        }
        return new GreyboxMap(ID, "Hot Potato", arena, v, markers);
    }

    private static Voxels blueprint() {
        Voxels v = new Voxels(-EDGE, LAKE_BED, -EDGE, EDGE, SKY, EDGE);
        land(v);
        deck(v);
        v.quarters(0, 0, turn -> {
            House[] houses = HOUSES[turn.quarters()];
            for (House house : houses) {
                house(turn, house);
            }
            bridge(turn);
            for (int side : new int[]{-1, 1}) {
                flight(turn, side * TOWER);
                stall(turn, side * 22, houses[side < 0 ? 1 : 2].cloth(), turn.quarters() + side + 1);
                tower(v, turn.x(side * TOWER, -40), turn.z(side * TOWER, -40), new int[]{3, 2}, 1, COPPER, COPPER_STAIRS);
            }
            tower(v, turn.x(41, -41), turn.z(41, -41), new int[]{4, 3}, 1, TILES, TILE_STAIRS);
            props(v, turn);
            string(turn, TOWER, -DECK_OUT, 0, 1, DECK_OUT - TOWER);
            string(turn, TOWER, -TOWER, 1, 0, DECK_OUT - TOWER);
            string(turn, -TOWER, -TOWER, 1, 0, 2 * TOWER);
        });
        islet(v, 0, -LANDMARK_OUT, 8);
        tower(v, 0, -LANDMARK_OUT, new int[]{4, 3, 3, 2, 2}, 2, COPPER, COPPER_STAIRS);
        islet(v, LANDMARK_OUT, 0, 7);
        weepingCherry(v, LANDMARK_OUT, 0);
        torii(v, 0, LANDMARK_OUT - 4);
        wheel(v, -LANDMARK_OUT, 0);
        lakeAndHills(v);
        plants(v);
        texture(v);
        return v;
    }

    // ---- ground ----

    private static void land(Voxels v) {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                int ring = ring(x, z);
                int along = along(x, z);
                // distance in a metric between circle and square, so that the lake runs round the town evenly
                double out = Math.pow(Math.pow(x, 4) + Math.pow(z, 4), 0.25);
                double shore = 60 + 4 * Texture.noise(x, 0, z, 9);
                double end = 70 + 3 * Texture.noise(x, 5, z, 7);
                if (ring < FRONT || ring <= QUAY && along > GATE && ring + along <= TOWN_CUT) {
                    v.set(x, FLOOR_Y, z, paving(x, z));
                } else if (out < shore) {
                    v.set(x, LAKE_BED, z, "mud");
                    v.set(x, FLOOR_Y, z, "water");
                } else if (out < end) {
                    // hills behind the lake, highest halfway to the rim of the map
                    double rise = Math.sin(Math.PI * (out - shore) / (end - shore));
                    int top = (int) Math.round(rise * (2 + 8 * Texture.noise(x, 9, z, 13))) - 1;
                    v.fill(x, LAKE_BED, z, x, top, z, MOSS);
                }
            }
        }
    }

    /**
     * A round track runs past all the props, pale lanes lead from the medallion to the bridges, and the four fields
     * between them carry the floor of their quarter: moss, raked sand, a wooden stage and straw mats.
     */
    private static String paving(int x, int z) {
        int ring = ring(x, z);
        int along = along(x, z);
        double r = Math.sqrt(x * x + z * z);
        if (ring > FIELD) {
            return ring == QUAY || ring == DECK_IN ? KERB : STONE;
        }
        if (r < MEDALLION + 1.5) {
            return medallion(x, z, r);
        }
        if (r >= TRACK && r < TRACK + 4.5) {
            return PAVING;
        }
        if (along <= 3) {
            return along == 0 ? "smooth_stone" : along < 3 ? "polished_andesite" : ring % 5 == 4 ? WARM : KERB;
        }
        if (r >= TRACK - 1 && r < TRACK + 5.5) {
            return KERB;
        }
        if (r > TRACK) {
            boolean bed = Math.hypot(Math.abs(x) - 20.5, Math.abs(z) - 20.5) < 5 + 4 * Texture.noise(x, 2, z, 4);
            return bed ? MOSS : STONE;
        }
        if (z < 0) {
            return x > 0 ? MOSS : Math.floorMod(x, 4) == 0 || Math.floorMod(z, 6) == 0 ? "bamboo_planks" : "bamboo_mosaic";
        }
        if (x < 0) {
            return PLANKS;
        }
        // furrows raked round the rocks and straight everywhere else
        double rocks = Math.hypot(x - 20, z - 6);
        boolean furrow = rocks < 6 ? (int) Math.round(rocks) % 2 == 0 : Math.floorMod(x + z, 3) == 0;
        return furrow ? "end_stone" : "smooth_sandstone";
    }

    /** An inlaid flower of two times eight petals round a glowing heart, flush with the floor. */
    private static String medallion(int x, int z, double r) {
        if (r >= MEDALLION + 0.5) {
            return KERB;
        }
        if (r < 1.5) {
            return x == 0 && z == 0 ? GOLD : WARM;
        }
        double angle = 4 * Math.atan2(z, x);
        if (r <= 2.6 + 2.2 * Math.abs(Math.sin(angle))) {
            return "orange_terracotta";
        }
        return r <= 5.2 + 3.6 * Math.abs(Math.cos(angle)) ? "red_terracotta" : "smooth_sandstone";
    }

    // ---- deck ----

    /** Planks over the arcade and across the corners of the field; a few glowing tiles light both levels. */
    private static void deck(Voxels v) {
        for (int x = -DECK_OUT; x <= DECK_OUT; x++) {
            for (int z = -DECK_OUT; z <= DECK_OUT; z++) {
                int ring = ring(x, z);
                int along = along(x, z);
                boolean corner = ring < DECK_IN;
                if (corner && ring + along < DECK_CUT || along <= GATE) {
                    continue;
                }
                boolean edge = ring == DECK_IN && ring + along < DECK_CUT + 2 || corner && ring + along == DECK_CUT;
                v.set(x, DECK, z, edge ? RED : ring == 34 && along % 6 == 0 ? WARM : along % 6 == 3 ? TIMBER : PLANKS);
                // posts under the edge only: the flights carry it between 10 and 14
                if (ring == DECK_IN && (along == 9 || along == 22) || ring == FIELD && along == FIELD) {
                    v.fill(x, 0, z, x, DECK - 1, z, POST);
                }
            }
        }
        v.quarters(0, 0, turn -> {
            // benches and shrubs against the houses leave five blocks of the deck free
            for (int x : new int[]{-30, -19, 20, 31}) {
                turn.fill(x - 1, DECK + 1, -DECK_OUT, x + 1, DECK + 1, -DECK_OUT,
                        Blocks.stairs("spruce_stairs", turn.face(Facing.NORTH), false));
                turn.set(x, DECK + 1, -DECK_OUT, MOSS);
                turn.set(x, DECK + 2, -DECK_OUT, "flowering_azalea");
            }
            // a bed of azaleas rounds off the far corner of the arcade
            turn.fill(DECK_OUT - 1, 0, -DECK_OUT, DECK_OUT, 0, 1 - DECK_OUT, MOSS);
            turn.fill(DECK_OUT - 1, 1, -DECK_OUT, DECK_OUT, 2, 1 - DECK_OUT, AZALEA_LEAVES);
        });
    }

    /**
     * The red bridge over the water gate: it rises half a block and another half to its crown. The rail on the lake
     * side goes on as invisible barriers, down to the rail of chains on the water, so that nobody ends in the lake.
     */
    private static void bridge(Turn turn) {
        for (int x = -GATE; x <= GATE; x++) {
            int out = Math.abs(x);
            int top = out <= 4 ? DECK + 1 : DECK;
            turn.fill(x, top, -DECK_OUT, x, top, -DECK_IN, RED);
            if (out == 5 || out == 6) {
                turn.fill(x, DECK + 1, -DECK_OUT, x, DECK + 1, -DECK_IN, Blocks.slab("mangrove_slab", false));
            }
            turn.fill(x, 1, -FRONT, x, AIR_TOP, -FRONT, "barrier");
            if (out % 4 == 0) {
                turn.set(x, top + 1, -DECK_OUT, RED_POST);
                turn.set(x, top + 2, -DECK_OUT, LANTERN);
                turn.set(x, 0, -FRONT, "chiseled_stone_bricks");
                turn.set(x, 1, -FRONT, LANTERN);
            } else {
                turn.set(x, top + 1, -DECK_OUT, "mangrove_fence");
                turn.set(x, 0, -FRONT, Blocks.axis("iron_chain", turn.axis('x')));
            }
        }
        for (int z : new int[]{-DECK_OUT, -DECK_IN}) {
            turn.set(-4, DECK, z, Blocks.stairs("mangrove_stairs", turn.face(Facing.WEST), true));
            turn.set(4, DECK, z, Blocks.stairs("mangrove_stairs", turn.face(Facing.EAST), true));
        }
    }

    /** Five wide and straight up from the field, so that a sprint carries on over the steps. */
    private static void flight(Turn turn, int x) {
        for (int step = 0; step <= DECK; step++) {
            int z = DECK - FIELD - step;
            turn.fill(x - 2, 0, z, x + 2, step, z, STONE);
            turn.fill(x - 2, step, z, x + 2, step, z, Blocks.stairs("stone_brick_stairs", turn.face(Facing.NORTH), false));
            turn.fill(x - 1, step, z, x + 1, step, z, Blocks.stairs("mangrove_stairs", turn.face(Facing.NORTH), false));
        }
    }

    /** A stall with its back to the arcade: a counter with wares under a striped roof level with the deck. */
    private static void stall(Turn turn, int x, String cloth, int kind) {
        String wares = List.of("melon", "jack_o_lantern[facing=" + turn.face(Facing.SOUTH).id() + "]", "hay_block",
                "dried_kelp_block", "pumpkin", "honeycomb_block").get(kind);
        int front = 1 - FIELD;
        turn.fill(x - 2, 0, -FIELD, x + 2, 2, -FIELD, TIMBER);
        turn.fill(x - 2, 0, front, x + 2, 0, front, PLANKS);
        turn.fill(x - 1, 1, front, x + 1, 1, front, wares);
        turn.set(x, 1, front, LANTERN);
        for (int i = -2; i <= 2; i++) {
            String stripe = i % 2 == 0 ? cloth : cloth.equals("white") ? "red" : "white";
            turn.fill(x + i, DECK, -FIELD, x + i, DECK, front, stripe + "_wool");
            if (Math.abs(i) == 2) {
                turn.fill(x + i, 1, front, x + i, 2, front, LATTICE);
            }
        }
    }

    // ---- town ----

    /**
     * A house on the north side: a front of posts and beams with its rooms set one block back, shops behind the
     * arcade and windows behind the deck, under a roof whose ridge runs along the side or, as a gable, out of it.
     */
    private static void house(Turn turn, House h) {
        int from = h.from();
        int to = h.to();
        int eaves = h.eaves();
        turn.fill(from, 0, -FRONT - 1, to, eaves + 1, -FRONT - 1, h.wall());
        turn.fill(from, 0, -BACK, to, eaves, -BACK, h.wall());
        turn.fill(from, 0, -FRONT - 1, from, eaves, -BACK, h.wall());
        turn.fill(to, 0, -FRONT - 1, to, eaves, -BACK, h.wall());
        turn.fill(from, eaves - 1, -FRONT, to, eaves + 1, -FRONT, h.wall());
        for (int y : new int[]{DECK, 7, eaves - 1}) {
            turn.fill(from, y, -FRONT, to, y, -FRONT, TIMBER);
            turn.fill(from, y, -BACK, to, y, -BACK, TIMBER);
        }
        int bays = Math.round((to - from) / 4.0f);
        for (int bay = 0; bay < bays; bay++) {
            int a = from + bay * (to - from) / bays;
            int b = from + (bay + 1) * (to - from) / bays;
            int kind = Math.floorMod(from + bay * 2 + eaves, 3);
            bay(turn, a + 1, b - 1, 0, kind, h);
            bay(turn, a + 1, b - 1, DECK + 1, (kind + bay + 1) % 3, h);
            for (int x : new int[]{a, b}) {
                turn.fill(x, 0, -FRONT, x, eaves, -FRONT, POST);
                turn.fill(x, 0, -BACK, x, eaves, -BACK, POST);
            }
            turn.set((a + b) / 2, 5, -BACK, WARM);
        }
        if (h.gable()) {
            gableRoof(turn, h);
        } else {
            longRoof(turn, h);
        }
    }

    /** What fills the front between two posts on the storey from {@code row} up; none of it is a nook to hide in. */
    private static void bay(Turn turn, int a, int b, int row, int kind, House h) {
        turn.fill(a, row, -FRONT, b, row, -FRONT, kind == 1 ? PLANKS : TIMBER);
        if (kind == 0) {
            // paper window behind a lattice
            turn.fill(a, row + 1, -FRONT, b, row + 2, -FRONT, LATTICE);
            turn.fill(a, row + 1, -FRONT - 1, b, row + 2, -FRONT - 1, WARM);
        } else if (kind == 1) {
            // lit counter under a short curtain
            turn.fill(a, row + 1, -FRONT - 1, b, row + 1, -FRONT - 1, "shroomlight");
            turn.fill(a, row + 2, -FRONT, b, row + 2, -FRONT, h.cloth() + "_wool");
            turn.set(a, row + 1, -FRONT, "potted_bamboo");
        } else {
            // sliding door below a lamp
            int door = (a + b) / 2;
            turn.fill(a, row, -FRONT, b, row + 2, -FRONT, h.wall());
            turn.fill(door, row, -FRONT, door, row + 1, -FRONT, "bamboo_planks");
            turn.set(door, row + 2, -FRONT, "shroomlight");
        }
    }

    private static void longRoof(Turn turn, House h) {
        int ridge = (FRONT + BACK) / 2;
        int top = h.eaves() + ridge - FRONT + 2;
        for (int out = FRONT - 2; out <= BACK + 2; out++) {
            int y = top - Math.abs(out - ridge);
            turn.fill(h.from(), y, -out, h.to(), y, -out, out == ridge ? TILES
                    : Blocks.stairs(TILE_STAIRS, turn.face(out < ridge ? Facing.NORTH : Facing.SOUTH), false));
            if (out > FRONT && out < BACK) {
                turn.fill(h.from(), h.eaves(), -out, h.from(), y - 1, -out, h.wall());
                turn.fill(h.to(), h.eaves(), -out, h.to(), y - 1, -out, h.wall());
            }
        }
        turn.fill(h.from(), top + 1, -ridge, h.to(), top + 1, -ridge, Blocks.slab("deepslate_tile_slab", false));
        for (int x = h.from() + 1; x < h.to(); x += 3) {
            turn.set(x, h.eaves() - 1, 2 - FRONT, HANGING);
        }
    }

    private static void gableRoof(Turn turn, House h) {
        int from = h.from() - 1;
        int to = h.to() + 1;
        for (int x = from; x <= to; x++) {
            int in = Math.min(x - from, to - x);
            int y = h.eaves() + in;
            turn.fill(x, y, 2 - FRONT, x, y, -BACK - 1, 2 * x == from + to ? TILES
                    : Blocks.stairs(TILE_STAIRS, turn.face(2 * x < from + to ? Facing.EAST : Facing.WEST), false));
            if (in > 0) {
                turn.fill(x, h.eaves(), -FRONT, x, y - 1, -FRONT, in > 2 ? h.wall() : TIMBER);
                turn.fill(x, h.eaves(), -BACK, x, y - 1, -BACK, h.wall());
            }
        }
        turn.fill(Math.floorDiv(from + to, 2), h.eaves() + 1, -FRONT, Math.ceilDiv(from + to, 2), h.eaves() + 2, -FRONT, WARM);
    }

    /**
     * A tower of square tiers, each {@code halves[i]} blocks to every side of the middle and one storey high, the
     * lowest two, with a skirt of roof over every tier and a lantern on the last.
     */
    private static void tower(Voxels v, int cx, int cz, int[] halves, int overhang, String roof, String roofStairs) {
        int y = 0;
        for (int i = 0; i < halves.length; i++) {
            boolean last = i == halves.length - 1;
            int half = halves[i];
            int next = last ? 0 : halves[i + 1];
            int eave = half + overhang + (last ? 1 : 0);
            int floor = y;
            int top = y + (i == 0 ? 7 : 3);
            v.quarters(2 * cx, 2 * cz, turn -> {
                int z = cz - half;
                int window = half - 2;
                // up to the corner post that the next quarter turn draws
                turn.fill(cx - half, floor, z, cx + half - 1, top, z, PLASTER);
                for (int row = floor; row <= top; row += 4) {
                    turn.fill(cx - half, row, z, cx + half - 1, row, z, RED);
                    turn.fill(cx - half, row + 3, z, cx + half - 1, row + 3, z, TIMBER);
                    turn.fill(cx - window, row + 1, z, cx + window, row + 2, z, LATTICE);
                    turn.fill(cx - window, row + 1, z + 1, cx + window, row + 2, z + 1, WARM);
                }
                turn.fill(cx - half, floor, z, cx - half, top, z, RED_POST);
                for (int out = eave; out > next; out--) {
                    int row = top + 1 + eave - out;
                    turn.fill(cx - out + 1, row, cz - out, cx + out - 1, row, cz - out,
                            Blocks.stairs(roofStairs, turn.face(Facing.SOUTH), false));
                    turn.fill(cx - out + 1, row, cz - out + 1, cx + out - 1, row, cz - out + 1, roof);
                    turn.set(cx - out, row, cz - out, roof);
                }
            });
            y = top + 1 + eave - next;
        }
        v.set(cx, y, cz, GOLD);
        v.set(cx, y + 1, cz, LANTERN);
    }

    // ---- field ----

    /**
     * The four props of a quarter: a mast, a tree by the corner of the deck, a showpiece taller than a player to run
     * round and something low to hop over. They cover the same cells in every quarter, so no corner of the field is
     * better than another.
     */
    private static void props(Voxels v, Turn turn) {
        mast(turn, TOWER, -TOWER, List.of("red", "light_blue", "orange", "pink").get(turn.quarters()));
        turn.fill(19, 0, -21, 22, 0, -20, "mossy_stone_bricks");
        turn.fill(20, 0, -22, 21, 0, -19, "mossy_stone_bricks");
        switch (turn.quarters()) {
            case 0 -> {
                tree(v, turn, "cherry_log", CHERRY_LEAVES, 5.2, 2.8);
                paperLantern(turn, 20, -6);
                square(turn, 6, 0, -20, 0, RED);
                square(turn, 6, 1, -20, 1, "red_carpet");
                turn.set(6, 1, -20, LANTERN);
            }
            case 1 -> {
                tree(v, turn, "spruce_log", PINE_LEAVES, 3.6, 1.3);
                stoneLantern(turn, 20, -6);
                square(turn, 6, 0, -20, 0, "andesite");
                turn.fill(6, 1, -20, 7, 1, -20, "andesite");
                turn.set(5, 1, -19, Blocks.slab("andesite_slab", false));
            }
            case 2 -> {
                tree(v, turn, "oak_log", AZALEA_LEAVES, 5.0, 2.6);
                drum(turn, 20, -6);
                square(turn, 6, 0, -20, 0, RED);
                square(turn, 6, 1, -20, 1, "white_carpet");
                turn.set(6, 1, -20, "black_carpet");
            }
            default -> {
                tree(v, turn, "cherry_log", CHERRY_LEAVES, 5.2, 2.8);
                barrels(turn, 20, -6);
                square(turn, 6, 0, -20, 0, "hay_block");
                turn.fill(5, 0, -21, 5, 0, -20, "melon");
                turn.set(7, 0, -19, "pumpkin");
            }
        }
    }

    /** A red mast on a step under a paper parasol, high enough to run and jump below. */
    private static void mast(Turn turn, int x, int z, String color) {
        square(turn, x, 0, z, 0, "chiseled_stone_bricks");
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r < 5.5) {
                    boolean band = r >= 2.6 && r < 3.6 || r >= 4.7;
                    turn.set(x + dx, STRING - 1 - (int) Math.round(r / 2.2), z + dz, (band ? "white" : color) + "_wool");
                }
            }
        }
        turn.fill(x, 0, z, x, STRING + 1, z, RED_POST);
        turn.set(x, STRING + 2, z, GOLD);
        for (int d : new int[]{-2, 2}) {
            turn.set(x + d, STRING - 3, z, HANGING);
            turn.set(x, STRING - 3, z + d, HANGING);
        }
    }

    /** A level chain of {@code length} blocks with paper lanterns under it, whose drops follow a sagging line. */
    private static void string(Turn turn, int x0, int z0, int dx, int dz, int length) {
        String[] lights = {HANGING, WARM, HANGING, "shroomlight", HANGING, "pearlescent_froglight"};
        for (int i = 1; i < length; i++) {
            int x = x0 + i * dx;
            int z = z0 + i * dz;
            turn.set(x, STRING, z, Blocks.axis("iron_chain", turn.axis(dx != 0 ? 'x' : 'z')));
            // none inside the parasols at the ends
            if (i % 3 == 0 && i >= 6 && i <= length - 6) {
                int low = STRING - 1 - Math.round(12.0f * i * (length - i) / (length * length));
                turn.fill(x, low, z, x, STRING - 1, z, Blocks.axis("iron_chain", 'y'));
                turn.set(x, low, z, lights[i / 3 % lights.length]);
            }
        }
    }

    /** A tree on a trunk two by two whose crown starts six above the floor. Flat crowns grow in separate pads. */
    private static void tree(Voxels v, Turn turn, String log, String leaves, double spread, double depth) {
        turn.fill(20, 0, -21, 21, 7, -20, Blocks.axis(log, 'y'));
        turn.fill(20, 8, -21, 20, 11, -21, Blocks.axis(log, 'y'));
        turn.fill(22, 7, -20, 23, 7, -20, Blocks.axis(log, turn.axis('x')));
        turn.fill(18, 8, -21, 19, 8, -21, Blocks.axis(log, turn.axis('x')));
        turn.fill(20, 9, -23, 20, 9, -22, Blocks.axis(log, turn.axis('z')));
        for (int[] clump : new int[][]{{20, 9, -21}, {24, 8, -19}, {17, 10, -21}, {21, 11, -24}, {20, 13, -20}}) {
            boolean middle = clump[1] == 9 && depth > 2;
            crown(v, turn.x(clump[0], clump[2]), clump[1], turn.z(clump[0], clump[2]),
                    middle ? spread : spread - 1.3, middle ? depth : depth - 0.2, leaves);
        }
    }

    /** A clump of leaves with a ragged edge, put only where nothing else is. */
    private static void crown(Voxels v, int cx, int cy, int cz, double radius, double depth, String leaves) {
        int r = (int) Math.ceil(radius);
        int d = (int) Math.ceil(depth);
        for (int y = cy - d; y <= cy + d; y++) {
            for (int z = cz - r; z <= cz + r; z++) {
                for (int x = cx - r; x <= cx + r; x++) {
                    double out = ((x - cx) * (x - cx) + (z - cz) * (z - cz)) / (radius * radius)
                            + (y - cy) * (y - cy) / (depth * depth);
                    if (out <= 0.7 + 0.5 * Texture.noise(x, y, z, 2) && v.isAir(x, y, z)) {
                        v.set(x, y, z, leaves);
                    }
                }
            }
        }
    }

    private static void paperLantern(Turn turn, int x, int z) {
        square(turn, x, 0, z, 0, "polished_blackstone");
        square(turn, x, 1, z, 3, "red_wool");
        turn.fill(x - 1, 1, z, x + 1, 3, z, WARM);
        turn.fill(x, 1, z - 1, x, 3, z + 1, WARM);
        square(turn, x, 4, z, 4, Blocks.slab("polished_blackstone_slab", false));
        turn.set(x, 4, z, GOLD);
    }

    private static void stoneLantern(Turn turn, int x, int z) {
        square(turn, x, 0, z, 0, "chiseled_stone_bricks");
        square(turn, x, 1, z, 2, "stone_brick_wall");
        turn.fill(x - 1, 1, z, x + 1, 2, z, "shroomlight");
        turn.fill(x, 1, z - 1, x, 2, z + 1, "shroomlight");
        square(turn, x, 3, z, 3, STONE);
        turn.fill(x - 1, 3, z - 1, x + 1, 3, z - 1, Blocks.stairs("stone_brick_stairs", turn.face(Facing.SOUTH), false));
        turn.fill(x - 1, 3, z + 1, x + 1, 3, z + 1, Blocks.stairs("stone_brick_stairs", turn.face(Facing.NORTH), false));
        turn.set(x, 4, z, "stone_brick_wall");
    }

    /** The great drum on its stand, its edges cut round and its heads turned along the track. */
    private static void drum(Turn turn, int x, int z) {
        square(turn, x, 0, z, 0, TIMBER);
        for (int i = -1; i <= 1; i++) {
            String skin = i == 0 ? RED : "smooth_quartz";
            String edge = i == 0 ? "mangrove_stairs" : "smooth_quartz_stairs";
            turn.fill(x - 1, 2, z + i, x + 1, 2, z + i, skin);
            turn.fill(x, 1, z + i, x, 3, z + i, skin);
            for (int side : new int[]{-1, 1}) {
                Facing in = turn.face(side < 0 ? Facing.EAST : Facing.WEST);
                turn.set(x + side, 1, z + i, Blocks.stairs(edge, in, true));
                turn.set(x + side, 3, z + i, Blocks.stairs(edge, in, false));
            }
        }
        turn.fill(x, 2, z - 1, x, 2, z + 1, "black_concrete");
    }

    /** Offered sake barrels, stacked to a point. */
    private static void barrels(Turn turn, int x, int z) {
        String barrel = "barrel[facing=up]";
        square(turn, x, 0, z, 1, barrel);
        turn.fill(x - 1, 2, z, x + 1, 2, z, barrel);
        turn.fill(x, 2, z - 1, x, 2, z + 1, barrel);
        turn.set(x, 3, z, barrel);
        turn.set(x, 4, z, LANTERN);
    }

    /** Three by three blocks round a column. */
    private static void square(Turn turn, int x, int y0, int z, int y1, String block) {
        turn.fill(x - 1, y0, z - 1, x + 1, y1, z + 1, block);
    }

    // ---- scenery ----

    private static void islet(Voxels v, int cx, int cz, int radius) {
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                if (Math.hypot(x - cx, z - cz) <= radius * (0.7 + 0.45 * Texture.noise(x, 3, z, 4))) {
                    v.fill(x, LAKE_BED, z, x, FLOOR_Y, z, MOSS);
                }
            }
        }
    }

    /** Lanterns afloat, lily pads in patches, and woods in patches on the hills. */
    private static void lakeAndHills(Voxels v) {
        v.quarters(0, 0, turn -> {
            for (int[] raft : RAFTS) {
                turn.set(raft[0], FLOOR_Y, raft[1], "bamboo_mosaic_slab[type=top,waterlogged=true]");
                turn.set(raft[0], 0, raft[1], LANTERN);
            }
        });
        for (int x = 4 - EDGE; x <= EDGE - 4; x++) {
            for (int z = 4 - EDGE; z <= EDGE - 4; z++) {
                if (v.get(x, FLOOR_Y, z).endsWith("water")) {
                    if (v.isAir(x, 0, z) && Texture.noise(x, 20, z, 5) > 0.74 && (x * 7 + z * 13) % 3 != 0) {
                        v.set(x, 0, z, "lily_pad");
                    }
                    continue;
                }
                // one tree at most per patch of five by five, off its middle by chance
                int treeX = (int) (5 * Texture.noise(Math.floorDiv(x, 5), 30, Math.floorDiv(z, 5), 1));
                int treeZ = (int) (5 * Texture.noise(Math.floorDiv(x, 5), 40, Math.floorDiv(z, 5), 1));
                int top = 9;
                while (top > 0 && !v.get(x, top, z).endsWith(MOSS)) {
                    top--;
                }
                if (ring(x, z) > QUAY && top > 0 && Math.floorMod(x, 5) == treeX && Math.floorMod(z, 5) == treeZ
                        && Texture.noise(x, 50, z, 11) > 0.4) {
                    boolean cherry = Texture.noise(x, 60, z, 16) > 0.5;
                    int height = 2 + (treeX + treeZ) / 2;
                    v.fill(x, top + 1, z, x, top + height, z, Blocks.axis(cherry ? "cherry_log" : "spruce_log", 'y'));
                    crown(v, x, top + height + 1, z, cherry ? 3 : 2.4, cherry ? 2 : 3.4, cherry ? CHERRY_LEAVES : PINE_LEAVES);
                }
            }
        }
    }

    /** Patches of petals, grass and ferns on all moss; on the field petals under the cherries and thin grass elsewhere. */
    private static void plants(Voxels v) {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                boolean field = ring(x, z) <= DECK_OUT;
                boolean petals = field ? z < 0 : Texture.noise(x, 90, z, 9) > 0.5;
                if (Texture.noise(x, 80, z, 3) < (field && !petals ? 0.7 : 0.5)) {
                    continue;
                }
                String plant = petals ? "pink_petals[facing=" + Facing.values()[Math.floorMod(x * 3 + z, 4)].id()
                        + ",flower_amount=" + (1 + Math.floorMod(x * z + x, 4)) + "]"
                        : !field && Math.floorMod(x * 5 + z * 3, 4) == 0 ? "fern" : "short_grass";
                for (int y = FLOOR_Y; y < 10; y++) {
                    if (v.get(x, y, z).endsWith(MOSS) && v.isAir(x, y + 1, z)) {
                        v.set(x, y + 1, z, plant);
                    }
                }
            }
        }
    }

    /** An old weeping cherry, its blossom high over the roofs and hanging from the rim of the crown in strands. */
    private static void weepingCherry(Voxels v, int cx, int cz) {
        String trunk = Blocks.axis("cherry_log", 'y');
        v.fill(cx - 1, 0, cz - 1, cx + 1, 9, cz + 1, trunk);
        v.fill(cx, 10, cz - 1, cx + 1, 24, cz, trunk);
        for (Facing f : Facing.values()) {
            int i = f.ordinal();
            v.fill(cx + 2 * f.dx(), 0, cz + 2 * f.dz(), cx + 2 * f.dx(), 1 + i, cz + 2 * f.dz(), trunk);
            v.line(cx, 17 + i, cz, cx + 7 * f.dx(), 22 + i, cz + 7 * f.dz(), trunk);
            crown(v, cx + 6 * f.dx(), 23 + i, cz + 6 * f.dz(), 5.5, 3.5, CHERRY_LEAVES);
        }
        crown(v, cx, 27, cz, 8, 5, CHERRY_LEAVES);
        for (int x = cx - 11; x <= cx + 11; x++) {
            for (int z = cz - 11; z <= cz + 11; z++) {
                int strand = (int) (12 * Texture.noise(x, 70, z, 2)) - 3;
                int y = 16;
                while (y < 30 && !v.get(x, y, z).endsWith(CHERRY_LEAVES)) {
                    y++;
                }
                if (y < 30 && strand > 0 && (x + z) % 2 == 0 && Math.hypot(x - cx, z - cz) >= 7) {
                    v.fill(x, y - strand, z, x, y, z, CHERRY_LEAVES);
                }
            }
        }
    }

    /** A vermilion torii on two by two posts with black feet in the lake, its lintels high over the roofs. */
    private static void torii(Voxels v, int cx, int cz) {
        for (int side : new int[]{-9, 8}) {
            v.fill(cx + side, LAKE_BED, cz, cx + side + 1, 2, cz + 1, "polished_blackstone");
            v.fill(cx + side, 3, cz, cx + side + 1, 29, cz + 1, VERMILION);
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
        String frame = "light_gray_concrete";
        v.fill(cx - 2, LAKE_BED, cz - 11, cx + 2, FLOOR_Y, cz + 11, STONE);
        for (int side : new int[]{-1, 1}) {
            v.line(cx + side, 0, cz - 10, cx + side, hub, cz, frame);
            v.line(cx + side, 0, cz + 10, cx + side, hub, cz, frame);
        }
        for (int dy = -13; dy <= 13; dy++) {
            for (int dz = -13; dz <= 13; dz++) {
                if (Math.round(Math.hypot(dy, dz)) == 13) {
                    v.set(cx, hub + dy, cz + dz, "white_concrete");
                }
            }
        }
        String[] cabins = {"red", "orange", "yellow", "lime", "light_blue", "magenta", "pink", "purple"};
        int[][] spokes = {{13, 0}, {9, 9}, {0, 13}, {-9, 9}, {-13, 0}, {-9, -9}, {0, -13}, {9, -9}};
        for (int i = 0; i < spokes.length; i++) {
            int dy = spokes[i][0];
            int dz = spokes[i][1];
            v.line(cx, hub, cz, cx, hub + dy, cz + dz, frame);
            v.set(cx, hub + dy + Integer.signum(dy), cz + dz + Integer.signum(dz), cabins[i] + "_concrete");
        }
        v.set(cx, hub, cz, "shroomlight");
    }

    /** Mixes blocks of one tone into the large surfaces; the floors that are played on get the quietest mixes. */
    private static void texture(Voxels v) {
        v.retexture(TILES, (x, y, z) -> Texture.mix(x, y, z, 2, TILES, TILES, TILES, "cracked_deepslate_tiles", "deepslate_bricks"));
        v.retexture(COPPER, (x, y, z) -> Texture.mix(x, y, z, 2, COPPER, COPPER, COPPER, "weathered_cut_copper"));
        for (Facing facing : Facing.values()) {
            String state = Blocks.stairs("", facing, false);
            v.retexture(TILE_STAIRS + state, (x, y, z) ->
                    Texture.mix(x, y, z, 2, TILE_STAIRS, TILE_STAIRS, TILE_STAIRS, "deepslate_brick_stairs") + state);
            v.retexture(COPPER_STAIRS + state, (x, y, z) ->
                    Texture.mix(x, y, z, 2, COPPER_STAIRS, COPPER_STAIRS, COPPER_STAIRS, "weathered_cut_copper_stairs") + state);
        }
        v.retexture(STONE, (x, y, z) -> Texture.mix(x, y, z, 3, STONE, STONE, STONE, STONE, "cracked_stone_bricks", "tuff_bricks"));
        v.retexture(KERB, (x, y, z) -> Texture.mix(x, y, z, 3, KERB, KERB, "deepslate_bricks", "cracked_deepslate_bricks"));
        v.retexture(PAVING, (x, y, z) -> Texture.mix(x, y, z, 3, PAVING, PAVING, PAVING, "packed_mud"));
        v.retexture("andesite", (x, y, z) -> Texture.mix(x, y, z, 1, "andesite", "stone", "tuff", "andesite"));
        v.retexture("mud", (x, y, z) -> Texture.mix(x, y, z, 4, "mud", "mud", "clay", "packed_mud"));
        v.retexture(AZALEA_LEAVES, (x, y, z) -> Texture.mix(x, y, z, 2, AZALEA_LEAVES, "flowering_azalea_leaves[persistent=true]"));
        v.retexture(VERMILION, (x, y, z) -> Texture.gradient(x, y, z, 0, SKY, VERMILION, VERMILION, "red_wool"));
    }

    /**
     * Sixteen starts on a circle round the medallion, all facing it, listed so that consecutive players start on
     * different sides. Eight pickups: four on the lanes to the track, four on the crowns of the bridges.
     */
    private static List<Marker> markers(Voxels v) {
        List<Marker> markers = new ArrayList<>();
        for (int[] spot : SPAWNS) {
            float yaw = (float) Math.toDegrees(Math.atan2(spot[0], -spot[1]));
            v.quarters(0, 0, turn -> markers.add(turn.marker("spawn", spot[0] + 0.5, 0, spot[1] + 0.5, yaw)));
        }
        v.quarters(0, 0, turn -> markers.add(turn.marker("pickup", 0.5, 0, -17.5, 0.0f)));
        v.quarters(0, 0, turn -> markers.add(turn.marker("pickup", 0.5, DECK + 2, -33.5, 0.0f)));
        markers.add(new Marker("center", 0.5, 0, 0.5, 0.0f));
        return markers;
    }

    /** Chebyshev distance from the spawn column: how far out a cell lies, whatever the side. */
    private static int ring(int x, int z) {
        return Math.max(Math.abs(x), Math.abs(z));
    }

    /** How far a cell lies from the middle of its side. */
    private static int along(int x, int z) {
        return Math.min(Math.abs(x), Math.abs(z));
    }
}
