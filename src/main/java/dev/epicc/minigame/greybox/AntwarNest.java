package dev.epicc.minigame.greybox;

import dev.epicc.minigame.MinigameArenaSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Antwar stand-in, an ant nest in rock: a solid 64x64x20 mine (y 40..59) sealed in bedrock. The rock names the ore
 * ring, deepslate within 10 of the middle, tuff to 20, stone to 32 and ore-free rubble in the corners, and two level
 * seams of granite tell a digger how deep a shaft has gone. Twelve 5x5x3 colony chambers sit on a circle of
 * radius 26: earthen walls banded in the colony's concrete between root posts, its glazed crest over the queen core,
 * and an earthen 2x3 gallery that points at the middle and stops in bare rock. The middle is the sealed 9x9x5 root
 * hall: four root pillars arch over the two diamond nodes, and each colony's banner hangs where the line to its burrow
 * meets the wall, so whoever breaks in can tell which way every colony lies.
 *
 * <p>The mine repeats every quarter turn about block (0, 0). All twelve 30 degree slices hold the same amount of every
 * ore, and the columns around each burrow carry one vein layout turned with its chamber. In a solid mine distance is
 * blocks broken, so the slanted burrows sit slightly inside the circle: every colony breaks as many blocks to the
 * hall as any other, and about as many to its neighbours. Fewer players stay evenly spread by taking every 6th, 4th,
 * 3rd or 2nd burrow (2, 3, 4, 6 players) or by skipping every third (8 players, each with one neighbour 30 and one
 * 60 degrees away); 5 and 7 cannot be spread evenly on twelve, and unused burrows stay empty. Everything inside the
 * bedrock may be dug except the anchors.
 *
 * <p>Markers: {@code spawn} and {@code core} (the block of the anchor) paired by index, clockwise from east,
 * then the two {@code diamond} nodes and the {@code center}.
 */
public final class AntwarNest {

    public static final String ID = "antwar";
    public static final String TEMPLATE = "antwar_arena";

    /** The resource region of the spec: LOW..HIGH on x and z, BOTTOM..TOP in height. The shell is outside it. */
    static final int LOW = -32;
    static final int HIGH = 31;
    static final int BOTTOM = 40;
    static final int TOP = 59;
    /** Feet level of the burrows and the hall. */
    static final int FLOOR = 48;
    /** The hall's hollow spans -HALL..HALL on x and z. */
    static final int HALL = 4;
    /** Rows of the granite seams, six below and six above the middle row of the burrow linings. */
    static final int[] SEAMS = {FLOOR - 5, FLOOR + 7};

    private static final int[] RING_RADII = {10, 20, 32};
    /**
     * Burrow centres of the first quarter, close to radius 26 at 0, 30 and 60 degrees from east. (23, 13) would be a
     * touch nearer the circle, but costs two more blocks to the hall and four more to the other slanted burrow.
     */
    private static final int[][] SPOTS = {{26, 0}, {22, 13}, {13, 22}};
    /** The side of those chambers that faces away from the middle. */
    private static final Facing[] BACKS = {Facing.EAST, Facing.EAST, Facing.SOUTH};
    /** Colony concrete clockwise from east: neighbours sit far apart on the colour wheel, and none is as dull as earth. */
    private static final String[] COLORS = {"red", "cyan", "pink", "lime", "purple", "orange",
            "light_blue", "white", "green", "magenta", "yellow", "blue"};
    private static final String EARTH = "rooted_dirt";
    private static final String TRODDEN = "dirt_path";
    private static final String ROOT = "muddy_mangrove_roots";
    private static final String TANGLE = "mangrove_roots";
    private static final String HANGING = "hanging_roots";
    private static final String LIGHT = "shroomlight";
    private static final String SEAM = "granite";
    /** Squared radius of the columns around a burrow that carry its own copy of the home veins. */
    private static final int HOME = 29;
    /** Scatter seed, picked from 4200 for the most even ore within digging and walking reach of the burrows. */
    private static final int SEED = 778;

