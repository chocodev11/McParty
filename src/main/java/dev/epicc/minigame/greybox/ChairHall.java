package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Musical Chairs stand-in, a garden party in a walled courtyard of 31x31 cells under the open sky. The floor is a
 * pattern: a stone apron round the fountain, a wooden dance floor of birch and oak in sixteen rays out to radius
 * ten, a dark oak band round it and diagonal diamonds of smooth sandstone and smooth stone out to the walls. The round
 * fountain in the middle (radius 3, a rim a block and a half high round the water) holds a quartz bowl with water on
 * its column and a gold crown with hanging lanterns, the landmark seen from everywhere.
 * <p>
 * Four banquet tables of seven by two cells are laid like a pinwheel round the fountain, each a block of white cloth
 * with a quartz slab on top, a block and a half high, so a runner can neither climb nor squeeze under them; a raised
 * cherry runner in the middle carries cakes, candles and potted flowers, a lamp post stands on both ends of one side
 * and a pink carpet lies round the foot of each. The lanes between the tables run to the corners and are never
 * narrower than three. The wall is two blocks thick, eight high, with a crenellated top. Inside, an arcade of dark oak
 * stands in front of it: a pilaster every six cells and a pier in each corner carry round arches, each bay with a
 * recessed window and a hanging lantern, and a flower box two blocks high fills the foot of every bay, so the row of
 * cells at the wall is closed and the play space is 29x29. A blossom tree in a raised box stands in each south corner,
 * a stack of barrels in each north corner. Outside, the wall stands on a stone plinth with a ledge, pilasters with
 * lantern brackets and shuttered windows; a corner tower with a hip roof and a spire stands on every outside corner,
 * bunting of cherry and birch flags runs from tower to tower along the inside of the parapet, and lanterns stand on
 * its merlons.
 * <p>
 * The middle of the north wall opens into a bandstand: a deck two blocks over the floor, out of reach, under a cherry
 * canopy that rises over the parapet, with a jukebox, note block speakers and drums, music stands, pink drapes and a
 * framed backdrop. It faces the arena spawn, so every arrival sees it first. Beyond the walls a garden path runs round
 * the towers through flower borders, paths lead out between box-hedged flower beds and lamp posts, and the land rises
 * into wooded hills with a few cottages, its rim wandering, so the courtyard sits in a green bowl.
 * <p>
 * Palette: one base family (white plaster, dark oak, pale stone and birch), one accent (the pink of cherry: chairs,
 * runners, carpets, flags, canopy, blossom) and one light (lanterns). Each chair of the game is a cherry stair on a
 * grey 3x3 pad.
 * <p>
 * The 16 {@code seat} markers lie in three rings round the fountain in quarter-turn symmetry: four on the lanes at
 * radius six, eight on the lanes and the pockets between the tables at about radius eleven and four in the corner
 * pockets. Every one stands on the middle of a pad on an open cell, faces the fountain along the main axis and leaves
 * the cell above it free for the chair. The 16 {@code spawn} markers lie on a circle of nine blocks round the fountain
 * in order round the circle, facing it, so that the game's {@code spread} gives a small party every n-th of them. The
 * arena spawn is on the open south lane, facing the bandstand. The map has no {@code fall} marker: nothing in the
 * courtyard can be fallen from.
 */
public final class ChairHall {

    public static final String ID = "musical_chairs";
    public static final String TEMPLATE = "musical_chairs_arena";

    /** Walking level; the floor is the block below. */
    static final int GROUND = 64;
    static final int FLOOR = GROUND - 1;
    /** Cells run from -HALF to HALF on both axes; the outermost row is the flower boxes and the arcade. */
    static final int HALF = 15;
    /** Inner row of the two block thick wall. */
    static final int WALL = HALF + 1;
    /** Row of the cornice; a parapet with merlons stands on it. */
    static final int CORNICE = GROUND + 8;
    /** Rim of the fountain, in radius of cells. */
    static final int BASIN = 3;
    /** Stone apron round the fountain. */
    static final int APRON = 5;
    /** Outer radius of the wooden dance floor; a dark oak band one block wide closes it. */
    static final int DANCE = 10;
    /** Spawn block of the arena, on the south lane. */
    static final int SPAWN_X = 0;
    static final int SPAWN_Z = 10;
    /** Radius of the circle of the 16 spawn markers round the fountain. */
    static final double SPAWN_RING = 9.0;
    /** Table of the first quarter, from which the other three are turned. */
    static final int TABLE_X0 = 5;
    static final int TABLE_X1 = 11;
    static final int TABLE_Z0 = 4;
    static final int TABLE_Z1 = 5;
    /** The bandstand spans -STAGE..STAGE in the middle of the north wall, its back wall on row STAGE_BACK. */
    static final int STAGE = 5;
    static final int STAGE_BACK = -21;
    /** Standing level on the deck of the bandstand, two blocks over the floor. */
    static final int DECK = GROUND + 2;
    /** Row of the ridge of the bandstand's gable roof. */
    private static final int RIDGE = -19;

    private static final int EDGE = 42;
    private static final int BOTTOM = GROUND - 6;
    private static final int SKY = GROUND + 24;
    private static final int TOWER_TOP = GROUND + 14;
    /** Garden path round the towers: the two rings of cells this far out on the larger axis. */
    private static final int PATH = 22;
    /** Seat of the first quarter: cell x, cell z, yaw of the sitter, which looks at the fountain along the long axis. */
    private static final int[][] SEATS = {{6, 1, 90}, {11, -2, 90}, {7, 9, 180}, {11, 11, 90}};
    /** The window of a bay: first and last cell. */
    private static final int[][] WINDOWS = {{-15, -13}, {-10, -8}, {-4, -2}, {2, 4}, {8, 10}, {13, 15}};
    private static final int[] PILASTERS = {-12, -6, 0, 6, 12};
    /** What carries the arcade: the pilasters and a pier in each corner. */
    private static final int[] SUPPORTS = {-15, -12, -6, 0, 6, 12, 15};
    /** Cottages on the hills: centre x, centre z, 1 if the ridge runs along x, colour seed. */
    private static final int[][] COTTAGES = {{-27, 15, 0, 1}, {26, -16, 0, 2}, {15, 27, 1, 3}, {-16, -27, 1, 4}};