    /** Ore blocks in the home columns of one burrow, then in one 30 degree slice of each ring outside them. */
    private static final Ore[] HOME_ORE = {
            new Ore("coal_ore", 40), new Ore("copper_ore", 34), new Ore("iron_ore", 40)};
    private static final Ore[][] RING_ORE = {
            {new Ore("diamond_ore", 22), new Ore("amethyst_block", 14)},
            {new Ore("iron_ore", 54), new Ore("gold_ore", 40), new Ore("redstone_ore", 40)},
            {new Ore("coal_ore", 44), new Ore("copper_ore", 38), new Ore("iron_ore", 44)}};
    private static final Set<String> ORE_STATES = Set.of("minecraft:coal_ore", "minecraft:copper_ore",
            "minecraft:iron_ore", "minecraft:gold_ore", "minecraft:redstone_ore", "minecraft:diamond_ore",
            "minecraft:amethyst_block");
    private static final Set<String> ROCK_STATES = Set.of("minecraft:stone", "minecraft:tuff", "minecraft:deepslate");

    /** Corners of a 2x2x2 cube, each sharing a face with the one before, so any prefix is one connected vein. */
    private static final int[][] SHAPE = {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {1, 1, 1}, {1, 1, 0}};

    private record Ore(String block, int blocks) {
    }

    /** {@code height} is the layer the vein should start looking in. */
    private record Vein(String ore, int size, int height) {
    }

    @FunctionalInterface
    private interface CellTest {
        boolean test(int x, int y, int z);
    }

    private AntwarNest() {
    }

    public static GreyboxMap build() {
        Voxels v = new Voxels(LOW - 1, BOTTOM - 1, LOW - 1, HIGH + 1, TOP + 1, HIGH + 1);
        List<Marker> markers = new ArrayList<>();
        rock(v);
        // a bedrock lid too: a dug shaft never opens onto daylight
        v.shell(LOW - 1, BOTTOM - 1, LOW - 1, HIGH + 1, TOP + 1, HIGH + 1, "bedrock");
        hall(v);
        v.quarters(0, 0, turn -> {
            for (int j = 0; j < SPOTS.length; j++) {
                burrow(turn, j, markers);
            }
        });
        homeOre(v);
        for (int ring = 0; ring < RING_ORE.length; ring++) {
            ringOre(v, ring);
        }
        // ore never touches air, so the walls of the galleries and the seam rows are still bare rock here
        v.quarters(0, 0, turn -> {
            for (int j = 0; j < SPOTS.length; j++) {
                lineGallery(v, turn, j);
            }
        });
        seams(v);
        texture(v);
        markers.add(Marker.at("diamond", 0.5, FLOOR + 2, 0.5));
        markers.add(Marker.at("diamond", 0.5, FLOOR + 3, 0.5));
        markers.add(Marker.at("center", 0.5, FLOOR, 0.5));
        MinigameArenaSpec arena = new MinigameArenaSpec(TEMPLATE, 0.5, FLOOR, 0.5, 0.0f, 0.0f,
                LOW - 1, BOTTOM - 1, LOW - 1, HIGH + 1, TOP + 1, HIGH + 1);
        return new GreyboxMap(ID, "Antwar", arena, v, markers);
    }

    /** 0 centre, 1 middle, 2 outer ring; -1 in the corners, which hold no ore. */
    private static int ring(int x, int z) {
        for (int ring = 0; ring < RING_RADII.length; ring++) {
            if (x * x + z * z < RING_RADII[ring] * RING_RADII[ring]) {
                return ring;
            }
        }
        return -1;
    }

    private static void rock(Voxels v) {
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= HIGH; z++) {
                String rock = switch (ring(x, z)) {
                    case 0 -> "deepslate";
                    case 1 -> "tuff";
                    case 2 -> "stone";
                    default -> "cobbled_deepslate";
                };
                v.fill(x, BOTTOM, z, x, TOP, z, rock);
            }
        }
    }

    /** Level bands through the ring rock; ore, linings and the rubble corners keep their blocks. */
    private static void seams(Voxels v) {
        for (int y : SEAMS) {
            for (int x = LOW; x <= HIGH; x++) {
                for (int z = LOW; z <= HIGH; z++) {
                    if (ROCK_STATES.contains(v.get(x, y, z))) {
                        v.set(x, y, z, SEAM);
                    }
                }
            }
        }
    }

    /**
     * Mixes each plain fill with blocks of its own tone that dig at the same speed with the same tool: andesite in the
     * stone and earth that darkens towards the floor. Tuff and deepslate have no natural partner that digs alike. Runs
     * last, so ore, linings and seams are placed against one block per fill.
     */
    private static void texture(Voxels v) {
        v.retexture("stone", turned((x, y, z) -> Texture.mix(x, y * 2, z, 5, "stone", "stone", "stone", "andesite")));
        v.retexture(EARTH, turned((x, y, z) -> Texture.gradient(x, y, z, FLOOR, FLOOR + 5,
                "coarse_dirt", "dirt", "dirt", EARTH)));
    }

    /** The painter read in the first quarter's coordinates, so all four quarters get the same blocks. */
    private static Voxels.Painter turned(Voxels.Painter painter) {
        return (x, y, z) -> {
            int[] column = firstQuarter(x, z);
            return painter.at(column[0], y, column[1]);
        };
    }

    /**
     * The neutral hall: earthen walls and roof between root posts, over a trodden floor with root spokes that the roof
     * repeats. A root pillar stands on each diagonal spoke and arches to the root that carries the nodes, which leaves
     * the whole floor open around them.
     */
    private static void hall(Voxels v) {
        v.fill(-HALL - 1, FLOOR - 1, -HALL - 1, HALL + 1, FLOOR + 5, HALL + 1, EARTH);
        v.clear(-HALL, FLOOR, -HALL, HALL, FLOOR + 4, HALL);
        v.fill(-HALL, FLOOR - 1, -HALL, HALL, FLOOR - 1, HALL, TRODDEN);
        v.set(0, FLOOR - 1, 0, LIGHT);
        v.set(0, FLOOR + 5, 0, LIGHT);
        v.set(0, FLOOR + 4, 0, TANGLE);
        v.set(0, FLOOR + 3, 0, "diamond_ore");
        v.set(0, FLOOR + 2, 0, "diamond_ore");
        v.quarters(0, 0, turn -> {
            for (int i = 1; i <= HALL; i++) {
                turn.set(i, FLOOR - 1, 0, Blocks.axis(ROOT, turn.axis('x')));
                turn.set(i, FLOOR - 1, i, ROOT);
            }
            turn.fill(2, FLOOR, 2, 2, FLOOR + 4, 2, Blocks.axis(ROOT, 'y'));
            turn.set(1, FLOOR + 4, 1, TANGLE);
            for (int i = 1; i <= HALL; i++) {
                turn.set(i, FLOOR + 5, i, ROOT);
            }
            turn.set(3, FLOOR + 5, 3, LIGHT);
            turn.fill(HALL + 1, FLOOR, HALL, HALL + 1, FLOOR + 4, HALL, Blocks.axis(ROOT, 'y'));
            turn.fill(HALL, FLOOR, HALL + 1, HALL, FLOOR + 4, HALL + 1, Blocks.axis(ROOT, 'y'));
            turn.set(3, FLOOR + 4, 1, HANGING);
            turn.set(1, FLOOR + 4, 3, HANGING);
            for (int j = 0; j < SPOTS.length; j++) {
                banner(turn, j);
            }
        });
    }

    /**
     * The colony's crest and colour up to the roof, where the line to burrow {@code j} meets the wall. That is where
     * its diggers break in, so the banner starts over their heads and a two high tunnel comes in under it.
     */
    private static void banner(Turn turn, int j) {
        int reach = Math.max(Math.abs(SPOTS[j][0]), Math.abs(SPOTS[j][1]));
        int x = Math.round((float) SPOTS[j][0] * (HALL + 1) / reach);
        int z = Math.round((float) SPOTS[j][1] * (HALL + 1) / reach);
        String color = COLORS[SPOTS.length * turn.quarters() + j];
        turn.set(x, FLOOR + 2, z, crest(color, turn.face(x == HALL + 1 ? Facing.WEST : Facing.NORTH)));
        turn.fill(x, FLOOR + 3, z, x, FLOOR + 4, z, color + "_concrete");
    }

    private static String crest(String color, Facing facing) {
        return color + "_glazed_terracotta[facing=" + facing.id() + "]";
    }

    /** Column of a chamber cell: {@code a} towards the back wall and {@code b} to the right of it. */
    private static int[] local(int j, int a, int b) {
        Facing back = BACKS[j];
        Facing right = back.turn(1);
        return new int[]{SPOTS[j][0] + a * back.dx() + b * right.dx(), SPOTS[j][1] + a * back.dz() + b * right.dz()};
    }

    private static void put(Turn turn, int j, int a, int y, int b, String block) {
        int[] at = local(j, a, b);
        turn.set(at[0], y, at[1], block);
    }

    private static void burrow(Turn turn, int j, List<Marker> markers) {
        Facing back = BACKS[j];
        Facing right = back.turn(1);
        String color = COLORS[SPOTS.length * turn.quarters() + j];
        String band = color + "_concrete";
        // the spec's 7x7x5 burrow region is the lining of the 5x5x3 chamber
        for (int a = -3; a <= 3; a++) {
            for (int b = -3; b <= 3; b++) {
                int edge = Math.max(Math.abs(a), Math.abs(b));
                for (int y = FLOOR - 1; y <= FLOOR + 3; y++) {
                    String block = EARTH;
                    if (edge <= 2 && y == FLOOR - 1) {
                        block = TRODDEN;
                    } else if (edge <= 2 && y <= FLOOR + 2) {
                        block = Voxels.AIR;
                    } else if (edge == 3 && y == FLOOR + 1) {
                        block = band;
                    }
                    put(turn, j, a, y, b, block);
                }
            }
        }
        // root posts wrap the corners under and over the band, and a root beam carries each lamp
        char beam = turn.axis(right.dx() != 0 ? 'x' : 'z');
        for (int end = -1; end <= 1; end += 2) {
            for (int hand = -1; hand <= 1; hand += 2) {
                for (int y = FLOOR; y <= FLOOR + 2; y += 2) {
                    put(turn, j, 3 * end, y, 2 * hand, Blocks.axis(ROOT, 'y'));
                    put(turn, j, 2 * end, y, 3 * hand, Blocks.axis(ROOT, 'y'));
                }
                put(turn, j, 2 * end, FLOOR + 3, hand, Blocks.axis(ROOT, beam));
                put(turn, j, 2 * end, FLOOR + 3, 2 * hand, Blocks.axis(ROOT, beam));
            }
        }
        // uncharged: right-clicking a charged anchor outside the Nether blows it up. A path is 15/16 high, so the
        // anchor stands on full earth instead
        put(turn, j, 2, FLOOR, 0, "respawn_anchor[charges=0]");
        put(turn, j, 2, FLOOR - 1, 0, EARTH);
        put(turn, j, 3, FLOOR + 1, 0, crest(color, turn.face(back.opposite())));
        put(turn, j, 2, FLOOR + 3, 0, LIGHT);
        put(turn, j, -2, FLOOR + 3, 0, LIGHT);
        for (int hand = -1; hand <= 1; hand += 2) {
            put(turn, j, 2, FLOOR + 2, 2 * hand, HANGING);
            put(turn, j, -2, FLOOR + 2, 2 * hand, HANGING);
        }
        tunnel(turn, j, beam);
        double x = SPOTS[j][0] + 0.5;
        double z = SPOTS[j][1] + 0.5;
        markers.add(turn.marker("spawn", x, FLOOR, z, yawToMiddle(x, z)));
        int[] core = local(j, 2, 0);
        markers.add(turn.marker("core", core[0] + 0.5, FLOOR, core[1] + 0.5,
                yawToMiddle(core[0] + 0.5, core[1] + 0.5)));
    }

    /**
     * 2 wide, 3 high, 6 long from the front wall. Roots frame it where it leaves the chamber and the colour band runs
     * on up to the opening, so the front wall does not turn into one slab of concrete.
     */
    private static void tunnel(Turn turn, int j, char beam) {
        for (int a = -3; a >= -8; a--) {
            int first = first(j, a);
            for (int b = first; b <= first + 1; b++) {
                put(turn, j, a, FLOOR - 1, b, TRODDEN);
                for (int y = FLOOR; y <= FLOOR + 2; y++) {
                    put(turn, j, a, y, b, Voxels.AIR);
                }
            }
        }
        int door = first(j, -3);
        for (int y = FLOOR; y <= FLOOR + 2; y += 2) {
            put(turn, j, -3, y, door - 1, Blocks.axis(ROOT, 'y'));
            put(turn, j, -3, y, door + 2, Blocks.axis(ROOT, 'y'));
        }
        put(turn, j, -3, FLOOR + 3, door, Blocks.axis(ROOT, beam));
        put(turn, j, -3, FLOOR + 3, door + 1, Blocks.axis(ROOT, beam));
    }

    /** Left column of the gallery at step {@code a}: it steps sideways so it keeps pointing at the middle. */
    private static int first(int j, int a) {
        Facing back = BACKS[j];
        Facing right = back.turn(1);
        // the middle of the mine in chamber coordinates
        int middleA = -(SPOTS[j][0] * back.dx() + SPOTS[j][1] * back.dz());
        int middleB = -(SPOTS[j][0] * right.dx() + SPOTS[j][1] * right.dz());
        return (int) Math.round((double) middleB * a / middleA - 0.5);
    }

    /** Earth on the walls and roof of the gallery beyond the doorway; its far end stays bare rock. */
    private static void lineGallery(Voxels v, Turn turn, int j) {
        for (int a = -4; a >= -8; a--) {
            int first = first(j, a);
            for (int b = first; b <= first + 1; b++) {
                for (int y = FLOOR; y <= FLOOR + 2; y++) {
                    int[][] around = {{a + 1, y, b}, {a - 1, y, b}, {a, y, b - 1}, {a, y, b + 1}, {a, y + 1, b}};
                    for (int[] cell : around) {
                        int[] at = local(j, cell[0], cell[2]);
                        int x = turn.x(at[0], at[1]);
                        int z = turn.z(at[0], at[1]);
                        if (cell[0] >= -8 && ROCK_STATES.contains(v.get(x, cell[1], z))) {
                            v.set(x, cell[1], z, EARTH);
                        }
                    }
                }
            }
        }
    }

    /** Minecraft yaw looking from (x, z) at the middle of the mine. */
    private static float yawToMiddle(double x, double z) {
        return (float) Math.toDegrees(Math.atan2(x - 0.5, 0.5 - z));
    }

    /** Which 30 degree slice a column lies in, 0 east and counting clockwise; -1 for the middle column. */
    private static int slice(int x, int z) {
        if (x == 0 && z == 0) {
            return -1;
        }
        int[] column = firstQuarter(x, z);
        double slope = (double) column[1] / column[0];
        int third = slope < 2 - Math.sqrt(3) ? 0 : slope < 1 ? 1 : slope < 2 + Math.sqrt(3) ? 2 : 3;
        return (3 * column[2] + third) % 12;
    }

    /** A column turned by quarters until x > 0 and z >= 0: its x, its z and the turns it took. */
    private static int[] firstQuarter(int x, int z) {
        int px = x;
        int pz = z;
        int turns = 0;
        while ((px <= 0 || pz < 0) && (px != 0 || pz != 0)) {
            int next = pz;
            pz = -px;
            px = next;
            turns++;
        }
        return new int[]{px, pz, turns};
    }

    private static boolean home(int x, int z) {
        int px = x;
        int pz = z;
        for (int quarter = 0; quarter < 4; quarter++) {
            for (int[] spot : SPOTS) {
                if ((px - spot[0]) * (px - spot[0]) + (pz - spot[1]) * (pz - spot[1]) <= HOME) {
                    return true;
                }
            }
            int next = pz;
            pz = -px;
            px = next;
        }
        return false;
    }

    /** Home cell in chamber coordinates: level with the chamber only beyond the lining and clear of the tunnel. */
    private static boolean homeCell(int a, int y, int b) {
        if (y < BOTTOM || y > TOP || a * a + b * b > HOME) {
            return false;
        }
        boolean level = y >= FLOOR - 1 && y <= FLOOR + 3;
        return !level || (Math.max(Math.abs(a), Math.abs(b)) >= 4 && a >= -2);
    }

    /** One vein layout in chamber coordinates, stamped around all twelve burrows. */
    private static void homeOre(Voxels v) {
        Voxels stamp = new Voxels(-5, BOTTOM, -5, 5, TOP, 5);
        List<int[]> anchors = new ArrayList<>();
        for (int a = -5; a <= 5; a++) {
            for (int b = -5; b <= 5; b++) {
                for (int y = BOTTOM; y <= TOP; y++) {
                    if (homeCell(a, y, b)) {
                        anchors.add(new int[]{a, y, b});
                    }
                }
            }
        }
        Predicate<int[][]> inside = cells -> Arrays.stream(cells).allMatch(c -> homeCell(c[0], c[1], c[2]));
        CellTest taken = (a, y, b) -> !stamp.isAir(a, y, b);
        for (Vein vein : veins(HOME_ORE)) {
            for (int[] c : spread(anchors, vein, inside, taken)) {
                stamp.set(c[0], c[1], c[2], vein.ore());
            }
        }
        v.quarters(0, 0, turn -> stamp.forEach((a, y, b, ore) -> {
            for (int j = 0; j < SPOTS.length; j++) {
                put(turn, j, a, y, b, ore);
            }
        }));
    }

    /**
     * Ore of one ring outside the home columns. The east slice is scattered in a fixed order; the 30 and 60 degree
     * slices repeat it turned and nudged to the nearest free rock, and the quarter turns do the other nine.
     */
    private static void ringOre(Voxels v, int ring) {
        List<Vein> veins = veins(RING_ORE[ring]);
        List<int[]> east = new ArrayList<>();
        CellTest taken = (x, y, z) -> v.isAir(x, y, z) || ORE_STATES.contains(v.get(x, y, z));
        List<int[]> anchors = anchors(0, ring);
        for (Vein vein : veins) {
            int[][] cells = spread(anchors, vein, c -> free(v, c, 0, ring), taken);
            east.add(cells[0]);
            paint(v, cells, vein.ore());
        }
        for (int slice = 1; slice < SPOTS.length; slice++) {
            int own = slice;
            double cos = Math.cos(slice * Math.PI / 6);
            double sin = Math.sin(slice * Math.PI / 6);
            anchors = anchors(slice, ring);
            for (int i = 0; i < veins.size(); i++) {
                int[] at = east.get(i);
                int x = (int) Math.round(at[0] * cos - at[2] * sin);
                int z = (int) Math.round(at[0] * sin + at[2] * cos);
                anchors.sort(Comparator.<int[]>comparingInt(c -> (c[0] - x) * (c[0] - x)
                                + (c[1] - at[1]) * (c[1] - at[1]) + (c[2] - z) * (c[2] - z))
                        .thenComparingInt(c -> hash(c[0], c[1], c[2])));
                Vein vein = veins.get(i);
                int[][] cells = find(anchors, vein.size(), c -> free(v, c, own, ring) && apart(c, false, taken));
                if (cells == null) {
                    throw new IllegalStateException("no room for " + vein + " in ring " + ring);
                }
                paint(v, cells, vein.ore());
            }
        }
    }

    /** All cells are untouched rock of this ring and slice, and the quarter turned copies stay clear of them. */
    private static boolean free(Voxels v, int[][] cells, int slice, int ring) {
        for (int[] c : cells) {
            if (c[1] < BOTTOM || c[1] > TOP || ring(c[0], c[2]) != ring || slice(c[0], c[2]) != slice
                    || home(c[0], c[2]) || !ROCK_STATES.contains(v.get(c[0], c[1], c[2]))) {
                return false;
            }
        }
        return clearOfCopies(cells);
    }

    /** Writes the cells into all four quarters. */
    private static void paint(Voxels v, int[][] cells, String block) {
        v.quarters(0, 0, turn -> {
            for (int[] c : cells) {
                turn.set(c[0], c[1], c[2], block);
            }
        });
    }

    private static List<int[]> anchors(int slice, int ring) {
        List<int[]> anchors = new ArrayList<>();
        for (int x = LOW; x <= HIGH; x++) {
            for (int z = LOW; z <= HIGH; z++) {
                if (ring(x, z) == ring && slice(x, z) == slice && !home(x, z)) {
                    for (int y = BOTTOM; y <= TOP; y++) {
                        anchors.add(new int[]{x, y, z});
                    }
                }
            }
        }
        return anchors;
    }

    /**
     * Cuts each ore's block count into veins of 2 to 5, biggest first so they find room. Their heights step by the
     * golden ratio, which spreads every ore over the height of the mine, though not onto every layer.
     */
    private static List<Vein> veins(Ore[] ores) {
        List<Vein> veins = new ArrayList<>();
        for (int kind = 0; kind < ores.length; kind++) {
            int left = ores[kind].blocks();
            for (int i = 0; left > 0; i++) {
                int size = left > 6 ? 5 - i % 4 : left == 6 ? 3 : left;
                double level = (i * 0.618 + kind * 0.37) % 1.0;
                veins.add(new Vein(ores[kind].block(), size, BOTTOM + (int) (level * (TOP - BOTTOM))));
                left -= size;
            }
        }
        veins.sort(Comparator.comparingInt(Vein::size).reversed());
        return veins;
    }

    /**
     * A vein near its height that keeps a gap to all other ore, or where none fits, the nearest one that only
     * avoids touching faces.
     */
    private static int[][] spread(List<int[]> anchors, Vein vein, Predicate<int[][]> inside, CellTest taken) {
        anchors.sort(Comparator.<int[]>comparingInt(c -> Math.abs(c[1] - vein.height()))
                .thenComparingInt(c -> hash(c[0], c[1], c[2])));
        List<int[]> level = anchors.stream().filter(c -> Math.abs(c[1] - vein.height()) <= 1).toList();
        int[][] cells = find(level, vein.size(), c -> inside.test(c) && apart(c, true, taken));
        if (cells == null) {
            cells = find(anchors, vein.size(), c -> inside.test(c) && apart(c, false, taken));
        }
        if (cells == null) {
            throw new IllegalStateException("no room for " + vein);
        }
        return cells;
    }

    /** The first anchor and orientation of the vein shape that passes, or null. */
    private static int[][] find(List<int[]> anchors, int size, Predicate<int[][]> fits) {
        for (int[] at : anchors) {
            int start = hash(at[2], at[0], at[1]);
            for (int i = 0; i < 16; i++) {
                // three bits mirror the shape, the fourth swaps x and z
                int way = (start + i) & 15;
                int[][] cells = new int[size][];
                for (int k = 0; k < size; k++) {
                    int dx = SHAPE[k][(way & 8) == 0 ? 0 : 2];
                    int dz = SHAPE[k][(way & 8) == 0 ? 2 : 0];
                    cells[k] = new int[]{at[0] + (dx ^ (way & 1)), at[1] + (SHAPE[k][1] ^ ((way >> 1) & 1)),
                            at[2] + (dz ^ ((way >> 2) & 1))};
                }
                if (fits.test(cells)) {
                    return cells;
                }
            }
        }
        return null;
    }

    /** Nothing taken beside any cell: across faces always, across edges and corners too when {@code gap}. */
    private static boolean apart(int[][] cells, boolean gap, CellTest taken) {
        for (int[] c : cells) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int steps = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if ((gap || steps <= 1) && taken.test(c[0] + dx, c[1] + dy, c[2] + dz)) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** Near the middle the quarter turned copies of a vein could meet it and merge into one oversized vein. */
    private static boolean clearOfCopies(int[][] cells) {
        for (int[] other : cells) {
            int x = other[0];
            int z = other[2];
            for (int quarter = 1; quarter < 4; quarter++) {
                int next = -z;
                z = x;
                x = next;
                for (int[] c : cells) {
                    if (Math.abs(c[0] - x) + Math.abs(c[1] - other[1]) + Math.abs(c[2] - z) <= 1) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Fixed scramble of a position, so the scatter is the same on every run. */
    private static int hash(int x, int y, int z) {
        int h = x * 73856093 ^ y * 19349663 ^ z * 83492791 ^ SEED * 0x9E3779B9;
        h = (h ^ h >>> 16) * 0x45d9f3b;
        h = (h ^ h >>> 16) * 0x45d9f3b;
        return h ^ h >>> 16;
    }
}