    private static final String PLASTER_A = "calcite";
    private static final String PLASTER_B = "smooth_quartz";
    private static final String TIMBER = "dark_oak_planks";
    private static final String LOG = Blocks.axis("stripped_dark_oak_log", 'y');
    private static final String TRIM = "polished_andesite";
    private static final String CLOTH = "white_wool";
    private static final String CLOTH_TOP = Blocks.slab("smooth_quartz_slab", false);
    private static final String RUNNER = "cherry_planks";
    private static final String RUG = Blocks.carpet("pink");
    private static final String LANTERN = "lantern";
    private static final String HANGING = Blocks.hanging(LANTERN);
    private static final String PANE = "glass_pane";
    private static final String HEDGE = "azalea_leaves[persistent=true]";
    private static final String BLOSSOM = "flowering_azalea_leaves[persistent=true]";
    /** Flowers of the beds and boxes: pinks and whites only, so they stay with the accent. */
    private static final String[] FLOWERS = {"pink_tulip", "white_tulip", "allium", "oxeye_daisy", "pink_tulip",
            "azure_bluet"};

    private final Voxels v;
    private final Turn turn;

    private ChairHall(Voxels v, Turn turn) {
        this.v = v;
        this.turn = turn;
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(-EDGE, BOTTOM, -EDGE, EDGE, SKY, EDGE);
        List<Marker> markers = markers(v);
        terrain(v);
        floor(v, markers);
        fountain(v);
        List<ChairHall> quarters = new ArrayList<>();
        v.quarters(0, 0, turn -> quarters.add(new ChairHall(v, turn)));
        quarters.forEach(ChairHall::wall);
        quarters.forEach(ChairHall::table);
        quarters.forEach(ChairHall::corner);
        quarters.forEach(ChairHall::tower);
        quarters.forEach(ChairHall::garden);
        stage(v);
        quarters.forEach(ChairHall::bunting);
        scenery(v);
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, SPAWN_X + 0.5, GROUND, SPAWN_Z + 0.5, 180.0f, 6.0f,
                -WALL, GROUND - 2, -WALL, WALL, GROUND + 12, WALL);
        return new GreyboxMap(ID, "Sân Tiệc", arena, v, markers);
    }

    /**
     * Sixteen seats turned from the four of the first quarter, then sixteen spawns in order round the circle. A spawn
     * takes the middle of the cell its point on the circle falls in, so nobody starts half inside a table.
     */
    private static List<Marker> markers(Voxels v) {
        List<Marker> markers = new ArrayList<>();
        v.quarters(0, 0, turn -> {
            for (int[] seat : SEATS) {
                markers.add(turn.marker("seat", seat[0] + 0.5, GROUND, seat[1] + 0.5, seat[2]));
            }
        });
        for (int slot = 0; slot < 16; slot++) {
            double angle = 2.0 * Math.PI * slot / 16;
            int cx = (int) Math.round(Math.cos(angle) * SPAWN_RING);
            int cz = (int) Math.round(Math.sin(angle) * SPAWN_RING);
            float yaw = (float) Math.toDegrees(Math.atan2(cx, -cz));
            markers.add(new Marker("spawn", cx + 0.5, GROUND, cz + 0.5, yaw));
        }
        return markers;
    }

    private void set(int x, int y, int z, String block) {
        turn.set(x, y, z, block);
    }

    /** Sets only into air, so strings and crowns thread round what is built. */
    private void put(int x, int y, int z, String block) {
        int wx = turn.x(x, z);
        int wz = turn.z(x, z);
        if (v.contains(wx, y, wz) && v.isAir(wx, y, wz)) {
            v.set(wx, y, wz, block);
        }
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

    private int hashAt(int x, int z) {
        return hash(turn.x(x, z), turn.z(x, z));
    }

    /** Ground height under a cell given in this quarter's coordinates. */
    private int top(int x, int z) {
        return ground(turn.x(x, z), turn.z(x, z));
    }

    private boolean onLand(int x, int z) {
        return land(turn.x(x, z), turn.z(x, z));
    }

    // ---- ground ----

    private static double ease(double t) {
        double c = Math.clamp(t, 0.0, 1.0);
        return c * c * (3.0 - 2.0 * c);
    }

    /** Top block of the land: level round the courtyard, rising into hills of two to nine blocks towards the rim. */
    private static int ground(int x, int z) {
        double r = Math.sqrt(x * x + z * z);
        double hill = 2.0 + 7.0 * Texture.noise(x, 7, z, 11) + 1.5 * (Texture.noise(x, 3, z, 5) - 0.5);
        return FLOOR + (int) Math.round(ease((r - 25.0) / 11.0) * hill);
    }

    /** Whether the land reaches this column; its rim wanders between 36 and 42 blocks out. */
    private static boolean land(int x, int z) {
        return Math.sqrt(x * x + z * z) <= 36.0 + 6.0 * Texture.noise(x, 11, z, 9);
    }

    private static void terrain(Voxels v) {
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                if (!land(x, z)) {
                    continue;
                }
                double r = Math.sqrt(x * x + z * z);
                int top = ground(x, z);
                // the underside rises ragged towards the rim
                int base = BOTTOM + (int) Math.round(5.0 * ease((r - 28.0) / 12.0) * Texture.noise(x, 1, z, 4));
                for (int y = base; y <= top - 3; y++) {
                    v.set(x, y, z, Texture.mix(x, y, z, 5, "stone", "stone", "andesite", "tuff"));
                }
                v.fill(x, top - 2, z, x, top - 1, z, Texture.mix(x, 0, z, 4, "dirt", "dirt", "coarse_dirt"));
                int out = Math.max(Math.abs(x), Math.abs(z));
                if (out >= PATH && out <= PATH + 1) {
                    v.set(x, top, z, "dirt_path");
                    continue;
                }
                v.set(x, top, z, Texture.mix(x, 0, z, 5, "grass_block", "grass_block", "grass_block", "moss_block"));
                if (out < PATH + 2 || !v.isAir(x, top + 1, z)) {
                    continue;
                }
                // flowers and long grass in patches, each patch of one kind
                double tuft = Texture.noise(x, 9, z, 4);
                if (tuft > 0.72) {
                    v.set(x, top + 1, z, FLOWERS[Math.floorMod(hash(Math.floorDiv(x, 4), Math.floorDiv(z, 4)), FLOWERS.length)]);
                } else if (tuft < 0.22) {
                    v.set(x, top + 1, z, "short_grass");
                }
            }
        }
    }

    private static int hash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return h ^ h >>> 16;
    }

    private static long cell(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    /** The patterned floor with a grey pad under every seat. */
    private static void floor(Voxels v, List<Marker> markers) {
        Set<Long> pads = new HashSet<>();
        for (Marker marker : markers) {
            if (!marker.kind().equals("seat")) {
                continue;
            }
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    pads.add(cell((int) Math.floor(marker.x()) + dx, (int) Math.floor(marker.z()) + dz));
                }
            }
        }
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                v.fill(x, BOTTOM, z, x, FLOOR - 1, z, "stone");
                v.set(x, FLOOR, z, paving(x, z, pads.contains(cell(x, z))));
            }
        }
    }

    private static String paving(int x, int z, boolean pad) {
        if (pad) {
            return TRIM;
        }
        int d = x * x + z * z;
        if (d <= APRON * APRON + APRON) {
            return d > (APRON - 1) * (APRON - 1) + APRON - 1 ? "stone_bricks" : "smooth_stone";
        }
        if (d <= DANCE * DANCE + DANCE) {
            int ray = (int) Math.floor(Math.atan2(z, x) / (Math.PI / 8.0) + 0.5);
            return Math.floorMod(ray, 2) == 0 ? "birch_planks" : "oak_planks";
        }
        if (d <= (DANCE + 1) * (DANCE + 1) + DANCE + 1) {
            return TIMBER;
        }
        int a = Math.floorDiv(x + z, 3);
        int b = Math.floorDiv(x - z, 3);
        return Math.floorMod(a + b, 2) == 0 ? "smooth_sandstone" : "smooth_stone";
    }

    /**
     * Basin with a rim a block and a half high and a lantern on a pedestal at each diagonal; a quartz bowl of water on
     * the column, a flared capital, lantern arms and a gold crown on top.
     */
    private static void fountain(Voxels v) {
        // one more than the disc limit, so that the cells of the rim touch by an edge and nobody slips through a corner
        int outer = BASIN * BASIN + BASIN + 1;
        int inner = (BASIN - 1) * (BASIN - 1) + BASIN - 1;
        for (int z = -BASIN; z <= BASIN; z++) {
            for (int x = -BASIN; x <= BASIN; x++) {
                int d = x * x + z * z;
                if (d > outer) {
                    continue;
                }
                if (d > inner) {
                    v.set(x, GROUND, z, Texture.mix(x, 0, z, 2, "stone_bricks", "stone_bricks", "chiseled_stone_bricks"));
                    v.set(x, GROUND + 1, z, Blocks.slab("smooth_quartz_slab", false));
                } else {
                    v.set(x, GROUND, z, "water");
                }
            }
        }
        for (int sx = -2; sx <= 2; sx += 4) {
            for (int sz = -2; sz <= 2; sz += 4) {
                v.set(sx, GROUND + 1, sz, "chiseled_stone_bricks");
                v.set(sx, GROUND + 2, sz, LANTERN);
            }
        }
        v.disc(0, GROUND, 0, 1, "chiseled_quartz_block");
        v.disc(0, GROUND + 1, 0, 1, "smooth_quartz");
        // the bowl: a flared underside, a rim of quartz and still water round the column
        v.disc(0, GROUND + 2, 0, 2, Blocks.slab("smooth_quartz_slab", true));
        v.ring(0, GROUND + 3, 0, 2, "smooth_quartz");
        v.disc(0, GROUND + 3, 0, 1, "water");
        v.fill(0, GROUND + 2, 0, 0, GROUND + 8, 0, Blocks.axis("quartz_pillar", 'y'));
        for (Facing arm : Facing.values()) {
            v.set(arm.dx(), GROUND + 6, arm.dz(), Blocks.stairs("smooth_quartz_stairs", arm.opposite(), true));
            v.set(arm.dx(), GROUND + 9, arm.dz(), "dark_oak_fence");
            v.set(arm.dx(), GROUND + 8, arm.dz(), HANGING);
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                v.set(sx, GROUND + 6, sz, Blocks.slab("smooth_quartz_slab", true));
            }
        }
        v.set(0, GROUND + 9, 0, "chiseled_quartz_block");
        v.set(0, GROUND + 10, 0, "gold_block");
        v.set(0, GROUND + 11, 0, LANTERN);
    }

    // ---- one quarter turn: the south wall, a table, the south-east corner, tower and garden ----

    private String plaster(int x, int y, int z) {
        return mix(5, x, y, z, PLASTER_A, PLASTER_B, PLASTER_A);
    }

    /**
     * The wall along z = 16..17, drawn from the first corner to the last so that the four turns overlap in the
     * corners with the same blocks: plaster in two tones of white, a timber band, a cornice of stairs on both faces and
     * a parapet of merlons. Inside, the arcade with its flower boxes; outside, the plinth, pilasters and windows.
     */
    private void wall() {
        int back = WALL + 1;
        int face = back + 1;
        for (int x = -back; x <= back; x++) {
            for (int z = WALL; z <= back; z++) {
                fill(x, BOTTOM, z, x, FLOOR, z, "stone");
                for (int y = GROUND; y <= CORNICE; y++) {
                    set(x, y, z, plaster(x, y, z));
                }
                set(x, CORNICE - 1, z, TIMBER);
                if (x % 2 == 0) {
                    set(x, CORNICE + 1, z, PLASTER_B);
                }
            }
            fill(x, GROUND, WALL, x, GROUND + 1, WALL, TIMBER);
            for (int y = FLOOR; y <= GROUND + 1; y++) {
                set(x, y, face, mix(4, x, y, face, "stone_bricks", "stone_bricks", "mossy_stone_bricks",
                        "cracked_stone_bricks"));
            }
            set(x, GROUND + 2, face, Blocks.slab("stone_brick_slab", false));
            set(x, CORNICE, face, stairs("smooth_quartz_stairs", Facing.NORTH, true));
        }
        for (int x = -HALF; x <= HALF; x++) {
            set(x, CORNICE, WALL - 1, stairs("smooth_quartz_stairs", Facing.SOUTH, true));
        }
        for (int p : PILASTERS) {
            fill(p, GROUND + 2, face, p, CORNICE - 1, face, LOG);
            set(p, GROUND + 5, face + 1, "dark_oak_fence");
            set(p, GROUND + 4, face + 1, HANGING);
        }
        for (int[] window : WINDOWS) {
            window(window[0], window[1]);
        }
        for (int s : SUPPORTS) {
            fill(s, GROUND, WALL - 1, s, CORNICE - 1, WALL - 1, LOG);
        }
        for (int i = 0; i + 1 < SUPPORTS.length; i++) {
            arch(SUPPORTS[i] + 1, SUPPORTS[i + 1] - 1);
        }
    }

    /** Recessed inside under a quartz head, glazed in the outer row, with open shutters and a hood outside. */
    private void window(int x0, int x1) {
        int back = WALL + 1;
        int face = back + 1;
        for (int x = x0; x <= x1; x++) {
            fill(x, GROUND + 3, WALL, x, CORNICE - 3, WALL, Voxels.AIR);
            fill(x, GROUND + 3, back, x, CORNICE - 3, back, PANE);
        }
        set(x0, CORNICE - 2, WALL, stairs("smooth_quartz_stairs", Facing.WEST, true));
        set(x1, CORNICE - 2, WALL, stairs("smooth_quartz_stairs", Facing.EAST, true));
        String shutter = "spruce_trapdoor[facing=" + turn.face(Facing.SOUTH).id() + ",half=bottom,open=true]";
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            if (Math.abs(x) > HALF || isPilaster(x)) {
                continue;
            }
            set(x, CORNICE - 2, face, stairs("dark_oak_stairs", Facing.NORTH, true));
            if (x == x0 - 1 || x == x1 + 1) {
                fill(x, GROUND + 3, face, x, CORNICE - 3, face, shutter);
            }
        }
    }

    private static boolean isPilaster(int x) {
        for (int p : PILASTERS) {
            if (p == x) {
                return true;
            }
        }
        return false;
    }

    /**
     * One bay of the arcade between two supports: a round arch of dark oak stairs under a lintel, a lantern in the
     * wide bays, and a flower box two blocks high at its foot that closes the row at the wall.
     */
    private void arch(int a, int b) {
        int row = WALL - 1;
        fill(a, GROUND + 7, row, b, GROUND + 7, row, TIMBER);
        if (b - a >= 4) {
            set(a, GROUND + 6, row, TIMBER);
            set(b, GROUND + 6, row, TIMBER);
            set(a + 1, GROUND + 6, row, stairs("dark_oak_stairs", Facing.WEST, true));
            set(b - 1, GROUND + 6, row, stairs("dark_oak_stairs", Facing.EAST, true));
            set(a, GROUND + 5, row, stairs("dark_oak_stairs", Facing.WEST, true));
            set(b, GROUND + 5, row, stairs("dark_oak_stairs", Facing.EAST, true));
            set((a + b) / 2, GROUND + 6, row, HANGING);
        } else {
            set(a, GROUND + 6, row, stairs("dark_oak_stairs", Facing.WEST, true));
            set(b, GROUND + 6, row, stairs("dark_oak_stairs", Facing.EAST, true));
        }
        String box = Blocks.axis("stripped_dark_oak_log", turn.axis('x'));
        for (int x = a; x <= b; x++) {
            set(x, GROUND, row, box);
            plant(x, GROUND + 1, row, hashAt(x, row));
        }
    }

    /** A cell of a flower box from its soil up: a blossoming bush, a tall flower or a low one. */
    private void plant(int x, int y, int z, int h) {
        switch (Math.floorMod(h, 7)) {
            case 0, 1 -> set(x, y, z, BLOSSOM);
            case 2 -> set(x, y, z, HEDGE);
            case 3 -> {
                set(x, y, z, "moss_block");
                set(x, y + 1, z, "peony[half=lower]");
                set(x, y + 2, z, "peony[half=upper]");
            }
            case 4 -> {
                set(x, y, z, "moss_block");
                set(x, y + 1, z, "lilac[half=lower]");
                set(x, y + 2, z, "lilac[half=upper]");
            }
            default -> {
                set(x, y, z, "moss_block");
                set(x, y + 1, z, FLOWERS[Math.floorMod(h >>> 8, FLOWERS.length)]);
            }
        }
    }

    /**
     * A block of white cloth with a quartz slab on it and a pink carpet round its foot; a raised cherry runner in the
     * middle carries the cakes, candles and flowers, and a lamp post stands on both ends of the south side.
     */
    private void table() {
        for (int z = TABLE_Z0 - 1; z <= TABLE_Z1 + 1; z++) {
            for (int x = TABLE_X0 - 1; x <= TABLE_X1 + 1; x++) {
                set(x, GROUND, z, RUG);
            }
        }
        for (int z = TABLE_Z0; z <= TABLE_Z1; z++) {
            for (int x = TABLE_X0; x <= TABLE_X1; x++) {
                set(x, GROUND, z, CLOTH);
                set(x, GROUND + 1, z, Math.abs(x - 8) <= 1 ? RUNNER : CLOTH_TOP);
            }
        }
        String flower = "potted_" + FLOWERS[turn.quarters() % 4];
        String[] north = {flower, "cake", "white_candle[candles=3,lit=true]"};
        String[] south = {"pink_candle[candles=2,lit=true]", "cake", "potted_" + FLOWERS[(turn.quarters() + 1) % 4]};
        for (int i = 0; i < 3; i++) {
            set(7 + i, GROUND + 2, TABLE_Z0, north[i]);
            set(7 + i, GROUND + 2, TABLE_Z1, south[i]);
        }
        for (int x : new int[]{TABLE_X0, TABLE_X1}) {
            set(x, GROUND + 1, TABLE_Z1, TIMBER);
            fill(x, GROUND + 2, TABLE_Z1, x, GROUND + 3, TABLE_Z1, "dark_oak_fence");
            set(x, GROUND + 4, TABLE_Z1, LANTERN);
        }
    }

    /**
     * The corner pocket of the courtyard, two by two cells and two blocks high, so it is never a step up: a blossom
     * tree in a raised box in the south corners, a stack of barrels in the north ones.
     */
    private void corner() {
        int a = HALF - 2;
        int b = HALF - 1;
        if (turn.quarters() >= 2) {
            fill(a, GROUND, b, b, GROUND + 1, b, "barrel[facing=up]");
            fill(b, GROUND, a, b, GROUND + 1, a, "barrel[facing=up]");
            set(b, GROUND + 2, b, LANTERN);
            set(a, GROUND + 2, b, "potted_" + FLOWERS[0]);
            set(a, GROUND, a, BLOSSOM);
            set(a, GROUND + 1, a, BLOSSOM);
            return;
        }
        fill(a, GROUND, a, b, GROUND, b, "stripped_dark_oak_wood");
        fill(a, GROUND + 1, a, b, GROUND + 1, b, "moss_block");
        fill(b, GROUND + 2, b, b, GROUND + 5, b, Blocks.axis("cherry_log", 'y'));
        for (int dy = 0; dy <= 3; dy++) {
            int r2 = dy == 0 || dy == 3 ? 3 : 6;
            for (int dz = -3; dz <= 3; dz++) {
                for (int dx = -3; dx <= 3; dx++) {
                    double lump = 2.0 * (Texture.noise(turn.x(b + dx, b + dz), GROUND + 5 + dy, turn.z(b + dx, b + dz), 2) - 0.5);
                    if (dx * dx + dz * dz <= r2 + lump) {
                        put(b + dx, GROUND + 4 + dy, b + dz, "cherry_leaves[persistent=true]");
                    }
                }
            }
        }
        put(a, GROUND + 2, a, BLOSSOM);
        put(a, GROUND + 2, b, FLOWERS[0]);
        put(b, GROUND + 2, a, FLOWERS[1]);
    }

    /** Five by five on the outside corner, with slit windows, a timber band, a hip roof and a lantern on a spire. */
    private void tower() {
        int x0 = WALL;
        int x1 = WALL + 4;
        int cx = WALL + 2;
        for (int z = x0; z <= x1; z++) {
            for (int x = x0; x <= x1; x++) {
                fill(x, BOTTOM, z, x, FLOOR, z, "stone");
                for (int y = GROUND; y <= TOWER_TOP; y++) {
                    set(x, y, z, plaster(x, y, z));
                }
                boolean edge = x == x0 || x == x1 || z == x0 || z == x1;
                boolean post = (x == x0 || x == x1) && (z == x0 || z == x1);
                if (post) {
                    fill(x, GROUND, z, x, TOWER_TOP, z, LOG);
                } else if (edge) {
                    set(x, GROUND + 8, z, TIMBER);
                    fill(x, FLOOR, z, x, GROUND + 1, z, mix(4, x, GROUND, z, "stone_bricks", "mossy_stone_bricks"));
                }
            }
        }
        for (int y = GROUND + 10; y <= GROUND + 12; y++) {
            set(x1, y, cx, PANE);
            set(cx, y, x1, PANE);
            set(x0, y, cx + 1, PANE);
            set(cx + 1, y, x0, PANE);
        }
        for (int k = 0; k <= 3; k++) {
            roof(cx, TOWER_TOP + 1 + k, 3 - k);
        }
        for (int ex = cx - 3; ex <= cx + 3; ex += 6) {
            for (int ez = cx - 3; ez <= cx + 3; ez += 6) {
                set(ex, TOWER_TOP, ez, HANGING);
            }
        }
        fill(cx, TOWER_TOP + 5, cx, cx, TOWER_TOP + 6, cx, "dark_oak_fence");
        set(cx, TOWER_TOP + 7, cx, LANTERN);
    }

    /** One layer of a hip roof: a ring of stairs rising towards the middle, planks inside, planks on the corners. */
    private void roof(int c, int y, int half) {
        for (int dz = -half; dz <= half; dz++) {
            for (int dx = -half; dx <= half; dx++) {
                boolean edge = Math.max(Math.abs(dx), Math.abs(dz)) == half;
                boolean corner = Math.abs(dx) == half && Math.abs(dz) == half;
                if (!edge || corner) {
                    set(c + dx, y, c + dz, "dark_oak_planks");
                    continue;
                }
                Facing up = Math.abs(dz) == half ? (dz < 0 ? Facing.SOUTH : Facing.NORTH) : (dx < 0 ? Facing.EAST : Facing.WEST);
                set(c + dx, y, c + dz, stairs("dark_oak_stairs", up, false));
            }
        }
    }

    /**
     * South of the wall: a flower border at the foot of the plinth, then, past the path ring, a path out between two
     * box-hedged flower beds and lamp posts.
     */
    private void garden() {
        for (int x = -HALF; x <= HALF; x++) {
            int h = hashAt(x, WALL + 3);
            if (Math.floorMod(h, 3) != 0) {
                set(x, GROUND, WALL + 3, Math.floorMod(h >>> 4, 2) == 0 ? HEDGE : BLOSSOM);
            } else {
                set(x, GROUND, WALL + 3, FLOWERS[Math.floorMod(h >>> 8, FLOWERS.length)]);
            }
            int g = hashAt(x, WALL + 4);
            if (Math.floorMod(g, 4) == 0) {
                set(x, GROUND, WALL + 4, "peony[half=lower]");
                set(x, GROUND + 1, WALL + 4, "peony[half=upper]");
            } else if (Math.floorMod(g, 4) == 1) {
                set(x, GROUND, WALL + 4, FLOWERS[Math.floorMod(g >>> 8, FLOWERS.length)]);
            }
        }
        for (int z = PATH + 2; z <= EDGE; z++) {
            for (int x = -1; x <= 1; x++) {
                if (onLand(x, z)) {
                    set(x, top(x, z), z, "dirt_path");
                    clearPlant(x, top(x, z) + 1, z);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int z = 26; z <= 28; z++) {
                for (int i = 4; i <= 9; i++) {
                    int x = side * i;
                    int y = top(x, z) + 1;
                    clearPlant(x, y, z);
                    boolean rim = z != 27 || i == 4 || i == 9;
                    set(x, y, z, rim ? HEDGE : i % 2 == 0 ? FLOWERS[0] : FLOWERS[1]);
                }
            }
            for (int z = 25; z <= 37; z += 6) {
                int x = side * 2;
                if (!onLand(x, z)) {
                    continue;
                }
                int y = top(x, z) + 1;
                clearPlant(x, y, z);
                fill(x, y, z, x, y + 2, z, "dark_oak_fence");
                set(x, y + 3, z, LANTERN);
            }
        }
    }

    private void clearPlant(int x, int y, int z) {
        set(x, y, z, Voxels.AIR);
        set(x, y + 1, z, Voxels.AIR);
    }

    /**
     * Bunting draped along the inner face of the parapet from tower to tower, flags of cherry and birch over the
     * cornice, and a lantern on every third merlon.
     */
    private void bunting() {
        String face = turn.face(Facing.NORTH).id();
        for (int x = -HALF; x <= HALF; x++) {
            String wood = Math.floorMod(x, 2) == 1 ? "cherry" : "birch";
            put(x, CORNICE + 1, WALL - 1, wood + "_trapdoor[facing=" + face + ",half=top,open=true]");
            if (Math.floorMod(x, 6) == 0) {
                put(x, CORNICE + 2, WALL, LANTERN);
            }
        }
    }

    // ---- the bandstand in the north wall ----

    /**
     * The deck spans -5..5 from the wall line back to row -21 at the height of the flower boxes, so the courtyard
     * stays closed; side walls, a framed backdrop and a cherry canopy that rises towards the back close it round.
     */
    private static void stage(Voxels v) {
        int front = -HALF;
        v.fill(-STAGE, GROUND, front, STAGE, CORNICE + 3, -(WALL + 3), Voxels.AIR);
        for (int x = -STAGE - 1; x <= STAGE + 1; x++) {
            for (int z = STAGE_BACK; z <= front; z++) {
                boolean side = Math.abs(x) == STAGE + 1;
                if (side && z > -(WALL + 2)) {
                    continue;
                }
                v.fill(x, BOTTOM, z, x, FLOOR, z, "stone");
                if (side || z == STAGE_BACK) {
                    for (int y = GROUND; y <= canopy(z) - 1; y++) {
                        v.set(x, y, z, Texture.mix(x, y, z, 5, PLASTER_A, PLASTER_B, PLASTER_A));
                    }
                    v.fill(x, FLOOR, z, x, GROUND + 1, z, "stone_bricks");
                    continue;
                }
                v.set(x, GROUND, z, z == front ? "stone_bricks" : "stone");
                v.set(x, GROUND + 1, z, z == front ? Blocks.axis("stripped_dark_oak_log", 'x') : "spruce_planks");
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            int x = s * (STAGE + 1);
            v.fill(x, GROUND, STAGE_BACK, x, canopy(STAGE_BACK) - 1, STAGE_BACK, LOG);
            v.fill(s * STAGE, DECK, front, s * STAGE, GROUND + 7, front, LOG);
            v.fill(s * 4, GROUND + 5, front, s * 4, GROUND + 7, front, "pink_wool");
            v.set(s * 3, GROUND + 7, front, "pink_wool");
            // note block speakers in the back corners, a music stand and a stool for each player
            v.fill(s * 4, DECK, STAGE_BACK + 1, s * 4, DECK + 1, STAGE_BACK + 1, "note_block");
            v.set(s * 4, DECK + 2, STAGE_BACK + 1, LANTERN);
            v.set(s * 2, DECK, -17, "lectern[facing=south]");
            v.set(s * 2, DECK, -18, Blocks.stairs("spruce_stairs", Facing.NORTH, false));
            v.set(s * 4, DECK, front - 1, "potted_" + FLOWERS[0]);
        }
        // a carpet for the dancers on the floor in front of the deck
        v.fill(-STAGE + 1, GROUND, front + 1, STAGE - 1, GROUND, front + 2, RUG);
        // drums and the jukebox in the middle
        v.set(-1, DECK, -19, "note_block");
        v.set(-1, DECK + 1, -19, Blocks.carpet("white"));
        v.set(1, DECK, -19, "note_block");
        v.set(1, DECK + 1, -19, Blocks.carpet("white"));
        v.set(0, DECK, -19, "jukebox");
        // framed backdrop against the back wall: a striped curtain in a quartz frame
        int panel = STAGE_BACK + 1;
        for (int x = -3; x <= 3; x++) {
            for (int y = DECK; y <= GROUND + 8; y++) {
                boolean frame = Math.abs(x) == 3 || y == DECK || y == GROUND + 8;
                v.set(x, y, panel, frame ? "smooth_quartz" : x % 2 == 0 ? "pink_wool" : RUNNER);
            }
        }
        // the back face: plinth and ledge as on the walls, timber posts and band, a window onto the curtain
        int rear = STAGE_BACK - 1;
        for (int x = -STAGE - 1; x <= STAGE + 1; x++) {
            v.fill(x, FLOOR, rear, x, GROUND + 1, rear, Texture.mix(x, GROUND, rear, 4, "stone_bricks", "stone_bricks",
                    "mossy_stone_bricks"));
            v.set(x, GROUND + 2, rear, Blocks.slab("stone_brick_slab", false));
            v.set(x, GROUND + 6, STAGE_BACK, TIMBER);
        }
        for (int x = -3; x <= 3; x += 6) {
            v.fill(x, GROUND + 2, rear, x, canopy(rear), rear, LOG);
            v.set(x, GROUND + 5, rear - 1, "dark_oak_fence");
            v.set(x, GROUND + 4, rear - 1, HANGING);
        }
        for (int x = -1; x <= 1; x++) {
            v.fill(x, GROUND + 3, STAGE_BACK, x, GROUND + 5, STAGE_BACK, PANE);
            v.set(x, GROUND + 6, rear, Blocks.stairs("dark_oak_stairs", Facing.SOUTH, true));
        }
        v.fill(-2, GROUND + 3, rear, -2, GROUND + 5, rear, "spruce_trapdoor[facing=north,half=bottom,open=true]");
        v.fill(2, GROUND + 3, rear, 2, GROUND + 5, rear, "spruce_trapdoor[facing=north,half=bottom,open=true]");
        // gable ends over the wall line, then the canopy: a cherry gable roof with dark oak verges
        for (int s = -1; s <= 1; s += 2) {
            for (int z = -WALL - 2; z <= -WALL; z++) {
                for (int y = CORNICE + 1; y < canopy(z); y++) {
                    v.set(s * (STAGE + 1), y, z, Texture.mix(s * (STAGE + 1), y, z, 5, PLASTER_A, PLASTER_B, PLASTER_A));
                }
            }
        }
        for (int z = STAGE_BACK - 1; z <= front; z++) {
            int y = canopy(z);
            for (int x = -STAGE - 2; x <= STAGE + 2; x++) {
                boolean rim = Math.abs(x) == STAGE + 2;
                if (z == RIDGE) {
                    v.set(x, y, z, rim ? TIMBER : "cherry_planks");
                    continue;
                }
                Facing up = z > RIDGE ? Facing.NORTH : Facing.SOUTH;
                v.set(x, y, z, Blocks.stairs(rim ? "dark_oak_stairs" : "cherry_stairs", up, false));
            }
        }
        v.fill(0, canopy(RIDGE) + 1, RIDGE, 0, canopy(RIDGE) + 2, RIDGE, "dark_oak_fence");
        v.set(0, canopy(RIDGE) + 3, RIDGE, LANTERN);
        for (int x = -3; x <= 3; x += 3) {
            v.set(x, GROUND + 7, front, HANGING);
            v.set(x, canopy(RIDGE) - 1, RIDGE, Blocks.axis("iron_chain", 'y'));
            v.set(x, canopy(RIDGE) - 2, RIDGE, HANGING);
        }
    }

    /** Height of the canopy over a row of the bandstand: rising one a row from the front to the ridge, then falling. */
    private static int canopy(int z) {
        return GROUND + 8 + (z >= RIDGE ? -HALF - z : 4 - (RIDGE - z));
    }

    // ---- outside ----

    /** Cottages first, then trees on a jittered grid over the hills, clear of the paths, the beds and the cottages. */
    private static void scenery(Voxels v) {
        for (int[] cottage : COTTAGES) {
            cottage(v, cottage[0], cottage[1], cottage[2] == 1, cottage[3]);
        }
        for (int gx = -EDGE; gx <= EDGE; gx += 5) {
            for (int gz = -EDGE; gz <= EDGE; gz += 5) {
                int h = hash(gx, gz);
                int x = gx + Math.floorMod(h, 5) - 2;
                int z = gz + Math.floorMod(h >>> 8, 5) - 2;
                int out = Math.max(Math.abs(x), Math.abs(z));
                double r = Math.sqrt(x * x + z * z);
                if (out < PATH + 3 || r > 36 || !land(x, z) || Math.abs(x) <= 3 || Math.abs(z) <= 3) {
                    continue;
                }
                if (r < 30 && Math.min(Math.abs(x), Math.abs(z)) <= 11) {
                    continue;
                }
                int base = ground(x, z) + 1;
                if (!v.isAir(x, base + 2, z) || nearCottage(x, z)) {
                    continue;
                }
                int kind = Math.floorMod(h >>> 16, 10);
                tree(v, x, base, z, new Random(h), kind < 5 ? "oak" : kind < 8 ? "cherry" : "birch");
            }
        }
    }

    private static boolean nearCottage(int x, int z) {
        for (int[] cottage : COTTAGES) {
            if (Math.abs(x - cottage[0]) <= 6 && Math.abs(z - cottage[1]) <= 6) {
                return true;
            }
        }
        return false;
    }

    /** A trunk with a lumpy crown; birches stand taller with a narrower one. */
    private static void tree(Voxels v, int x, int base, int z, Random random, String wood) {
        boolean birch = wood.equals("birch");
        int height = (birch ? 6 : 4) + random.nextInt(3);
        String leaves = wood + "_leaves[persistent=true]";
        v.fill(x, base, z, x, base + height - 1, z, Blocks.axis(wood + "_log", 'y'));
        int radius = birch ? 2 : 3;
        double reach = birch ? 4.5 : 9.5;
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    int y = base + height + dy;
                    double lump = 4.0 * (Texture.noise(x + dx, y, z + dz, 3) - 0.5);
                    if (dx * dx + dz * dz + dy * dy * 1.8 <= reach + lump && v.contains(x + dx, y, z + dz)
                            && v.isAir(x + dx, y, z + dz)) {
                        v.set(x + dx, y, z + dz, leaves);
                    }
                }
            }
        }
    }

    /**
     * Seven by five of white plaster on a stone footing, dark oak corner posts and band, shuttered windows, a door, a
     * spruce gable roof with eaves and a brick chimney.
     */
    private static void cottage(Voxels v, int cx, int cz, boolean alongX, int seed) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int u = -4; u <= 4; u++) {
            for (int w = -3; w <= 3; w++) {
                int g = ground(px(cx, u, w, alongX), pz(cz, u, w, alongX));
                low = Math.min(low, g);
                high = Math.max(high, g);
            }
        }
        int base = high + 1;
        Facing plus = alongX ? Facing.SOUTH : Facing.EAST;
        Facing along = alongX ? Facing.EAST : Facing.SOUTH;
        for (int u = -3; u <= 3; u++) {
            for (int w = -2; w <= 2; w++) {
                int x = px(cx, u, w, alongX);
                int z = pz(cz, u, w, alongX);
                v.fill(x, low - 2, z, x, base - 1, z, Texture.mix(x, 0, z, 2, "stone_bricks", "cobblestone", "mossy_cobblestone"));
                boolean edgeU = Math.abs(u) == 3;
                boolean edgeW = Math.abs(w) == 2;
                if (!edgeU && !edgeW) {
                    continue;
                }
                for (int y = base; y <= base + 3; y++) {
                    String block = edgeU && edgeW ? LOG : y == base + 3 ? TIMBER : Texture.mix(x, y, z, 4, PLASTER_A, PLASTER_B, PLASTER_A);
                    v.set(x, y, z, block);
                }
                if (edgeW && Math.abs(u) == 1 + Math.floorMod(seed, 2)) {
                    v.fill(x, base + 1, z, x, base + 2, z, PANE);
                }
            }
        }
        // a door in the middle of the + side, a gable window over it on the ends
        int dx = px(cx, 0, 2, alongX);
        int dz = pz(cz, 0, 2, alongX);
        v.set(dx, base, dz, "spruce_door[facing=" + plus.id() + ",half=lower,hinge=left]");
        v.set(dx, base + 1, dz, "spruce_door[facing=" + plus.id() + ",half=upper,hinge=left]");
        int sx = px(cx, 0, 3, alongX);
        int sz = pz(cz, 0, 3, alongX);
        if (v.isAir(sx, base, sz)) {
            v.set(sx, base - 1, sz, "spruce_planks");
        }
        for (int k = 0; k <= 3; k++) {
            int y = base + 4 + k;
            for (int u = -4; u <= 4; u++) {
                for (int s = -1; s <= 1; s += 2) {
                    int w = s * (3 - k);
                    Facing up = s < 0 ? plus : plus.opposite();
                    v.set(px(cx, u, w, alongX), y, pz(cz, u, w, alongX), k == 3
                            ? "spruce_planks" : Blocks.stairs("spruce_stairs", up, false));
                }
                if (Math.abs(u) == 3) {
                    for (int w = -(2 - k); w <= 2 - k; w++) {
                        v.set(px(cx, u, w, alongX), y, pz(cz, u, w, alongX), k == 0 ? TIMBER
                                : Texture.mix(px(cx, u, w, alongX), y, pz(cz, u, w, alongX), 4, PLASTER_A, PLASTER_B));
                    }
                }
            }
        }
        int chx = px(cx, 2, -1, alongX);
        int chz = pz(cz, 2, -1, alongX);
        v.fill(chx, base + 4, chz, chx, base + 8, chz, "bricks");
        v.set(px(cx, -3, 0, alongX), base + 5, pz(cz, -3, 0, alongX), PANE);
        v.set(px(cx, 3, 0, alongX), base + 5, pz(cz, 3, 0, alongX), PANE);
        // a lantern by the door
        int lx = px(cx, 1, 3, alongX);
        int lz = pz(cz, 1, 3, alongX);
        if (v.isAir(lx, base + 2, lz)) {
            v.set(lx, base + 2, lz, Blocks.stairs("dark_oak_stairs", along, true));
            v.set(lx, base + 1, lz, HANGING);
        }
    }

    private static int px(int cx, int u, int w, boolean alongX) {
        return alongX ? cx + u : cx + w;
    }

    private static int pz(int cz, int u, int w, boolean alongX) {
        return alongX ? cz + w : cz + u;
    }
}
